package com.ouoba.vigie

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL

/**
 * VÉRIFICATION d'une adresse : y a-t-il bien une passerelle Vigie à cet endroit ?
 *
 * On appelle « <adresse>/api/version ». Une passerelle Vigie répond par un petit texte JSON du genre :
 *     {"application":"vigie","version":"1.4.0"}
 *
 * ATTENTION : un appel réseau peut durer plusieurs secondes. Android INTERDIT de le faire sur le fil principal
 * (celui qui dessine l'écran) : verifier() doit donc être appelée depuis un fil secondaire (voir AdresseActivity).
 * Pour un développeur WinDev : c'est comme lancer le traitement avec ThreadExécute pour ne pas figer la fenêtre.
 */
object VerificationPasserelle {
    /** Délai maximal d'attente : 6 secondes (6 000 millisecondes). */
    private const val DELAI_MS = 6000

    /** Taille maximale lue dans la réponse : la vraie réponse fait quelques dizaines de caractères. */
    private const val TAILLE_MAX = 64 * 1024

    /** Les résultats possibles de la vérification (un seul à la fois). */
    sealed class Resultat {
        /** C'est bien une passerelle Vigie ; « version » est son numéro (null si elle ne le donne pas). */
        data class Trouvee(val version: String?) : Resultat()

        /** Rien ne répond à cette adresse (PC éteint, mauvaise adresse, autre réseau Wi-Fi…). */
        object Injoignable : Resultat()

        /** La machine existe peut-être, mais n'a pas répondu dans le délai. */
        object DelaiDepasse : Resultat()

        /** Un serveur a répondu, mais ce n'est pas une passerelle Vigie ; « code » = code HTTP reçu s'il n'était pas 200. */
        data class PasVigie(val code: Int?) : Resultat()
    }

    /**
     * Interroge « <adresse>/api/version » et rend le résultat. Ne lève jamais d'erreur : tout problème devient un Resultat.
     * À appeler HORS du fil principal.
     */
    fun verifier(adresse: String): Resultat {
        var connexion: HttpURLConnection? = null
        try {
            // 1. Préparer l'appel GET, avec le délai de 6 secondes (pour se connecter, puis pour recevoir la réponse)
            connexion = URL("$adresse/api/version").openConnection() as HttpURLConnection
            connexion.requestMethod = "GET"
            connexion.connectTimeout = DELAI_MS
            connexion.readTimeout = DELAI_MS
            connexion.useCaches = false
            // Ne pas suivre une redirection vers une autre adresse : une passerelle Vigie répond directement
            connexion.instanceFollowRedirects = false
            connexion.setRequestProperty("Accept", "application/json")

            // 2. Lire le code de la réponse : 200 = tout va bien ; autre chose = ce n'est pas la réponse attendue
            val code = connexion.responseCode
            if (code != HttpURLConnection.HTTP_OK) return Resultat.PasVigie(code)

            // 3. Lire le texte de la réponse (en UTF-8), sans dépasser la taille maximale
            val texte = connexion.inputStream.use { flux ->
                val tampon = ByteArray(TAILLE_MAX)
                var total = 0
                while (total < TAILLE_MAX) {
                    val lus = flux.read(tampon, total, TAILLE_MAX - total)
                    if (lus < 0) break
                    total += lus
                }
                String(tampon, 0, total, Charsets.UTF_8)
            }

            // 4. Analyser le JSON : il doit contenir "application":"vigie"
            val json = try {
                JSONObject(texte)
            } catch (e: Exception) {
                // La réponse n'est pas du JSON (page web d'un autre serveur, box Internet…)
                return Resultat.PasVigie(null)
            }
            if (!json.optString("application").equals("vigie", ignoreCase = true)) return Resultat.PasVigie(null)

            // 5. Lire le numéro de version (texte ou nombre) ; absent = null
            val version = json.opt("version")?.takeIf { it != JSONObject.NULL }?.toString()?.takeIf { it.isNotBlank() }
            return Resultat.Trouvee(version)
        } catch (e: SocketTimeoutException) {
            // Délai de 6 secondes dépassé
            return Resultat.DelaiDepasse
        } catch (e: IOException) {
            // Connexion refusée, machine inconnue, pas de réseau…
            return Resultat.Injoignable
        } catch (e: Exception) {
            // Adresse mal formée ou autre erreur inattendue : pour l'utilisateur, l'adresse n'est pas joignable
            return Resultat.Injoignable
        } finally {
            // Dans tous les cas, fermer la connexion
            connexion?.disconnect()
        }
    }
}
