package com.ouoba.polleni

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.ouoba.polleni.ui.BoutonSupport
import com.ouoba.polleni.ui.FenetreSupport
import com.ouoba.polleni.ui.LocalSupport
import com.ouoba.polleni.ui.ThemePollen
import com.ouoba.polleni.ui.rememberSupport
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

// ===== La discussion avec le support : casque, fenêtre, réponse affichée, fenêtre rabattue =====
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class SupportTest {
    @get:Rule val regle = createComposeRule()
    private val vrai = SupportSawali.transport

    @After fun rendre() { SupportSawali.transport = vrai }

    @Test fun casqueFenetreEtReponse() {
        SupportSawali.transport = { chemin, _ ->
            200 to JSONObject(if (chemin.endsWith("etat")) """{"actif":true}""" else
                """{"non_lus":0,"requete":{"numero":"SUP-1","statut":"active"},"messages":[{"id":"1","texte":"Bonjour, je vous écoute","le":"2026-12-26T10:00:00+00:00","de":"support","auteur":"Équipe"}]}""")
        }
        regle.setContent {
            ThemePollen {
                CompositionLocalProvider(LocalSupport provides rememberSupport(false, "")) {
                    Box(Modifier.fillMaxSize()) { BoutonSupport(); FenetreSupport("", "") }
                }
            }
        }
        regle.waitUntil(10_000) { runCatching { regle.onNodeWithContentDescription("Assistance", substring = true).assertExists() }.isSuccess }
        regle.onNodeWithContentDescription("Assistance", substring = true).performClick()
        regle.waitUntil(10_000) { runCatching { regle.onNodeWithText("Bonjour, je vous écoute").assertExists() }.isSuccess }
        regle.onNodeWithText("SUP-1", substring = true).assertExists()
        regle.onNodeWithText("Votre nom").assertExists()
        regle.onNodeWithContentDescription("Rabattre la fenêtre").performClick()
        regle.onNodeWithText("Support SAWALI", substring = true).assertExists()
        regle.onNodeWithText("Bonjour, je vous écoute").assertDoesNotExist()
    }

    @Test fun uneSeuleDiscussionEtLePasseRestMasque() {
        val c = RuntimeEnvironment.getApplication()
        val m = c.getSharedPreferences("support", 0)
        m.edit().clear().putString("id_visiteur", "v".repeat(32)).putString("id_compte", "c".repeat(32)).commit()
        assertEquals("c".repeat(32), SupportSawali.identifiant(c))     // le fil du profil est conservé
        assertTrue(SupportSawali.masque(c).isNotEmpty())               // son passé ne revient pas sur la page verrouillée
        m.edit().clear().commit()
        assertEquals(SupportSawali.identifiant(c), SupportSawali.identifiant(c))
        assertEquals("", SupportSawali.masque(c))
    }
}
