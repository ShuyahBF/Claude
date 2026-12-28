package com.ouoba.polleni

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.flow.first
import org.json.JSONObject

// ===== Ma pièce d'identité et le droit d'accès : le SERVEUR décide ; le téléphone garde la dernière réponse =====
object Identite {
    /** Remplaçable dans les tests : (contexte, méthode, chemin, corps) -> réponse. */
    internal var transport: (Context, String, String, JSONObject?) -> JSONObject = CompteEnLigne::serveur

    private fun memoire(c: Context) = c.getSharedPreferences("identite", Context.MODE_PRIVATE)

    fun etat(c: Context): JSONObject = runCatching { JSONObject(memoire(c).getString("etat", "{}")!!) }.getOrDefault(JSONObject())

    /** Faux seulement quand le serveur applique les règles et que ce compte ne les remplit pas. */
    fun admis(c: Context): Boolean = etat(c).let { !it.optBoolean("regles") || it.optBoolean("acces") }

    /** Hors du fil principal ; sans réseau, la dernière réponse reste valable. */
    fun actualiser(c: Context): JSONObject {
        if (Droits.reseau) runCatching { memoire(c).edit().putString("etat", transport(c, "GET", "/api/acces", null).toString()).apply() }
        return etat(c)
    }

    fun deposer(c: Context, type: String, nom: String, photo: ByteArray): String {
        val r = transport(c, "POST", "/api/identite", JSONObject().put("type", type).put("nom", nom.trim()).put("image", Base64.encodeToString(photo, Base64.NO_WRAP)))
        actualiser(c)
        return if (r.optString("statut") == "verifiee") "✓ Pièce validée." else "✓ Pièce envoyée : elle attend la vérification."
    }

    /** « NOM Prénom (classe) » : porté par tout message destiné à un parent. Vide tant qu'aucun nom n'est connu. */
    suspend fun apprenant(c: Context): String {
        val profil = runCatching { Base.ouvrir(c).acces().profil().first() }.getOrNull()
        val nom = etat(c).optString("nom").ifBlank { profil?.nom ?: "" }.trim()
        val classe = profil?.classe?.trim().orEmpty()
        return if (nom.isEmpty()) "" else if (classe.isEmpty()) nom else "$nom ($classe)"
    }

    /** En tête d'un message à un parent. */
    fun messageParent(apprenant: String, texte: String) = "👤 $apprenant\n$texte"
}
