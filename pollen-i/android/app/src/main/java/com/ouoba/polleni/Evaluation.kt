package com.ouoba.polleni

import android.content.Context
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONArray
import org.json.JSONObject

// ===== Évaluation : Liluvine écrit des questions à partir des pages lues, puis note les réponses =====

data class QuestionProposee(val question: String, val attendu: String)

data class Correction(val note: Double, val exactitude: Double, val qualite: Double, val commentaire: String, val corrige: String)

/** Progression sur un ensemble de réponses : première et dernière tentative de chaque question. */
data class Progression(val questions: Int, val tentatives: Int, val notePremiere: Double, val noteDerniere: Double,
                       val delaiPremier: Int, val delaiDernier: Int)

object Evaluation {
    const val TEXTE_MAXI = 14_000
    const val COURS_MAXI = 8_000

    /** Session du compte en ligne, jointe aux demandes (abonnement et quota). */
    private var jeton: String? = null

    /** Remplacé par les tests : (chemin, corps) -> (code, réponse). */
    var transport: (String, JSONObject) -> Pair<Int, JSONObject> = ::surLeReseau

    private fun surLeReseau(chemin: String, corps: JSONObject): Pair<Int, JSONObject> {
        val liaison = URL("${BuildConfig.API_SUIVI}$chemin").openConnection() as HttpURLConnection
        try {
            liaison.requestMethod = "POST"
            liaison.connectTimeout = 60_000
            liaison.readTimeout = 120_000
            liaison.doOutput = true
            liaison.setRequestProperty("Content-Type", "application/json")
            jeton?.let { liaison.setRequestProperty("X-Jeton", it) }
            liaison.outputStream.use { it.write(corps.toString().toByteArray()) }
            val code = liaison.responseCode
            val texte = (if (code < 400) liaison.inputStream else liaison.errorStream)?.use { String(it.readBytes()) } ?: ""
            return code to (runCatching { JSONObject(texte) }.getOrNull() ?: JSONObject())
        } finally {
            liaison.disconnect()
        }
    }

    private fun envoyer(chemin: String, corps: JSONObject): JSONObject {
        val (code, reponse) = transport(chemin, corps)
        check(code == 200) { (reponse.opt("detail") as? String) ?: "Liluvine n'a pas pu répondre ($code)." }
        return reponse
    }

    private fun base(c: Context, matiere: String, classe: String, niveau: String) =
        JSONObject().put("appareil", Droits.appareil(c)).put("matiere", matiere).put("classe", classe).put("niveau", niveau)

    /** Les textes des pages, mélangés pour couvrir tout le cours quand il dépasse la taille permise. */
    fun extraits(pages: List<Cours>, maxi: Int): String {
        val choisies = pages.filter { it.texte.isNotBlank() }
        val ordre = if (choisies.sumOf { it.texte.length } > maxi) choisies.shuffled() else choisies
        return ordre.joinToString("\n\n") { it.texte.trim() }.take(maxi)
    }

    fun questions(c: Context, matiere: String, theme: String, textes: String, nombre: Int, classe: String, niveau: String,
                  deja: List<String>): List<QuestionProposee> {
        val corps = base(c, matiere, classe, niveau).put("theme", theme).put("textes", textes).put("nombre", nombre)
            .put("deja", JSONArray(deja.takeLast(40))).put("empreinte", Droits.empreinte(c))
        jeton = CompteEnLigne.jeton(c)
        // Dans l'espace d'un enfant : les questions comptent sur SON abonnement
        if (Espaces.courant.isNotEmpty()) corps.put("suivi", Espaces.courant).put("retour", Espaces.acces(c))
        val liste = envoyer("/api/eval/questions", corps).getJSONArray("questions")
        return (0 until liste.length()).map { i -> liste.getJSONObject(i).let { QuestionProposee(it.getString("question"), it.optString("attendu")) } }
    }

    fun corriger(c: Context, matiere: String, q: Question, reponse: String, cours: String, classe: String, niveau: String): Correction {
        val r = envoyer("/api/eval/corriger", base(c, matiere, classe, niveau).put("question", q.question).put("attendu", q.attendu)
            .put("reponse", reponse.take(4000)).put("cours", cours))
        return Correction(r.getDouble("note"), r.getDouble("exactitude"), r.getDouble("qualite"), r.optString("commentaire"), r.optString("corrige"))
    }

    fun progression(reponses: List<Reponse>): Progression {
        val parQuestion = reponses.groupBy { it.questionId }.values.map { l -> l.sortedBy { it.quand } }
        if (parQuestion.isEmpty()) return Progression(0, 0, 0.0, 0.0, 0, 0)
        return Progression(parQuestion.size, reponses.size,
            parQuestion.map { it.first().note }.average(), parQuestion.map { it.last().note }.average(),
            parQuestion.map { it.first().delaiSec }.average().toInt(), parQuestion.map { it.last().delaiSec }.average().toInt())
    }

    /** « 7,5 » et « 8 » (pas de « 8,0 »). */
    fun note(v: Double): String = if (v % 1.0 == 0.0) v.toInt().toString() else String.format(java.util.Locale.FRANCE, "%.1f", v)
    fun duree(s: Int): String = if (s < 60) "$s s" else "${s / 60} min ${s % 60} s"
}
