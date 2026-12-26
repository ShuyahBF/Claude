package com.ouoba.polleni

import android.content.Context
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.util.UUID
import org.json.JSONObject

// ===== Support SAWALI (repris de auRor) : échanges avec le serveur de Pollen-i, qui relaie à SAWALI =====

data class MessageSupport(val id: String, val texte: String, val le: String, val deMoi: Boolean, val auteur: String, val systeme: Boolean)

data class FilSupport(val messages: List<MessageSupport>, val nonLus: Int, val requete: String)

object SupportSawali {
    /** Remplacé par les tests : (chemin, corps) -> (code, réponse). */
    var transport: (String, JSONObject?) -> Pair<Int, JSONObject> = ::surLeReseau

    private fun surLeReseau(chemin: String, corps: JSONObject?): Pair<Int, JSONObject> {
        val liaison = URL("${BuildConfig.API_SUIVI}$chemin").openConnection() as HttpURLConnection
        try {
            liaison.connectTimeout = 20_000
            liaison.readTimeout = 40_000
            if (corps != null) {
                liaison.requestMethod = "POST"
                liaison.doOutput = true
                liaison.setRequestProperty("Content-Type", "application/json")
                liaison.outputStream.use { it.write(corps.toString().toByteArray()) }
            }
            val code = liaison.responseCode
            val texte = (if (code < 400) liaison.inputStream else liaison.errorStream)?.use { String(it.readBytes()) } ?: ""
            return code to (runCatching { JSONObject(texte) }.getOrNull() ?: JSONObject())
        } finally {
            liaison.disconnect()
        }
    }

    private fun exiger(r: Pair<Int, JSONObject>): JSONObject {
        check(r.first in 200..299) { (r.second.opt("detail") as? String) ?: "Support SAWALI injoignable : réessayez dans un instant." }
        return r.second
    }

    private fun memoire(c: Context) = c.getSharedPreferences("support", Context.MODE_PRIVATE)

    /**
     * Identifiant aléatoire de LA discussion de ce téléphone : un seul fil côté support, avant comme après l'ouverture.
     * Version 1.12.0 (deux fils) : celui du profil est conservé, et son passé reste caché sur la page verrouillée.
     */
    @Synchronized
    fun identifiant(c: Context): String {
        memoire(c).getString("id", null)?.let { return it }
        val duProfil = memoire(c).getString("id_compte", null)
        val id = duProfil ?: memoire(c).getString("id_visiteur", null) ?: UUID.randomUUID().toString().replace("-", "")
        memoire(c).edit().putString("id", id).apply()
        if (duProfil != null) masquer(c, Instant.now().toString())
        return id
    }

    // Ce qui a été lu avec le profil ouvert ne s'affiche plus sur la page verrouillée (date du dernier de ces messages)
    fun masque(c: Context) = memoire(c).getString("masque", "")!!
    fun masquer(c: Context, jusquAu: String) = memoire(c).edit().putString("masque", jusquAu).apply()

    // Nom et numéro saisis, retenus pour la prochaine fois
    fun nom(c: Context) = memoire(c).getString("nom", "")!!
    fun contact(c: Context) = memoire(c).getString("contact", "")!!
    fun retenir(c: Context, nom: String, contact: String) = memoire(c).edit().putString("nom", nom).putString("contact", contact).apply()

    fun actif(): Boolean = runCatching { exiger(transport("/api/support/etat", null)).optBoolean("actif") }.getOrDefault(false)

    fun envoyer(visiteur: String, nom: String, contact: String, ouvert: Boolean, texte: String) {
        exiger(transport("/api/support/messages", JSONObject().put("visiteur", visiteur).put("nom", nom).put("contact", contact)
            .put("connecte", ouvert).put("texte", texte)))
    }

    fun fil(visiteur: String, nom: String, depuis: String, marquerLu: Boolean): FilSupport {
        val corps = JSONObject().put("visiteur", visiteur).put("nom", nom).put("marquer_lu", marquerLu)
        if (depuis.isNotEmpty()) corps.put("depuis", depuis)
        val r = exiger(transport("/api/support/fil", corps))
        val liste = r.optJSONArray("messages")
        val messages = (0 until (liste?.length() ?: 0)).map { i ->
            val m = liste!!.getJSONObject(i)
            MessageSupport(m.optString("id"), m.optString("texte"), m.optString("le"), m.optString("de") == "moi",
                m.optString("auteur").takeIf { it != "null" } ?: "", m.optBoolean("systeme"))
        }
        val requete = r.optJSONObject("requete")?.let { q ->
            val etat = when (q.optString("statut")) { "attente" -> "⏳ En attente du support"; "active" -> "💬 En cours"; "terminee" -> "✅ Terminée"; else -> q.optString("libelle") }
            "${q.optString("numero")} · $etat"
        } ?: ""
        return FilSupport(messages, r.optInt("non_lus"), requete)
    }
}
