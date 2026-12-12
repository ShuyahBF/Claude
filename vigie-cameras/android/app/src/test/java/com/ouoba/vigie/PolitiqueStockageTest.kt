package com.ouoba.vigie

import com.ouoba.vigie.PolitiqueStockage.Image
import com.ouoba.vigie.PolitiqueStockage.MO
import com.ouoba.vigie.PolitiqueStockage.Niveau
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests des règles du stockage (calculs purs). Lancement : gradle :app:testDebugUnitTest */
class PolitiqueStockageTest {
    @Test
    fun bilan_niveaux_selon_le_seuil() {
        // 500 Mo réservés, 100 Mo utilisés, téléphone largement libre : 80 % restants → OK
        val large = PolitiqueStockage.bilan(500 * MO, 100 * MO, 10_000 * MO, 10)
        assertEquals(500 * MO, large.capacite)
        assertEquals(400 * MO, large.restant)
        assertEquals(80, large.restantPct)
        assertEquals(Niveau.OK, large.niveau)
        // 455 Mo utilisés : 9 % restants, sous le seuil de 10 % → ALERTE
        assertEquals(Niveau.ALERTE, PolitiqueStockage.bilan(500 * MO, 455 * MO, 10_000 * MO, 10).niveau)
        // Exactement 10 % restants : l'alerte part (« il reste 10 % ou moins »)
        val juste = PolitiqueStockage.bilan(500 * MO, 450 * MO, 10_000 * MO, 10)
        assertEquals(10, juste.restantPct)
        assertEquals(Niveau.ALERTE, juste.niveau)
        // 11 % restants : pas encore
        assertEquals(Niveau.OK, PolitiqueStockage.bilan(500 * MO, 445 * MO, 10_000 * MO, 10).niveau)
        // Un seuil plus haut alerte plus tôt
        assertEquals(Niveau.ALERTE, PolitiqueStockage.bilan(500 * MO, 400 * MO, 10_000 * MO, 25).niveau)
        // Plus la place d'une image → PLEIN
        assertEquals(Niveau.PLEIN, PolitiqueStockage.bilan(500 * MO, 500 * MO - 1000, 10_000 * MO, 10).niveau)
        assertEquals(Niveau.PLEIN, PolitiqueStockage.bilan(500 * MO, 600 * MO, 10_000 * MO, 10).niveau)
    }

    @Test
    fun bilan_limite_par_la_place_reelle_du_telephone() {
        // 2 Go réservés, mais le téléphone n'a plus que 50 Mo libres et Vigie en occupe 150 : capacité réelle = 200 Mo
        val b = PolitiqueStockage.bilan(2048 * MO, 150 * MO, 50 * MO, 10)
        assertEquals(200 * MO, b.capacite)
        assertEquals(50 * MO, b.restant)
        assertEquals(25, b.restantPct)
        assertEquals(Niveau.OK, b.niveau)
        // Téléphone totalement plein : PLEIN, sans division par zéro quand rien n'est encore gardé
        assertEquals(Niveau.PLEIN, PolitiqueStockage.bilan(2048 * MO, 0, 0, 10).niveau)
        assertEquals(0, PolitiqueStockage.bilan(0, 0, 0, 10).restantPct)
    }

    @Test
    fun faire_place_efface_les_plus_anciennes_seulement_ce_qu_il_faut() {
        val images = listOf(Image(3, 40, 300), Image(1, 40, 100), Image(2, 40, 200))
        // 120 occupés sur 130 : 10 de libre, besoin de 30 → une seule image à effacer, la plus ancienne
        assertEquals(listOf(1L), PolitiqueStockage.aEffacerPourFairePlace(images, 130, 30))
        // Besoin de 60 → les deux plus anciennes
        assertEquals(listOf(1L, 2L), PolitiqueStockage.aEffacerPourFairePlace(images, 130, 60))
        // La place suffit déjà : rien à effacer
        assertEquals(emptyList<Long>(), PolitiqueStockage.aEffacerPourFairePlace(images, 130, 10))
        // Image plus grande que toute la capacité : impossible
        assertNull(PolitiqueStockage.aEffacerPourFairePlace(images, 130, 131))
        // Capacité réduite après coup (espace réservé diminué) : on efface jusqu'à tenir
        assertEquals(listOf(1L, 2L), PolitiqueStockage.aEffacerPourFairePlace(images, 50, 0))
    }

    @Test
    fun images_perimees_et_alerte() {
        val jour = 24L * 3600L * 1000L
        val images = listOf(Image(1, 10, 0), Image(2, 10, 40 * jour), Image(3, 10, 69 * jour))
        assertEquals(listOf(1L), PolitiqueStockage.perimees(images, 70 * jour, 30))
        assertEquals(listOf(1L, 2L), PolitiqueStockage.perimees(images, 70 * jour, 7))
        assertEquals(emptyList<Long>(), PolitiqueStockage.perimees(images, 70 * jour, 0))
        // On ne prévient que quand le niveau s'aggrave
        assertTrue(PolitiqueStockage.alerteANotifier(Niveau.OK, Niveau.ALERTE))
        assertTrue(PolitiqueStockage.alerteANotifier(Niveau.ALERTE, Niveau.PLEIN))
        assertTrue(PolitiqueStockage.alerteANotifier(Niveau.OK, Niveau.PLEIN))
        assertFalse(PolitiqueStockage.alerteANotifier(Niveau.ALERTE, Niveau.ALERTE))
        assertFalse(PolitiqueStockage.alerteANotifier(Niveau.PLEIN, Niveau.OK))
    }

    @Test
    fun passages_de_visages() {
        val f = FiltrePassages(60_000)
        assertFalse(f.observer(1, 0))            // première détection : pas encore sûr
        assertTrue(f.observer(1, 1000))          // deuxième de suite : passage, on garde une image
        assertFalse(f.observer(2, 2000))         // la personne reste : rien de plus
        assertFalse(f.observer(0, 3000))
        assertFalse(f.observer(1, 4000))         // un trou d'une seconde ne termine pas le passage
        assertFalse(f.observer(1, 5000))
        repeat(3) { assertFalse(f.observer(0, 6000L + it * 1000)) }   // 3 observations vides : passage terminé
        assertFalse(f.observer(1, 10_000))
        assertFalse(f.observer(1, 11_000))       // nouveau passage, mais moins de 60 s après la dernière image
        repeat(3) { f.observer(0, 12_000L + it * 1000) }
        assertFalse(f.observer(1, 70_000))
        assertTrue(f.observer(1, 71_000))        // nouveau passage, plus de 60 s après : image gardée
        // Une fausse détection isolée ne compte jamais
        val g = FiltrePassages()
        assertFalse(g.observer(1, 0))
        assertFalse(g.observer(0, 1000))
        assertFalse(g.observer(1, 2000))
    }
}
