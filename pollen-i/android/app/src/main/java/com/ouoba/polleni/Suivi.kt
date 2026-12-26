package com.ouoba.polleni

import android.content.Context
import android.util.Base64
import java.net.HttpURLConnection
import java.net.URL
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

// ===== Suivi des trajets par un parent =====
// Les positions partent CHIFFRÉES ; la clé est dans le lien donné au parent et n'est gardée sur aucun serveur.
// (Avec l'envoi par Liluvine, le lien passe par le serveur Pollen-i, SAWALI et WhatsApp pour être remis.)

private const val DRAPEAUX = Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING

/** Chiffre « latitude;longitude;précision » (AES-GCM) ; la page du parent sait le relire. */
fun chiffrerPosition(cle: ByteArray, p: Position, alea: ByteArray = ByteArray(12).also { SecureRandom().nextBytes(it) }): String {
    val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, SecretKeySpec(cle, "AES"), GCMParameterSpec(128, alea)) }
    val clair = "${p.latitude};${p.longitude};${p.precisionMetres}".toByteArray()
    return java.util.Base64.getEncoder().encodeToString(alea + c.doFinal(clair))
}

object Suivi {
    private val verrou = Mutex()                                     // un seul envoi à la fois
    private fun memoire(c: Context) = c.getSharedPreferences("suivi", Context.MODE_PRIVATE)

    fun actif(c: Context) = memoire(c).contains("id")
    fun acceptePar(c: Context): String = memoire(c).getString("parent", "")!!
    /** Vrai si le parent a touché « Plus tard » sur WhatsApp. */
    fun plusTard(c: Context) = memoire(c).getString("reponse", "") == "plus_tard"

    /** « non_remise » : WhatsApp a refusé de remettre l'invitation ; « remise » : arrivée ; vide : pas encore su. */
    fun remise(c: Context): String = memoire(c).getString("remise", "")!!

    fun lien(c: Context): String = memoire(c).run {
        "${BuildConfig.API_SUIVI}/suivre#${getString("id", "")}.${getString("invitation", "")}.${getString("cle", "")}"
    }

    /** Appel au serveur : rend le code de réponse et le contenu. */
    private fun appeler(methode: String, chemin: String, jeton: String = "", corps: String? = null): Pair<Int, JSONObject> {
        val c = URL(BuildConfig.API_SUIVI + chemin).openConnection() as HttpURLConnection
        c.requestMethod = methode
        c.connectTimeout = 60_000                                    // le serveur gratuit met parfois 1 minute à se réveiller
        c.readTimeout = 60_000
        c.setRequestProperty("X-Jeton", jeton)
        try {
            if (corps != null) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write(corps.toByteArray()) }
            }
            val code = c.responseCode
            val texte = (if (code < 400) c.inputStream else c.errorStream)?.use { String(it.readBytes()) } ?: ""
            return code to (runCatching { JSONObject(texte) }.getOrNull() ?: JSONObject())
        } finally {
            c.disconnect()
        }
    }

    /** Ouvre un nouveau suivi et rend le lien à envoyer au parent. */
    suspend fun creer(c: Context): String = withContext(Dispatchers.IO) {
        val (code, r) = appeler("POST", "/api/suivis")
        check(code == 201) { r.optString("detail", "Serveur indisponible ($code)") }
        val cle = ByteArray(32).also { SecureRandom().nextBytes(it) }
        memoire(c).edit().clear().putString("id", r.getString("id")).putString("jeton", r.getString("jeton"))
            .putString("invitation", r.getString("invitation")).putString("cle", Base64.encodeToString(cle, DRAPEAUX))
            .putLong("dernier", System.currentTimeMillis()).apply()      // les trajets d'avant ne sont pas envoyés
        lien(c)
    }

    /** Demande à Liluvine d'envoyer le lien sur le WhatsApp du parent. Rend le message à afficher. */
    suspend fun inviter(c: Context, telephone: String, nom: String): String = withContext(Dispatchers.IO) {
        val m = memoire(c)
        val corps = JSONObject().put("telephone", telephone).put("nom", nom.take(40))
            .put("invitation", m.getString("invitation", "")).put("cle", m.getString("cle", ""))
        val (code, r) = appeler("POST", "/api/suivis/${m.getString("id", "")}/inviter", m.getString("jeton", "")!!, corps.toString())
        if (code == 200) {
            m.edit().putString("remise", "").apply()
            suiteEnvoi { synchroniser(c); remise(c) }
        } else (r.opt("detail") as? String) ?: "Envoi impossible ($code). Utilisez « Le lien »."
    }

    const val NON_REMISE = "non_remise"

    /** Après l'envoi, le refus de WhatsApp arrive en quelques secondes : on le guette avant d'annoncer le résultat. */
    suspend fun suiteEnvoi(essais: Int = 3, pause: Long = 4_000, lire: suspend () -> String): String {
        repeat(essais) {
            delay(pause)
            when (runCatching { lire() }.getOrDefault("")) {
                NON_REMISE -> return "Invitation NON REMISE : WhatsApp a refusé de la livrer à votre parent."
                "remise" -> return "Invitation remise sur le WhatsApp de votre parent."
            }
        }
        return "Invitation envoyée. Remise pas encore confirmée : touchez « Actualiser » dans un instant."
    }

    /** Relit l'accord du parent, puis envoie les positions pas encore parties. */
    suspend fun synchroniser(c: Context) = withContext(Dispatchers.IO) {
        verrou.withLock {
            val m = memoire(c)
            val id = m.getString("id", null) ?: return@withLock
            val jeton = m.getString("jeton", "")!!
            val (code, r) = appeler("GET", "/api/suivis/$id", jeton)
            if (code == 404) { m.edit().clear().apply(); return@withLock }   // le parent a arrêté
            if (code != 200) return@withLock
            val parent = if (r.isNull("accepte_par")) "" else r.getString("accepte_par")
            m.edit().putString("parent", parent).putString("reponse", if (r.isNull("reponse")) "" else r.optString("reponse"))
                .putString("remise", r.optString("remise")).apply()
            if (parent.isEmpty()) return@withLock
            val aEnvoyer = Base.ouvrir(c).acces().positionsDepuis(m.getLong("dernier", Long.MAX_VALUE))
            if (aEnvoyer.isEmpty()) return@withLock
            val cle = Base64.decode(m.getString("cle", ""), DRAPEAUX)
            val points = JSONArray()
            aEnvoyer.forEach { points.put(JSONObject().put("quand", it.quand).put("donnees", chiffrerPosition(cle, it))) }
            val (envoi, _) = appeler("POST", "/api/suivis/$id/positions", jeton, JSONObject().put("points", points).toString())
            if (envoi == 200) m.edit().putLong("dernier", aEnvoyer.last().quand).apply()
        }
    }

    /** Arrête le suivi et efface les positions sur le serveur. Faux si le serveur n'a pas pu être joint. */
    suspend fun arreter(c: Context): Boolean = withContext(Dispatchers.IO) {
        val m = memoire(c)
        val id = m.getString("id", null) ?: return@withContext true
        val code = runCatching { appeler("DELETE", "/api/suivis/$id", m.getString("jeton", "")!!).first }.getOrDefault(0)
        if (code == 200 || code == 404) { m.edit().clear().apply(); true } else false
    }
}
