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

    private fun ecranAffiche(): android.view.View {
        val activite = org.robolectric.Robolectric.buildActivity(android.app.Activity::class.java).setup().get()
        activite.setContentView(android.view.View(activite).apply { setBackgroundColor(android.graphics.Color.GREEN) })
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        return activite.window.decorView
    }

    @Test fun laTeleSuitLOngletEtCacheLesPagesPrivees() {
        val vue = ecranAffiche()
        Miroir.page = "PLANNING"
        assertEquals("PLANNING|", Miroir.preparer(listOf(vue))!!.first)
        Miroir.premierPlan = JSONObject().put("texte", "Question ?")
        assertEquals("Question ?", Miroir.preparer(listOf(vue))!!.second(c).getString("texte"))
        Miroir.prive = 1                                                       // journal intime ouvert : rien d'autre ne part
        val cache = Miroir.preparer(listOf(vue))!!.second(c).toString()
        assertTrue(cache.contains("privée") && !cache.contains("Question"))
        Miroir.prive = 0; Miroir.premierPlan = null; Miroir.page = "CLASSES"   // autre page : recopiée en image
        assertTrue(Miroir.preparer(listOf(vue))!!.second(c).getString("image").isNotEmpty())
        Miroir.page = ""
    }

    @Test fun lePlanningEtLesMatieresDeviennentDesCartes(): Unit = kotlinx.coroutines.runBlocking {
        val base = Base.ouvrir(c).acces()
        base.enregistrer(Matiere(nom = "Maths", coefficient = 4.0))
        val maths = base.lireMatieres().last { it.nom == "Maths" }.id
        base.enregistrer(Seance(jour = 1, debut = 480, fin = 540, matiereId = maths))
        val planning = Fiches.pour(base, "PLANNING", java.time.LocalDate.of(2026, 12, 28))
        val lundi = planning.getJSONArray("cartes").getJSONObject(0)
        assertEquals("Lundi ⭐ aujourd'hui", lundi.getString("titre"))
        assertEquals("8h Maths", lundi.getJSONArray("lignes").getString(0))
        assertTrue(Fiches.pour(base, "MATIERES").toString().contains("Coefficient 4"))
        assertTrue(Fiches.pour(base, "EVAL").toString().contains("Aucune évaluation"))
    }

    @Test fun leCodeEstGardeEtLaTeleRetrouvee() {
        c.getSharedPreferences("tele", 0).edit().clear().commit()
        Tele.transport = { _, methode, chemin, _ ->
            when {
                chemin.endsWith("appairer") -> JSONObject().put("id", "abc").put("code", "123456")
                chemin.endsWith("mienne") -> JSONObject().put("id", "abc").put("code", "123456").put("allumee", true)
                methode == "PUT" -> error("La télé n'est plus reliée : saisissez son code.")
                else -> JSONObject()
            }
        }
        Tele.appairer(c, "123 456")
        assertEquals("123456", Tele.code)
        assertTrue(Tele.diffuse)
        Tele.choisirActif(c, false); assertFalse(Tele.diffuse)
        Tele.oublier(c); assertEquals("", Tele.reliee)
        Tele.retrouver(c)                                                      // nouveau téléphone : la télé vient du compte
        assertEquals("abc", Tele.reliee)
        assertThrows(IllegalStateException::class.java) { Tele.envoyer(c, JSONObject()) }
        assertEquals("", Tele.reliee)
    }
}
