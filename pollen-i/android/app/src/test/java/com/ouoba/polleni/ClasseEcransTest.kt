package com.ouoba.polleni

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.ouoba.polleni.ui.ThemePollen
import com.ouoba.polleni.ui.Application as Ecrans
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// ===== Les écrans d'un inscrit : planning, cours et évaluations, sans rien pouvoir modifier =====
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class ClasseEcransTest {
    @get:Rule val regle = createComposeRule()

    private fun attendre(texte: String) = regle.waitUntil(20_000) { regle.onAllNodesWithText(texte, substring = true).fetchSemanticsNodes().isNotEmpty() }
    private fun nombre(texte: String) = regle.onAllNodesWithText(texte).fetchSemanticsNodes().size

    @Test fun lInscritLitSansRienModifier() {
        Droits.reseau = false
        val c = ApplicationProvider.getApplicationContext<android.app.Application>()
        c.getSharedPreferences("classes_espaces", 0).edit().putString("k-abc", """{"nom":"Terminale D"}""").commit()
        Classes.transport = { _, _, _, _ -> error("hors connexion") }
        runBlocking {
            val base = Base.espace(c, "k-abc").acces()
            base.enregistrer(Profil(nom = "BADINI Awa", classe = "Terminale D", whatsapp = "", niveau = Niveau.MOYEN, sel = "s", empreinte = "e", biometrie = false))
            base.enregistrer(Matiere(nom = "SVT"))
        }
        Espaces.courant = "k-abc"; Espaces.choisi = true; Espaces.deverrouille = true
        val modele = Modele(c)
        regle.setContent { ThemePollen { Ecrans(modele) } }

        attendre("Planning De La Classe")
        assertEquals(0, nombre("Générer"))
        attendre("Classe Terminale D")
        regle.onNodeWithText("Cours").performClick()
        attendre("Cours De La Classe")
        assertEquals(0, nombre("Photographier"))
        assertEquals(0, nombre("Importer"))
        regle.onNodeWithText("Eval").performClick()
        attendre("Progression")
        assertEquals(0, nombre("Nouvelle Évaluation"))
        regle.onNodeWithText("Plus").performClick()
        attendre("Mes Classes")
        assertEquals(0, nombre("Portefeuille"))
        assertEquals(0, nombre("Journal Intime"))
        Espaces.courant = ""
    }
}
