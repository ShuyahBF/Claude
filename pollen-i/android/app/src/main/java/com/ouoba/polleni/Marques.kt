package com.ouoba.polleni

import org.json.JSONArray
import org.json.JSONObject

// ===== Surlignages, notes et dessins d'une page de cours (logique pure, gardée dans Cours.marques) =====

/** Un passage surligné : positions dans le texte de la page, couleur, note facultative. */
data class Surligne(val debut: Int, val fin: Int, val couleur: Int, val note: String = "")

/** Un trait dessiné sur la photo : points (x, y) rapportés à l'image, de 0 à 1. */
data class Trait(val couleur: Int, val points: List<Float>)

data class Marques(val surlignes: List<Surligne> = emptyList(), val traits: List<Trait> = emptyList()) {

    /** Efface le surlignage sur la zone choisie ; ce qui dépasse de la zone reste surligné. */
    fun effacer(debut: Int, fin: Int): Marques = copy(surlignes = surlignes.flatMap { s ->
        if (s.fin <= debut || s.debut >= fin) listOf(s) else listOfNotNull(
            if (s.debut < debut) s.copy(fin = debut) else null,
            if (s.fin > fin) s.copy(debut = fin) else null)
    })

    fun surligner(debut: Int, fin: Int, couleur: Int): Marques {
        if (fin <= debut) return this
        val note = surlignes.firstOrNull { it.debut < fin && it.fin > debut && it.note.isNotBlank() }?.note ?: ""
        return effacer(debut, fin).let { m -> m.copy(surlignes = (m.surlignes + Surligne(debut, fin, couleur, note)).sortedBy { it.debut }) }
    }

    /** Le surlignage touché par la sélection (ou par le curseur). */
    fun touche(debut: Int, fin: Int): Surligne? = surlignes.firstOrNull { it.debut < maxOf(fin, debut + 1) && it.fin > debut }

    fun noter(cible: Surligne, note: String): Marques = copy(surlignes = surlignes.map { if (it == cible) it.copy(note = note.trim()) else it })

    /** Le texte a été corrigé : les passages surlignés suivent les mots. */
    fun recaler(ancien: String, nouveau: String): Marques {
        if (ancien == nouveau || surlignes.isEmpty()) return this
        var avant = 0
        while (avant < ancien.length && avant < nouveau.length && ancien[avant] == nouveau[avant]) avant++
        var apres = 0
        while (apres < ancien.length - avant && apres < nouveau.length - avant && ancien[ancien.length - 1 - apres] == nouveau[nouveau.length - 1 - apres]) apres++
        fun place(p: Int) = when {
            p <= avant -> p
            p >= ancien.length - apres -> p + nouveau.length - ancien.length
            else -> p.coerceAtMost(nouveau.length - apres)
        }
        return copy(surlignes = surlignes.map { it.copy(debut = place(it.debut), fin = place(it.fin)) }.filter { it.fin > it.debut })
    }

    fun ecrire(): String {
        if (surlignes.isEmpty() && traits.isEmpty()) return ""
        val s = JSONArray(surlignes.map { JSONArray().put(it.debut).put(it.fin).put(it.couleur).put(it.note) })
        val d = JSONArray(traits.map { t -> JSONArray().put(t.couleur).apply { t.points.forEach { put(Math.round(it * 10000) / 10000.0) } } })
        return JSONObject().put("s", s).put("d", d).toString()
    }

    companion object {
        /** Une fiche illisible ne bloque jamais la lecture du cours : on repart de rien. */
        fun lire(texte: String): Marques = if (texte.isBlank()) Marques() else runCatching {
            val o = JSONObject(texte)
            val s = o.optJSONArray("s") ?: JSONArray()
            val d = o.optJSONArray("d") ?: JSONArray()
            Marques((0 until s.length()).map { i -> s.getJSONArray(i).let { Surligne(it.getInt(0), it.getInt(1), it.getInt(2), it.optString(3)) } },
                (0 until d.length()).map { i -> d.getJSONArray(i).let { l -> Trait(l.getInt(0), (1 until l.length()).map { l.getDouble(it).toFloat() }) } })
        }.getOrDefault(Marques())

        /** Étend une sélection au paragraphe entier. */
        fun paragraphe(texte: String, debut: Int, fin: Int): Pair<Int, Int> {
            val a = texte.lastIndexOf('\n', debut - 1) + 1
            val b = texte.indexOf('\n', maxOf(fin - 1, debut)).let { if (it < 0) texte.length else it }
            return a to maxOf(a, b)
        }
    }
}
