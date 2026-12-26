package com.ouoba.polleni

import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

// ===== Évaluation : extraits envoyés, demande à Liluvine, progression entre la première et la dernière réponse =====
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EvaluationTest {
    private val vrai = Evaluation.transport

    @After fun rendre() { Evaluation.transport = vrai }

    private fun reponse(q: Long, quand: Long, note: Double, delai: Int) =
        Reponse(questionId = q, quand = quand, texte = "r", vocal = false, delaiSec = delai, note = note, exactitude = note, qualite = note)

    @Test fun progressionEtExtraits() {
        val p = Evaluation.progression(listOf(reponse(1, 2, 8.0, 30), reponse(1, 1, 4.0, 90), reponse(2, 1, 6.0, 50)))
        assertEquals(2, p.questions); assertEquals(3, p.tentatives)
        assertEquals(5.0, p.notePremiere, 0.001); assertEquals(7.0, p.noteDerniere, 0.001)
        assertEquals(70, p.delaiPremier); assertEquals(40, p.delaiDernier)
        assertEquals("7,5", Evaluation.note(7.5)); assertEquals("8", Evaluation.note(8.0))
        val pages = listOf(Cours(matiereId = 1, fichier = "a", ajouteLe = 0, texte = "x".repeat(9000)), Cours(matiereId = 1, fichier = "b", ajouteLe = 1, texte = "y".repeat(9000)))
        assertEquals(Evaluation.TEXTE_MAXI, Evaluation.extraits(pages, Evaluation.TEXTE_MAXI).length)
    }

    @Test fun demandeEtCorrection() {
        val recus = mutableListOf<Pair<String, JSONObject>>()
        Evaluation.transport = { chemin, corps ->
            recus.add(chemin to corps)
            200 to JSONObject(if (chemin.endsWith("questions")) """{"questions":[{"question":"Q ?","attendu":"A"}]}"""
                else """{"note":7.5,"exactitude":8,"qualite":7,"commentaire":"Bien","corrige":"C"}""")
        }
        val c = RuntimeEnvironment.getApplication()
        assertEquals("Q ?", Evaluation.questions(c, "SVT", "", "La cellule…", 3, "Tle", "Moyen", emptyList()).single().question)
        val note = Evaluation.corriger(c, "SVT", Question(matiereId = 1, question = "Q ?", creeLe = 0), "ma réponse", "", "Tle", "Moyen")
        assertEquals(7.5, note.note, 0.001)
        assertTrue(recus.all { it.second.getString("appareil").length == 32 })
    }
}
