package com.ouoba.polleni.ui

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.graphics.Color
import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ouoba.polleni.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

// ===== Sécurité : enregistrement des trajets =====
@Composable
fun SectionTrajets(modele: Modele, profil: Profil) {
    val contexte = LocalContext.current
    var expliquer by remember { mutableStateOf(false) }
    var voir by remember { mutableStateOf(false) }
    val portee = rememberCoroutineScope()

    fun activer() {
        modele.enregistrerProfil(profil.copy(suiviTrajets = true))
        ServiceTrajets.demarrer(contexte)
        Avis.montrer(contexte, "Enregistrement des trajets activé", true)
    }
    val demande = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r.values.any { it }) activer()
        else Avis.montrer(contexte, "Sans autorisation de localisation, aucun trajet n'est enregistré", true)
    }

    // « Toujours autoriser » : nécessaire pour reprendre après un redémarrage
    var enFond by remember { mutableStateOf(ServiceTrajets.autoriseEnFond(contexte)) }
    val demandeFond = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { enFond = it }

    Text("Ma Sécurité", fontWeight = FontWeight.Bold, color = Feuille)
    Coche("Enregistrer mes trajets", profil.suiviTrajets) { veut ->
        if (veut) expliquer = true
        else {
            modele.enregistrerProfil(profil.copy(suiviTrajets = false))
            ServiceTrajets.arreter(contexte)
            if (Suivi.actif(contexte)) portee.launch {
                Avis.montrer(contexte, if (Suivi.arreter(contexte)) "Suivi du parent arrêté" else "Serveur injoignable : arrêtez aussi le suivi ci-dessous", true)
            }
        }
    }
    if (profil.suiviTrajets && !enFond && Build.VERSION.SDK_INT >= 29) {
        Text("Pour reprendre tout seul après un redémarrage, choisissez « Toujours autoriser ».", fontSize = 12.sp)
        OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = { demandeFond.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION) }) {
            Icon(Icons.Filled.RestartAlt, null); Spacer(Modifier.width(8.dp)); Text("Reprendre Après Redémarrage")
        }
    }
    SuiviParent(profil.suiviTrajets, profil.nom)
    OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = { voir = true }) {
        Icon(Icons.Filled.Place, null); Spacer(Modifier.width(8.dp)); Text("Voir et partager mes trajets")
    }

    if (expliquer) AlertDialog(
        onDismissRequest = { expliquer = false },
        title = { Text("Enregistrer mes trajets ?") },
        text = {
            Text("Votre position est notée pendant vos déplacements. Une notification reste affichée tant que c'est actif. " +
                "Les points restent sur ce téléphone pendant $JOURS_CONSERVES jours ; ils ne sont envoyés à personne sauf si vous les partagez. " +
                "Si vous êtes mineur(e), demandez l'accord de votre parent ou tuteur.")
        },
        confirmButton = {
            TextButton(onClick = {
                expliquer = false
                demande.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            }) { Text("J'accepte") }
        },
        dismissButton = { TextButton(onClick = { expliquer = false }) { Text("Annuler") } },
    )
    if (voir) FenetreTrajets(modele) { voir = false }
}

/** Inviter un parent, voir s'il a accepté, arrêter. */
@Composable
private fun SuiviParent(enregistrement: Boolean, nom: String) {
    val contexte = LocalContext.current
    val portee = rememberCoroutineScope()
    var actif by remember { mutableStateOf(Suivi.actif(contexte)) }
    var parent by remember { mutableStateOf(Suivi.acceptePar(contexte)) }
    var expliquer by remember { mutableStateOf(false) }
    var parWhatsApp by remember { mutableStateOf(false) }         // fenêtre « numéro du parent » d'un suivi déjà créé
    var numero by remember { mutableStateOf("") }
    var enCours by remember { mutableStateOf(false) }
    var remise by remember { mutableStateOf(Suivi.remise(contexte)) }
    fun message(t: String) = Avis.montrer(contexte, t, true)
    fun relu() { actif = Suivi.actif(contexte); parent = Suivi.acceptePar(contexte); remise = Suivi.remise(contexte) }
    // À l'ouverture de l'écran, on relit l'état (accord du parent, invitation remise ou non)
    LaunchedEffect(Unit) { if (actif) { runCatching { Suivi.synchroniser(contexte) }; relu() } }

    fun envoyerLien(lien: String) = contexte.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
        .putExtra(Intent.EXTRA_TEXT, "Suis mes trajets avec Pollen-i. Ouvre ce lien et accepte (ne le partage pas) :\n\n👤 *${nom.trim()}*\n$lien"), "Envoyer à mon parent"))

    /** Exécute une action réseau avec les messages « en cours » puis résultat. */
    fun action(annonce: String, travail: suspend () -> String) = portee.launch {
        enCours = true
        message(annonce)
        message(runCatching { travail() }.getOrElse { "Impossible : vérifiez la connexion Internet." })
        relu(); enCours = false
    }

    Text("Suivi par un parent", fontWeight = FontWeight.Bold)
    if (!actif) {
        OutlinedButton(modifier = Modifier.fillMaxWidth(), enabled = enregistrement && !enCours, onClick = { expliquer = true }) {
            Icon(Icons.Filled.FamilyRestroom, null); Spacer(Modifier.width(8.dp)); Text("Inviter Un Parent")
        }
        if (!enregistrement) Text("Activez d'abord « Enregistrer mes trajets ».", fontSize = 12.sp)
    } else {
        Text(if (parent.isNotEmpty()) "Suivi accepté par $parent."
            else if (Suivi.plusTard(contexte)) "Votre parent a répondu « Plus tard »."
            else if (remise == "remise") "Invitation remise. En attente de l'accord de votre parent."
            else "En attente de l'accord de votre parent.")
        if (parent.isEmpty() && remise == Suivi.NON_REMISE) AlerteNonRemise()
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(enabled = !enCours, onClick = {
                action("Actualisation en cours…") {
                    Suivi.synchroniser(contexte)
                    if (!Suivi.actif(contexte)) "Le suivi a été arrêté."
                    else if (Suivi.acceptePar(contexte).isEmpty()) "Pas encore accepté." else "Suivi actif, positions envoyées."
                }
            }) { Icon(Icons.Filled.Refresh, null); Text(" Actualiser") }
            if (parent.isEmpty()) OutlinedButton(onClick = { envoyerLien(Suivi.lien(contexte)) }) { Icon(Icons.Filled.Send, null); Text(" Le lien") }
        }
        if (parent.isEmpty()) OutlinedButton(modifier = Modifier.fillMaxWidth(), enabled = !enCours, onClick = { parWhatsApp = true }) {
            Icon(Icons.Filled.Chat, null); Text(" WhatsApp Par Liluvine")
        }
        TextButton(enabled = !enCours, onClick = {
            action("Arrêt du suivi en cours…") { if (Suivi.arreter(contexte)) "Suivi arrêté, positions effacées du serveur." else "Serveur injoignable : réessayez pour effacer." }
        }) { Icon(Icons.Filled.LinkOff, null); Text(" Arrêter le suivi") }
    }

    /** Crée le suivi si besoin, puis demande à Liluvine d'écrire au parent. */
    fun inviter(creer: Boolean) {
        val tel = numero.trim()
        action("Envoi de l'invitation en cours…") {
            if (creer) Suivi.creer(contexte)
            Suivi.inviter(contexte, tel, nom)
        }
    }

    if (expliquer) AlertDialog(
        onDismissRequest = { expliquer = false },
        title = { Text("Inviter un parent ?") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Après son accord, votre parent verra vos positions pendant vos déplacements. Elles partent chiffrées et se lisent avec son lien, " +
                    "que Liluvine lui envoie par WhatsApp avec les boutons « Accepter » et « Plus tard ». " +
                    "Elles s'effacent du serveur après 7 jours sans envoi, et vous pouvez arrêter à tout moment.")
                Champ(numero, { numero = it }, "WhatsApp du parent", Icons.Filled.Phone, "70 00 00 00", KeyboardType.Phone)
                TextButton(onClick = {
                    expliquer = false
                    action("Création du lien en cours…") { envoyerLien(Suivi.creer(contexte)); "Lien créé : envoyez-le à votre parent." }
                }) { Icon(Icons.Filled.Send, null); Text(" Envoyer Le Lien Moi-Même") }
            }
        },
        confirmButton = {
            TextButton(enabled = numero.count { it.isDigit() } >= 8, onClick = { expliquer = false; inviter(creer = true) }) {
                Text("J'accepte, Envoyer")
            }
        },
        dismissButton = { TextButton(onClick = { expliquer = false }) { Text("Annuler") } },
    )

    if (parWhatsApp) AlertDialog(
        onDismissRequest = { parWhatsApp = false },
        title = { Text("Envoyer par Liluvine") },
        text = { Champ(numero, { numero = it }, "WhatsApp du parent", Icons.Filled.Phone, "70 00 00 00", KeyboardType.Phone) },
        confirmButton = {
            TextButton(enabled = numero.count { it.isDigit() } >= 8, onClick = { parWhatsApp = false; inviter(creer = false) }) { Text("Envoyer") }
        },
        dismissButton = { TextButton(onClick = { parWhatsApp = false }) { Text("Annuler") } },
    )
}

/** Alerte : WhatsApp n'a pas livré l'invitation, avec ce qu'il faut faire. */
@Composable
internal fun AlerteNonRemise() = Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFFFDECEA))) {
    Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Icons.Filled.Warning, "Alerte", tint = Color(0xFFC62828))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Invitation non remise", fontWeight = FontWeight.Bold, color = Color(0xFF8E1B1B))
            Text("Votre parent n'a rien reçu : WhatsApp a refusé de livrer le message.", fontSize = 13.sp)
            Text("Demandez-lui d'écrire « bonjour » à Liluvine sur WhatsApp, puis renvoyez l'invitation dans les 24 heures. " +
                "Ou envoyez-lui le lien vous-même avec « Le lien ».", fontSize = 13.sp)
        }
    }
}

/** Les points d'une journée : un toucher ouvre la carte ; on peut envoyer la dernière position à un proche. */
@Composable
private fun FenetreTrajets(modele: Modele, fermer: () -> Unit) {
    val contexte = LocalContext.current
    val positions by modele.positions.collectAsState()
    var nomApprenant by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { nomApprenant = withContext(Dispatchers.IO) { com.ouoba.polleni.Identite.apprenant(contexte) } }
    var jour by remember { mutableStateOf("") }
    var croissant by remember { mutableStateOf(false) }
    var confirmer by remember { mutableStateOf(false) }
    var combien by remember { mutableIntStateOf(30) }
    val zone = ZoneId.systemDefault()
    fun moment(p: Position) = Instant.ofEpochMilli(p.quand).atZone(zone)
    val parJour = positions.groupBy { moment(it).format(DateTimeFormatter.ofPattern("dd/MM/yyyy")) }
    val choisi = jour.ifEmpty { parJour.keys.firstOrNull() ?: "" }
    val liste = parJour[choisi].orEmpty().let { if (croissant) it.sortedBy { p -> p.quand } else it.sortedByDescending { p -> p.quand } }

    fun ouvrir(i: Intent) = try { contexte.startActivity(i) }
    catch (e: ActivityNotFoundException) { Avis.montrer(contexte, "Aucune application pour ouvrir la carte", true) }

    Fenetre("Mes Trajets", Icons.Filled.Place, fermer) {
        if (positions.isEmpty()) Text("Aucun point enregistré pour le moment.")
        else {
            Liste("Jour", choisi, parJour.keys.toList(), { it }, { jour = it; combien = 30 })
            Button(modifier = Modifier.fillMaxWidth(), onClick = {
                val p = positions.first()
                val texte = (if (nomApprenant.isEmpty()) "" else "👤 $nomApprenant\n") + "Ma position à ${moment(p).format(DateTimeFormatter.ofPattern("HH:mm 'le' dd/MM"))} : ${lienCarte(p.latitude, p.longitude)}"
                ouvrir(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, texte), "Envoyer à un proche"))
            }) { Icon(Icons.Filled.Share, null); Spacer(Modifier.width(8.dp)); Text("Envoyer ma dernière position") }
            Row(Modifier.fillMaxWidth()) {
                Text("Heure " + if (croissant) "▲" else "▼", Modifier.weight(1f).clickable { croissant = !croissant }.padding(8.dp), fontWeight = FontWeight.Bold)
                Text("Précision", Modifier.padding(8.dp), fontWeight = FontWeight.Bold)
            }
            liste.take(combien).forEach { p ->
                Row(Modifier.fillMaxWidth().clickable { ouvrir(Intent(Intent.ACTION_VIEW, Uri.parse(lienCarte(p.latitude, p.longitude)))) }.padding(10.dp)) {
                    Text("📍 " + moment(p).format(DateTimeFormatter.ofPattern("HH:mm")), Modifier.weight(1f))
                    Text("± ${p.precisionMetres} m", textAlign = TextAlign.End, fontSize = 13.sp)
                }
            }
            if (liste.size > combien) TextButton(onClick = { combien += 30 }) { Text("Afficher plus (${liste.size - combien} autres)") }
            TextButton(onClick = { if (confirmer) { modele.effacerTrajets(); confirmer = false } else confirmer = true }) {
                Icon(Icons.Filled.Delete, null); Text(if (confirmer) "Toucher encore pour tout effacer" else "Effacer tous les trajets")
            }
        }
    }
}
