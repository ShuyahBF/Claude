package com.ouoba.polleni

import org.junit.Assert.assertEquals
import org.junit.Test

/** Taille de photo permise par la sauvegarde en ligne selon la formule. */
class PhotoLimiteTest {
    @Test fun selonLaFormule() {
        for (niveau in listOf("platinium", "libre")) assertEquals(PHOTO_GRANDE, limitePhoto(niveau))
        for (niveau in listOf("pro", "basique", "essai", "aucun", "")) assertEquals(PHOTO_STANDARD, limitePhoto(niveau))
    }
}
