package com.ouoba.polleni.ui

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ouoba.polleni.*
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val TYPES = listOf("cnib" to "CNIB (parents, créateurs de classe, apprenants qui en ont une)",
    "justificatif" to "Justificatif d'établissement avec en-tête (apprenants sans CNIB)")

private fun etatLisible(statut: String, niveau: String) = when {
    niveau == "adulte" -> "✔ Pièce validée (adulte)"
    niveau == "apprenant" -> "✔ Pièce validée (apprenant)"
    statut == "a_verifier" -> "⏳ En attente de vérification"
    statut == "rejetee" -> "✖ Pièce refusée"
    else -> "Aucune pièce envoyée"
}

/** Une fenêtre qui occupe l'écran, avec son bouton « Fermer ». */
@Composable
private fun PleinEcran(fermer: () -> Unit, contenu: @Composable () -> Unit) = Dialog(onDismissRequest = fermer, properties = DialogProperties(usePlatformDefaultWidth = false)) {
    Surface(Modifier.fillMaxSize()) {
        Column {
            TextButton(onClick = fermer, modifier = Modifier.align(Alignment.End)) { Icon(Icons.Filled.Close, null); Text(" Fermer") }
            Box(Modifier.weight(1f).fillMaxWidth()) { contenu() }
        }
    }
}

// ===== Ma pièce d'identité : photo envoyée au serveur, contrôlée puis validée =====
@Composable
internal fun EcranIdentite() {
    val c = LocalContext.current
    val portee = rememberCoroutineScope()
    var etat by remember { mutableStateOf(Identite.etat(c)) }
    var type by remember { mutableStateOf("cnib") }
    var nom by remember { mutableStateOf(Identite.etat(c).optString("nom")) }
    var occupe by remember { mutableStateOf(false) }
    val fichier = remember { File(File(c.cacheDir, "partage").apply { mkdirs() }, "piece.jpg") }
    LaunchedEffect(Unit) { etat = withContext(Dispatchers.IO) { Identite.actualiser(c) } }

    fun envoyer() = portee.launch {
        occupe = true
        Avis.montrer(c, "Envoi et contrôle de la pièce en cours…", false)
        Avis.montrer(c, runCatching { withContext(Dispatchers.IO) { Identite.deposer(c, type, nom, photoAEnvoyer(fichier)) } }.getOrElse { it.message ?: "Envoi impossible : vérifiez votre connexion Internet." }, true)
        fichier.delete()                                  // la photo ne reste pas sur le téléphone
        etat = Identite.etat(c)
        occupe = false
    }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { if (it && fichier.length() > 0) envoyer() }
    val galerie = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { adresse ->
        adresse ?: return@rememberLauncherForActivityResult
        val copie = runCatching { c.contentResolver.openInputStream(adresse)!!.use { e -> fichier.outputStream().use { e.copyTo(it) } } }.isSuccess
        if (copie) envoyer() else Avis.montrer(c, "Image illisible", true)
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Ma Pièce D'identité", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("Pour la sécurité de tous, les parents et créateurs de classe fournissent leur CNIB ; les apprenants sans CNIB, une carte d'établissement, " +
            "un certificat ou un reçu d'inscription avec en-tête. La photo est lue par une IA puis, au besoin, par le super-administrateur ; " +
            "elle est chiffrée et effacée dès la décision.", fontSize = 13.sp)
        if (!CompteEnLigne.connecte(c)) Text("Connectez d'abord votre compte en ligne (Plus → Mon Compte En Ligne).", fontWeight = FontWeight.Bold, color = Marine)
        else {
            Text(etatLisible(etat.optString("statut"), etat.optString("niveau")), fontWeight = FontWeight.Bold, color = Marine)
            etat.optJSONArray("raisons")?.let { r -> (0 until r.length()).forEach { Text(r.getString(it), fontSize = 13.sp) } }
            Liste("Type De Pièce", type, TYPES.map { it.first }, { t -> TYPES.first { it.first == t }.second }, { type = it })
            OutlinedTextField(nom, { nom = it.take(120) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Nom et prénoms écrits sur la pièce") })
            val pret = !occupe && nom.trim().length >= 4
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = pret, onClick = {
                    try { camera.launch(androidx.core.content.FileProvider.getUriForFile(c, "com.ouoba.polleni.fichiers", fichier)) }
                    catch (e: ActivityNotFoundException) { Avis.montrer(c, "Aucun appareil photo disponible", true) }
                }) { Icon(Icons.Filled.PhotoCamera, null); Spacer(Modifier.width(6.dp)); Text("Photographier") }
                OutlinedButton(enabled = pret, onClick = { galerie.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                    Icon(Icons.Filled.Image, null); Spacer(Modifier.width(6.dp)); Text("Importer")
                }
            }
        }
    }
}

/** « Plus » : accès à ma pièce d'identité. */
@Composable
internal fun CarteIdentite() {
    val c = LocalContext.current
    var ouvert by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth().clickable(role = Role.Button) { ouvert = true }) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Filled.Badge, null, tint = Feuille, modifier = Modifier.size(44.dp))
            Column {
                Text("Ma Pièce D'identité", fontWeight = FontWeight.Bold)
                Text(etatLisible(Identite.etat(c).optString("statut"), Identite.etat(c).optString("niveau")), fontSize = 12.sp)
            }
        }
    }
    if (ouvert) PleinEcran({ ouvert = false }) { EcranIdentite() }
}

// ===== Quand les règles sont actives : seuls les inscrits vérifiés et abonnés entrent =====
@Composable
internal fun PorteAcces(contenu: @Composable () -> Unit) {
    val c = LocalContext.current
    val portee = rememberCoroutineScope()
    var admis by remember { mutableStateOf(Identite.admis(c)) }
    var fenetre by remember { mutableStateOf("") }
    fun verifier(dire: Boolean) = portee.launch {
        if (dire) Avis.montrer(c, "Vérification en cours…", false)
        withContext(Dispatchers.IO) { Identite.actualiser(c) }
        admis = Identite.admis(c)
        if (dire && !admis) Avis.montrer(c, "Accès pas encore ouvert.", true)
    }
    LaunchedEffect(Unit) { verifier(false) }
    if (admis) { contenu(); return }
    val etat = Identite.etat(c)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Réservé Aux Inscrits", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("Pollen-i s'ouvre avec un compte connecté, une pièce d'identité validée et un abonnement en cours. Vos données restent sur ce téléphone.")
        Text((if (etat.optBoolean("connecte")) "✔" else "✖") + " Compte connecté")
        Text(etatLisible(etat.optString("statut"), etat.optString("niveau")))
        Text((if (etat.optBoolean("abonne")) "✔" else "✖") + " Abonnement en cours")
        Button(modifier = Modifier.fillMaxWidth(), onClick = { fenetre = "compte" }) { Icon(Icons.Filled.Person, null); Text(" Mon Compte") }
        Button(modifier = Modifier.fillMaxWidth(), onClick = { fenetre = "piece" }) { Icon(Icons.Filled.Badge, null); Text(" Ma Pièce D'identité") }
        Button(modifier = Modifier.fillMaxWidth(), onClick = { fenetre = "abonnement" }) { Icon(Icons.Filled.CreditCard, null); Text(" Abonnement") }
        OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = { verifier(true) }) { Icon(Icons.Filled.Refresh, null); Text(" Vérifier À Nouveau") }
    }
    if (fenetre.isNotEmpty()) PleinEcran({ fenetre = ""; verifier(false) }) {
        when (fenetre) {
            "compte" -> EcranCompte()
            "piece" -> EcranIdentite()
            else -> EcranAbonnement { fenetre = "compte" }
        }
    }
}
