package com.ouoba.polleni

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// ===== Compte en ligne : règle de synchronisation, chiffrement, export puis rechargement sans perte =====
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CompteTest {
    @Test fun rienNEstEcraseSansChoix() {
        assertEquals(Action.ENVOYER, decider(0, 0, true, false))
        assertEquals(Action.RECEVOIR, decider(0, 3, true, true))       // téléphone neuf
        assertEquals(Action.CHOISIR, decider(0, 3, true, false))       // première liaison, deux côtés remplis
        assertEquals(Action.RECEVOIR, decider(2, 3, false, false))
        assertEquals(Action.CHOISIR, decider(2, 3, true, false))
        assertEquals(Action.ENVOYER, decider(3, 3, true, false))
    }

    @Test fun leMotDePasseNeSuffitPasAuServeurPourLire() {
        assertEquals("22670000000", Chiffre.normaliser("70 00 00 00"))
        assertNull(Chiffre.normaliser("awa"))
        val cle = Chiffre.cle("22670000000", "motdepasse")
        assertFalse(cle.joinToString("") { "%02x".format(it) } == Chiffre.preuve("22670000000", "motdepasse"))
        assertEquals("secret", String(Chiffre.dechiffrer(cle, Chiffre.chiffrer(cle, "secret".toByteArray()))))
    }

    @Test fun exporterPuisRechargerRendLesMemesDonnees() = runBlocking(kotlinx.coroutines.Dispatchers.IO) {
        // Base en mémoire, à part : la base commune de l'application reste vide pour les autres tests
        val base = androidx.room.Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Application>(), Base::class.java).build()
        val acces = base.acces()
        acces.enregistrer(Profil(nom = "BADINI Awa", classe = "Tle", sel = "s", empreinte = "e"))
        acces.enregistrer(Matiere(nom = "Mathématiques", coefficient = 4.0))
        acces.enregistrer(Cours(matiereId = 1, fichier = "page-1.jpg", ajouteLe = 5, texte = "Les fonctions"))
        acces.enregistrer(Entree(quand = 9, contenu = "coffre:bonjour"))
        val export = Donnees.exporter(base) { it.removePrefix("coffre:") }
        assertFalse(Donnees.vide(export))
        assertEquals(listOf("page-1.jpg"), Donnees.photos(export))
        base.clearAllTables()
        acces.enregistrer(Profil(nom = "Autre", classe = "", sel = "autre", empreinte = "verrou"))
        Donnees.importer(base, export) { "coffre:$it" }
        assertEquals("Mathématiques", acces.lireMatieres().single().nom)
        val p = acces.lireProfil()!!
        assertEquals("BADINI Awa", p.nom)
        assertEquals("verrou", p.empreinte)                           // le verrou de CE téléphone reste
        assertEquals(export, Donnees.exporter(base) { it.removePrefix("coffre:") })
    }
}
