package com.ouoba.polleni

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// ===== Surlignages : découpage, correction du texte, relecture =====
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MarquesTest {
    private val texte = "Le soleil chauffe.\nL'eau s'évapore."

    @Test fun surlignerPuisEffacerUnMorceau() {
        val m = Marques().surligner(0, 18, 0).effacer(3, 9)
        assertEquals(listOf(0 to 3, 9 to 18), m.surlignes.map { it.debut to it.fin })
    }

    @Test fun leSurlignageSuitLeTexteCorrige() {
        val debut = texte.indexOf("évapore")
        val corrige = "Le grand soleil chauffe.\nL'eau s'évapore."
        val s = Marques().surligner(debut, debut + 7, 1).recaler(texte, corrige).surlignes.single()
        assertEquals("évapore", corrige.substring(s.debut, s.fin))
    }

    @Test fun relectureEtParagraphe() {
        val m = Marques().surligner(0, 2, 2).let { it.noter(it.surlignes.single(), "important") }.copy(traits = listOf(Trait(1, listOf(0f, 0.5f, 1f, 0.25f))))
        assertEquals(m, Marques.lire(m.ecrire()))
        assertEquals(Marques(), Marques.lire("abîmé"))
        assertEquals(19 to texte.length, Marques.paragraphe(texte, 22, 25))
        assertEquals(0 to 18, Marques.paragraphe(texte, 3, 9))
    }
}
