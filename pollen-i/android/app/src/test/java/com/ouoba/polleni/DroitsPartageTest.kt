package com.ouoba.polleni

import android.app.Application
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

// ===== Droits selon la formule, bulletin des parents, reprise des contenus d'une classe =====
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DroitsPartageTest {
    private val vrai = BulletinParents.transport

    @After fun rendre() { BulletinParents.transport = vrai }

    @Test fun modulesSelonLaFormule() {
        val d = Droit("essai", true, essaiFin = 100, expire = 0)
        assertFalse(d.bloque(50)); assertTrue(d.bloque(101))
        assertFalse(d.permet(Module.JOURNAL, 50))
        val pro = Droit("pro", true, expire = 1000)
        assertTrue(pro.permet(Module.JOURNAL, 10)); assertTrue(pro.permet(Module.CONCENTRATION, 10)); assertFalse(pro.permet(Module.PORTEFEUILLE, 10))
        assertTrue(Droit("platinium", true, expire = 1000).permet(Module.PORTEFEUILLE, 10))
        assertTrue(pro.bloque(1001))                                     // échu, sans réseau
        assertFalse(Droit("aucun", false).bloque(10)); assertTrue(Droit().permet(Module.PORTEFEUILLE, 10))
        val lu = Droits.lire(JSONObject("""{"niveau":"pro","blocage":true,"expire_le":"2099-01-01T00:00:00+00:00","periode":"mois","quota":30,"restant":12}"""))
        assertEquals(12, lu.restant); assertTrue(lu.expire > 0)
    }

    @Test fun bulletinEtClasse() = runBlocking {
        val c = RuntimeEnvironment.getApplication() as Application
        val base = Base.ouvrir(c).acces()
        val envois = mutableListOf<String>()
        BulletinParents.transport = { methode, _, _, corps ->
            envois.add(corps ?: "")
            if (methode == "POST") 201 to JSONObject("""{"id":"b-abc","jeton":"j"}""") else 200 to JSONObject()
        }
        assertTrue(BulletinParents.publier(c, base).contains("/bulletin#b-abc."))
        assertFalse(envois.last().contains("matieres"))                   // le contenu part chiffré
        assertEquals(1, Classes.reprendreMatieres(base, """{"matieres":[{"nom":"Histoire Test","coefficient":2,"cours":[{"chapitre":"1","texte":"Les empires."}]}]}"""))
        assertEquals(0, Classes.reprendreMatieres(base, """{"matieres":[{"nom":"histoire test","cours":[{"chapitre":"1","texte":"Les empires."}]}]}"""))
        val partage = """{"matiere":"Histoire Test","questions":[{"question":"Qui ?","attendu":"X"}]}"""
        assertTrue(Classes.reprendreEvaluation(c, base, "k1", "e1", partage))
        assertFalse(Classes.reprendreEvaluation(c, base, "k1", "e1", partage))
        assertTrue(Classes.exporterMatieres(base).contains("Les empires."))
        val contenu = BulletinParents.contenu(base, setOf("evaluations"))
        val notes = contenu.getJSONArray("evaluations")
        assertEquals(1, (0 until notes.length()).count { notes.getJSONObject(it).getString("matiere") == "Histoire Test" })
        assertFalse(contenu.has("matieres"))
    }
}
