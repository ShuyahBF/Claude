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

    @Test fun laTeleSuitLaPageDuTelephoneSeulementSiElleLeDemande() {
        c.getSharedPreferences("tele", 0).edit().clear().commit()
        var demande = false
        val envois = mutableListOf<String>()
        Tele.transport = { _, _, chemin, corps ->
            when {
                chemin.endsWith("appairer") -> JSONObject().put("id", "abc").put("code", "123456")
                chemin.endsWith("mienne") -> JSONObject().put("allumee", true).put("suivre", demande)
                chemin.endsWith("/ou") -> { envois += corps!!.toString(); JSONObject().put("suivre", demande) }
                else -> JSONObject()
            }
        }
        Tele.appairer(c, "123456")
        // Miroir : l'écran décrit ce qu'il montre (tri, hauteur) ; une page ouverte passe devant ; les pages privées n'envoient rien
        Tele.onglet = "MATIERES"; Tele.page = JSONObject().put("ecran", "matieres").put("tri", 2).put("sens", -1).toString(); Tele.defile = 640
        Tele.ou()!!.let { assertEquals("matieres", it.getString("ecran")); assertEquals(2, it.getInt("tri")); assertEquals(640, it.getInt("defile")) }
        Tele.onglet = "PLANNING"; Tele.page = JSONObject().put("ecran", "jour").put("jour", 3).toString()
        assertEquals("jour", Tele.ou()!!.getString("ecran"))
        Tele.onglet = "COURS"; Tele.page = JSONObject().put("ecran", "pages").put("matiere", 7).put("chapitre", "eau").toString()
        Tele.lecture = JSONObject().put("ecran", "lecture").put("page", 4).put("taille", 24).toString()
        Tele.ou()!!.let { assertEquals("lecture", it.getString("ecran")); assertEquals(7, it.getInt("matiere")); assertEquals("eau", it.getString("chapitre")) }
        Tele.question = JSONObject().put("ecran", "question").put("question", 2).toString()
        assertEquals("question", Tele.ou()!!.getString("ecran"))
        Tele.question = ""; Tele.lecture = ""; Tele.page = ""
        assertNull(Tele.ou())                                                  // écran pas encore décrit : rien ne part
        Tele.onglet = "PLUS"; assertEquals("accueil", Tele.ou()!!.getString("ecran"))
        Tele.onglet = "JOURNAL"; Tele.page = JSONObject().put("ecran", "matieres").toString()
        assertNull(Tele.ou())
        Tele.page = ""
        Tele.envoyerOu(c, JSONObject().put("ecran", "semaine"))
        assertTrue(envois.isEmpty())                                           // la télé n'a rien demandé
        demande = true; assertTrue(Tele.regarder(c)); assertTrue(Tele.suit)
        Tele.envoyerOu(c, JSONObject().put("ecran", "semaine"))
        assertEquals(1, envois.size)
        demande = false; Tele.envoyerOu(c, JSONObject().put("ecran", "semaine"))  // bascule éteinte sur la télé
        assertFalse(Tele.suit)
        Tele.oublier(c)
    }

    @Test fun lIllustrationDuParentEstRedessineeChezLEnfant() {
        val schema = JSONObject().put("titre", "L'eau").put("formes", org.json.JSONArray()).put("legende", "Le cycle")
        Platinium.garderPourEnfant(c, "parent1.jpg", schema)
        val changements = org.json.JSONArray().put(JSONObject().put("t", "Cours").put("op", "ajout").put("ligne", JSONObject().put("fichier", "parent1.jpg")))
        Platinium.joindre(c, changements)
        assertEquals("L'eau", changements.getJSONObject(0).getJSONObject("schema").getString("titre"))
        val image = java.io.File(dossierCours(c), "parent1.jpg").apply { delete() }
        Platinium.redessiner(c, changements)
        assertTrue(image.length() > 0)
        // Un nom qui sortirait du dossier des cours est refusé
        changements.getJSONObject(0).getJSONObject("ligne").put("fichier", "../hors.jpg")
        Platinium.redessiner(c, changements)
        assertFalse(java.io.File(dossierCours(c), "../hors.jpg").exists())
    }
}
