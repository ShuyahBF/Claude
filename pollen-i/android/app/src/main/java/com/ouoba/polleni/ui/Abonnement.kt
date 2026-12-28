package com.ouoba.polleni.ui

import com.ouoba.polleni.Virement
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.Image
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.ouoba.polleni.Abonnement
import com.ouoba.polleni.Avis
import com.ouoba.polleni.CompteEnLigne
import com.ouoba.polleni.Droits
import com.ouoba.polleni.Formule
import com.ouoba.polleni.Offre
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Vert = Color(0xFF2E7D32)

private fun jour(ms: Long) = java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.FRANCE).format(java.util.Date(ms))

/** Ce que chaque formule ouvre. */
private fun contenu(f: Formule) = when {
    "polleni_platinium" in f.fonctions -> "Tous les services, 60 questions par mois"
    "polleni_pro" in f.fonctions -> "Basique + Journal Intime + Concentration, 30 questions par mois"
    else -> "Sans Journal Intime, Concentration ni Portefeuille, 10 questions par semaine"
}

// ===== Mon abonnement : formule en cours, achat, et parrainage à points =====
@Composable
fun EcranAbonnement(allerAuCompte: () -> Unit) {
    val contexte = LocalContext.current
    val portee = rememberCoroutineScope()
    var offre by remember { mutableStateOf<Offre?>(null) }
    var erreur by remember { mutableStateOf("") }
    var occupe by remember { mutableStateOf(false) }
    var aPayer by remember { mutableStateOf<Formule?>(null) }
    var codeParrain by remember { mutableStateOf("") }
    var codeAEnvoyer by remember { mutableStateOf("") }
    var virement by remember { mutableStateOf<Virement?>(null) }
    virement?.let { FenetreVirement(it) { virement = null } }
    if (codeAEnvoyer.isNotBlank()) FenetreEnvoiLien(codeAEnvoyer) { codeAEnvoyer = "" }
    val connecte = CompteEnLigne.connecte(contexte)

    fun message(e: Throwable) = if (e is IllegalStateException) e.message ?: "Impossible." else "Impossible : vérifiez la connexion Internet."

    /** Vérifie un paiement en attente puis relit l'offre ; « annoncer » = l'apprenant a appuyé sur Actualiser. */
    fun actualiser(annoncer: Boolean) = portee.launch {
        if (!CompteEnLigne.connecte(contexte)) return@launch
        occupe = true
        if (annoncer) Avis.montrer(contexte, "Actualisation en cours…", false)
        runCatching {
            withContext(Dispatchers.IO) {
                val statut = Abonnement.verifierPaiement(contexte)
                statut to Abonnement.charger(contexte)
            }
        }.onSuccess { (statut, o) ->
            offre = o; erreur = ""
            val dit = when (statut) {
                "paye" -> "✓ Paiement reçu : votre abonnement est actif."
                "echec" -> "Le paiement n'a pas abouti."
                "attente" -> "Paiement pas encore confirmé : actualisez dans un instant."
                else -> if (annoncer) "✓ Abonnement relu." else ""
            }
            if (dit.isNotEmpty()) Avis.montrer(contexte, dit)
        }.onFailure { erreur = message(it); if (annoncer) Avis.montrer(contexte, erreur) }
        occupe = false
    }

    // À l'ouverture et au retour de la page de paiement
    val cycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(cycle) {
        val ecoute = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) actualiser(false) }
        cycle.addObserver(ecoute)
        onDispose { cycle.removeObserver(ecoute) }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Mon Abonnement", fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            if (connecte) IconButton(enabled = !occupe, onClick = { actualiser(true) }) { Icon(Icons.Filled.Refresh, "Actualiser", tint = Marine) }
        }
        if (!connecte) {
            Text("L'abonnement est rattaché à votre compte en ligne : créez-le ou connectez-vous.")
            Button(onClick = allerAuCompte) { Icon(Icons.Filled.Cloud, null); Text(" Mon Compte") }
            return@Column
        }
        if (occupe) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (erreur.isNotEmpty()) Text(erreur, color = MaterialTheme.colorScheme.error)
        val o = offre ?: return@Column

        val actif = o.souscriptions.filter { it.actif }.maxByOrNull { it.expireLe }
        Carte("En Cours", if (actif == null) Icons.Filled.HourglassEmpty else Icons.Filled.Verified) {
            if (actif == null) Text("Aucun abonnement en cours.")
            else {
                Text(actif.nom, fontWeight = FontWeight.Bold)
                Text("Jusqu'au ${Abonnement.dateFin(actif.expireLe)} · ${actif.joursRestants} jour(s) restant(s)", color = Vert)
            }
        }

        val droit = Droits.courant(contexte)
        if (droit.niveau.isNotEmpty()) Text(
            (if (droit.niveau == "essai") "Essai gratuit jusqu'au ${jour(droit.essaiFin)}. " else "") +
                "Questions : ${droit.restant} restante(s) sur ${droit.quota} par ${droit.periode}.", color = Marine)
        Carte("Formules", Icons.Filled.WorkspacePremium) {
            if (o.formules.isEmpty()) Text("Aucune formule n'est proposée pour le moment.")
            o.formules.forEach { f ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(f.nom, fontWeight = FontWeight.Bold)
                        Text("${Abonnement.francs(f.prix)} · ${f.jours} jours", color = Marine)
                        Text(contenu(f), fontSize = 12.sp, color = Color.Gray)
                    }
                    Button(enabled = !occupe, onClick = { aPayer = f }) { Icon(Icons.Filled.Payments, null); Text(" Payer") }
                }
            }
            Text("PRO et PLATINIUM apparaissent dès que leur prix est fixé. Payer avant la fin ajoute la durée au temps restant.", fontSize = 12.sp, color = Color.Gray)
        }

        Carte("Parrainage", Icons.Filled.CardGiftcard) {
            o.points?.let { p ->
                Text("${p.requis} parrainages avec abonnement payant = ${p.points} points. 1 point = ${Abonnement.francs(p.valeur)}, changé en jours d'abonnement.", fontSize = 13.sp)
                LinearProgressIndicator(progress = { p.enCours.toFloat() / p.requis }, Modifier.fillMaxWidth())
                Text("${p.enCours} / ${p.requis} parrainages réussis")
                Text("Points gagnés : ${p.gagnes}" + (if (p.solde > 0) " (dont ${p.solde} en attente de votre abonnement)" else "") + " · jours offerts : ${p.joursGagnes}", fontSize = 13.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Mon code : ${o.code}", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Marine, modifier = Modifier.weight(1f))
                IconButton(onClick = {
                    codeAEnvoyer = o.code
                }) { Icon(Icons.Filled.Share, "Partager mon code", tint = Marine) }
            }
            if (!o.aUnParrain && o.souscriptions.isEmpty()) {
                OutlinedTextField(codeParrain, { codeParrain = it.take(20) }, label = { Text("Code de mon parrain") }, singleLine = true,
                    leadingIcon = { Icon(Icons.Filled.Person, null) }, supportingText = { Text("À saisir avant votre premier abonnement.") }, modifier = Modifier.fillMaxWidth())
                Button(enabled = !occupe && codeParrain.isNotBlank(), onClick = {
                    portee.launch {
                        occupe = true
                        Avis.montrer(contexte, "Enregistrement du code…", false)
                        runCatching { withContext(Dispatchers.IO) { Abonnement.parrain(contexte, codeParrain) } }
                            .onSuccess { Avis.montrer(contexte, "✓ Code enregistré."); actualiser(false) }
                            .onFailure { Avis.montrer(contexte, message(it)) }
                        occupe = false
                    }
                }) { Icon(Icons.Filled.Check, null); Text(" Enregistrer") }
            } else if (o.aUnParrain) Text("Votre parrain est enregistré.", fontSize = 13.sp, color = Color.Gray)
        }
    }

    aPayer?.let { f ->
        AlertDialog(
            onDismissRequest = { aPayer = null },
            title = { Text("Payer ${f.nom} ?") },
            text = { Text("${Abonnement.francs(f.prix)} pour ${f.jours} jours, par mobile money (page sécurisée PawaPay : Orange, Moov) ou par virement PI-SPI depuis votre banque.") },
            confirmButton = {
                Button(onClick = {
                    aPayer = null
                    portee.launch {
                        occupe = true
                        Avis.montrer(contexte, "Ouverture du paiement…", false)
                        runCatching { withContext(Dispatchers.IO) { Abonnement.acheter(contexte, f.id) } }
                            .onSuccess { contexte.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(it))) }
                            .onFailure { Avis.montrer(contexte, message(it)) }
                        occupe = false
                    }
                }) { Icon(Icons.Filled.Payments, null); Text(" Payer") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        aPayer = null
                        portee.launch {
                            occupe = true
                            Avis.montrer(contexte, "Préparation du virement PI-SPI…", false)
                            runCatching { withContext(Dispatchers.IO) { Abonnement.virement(contexte, f.id) } }
                                .onSuccess { virement = it }
                                .onFailure { Avis.montrer(contexte, message(it)) }
                            occupe = false
                        }
                    }) { Icon(Icons.Filled.AccountBalance, null); Text(" PI-SPI") }
                    TextButton(onClick = { aPayer = null }) { Icon(Icons.Filled.Close, null); Text(" Annuler") }
                }
            },
        )
    }
}

/** Payer par virement PI-SPI : le QR de la banque, puis la référence du virement, confirmée par SAWALI. */
@Composable
private fun FenetreVirement(v: Virement, fermer: () -> Unit) {
    val c = LocalContext.current
    val portee = rememberCoroutineScope()
    var reference by remember { mutableStateOf("") }
    var occupe by remember { mutableStateOf(false) }
    val image = remember(v.qr) {
        runCatching { android.util.Base64.decode(v.qr, android.util.Base64.DEFAULT).let { android.graphics.BitmapFactory.decodeByteArray(it, 0, it.size) }.asImageBitmap() }.getOrNull()
    }
    AlertDialog(
        onDismissRequest = fermer,
        title = { Text("Payer Par PI-SPI") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                image?.let { Image(it, "QR code PI-SPI de la banque", Modifier.size(200.dp).align(Alignment.CenterHorizontally)) }
                Text("Montant : ${v.montant}", fontWeight = FontWeight.Bold)
                SelectionContainer { Text("Référence à indiquer : ${v.reference}\nAdresse de paiement : ${v.adresse}", fontWeight = FontWeight.Bold, color = Marine) }
                if (v.beneficiaire.isNotBlank()) Text("Bénéficiaire : ${v.beneficiaire}", fontSize = 13.sp)
                Text(v.consigne, fontSize = 13.sp)
                OutlinedTextField(reference, { reference = it.take(120) }, label = { Text("Référence donnée par ma banque") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(enabled = !occupe && reference.trim().length >= 4, onClick = {
                portee.launch {
                    occupe = true
                    Avis.montrer(c, "Envoi de la référence en cours…", false)
                    runCatching { withContext(Dispatchers.IO) { Abonnement.declarerVirement(c, v.reference, reference) } }
                        .onSuccess { Avis.montrer(c, "✓ Référence envoyée : votre abonnement s'ouvre dès la confirmation."); fermer() }
                        .onFailure { Avis.montrer(c, it.message ?: "Envoi impossible") }
                    occupe = false
                }
            }) { Icon(Icons.Filled.Check, null); Text(" J'ai Viré") }
        },
        dismissButton = { TextButton(onClick = fermer) { Icon(Icons.Filled.Close, null); Text(" Fermer") } },
    )
}

@Composable
private fun Carte(titre: String, picto: ImageVector, contenu: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column {
            Row(Modifier.fillMaxWidth().background(Marine).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(picto, null, tint = Miel); Text("  $titre", color = Color.White, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = contenu)
        }
    }
}
