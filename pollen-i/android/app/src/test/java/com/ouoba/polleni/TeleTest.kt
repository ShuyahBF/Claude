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

    @Test fun laTeleRecoitDeQuoiReviserSansSoufflerLesCorrections(): Unit = kotlinx.coroutines.runBlocking {
        val base = Base.ouvrir(c).acces()
        base.enregistrer(Matiere(nom = "Sciences", coefficient = 2.0))
        val sciences = base.lireMatieres().last { it.nom == "Sciences" }.id
        base.enregistrer(Seance(jour = 3, debut = 480, fin = 540, matiereId = sciences))
        java.io.File(dossierCours(c), "eau.jpg").apply { parentFile!!.mkdirs() }.outputStream().use {
            android.graphics.Bitmap.createBitmap(40, 60, android.graphics.Bitmap.Config.ARGB_8888).compress(android.graphics.Bitmap.CompressFormat.JPEG, 80, it)
        }
        base.enregistrer(Cours(matiereId = sciences, chapitre = "L'eau", fichier = "eau.jpg", ajouteLe = 1, texte = "Le cycle de l'eau"))
        base.enregistrer(Question(matiereId = sciences, question = "Qu'est-ce que la pluie ?", attendu = "SECRET-ATTENDU", creeLe = 1))

        val (contenu, photos) = Tele.dossier(c, base)
        assertEquals("Le cycle de l'eau", contenu.getJSONArray("cours").getJSONObject(0).getString("texte"))
        assertEquals(3, contenu.getJSONArray("planning").getJSONObject(0).getInt("jour"))
        assertFalse(contenu.toString().contains("SECRET-ATTENDU"))
        assertTrue(photos.values.single()().isNotEmpty())

        val appels = mutableListOf<String>()
        Tele.transport = { _, methode, chemin, corps ->
            appels += "$methode $chemin"
            when {
                chemin.endsWith("appairer") -> JSONObject().put("id", "abc").put("code", "123456")
                chemin.endsWith("dossier") -> JSONObject().put("manquantes", corps!!.getJSONArray("images"))
                else -> JSONObject()
            }
        }
        Tele.appairer(c, "123456")
        assertTrue(Tele.synchroniser(c, base))
        assertTrue(appels.any { it.startsWith("PUT /api/tv/abc/image/p") })
        assertFalse(Tele.synchroniser(c, base))                                // rien de changé : rien ne repart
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
        Tele.choisirActif(c, true)
        assertThrows(IllegalStateException::class.java) { kotlinx.coroutines.runBlocking { Tele.synchroniser(c, Base.ouvrir(c).acces()) } }
        assertEquals("", Tele.reliee)
    }

    @Test fun leTelephoneNEnvoieSonEcranQueSiLaTeleLeDemande() {
        c.getSharedPreferences("tele", 0).edit().clear().commit()
        var demande = false
        val appels = mutableListOf<String>()
        Tele.transport = { _, methode, chemin, _ ->
            appels += "$methode $chemin"
            when {
                chemin.endsWith("appairer") -> JSONObject().put("id", "abc").put("code", "123456")
                chemin.endsWith("mienne") -> JSONObject().put("allumee", true).put("suivre", demande)
                chemin.endsWith("vue") -> JSONObject().put("suivre", demande).put("allumee", true)
                else -> JSONObject()
            }
        }
        Tele.appairer(c, "123456")
        assertTrue(Tele.regarder(c)); assertFalse(Tele.suit)
        demande = true
        Tele.regarder(c); assertTrue(Tele.suit)
        assertTrue(Tele.envoyer(c, JSONObject().put("titre", "Essai")))
        demande = false                                                        // case décochée sur la télé
        assertFalse(Tele.envoyer(c, JSONObject())); assertFalse(Tele.suit)
        demande = true; Tele.regarder(c)
        Tele.arreterSuivi(c)                                                   // « Arrêter » sur le téléphone
        assertFalse(Tele.suit); assertEquals("PUT /api/tv/abc/suivre", appels.last())
        Tele.choisirActif(c, false)
        assertFalse(Tele.envoyer(c, JSONObject()))
        Tele.oublier(c)
    }
}
