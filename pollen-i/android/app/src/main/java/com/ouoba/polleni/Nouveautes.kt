package com.ouoba.polleni

import android.content.Context
import androidx.compose.runtime.mutableIntStateOf
import org.json.JSONObject

// ===== Ce que l'enfant a apporté depuis ma dernière visite : les bulles des onglets de son espace =====
object Nouveautes {
    /** Change à chaque mise à jour des compteurs : les écrans qui le lisent se redessinent. */
    val version = mutableIntStateOf(0)

    /** Table reçue → onglet qui la montre. */
    private val ONGLETS = mapOf("Seance" to "PLANNING", "Creneau" to "PLANNING", "Matiere" to "MATIERES", "Cours" to "COURS",
        "Question" to "EVAL", "Reponse" to "EVAL", "Echeance" to "ECHEANCES", "Medicament" to "MEDICAMENTS", "Prise" to "MEDICAMENTS")

    private fun memoire(c: Context) = c.getSharedPreferences("nouveautes", Context.MODE_PRIVATE)

    /** Une ligne sans ses numéros : la même information renumérotée chez l'enfant n'est pas une nouveauté. */
    private fun contenu(ligne: JSONObject) = ligne.keys().asSequence().filter { it != "id" && !it.endsWith("Id") }.sorted()
        .joinToString("|") { "$it=" + ligne.opt(it).let { v -> if (v is Number) v.toDouble().toString() else v.toString() } }

    /** Par onglet, le nombre de lignes de « apres » absentes de « avant » (ajouts et modifications). */
    fun comparer(avant: String, apres: String): Map<String, Int> {
        val a = JSONObject(avant).getJSONObject("tables")
        val b = JSONObject(apres).getJSONObject("tables")
        val compte = mutableMapOf<String, Int>()
        ONGLETS.forEach { (table, onglet) ->
            val connues = HashMap<String, Int>()
            a.optJSONArray(table)?.let { l -> repeat(l.length()) { connues.merge(contenu(l.getJSONObject(it)), 1, Int::plus) } }
            val liste = b.optJSONArray(table) ?: return@forEach
            repeat(liste.length()) {
                val cle = contenu(liste.getJSONObject(it))
                val reste = connues[cle] ?: 0
                if (reste > 0) connues[cle] = reste - 1 else compte.merge(onglet, 1, Int::plus)
            }
        }
        return compte
    }

    fun lire(c: Context, id: String): Map<String, Int> = JSONObject(memoire(c).getString(id, "{}")!!)
        .let { o -> o.keys().asSequence().associateWith { o.getInt(it) } }

    fun total(c: Context, id: String) = lire(c, id).values.sum()

    private fun ecrire(c: Context, id: String, m: Map<String, Int>) {
        memoire(c).edit().putString(id, JSONObject(m).toString()).apply()
        version.intValue++
    }

    fun ajouter(c: Context, id: String, nouveau: Map<String, Int>) {
        if (nouveau.isEmpty()) return
        val m = lire(c, id).toMutableMap()
        nouveau.forEach { (onglet, n) -> m.merge(onglet, n, Int::plus) }
        ecrire(c, id, m)
    }

    /** L'onglet est visité : sa bulle s'efface. */
    fun vu(c: Context, id: String, onglet: String) {
        val m = lire(c, id)
        if (onglet in m) ecrire(c, id, m - onglet)
    }

    fun oublier(c: Context, id: String) { memoire(c).edit().remove(id).apply(); version.intValue++ }
}
