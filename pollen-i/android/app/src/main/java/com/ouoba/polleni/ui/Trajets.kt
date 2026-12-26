package com.ouoba.polleni.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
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

// ===== Sécurité : enregistrement des trajets =====
@Composable
fun SectionTrajets(modele: Modele, profil: Profil) {
    val contexte = LocalContext.current
    var expliquer by remember { mutableStateOf(false) }
    var voir by remember { mutableStateOf(false) }

    fun activer() {
        modele.enregistrerProfil(profil.copy(suiviTrajets = true))
        ServiceTrajets.demarrer(contexte)
        Toast.makeText(contexte, "Enregistrement des trajets activé", Toast.LENGTH_LONG).show()
    }
    val demande = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r.values.any { it }) activer()
        else Toast.makeText(contexte, "Sans autorisation de localisation, aucun trajet n'est enregistré", Toast.LENGTH_LONG).show()
    }

    Text("Ma Sécurité", fontWeight = FontWeight.Bold, color = Feuille)
    Coche("Enregistrer mes trajets", profil.suiviTrajets) { veut ->
        if (veut) expliquer = true
        else {
            modele.enregistrerProfil(profil.copy(suiviTrajets = false))
            ServiceTrajets.arreter(contexte)
        }
    }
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

/** Les points d'une journée : un toucher ouvre la carte ; on peut envoyer la dernière position à un proche. */
@Composable
private fun FenetreTrajets(modele: Modele, fermer: () -> Unit) {
    val contexte = LocalContext.current
    val positions by modele.positions.collectAsState()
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
    catch (e: ActivityNotFoundException) { Toast.makeText(contexte, "Aucune application pour ouvrir la carte", Toast.LENGTH_LONG).show() }

    Fenetre("Mes Trajets", Icons.Filled.Place, fermer) {
        if (positions.isEmpty()) Text("Aucun point enregistré pour le moment.")
        else {
            Liste("Jour", choisi, parJour.keys.toList(), { it }, { jour = it; combien = 30 })
            Button(modifier = Modifier.fillMaxWidth(), onClick = {
                val p = positions.first()
                val texte = "Ma position à ${moment(p).format(DateTimeFormatter.ofPattern("HH:mm 'le' dd/MM"))} : ${lienCarte(p.latitude, p.longitude)}"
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
