package com.ouoba.polleni

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.ouoba.polleni.ui.EcranCompte
import com.ouoba.polleni.ui.ThemePollen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// ===== L'écran du compte s'affiche ; « Créer Mon Compte » attend l'accord du parent =====
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class EcranCompteTest {
    @get:Rule val regle = createComposeRule()

    @Test fun lEcranSAffiche() {
        regle.setContent { ThemePollen { EcranCompte() } }
        regle.onNodeWithText("Me Connecter", substring = true).assertExists()
        regle.onNodeWithText("Nouveau Compte").performClick()
        regle.onNodeWithText("Créer Mon Compte", substring = true).assertIsNotEnabled()
    }
}
