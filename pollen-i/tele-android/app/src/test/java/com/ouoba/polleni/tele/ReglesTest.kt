package com.ouoba.polleni.tele

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReglesTest {
    private val base = "https://api.sawalismartsystems.com/pollen-i/tv"

    @Test fun lAdressePorteLeNomEtLaVersionDeLApplication() {
        assertEquals("$base?app=android&v=1.0.0", Regles.adresse(base, "1.0.0"))
    }

    @Test fun seuleLaTeleDePollenIEstPermise() {
        assertTrue(Regles.permise(base, base))
        assertTrue(Regles.permise("$base?app=android&v=1.0.0", base))
        assertTrue(Regles.permise("https://api.sawalismartsystems.com/pollen-i/api/tv/abc", base))
        assertFalse(Regles.permise("https://api.sawalismartsystems.com/api/admin", base))
        assertFalse(Regles.permise("https://exemple.org/pollen-i/tv", base))
        assertFalse(Regles.permise("https://api.sawalismartsystems.com.exemple.org/pollen-i/tv", base))
    }
}
