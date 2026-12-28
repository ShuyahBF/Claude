package com.ouoba.polleni

import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

// ===== Ma Télé : les pages de l'apprenant redessinées en grandes cartes (le journal intime n'y figure jamais) =====
object Fiches {
    val PAGES = setOf("PLANNING", "MATIERES", "COURS", "EVAL", "ECHEANCES", "MEDICAMENTS")

    private fun carte(titre: String, lignes: List<String>) = JSONObject().put("titre", titre.take(120)).put("lignes", JSONArray(lignes.take(20)))
    fun vue(titre: String, cartes: List<JSONObject>) = JSONObject().put("titre", titre).put("cartes", JSONArray(cartes.take(24)))
    private fun jourMois(ms: Long) = SimpleDateFormat("dd/MM", Locale.FRANCE).format(Date(ms))

    suspend fun pour(base: Acces, page: String, aujourdhui: LocalDate = LocalDate.now()): JSONObject {
        val matieres = base.lireMatieres()
        val noms = matieres.associate { it.id to it.nom }
        fun nom(id: Long) = noms[id] ?: "Sans matière"
        fun rien(titre: String, texte: String) = vue(titre, listOf(carte("🐝", listOf(texte))))
        return when (page) {
            "PLANNING" -> {
                val seances = base.lireSeances()
                val cartes = (1..7).mapNotNull { jour ->
                    val duJour = seances.filter { it.jour == jour }.sortedBy { it.debut }
                    if (duJour.isEmpty()) null else carte(JOURS[jour - 1] + if (jour == aujourdhui.dayOfWeek.value) " ⭐ aujourd'hui" else "", duJour.map { s ->
                        "${heure(s.debut)} ${nom(s.matiereId)}" + when (s.statut) { Statut.FAITE -> " ✓"; Statut.MANQUEE -> " ✗"; else -> "" }
                    })
                }
                if (cartes.isEmpty()) rien("Mon Planning", "Aucune séance prévue pour le moment.") else vue("Mon Planning", cartes)
            }
            "MATIERES" -> {
                val pages = base.lireCours().groupingBy { it.matiereId }.eachCount()
                if (matieres.isEmpty()) rien("Mes Matières", "Aucune matière pour le moment.")
                else vue("Mes Matières", matieres.map { m -> carte(m.nom, listOf("Coefficient ${m.coefficient.toString().removeSuffix(".0")}", "${pages[m.id] ?: 0} page(s) de cours")) })
            }
            "COURS" -> {
                val cours = base.lireCours().groupBy { it.matiereId }
                if (cours.isEmpty()) rien("Mes Cours", "Aucune page de cours pour le moment.")
                else vue("Mes Cours", cours.map { (matiere, pages) ->
                    carte(nom(matiere), listOf("${pages.size} page(s)") + pages.map { it.chapitre }.filter { it.isNotBlank() }.distinct().take(6).map { "• $it" })
                })
            }
            "EVAL" -> {
                base.rangerQuestions()
                val reponses = base.lireReponses()
                val series = base.lireQuestions().groupBy { it.epreuveId }.values.sortedByDescending { liste -> liste.minOf { it.creeLe } }.take(12)
                if (series.isEmpty()) rien("Mes Évaluations", "Aucune évaluation pour le moment.")
                else vue("Mes Évaluations", series.map { liste ->
                    val b = bilan(liste, reponses)
                    carte(nom(liste.first().matiereId), listOfNotNull("Le ${jourMois(liste.minOf { it.creeLe })}", "${b.repondues} réponse(s) sur ${b.questions}",
                        b.note?.let { "Note : ${"%.1f".format(Locale.FRANCE, it)}/20" } ?: "À faire"))
                })
            }
            "ECHEANCES" -> {
                val liste = base.lireEcheances().sortedBy { it.jour }.take(12)
                if (liste.isEmpty()) rien("Mes Échéances", "Aucune échéance.")
                else vue("Mes Échéances", liste.map { carte(it.titre, listOfNotNull(LocalDate.ofEpochDay(it.jour).let { d -> "Le %02d/%02d".format(d.dayOfMonth, d.monthValue) }, it.categorie.ifBlank { null })) })
            }
            else -> {
                val liste = base.lireMedicaments()
                if (liste.isEmpty()) rien("Mes Médicaments", "Aucun médicament.")
                else vue("Mes Médicaments", liste.map { carte(it.nom, listOfNotNull(it.dose.ifBlank { null }, "Heures : ${it.heures}")) })
            }
        }
    }
}
