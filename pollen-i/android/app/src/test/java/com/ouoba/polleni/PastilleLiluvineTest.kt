package com.ouoba.polleni

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

// ===== La pastille de Liluvine : une copie par jour, jamais autre chose qu'une image, jamais perdue sur un échec =====
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PastilleLiluvineTest {
    private val contexte: Context = ApplicationProvider.getApplicationContext()
    private val png = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte()) + ByteArray(200) { 1 }
    private val copie get() = File(contexte.filesDir, "pastille_liluvine.png")

    @After fun ranger() { PastilleLiluvine.transport = { null }; copie.delete() }

    @Test fun une_copie_par_jour() {
        val jour = PastilleLiluvine.DUREE_MS
        assertTrue(PastilleLiluvine.aRafraichir(0, 5_000))                    // aucune copie
        assertFalse(PastilleLiluvine.aRafraichir(10_000, 10_000 + jour - 1))  // copie de moins de 24 h
        assertTrue(PastilleLiluvine.aRafraichir(10_000, 10_000 + jour))       // copie de 24 h
        assertTrue(PastilleLiluvine.aRafraichir(10_000, 5_000))               // horloge du téléphone reculée
    }

    @Test fun seule_une_image_png_est_gardee() {
        assertTrue(PastilleLiluvine.estUnePastille(png))
        assertFalse(PastilleLiluvine.estUnePastille(null))
        assertFalse(PastilleLiluvine.estUnePastille("<html>erreur</html>".toByteArray() + ByteArray(200)))
        assertFalse(PastilleLiluvine.estUnePastille(png + ByteArray(PastilleLiluvine.POIDS_MAXI)))   // trop lourde
    }

    @Test fun telechargee_puis_gardee_meme_si_le_reseau_tombe() {
        var appels = 0
        PastilleLiluvine.transport = { appels++; png }
        assertTrue(PastilleLiluvine.rafraichir(contexte, 1_000_000))
        assertTrue(copie.exists())
        // moins de 24 h plus tard : aucun nouvel appel au réseau
        assertFalse(PastilleLiluvine.rafraichir(contexte, 1_000_000 + 3_600_000))
        assertEquals(1, appels)
        // le lendemain, le réseau est en panne puis rend une page d'erreur : la copie reste
        PastilleLiluvine.transport = { null }
        assertFalse(PastilleLiluvine.rafraichir(contexte, 1_000_000 + 2 * PastilleLiluvine.DUREE_MS))
        PastilleLiluvine.transport = { "erreur du serveur".toByteArray() + ByteArray(200) }
        assertFalse(PastilleLiluvine.rafraichir(contexte, 1_000_000 + 2 * PastilleLiluvine.DUREE_MS))
        assertTrue(copie.exists())
        assertEquals(png.size.toLong(), copie.length())
    }
}
