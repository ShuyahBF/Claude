package com.ouoba.polleni

import android.content.Context
import android.provider.Settings
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.time.OffsetDateTime
import java.util.UUID
import org.json.JSONObject

// ===== Droits de l'apprenant : essai, formule, modules ouverts. Le SERVEUR décide ; le téléphone garde la dernière réponse =====

enum class Module { JOURNAL, CONCENTRATION, PORTEFEUILLE }

data class Droit(
    val niveau: String = "",          // « essai », « basique », « pro », « platinium », « libre », « aucun » ; vide = jamais demandé
    val blocage: Boolean = false,     // faux tant qu'on ne peut pas payer : rien n'est alors retiré
    val essaiFin: Long = 0,
    val expire: Long = 0,
    val periode: String = "semaine",
    val quota: Int = 10,
    val restant: Int = 10,
) {
    /** Niveau à l'instant donné, même sans réseau : un essai ou un abonnement échu ne dure pas tout seul. */
    fun niveauA(maintenant: Long): String = when {
        niveau in listOf("basique", "pro", "platinium") && expire > 0 && maintenant > expire -> if (maintenant < essaiFin) "essai" else "aucun"
        niveau == "essai" && maintenant >= essaiFin -> "aucun"
        else -> niveau
    }

    fun bloque(maintenant: Long) = blocage && niveauA(maintenant) == "aucun"

    fun permet(module: Module, maintenant: Long): Boolean = !blocage || when (niveauA(maintenant)) {
        "platinium", "libre", "" -> true
        "pro" -> module != Module.PORTEFEUILLE
        else -> false                                      // essai et basique
    }
}

object Droits {
    private fun memoire(c: Context) = c.getSharedPreferences("droits", Context.MODE_PRIVATE)

    /** Identifiant tiré au hasard à l'installation. */
    fun appareil(c: Context): String = c.getSharedPreferences("ocr", Context.MODE_PRIVATE).run {
        getString("appareil", null) ?: UUID.randomUUID().toString().replace("-", "").also { edit().putString("appareil", it).apply() }
    }

    /** Empreinte stable du téléphone (réinstaller ne relance pas l'essai) ; seul ce résumé illisible est envoyé. */
    fun empreinte(c: Context): String {
        val id = Settings.Secure.getString(c.contentResolver, Settings.Secure.ANDROID_ID) ?: return ""
        return MessageDigest.getInstance("SHA-256").digest("polleni:$id".toByteArray()).take(16).joinToString("") { "%02x".format(it) }
    }

    /** L'heure du téléphone ne recule jamais pour nous (protège contre une date changée à la main). */
    fun maintenant(c: Context): Long {
        val vu = maxOf(System.currentTimeMillis(), memoire(c).getLong("vu", 0))
        memoire(c).edit().putLong("vu", vu).apply()
        return vu
    }

    private fun instant(iso: String) = runCatching { OffsetDateTime.parse(iso).toInstant().toEpochMilli() }.getOrDefault(0L)

    fun lire(o: JSONObject) = Droit(o.optString("niveau"), o.optBoolean("blocage"), instant(o.optString("essai_fin")), instant(o.optString("expire_le")),
        o.optString("periode", "semaine"), o.optInt("quota", 10), o.optInt("restant", 10))

    // Dans l'espace d'un enfant, ce sont SES droits qui comptent (le suivi est gratuit pour le parent)
    private fun cleReponse() = if (!Espaces.enfant()) "reponse" else "reponse-${Espaces.courant}"

    fun courant(c: Context): Droit = memoire(c).getString(cleReponse(), null)?.let { runCatching { lire(JSONObject(it)) }.getOrNull() } ?: Droit()

    /** Les droits du propriétaire du téléphone, quel que soit l'espace affiché. */
    fun miens(c: Context): Droit = memoire(c).getString("reponse", null)?.let { runCatching { lire(JSONObject(it)) }.getOrNull() } ?: Droit()

    /** Un abonnement en cours, quelle que soit la formule : le sien, ou celui de l'enfant suivi. L'essai ne compte pas. */
    fun abonne(c: Context): Boolean {
        val maintenant = maintenant(c)
        return memoire(c).all.filterKeys { it.startsWith("reponse") }.values.any { texte ->
            val d = runCatching { lire(JSONObject(texte as String)) }.getOrNull() ?: return@any false
            d.niveauA(maintenant) in listOf("basique", "pro", "platinium", "libre")
        }
    }

    fun garder(c: Context, reponse: JSONObject) = memoire(c).edit().putString(cleReponse(), reponse.toString()).apply()

    /** Demande les droits au serveur (hors du fil principal). Sans réseau : la dernière réponse reste valable. */
    /** Coupé dans les essais d'écrans : ils ne doivent pas dépendre du vrai serveur. */
    internal var reseau = true

    fun actualiser(c: Context): Droit {
        if (!reseau) return courant(c)
        if (Espaces.enfant()) {
            runCatching {
                val (code, reponse) = BulletinParents.transport("GET", "/api/bulletins/${Espaces.courant}/droits", Espaces.acces(c), null)
                if (code == 200) garder(c, reponse)
            }
            return courant(c)
        }
        runCatching {
            val liaison = URL("${BuildConfig.API_SUIVI}/api/droits?appareil=${appareil(c)}&empreinte=${empreinte(c)}").openConnection() as HttpURLConnection
            try {
                liaison.connectTimeout = 60_000
                liaison.readTimeout = 60_000
                CompteEnLigne.jeton(c)?.let { liaison.setRequestProperty("X-Jeton", it) }
                if (liaison.responseCode == 200) garder(c, JSONObject(liaison.inputStream.use { String(it.readBytes()) }))
            } finally {
                liaison.disconnect()
            }
        }
        return courant(c)
    }
}
