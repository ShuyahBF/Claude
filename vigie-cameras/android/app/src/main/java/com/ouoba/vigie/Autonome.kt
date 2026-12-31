package com.ouoba.vigie

import android.content.Context
import android.content.Intent
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.util.concurrent.Executors

/**
 * MODE AUTONOME : les fonctions de l'application que le site embarqué appelle par window.VigieAndroid.appeler(numéro, nom, arguments).
 *
 * Pour un développeur WinDev : c'est un « aiguillage » (SELON nom … CAS …). Le site demande par exemple « stockage.etat » ;
 * la fonction correspondante s'exécute sur un fil SECONDAIRE (l'écran ne se fige pas), puis le résultat (du JSON) est rendu au site.
 * Une erreur est rendue sous la forme { "message": "phrase française" }, que le site affiche telle quelle.
 *
 * Fonctions :
 *  - donnees.lire / donnees.ecrire : le fichier privé des fiches de caméras (mémoire interne de l'application, jamais la carte SD) ;
 *  - http : une demande HTTP vers une adresse du RÉSEAU LOCAL seulement (dialogue ONVIF avec une caméra) ;
 *  - reseau.chercher : recherche des caméras du réseau Wi-Fi ;
 *  - direct.ouvrir : ouvre l'écran vidéo d'une caméra ;
 *  - journal.lister / journal.supprimer / journal.vider : les images gardées ;
 *  - stockage.etat / stockage.regler : emplacement (mémoire interne ou carte SD), espace réservé, seuil d'alerte.
 */
object Autonome {
    // Fils secondaires réutilisés (créés à la demande, fermés après une minute sans travail)
    private val fils = Executors.newCachedThreadPool()

    private const val FICHIER_DONNEES = "autonome.json"
    private const val TAILLE_MAX_DONNEES = 2_000_000
    private const val TAILLE_MAX_REPONSE = 1_000_000

    /** Exécute la fonction `nom` avec ses arguments (JSON) sur un fil secondaire, puis appelle `retour(réussi, résultat JSON)`. */
    fun executer(contexte: Context, nom: String, json: String, retour: (Boolean, String) -> Unit) {
        fils.execute {
            try {
                val arguments = if (json.isBlank()) JSONObject() else JSONObject(json)
                retour(true, aiguiller(contexte.applicationContext, nom, arguments).toString())
            } catch (e: IllegalStateException) {
                // Refus prévu : son message est déjà une phrase française
                retour(false, JSONObject().put("message", e.message ?: "Action impossible.").toString())
            } catch (e: Exception) {
                retour(false, JSONObject().put("message", "L'application n'a pas pu faire cette action (${e.javaClass.simpleName}).").toString())
            }
        }
    }

    private fun aiguiller(contexte: Context, nom: String, a: JSONObject): JSONObject = when (nom) {
        "donnees.lire" -> JSONObject().put("texte", lireDonnees(contexte))
        "donnees.ecrire" -> ecrireDonnees(contexte, a.optString("texte"))
        "http" -> http(a)
        "reseau.chercher" -> RechercheReseau.chercher(contexte)
        "direct.ouvrir" -> ouvrirDirect(contexte, a)
        "journal.lister" -> Stockage.lister(contexte)
        "journal.supprimer" -> Stockage.supprimer(contexte, a.getLong("id"))
        "journal.vider" -> Stockage.vider(contexte)
        "stockage.etat" -> Stockage.etat(contexte)
        "stockage.regler" -> Stockage.regler(contexte, a)
        else -> throw IllegalStateException("Fonction inconnue de cette version de l'application : mettez Vigie à jour.")
    }

    // ------------------------------------------------------------------ fiches des caméras
    private fun lireDonnees(contexte: Context): String {
        val fichier = File(contexte.filesDir, FICHIER_DONNEES)
        return if (fichier.isFile) fichier.readText(Charsets.UTF_8) else ""
    }

    /** Écrit le fichier des fiches : d'abord dans un fichier provisoire, puis renommé (jamais de fichier à moitié écrit). */
    @Synchronized
    private fun ecrireDonnees(contexte: Context, texte: String): JSONObject {
        if (texte.length > TAILLE_MAX_DONNEES) throw IllegalStateException("Trop de caméras enregistrées pour ce téléphone.")
        JSONObject(texte)                                   // contrôle : c'est bien du JSON
        val provisoire = File(contexte.filesDir, "$FICHIER_DONNEES.tmp")
        provisoire.writeText(texte, Charsets.UTF_8)
        val fichier = File(contexte.filesDir, FICHIER_DONNEES)
        if (!provisoire.renameTo(fichier)) {
            fichier.writeText(texte, Charsets.UTF_8)
            provisoire.delete()
        }
        return JSONObject().put("ok", true)
    }

    // ------------------------------------------------------------------ demande HTTP vers le réseau local
    /** Envoie une demande HTTP à un appareil du RÉSEAU LOCAL (adresse IP privée obligatoire) et rend { statut, corps }. */
    private fun http(a: JSONObject): JSONObject {
        val adresse = URL(a.getString("url"))
        if (adresse.protocol != "http" && adresse.protocol != "https") throw IllegalStateException("Adresse incorrecte.")
        if (!RechercheReseau.adressePrivee(adresse.host)) {
            throw IllegalStateException("Cette action n'est permise que vers une adresse IP du réseau local (ex. 192.168.1.64).")
        }
        val delai = a.optInt("delai", 6000).coerceIn(1000, 15000)
        val connexion = adresse.openConnection() as HttpURLConnection
        try {
            connexion.connectTimeout = delai
            connexion.readTimeout = delai
            connexion.instanceFollowRedirects = false       // une redirection pourrait mener hors du réseau local
            connexion.requestMethod = if (a.optString("methode", "GET").uppercase() == "POST") "POST" else "GET"
            a.optJSONObject("entetes")?.let { e -> e.keys().forEach { cle -> connexion.setRequestProperty(cle, e.getString(cle)) } }
            if (connexion.requestMethod == "POST") {
                connexion.doOutput = true
                connexion.outputStream.use { it.write(a.optString("corps").toByteArray(Charsets.UTF_8)) }
            }
            val statut = connexion.responseCode
            val flux = if (statut >= 400) connexion.errorStream else connexion.inputStream
            val octets = flux?.use { f ->
                // Lecture bornée : une réponse démesurée est coupée
                val sortie = java.io.ByteArrayOutputStream()
                val tampon = ByteArray(8192)
                while (sortie.size() < TAILLE_MAX_REPONSE) {
                    val n = f.read(tampon)
                    if (n < 0) break
                    sortie.write(tampon, 0, n)
                }
                sortie.toByteArray()
            } ?: ByteArray(0)
            return JSONObject().put("statut", statut).put("corps", String(octets, Charsets.UTF_8))
        } catch (e: SocketTimeoutException) {
            throw IllegalStateException("L'appareil ne répond pas (délai dépassé).")
        } catch (e: java.io.IOException) {
            throw IllegalStateException("Appareil injoignable.")
        } finally {
            connexion.disconnect()
        }
    }

    // ------------------------------------------------------------------ direct
    /** Ouvre l'écran vidéo. Les identifiants de la caméra voyagent dans la demande interne à l'application (écran non exporté). */
    private fun ouvrirDirect(contexte: Context, a: JSONObject): JSONObject {
        val type = a.getString("type")
        val adresse = a.getString("adresse")
        if (type !in DirectActivity.TYPES || !Regex("^(rtsp|https?)://.+", RegexOption.IGNORE_CASE).matches(adresse)) {
            throw IllegalStateException("Ce type de flux n'est pas lisible par le téléphone seul.")
        }
        contexte.startActivity(
            Intent(contexte, DirectActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(DirectActivity.CLE_CAMERA_ID, a.optLong("camera_id", 0))
                .putExtra(DirectActivity.CLE_NOM, a.optString("nom", "Caméra"))
                .putExtra(DirectActivity.CLE_TYPE, type)
                .putExtra(DirectActivity.CLE_ADRESSE, adresse)
                .putExtra(DirectActivity.CLE_UTILISATEUR, a.optString("utilisateur"))
                .putExtra(DirectActivity.CLE_MOT_DE_PASSE, a.optString("mot_de_passe"))
                .putExtra(DirectActivity.CLE_VISAGES, a.optBoolean("detecter_visages", false))
                // Pilotage (caméra motorisée) : préparé par le site ; accepté seulement vers une adresse du réseau local
                .putExtra(DirectActivity.CLE_PILOTAGE_SERVICE, a.optString("pilotage_service").takeIf { PilotageOnvif.serviceAccepte(it) }.orEmpty())
                .putExtra(DirectActivity.CLE_PILOTAGE_JETON, a.optString("pilotage_jeton"))
                .putExtra(DirectActivity.CLE_PILOTAGE_POSITIONS, a.optJSONArray("pilotage_positions")?.toString().orEmpty())
        )
        return JSONObject().put("ouvert", true)
    }
}
