package com.ouoba.polleni

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import org.json.JSONArray
import org.json.JSONObject

// ===== Ce que le parent change dans sa copie revient chez l'apprenant, sans écraser son travail =====

object Fusion {
    /** Tables que le parent peut enrichir ou corriger. Les réponses, les prises de médicaments et le journal restent à l'apprenant. */
    private val TABLES = listOf("Matiere", "Creneau", "Seance", "Cours", "Echeance", "Medicament", "Epreuve", "Question")
    private val LIENS = mapOf("matiereId" to "Matiere", "epreuveId" to "Epreuve")

    private fun JSONObject.lignes(table: String): Map<Long, JSONObject> {
        val l = getJSONObject("tables").optJSONArray(table) ?: return emptyMap()
        return (0 until l.length()).map { l.getJSONObject(it) }.associateBy { it.getLong("id") }
    }

    private fun meme(a: Any?, b: Any?) = if (a is Number && b is Number) a.toDouble() == b.toDouble() else a.toString() == b.toString()
    private fun memeLigne(a: JSONObject, b: JSONObject) = a.keys().asSequence().all { meme(a.opt(it), b.opt(it)) }

    /** Ce qui a changé entre la copie reçue (« avant ») et la copie actuelle du parent. */
    fun changements(avant: String, apres: String): JSONArray {
        val a = JSONObject(avant)
        val b = JSONObject(apres)
        val liste = JSONArray()
        TABLES.forEach { t ->
            val anciennes = a.lignes(t)
            val nouvelles = b.lignes(t)
            nouvelles.forEach { (id, ligne) ->
                val vieille = anciennes[id]
                if (vieille == null) liste.put(JSONObject().put("t", t).put("op", "ajout").put("ligne", ligne))
                else if (!memeLigne(vieille, ligne)) liste.put(JSONObject().put("t", t).put("op", "modif").put("avant", vieille).put("ligne", ligne))
            }
            anciennes.forEach { (id, ligne) -> if (id !in nouvelles) liste.put(JSONObject().put("t", t).put("op", "retrait").put("avant", ligne)) }
        }
        return liste
    }

    private fun valeur(v: ContentValues, nom: String, x: Any?) = when (x) {
        null, JSONObject.NULL -> v.putNull(nom)
        is Int -> v.put(nom, x.toLong())
        is Long -> v.put(nom, x)
        is Number -> v.put(nom, x.toDouble())
        else -> v.put(nom, x.toString())
    }

    /**
     * Applique chez l'apprenant. « ids » garde la correspondance « table:id du parent » → id chez l'apprenant, pour les envois
     * successifs faits sur la même copie. En cas de changement des deux côtés, l'apprenant garde le sien. Rend le nombre appliqué.
     */
    fun appliquer(base: Base, liste: JSONArray, ids: JSONObject): Int {
        val actuel = JSONObject(Donnees.exporter(base) { null })
        val db = base.openHelper.writableDatabase
        val changements = (0 until liste.length()).map { liste.getJSONObject(it) }.filter { it.getString("t") in TABLES }
        fun ici(t: String, id: Long) = ids.optLong("$t:$id", id)
        fun colonnes(t: String) = db.query("PRAGMA table_info(`$t`)").use { c -> buildSet { while (c.moveToNext()) add(c.getString(1)) } }
        fun existe(t: String, id: Long) = db.query("SELECT 1 FROM `$t` WHERE id = $id").use { it.moveToNext() }
        var faits = 0
        db.beginTransaction()
        try {
            // Ajouts et corrections, les matières et évaluations d'abord (les autres lignes les désignent)
            TABLES.forEach { t ->
                val connues = colonnes(t)
                changements.filter { it.getString("t") == t && it.getString("op") != "retrait" }.forEach suivant@{ c ->
                    val ligne = c.getJSONObject("ligne")
                    val idParent = ligne.getLong("id")
                    val avant = c.optJSONObject("avant")
                    val cible = if (avant == null) null else actuel.lignes(t)[ici(t, idParent)] ?: return@suivant
                    val v = ContentValues()
                    for (nom in ligne.keys()) {
                        if (nom == "id" || nom !in connues) continue
                        var x = ligne.get(nom)
                        var vieux = avant?.opt(nom)
                        LIENS[nom]?.let { lie ->
                            val brut = (x as Number).toLong()
                            x = if (brut == 0L) 0L else ici(lie, brut)
                            if (vieux is Number) vieux = ici(lie, (vieux as Number).toLong())
                            if (x != 0L && !existe(lie, x as Long)) return@suivant        // supprimé chez l'apprenant
                        }
                        // Correction : seulement les champs changés par le parent et restés tels quels chez l'apprenant
                        if (cible == null || (!meme(vieux, x) && meme(cible.opt(nom), vieux))) valeur(v, nom, x)
                    }
                    if (cible == null) {
                        // Une matière du même nom existe déjà : on s'en sert
                        val deja = if (t == "Matiere") actuel.lignes(t).values.firstOrNull { it.getString("nom").trim().equals(ligne.getString("nom").trim(), true) } else null
                        val id = deja?.getLong("id") ?: db.insert(t, SQLiteDatabase.CONFLICT_ABORT, v).also { faits++ }
                        ids.put("$t:$idParent", id)
                    } else if (v.size() > 0) {
                        faits += db.update(t, SQLiteDatabase.CONFLICT_ABORT, v, "id = ?", arrayOf<Any>(cible.getLong("id")))
                    }
                }
            }
            // Suppressions, en sens inverse ; jamais une ligne que l'apprenant a modifiée ni une matière encore utilisée
            TABLES.reversed().forEach { t ->
                changements.filter { it.getString("t") == t && it.getString("op") == "retrait" }.forEach suivant@{ c ->
                    val avant = JSONObject(c.getJSONObject("avant").toString())
                    val id = ici(t, avant.getLong("id"))
                    LIENS.forEach { (nom, lie) -> if (avant.has(nom)) avant.put(nom, ici(lie, avant.getLong(nom))) }
                    val cible = actuel.lignes(t)[id] ?: return@suivant
                    if (!memeLigne(avant.put("id", id), cible)) return@suivant
                    if (t == "Matiere" && listOf("Seance", "Cours", "Question", "Epreuve").any { u ->
                            db.query("SELECT 1 FROM `$u` WHERE matiereId = $id").use { it.moveToNext() } }) return@suivant
                    faits += db.delete(t, "id = ?", arrayOf<Any>(id))
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        base.invalidationTracker.refreshVersionsAsync()
        return faits
    }
}
