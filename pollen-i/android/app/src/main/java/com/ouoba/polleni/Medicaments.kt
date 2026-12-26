package com.ouoba.polleni

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

// ===== Rappels de prise de médicaments : calculs purs. Pollen-i rappelle seulement, aucun conseil médical. =====

/** « 20h30 8:00 » → « 08:00,20:30 » (6 heures au plus, sans doublon) ; null si une heure est impossible. */
fun heuresPropres(saisie: String): String? {
    val morceaux = saisie.split(' ', ',', ';').filter { it.isNotBlank() }
    val heures = morceaux.map { m ->
        val r = Regex("""(\d{1,2})[:hH](\d{2})?""").matchEntire(m.trim()) ?: return null
        val h = r.groupValues[1].toInt()
        val min = r.groupValues[2].ifEmpty { "0" }.toInt()
        if (h > 23 || min > 59) return null
        "%02d:%02d".format(h, min)
    }.distinct().sorted()
    return if (heures.isEmpty() || heures.size > 6) null else heures.joinToString(",")
}

/** La ou les prises du prochain moment à venir, entre le début et la fin du traitement. */
fun prochainesPrises(liste: List<Medicament>, apres: LocalDateTime): List<Pair<LocalDateTime, Medicament>> {
    val toutes = liste.flatMap { m ->
        m.heures.split(',').mapNotNull { h ->
            var jour = maxOf(apres.toLocalDate(), LocalDate.ofEpochDay(m.debut))
            var quand = LocalDateTime.of(jour, LocalTime.parse(h))
            if (!quand.isAfter(apres)) { jour = jour.plusDays(1); quand = quand.plusDays(1) }
            if (m.fin != 0L && jour.toEpochDay() > m.fin) null else quand to m
        }
    }
    val premier = toutes.minOfOrNull { it.first } ?: return emptyList()
    return toutes.filter { it.first == premier }
}
