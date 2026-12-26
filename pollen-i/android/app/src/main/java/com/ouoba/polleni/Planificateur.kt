package com.ouoba.polleni

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.floor

// ===== Calcul du planning de la semaine : calculs PURS (ni écran, ni base), donc faciles à tester =====

/** Un bloc d'étude d'une heure au plus. */
data class Bloc(val jour: Int, val debut: Int, val fin: Int)

/** Deux horaires qui se chevauchent le même jour (créneau d'étude et activité bloquée). */
data class Conflit(val jour: Int, val debut: Int, val fin: Int, val activite: String)

data class Resultat(val seances: List<Seance>, val conflits: List<Conflit>, val minutesParMatiere: Map<Long, Int>)

val JOURS = listOf("Lundi", "Mardi", "Mercredi", "Jeudi", "Vendredi", "Samedi", "Dimanche")

/** 450 → « 7h30 », 420 → « 7h ». */
fun heure(minutes: Int): String = "${minutes / 60}h" + if (minutes % 60 == 0) "" else "%02d".format(minutes % 60)

fun periodeDe(debut: Int): Periode = when {
    debut < 12 * 60 -> Periode.MATIN
    debut < 18 * 60 -> Periode.APRES_MIDI
    else -> Periode.SOIR
}

/** Date du lundi de la semaine d'une date (identifie la semaine). */
fun semaineDe(date: LocalDate = LocalDate.now()): String = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toString()

/** Retire les activités bloquées des créneaux libres, puis découpe le reste en blocs d'une heure (30 minutes au minimum). */
fun decouper(creneaux: List<Creneau>): Pair<List<Bloc>, List<Conflit>> {
    val bloques = creneaux.filter { it.bloque }
    val conflits = mutableListOf<Conflit>()
    val libres = mutableListOf<Bloc>()
    for (c in creneaux.filter { !it.bloque }) {
        var morceaux = listOf(c.debut to c.fin)
        for (b in bloques.filter { it.jour == c.jour }) {
            val debut = maxOf(b.debut, c.debut)
            val fin = minOf(b.fin, c.fin)
            if (debut >= fin) continue                                   // aucun chevauchement
            conflits += Conflit(c.jour, debut, fin, b.libelle.ifBlank { "Activité" })
            morceaux = morceaux.flatMap { (d, f) -> listOf(d to minOf(f, b.debut), maxOf(d, b.fin) to f) }.filter { it.first < it.second }
        }
        morceaux.forEach { libres += Bloc(c.jour, it.first, it.second) }
    }
    // Deux créneaux libres qui se recouvrent ne sont comptés qu'une fois
    val fusion = mutableListOf<Bloc>()
    for (l in libres.sortedWith(compareBy({ it.jour }, { it.debut }))) {
        val p = fusion.lastOrNull()
        if (p != null && p.jour == l.jour && l.debut <= p.fin) fusion[fusion.lastIndex] = p.copy(fin = maxOf(p.fin, l.fin))
        else fusion += l
    }
    val blocs = fusion.flatMap { z -> (z.debut until z.fin step 60).map { Bloc(z.jour, it, minOf(it + 60, z.fin)) } }
        .filter { it.fin - it.debut >= 30 }
    return blocs to conflits
}

/** Poids d'une matière : crédits (LMD) sinon coefficient, × difficulté, × 1,25 si une séance a été manquée la semaine passée. */
fun poids(m: Matiere, semainePassee: String): Double {
    val base = if (m.credits > 0) m.credits.toDouble() else m.coefficient
    val rattrapage = if (semainePassee.isNotEmpty() && m.manqueeSemaine == semainePassee) 1.25 else 1.0
    return base.coerceAtLeast(0.5) * m.difficulte.facteur * rattrapage
}

/** Partage un nombre de blocs selon les poids : au moins 1 par matière, puis « plus fort reste ». */
fun repartir(total: Int, poids: Map<Long, Double>): Map<Long, Int> {
    if (poids.isEmpty() || total <= 0) return emptyMap()
    // Pas assez de blocs pour tout le monde : les matières les plus lourdes d'abord
    if (total <= poids.size) return poids.entries.sortedByDescending { it.value }.take(total).associate { it.key to 1 }
    val somme = poids.values.sum()
    val parts = poids.mapValues { total * it.value / somme }
    val n = parts.mapValues { maxOf(1, floor(it.value).toInt()) }.toMutableMap()
    while (n.values.sum() < total) {
        val k = parts.keys.maxBy { parts.getValue(it) - n.getValue(it) }
        n[k] = n.getValue(k) + 1
    }
    while (n.values.sum() > total) {
        val k = parts.keys.filter { n.getValue(it) > 1 }.minBy { parts.getValue(it) - n.getValue(it) }
        n[k] = n.getValue(k) - 1
    }
    return n
}

/**
 * Fabrique le planning : on prolonge la matière en cours (jusqu'à la durée maximale choisie), sinon on prend une matière
 * pas encore vue ce jour-là, les difficiles aux meilleures heures, puis celle à qui il reste la plus grande part.
 */
fun generer(matieres: List<Matiere>, creneaux: List<Creneau>, meilleure: Periode, dureeMax: Int, semainePassee: String = ""): Resultat {
    val (blocs, conflits) = decouper(creneaux)
    val quota = repartir(blocs.size, matieres.associate { it.id to poids(it, semainePassee) })
    if (quota.isEmpty()) return Resultat(emptyList(), conflits, emptyMap())
    val reste = quota.toMutableMap()
    val parId = matieres.associateBy { it.id }
    val seances = mutableListOf<Seance>()
    var longueur = 0                                                     // blocs consécutifs de la séance en cours
    for (b in blocs) {
        val p = seances.lastOrNull()
        val suite = p != null && p.jour == b.jour && p.fin == b.debut
        val id = if (suite && longueur < dureeMax && (reste[p!!.matiereId] ?: 0) > 0) {
            p.matiereId
        } else {
            val vues = seances.filter { it.jour == b.jour }.map { it.matiereId }.toSet()
            val bonneHeure = periodeDe(b.debut) == meilleure
            reste.filterValues { it > 0 }.keys.maxWithOrNull(
                compareBy<Long> { it !in vues }
                    .thenBy { if (bonneHeure) parId.getValue(it).difficulte.facteur else -parId.getValue(it).difficulte.facteur }
                    .thenBy { reste.getValue(it).toDouble() / quota.getValue(it) }
                    .thenBy { reste.getValue(it) }
                    .thenByDescending { it }
            ) ?: continue
        }
        reste[id] = reste.getValue(id) - 1
        if (suite && p!!.matiereId == id && longueur < dureeMax) {
            seances[seances.lastIndex] = p.copy(fin = b.fin)
            longueur++
        } else {
            seances += Seance(jour = b.jour, debut = b.debut, fin = b.fin, matiereId = id)
            longueur = 1
        }
    }
    val minutes = seances.groupBy { it.matiereId }.mapValues { e -> e.value.sumOf { it.fin - it.debut } }
    return Resultat(seances, conflits, minutes)
}
