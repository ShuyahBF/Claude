package com.ouoba.polleni.portefeuille

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Montants et dates à la française. */
object Calculs {
    fun francs(montant: Long): String = "%,d".format(montant).replace(',', ' ').replace(' ', ' ') + " FCFA"

    private val FORMAT_FR = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    /** « 11/11/2026 » (affichage JJ/MM/AAAA, stockage AAAA-MM-JJ). */
    fun dateFr(d: LocalDate): String = d.format(FORMAT_FR)
    fun dateFr(iso: String?): String = iso?.let { try { dateFr(LocalDate.parse(it)) } catch (e: Exception) { it } } ?: "—"
    /** « mercredi 11 novembre 2026 » */
    fun dateLongue(d: LocalDate): String = d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.FRENCH) + " " + d.dayOfMonth + " " +
        d.month.getDisplayName(TextStyle.FULL, Locale.FRENCH) + " " + d.year
    /** « novembre 2026 » */
    fun moisLong(m: YearMonth): String = m.month.getDisplayName(TextStyle.FULL, Locale.FRENCH) + " " + m.year
}
