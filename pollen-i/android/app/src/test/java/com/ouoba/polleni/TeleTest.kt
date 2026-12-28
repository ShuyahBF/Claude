package com.ouoba.polleni

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import java.io.File
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// « Ma Télé » : ce qui est envoyé, et l'oubli d'une télé qui n'est plus reliée
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class TeleTest {
    private val c: Context = ApplicationProvider.getApplicationContext()

    @Test fun texteAvecSurlignagesOuPhotoAvecDessins() {
        val fichier = File(dossierCours(c), "p.jpg")
        fichier.outputStream().use { Bitmap.createBitmap(400, 300, Bitmap.Config.ARGB_8888).apply { eraseColor(-1) }.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        val marques = Marques().surligner(0, 7, 1).copy(traits = listOf(Trait(0, listOf(0f, 0.5f, 1f, 0.5f)))).ecrire()
        val page = Cours(matiereId = 1, fichier = "p.jpg", texte = "Bonjour à tous", marques = marques, ajouteLe = 0)

        val texte = Tele.vue(c, "Cours", page, false, 3)
        assertEquals("Bonjour à tous", texte.getString("texte"))
        assertEquals("", texte.getString("image"))
        assertEquals("[[0,7,1]]", texte.getJSONArray("surlignes").toString())
        assertEquals(3, texte.getInt("position"))

        val photo = Tele.vue(c, "Cours", page, true)
        assertEquals("", photo.getString("texte"))
        val octets = Base64.decode(photo.getString("image"), Base64.NO_WRAP)
        val image = BitmapFactory.decodeByteArray(octets, 0, octets.size)
        val trait = image.getPixel(200, 150)                                   // le trait rouge est dans l'image envoyée
        assertTrue(android.graphics.Color.red(trait) > 150 && android.graphics.Color.green(trait) < 100)
    }

    @Test fun lEcranEstRecopieSaufSurUnePagePrivee() {
        val activite = org.robolectric.Robolectric.buildActivity(android.app.Activity::class.java).setup().get()
        val vue = android.view.View(activite).apply { setBackgroundColor(android.graphics.Color.GREEN) }
        activite.setContentView(vue)
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        val ecran = Miroir.vue(listOf(activite.window.decorView))!!
        val octets = Base64.decode(ecran.getString("image"), Base64.NO_WRAP)
        val image = BitmapFactory.decodeByteArray(octets, 0, octets.size)
        assertTrue(maxOf(image.width, image.height) <= 1280)
        assertTrue(android.graphics.Color.green(image.getPixel(image.width / 2, image.height / 2)) > 150)
        Miroir.prive = 1                                                       // journal intime ouvert
        val cache = Miroir.vue(listOf(activite.window.decorView))!!
        assertEquals("", cache.getString("image"))
        assertTrue(cache.getString("texte").contains("privée"))
        Miroir.prive = 0
    }

    @Test fun uneTeleQuiNEstPlusRelieeEstOubliee() {
        Tele.transport = { _, _, chemin, _ ->
            if (chemin.endsWith("appairer")) JSONObject().put("id", "abc") else error("La télé n'est plus reliée : saisissez son nouveau code.")
        }
        Tele.appairer(c, "123 456")
        assertEquals("abc", Tele.reliee)
        assertTrue(Tele.couche)                                                // format télé par défaut
        Tele.choisirPaysage(c, false); assertFalse(Tele.couche)
        Tele.choisirPaysage(c, true)
        assertThrows(IllegalStateException::class.java) { Tele.envoyer(c, JSONObject()) }
        assertEquals("", Tele.reliee)
    }
}
