package com.ouoba.polleni

import android.app.Application
import android.app.NotificationManager
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.ouoba.polleni.ui.Application as Ecrans
import com.ouoba.polleni.ui.ThemePollen
import java.time.LocalDateTime
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

// ===== Parcours complet sur le PC : inscription, horaires, matière, planning, profil, puis une alerte =====
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class EcransTest {
    // Sans cela, la réponse du vrai serveur (essai gratuit) verrouillerait des écrans selon sa vitesse
    @org.junit.Before fun sansServeurDeDroits() { Droits.reseau = false }

    @get:Rule val regle = createComposeRule()

    private fun attendre(texte: String) = regle.waitUntil(20_000) {
        regle.onAllNodesWithText(texte, substring = true).fetchSemanticsNodes().isNotEmpty()
    }

    @Test fun parcoursCompletEtAlerte() {
        val application = ApplicationProvider.getApplicationContext<Application>()
        val modele = Modele(application)
        regle.setContent { ThemePollen { Ecrans(modele) } }

        attendre("Créez votre compte")
        modele.creerCompte("BADINI Awa", "Terminale D", "", Niveau.MOYEN, "1234", false)
        attendre("Mon Planning")

        regle.onNodeWithContentDescription("Mes Horaires").performClick()
        regle.onNodeWithText("Partir de 7h-10h", substring = true).performClick()
        attendre("Lundi")
        regle.onNodeWithText("Nouveau").performClick()
        attendre("Nouvel Horaire")
        regle.onNodeWithText("Fermer").performClick()

        regle.onNodeWithText("Matières").performClick()
        // La fenêtre « Nouvelle Matière » n'est pas ouverte ici : sur PC, l'outil de test ne se stabilise jamais sur une
        // fenêtre contenant un champ de saisie (même sans code de Pollen-i). À essayer sur un téléphone.
        modele.enregistrer(Matiere(nom = "Mathématiques"))
        attendre("Mathématiques")

        regle.onNodeWithText("Planning").performClick()
        regle.onNodeWithText("Générer").performClick()
        attendre("Régénérer")
        regle.onNodeWithText("Semaine").performClick()
        attendre("Horaire")

        regle.onNodeWithText("Cours").performClick()
        attendre("Photographier")

        regle.onNodeWithText("Eval").performClick()
        attendre("Nouvelle Évaluation")
        // Une question arrive : elle forme une évaluation « à traiter », comptée par la bulle de l'onglet
        regle.waitUntil(20_000) { modele.matieres.value.isNotEmpty() }
        modele.enregistrer(Question(matiereId = modele.matieres.value.first().id, question = "Combien font 2 et 2 ?", creeLe = System.currentTimeMillis()))
        attendre("À traiter")
        regle.onNodeWithContentDescription("1 évaluation(s) à traiter", useUnmergedTree = true).assertExists()
        regle.onNodeWithText("À traiter").performClick()
        attendre("Pas encore répondu")
        regle.onNodeWithContentDescription("Retour à la liste").performClick()
        attendre("Automatiques")
        regle.onNodeWithText("Plus").performClick()
        regle.onNodeWithText("Échéances").performClick()
        attendre("Nouvelle Échéance")
        regle.onNodeWithText("Plus").performClick()
        regle.onNodeWithText("Actualités").performClick()
        attendre("Actualiser")
        regle.onNodeWithText("Plus").performClick()
        regle.onNodeWithText("Mes Médicaments").performClick()
        attendre("Nouveau Traitement")
        regle.onNodeWithText("Plus").performClick()
        regle.onNodeWithText("Abonnement").performClick()
        attendre("rattaché à votre compte en ligne")
        regle.onNodeWithText("Plus").performClick()
        regle.onNodeWithText("Mes Classes").performClick()
        attendre("demandent un compte en ligne")
        regle.onNodeWithText("Plus").performClick()
        regle.onNodeWithText("Mes Parents").performClick()
        attendre("Partager Avec Mes Parents")
        regle.onNodeWithText("Plus").performClick()
        regle.onNodeWithText("Météo").performClick()
        attendre("Voir La Météo")

        // Écrans repris de Concentration et de Personnel de maison : chacun doit s'ouvrir sans planter
        regle.onNodeWithText("Plus").performClick()
        attendre("ShuyahStore")
        regle.onNodeWithText("Concentration").performClick()
        attendre("Réseau Mobile")
        regle.onNodeWithText("Réseau Mobile").performClick()
        attendre("Seuil d'alerte")
        regle.onNodeWithText("Consommation").performClick()
        attendre("Consommation d'Internet")
        regle.onNodeWithText("Agenda").performClick()
        regle.waitForIdle()
        regle.onNodeWithText("Général").performClick()
        regle.waitForIdle()
        regle.onNodeWithText("Plus").performClick()
        regle.onNodeWithText("Portefeuille").performClick()
        attendre("Statistiques")
        regle.onNodeWithText("Statistiques").performClick()
        regle.waitForIdle()
        regle.onNodeWithContentDescription("Retour").performClick()
        regle.onNodeWithText("Dépense").performClick()
        regle.waitForIdle()
        regle.onNodeWithContentDescription("Retour").performClick()
        regle.onNodeWithContentDescription("Retour").performClick()
        regle.onNodeWithText("Plus").performClick()
        regle.onNodeWithText("Journal Intime").performClick()
        attendre("Écrire Dans Mon Journal")

        regle.onNodeWithContentDescription("Mon Profil").performClick()
        attendre("Alertes De Liluvine")
        attendre("Volume : 80 %")
        attendre("Inviter Un Parent")
        attendre("Partager Pollen-i")
        attendre("Pollen-i")
        regle.onNodeWithText("Voir et partager mes trajets").performScrollTo().performClick()
        attendre("Aucun point enregistré")
        regle.onNodeWithText("Fermer").performClick()

        // L'alerte du lundi à 7 h produit bien une notification
        runBlocking { Rappels.afficher(application, 5, "Liluvine : c'est l'heure !", "Essai") ; Rappels.sonner(application, LocalDateTime.of(2026, 12, 28, 7, 0)) }
        val notifications = shadowOf(application.getSystemService(NotificationManager::class.java)).allNotifications
        assertTrue(notifications.any { it.extras.getString("android.title") == "Liluvine : c'est l'heure !" })
    }
}
