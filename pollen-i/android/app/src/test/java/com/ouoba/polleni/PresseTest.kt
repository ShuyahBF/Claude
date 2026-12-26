package com.ouoba.polleni

import java.time.ZonedDateTime
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// ===== Actualités : drapeaux, illustrations, page web, passage quotidien et pastille =====
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PresseTest {
    @Test fun drapeauxEtPays() {
        assertEquals("🇧🇫", drapeau("BF"))
        assertEquals("", drapeau(""))
        assertEquals("BF", paysDe(Source(nom = "x", adresse = "https://lefaso.net/rss")))
        assertEquals("FR", paysDe(Source(nom = "x", adresse = "https://www.exemple.fr/feed")))
        assertEquals("", paysDe(Source(nom = "x", adresse = "https://exemple.org/feed")))
        assertEquals("CI", paysDe(Source(nom = "x", adresse = "https://exemple.org/feed", pays = "CI")))
    }

    @Test fun memesMediasQueSurAuror() {
        assertEquals(19, MEDIAS_PROPOSES.size)
        assertEquals(4, CATEGORIES_PROPOSEES.size)
    }

    @Test fun illustrationSansVideo() {
        val flux = """<?xml version="1.0"?><rss><channel><item><title>Un titre</title><link>https://e.test/a</link>
            <enclosure url="https://e.test/film.mp4" type="video/mp4"/>
            <description>&lt;img src="https://e.test/photo.jpg"&gt; Texte.</description></item></channel></rss>"""
        assertEquals("https://e.test/photo.jpg", lireFlux(flux.toByteArray()).single().image)
        assertEquals("https://e.test/p.jpg", imageDePage("""<meta property="og:image" content="https://e.test/p.jpg">"""))
    }

    @Test fun pageWebSansLesMenus() {
        val page = """<nav><a href="/menu">Un lien de menu assez long pour compter</a></nav>
            <a href="/article-1">Un titre d'article suffisamment long pour être gardé</a><a href="https://ailleurs.test/x">Un autre site, titre assez long aussi</a>"""
        assertEquals(listOf("https://media.test/article-1"), extraireLiens(page, "https://media.test/").map { it.lien })
    }

    @Test fun passageEtNouveautes() {
        val midi = ZonedDateTime.parse("2026-12-27T12:00:00Z")
        assertTrue(passageDu(midi.minusDays(1).toInstant().toEpochMilli(), 6, midi))
        assertFalse(passageDu(midi.minusHours(1).toInstant().toEpochMilli(), 6, midi))
        val sources = listOf(Source(id = 1, nom = "a", adresse = "https://a.test"))
        val articles = listOf(Article("l1", 1, "t", "r", 0, premierVu = 10), Article("l2", 1, "t", "r", 0, premierVu = 30))
        assertEquals(1, nouveautes(articles, sources, 20))
        assertEquals(0, nouveautes(articles, sources, 0))
    }
}
