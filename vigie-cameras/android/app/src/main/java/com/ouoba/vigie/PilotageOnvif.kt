package com.ouoba.vigie

import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * PILOTAGE ONVIF (mode autonome) : orienter une caméra motorisée et zoomer, depuis l'écran vidéo du téléphone.
 *
 * Pour un développeur WinDev : un module de procédures globales. Le site embarqué a déjà interrogé la caméra (adresse du service
 * de pilotage, profil à piloter, positions mémorisées) ; ici on n'envoie plus que les ORDRES, des messages XML (« SOAP ») :
 *   - corpsBouger   : « tourne à telle vitesse » (la caméra s'arrête seule après 4 secondes si l'ordre d'arrêt se perd) ;
 *   - corpsArreter  : stoppe le mouvement ;
 *   - corpsAller    : va à une position mémorisée dans la caméra.
 * Les fonctions corps… et enveloppe sont PURES (aucun réseau) : elles sont testées par PilotageOnvifTest.
 * Même logique que passerelle/onvif.py (classe Pilote), écrite pour le téléphone.
 */
object PilotageOnvif {
    /** Échec d'un ordre : le message est une phrase française affichable telle quelle (jamais d'adresse ni de mot de passe). */
    class Erreur(message: String) : Exception(message)

    private fun xml(texte: String) = texte.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
    private fun nombre(v: Double) = String.format(Locale.US, "%.2f", v)          // toujours un POINT décimal, quelle que soit la langue du téléphone

    /** Ordre « ContinuousMove ». pan / tilt / zoom vont de -1 à 1 (0 = immobile). Seuls les axes demandés sont cités :
     *  une caméra sans zoom refuse un ordre qui en parle. */
    fun corpsBouger(jeton: String, pan: Double, tilt: Double, zoom: Double, duree: Int = 4): String {
        val vitesse = StringBuilder()
        if (pan != 0.0 || tilt != 0.0) vitesse.append("<tt:PanTilt x=\"${nombre(pan)}\" y=\"${nombre(tilt)}\"/>")
        if (zoom != 0.0) vitesse.append("<tt:Zoom x=\"${nombre(zoom)}\"/>")
        return "<tptz:ContinuousMove><tptz:ProfileToken>${xml(jeton)}</tptz:ProfileToken>" +
            "<tptz:Velocity>$vitesse</tptz:Velocity><tptz:Timeout>PT${duree}S</tptz:Timeout></tptz:ContinuousMove>"
    }

    fun corpsArreter(jeton: String) =
        "<tptz:Stop><tptz:ProfileToken>${xml(jeton)}</tptz:ProfileToken><tptz:PanTilt>true</tptz:PanTilt><tptz:Zoom>true</tptz:Zoom></tptz:Stop>"

    fun corpsAller(jeton: String, position: String) =
        "<tptz:GotoPreset><tptz:ProfileToken>${xml(jeton)}</tptz:ProfileToken><tptz:PresetToken>${xml(position)}</tptz:PresetToken></tptz:GotoPreset>"

    /** Base64 écrit ici pour ne dépendre ni d'Android ni de la version de Java (testable sur un PC). */
    fun base64(octets: ByteArray): String {
        val table = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
        val sortie = StringBuilder()
        var i = 0
        while (i < octets.size) {
            val a = octets[i].toInt() and 0xFF
            val b = if (i + 1 < octets.size) octets[i + 1].toInt() and 0xFF else -1
            val c = if (i + 2 < octets.size) octets[i + 2].toInt() and 0xFF else -1
            sortie.append(table[a shr 2])
            sortie.append(table[((a and 3) shl 4) or (if (b < 0) 0 else b shr 4)])
            sortie.append(if (b < 0) '=' else table[((b and 15) shl 2) or (if (c < 0) 0 else c shr 6)])
            sortie.append(if (c < 0) '=' else table[c and 63])
            i += 3
        }
        return sortie.toString()
    }

    /** Message complet : en-tête d'identification ONVIF (« WS-UsernameToken ») + l'ordre. Le mot de passe ne voyage PAS en clair :
     *  on envoie base64( SHA-1( nonce + date + mot de passe ) ). `nonce` et `creeLe` ne sont fournis que par les tests. */
    fun enveloppe(corps: String, utilisateur: String, motDePasse: String, nonce: ByteArray? = null, creeLe: String? = null): String {
        var entete = ""
        if (utilisateur.isNotEmpty()) {
            val alea = nonce ?: ByteArray(16).also { SecureRandom().nextBytes(it) }
            val date = creeLe ?: SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'.000Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date())
            val empreinte = base64(MessageDigest.getInstance("SHA-1").digest(alea + date.toByteArray(Charsets.UTF_8) + motDePasse.toByteArray(Charsets.UTF_8)))
            entete = "<s:Header><wsse:Security s:mustUnderstand=\"1\" " +
                "xmlns:wsse=\"http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-secext-1.0.xsd\" " +
                "xmlns:wsu=\"http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-utility-1.0.xsd\">" +
                "<wsse:UsernameToken><wsse:Username>${xml(utilisateur)}</wsse:Username>" +
                "<wsse:Password Type=\"http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-username-token-profile-1.0#PasswordDigest\">$empreinte</wsse:Password>" +
                "<wsse:Nonce EncodingType=\"http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-soap-message-security-1.0#Base64Binary\">${base64(alea)}</wsse:Nonce>" +
                "<wsu:Created>$date</wsu:Created></wsse:UsernameToken></wsse:Security></s:Header>"
        }
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>" +
            "<s:Envelope xmlns:s=\"http://www.w3.org/2003/05/soap-envelope\" xmlns:tptz=\"http://www.onvif.org/ver20/ptz/wsdl\" " +
            "xmlns:tt=\"http://www.onvif.org/ver10/schema\">$entete<s:Body>$corps</s:Body></s:Envelope>"
    }

    /** Le service de pilotage doit être une adresse http du RÉSEAU LOCAL (jamais Internet). */
    fun serviceAccepte(service: String): Boolean = try {
        val adresse = URL(service)
        adresse.protocol == "http" && RechercheReseau.adressePrivee(adresse.host)
    } catch (e: Exception) {
        false
    }

    /** Envoie UN ordre à la caméra (à appeler hors du fil de l'écran). Lève Erreur, en français, en cas de refus. */
    fun envoyer(service: String, corps: String, utilisateur: String, motDePasse: String) {
        if (!serviceAccepte(service)) throw Erreur("Pilotage refusé : la caméra doit être sur le réseau local.")
        val connexion = URL(service).openConnection() as HttpURLConnection
        try {
            connexion.connectTimeout = 4000
            connexion.readTimeout = 4000
            connexion.instanceFollowRedirects = false                   // une redirection pourrait mener hors du réseau local
            connexion.requestMethod = "POST"
            connexion.doOutput = true
            connexion.setRequestProperty("Content-Type", "application/soap+xml; charset=utf-8")
            connexion.outputStream.use { it.write(enveloppe(corps, utilisateur, motDePasse).toByteArray(Charsets.UTF_8)) }
            val statut = connexion.responseCode
            val texte = (if (statut >= 400) connexion.errorStream else connexion.inputStream)?.use { String(it.readBytes().take(100_000).toByteArray(), Charsets.UTF_8) }.orEmpty()
            if (statut == 401 || statut == 403 || texte.contains("NotAuthorized")) throw Erreur("La caméra refuse l'identifiant ou le mot de passe pour le pilotage.")
            if (statut >= 400 || Regex("<(?:[\\w.-]+:)?Fault\\b").containsMatchIn(texte)) throw Erreur("La caméra a refusé cet ordre de pilotage.")
        } catch (e: SocketTimeoutException) {
            throw Erreur("La caméra ne répond pas à l'ordre de pilotage.")
        } catch (e: java.io.IOException) {
            throw Erreur("Caméra injoignable pour le pilotage.")
        } finally {
            connexion.disconnect()
        }
    }
}
