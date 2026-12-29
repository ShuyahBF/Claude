package com.ouoba.polleni.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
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
import kotlinx.coroutines.CoroutineScope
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
    val epreuves by modele.epreuves.collectAsState()
    val profil = modele.profil.collectAsState().value?.profil
    var vue by rememberSaveable { mutableIntStateOf(0) }
    var choisie by rememberSaveable { mutableLongStateOf(0L) }        // évaluation ouverte
    var ouverte by remember { mutableStateOf<Question?>(null) }
    var nouvelle by remember { mutableStateOf(false) }
    var schema by remember { mutableStateOf(false) }
    var reglages by remember { mutableStateOf(false) }
    var effacer by remember { mutableStateOf(false) }
    fun nomDe(id: Long) = matieres.firstOrNull { it.id == id }?.nom ?: "Sans matière"
    val cartes = androidx.compose.foundation.lazy.rememberLazyListState()
    // La télé reproduit l'évaluation ouverte (la liste se décrit elle-même, avec son tri ; « Progression » reste sur le téléphone)
    if (vue == 0 && epreuves.any { it.id == choisie }) {
        PageTele(org.json.JSONObject().put("ecran", "evaluation").put("serie", choisie))
        DefilementTele(cartes)
    }

    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Évaluation Avec Liluvine", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        if (matieres.isEmpty()) {
            if (Espaces.inscrit()) Text("Aucune évaluation publiée pour le moment.")
            else Text("Créez d'abord vos matières, puis photographiez vos cours et lisez leur texte.")
            return@Column
        }
        SousOnglets(vue) { vue = it; choisie = 0 }
        if (vue == 1) {
            VueProgressionParMatiere(matieres, cours, questions, reponses)
            return@Column
        }
        val epreuve = epreuves.firstOrNull { it.id == choisie }
        if (epreuve == null) {
            if (!Espaces.inscrit()) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { nouvelle = true }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.AutoAwesome, null); Spacer(Modifier.width(6.dp)); Text("Nouvelle Évaluation")
                }
                OutlinedButton(onClick = { reglages = true }) { Icon(Icons.Filled.Schedule, null); Spacer(Modifier.width(4.dp)); Text("Automatiques") }
            }
            if (!Espaces.inscrit() && !Espaces.enfant()) OutlinedButton(onClick = { schema = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Draw, null); Text(" Question À Schéma (PLATINIUM)")
            }
            ListeEvaluations(epreuves, questions, reponses, ::nomDe) { choisie = it }
        } else {
            val siennes = questions.filter { it.epreuveId == epreuve.id }.sortedBy { it.id }
            val b = bilan(siennes, reponses)
            BackHandler { choisie = 0 }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { choisie = 0 }) { Icon(Icons.Filled.ArrowBack, "Retour à la liste") }
                Column(Modifier.weight(1f)) {
                    Text("${nomDe(epreuve.matiereId)} · ${date(epreuve.creeLe)}", fontWeight = FontWeight.Bold)
                    Text("${b.repondues}/${b.questions} répondue(s)" + (b.note?.let { " · ${Evaluation.note(it)}/10" } ?: ""), fontSize = 12.sp)
                }
                if (!Espaces.inscrit()) IconButton(onClick = { effacer = true }) { Icon(Icons.Filled.Delete, "Supprimer cette évaluation") }
            }
            if (effacer) AlertDialog(
                onDismissRequest = { effacer = false },
                title = { Text("Supprimer cette évaluation ?") },
                text = { Text("Ses ${siennes.size} question(s) et leurs réponses seront effacées.") },
                confirmButton = { Button(onClick = { effacer = false; choisie = 0; siennes.forEach { modele.supprimer(it) } }) { Icon(Icons.Filled.Delete, null); Text(" Supprimer") } },
                dismissButton = { TextButton(onClick = { effacer = false }) { Icon(Icons.Filled.Close, null); Text(" Annuler") } },
            )
            LazyColumn(state = cartes, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(siennes, key = { it.id }) { q -> CarteQuestion(q, reponses.filter { it.questionId == q.id }.sortedBy { it.quand }) { ouverte = q } }
            }
        }
    }
    if (nouvelle) FenetreNouvelle(modele, matieres, cours, profil, { choisie = 0 }) { nouvelle = false }
    if (reglages) FenetreAutomatiques(matieres) { reglages = false }
    if (schema) FenetreSchema(modele, matieres, cours, profil) { schema = false }
    ouverte?.let { q ->
        FenetreReponse(q, nomDe(q.matiereId),
            Evaluation.extraits(cours.filter { it.matiereId == q.matiereId && (q.theme.isBlank() || it.chapitre.trim() == q.theme) }, Evaluation.COURS_MAXI),
            profil, modele) { ouverte = null }
    }
}

/** Date et heure, matière, nombre de questions, score : colonnes triables, total des questions en bas. */
@Composable
private fun ColumnScope.ListeEvaluations(epreuves: List<Epreuve>, questions: List<Question>, reponses: List<Reponse>, nom: (Long) -> String, ouvrir: (Long) -> Unit) {
    var tri by rememberSaveable { mutableIntStateOf(0) }
    var croissant by rememberSaveable { mutableStateOf(false) }
    val lignes = epreuves.map { e -> e to bilan(questions.filter { it.epreuveId == e.id }, reponses) }.filter { it.second.questions > 0 }
    if (lignes.isEmpty()) { Text("Aucune évaluation pour le moment."); return }
    val triees = lignes.sortedWith(when (tri) {
        0 -> compareBy { it.first.creeLe }
        1 -> compareBy { nom(it.first.matiereId).lowercase() }
        2 -> compareBy { it.second.questions }
        else -> compareBy { it.second.note ?: -1.0 }
    }).let { if (croissant) it else it.reversed() }
    val defilement = androidx.compose.foundation.lazy.rememberLazyListState()
    PageTele(org.json.JSONObject().put("ecran", "evaluations").put("tri", tri).put("sens", if (croissant) 1 else -1))
    DefilementTele(defilement)
    val titres = listOf("Date / Heure", "Matière", "Quest.", "Score")
    val poids = listOf(1.3f, 1.5f, 0.8f, 1f)
    Row(Modifier.fillMaxWidth().background(Marine).padding(vertical = 8.dp)) {
        titres.forEachIndexed { i, titre ->
            Text(titre + if (tri != i) " ⇅" else if (croissant) " ▲" else " ▼", color = if (tri == i) Miel else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                textAlign = if (i >= 2) TextAlign.End else TextAlign.Start,
                modifier = Modifier.weight(poids[i]).clickable { if (tri == i) croissant = !croissant else { tri = i; croissant = true } }.padding(horizontal = 4.dp))
        }
    }
    LazyColumn(Modifier.weight(1f, fill = false), state = defilement) {
        items(triees, key = { it.first.id }) { (e, b) ->
            Row(Modifier.fillMaxWidth().clickable { ouvrir(e.id) }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                val gras = if (b.aTraiter) FontWeight.Bold else FontWeight.Normal
                Text(date(e.creeLe), fontSize = 12.sp, fontWeight = gras, color = Marine, modifier = Modifier.weight(poids[0]).padding(horizontal = 4.dp))
                Text(nom(e.matiereId), fontSize = 13.sp, fontWeight = gras, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(poids[1]).padding(horizontal = 4.dp))
                Text("${b.questions}", fontSize = 13.sp, textAlign = TextAlign.End, modifier = Modifier.weight(poids[2]).padding(horizontal = 4.dp))
                Text(when {
                    b.repondues == 0 -> "À traiter"
                    b.aTraiter -> "${b.repondues}/${b.questions} faites"
                    else -> "${Evaluation.note(b.note!!)}/10"
                }, fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End,
                    color = if (b.aTraiter) Orange else couleur(b.note!!), modifier = Modifier.weight(poids[3]).padding(horizontal = 4.dp))
            }
            HorizontalDivider()
        }
    }
    Row(Modifier.fillMaxWidth().background(Color(0xFFE2E8F0)).padding(vertical = 8.dp)) {
        Text("${lignes.size} évaluation(s)", fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(poids[0] + poids[1]).padding(horizontal = 4.dp))
        Text("${lignes.sumOf { it.second.questions }}", fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(poids[2]).padding(horizontal = 4.dp))
        Spacer(Modifier.weight(poids[3]))
    }
}

@Composable
private fun CarteQuestion(q: Question, essais: List<Reponse>, ouvrir: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable { ouvrir() }) {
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

/** En-tête des fenêtres de cet écran : pictogramme miel et titre blanc sur bleu marine. */
@Composable
private fun Bandeau(titre: String, picto: ImageVector) {
    Row(Modifier.fillMaxWidth().background(Marine, MaterialTheme.shapes.medium).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(picto, null, tint = Miel); Text("  $titre", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    }
}

/** Demander tout de suite une évaluation : matière, chapitre, nombre de questions. */
@Composable
private fun FenetreNouvelle(modele: Modele, matieres: List<Matiere>, cours: List<Cours>, profil: Profil?, fait: () -> Unit, fermer: () -> Unit) {
    val contexte = LocalContext.current
    val portee = rememberCoroutineScope()
    var matiere by rememberSaveable { mutableLongStateOf((matieres.firstOrNull { m -> cours.any { it.matiereId == m.id && it.texte.isNotBlank() } } ?: matieres.first()).id) }
    var chapitre by rememberSaveable { mutableStateOf(TOUS) }
    var nombre by rememberSaveable { mutableIntStateOf(5) }
    var enCours by remember { mutableStateOf(false) }
    val pagesMatiere = cours.filter { it.matiereId == matiere }
    val chapitres = listOf(TOUS) + pagesMatiere.map { it.chapitre.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
    if (chapitre !in chapitres) chapitre = TOUS
    val pages = pagesMatiere.filter { (chapitre == TOUS || it.chapitre.trim() == chapitre) && it.texte.isNotBlank() }

    fun generer() {
        val m = matieres.firstOrNull { it.id == matiere } ?: return
        enCours = true
        Avis.montrer(contexte, "Liluvine prépare vos questions…", false)
        portee.launch {
            val dit = runCatching {
                val n = withContext(Dispatchers.IO) {
                    modele.composer(contexte, m, if (chapitre == TOUS) "" else chapitre, pages, nombre, profil?.classe ?: "", profil?.niveau?.libelle ?: "")
                }
                withContext(Dispatchers.IO) { Droits.actualiser(contexte) }
                "✓ Évaluation créée : $n question(s)."
            }.getOrElse { message(it) }
            Avis.montrer(contexte, dit)
            enCours = false
            if (dit.startsWith("✓")) { fait(); fermer() }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!enCours) fermer() },
        title = { Bandeau("Nouvelle Évaluation", Icons.Filled.AutoAwesome) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Liste("Matière", matiere, matieres.map { it.id }, { id -> matieres.firstOrNull { it.id == id }?.nom ?: "Sans matière" }, { matiere = it; chapitre = TOUS })
                Liste("Chapitre", chapitre, chapitres, { it }, { chapitre = it })
                Liste("Nombre", nombre, listOf(3, 5, 10), { "$it" }, { nombre = it })
                val droit = Droits.courant(contexte)
                if (droit.niveau.isNotEmpty()) Text("Il vous reste ${droit.restant} question(s) sur ${droit.quota} par ${droit.periode}.", fontSize = 13.sp, color = Marine)
                if (pages.isEmpty()) Text("Aucune page lue ici : dans « Cours », ouvrez une page puis « Lire Le Texte (IA) ».", color = Orange, fontSize = 13.sp)
                if (enCours) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(enabled = !enCours && pages.isNotEmpty(), onClick = { generer() }) {
                Icon(Icons.Filled.AutoAwesome, null); Text(if (enCours) " Patientez…" else " Générer Des Questions")
            }
        },
        dismissButton = { TextButton(enabled = !enCours, onClick = fermer) { Icon(Icons.Filled.Close, null); Text(" Fermer") } },
    )
}

/** Rythme des évaluations automatiques, matière par matière (rien n'est pris avant « Enregistrer »). */
@Composable
private fun FenetreAutomatiques(matieres: List<Matiere>, fermer: () -> Unit) {
    if (Espaces.courant.isNotEmpty()) return          // les évaluations automatiques se règlent dans l'espace de l'apprenant
    val contexte = LocalContext.current
    var programmes by remember { mutableStateOf(Epreuves.programmes(contexte)) }
    var matiere by rememberSaveable { mutableLongStateOf(matieres.first().id) }
    val actuel = programmes.firstOrNull { it.matiereId == matiere }
    var rythme by remember(matiere, programmes) { mutableStateOf(actuel?.rythme ?: Rythme.JAMAIS) }
    var nombre by remember(matiere, programmes) { mutableIntStateOf(actuel?.nombre ?: 5) }
    val modifie = rythme != (actuel?.rythme ?: Rythme.JAMAIS) || (rythme != Rythme.JAMAIS && nombre != (actuel?.nombre ?: 5))
    val incident = Epreuves.incident(contexte)

    AlertDialog(
        onDismissRequest = fermer,
        title = { Bandeau("Évaluations Automatiques", Icons.Filled.Schedule) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Liste("Matière", matiere, matieres.map { it.id }, { id -> matieres.firstOrNull { it.id == id }?.nom ?: "Sans matière" }, { matiere = it })
                Liste("Rythme", rythme, Rythme.entries.toList(), { it.libelle }, { rythme = it })
                if (rythme != Rythme.JAMAIS) Liste("Nombre de questions", nombre, listOf(3, 5, 10), { "$it" }, { nombre = it })
                Text("Liluvine choisit un moment au hasard entre 7 h et 21 h, avec Internet. Elle attend s'il reste 3 évaluations à traiter dans la matière. Le nombre de séries par mois est limité.",
                    fontSize = 12.sp, color = Color.Gray)
                if (modifie) Text("Modifié, non enregistré", color = Orange, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                programmes.forEach { p ->
                    matieres.firstOrNull { it.id == p.matiereId }?.let { Text("• ${it.nom} : ${p.rythme.libelle.lowercase()}, ${p.nombre} questions", fontSize = 13.sp) }
                }
                if (incident.isNotBlank() && programmes.isNotEmpty()) Text("Dernier empêchement — $incident", fontSize = 12.sp, color = Rouge)
            }
        },
        confirmButton = {
            Button(enabled = modifie, onClick = {
                Epreuves.regler(contexte, matiere, rythme, nombre)
                programmes = Epreuves.programmes(contexte)
                Avis.montrer(contexte, if (rythme == Rythme.JAMAIS) "✓ Évaluations automatiques arrêtées." else "✓ Enregistré : une première évaluation arrive.")
                CoroutineScope(Dispatchers.IO).launch { runCatching { Epreuves.preparer(contexte.applicationContext) } }
            }) { Icon(Icons.Filled.Check, null); Text(" Enregistrer") }
        },
        dismissButton = { TextButton(onClick = fermer) { Icon(Icons.Filled.Close, null); Text(" Fermer") } },
    )
}

/** Progression d'une matière (et d'un chapitre). */
@Composable
private fun VueProgressionParMatiere(matieres: List<Matiere>, cours: List<Cours>, questions: List<Question>, reponses: List<Reponse>) {
    var matiere by rememberSaveable { mutableLongStateOf(matieres.first().id) }
    var chapitre by rememberSaveable { mutableStateOf(TOUS) }
    val chapitres = listOf(TOUS) + cours.filter { it.matiereId == matiere }.map { it.chapitre.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
    if (chapitre !in chapitres) chapitre = TOUS
    Liste("Matière", matiere, matieres.map { it.id }, { id -> matieres.firstOrNull { it.id == id }?.nom ?: "Sans matière" }, { matiere = it; chapitre = TOUS })
    Liste("Chapitre", chapitre, chapitres, { it }, { chapitre = it })
    val ids = questions.filter { it.matiereId == matiere && (chapitre == TOUS || it.theme == chapitre) }.map { it.id }.toSet()
    VueProgression(reponses.filter { it.questionId in ids }, questions,
        org.json.JSONObject().put("ecran", "progression").put("matiere", matiere).put("chapitre", if (chapitre == TOUS) "" else chapitre.take(80)))
}

/** L'onglet actif, et lui seul : blanc en gras sur bleu marine, petit trait miel sous le texte. */
@Composable
private fun SousOnglets(actif: Int, choisir: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("Évaluations" to Icons.Filled.Quiz, "Progression" to Icons.Filled.TrendingUp).forEachIndexed { i, (libelle, picto) ->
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
    // La télé qui suit le téléphone ouvre la même question, et sa correction quand elle est arrivée
    val defilement = rememberScrollState()
    val hauteur = if (defilement.maxValue in 1 until Int.MAX_VALUE) (defilement.value * 100L / defilement.maxValue).toInt() * 10 else 0
    val questionTele = org.json.JSONObject().put("ecran", "question").put("serie", q.epreuveId).put("question", q.id).put("corrigee", correction != null)
        .put("defile", hauteur).toString()
    SideEffect { com.ouoba.polleni.Tele.question = questionTele }
    DisposableEffect(Unit) { onDispose { com.ouoba.polleni.Tele.question = "" } }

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
            Column(Modifier.verticalScroll(defilement), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(q.question, fontWeight = FontWeight.Bold)
                if (q.schema.isNotBlank()) {
                    // Schéma à annoter : les traits aident à réfléchir, la note porte sur la réponse écrite
                    var traits by rememberSaveable(q.id) { mutableStateOf("") }
                    Box(Modifier.fillMaxWidth().height(320.dp)) {
                        PagePhoto(Cours(id = -q.id, matiereId = q.matiereId, fichier = q.schema, ajouteLe = 0, marques = traits), true) { traits = it.ecrire() }
                    }
                }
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
private fun VueProgression(reponses: List<Reponse>, questions: List<Question>, tele: org.json.JSONObject) {
    var tri by rememberSaveable { mutableIntStateOf(0) }
    var croissant by rememberSaveable { mutableStateOf(false) }
    val defilement = androidx.compose.foundation.lazy.rememberLazyListState()
    PageTele(tele.put("tri", tri).put("sens", if (croissant) 1 else -1))
    DefilementTele(defilement)
    if (reponses.isEmpty()) { Text("Aucune réponse évaluée pour le moment."); return }
    val p = Evaluation.progression(reponses)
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
    LazyColumn(state = defilement) {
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

/** Demander à Liluvine un schéma à compléter à partir des pages lues d'une matière. */
@Composable
private fun FenetreSchema(modele: Modele, matieres: List<Matiere>, cours: List<Cours>, profil: Profil?, fermer: () -> Unit) {
    val contexte = LocalContext.current
    val portee = rememberCoroutineScope()
    var matiere by rememberSaveable { mutableLongStateOf((matieres.firstOrNull { m -> cours.any { it.matiereId == m.id && it.texte.isNotBlank() } } ?: matieres.first()).id) }
    var enCours by remember { mutableStateOf(false) }
    val pages = cours.filter { it.matiereId == matiere && it.texte.isNotBlank() }
    AlertDialog(
        onDismissRequest = { if (!enCours) fermer() },
        title = { Bandeau("Question À Schéma", Icons.Filled.Draw) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Liste("Matière", matiere, matieres.map { it.id }, { id -> matieres.firstOrNull { it.id == id }?.nom ?: "Sans matière" }, { matiere = it })
                if (!Platinium.ouvert(contexte)) Text("Réservé à la formule PLATINIUM : Plus → Abonnement.", color = Orange, fontSize = 13.sp)
                else if (pages.isEmpty()) Text("Aucune page lue dans cette matière.", color = Orange, fontSize = 13.sp)
                if (enCours) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(enabled = !enCours && pages.isNotEmpty() && Platinium.ouvert(contexte), onClick = {
                val m = matieres.firstOrNull { it.id == matiere } ?: return@Button
                enCours = true
                Avis.montrer(contexte, "Liluvine prépare le schéma…", false)
                portee.launch {
                    val dit = runCatching {
                        withContext(Dispatchers.IO) {
                            val s = Platinium.schema(contexte, m.nom, profil?.classe ?: "", pages.joinToString("\n\n") { it.texte }, true)
                            modele.ajouterSchema(m, "", Platinium.dessiner(contexte, s), s.getString("question"), s.optString("attendu"))
                            Droits.actualiser(contexte)
                        }
                        "✓ Question à schéma ajoutée."
                    }.getOrElse { message(it) }
                    Avis.montrer(contexte, dit)
                    enCours = false
                    if (dit.startsWith("✓")) fermer()
                }
            }) { Icon(Icons.Filled.AutoAwesome, null); Text(if (enCours) " Patientez…" else " Créer Le Schéma") }
        },
        dismissButton = { TextButton(enabled = !enCours, onClick = fermer) { Icon(Icons.Filled.Close, null); Text(" Fermer") } },
    )
}
