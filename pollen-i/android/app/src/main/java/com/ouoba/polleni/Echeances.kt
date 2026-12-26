package com.ouoba.polleni

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

// ===== Rappels d'échéances (inscriptions, frais de scolarité, devoirs à rendre…) : calculs purs, testés =====

enum class Frequence(val libelle: String, val mois: Int) {
    UNE_FOIS("Une seule fois", 0), HEBDOMADAIRE("Chaque semaine", 0), MENSUELLE("Chaque mois", 1),
    TRIMESTRIELLE("Chaque trimestre", 3), ANNUELLE("Chaque année", 12),
}

/** Catégories proposées ; la saisie reste libre. */
val CATEGORIES_ECHEANCE = listOf("Inscription", "Frais de scolarité", "Devoir à rendre", "Examen ou concours", "Dépôt de dossier", "Autre")

/** Date d'après, pour une échéance qui revient. « jourRef » garde le 31 quand un mois plus court l'a raccourci. */
private fun periodeSuivante(d: LocalDate, f: Frequence, jourRef: Int): LocalDate {
    if (f == Frequence.HEBDOMADAIRE) return d.plusWeeks(1)
    val m = d.withDayOfMonth(1).plusMonths(f.mois.toLong())
    return m.withDayOfMonth(minOf(jourRef, m.lengthOfMonth()))
}

/** Après « C'est fait » : la période suivante, jamais dans le passé. */
fun echeanceSuivante(d: LocalDate, f: Frequence, jourRef: Int, aujourdhui: LocalDate): LocalDate {
    var suivante = periodeSuivante(d, f, jourRef)
    while (suivante.isBefore(aujourdhui)) suivante = periodeSuivante(suivante, f, jourRef)
    return suivante
}

/** « en retard de 2 jours », « aujourd'hui », « dans 3 jours ». */
fun delaiEnClair(echeance: LocalDate, aujourdhui: LocalDate): String {
    val n = ChronoUnit.DAYS.between(aujourdhui, echeance)
    val s = if (n > 1 || n < -1) "s" else ""
    return if (n < 0) "en retard de ${-n} jour$s" else if (n == 0L) "aujourd'hui" else "dans $n jour$s"
}

/** Les alertes du prochain moment à venir : « joursAvant » jours avant, puis le jour même, à l'heure choisie. */
fun prochainesEcheances(liste: List<Echeance>, apres: LocalDateTime): List<Pair<LocalDateTime, Echeance>> {
    val toutes = liste.filter { !it.terminee }.flatMap { e ->
        val jour = LocalDate.ofEpochDay(e.jour).atStartOfDay().plusMinutes(e.minute.toLong())
        setOf(jour.minusDays(e.joursAvant.toLong()), jour).filter { it.isAfter(apres) }.map { it to e }
    }
    val premier = toutes.minOfOrNull { it.first } ?: return emptyList()
    return toutes.filter { it.first == premier }
}
