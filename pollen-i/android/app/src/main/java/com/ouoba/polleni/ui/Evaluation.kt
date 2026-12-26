package com.ouoba.polleni.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ouoba.polleni.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ===== « Eval » : Liluvine interroge sur les cours, note sur 10, et suit la progression =====

private val Vert = Color(0xFF15803D)
private val Orange = Color(0xFFB45309)
private val Rouge = Color(0xFFB91C1C)
private fun couleur(note: Double) = if (note >= 7) Vert else if (note >= 5) Orange else Rouge
private const val TOUS = "Tous les chapitres"

private fun date(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd/MM HH:mm"))
private fun message(e: Throwable) = if (e is IllegalStateException) e.message ?: "Impossible." else "Impossible : vérifiez la connexion Internet."

@Composable
fun EcranEvaluation(modele: Modele) {
    val contexte = LocalContext.current
    val matieres by modele.matieres.collectAsState()
    val cours by modele.cours.collectAsState()
    val questions by modele.questions.collectAsState()
    val reponses by modele.reponses.collectAsState()
    val profil = modele.profil.collectAsState().value?.profil
    var vue by rememberSaveable { mutableIntStateOf(0) }
    var matiere by rememberSaveable { mutableLongStateOf(0L) }
    var chapitre by rememberSaveable { mutableStateOf(TOUS) }
    var nombre by rememberSaveable { mutableIntStateOf(5) }
    var enCours by remember { mutableStateOf(false) }
    var ouverte by remember { mutableStateOf<Question?>(null) }
    val portee = rememberCoroutineScope()

    if (matiere == 0L) (matieres.firstOrNull { m -> cours.any { it.matiereId == m.id && it.texte.isNotBlank() } } ?: matieres.firstOrNull())?.let { matiere = it.id }
    val pagesMatiere = cours.filter { it.matiereId == matiere }
    val chapitres = listOf(TOUS) + pagesMatiere.map { it.chapitre.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
    if (chapitre !in chapitres) chapitre = TOUS
    val pages = pagesMatiere.filter { (chapitre == TOUS || it.chapitre.trim() == chapitre) && it.texte.isNotBlank() }
    val visibles = questions.filter { it.matiereId == matiere && (chapitre == TOUS || it.theme == chapitre) }
    val nomMatiere = matieres.firstOrNull { it.id == matiere }?.nom ?: "Sans matière"

    fun generer() {
        enCours = true
        Avis.montrer(contexte, "Liluvine prépare vos questions…", false)
        portee.launch {
            val dit = runCatching {
                val theme = if (chapitre == TOUS) "" else chapitre
                val proposees = withContext(Dispatchers.IO) {
                    Evaluation.questions(contexte, nomMatiere, theme, Evaluation.extraits(pages, Evaluation.TEXTE_MAXI), nombre,
                        profil?.classe ?: "", profil?.niveau?.libelle ?: "", visibles.map { it.question })
                }
                proposees.forEach { modele.enregistrer(Question(matiereId = matiere, theme = theme, question = it.question, attendu = it.attendu, creeLe = System.currentTimeMillis())) }
                "✓ ${proposees.size} question(s) ajoutée(s)."
            }.getOrElse { message(it) }
            Avis.montrer(contexte, dit)
            enCours = false
        }
    }

    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Évaluation Avec Liluvine", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        if (matieres.isEmpty()) {
            Text("Créez d'abord vos matières, puis photographiez vos cours et lisez leur texte.")
            return@Column
        }
        SousOnglets(vue) { vue = it }
        Liste("Matière", matiere, matieres.map { it.id }, { id -> matieres.firstOrNull { it.id == id }?.nom ?: "Sans matière" }, { matiere = it; chapitre = TOUS })
        Liste("Chapitre", chapitre, chapitres, { it }, { chapitre = it })
        if (vue == 1) {
            val ids = visibles.map { it.id }.toSet()
            VueProgression(reponses.filter { it.questionId in ids }, questions)
            return@Column
        }
        if (pages.isEmpty()) Text("Aucune page lue ici : dans « Cours », ouvrez une page puis « Lire Le Texte (IA) ».", color = Orange, fontSize = 13.sp)
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Liste("Nombre", nombre, listOf(3, 5, 10), { "$it" }, { nombre = it }, Modifier.width(110.dp))
            Button(enabled = !enCours && pages.isNotEmpty(), onClick = { generer() }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.AutoAwesome, null); Spacer(Modifier.width(6.dp)); Text(if (enCours) "Patientez…" else "Générer Des Questions")
            }
        }
        if (enCours) LinearProgressIndicator(Modifier.fillMaxWidth())
        Text("${visibles.size} question(s)", fontSize = 12.sp)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(visibles, key = { it.id }) { q ->
                val essais = reponses.filter { it.questionId == q.id }.sortedBy { it.quand }
                Card(Modifier.fillMaxWidth().clickable { ouverte = q }) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(q.question, maxLines = 3, overflow = TextOverflow.Ellipsis)
                            Text(if (essais.isEmpty()) "Pas encore répondu" else "${essais.size} essai(s)" + if (q.theme.isBlank()) "" else " · ${q.theme}",
                                fontSize = 12.sp, color = Color.Gray)
                        }
                        essais.lastOrNull()?.let { Text("${Evaluation.note(it.note)}/10", fontWeight = FontWeight.Bold, color = couleur(it.note), fontSize = 18.sp) }
                        Icon(if (essais.isEmpty()) Icons.Filled.PlayArrow else Icons.Filled.Replay, if (essais.isEmpty()) "Répondre" else "Rejouer",
                            tint = Feuille, modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        }
    }
    ouverte?.let { q ->
        FenetreReponse(q, matieres.firstOrNull { it.id == q.matiereId }?.nom ?: "Sans matière",
            Evaluation.extraits(cours.filter { it.matiereId == q.matiereId && (q.theme.isBlank() || it.chapitre.trim() == q.theme) }, Evaluation.COURS_MAXI),
            profil, modele) { ouverte = null }
    }
}

/** L'onglet actif, et lui seul : blanc en gras sur bleu marine, petit trait miel sous le texte. */
@Composable
private fun SousOnglets(actif: Int, choisir: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("Questions" to Icons.Filled.Quiz, "Progression" to Icons.Filled.TrendingUp).forEachIndexed { i, (libelle, picto) ->
            val choisi = i == actif
            val encre = if (choisi) Color.White else Marine
            Column(Modifier.weight(1f).background(if (choisi) Marine else Color.Transparent, RoundedCornerShape(10.dp)).clickable { choisir(i) }.padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Column(Modifier.width(IntrinsicSize.Max), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(picto, null, tint = encre); Text(" $libelle", color = encre, fontWeight = if (choisi) FontWeight.Bold else FontWeight.Normal)
                    }
                    Box(Modifier.fillMaxWidth().height(3.dp).background(if (choisi) Miel else Color.Transparent))
                }
            }
        }
    }
}

/** La question, la réponse écrite ou dictée, le temps qui court, puis la note. */
@Composable
private fun FenetreReponse(q: Question, matiere: String, cours: String, profil: Profil?, modele: Modele, fermer: () -> Unit) {
    val contexte = LocalContext.current
    val portee = rememberCoroutineScope()
    var texte by rememberSaveable(q.id) { mutableStateOf("") }
    var vocal by rememberSaveable(q.id) { mutableStateOf(false) }
    var essai by remember { mutableIntStateOf(0) }
    var secondes by remember { mutableIntStateOf(0) }
    var correction by remember { mutableStateOf<Correction?>(null) }
    var attente by remember { mutableStateOf(false) }
    var confirmer by remember { mutableStateOf(false) }

    // Le temps de réponse s'arrête à la demande d'évaluation
    LaunchedEffect(essai, correction, attente) { while (correction == null && !attente) { delay(1_000); secondes++ } }

    val voix = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val dit = r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!dit.isNullOrBlank()) { texte = (texte.trim() + " " + dit).trim(); vocal = true }
    }
    fun parler() {
        try {
            voix.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fr-FR").putExtra(RecognizerIntent.EXTRA_PROMPT, "Répondez à la question"))
        } catch (e: ActivityNotFoundException) {
            Avis.montrer(contexte, "Ce téléphone n'a pas la dictée vocale : écrivez votre réponse.")
        }
    }
    fun evaluer() {
        attente = true
        Avis.montrer(contexte, "Liluvine corrige…", false)
        portee.launch {
            runCatching { withContext(Dispatchers.IO) { Evaluation.corriger(contexte, matiere, q, texte.trim(), cours, profil?.classe ?: "", profil?.niveau?.libelle ?: "") } }
                .onSuccess { c ->
                    modele.enregistrer(Reponse(questionId = q.id, quand = System.currentTimeMillis(), texte = texte.trim(), vocal = vocal, delaiSec = secondes,
                        note = c.note, exactitude = c.exactitude, qualite = c.qualite, commentaire = c.commentaire, corrige = c.corrige))
                    correction = c
                }
                .onFailure { Avis.montrer(contexte, message(it)) }
            attente = false
        }
    }

    AlertDialog(
        onDismissRequest = fermer,
        title = {
            Row(Modifier.fillMaxWidth().background(Marine, MaterialTheme.shapes.medium).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Quiz, null, tint = Miel)
                Text("  Question", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Icon(Icons.Filled.Timer, "Temps de réponse", tint = Color.White)
                Text(" ${Evaluation.duree(secondes)}", color = Color.White, fontSize = 14.sp)
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(q.question, fontWeight = FontWeight.Bold)
                val c = correction
                if (c == null) {
                    OutlinedTextField(texte, { texte = it.take(4000) }, Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 240.dp), enabled = !attente,
                        label = { Text("Votre réponse") }, leadingIcon = { Icon(Icons.Filled.Edit, null) })
                    OutlinedButton(enabled = !attente, onClick = { parler() }) { Icon(Icons.Filled.Mic, null); Text(" Répondre En Parlant") }
                    if (attente) LinearProgressIndicator(Modifier.fillMaxWidth())
                } else {
                    Text("${Evaluation.note(c.note)}/10", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = couleur(c.note), modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                    Text("Exactitude ${Evaluation.note(c.exactitude)}/10 · Qualité ${Evaluation.note(c.qualite)}/10 · ${Evaluation.duree(secondes)}", fontSize = 13.sp)
                    Text(c.commentaire)
                    if (c.corrige.isNotBlank()) { Text("Une bonne réponse", fontWeight = FontWeight.Bold, color = Vert); Text(c.corrige) }
                }
                TextButton(onClick = { if (confirmer) { modele.supprimer(q); fermer() } else confirmer = true }) {
                    Icon(Icons.Filled.Delete, null); Text(if (confirmer) " Toucher encore : la question et ses essais" else " Supprimer la question")
                }
            }
        },
        confirmButton = {
            if (correction == null) Button(enabled = !attente && texte.isNotBlank(), onClick = { evaluer() }) {
                Icon(Icons.Filled.CheckCircle, null); Text(if (attente) " Patientez…" else " Faire Évaluer")
            } else Button(onClick = { correction = null; texte = ""; vocal = false; secondes = 0; essai++ }) { Icon(Icons.Filled.Replay, null); Text(" Rejouer") }
        },
        dismissButton = { TextButton(onClick = fermer) { Icon(Icons.Filled.Close, null); Text(" Fermer") } },
    )
}

/** Première et dernière fois, courbe des notes, puis chaque essai dans un tableau triable. */
@Composable
private fun VueProgression(reponses: List<Reponse>, questions: List<Question>) {
    if (reponses.isEmpty()) { Text("Aucune réponse évaluée pour le moment."); return }
    val p = Evaluation.progression(reponses)
    var tri by rememberSaveable { mutableIntStateOf(0) }
    var croissant by rememberSaveable { mutableStateOf(false) }
    var choisie by remember { mutableStateOf<Reponse?>(null) }
    val valeurs: List<(Reponse) -> Double> = listOf({ it.quand.toDouble() }, { it.note }, { it.exactitude }, { it.qualite }, { it.delaiSec.toDouble() }, { if (it.vocal) 1.0 else 0.0 })
    val lignes = reponses.sortedBy(valeurs[tri]).let { if (croissant) it else it.reversed() }
    val titres = listOf("Date", "Note", "Exact.", "Qualité", "Délai", "Mode")
    val poids = listOf(1.5f, 0.8f, 0.9f, 1f, 1.1f, 0.8f)

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("${p.questions} question(s) · ${p.tentatives} réponse(s)", fontWeight = FontWeight.Bold)
            Text("Note moyenne : ${Evaluation.note(p.notePremiere)} la première fois, ${Evaluation.note(p.noteDerniere)} la dernière",
                color = couleur(p.noteDerniere))
            Text("Temps de réponse : ${Evaluation.duree(p.delaiPremier)} puis ${Evaluation.duree(p.delaiDernier)}", fontSize = 13.sp)
            Courbe(reponses.sortedBy { it.quand }.takeLast(30).map { it.note })
        }
    }
    Row(Modifier.fillMaxWidth().background(Marine).padding(vertical = 6.dp)) {
        titres.forEachIndexed { i, titre ->
            Text(titre + if (tri != i) "" else if (croissant) " ▲" else " ▼", color = if (tri == i) Miel else Color.White, fontSize = 11.sp,
                fontWeight = FontWeight.Bold, textAlign = if (i in 1..4) TextAlign.End else TextAlign.Start,
                modifier = Modifier.weight(poids[i]).clickable { if (tri == i) croissant = !croissant else { tri = i; croissant = true } }.padding(horizontal = 3.dp))
        }
    }
    LazyColumn {
        items(lignes, key = { it.id }) { r ->
            Row(Modifier.fillMaxWidth().background(if (choisie?.id == r.id) Color(0xFFF6A35B) else Color.Transparent).clickable { choisie = r }.padding(vertical = 8.dp)) {
                val cases = listOf(date(r.quand), Evaluation.note(r.note), Evaluation.note(r.exactitude), Evaluation.note(r.qualite), Evaluation.duree(r.delaiSec), if (r.vocal) "Voix" else "Écrit")
                cases.forEachIndexed { i, valeur ->
                    Text(valeur, fontSize = 11.sp, textAlign = if (i in 1..4) TextAlign.End else TextAlign.Start,
                        color = if (choisie?.id != r.id && i == 1) couleur(r.note) else Color.Unspecified,
                        modifier = Modifier.weight(poids[i]).padding(horizontal = 3.dp))
                }
            }
            HorizontalDivider()
        }
    }
    choisie?.let { r ->
        AlertDialog(
            onDismissRequest = { choisie = null },
            title = { Text("${date(r.quand)} · ${Evaluation.note(r.note)}/10", color = couleur(r.note)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(questions.firstOrNull { it.id == r.questionId }?.question ?: "Question supprimée", fontWeight = FontWeight.Bold)
                    Text("Ma réponse : ${r.texte}")
                    Text(r.commentaire)
                    if (r.corrige.isNotBlank()) { Text("Une bonne réponse", fontWeight = FontWeight.Bold, color = Vert); Text(r.corrige) }
                }
            },
            confirmButton = { TextButton(onClick = { choisie = null }) { Icon(Icons.Filled.Close, null); Text(" Fermer") } },
        )
    }
}

/** Les notes dans l'ordre du temps, une barre par réponse (au plus 30). */
@Composable
private fun Courbe(notes: List<Double>) {
    Canvas(Modifier.fillMaxWidth().height(70.dp)) {
        val pas = size.width / maxOf(notes.size, 10)
        notes.forEachIndexed { i, n ->
            val haut = (n / 10.0 * size.height).toFloat().coerceAtLeast(3f)
            drawRect(couleur(n), Offset(i * pas + pas * 0.15f, size.height - haut), Size(pas * 0.7f, haut))
        }
    }
}
