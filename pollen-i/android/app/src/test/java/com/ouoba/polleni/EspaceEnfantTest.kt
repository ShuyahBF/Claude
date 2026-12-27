package com.ouoba.polleni

import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

// ===== Changer d'espace dans la vraie fenêtre : les écrans doivent lire la base de l'enfant, pas la mienne =====
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EspaceEnfantTest {
    private fun matieres(s: ActivityScenario<MainActivity>): List<String> {
        var noms = emptyList<String>()
        repeat(200) {
            shadowOf(android.os.Looper.getMainLooper()).idle()
            s.onActivity { a -> noms = ViewModelProvider(a)[Modele::class.java].matieres.value.map { it.nom } }
            if (noms.isNotEmpty()) return noms
            Thread.sleep(20)
        }
        return noms
    }

    @Test fun lEspaceDeLEnfantMontreSesDonnees() {
        Droits.reseau = false
        val c = ApplicationProvider.getApplicationContext<android.app.Application>()
        runBlocking {
            Base.ouvrir(c).acces().enregistrer(Matiere(nom = "Ma matière"))
            Base.espace(c, "b-enfant0000001").acces().enregistrer(Matiere(nom = "Matière de l'enfant"))
        }
        ActivityScenario.launch(MainActivity::class.java).use { s ->
            matieres(s).let { assertEquals(true, "Ma matière" in it); assertEquals(false, "Matière de l'enfant" in it) }
            // Comme le bouton « Espace De … »
            Espaces.courant = "b-enfant0000001"
            s.onActivity { it.viewModelStore.clear(); it.recreate() }
            assertEquals(listOf("Matière de l'enfant"), matieres(s))
            val resume = runBlocking { BulletinParents.contenu(Espaces.base(c, "b-enfant0000001").acces(), setOf("matieres")) }
            assertEquals(1, resume.getJSONArray("matieres").length())
            Espaces.courant = ""
        }
        c.getSharedPreferences("suivi_parent", 0).edit().putString("id", "b-monpartage000001").commit()
        val refus = runCatching { runBlocking { Espaces.ajouter(c, "b-monpartage000001." + "a".repeat(43)) } }.exceptionOrNull()
        assertEquals(true, refus?.message?.contains("VOS données"))
        c.getSharedPreferences("suivi_parent", 0).edit().clear().commit()
    }
}
