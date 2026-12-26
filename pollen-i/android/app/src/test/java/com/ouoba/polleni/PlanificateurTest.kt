package com.ouoba.polleni

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDateTime

// ===== Contrôle des calculs : planning, sécurité, alertes =====
class PlanificateurTest {
    private val semaine = (1..6).flatMap { listOf(Creneau(jour = it, debut = 420, fin = 600), Creneau(jour = it, debut = 900, fin = 1020)) }
    private fun matiere(id: Long, coef: Double = 1.0) = Matiere(id = id, nom = "M$id", coefficient = coef)

    @Test fun toutLeTempsLibreEstReparti() {
        val r = generer((1L..6L).map { matiere(it) }, semaine, Periode.MATIN, 2)
        assertEquals(30 * 60, r.minutesParMatiere.values.sum())
        assertEquals(List(6) { 300 }, r.minutesParMatiere.values.toList())
    }

    @Test fun leCoefficientDonnePlusDeTemps() {
        val r = generer(listOf(matiere(1, 4.0), matiere(2, 1.0)), semaine, Periode.MATIN, 2)
        assertEquals(24 * 60, r.minutesParMatiere[1L])
        assertEquals(6 * 60, r.minutesParMatiere[2L])
    }

    @Test fun uneSeanceNeDepassePasLaDureeChoisie() {
        val r = generer(listOf(matiere(1), matiere(2), matiere(3)), semaine, Periode.MATIN, 2)
        assertTrue(r.seances.all { it.fin - it.debut <= 120 })
    }

    @Test fun lesActivitesSontRetireesEtSignalees() {
        val sport = Creneau(jour = 3, debut = 960, fin = 1080, bloque = true, libelle = "Sport")
        val r = generer(listOf(matiere(1)), semaine + sport, Periode.MATIN, 2)
        assertEquals(29 * 60, r.minutesParMatiere[1L])
        assertEquals(listOf(Conflit(3, 960, 1020, "Sport")), r.conflits)
    }

    @Test fun chaqueMatiereAAuMoinsUnBlocEtLaSommeEstExacte() {
        val n = repartir(10, mapOf(1L to 20.0, 2L to 1.0, 3L to 1.0))
        assertEquals(10, n.values.sum())
        assertTrue(n.values.all { it >= 1 })
    }

    @Test fun sansMatiereOuSansHoraireRienNEstPrevu() {
        assertTrue(generer(emptyList(), semaine, Periode.SOIR, 2).seances.isEmpty())
        assertTrue(generer(listOf(matiere(1)), emptyList(), Periode.SOIR, 2).seances.isEmpty())
    }

    @Test fun uneSeanceManqueePeseDavantageLaSemaineSuivante() {
        val m = matiere(1).copy(manqueeSemaine = "2026-12-14")
        assertEquals(poids(matiere(1), "2026-12-14") * 1.25, poids(m, "2026-12-14"), 0.001)
        assertEquals(poids(matiere(1), "2026-12-21"), poids(m, "2026-12-21"), 0.001)
    }

    @Test fun liluvineAlerteAvantAuDebutPuisALaFin() {
        val s = listOf(Seance(id = 1, jour = 1, debut = 420, fin = 600, matiereId = 1))     // lundi 7 h - 10 h
        var t = LocalDateTime.of(2026, 12, 26, 12, 0)                                       // un samedi
        val suite = List(4) { prochainesAlertes(s, 10, true, t).single().also { t = it.quand } }
        assertEquals(listOf(Moment.AVANT, Moment.DEBUT, Moment.FIN, Moment.AVANT), suite.map { it.moment })
        assertEquals(LocalDateTime.of(2026, 12, 28, 6, 50), suite[0].quand)
        assertEquals(LocalDateTime.of(2027, 1, 4, 6, 50), suite[3].quand)
    }

    @Test fun deuxAlertesDeLaMemeMinuteSonnentEnsemble() {
        val s = listOf(Seance(id = 1, jour = 1, debut = 420, fin = 480, matiereId = 1), Seance(id = 2, jour = 1, debut = 480, fin = 540, matiereId = 2))
        val a = prochainesAlertes(s, 10, true, LocalDateTime.of(2026, 12, 28, 7, 55))
        assertEquals(setOf(Moment.DEBUT, Moment.FIN), a.map { it.moment }.toSet())
    }

    @Test fun rappelAvantMinuitPourUneSeanceAZeroHeure() {
        val s = listOf(Seance(id = 1, jour = 1, debut = 0, fin = 60, matiereId = 1))
        assertEquals(LocalDateTime.of(2026, 12, 27, 23, 50), prochainesAlertes(s, 10, false, LocalDateTime.of(2026, 12, 27, 12, 0)).single().quand)
    }

    @Test fun leMotDePasseNestJamaisGardeEnClair() {
        val sel = Securite.nouveauSel()
        val p = Profil(nom = "BADINI Awa", classe = "Tle", sel = sel, empreinte = Securite.empreinte("1234", sel))
        assertNotEquals("1234", p.empreinte)
        assertTrue(Securite.verifier("1234", p))
        assertFalse(Securite.verifier("1235", p))
    }

    @Test fun lesTrajetsSontGardes30JoursEtPartagesParUnLienDeCarte() {
        assertEquals(0L, limiteConservation(30 * 86_400_000L))
        assertEquals("https://maps.google.com/?q=12.371400,-1.519700", lienCarte(12.3714, -1.5197))
    }

    @Test fun uneEcheanceQuiRevientNeTombeJamaisDansLePasse() {
        val d = java.time.LocalDate.of(2026, 1, 31)
        assertEquals(java.time.LocalDate.of(2026, 2, 28), echeanceSuivante(d, Frequence.MENSUELLE, 31, d))
        assertEquals(java.time.LocalDate.of(2026, 12, 31), echeanceSuivante(d, Frequence.MENSUELLE, 31, java.time.LocalDate.of(2026, 12, 1)))
    }

    @Test fun alerteAvantLEcheancePuisLeJourMeme() {
        val jour = java.time.LocalDate.of(2026, 12, 31)
        val e = Echeance(titre = "Frais", jour = jour.toEpochDay(), joursAvant = 3)
        assertEquals(jour.minusDays(3).atTime(8, 0), prochainesEcheances(listOf(e), jour.minusDays(10).atTime(0, 0)).single().first)
        assertEquals(jour.atTime(8, 0), prochainesEcheances(listOf(e), jour.minusDays(3).atTime(8, 0)).single().first)
        assertTrue(prochainesEcheances(listOf(e.copy(terminee = true)), jour.minusDays(10).atTime(0, 0)).isEmpty())
    }

    @Test fun lectureDUnFluxRssEtDUnFluxAtom() {
        val rss = """<?xml version="1.0" encoding="UTF-8"?><rss><channel><item><title>Résultats du bac</title><link>https://exemple.bf/bac</link>
            <description><![CDATA[<p>Les   résultats sont <b>affichés</b>.</p>]]></description><pubDate>Mon, 28 Dec 2026 08:00:00 +0000</pubDate></item></channel></rss>"""
        val a = lireFlux(rss.toByteArray()).single()
        assertEquals("Résultats du bac", a.titre)
        assertEquals("Les résultats sont affichés .", a.resume)
        assertTrue(a.publieLe > 0)
        val atom = """<feed><entry><title>Concours</title><link rel="alternate" href="https://exemple.bf/c"/><summary>Ouvert</summary></entry></feed>"""
        assertEquals("https://exemple.bf/c", lireFlux(atom.toByteArray()).single().lien)
    }

    @Test fun leRappelDeMedicamentRespecteLesDatesDuTraitement() {
        val jour = java.time.LocalDate.of(2026, 12, 28)
        val m = Medicament(nom = "Traitement", heures = "20:00,08:00", debut = jour.toEpochDay(), fin = jour.toEpochDay())
        assertEquals(jour.atTime(8, 0), prochainesPrises(listOf(m), jour.minusDays(2).atTime(0, 0)).single().first)
        assertEquals(jour.atTime(20, 0), prochainesPrises(listOf(m), jour.atTime(8, 0)).single().first)
        assertTrue(prochainesPrises(listOf(m), jour.atTime(20, 0)).isEmpty())
        assertEquals("08:00,20:30", heuresPropres("20h30 8:00, 08:00"))
        assertNull(heuresPropres("25:00"))
    }

    @Test fun laPositionChiffreePourLeParentNeSeLitPasEnClair() {
        val p = Position(quand = 1, latitude = 12.3714, longitude = -1.5197, precisionMetres = 20)
        val code = chiffrerPosition(ByteArray(32) { 7 }, p, ByteArray(12) { 1 })
        val octets = java.util.Base64.getDecoder().decode(code)
        val c = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
        c.init(javax.crypto.Cipher.DECRYPT_MODE, javax.crypto.spec.SecretKeySpec(ByteArray(32) { 7 }, "AES"), javax.crypto.spec.GCMParameterSpec(128, octets, 0, 12))
        assertEquals("12.3714;-1.5197;20", String(c.doFinal(octets, 12, octets.size - 12)))
        assertFalse(code.contains("12.37"))
    }
}
