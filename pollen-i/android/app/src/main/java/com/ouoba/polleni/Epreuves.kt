package com.ouoba.polleni

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

// ===== Évaluations programmées : à un moment au hasard, Liluvine prépare une série de questions sur une matière =====

enum class Rythme(val libelle: String) { JAMAIS("Jamais"), HEURE("Chaque heure"), JOUR("Chaque jour"), SEMAINE("Chaque semaine") }

/** Réglage d'une matière sur CE téléphone ; « prochaine » = date et heure de la prochaine évaluation, en millisecondes. */
data class Programme(val matiereId: Long, val rythme: Rythme, val nombre: Int, val prochaine: Long)

/** Ce que la liste montre d'une évaluation : combien de questions, combien répondues, et la note moyenne. */
data class Bilan(val questions: Int, val repondues: Int, val note: Double?) {
    val aTraiter get() = repondues < questions
}

/** Note = moyenne de la dernière réponse de chaque question déjà répondue. */
fun bilan(questions: List<Question>, reponses: List<Reponse>): Bilan {
    val dernieres = questions.mapNotNull { q -> reponses.filter { it.questionId == q.id }.maxByOrNull { it.quand } }
    return Bilan(questions.size, dernieres.size, if (dernieres.isEmpty()) null else dernieres.map { it.note }.average())
}

/** Combien d'évaluations attendent encore une réponse (la bulle de l'onglet « Eval »). */
fun nombreATraiter(questions: List<Question>, reponses: List<Reponse>): Int {
    val repondues = reponses.mapTo(HashSet()) { it.questionId }
    return questions.filter { it.id !in repondues }.map { it.epreuveId }.distinct().size
}

object Epreuves {
    const val DEBUT = 7          // pas d'évaluation avant 7 h…
    const val FIN = 21           // … ni à partir de 21 h
    const val ATTENTE_MAXI = 3   // au-delà, on attend que l'apprenant en traite
    private const val PREFS = "epreuves"
    private const val TRAVAIL = 7301
    private val verrou = Mutex()

    /** Un moment au hasard dans la période SUIVANTE (heure, jour ou semaine), entre 7 h et 21 h. */
    fun prochaine(apres: LocalDateTime, rythme: Rythme, alea: Random = Random.Default): LocalDateTime? {
        fun dans(jour: LocalDate) = jour.atTime(DEBUT + alea.nextInt(FIN - DEBUT), alea.nextInt(60))
        return when (rythme) {
            Rythme.JAMAIS -> null
            Rythme.HEURE -> {
                val t = apres.withMinute(0).withSecond(0).withNano(0).plusHours(1).plusMinutes(alea.nextInt(60).toLong())
                when {
                    t.hour < DEBUT -> t.toLocalDate().atTime(DEBUT, t.minute)
                    t.hour >= FIN -> t.toLocalDate().plusDays(1).atTime(DEBUT, t.minute)
                    else -> t
                }
            }
            Rythme.JOUR -> dans(apres.toLocalDate().plusDays(1))
            Rythme.SEMAINE -> dans(apres.toLocalDate().plusDays((8 - apres.dayOfWeek.value + alea.nextInt(7)).toLong()))
        }
    }

    private fun millis(t: LocalDateTime) = t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private fun prefs(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun programmes(c: Context): List<Programme> = prefs(c).all.mapNotNull { (cle, v) ->
        val id = cle.removePrefix("m").toLongOrNull() ?: return@mapNotNull null
        val p = (v as? String)?.split(";") ?: return@mapNotNull null
        Programme(id, Rythme.entries.firstOrNull { it.name == p[0] } ?: return@mapNotNull null, p[1].toIntOrNull() ?: 5, p[2].toLongOrNull() ?: 0)
    }

    /** Enregistre le réglage d'une matière. Un nouveau rythme prépare une première évaluation tout de suite. */
    fun regler(c: Context, matiereId: Long, rythme: Rythme, nombre: Int) {
        if (rythme == Rythme.JAMAIS) prefs(c).edit().remove("m$matiereId").apply()
        else prefs(c).edit().putString("m$matiereId", "${rythme.name};$nombre;0").apply()
        planifier(c)
    }

    private fun garder(c: Context, p: Programme) = prefs(c).edit().putString("m${p.matiereId}", "${p.rythme.name};${p.nombre};${p.prochaine}").apply()

    /** Le dernier incident (quota atteint, pas de page lue…), montré dans les réglages. */
    fun incident(c: Context): String = c.getSharedPreferences("epreuves_etat", Context.MODE_PRIVATE).getString("incident", "") ?: ""
    private fun noterIncident(c: Context, texte: String) = c.getSharedPreferences("epreuves_etat", Context.MODE_PRIVATE).edit().putString("incident", texte).apply()

    /** Réveil régulier par Android, seulement avec Internet ; il survit au redémarrage du téléphone. */
    fun planifier(c: Context) {
        val travaux = c.getSystemService(JobScheduler::class.java)
        if (programmes(c).isEmpty()) { travaux.cancel(TRAVAIL); return }
        if (travaux.getPendingJob(TRAVAIL) != null) return
        travaux.schedule(JobInfo.Builder(TRAVAIL, ComponentName(c, TravailEpreuves::class.java))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(15 * 60_000L).setPersisted(true).build())
    }

    /** Demande les questions à Liluvine et les range dans une nouvelle évaluation. Rend leur nombre. */
    suspend fun composer(c: Context, base: Acces, matiere: Matiere, theme: String, pages: List<Cours>, nombre: Int, classe: String, niveau: String): Int {
        val deja = base.lireQuestions().filter { it.matiereId == matiere.id && (theme.isEmpty() || it.theme == theme) }.sortedBy { it.creeLe }.map { it.question }
        val proposees = Evaluation.questions(c, matiere.nom, theme, Evaluation.extraits(pages.shuffled(), Evaluation.TEXTE_MAXI), nombre, classe, niveau, deja)
        if (proposees.isEmpty()) return 0
        val maintenant = System.currentTimeMillis()
        base.creerEpreuve(matiere.id, maintenant, proposees.map { Question(matiereId = matiere.id, theme = theme, question = it.question, attendu = it.attendu, creeLe = maintenant) })
        return proposees.size
    }

    /** Prépare les évaluations dont l'heure est venue. Une seule par matière, même après une longue coupure. */
    suspend fun preparer(c: Context, maintenant: LocalDateTime = LocalDateTime.now()) = verrou.withLock {
        val dus = programmes(c).filter { it.prochaine <= millis(maintenant) }
        if (dus.isEmpty()) return@withLock
        val base = Base.ouvrir(c).acces()
        base.rangerQuestions()
        val matieres = base.lireMatieres().associateBy { it.id }
        val cours = base.lireCours()
        val profil = base.lireProfil()
        for (p in dus) {
            val matiere = matieres[p.matiereId]
            if (matiere == null) { prefs(c).edit().remove("m${p.matiereId}").apply(); continue }
            var suivante = prochaine(maintenant, p.rythme) ?: continue
            val pages = cours.filter { it.matiereId == p.matiereId && it.texte.isNotBlank() }
            val questions = base.lireQuestions().filter { it.matiereId == p.matiereId }
            when {
                pages.isEmpty() -> noterIncident(c, "${matiere.nom} : aucune page lue (« Lire Le Texte (IA) » dans Cours).")
                nombreATraiter(questions, base.lireReponses()) >= ATTENTE_MAXI -> noterIncident(c, "${matiere.nom} : $ATTENTE_MAXI évaluations attendent déjà vos réponses.")
                else -> runCatching { composer(c, base, matiere, "", pages, p.nombre, profil?.classe ?: "", profil?.niveau?.libelle ?: "") }
                    .onSuccess { n ->
                        noterIncident(c, "")
                        if (n > 0) Rappels.afficher(c, 800_000 + matiere.id.toInt(), "Liluvine : une évaluation t'attend", "${matiere.nom} : $n question(s).")
                    }
                    .onFailure {
                        noterIncident(c, "${matiere.nom} : ${it.message ?: "Liluvine n'a pas pu répondre."}")
                        // Limite atteinte : inutile d'insister avant demain ; panne passagère : nouvel essai au prochain réveil
                        suivante = if (it.message?.startsWith("Limite") == true) prochaine(maintenant, Rythme.JOUR)!! else maintenant.plusMinutes(15)
                    }
            }
            garder(c, p.copy(prochaine = millis(suivante)))
        }
    }
}

/** Le travail lancé par Android en arrière-plan. */
class TravailEpreuves : JobService() {
    private val portee = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var travail: Job? = null

    override fun onStartJob(p: JobParameters): Boolean {
        travail = portee.launch {
            runCatching { Epreuves.preparer(applicationContext) }
            jobFinished(p, false)
        }
        return true
    }

    override fun onStopJob(p: JobParameters): Boolean { travail?.cancel(); return true }
}
