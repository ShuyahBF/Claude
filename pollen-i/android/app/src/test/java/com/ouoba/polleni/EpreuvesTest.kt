package com.ouoba.polleni

import android.app.Application
import androidx.room.Room
import java.time.LocalDateTime
import kotlin.random.Random
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

// ===== Évaluations programmées : moment au hasard, score, bulle, et préparation en arrière-plan =====
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EpreuvesTest {
    private val vrai = Evaluation.transport

    @After fun rendre() { Evaluation.transport = vrai }

    @Test fun leMomentTombeDansLaPeriodeSuivanteEtEnJournee() {
        val alea = Random(1)
        repeat(300) {
            val apres = LocalDateTime.of(2027, 1, 1, 0, 0).plusMinutes(alea.nextLong(60 * 24 * 40))
            val h = Epreuves.prochaine(apres, Rythme.HEURE, alea)!!
            val j = Epreuves.prochaine(apres, Rythme.JOUR, alea)!!
            val s = Epreuves.prochaine(apres, Rythme.SEMAINE, alea)!!
            listOf(h, j, s).forEach { assertTrue("$apres -> $it", it.isAfter(apres) && it.hour in 7..20) }
            assertEquals(apres.toLocalDate().plusDays(1), j.toLocalDate())
            assertTrue(s.toLocalDate().dayOfWeek.value in 1..7 && s.toLocalDate() > apres.toLocalDate())
        }
        assertNull(Epreuves.prochaine(LocalDateTime.now(), Rythme.JAMAIS))
    }

    @Test fun scoreEtBulle() {
        val q = listOf(Question(id = 1, matiereId = 1, question = "a", creeLe = 0, epreuveId = 1), Question(id = 2, matiereId = 1, question = "b", creeLe = 0, epreuveId = 1),
            Question(id = 3, matiereId = 1, question = "c", creeLe = 0, epreuveId = 2))
        fun r(question: Long, quand: Long, note: Double) = Reponse(questionId = question, quand = quand, texte = "r", vocal = false, delaiSec = 1, note = note, exactitude = note, qualite = note)
        val reponses = listOf(r(1, 1, 2.0), r(1, 2, 8.0), r(3, 1, 6.0))
        val b = bilan(q.filter { it.epreuveId == 1L }, reponses)
        assertEquals(2, b.questions); assertEquals(1, b.repondues); assertEquals(8.0, b.note!!, 0.001); assertTrue(b.aTraiter)
        assertEquals(1, nombreATraiter(q, reponses))
    }

    @Test fun preparationEnArrierePlanPuisAttente() = runBlocking {
        val c = RuntimeEnvironment.getApplication() as Application
        val base = Base.ouvrir(c).acces()
        base.enregistrer(Matiere(id = 41, nom = "SVT"))
        base.enregistrer(Cours(matiereId = 41, fichier = "p", ajouteLe = 0, texte = "La cellule est l'unité de base du vivant, avec un noyau."))
        // Une question d'avant la mise à jour : elle est rangée dans sa propre évaluation
        base.enregistrer(Question(matiereId = 41, question = "Ancienne ?", creeLe = 1))
        var appels = 0
        Evaluation.transport = { _, _ -> appels++; 200 to JSONObject("""{"questions":[{"question":"Q$appels ?","attendu":"A"}]}""") }
        Epreuves.regler(c, 41, Rythme.HEURE, 3)
        Epreuves.preparer(c)
        Epreuves.preparer(c)                                    // pas encore l'heure : rien de plus
        assertEquals(1, appels)
        base.rangerQuestions()
        assertEquals(2, nombreATraiter(base.lireQuestions().filter { it.matiereId == 41L }, base.lireReponses()))
        Epreuves.preparer(c, LocalDateTime.now().plusDays(2))   // 3e évaluation
        Epreuves.preparer(c, LocalDateTime.now().plusDays(4))   // 3 en attente : Liluvine attend
        assertEquals(2, appels)
        assertTrue(Epreuves.incident(c).contains("attendent"))
        Epreuves.regler(c, 41, Rythme.JAMAIS, 3)
        assertTrue(Epreuves.programmes(c).isEmpty())
    }
}
