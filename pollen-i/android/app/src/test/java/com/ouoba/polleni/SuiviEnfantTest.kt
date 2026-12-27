package com.ouoba.polleni

import android.app.Application
import androidx.room.Room
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

// ===== L'apprenant partage, le parent travaille sur la copie, ses apports reviennent sans écraser =====
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SuiviEnfantTest {
    private val vrai = BulletinParents.transport

    @After fun rendre() { BulletinParents.transport = vrai }

    /** Un petit serveur en mémoire. */
    private fun serveur() {
        var donnees = ""
        var maj = 0
        val retours = mutableListOf<JSONObject>()
        BulletinParents.transport = { methode, chemin, _, corps ->
            val o = corps?.let { JSONObject(it) }
            when {
                methode == "POST" && chemin == "/api/bulletins" -> 201 to JSONObject().put("id", "b-abcdefghij1234").put("jeton", "j")
                chemin.endsWith("/photos") -> 200 to JSONObject().put("photos", JSONArray())
                methode == "POST" -> { retours.add(JSONObject().put("n", retours.size + 1).put("donnees", o!!.getString("donnees"))); 201 to JSONObject() }
                chemin.contains("/retour?") -> { retours.clear(); 200 to JSONObject() }
                chemin.endsWith("/retour") -> 200 to JSONObject().put("retours", JSONArray(retours))
                methode == "PUT" -> { donnees = o!!.getString("donnees"); maj++; 200 to JSONObject() }
                else -> 200 to JSONObject().put("donnees", donnees).put("maj", "$maj")
            }
        }
    }

    @Test fun allerRetour() = runBlocking {
        val c = RuntimeEnvironment.getApplication() as Application
        serveur()
        fun memoire() = Room.inMemoryDatabaseBuilder(c, Base::class.java).allowMainThreadQueries().build()
        val enfant = memoire()
        val parent = memoire()
        enfant.acces().enregistrer(Matiere(nom = "SVT"))
        val svt = enfant.acces().lireMatieres().first().id
        enfant.acces().remplacerPlanning(listOf(Seance(jour = 1, debut = 600, fin = 660, matiereId = svt)))
        PartageSuivi.synchroniser(c, enfant)
        // Ici les deux téléphones partagent la même mémoire : le « parent » n'a pas de partage à lui
        val id = Espaces.ajouter(c, PartageSuivi.lien(c), parent, monPartage = "")
        assertEquals("SVT", parent.acces().lireMatieres().single().nom)

        // Le parent corrige le planning, ajoute une matière et des questions
        parent.acces().enregistrer(parent.acces().lireSeances().single().copy(debut = 720, fin = 780))
        parent.acces().enregistrer(Matiere(nom = "Histoire"))
        val histoire = parent.acces().lireMatieres().first { it.nom == "Histoire" }.id
        parent.acces().creerEpreuve(histoire, 5L, listOf(Question(matiereId = histoire, question = "Qui ?", creeLe = 5L)))
        // Pendant ce temps, l'apprenant ajoute aussi une matière (même numéro que celle du parent)
        enfant.acces().enregistrer(Matiere(nom = "Anglais"))
        assertTrue(Espaces.actualiser(c, id, parent).contains("envoyés"))

        assertTrue(PartageSuivi.synchroniser(c, enfant) > 0)
        assertEquals(setOf("SVT", "Anglais", "Histoire"), enfant.acces().lireMatieres().map { it.nom }.toSet())
        assertEquals(720, enfant.acces().lireSeances().single().debut)
        val chezEnfant = enfant.acces().lireMatieres().first { it.nom == "Histoire" }.id
        val question = enfant.acces().lireQuestions().single()
        assertEquals(chezEnfant, question.matiereId)
        assertTrue(question.epreuveId > 0)

        // Le parent reçoit la version fusionnée, sans doublon
        Espaces.actualiser(c, id, parent)
        assertEquals(3, parent.acces().lireMatieres().size)
        assertEquals(1, parent.acces().lireQuestions().size)

        // Les réponses et les notes de l'apprenant arrivent chez le parent (évaluations et progression)
        enfant.acces().enregistrer(Reponse(questionId = question.id, quand = 10L, texte = "Moi", vocal = false, delaiSec = 5, note = 7.0, exactitude = 7.0, qualite = 7.0))
        PartageSuivi.synchroniser(c, enfant)
        Espaces.actualiser(c, id, parent)
        assertEquals(7.0, parent.acces().lireReponses().single().note, 0.0)
        val bulletin = BulletinParents.contenu(parent.acces(), setOf("cours", "evaluations"))
        assertEquals(1, bulletin.getJSONArray("progression").length())

        // Changement des deux côtés au même endroit : celui de l'apprenant reste
        parent.acces().enregistrer(parent.acces().lireSeances().single().copy(debut = 800))
        enfant.acces().enregistrer(enfant.acces().lireSeances().single().copy(debut = 900))
        Espaces.actualiser(c, id, parent)
        PartageSuivi.synchroniser(c, enfant)
        assertEquals(900, enfant.acces().lireSeances().single().debut)
    }

    // Les bulles de l'espace enfant : ajouts et modifications comptés par onglet, une renumérotation ne compte pas
    @Test fun ajoutsEtModificationsParOnglet() {
        val avant = """{"tables":{"Matiere":[{"id":1,"nom":"SVT","coefficient":2}],"Seance":[{"id":1,"jour":1,"statut":"PREVUE","matiereId":1}]}}"""
        val apres = """{"tables":{"Matiere":[{"id":9,"nom":"SVT","coefficient":2.0},{"id":10,"nom":"Chimie","coefficient":1}],
            "Seance":[{"id":4,"jour":1,"statut":"FAITE","matiereId":9}],"Echeance":[{"id":1,"titre":"Devoir"}]}}"""
        assertEquals(mapOf("MATIERES" to 1, "PLANNING" to 1, "ECHEANCES" to 1), Nouveautes.comparer(avant, apres))
    }
}
