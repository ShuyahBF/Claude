package com.ouoba.polleni

import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters

// ===== Quand Liluvine doit-elle alerter ? Calculs purs, testés =====

/** Les trois moments : bientôt, c'est l'heure, c'est fini (noter la séance). */
enum class Moment { AVANT, DEBUT, FIN }

data class Alerte(val quand: LocalDateTime, val moment: Moment, val seance: Seance)

/** Prochain passage (strictement après « apres ») d'un jour et d'une minute de la semaine. */
private fun prochain(jour: Int, minute: Int, apres: LocalDateTime): LocalDateTime {
    var date = apres.toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.of(jour)))
    while (true) {
        // « minute » peut être négative (rappel avant minuit) ou dépasser 24 h : plusMinutes gère le changement de jour
        val quand = LocalDateTime.of(date, LocalTime.MIDNIGHT).plusMinutes(minute.toLong())
        if (quand.isAfter(apres)) return quand
        date = date.plusWeeks(1)
    }
}

/** Toutes les alertes du prochain moment à venir (plusieurs peuvent tomber à la même minute). */
fun prochainesAlertes(seances: List<Seance>, delaiMinutes: Int, alerteFin: Boolean, apres: LocalDateTime): List<Alerte> {
    val toutes = seances.flatMap { s ->
        listOfNotNull(
            Alerte(prochain(s.jour, s.debut - delaiMinutes, apres), Moment.AVANT, s),
            Alerte(prochain(s.jour, s.debut, apres), Moment.DEBUT, s),
            if (alerteFin) Alerte(prochain(s.jour, s.fin, apres), Moment.FIN, s) else null,
        )
    }
    val premier = toutes.minOfOrNull { it.quand } ?: return emptyList()
    return toutes.filter { it.quand == premier }
}
