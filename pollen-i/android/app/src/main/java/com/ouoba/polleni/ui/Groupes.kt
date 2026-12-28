package com.ouoba.polleni.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ouoba.polleni.Identite
import com.ouoba.polleni.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private fun JSONArray.objets() = (0 until length()).map { getJSONObject(it) }
private fun erreurDe(e: Throwable) = if (e is IllegalStateException) e.message ?: "Impossible." else "Impossible : vérifiez la connexion Internet."

/** Écran affiché à la place d'un module que la formule n'ouvre pas, ou quand l'essai est terminé. */
@Composable
fun EcranVerrouille(bloque: Boolean, module: Module?, mesParents: () -> Unit, voirFormules: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Filled.Lock, null, tint = Miel, modifier = Modifier.size(72.dp))
        Text(if (Espaces.enfant()) "L'accès de votre enfant est terminé" else if (bloque) "Votre essai est terminé" else "Réservé à une formule supérieure", fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(when {
            Espaces.enfant() -> "Le suivi est gratuit pour vous, tant que votre enfant a un essai ou un abonnement en cours."
            bloque -> "Choisissez un abonnement pour continuer. Vos données restent sur ce téléphone et vos alertes continuent de sonner."
            module == Module.PORTEFEUILLE -> "Le Portefeuille fait partie de la formule PLATINIUM."
            else -> "Ce service fait partie des formules PRO et PLATINIUM."
        }, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 12.dp))
        // Dans l'espace d'un enfant, rien à acheter : c'est son abonnement qui compte
        if (!Espaces.enfant()) {
            Button(onClick = voirFormules) { Icon(Icons.Filled.WorkspacePremium, null); Text(" Voir Les Formules") }
            if (bloque) OutlinedButton(onClick = mesParents) { Icon(Icons.Filled.FamilyRestroom, null); Text(" Suivre Mon Enfant (gratuit)") }
        } else Button(onClick = mesParents) { Icon(Icons.Filled.Person, null); Text(" Revenir À Mon Espace") }
        val contexte = LocalContext.current
        // Une concentration lancée avant la fin de l'essai doit pouvoir être arrêtée
        if ((bloque || module == Module.CONCENTRATION) && com.ouoba.polleni.concentration.Reglages.actif(contexte)) OutlinedButton(onClick = {
            com.ouoba.polleni.concentration.Reglages.actif(contexte, false)
            com.ouoba.polleni.concentration.Reglages.verrou(contexte, false)
            com.ouoba.polleni.concentration.Pare.appliquer(contexte.applicationContext)
            Avis.montrer(contexte, "✓ Concentration arrêtée.")
        }) { Icon(Icons.Filled.Stop, null); Text(" Arrêter La Concentration") }
    }
}

// ===== Mes parents : un bulletin chiffré, consultable par lien =====
@Composable
fun EcranParents(modele: Modele) {
    val contexte = LocalContext.current
    val portee = rememberCoroutineScope()
    var choix by remember { mutableStateOf(BulletinParents.choix(contexte)) }
    var actif by remember { mutableStateOf(BulletinParents.actif(contexte)) }
    var occupe by remember { mutableStateOf(false) }

    fun publier(partager: Boolean) = portee.launch {
        occupe = true
        Avis.montrer(contexte, "Envoi en cours…", false)
        val apprenant = withContext(Dispatchers.IO) { Identite.apprenant(contexte) }
        if (partager && apprenant.isEmpty()) { Avis.montrer(contexte, "Renseignez d'abord votre nom (Plus → Profil).", true); occupe = false; return@launch }
        runCatching { withContext(Dispatchers.IO) { BulletinParents.choisir(contexte, choix); BulletinParents.publier(contexte) } }
            .onSuccess { lien ->
                actif = true
                Avis.montrer(contexte, "✓ Bulletin à jour.")
                if (partager) contexte.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, Identite.messageParent(apprenant, "Voici mon travail sur Pollen-i (lien à garder pour vous) : $lien")), "Envoyer à mes parents"))
            }.onFailure { Avis.montrer(contexte, erreurDe(it)) }
        occupe = false
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Mes Parents", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        SuiviDansApplication(modele)
        if (Espaces.courant.isNotEmpty()) return@Column
        HorizontalDivider()
        Text("Page Web Pour Les Parents", fontWeight = FontWeight.Bold, color = Marine)
        Text("Vos parents suivent votre travail par un lien, sans installer l'application. Le contenu est chiffré : seul le lien permet de le lire. " +
            "Ni votre journal intime ni vos réponses écrites ne partent.", fontSize = 13.sp)
        Text("Ce que mes parents voient", fontWeight = FontWeight.Bold, color = Marine)
        listOf("matieres" to "Mes matières", "cours" to "Mes cours (chapitres et texte des pages)", "planning" to "Mon planning", "evaluations" to "Mes évaluations, mes notes et ma progression").forEach { (cle, libelle) ->
            Coche(libelle, cle in choix) { coche -> choix = if (coche) choix + cle else choix - cle }
        }
        Button(enabled = !occupe && choix.isNotEmpty(), onClick = { publier(true) }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Share, null); Text(if (actif) " Renvoyer Le Lien" else " Partager Avec Mes Parents")
        }
        if (actif) {
            OutlinedButton(enabled = !occupe, onClick = { publier(false) }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Filled.Refresh, null); Text(" Actualiser Le Bulletin") }
            OutlinedButton(enabled = !occupe, onClick = {
                portee.launch {
                    occupe = true
                    val ok = withContext(Dispatchers.IO) { BulletinParents.arreter(contexte) }
                    Avis.montrer(contexte, if (ok) "✓ Partage arrêté : le lien ne montre plus rien." else "Serveur injoignable : réessayez.")
                    actif = BulletinParents.actif(contexte)
                    occupe = false
                }
            }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Filled.Stop, null); Text(" Arrêter Le Partage") }
            Text("Mis à jour à chaque ouverture de Pollen-i. Effacé après 30 jours sans mise à jour.", fontSize = 12.sp, color = Color.Gray)
        }
    }
}

/** Change d'espace : l'écran est reconstruit sur la base choisie (le mot de passe n'est pas redemandé). */
internal fun ouvrirEspace(contexte: android.content.Context, id: String) {
    Espaces.courant = id
    Espaces.choisi = true
    Espaces.deverrouille = true
    var c: android.content.Context? = contexte
    while (c is android.content.ContextWrapper && c !is androidx.activity.ComponentActivity) c = c.baseContext
    (c as? androidx.activity.ComponentActivity)?.let { it.viewModelStore.clear(); it.recreate() }
}

/** Fenêtre « Quel espace ? » : le mien ou celui d'un enfant suivi. */
@Composable
fun ChoixEspace(fermer: () -> Unit) {
    val contexte = LocalContext.current
    AlertDialog(
        onDismissRequest = fermer,
        title = { Text("Sur quel espace travailler ?") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                LigneChoix("Mon espace" + if (Espaces.courant.isEmpty()) " (ouvert)" else "", Icons.Filled.Person) {
                    fermer(); if (Espaces.courant.isNotEmpty()) ouvrirEspace(contexte, "")
                }
                ClasseEspaces.liste(contexte).forEach { k ->
                    LigneChoix((if (k.admin) "Classe ${k.nom} (j'administre)" else "Classe ${k.nom}") + (if (Espaces.courant == k.cle) " (ouverte)" else "") +
                        Nouveautes.total(contexte, k.cle).let { if (it > 0) " · $it nouveauté(s)" else "" }, Icons.Filled.Groups) {
                        fermer(); if (Espaces.courant != k.cle) ouvrirEspace(contexte, k.cle)
                    }
                }
                Espaces.liste(contexte).forEach { e ->
                    LigneChoix("Espace de ${e.nom}" + (if (Espaces.courant == e.id) " (ouvert)" else "") +
                        Nouveautes.total(contexte, e.id).let { if (it > 0) " · $it nouveauté(s)" else "" }, Icons.Filled.FamilyRestroom) {
                        fermer(); if (Espaces.courant != e.id) ouvrirEspace(contexte, e.id)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = fermer) { Icon(Icons.Filled.Close, null); Text(" Fermer") } },
    )
}

/** Deuxième manière de suivre : dans Pollen-i, avec les mêmes écrans que l'apprenant. */
@Composable
private fun SuiviDansApplication(modele: Modele) {
    val contexte = LocalContext.current
    val portee = rememberCoroutineScope()
    var tour by remember { mutableIntStateOf(0) }                 // redessine après chaque action
    var occupe by remember { mutableStateOf(false) }
    var lien by remember { mutableStateOf("") }
    var retrait by remember { mutableStateOf<Suivi1?>(null) }
    val suivi = tour >= 0 && PartageSuivi.actif(contexte)
    var voir by remember { mutableStateOf<Suivi1?>(null) }
    val enfants = remember(tour) { Espaces.liste(contexte) }

    fun faire(annonce: String, travail: suspend () -> String) = portee.launch {
        occupe = true
        Avis.montrer(contexte, annonce, false)
        Avis.montrer(contexte, runCatching { withContext(Dispatchers.IO) { travail() } }.getOrElse { erreurDe(it) })
        occupe = false
        tour++
    }
    fun suivre(adresse: String) = portee.launch {
        occupe = true
        Avis.montrer(contexte, "Réception en cours…", false)
        runCatching { withContext(Dispatchers.IO) { Espaces.ajouter(contexte, adresse) } }
            .onSuccess { Avis.montrer(contexte, "✓ Espace créé."); ouvrirEspace(contexte, it) }
            .onFailure { Avis.montrer(contexte, erreurDe(it)) }
        occupe = false
    }
    LaunchedEffect(modele.suiviDemande.value) { modele.suiviDemande.value?.let { modele.suiviDemande.value = null; lien = it; suivre(it) } }

    if (Espaces.enfant()) {
        Text("Espace de ${Espaces.nom(contexte)}", fontWeight = FontWeight.Bold, color = Marine, fontSize = 18.sp)
        Text("Vous travaillez sur une copie synchronisée. Ce que vous ajoutez ou corrigez (questions d'évaluation, planning, matières, échéances) " +
            "arrive chez votre enfant. S'il a changé la même chose, son travail est gardé. Ses réponses et ses prises restent les siennes.", fontSize = 13.sp)
        Button(enabled = !occupe, modifier = Modifier.fillMaxWidth(), onClick = { faire("Synchronisation en cours…") { Espaces.actualiser(contexte, Espaces.courant) } }) {
            Icon(Icons.Filled.Sync, null); Text(" Synchroniser")
        }
        OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = { ouvrirEspace(contexte, "") }) { Icon(Icons.Filled.Person, null); Text(" Revenir À Mon Espace") }
        CartePartages(Espaces.partages(contexte), Espaces.parrainage(contexte))
        return
    }

    Text("Je Suis L'Apprenant : J'envoie Mon Travail", fontWeight = FontWeight.Bold, color = Marine)
    Text("Gratuit pour le parent, couvert par votre abonnement. Le parent travaille sur une copie de vos matières, cours, planning, échéances, médicaments et évaluations, et peut vous aider : " +
        "questions, corrections du planning… Votre journal intime ne part pas. Donnez ce lien seulement à votre parent : il peut modifier vos données." +
        " Les photos des pages ne partent pas : seul le texte lu par l'IA est envoyé." +
        if (CompteEnLigne.connecte(contexte)) "" else " Sans compte en ligne, votre parrainage n'est pas transmis.", fontSize = 13.sp)
    Button(enabled = !occupe, modifier = Modifier.fillMaxWidth(), onClick = {
        faire("Envoi en cours…") {
            val apprenant = Identite.apprenant(contexte)
            check(apprenant.isNotEmpty()) { "Renseignez d'abord votre nom (Plus → Profil)." }
            PartageSuivi.synchroniser(contexte)
            contexte.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, Identite.messageParent(apprenant, "Suis mon travail dans Pollen-i (lien à garder pour toi) : ${PartageSuivi.lien(contexte)}")), "Envoyer au parent")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            "✓ Lien prêt."
        }
    }) { Icon(Icons.Filled.FamilyRestroom, null); Text(if (suivi) " Renvoyer Mon Travail À Mon Parent" else " Envoyer Mon Travail À Mon Parent") }
    if (suivi) {
        OutlinedButton(enabled = !occupe, modifier = Modifier.fillMaxWidth(), onClick = {
            faire("Synchronisation en cours…") { PartageSuivi.synchroniser(contexte).let { if (it > 0) "✓ $it changement(s) de votre parent repris." else "✓ À jour." } }
        }) { Icon(Icons.Filled.Sync, null); Text(" Synchroniser") }
        OutlinedButton(enabled = !occupe, modifier = Modifier.fillMaxWidth(), onClick = {
            faire("Arrêt en cours…") { if (PartageSuivi.arreter(contexte)) "✓ Suivi arrêté." else "Serveur injoignable : réessayez." }
        }) { Icon(Icons.Filled.Stop, null); Text(" Arrêter Le Suivi") }
    }

    Text("Je Suis Le Parent : Je Suis Mon Enfant", fontWeight = FontWeight.Bold, color = Marine)
    enfants.forEach { e ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { voir = e }) { Icon(Icons.Filled.TrendingUp, "Voir le suivi de ${e.nom}", tint = Color(0xFF15803D)) }
            Button(onClick = { ouvrirEspace(contexte, e.id) }, modifier = Modifier.weight(1f)) { Icon(Icons.Filled.FamilyRestroom, null); Nouveautes.version.intValue; Text(" Espace De ${e.nom}" + Nouveautes.total(contexte, e.id).let { if (it > 0) " ($it nouveau${if (it > 1) "x" else ""})" else "" }) }
            IconButton(onClick = { retrait = e }) { Icon(Icons.Filled.Delete, "Retirer l'espace de ${e.nom}") }
        }
    }
    OutlinedTextField(lien, { lien = it.take(300) }, label = { Text("Lien reçu de mon enfant") }, leadingIcon = { Icon(Icons.Filled.Link, null) },
        singleLine = true, modifier = Modifier.fillMaxWidth())
    Button(enabled = !occupe && Espaces.lireLien(lien) != null, modifier = Modifier.fillMaxWidth(), onClick = { suivre(lien); lien = "" }) {
        Icon(Icons.Filled.Download, null); Text(" Suivre Mon Enfant")
    }

    if (enfants.isNotEmpty()) Text("📈 voir ses évaluations, sa progression, ses cours et ses matières · « Espace De » : travailler sur sa copie", fontSize = 12.sp)
    voir?.let { FenetreSuivi(it) { voir = null } }

    retrait?.let { e ->
        AlertDialog(
            onDismissRequest = { retrait = null },
            title = { Text("Retirer l'espace de ${e.nom} ?") },
            text = { Text("La copie est effacée de ce téléphone. Rien ne change chez votre enfant.") },
            confirmButton = { Button(onClick = { retrait = null; faire("Retrait en cours…") { Espaces.retirer(contexte, e.id); "✓ Espace retiré." } }) {
                Icon(Icons.Filled.Delete, null); Text(" Retirer") } },
            dismissButton = { TextButton(onClick = { retrait = null }) { Icon(Icons.Filled.Close, null); Text(" Annuler") } },
        )
    }
}

/** Le suivi d'UN enfant, lu uniquement dans la base de son espace (jamais dans la mienne). */
@Composable
private fun FenetreSuivi(enfant: Suivi1, fermer: () -> Unit) {
    val contexte = LocalContext.current
    var donnees by remember(enfant.id) { mutableStateOf<JSONObject?>(null) }
    var message by remember(enfant.id) { mutableStateOf("Actualisation en cours…") }
    var tour by remember { mutableIntStateOf(0) }
    LaunchedEffect(enfant.id, tour) {
        message = "Actualisation en cours…"
        withContext(Dispatchers.IO) {
            // Sans Internet, la dernière copie reçue reste consultable
            message = runCatching { Espaces.actualiser(contexte, enfant.id) }.getOrElse { "⚠ ${erreurDe(it)} Dernière copie affichée." }
            donnees = BulletinParents.contenu(Espaces.base(contexte, enfant.id).acces(), setOf("matieres", "cours", "evaluations"))
        }
        Avis.montrer(contexte, message, false)
    }
    AlertDialog(
        onDismissRequest = fermer,
        title = { Text("Suivi De ${enfant.nom}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(message, fontSize = 12.sp)
                donnees?.let { ResumeSuivi(it) }
                CartePartages(Espaces.partages(contexte, enfant.id), Espaces.parrainage(contexte, enfant.id))
            }
        },
        confirmButton = { TextButton(onClick = { tour++ }) { Icon(Icons.Filled.Refresh, null); Text(" Actualiser") } },
        dismissButton = { TextButton(onClick = fermer) { Icon(Icons.Filled.Close, null); Text(" Fermer") } },
    )
}

/** Les partages du lien, l'abonnement et le parrainage de l'enfant, en lecture. */
@Composable
internal fun CartePartages(partages: Int?, p: JSONObject?) {
    val contexte = LocalContext.current
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("🎁 Partages Et Parrainage", fontWeight = FontWeight.Bold, color = Marine)
            Text(if (partages == null) "Partages : pas encore reçus du téléphone de l'enfant." else "Lien de l'application partagé avec $partages contact(s) différent(s)", fontSize = 13.sp)
            if (p == null) {
                Text("Parrainage non reçu : l'enfant doit être connecté à son compte en ligne.", fontSize = 12.sp)
                return@Column
            }
            Text("Abonnement : " + p.optString("abonnement").ifBlank { "aucun en cours" }, fontSize = 13.sp)
            if (p.optString("code").isNotBlank()) Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Code de parrainage : ${p.optString("code")}", fontSize = 13.sp, modifier = Modifier.weight(1f))
                IconButton(onClick = {
                    contexte.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, Abonnement.texteInvitation(p.optString("code"))), "Partager le code").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }) { Icon(Icons.Filled.Share, "Partager le code de parrainage", tint = Marine) }
            }
            if (p.has("requis")) {
                Text("Parrainages réussis : ${p.optInt("enCours")} / ${p.optInt("requis")}", fontSize = 13.sp)
                Text("Points : ${p.optInt("solde")} disponible(s), ${p.optInt("gagnes")} gagné(s) · ${p.optInt("joursGagnes")} jour(s) d'abonnement obtenus", fontSize = 13.sp)
            }
        }
    }
}

/** Progression, évaluations, matières et cours d'un apprenant. */
@Composable
fun ResumeSuivi(d: JSONObject) {
    fun liste(nom: String) = d.optJSONArray(nom).let { a -> if (a == null) emptyList() else (0 until a.length()).map { a.getJSONObject(it) } }
    fun jour(ms: Long) = java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.FRANCE).format(java.util.Date(ms))
    var ouverte by remember { mutableIntStateOf(-1) }
    @Composable fun titre(t: String) = Text(t, fontWeight = FontWeight.Bold, color = Marine, modifier = Modifier.padding(top = 8.dp))

    titre("📈 Progression")
    if (liste("progression").isEmpty()) Text("Aucune réponse évaluée pour le moment.", fontSize = 13.sp)
    liste("progression").forEach { p ->
        Text("${p.getString("matiere")} : ${Evaluation.note(p.getDouble("premiere"))} → ${Evaluation.note(p.getDouble("derniere"))} /10 (${p.getInt("reponses")} réponse(s))",
            fontSize = 13.sp, color = if (p.getDouble("derniere") >= 5) Color(0xFF15803D) else Color(0xFFB3261E))
    }
    titre("🎓 Évaluations")
    if (liste("evaluations").isEmpty()) Text("Aucune évaluation.", fontSize = 13.sp)
    liste("evaluations").forEach { e ->
        Text("${jour(e.getLong("le"))} · ${e.getString("matiere")} : ${e.getInt("repondues")}/${e.getInt("questions")} répondue(s)" +
            (if (e.isNull("note")) "" else " · ${Evaluation.note(e.getDouble("note"))}/10"), fontSize = 13.sp)
    }
    if (!d.has("matieres")) return
    titre("📚 Matières")
    if (liste("matieres").isEmpty()) Text("Aucune matière.", fontSize = 13.sp)
    liste("matieres").forEach { m -> Text("${m.getString("nom")} · coefficient ${Evaluation.note(m.getDouble("coefficient"))} · ${m.getInt("pages")} page(s)", fontSize = 13.sp) }
    titre("📄 Cours")
    if (liste("cours").isEmpty()) Text("Aucun cours.", fontSize = 13.sp)
    liste("cours").forEachIndexed { i, c ->
        Column(Modifier.fillMaxWidth().clickable { ouverte = if (ouverte == i) -1 else i }.padding(vertical = 4.dp)) {
            Text((if (ouverte == i) "▼ " else "▶ ") + "${c.getString("matiere")} · ${c.getString("chapitre").ifBlank { "Sans chapitre" }} · ${jour(c.getLong("le"))}", fontSize = 13.sp)
            if (ouverte == i) Text(c.getString("texte").ifBlank { "Texte pas encore reçu pour cette page." }, fontSize = 12.sp)
        }
    }
}

/** Dans l'espace d'une classe : publier (créateur) ou recevoir les nouveautés (inscrit). */
@Composable
internal fun BoutonClasse(cle: String) {
    val contexte = LocalContext.current
    val portee = rememberCoroutineScope()
    var occupe by remember { mutableStateOf(false) }
    TextButton(enabled = !occupe, onClick = {
        occupe = true
        portee.launch {
            Avis.montrer(contexte, if (cle.startsWith("a-")) "Publication en cours…" else "Actualisation en cours…", false)
            Avis.montrer(contexte, runCatching { withContext(Dispatchers.IO) { ClasseEspaces.synchroniser(contexte, cle) } }.getOrElse { erreurDe(it) })
            occupe = false
        }
    }) {
        Icon(if (cle.startsWith("a-")) Icons.Filled.CloudUpload else Icons.Filled.Refresh, null, tint = Marine)
        Text(if (cle.startsWith("a-")) " Publier" else " Actualiser", color = Marine)
    }
}

// ===== Mes classes : des groupes d'apprenants =====
@Composable
fun EcranClasses(modele: Modele, allerAuCompte: () -> Unit) {
    val contexte = LocalContext.current
    val portee = rememberCoroutineScope()
    var classes by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var ouverte by rememberSaveable { mutableStateOf("") }
    var saisie by remember { mutableStateOf("") }          // « creer » ou « rejoindre »
    var tour by remember { mutableIntStateOf(0) }
    val connecte = CompteEnLigne.connecte(contexte)
    var codeRecu by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(modele.classeDemande.value, connecte) {
        val code = modele.classeDemande.value ?: return@LaunchedEffect
        if (connecte) { modele.classeDemande.value = null; codeRecu = code; ouverte = ""; saisie = "rejoindre" }
    }

    LaunchedEffect(tour, ouverte) {
        if (connecte && ouverte.isEmpty()) runCatching { withContext(Dispatchers.IO) { Classes.appeler(contexte, "GET", "").getJSONArray("classes").objets() } }
            .onSuccess { classes = it }.onFailure { Avis.montrer(contexte, erreurDe(it)) }
    }
    if (!connecte) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Mes Classes", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("Les classes demandent un compte en ligne.")
            if (modele.classeDemande.value != null) Text("Invitation reçue : créez votre compte, puis revenez ici pour rejoindre la classe.", color = Feuille)
            Button(onClick = allerAuCompte) { Icon(Icons.Filled.Cloud, null); Text(" Mon Compte") }
        }
        return
    }
    if (ouverte.isNotEmpty()) {
        UneClasse(modele, ouverte) { ouverte = "" }
        return
    }
    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Mes Classes", fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            IconButton(onClick = { Avis.montrer(contexte, "Actualisation en cours…", false); tour++ }) { Icon(Icons.Filled.Refresh, "Actualiser", tint = Marine) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { saisie = "creer" }, modifier = Modifier.weight(1f)) { Icon(Icons.Filled.GroupAdd, null); Text(" Créer") }
            OutlinedButton(onClick = { saisie = "rejoindre" }, modifier = Modifier.weight(1f)) { Icon(Icons.Filled.Login, null); Text(" Rejoindre") }
        }
        if (classes.isEmpty()) Text("Aucune classe pour le moment.")
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(classes, key = { it.getString("id") }) { k ->
                Card(Modifier.fillMaxWidth().clickable { ouverte = k.getString("id") }) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Groups, null, tint = Feuille)
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(k.getString("nom"), fontWeight = FontWeight.Bold)
                            Text("${k.getInt("membres")} membre(s)" + if (k.getBoolean("admin")) " · vous l'administrez" else "", fontSize = 12.sp, color = Color.Gray)
                        }
                        Icon(Icons.Filled.ChevronRight, "Ouvrir")
                    }
                }
            }
        }
    }
    if (saisie.isNotEmpty()) {
        val creer = saisie == "creer"
        var texte by remember(saisie) { mutableStateOf(if (creer) "" else codeRecu) }
        var pseudo by remember(saisie) { mutableStateOf(modele.profil.value?.profil?.nom ?: "") }
        AlertDialog(
            onDismissRequest = { saisie = "" },
            title = { Text(if (creer) "Nouvelle Classe" else "Rejoindre Une Classe") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(texte, { texte = it.take(if (creer) 60 else 12) }, label = { Text(if (creer) "Nom de la classe *" else "Code de la classe *") },
                        leadingIcon = { Icon(Icons.Filled.Groups, null) }, singleLine = true)
                    OutlinedTextField(pseudo, { pseudo = it.take(60) }, label = { Text("Mon nom dans la classe *") }, leadingIcon = { Icon(Icons.Filled.Person, null) }, singleLine = true,
                        supportingText = { Text("Les membres ne voient ni votre numéro ni votre e-mail.") })
                }
            },
            confirmButton = {
                Button(enabled = texte.trim().length >= 2 && pseudo.trim().length >= 2, onClick = {
                    saisie = ""
                    portee.launch {
                        Avis.montrer(contexte, "Enregistrement en cours…", false)
                        runCatching { withContext(Dispatchers.IO) {
                            val corps = JSONObject().put("pseudo", pseudo.trim()).put(if (creer) "nom" else "code", texte.trim())
                            Classes.appeler(contexte, "POST", if (creer) "" else "/rejoindre", corps).getString("id")
                        } }.onSuccess { Avis.montrer(contexte, "✓ C'est fait."); ouverte = it }.onFailure { Avis.montrer(contexte, erreurDe(it)) }
                    }
                }) { Icon(Icons.Filled.Check, null); Text(" Enregistrer") }
            },
            dismissButton = { TextButton(onClick = { saisie = "" }) { Icon(Icons.Filled.Close, null); Text(" Fermer") } },
        )
    }
}

/** Une classe ouverte : discussion et partages, comme un groupe. */
@Composable
private fun UneClasse(modele: Modele, id: String, retour: () -> Unit) {
    val contexte = LocalContext.current
    val portee = rememberCoroutineScope()
    val epreuves by modele.epreuves.collectAsState()
    val questions by modele.questions.collectAsState()
    val matieres by modele.matieres.collectAsState()
    var vue by remember { mutableStateOf<JSONObject?>(null) }
    var tour by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf("") }
    var fenetre by remember { mutableStateOf("") }       // « membres », « partager » ou « planning:<id> »
    BackHandler(onBack = retour)

    LaunchedEffect(tour) {
        runCatching { withContext(Dispatchers.IO) {
            val base = Base.ouvrir(contexte).acces()
            Classes.envoyerScores(contexte, base, id)
            Classes.appeler(contexte, "GET", "/$id")
        } }.onSuccess { vue = it }.onFailure { Avis.montrer(contexte, erreurDe(it)) }
    }

    /** Un appel au serveur ou un import, avec message avant et après, puis relecture. */
    fun faire(annonce: String, travail: suspend () -> String) = portee.launch {
        Avis.montrer(contexte, annonce, false)
        Avis.montrer(contexte, runCatching { withContext(Dispatchers.IO) { travail() } }.getOrElse { erreurDe(it) })
        tour++
    }
    fun envoyer(type: String, titre: String, contenu: suspend () -> String) = faire("Envoi en cours…") {
        Classes.appeler(contexte, "POST", "/$id/elements", JSONObject().put("type", type).put("titre", titre).put("contenu", contenu()))
        "✓ Envoyé à la classe."
    }

    val v = vue
    Column(Modifier.fillMaxSize().padding(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = retour) { Icon(Icons.Filled.ArrowBack, "Retour aux classes") }
            Text(v?.getString("nom") ?: "Classe", fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            IconButton(onClick = { Avis.montrer(contexte, "Actualisation en cours…", false); tour++ }) { Icon(Icons.Filled.Refresh, "Actualiser", tint = Marine) }
            IconButton(enabled = v != null, onClick = { fenetre = "membres" }) { Icon(Icons.Filled.Info, "Membres et réglages", tint = Marine) }
        }
        if (v != null) {
            val admin = v.getBoolean("admin")
            Button(modifier = Modifier.fillMaxWidth(), onClick = {
                portee.launch {
                    Avis.montrer(contexte, "Ouverture de la classe en cours…", false)
                    runCatching { withContext(Dispatchers.IO) { ClasseEspaces.ouvrir(contexte, id, v.getString("nom"), admin) } }
                        .onSuccess { ouvrirEspace(contexte, it) }.onFailure { Avis.montrer(contexte, erreurDe(it)) }
                }
            }) {
                Icon(if (admin) Icons.Filled.Edit else Icons.Filled.School, null)
                Text(if (admin) " Administrer La Classe" else " Entrer Dans La Classe")
            }
            if (admin) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(modifier = Modifier.weight(1f), onClick = { inviter(contexte, v.getString("nom"), v.getString("code")) }) {
                    Icon(Icons.Filled.Share, null); Text(" Inviter Par WhatsApp")
                }
                OutlinedButton(modifier = Modifier.weight(1f), onClick = { fenetre = "inscrits" }) { Icon(Icons.Filled.TrendingUp, null); Text(" Inscrits") }
            }
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(v?.getJSONArray("elements")?.objets() ?: emptyList(), key = { it.getString("id") }) { e ->
                val type = e.getString("type")
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(e.getString("auteur"), fontWeight = FontWeight.Bold, color = Feuille, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            Text(Abonnement.dateFin(e.getString("le")), fontSize = 11.sp, color = Color.Gray)
                            if (e.getBoolean("a_moi") || v!!.getBoolean("admin")) IconButton(onClick = {
                                faire("Suppression en cours…") { Classes.appeler(contexte, "DELETE", "/$id/elements/${e.getString("id")}"); "✓ Supprimé." }
                            }) { Icon(Icons.Filled.Delete, "Supprimer", modifier = Modifier.size(18.dp)) }
                        }
                        if (type == "message") Text(e.getString("contenu"))
                        else {
                            Text(when (type) { "matieres" -> "📚 Matières et cours"; "planning" -> "🗓️ Planning"; else -> "📝 Évaluation · ${e.getString("titre")}" }, fontWeight = FontWeight.Bold)
                            OutlinedButton(onClick = {
                                if (type == "planning") fenetre = "planning:${e.getString("id")}"
                                else faire("Reprise en cours…") {
                                    val base = Base.ouvrir(contexte).acces()
                                    if (type == "matieres") "✓ ${Classes.reprendreMatieres(base, e.getString("contenu"))} page(s) ajoutée(s)."
                                    else if (Classes.reprendreEvaluation(contexte, base, id, e.getString("id"), e.getString("contenu"))) "✓ Évaluation ajoutée dans l'onglet Eval."
                                    else "Cette évaluation est déjà chez vous."
                                }
                            }) { Icon(Icons.Filled.Download, null); Text(if (type == "evaluation") " La Traiter" else " Reprendre Chez Moi") }
                            e.getJSONArray("scores").objets().forEach { s -> Text("• ${s.getString("nom")} : ${Evaluation.note(s.getDouble("note"))}/10", fontSize = 13.sp) }
                        }
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (v?.optBoolean("admin") == true) IconButton(onClick = { fenetre = "partager" }) { Icon(Icons.Filled.AttachFile, "Partager un contenu", tint = Marine) }
            OutlinedTextField(message, { message = it.take(2000) }, placeholder = { Text("Message") }, modifier = Modifier.weight(1f), maxLines = 3)
            IconButton(enabled = message.isNotBlank(), onClick = { val m = message.trim(); message = ""; envoyer("message", "") { m } }) {
                Icon(Icons.Filled.Send, "Envoyer", tint = Marine)
            }
        }
    }

    if (fenetre == "inscrits" && v != null) FenetreInscrits(v, { tour++ }) { fenetre = "" }

    if (fenetre == "partager") AlertDialog(
        onDismissRequest = { fenetre = "" },
        title = { Text("Partager Avec La Classe") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                LigneChoix("Mes matières et le texte de mes cours", Icons.Filled.MenuBook) { fenetre = ""; envoyer("matieres", "Matières") { Classes.exporterMatieres(Base.ouvrir(contexte).acces()) } }
                LigneChoix("Mon planning de la semaine", Icons.Filled.CalendarMonth) { fenetre = ""; envoyer("planning", "Planning") { Classes.exporterPlanning(Base.ouvrir(contexte).acces()) } }
                epreuves.take(10).forEach { ep ->
                    val siennes = questions.filter { it.epreuveId == ep.id }
                    val nom = matieres.firstOrNull { it.id == ep.matiereId }?.nom ?: return@forEach
                    if (siennes.isNotEmpty()) LigneChoix("Évaluation $nom (${siennes.size} questions)", Icons.Filled.Quiz) {
                        fenetre = ""; envoyer("evaluation", nom) { Classes.exporterEvaluation(nom, siennes) }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = { fenetre = "" }) { Icon(Icons.Filled.Close, null); Text(" Fermer") } },
    )

    if (fenetre.startsWith("planning:")) {
        val e = v?.getJSONArray("elements")?.objets()?.firstOrNull { it.getString("id") == fenetre.removePrefix("planning:") }
        AlertDialog(
            onDismissRequest = { fenetre = "" },
            title = { Text("Remplacer mon planning ?") },
            text = { Text("Vos séances de la semaine seront remplacées par celles de ${e?.getString("auteur")}.") },
            confirmButton = { Button(enabled = e != null, onClick = {
                fenetre = ""
                faire("Reprise en cours…") { "✓ ${Classes.reprendrePlanning(Base.ouvrir(contexte).acces(), e!!.getString("contenu"))} séance(s) reprises." }
            }) { Icon(Icons.Filled.Check, null); Text(" Remplacer") } },
            dismissButton = { TextButton(onClick = { fenetre = "" }) { Icon(Icons.Filled.Close, null); Text(" Annuler") } },
        )
    }

    if (fenetre == "membres" && v != null) {
        val admin = v.getBoolean("admin")
        var nom by remember { mutableStateOf(v.getString("nom")) }
        AlertDialog(
            onDismissRequest = { fenetre = "" },
            title = { Text("Membres Et Réglages") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Code : ${v.getString("code")}", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Marine, modifier = Modifier.weight(1f))
                        IconButton(onClick = {
                            contexte.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                                .putExtra(Intent.EXTRA_TEXT, "Rejoins ma classe « ${v.getString("nom")} » sur Pollen-i (Plus → Mes Classes → Rejoindre) avec le code ${v.getString("code")}"), "Inviter"))
                        }) { Icon(Icons.Filled.Share, "Partager le code", tint = Marine) }
                    }
                    if (admin) {
                        OutlinedTextField(nom, { nom = it.take(60) }, label = { Text("Nom de la classe") }, singleLine = true)
                        if (nom != v.getString("nom")) Text("Modifié, non enregistré", color = Miel, fontSize = 12.sp)
                        Button(enabled = nom.trim().length >= 2 && nom != v.getString("nom"), onClick = {
                            fenetre = ""; faire("Enregistrement en cours…") { Classes.appeler(contexte, "POST", "/$id/renommer", JSONObject().put("nom", nom.trim())); "✓ Classe renommée." }
                        }) { Icon(Icons.Filled.Check, null); Text(" Enregistrer") }
                        TextButton(onClick = { fenetre = ""; faire("Changement en cours…") { Classes.appeler(contexte, "POST", "/$id/code"); "✓ Nouveau code : l'ancien ne marche plus." } }) {
                            Icon(Icons.Filled.Autorenew, null); Text(" Changer Le Code")
                        }
                    }
                    v.getJSONArray("membres").objets().forEach { m ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(if (m.getBoolean("admin")) Icons.Filled.Star else Icons.Filled.Person, null, tint = Feuille)
                            Text(m.getString("nom") + if (m.getBoolean("moi")) " (moi)" else "", modifier = Modifier.weight(1f).padding(start = 8.dp))
                            if (admin && !m.getBoolean("moi")) IconButton(onClick = {
                                fenetre = ""; faire("Retrait en cours…") { Classes.appeler(contexte, "POST", "/$id/retirer", JSONObject().put("membre", m.getString("ref"))); "✓ Membre retiré." }
                            }) { Icon(Icons.Filled.PersonRemove, "Retirer ${m.getString("nom")}") }
                        }
                    }
                    OutlinedButton(onClick = {
                        fenetre = ""
                        portee.launch {
                            runCatching { withContext(Dispatchers.IO) { Classes.appeler(contexte, "POST", "/$id/quitter") } }
                                .onSuccess { ClasseEspaces.retirer(contexte, ClasseEspaces.cle(id, false)); ClasseEspaces.retirer(contexte, ClasseEspaces.cle(id, true)); Avis.montrer(contexte, "✓ Vous avez quitté la classe."); retour() }.onFailure { Avis.montrer(contexte, erreurDe(it)) }
                        }
                    }) { Icon(Icons.Filled.ExitToApp, null); Text(" Quitter La Classe") }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { fenetre = "" }) { Icon(Icons.Filled.Close, null); Text(" Fermer") } },
        )
    }
}

/** Lien d'inscription envoyé par WhatsApp (ou par une autre application s'il n'est pas installé). */
private fun inviter(contexte: android.content.Context, nom: String, code: String) {
    val texte = "Inscris-toi à ma classe « $nom » sur Pollen-i : ${BuildConfig.API_SUIVI}/classe#$code (code $code)"
    runCatching { contexte.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://wa.me/?text=" + android.net.Uri.encode(texte))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        .onFailure { contexte.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, texte), "Inviter")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/** La liste des inscrits et la progression de chacun (réservée au créateur). */
@Composable
private fun FenetreInscrits(v: JSONObject, actualiser: () -> Unit, fermer: () -> Unit) {
    val contexte = LocalContext.current
    var choisi by remember { mutableStateOf("") }
    val inscrits = v.getJSONArray("membres").objets().filter { !it.getBoolean("moi") }
    AlertDialog(
        onDismissRequest = fermer,
        title = { Text("Inscrits (${inscrits.size})") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (inscrits.isEmpty()) Text("Aucun inscrit : envoyez l'invitation.")
                inscrits.forEach { m ->
                    val ref = m.getString("ref")
                    val progres = m.optJSONObject("progres")
                    val notes = progres?.optJSONArray("progression")?.objets()?.map { it.getDouble("derniere") }.orEmpty()
                    Column(Modifier.fillMaxWidth().clickable { choisi = if (choisi == ref) "" else ref }.padding(vertical = 6.dp)) {
                        Text((if (choisi == ref) "▼ " else "▶ ") + m.getString("nom"), fontWeight = FontWeight.Bold)
                        Text(if (notes.isEmpty()) "Aucune réponse pour le moment" else "Moyenne des dernières notes : ${Evaluation.note(notes.average())}/10",
                            fontSize = 12.sp, color = Color.Gray)
                    }
                    if (choisi == ref && progres != null) ResumeSuivi(progres)
                }
            }
        },
        confirmButton = { TextButton(onClick = { Avis.montrer(contexte, "Actualisation en cours…", false); actualiser() }) { Icon(Icons.Filled.Refresh, null); Text(" Actualiser") } },
        dismissButton = { TextButton(onClick = fermer) { Icon(Icons.Filled.Close, null); Text(" Fermer") } },
    )
}

@Composable
private fun LigneChoix(texte: String, picto: ImageVector, choisir: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = choisir).padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(picto, null, tint = Marine); Text(texte, modifier = Modifier.padding(start = 12.dp))
    }
}
