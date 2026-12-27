package com.ouoba.polleni

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// ===== Aller-retour d'une classe : le créateur publie, l'inscrit reçoit, répond, et sa progression remonte =====
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ClasseEspaceTest {
    @Test fun publierRecevoirRepondre() = runBlocking {
        val c = ApplicationProvider.getApplicationContext<android.app.Application>()
        fun base() = Room.inMemoryDatabaseBuilder(c, Base::class.java).allowMainThreadQueries().build()
        var contenu = ""; var maj = ""; var tour = 0; var progres: JSONObject? = null
        Classes.transport = { _, methode, chemin, corps ->
            when {
                methode == "PUT" && chemin.endsWith("/contenu") -> { contenu = corps!!.getString("contenu"); maj = "v${++tour}"; JSONObject() }
                chemin.contains("/contenu") -> JSONObject().put("nom", "Terminale D").put("contenu", contenu).put("maj", maj)
                else -> { progres = corps; JSONObject() }
            }
        }
        val createur = base()
        ClasseEspaces.ouvrir(c, "abc", "Terminale D", admin = true, base = createur)
        assertEquals("", contenu)                                       // classe encore vide : rien n'est publié
        createur.acces().enregistrer(Matiere(nom = "SVT", coefficient = 4.0))
        val matiere = createur.acces().lireMatieres().single().id
        createur.acces().enregistrer(Cours(matiereId = matiere, chapitre = "La cellule", fichier = "page-1.jpg", texte = "La cellule est une unité.", ajouteLe = 1L))
        createur.acces().creerEpreuve(matiere, 1L, listOf(Question(matiereId = matiere, question = "Qu'est-ce qu'une cellule ?", creeLe = 1L)))
        ClasseEspaces.synchroniser(c, "a-abc", createur)
        assertEquals(1, tour)

        val eleve = base()
        ClasseEspaces.ouvrir(c, "abc", "Terminale D", admin = false, base = eleve)
        assertEquals("SVT", eleve.acces().lireMatieres().single().nom)
        assertEquals("La cellule est une unité.", eleve.acces().lireCours().single().texte)
        val question = eleve.acces().lireQuestions().single()
        eleve.acces().enregistrer(Reponse(questionId = question.id, quand = 10L, texte = "Une unité", vocal = false, delaiSec = 5,
            note = 7.0, exactitude = 7.0, qualite = 7.0, commentaire = "", corrige = ""))

        // Le créateur ajoute une matière : la réponse de l'inscrit reste, et sa progression est envoyée
        createur.acces().enregistrer(Matiere(nom = "Chimie"))
        ClasseEspaces.synchroniser(c, "a-abc", createur)
        ClasseEspaces.synchroniser(c, "k-abc", eleve)
        assertEquals(2, eleve.acces().lireMatieres().size)
        assertEquals(1, eleve.acces().lireReponses().size)
        assertEquals(1, progres!!.getJSONArray("progression").length())
        assertEquals(1, Nouveautes.total(c, "k-abc"))

        // Retiré par le créateur : la classe quitte le téléphone de l'inscrit
        Classes.transport = { _, _, _, _ -> error("Classe introuvable.") }
        ClasseEspaces.synchroniser(c, "k-abc", eleve)
        assertEquals(listOf("a-abc"), ClasseEspaces.liste(c).map { it.cle })
    }
}
