package com.ouoba.polleni

import com.ouoba.polleni.ui.lireAnnonces
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Vérifie la lecture des annonces reçues du serveur : adresses non sécurisées écartées, réponse illisible = rien.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PublicitesTest {
    @Test fun lecture() {
        val json = """{"annonces":[{"id":"a","image":"https://x/1.jpg","url":"https://x","video":false,"annonceur":"Librairie"},
            {"id":"b","image":"http://x/2.jpg"}]}"""
        assertEquals(listOf("a"), lireAnnonces(json).map { it.id })
        assertEquals(0, lireAnnonces("<html>").size)
    }
}
