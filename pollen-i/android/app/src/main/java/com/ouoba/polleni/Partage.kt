package com.ouoba.polleni

import android.content.Context
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import org.json.JSONArray
import org.json.JSONObject

// ===== Partage : bulletin chiffré pour les parents, et contenus des Classes =====

private fun JSONArray.objets() = (0 until length()).map { getJSONObject(it) }

/** Ce que les parents voient : matières, planning de la semaine et évaluations (jamais le journal ni les réponses écrites). */
object BulletinParents {
    private const val DRAPEAUX = Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING

    /** Remplaçable dans les tests : (méthode, chemin, jeton, corps) -> (code, réponse). */
    internal var transport: (String, String, String, String?) -> Pair<Int, JSONObject> = ::surLeReseau

    /** Session du compte en ligne : le serveur vérifie ainsi QUI suit (pièce d'identité, abonnement). */
    internal var compte: () -> String = { "" }

    private fun surLeReseau(methode: String, chemin: String, jeton: String, corps: String?): Pair<Int, JSONObject> {
        val c = URL(BuildConfig.API_SUIVI + chemin).openConnection() as HttpURLConnection
        try {
            c.requestMethod = methode
            c.connectTimeout = 60_000
            c.readTimeout = 60_000
            c.setRequestProperty("X-Jeton", jeton)
            compte().takeIf { it.isNotEmpty() }?.let { c.setRequestProperty("X-Compte", it) }
            if (corps != null) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write(corps.toByteArray()) }
            }
            val code = c.responseCode
            val texte = (if (code < 400) c.inputStream else c.errorStream)?.use { String(it.readBytes()) } ?: ""
            return code to (runCatching { JSONObject(texte) }.getOrNull() ?: JSONObject())
        } finally {
            c.disconnect()
        }
    }

    private fun memoire(c: Context) = c.getSharedPreferences("bulletin", Context.MODE_PRIVATE)
    fun actif(c: Context) = memoire(c).contains("id")
    fun dernier(c: Context) = memoire(c).getLong("dernier", 0)
    /** Ce que l'apprenant a choisi de montrer. */
    fun choix(c: Context): Set<String> = memoire(c).getStringSet("choix", setOf("matieres", "cours", "planning", "evaluations"))!!
    fun choisir(c: Context, choix: Set<String>) = memoire(c).edit().putStringSet("choix", choix).apply()
    fun lien(c: Context) = "${BuildConfig.API_SUIVI}/bulletin#${memoire(c).getString("id", "")}.${memoire(c).getString("cle", "")}"

    suspend fun contenu(base: Acces, choix: Set<String>): JSONObject {
        val profil = base.lireProfil()
        val matieres = base.lireMatieres()
        val noms = matieres.associate { it.id to it.nom }
        val o = JSONObject().put("nom", profil?.nom ?: "").put("classe", profil?.classe ?: "")
        if ("matieres" in choix) {
            val cours = base.lireCours()
            o.put("matieres", JSONArray(matieres.map { m -> JSONObject().put("nom", m.nom).put("coefficient", m.coefficient).put("pages", cours.count { it.matiereId == m.id }) }))
        }
        if ("cours" in choix) o.put("cours", JSONArray(base.lireCours().sortedByDescending { it.ajouteLe }.take(150).map { p ->
            JSONObject().put("matiere", noms[p.matiereId] ?: "Sans matière").put("chapitre", p.chapitre).put("le", p.ajouteLe).put("texte", p.texte.take(4000))
        }))
        if ("planning" in choix) o.put("planning", JSONArray(base.lireSeances().map { s ->
            JSONObject().put("jour", s.jour).put("debut", s.debut).put("fin", s.fin).put("matiere", noms[s.matiereId] ?: "")
                .put("statut", when (s.statut) { Statut.FAITE -> "Faite"; Statut.MANQUEE -> "Manquée"; else -> "Prévue" })
        }))
        if ("evaluations" in choix) {
            base.rangerQuestions()
            val questions = base.lireQuestions().groupBy { it.epreuveId }
            val reponses = base.lireReponses()
            o.put("evaluations", JSONArray(questions.values.map { liste ->
                val b = bilan(liste, reponses)
                JSONObject().put("le", liste.minOf { it.creeLe }).put("matiere", noms[liste.first().matiereId] ?: "Sans matière")
                    .put("questions", b.questions).put("repondues", b.repondues).put("note", b.note ?: JSONObject.NULL)
            }.sortedByDescending { it.getLong("le") }.take(200)))
            // Progression par matière : première note et dernière note de chaque question travaillée
            o.put("progression", JSONArray(questions.values.flatten().groupBy { it.matiereId }.mapNotNull { (matiere, liste) ->
                val ids = liste.map { it.id }.toSet()
                val siennes = reponses.filter { it.questionId in ids }
                if (siennes.isEmpty()) null else Evaluation.progression(siennes).let { p ->
                    JSONObject().put("matiere", noms[matiere] ?: "Sans matière").put("reponses", siennes.size).put("premiere", p.notePremiere).put("derniere", p.noteDerniere)
                }
            }))
        }
        return o
    }

    fun chiffrer(cle: ByteArray, clair: String, alea: ByteArray = ByteArray(12).also { SecureRandom().nextBytes(it) }): String {
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, SecretKeySpec(cle, "AES"), GCMParameterSpec(128, alea)) }
        return Base64.encodeToString(ByteArrayOutputStream().apply { write(alea); write(c.doFinal(clair.toByteArray())) }.toByteArray(), Base64.NO_WRAP)
    }

    /** Crée le partage au besoin, puis envoie le bulletin chiffré. Rend le lien à donner aux parents. */
    suspend fun publier(c: Context, base: Acces = Base.ouvrir(c).acces()): String {
        val m = memoire(c)
        if (!actif(c)) {
            val (code, r) = transport("POST", "/api/bulletins", "", null)
            check(code == 201) { (r.opt("detail") as? String) ?: "Serveur indisponible ($code)." }
            val cle = ByteArray(32).also { SecureRandom().nextBytes(it) }
            m.edit().putString("id", r.getString("id")).putString("jeton", r.getString("jeton")).putString("cle", Base64.encodeToString(cle, DRAPEAUX)).apply()
        }
        val donnees = chiffrer(Base64.decode(m.getString("cle", ""), DRAPEAUX), contenu(base, choix(c)).toString())
        val (code, r) = transport("PUT", "/api/bulletins/${m.getString("id", "")}", m.getString("jeton", "")!!, JSONObject().put("donnees", donnees).toString())
        if (code == 404) { m.edit().remove("id").apply(); error("Ce partage n'existe plus : partagez à nouveau.") }
        check(code == 200) { (r.opt("detail") as? String) ?: "Envoi impossible ($code)." }
        m.edit().putLong("dernier", System.currentTimeMillis()).apply()
        return lien(c)
    }

    fun arreter(c: Context): Boolean {
        val m = memoire(c)
        val code = runCatching { transport("DELETE", "/api/bulletins/${m.getString("id", "")}", m.getString("jeton", "")!!, null).first }.getOrDefault(0)
        if (code != 200 && code != 404) return false
        m.edit().remove("id").remove("jeton").remove("cle").remove("dernier").apply()
        return true
    }
}

/** Les contenus qu'une classe échange : préparés depuis la base du téléphone, repris dans la base d'un autre. */
object Classes {
    /** Remplaçable dans les tests. */
    internal var transport: (Context, String, String, JSONObject?) -> JSONObject = CompteEnLigne::serveur

    fun appeler(c: Context, methode: String, chemin: String, corps: JSONObject? = null) = transport(c, methode, "/api/classes$chemin", corps)

    suspend fun exporterMatieres(base: Acces): String {
        val cours = base.lireCours()
        return JSONObject().put("matieres", JSONArray(base.lireMatieres().map { m ->
            JSONObject().put("nom", m.nom).put("coefficient", m.coefficient).put("cours", JSONArray(
                cours.filter { it.matiereId == m.id && it.texte.isNotBlank() }.map { JSONObject().put("chapitre", it.chapitre).put("texte", it.texte) }))
        })).toString()
    }

    suspend fun exporterPlanning(base: Acces): String {
        val noms = base.lireMatieres().associate { it.id to it.nom }
        return JSONObject().put("seances", JSONArray(base.lireSeances().map {
            JSONObject().put("jour", it.jour).put("debut", it.debut).put("fin", it.fin).put("matiere", noms[it.matiereId] ?: "")
        })).toString()
    }

    fun exporterEvaluation(matiere: String, questions: List<Question>): String = JSONObject().put("matiere", matiere)
        .put("questions", JSONArray(questions.map { JSONObject().put("question", it.question).put("attendu", it.attendu) })).toString()

    /** La matière de ce nom, créée si elle n'existe pas. */
    private suspend fun matiere(base: Acces, nom: String, coefficient: Double = 1.0): Long {
        fun meme(m: Matiere) = m.nom.trim().equals(nom.trim(), ignoreCase = true)
        base.lireMatieres().firstOrNull(::meme)?.let { return it.id }
        base.enregistrer(Matiere(nom = nom.trim(), coefficient = coefficient))
        return base.lireMatieres().first(::meme).id
    }

    /** Ajoute les matières et les pages de texte absentes ; ne supprime ni ne remplace rien. */
    suspend fun reprendreMatieres(base: Acces, contenu: String): Int {
        var pages = 0
        JSONObject(contenu).getJSONArray("matieres").objets().forEach { m ->
            val id = matiere(base, m.getString("nom"), m.optDouble("coefficient", 1.0))
            val deja = base.lireCours().filter { it.matiereId == id }.map { it.texte }.toSet()
            m.getJSONArray("cours").objets().filter { it.getString("texte") !in deja }.forEach { p ->
                base.enregistrer(Cours(matiereId = id, chapitre = p.optString("chapitre"), fichier = "partage-${System.nanoTime()}.jpg",
                    texte = p.getString("texte"), ajouteLe = System.currentTimeMillis()))
                pages++
            }
        }
        return pages
    }

    /** Remplace le planning de la semaine par celui de la classe. */
    suspend fun reprendrePlanning(base: Acces, contenu: String): Int {
        val seances = JSONObject(contenu).getJSONArray("seances").objets()
            .filter { it.getString("matiere").isNotBlank() && it.getInt("jour") in 1..7 }
            .map { Seance(jour = it.getInt("jour"), debut = it.getInt("debut"), fin = it.getInt("fin"), matiereId = matiere(base, it.getString("matiere"))) }
        if (seances.isNotEmpty()) base.remplacerPlanning(seances)
        return seances.size
    }

    private fun memoire(c: Context) = c.getSharedPreferences("classes", Context.MODE_PRIVATE)

    /** Ajoute l'évaluation chez moi (une seule fois) ; le score repartira vers la classe. */
    suspend fun reprendreEvaluation(c: Context, base: Acces, classe: String, element: String, contenu: String): Boolean {
        if (memoire(c).contains(element)) return false
        val o = JSONObject(contenu)
        val id = matiere(base, o.getString("matiere"))
        val maintenant = System.currentTimeMillis()
        val questions = o.getJSONArray("questions").objets().map { Question(matiereId = id, question = it.getString("question"), attendu = it.optString("attendu"), creeLe = maintenant) }
        if (questions.isEmpty()) return false
        base.creerEpreuve(id, maintenant, questions)
        val epreuve = base.lireQuestions().filter { it.matiereId == id && it.creeLe == maintenant }.maxOf { it.epreuveId }
        memoire(c).edit().putString(element, "$classe;$epreuve").apply()
        return true
    }

    /** Envoie le score des évaluations de classe entièrement traitées. */
    suspend fun envoyerScores(c: Context, base: Acces, classe: String) {
        val questions = base.lireQuestions()
        val reponses = base.lireReponses()
        memoire(c).all.forEach { (element, v) ->
            val (sa, epreuve) = (v as? String)?.split(";")?.takeIf { it.size == 2 } ?: return@forEach
            if (sa != classe) return@forEach
            val b = bilan(questions.filter { it.epreuveId == epreuve.toLong() }, reponses)
            if (b.questions > 0 && !b.aTraiter) runCatching { appeler(c, "POST", "/$classe/elements/$element/score", JSONObject().put("note", b.note!!)) }
        }
    }
}
