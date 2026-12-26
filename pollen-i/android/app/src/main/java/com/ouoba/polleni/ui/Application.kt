package com.ouoba.polleni.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ouoba.polleni.Modele

// ===== Aiguillage : inscription, verrou, puis les quatre onglets =====

enum class Onglet(val libelle: String, val picto: ImageVector) {
    PLANNING("Planning", Icons.Filled.CalendarMonth),
    MATIERES("Matières", Icons.Filled.MenuBook),
    COURS("Cours", Icons.Filled.PhotoCamera),
    CRENEAUX("Horaires", Icons.Filled.Schedule),
    PROFIL("Profil", Icons.Filled.Person),
}

@Composable
fun Application(modele: Modele) {
    val lu by modele.profil.collectAsState()
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        val profil = lu?.profil
        when {
            lu == null -> Unit                                   // lecture de la base en cours
            profil == null -> EcranInscription(modele)
            !modele.ouvert -> EcranVerrou(modele, profil)
            else -> Principal(modele, profil.rappels)
        }
    }
}

@Composable
private fun Principal(modele: Modele, rappels: Boolean) {
    var onglet by remember { mutableStateOf(Onglet.PLANNING) }
    // Android 13 et plus : sans cette autorisation, aucune alerte de Liluvine ne peut s'afficher
    val demande = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(rappels) { if (rappels && Build.VERSION.SDK_INT >= 33) demande.launch(Manifest.permission.POST_NOTIFICATIONS) }

    Scaffold(bottomBar = { BarreOnglets(onglet) { onglet = it } }) { marges ->
        Box(Modifier.fillMaxSize().padding(marges)) {
            when (onglet) {
                Onglet.PLANNING -> EcranPlanning(modele)
                Onglet.MATIERES -> EcranMatieres(modele)
                Onglet.COURS -> EcranCours(modele)
                Onglet.CRENEAUX -> EcranCreneaux(modele)
                Onglet.PROFIL -> EcranProfil(modele)
            }
        }
    }
}

/** L'onglet actif, et lui seul : texte blanc en gras sur bleu marine, petit trait miel sous le texte. */
@Composable
private fun BarreOnglets(actif: Onglet, choisir: (Onglet) -> Unit) {
    Row(Modifier.fillMaxWidth().background(Color.White).navigationBarsPadding().padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Onglet.entries.forEach { o ->
            val choisi = o == actif
            val couleur = if (choisi) Color.White else Marine
            Column(
                Modifier.weight(1f).background(if (choisi) Marine else Color.Transparent, MaterialTheme.shapes.medium)
                    .clickable(role = Role.Tab) { choisir(o) }.semantics { selected = choisi }.padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(o.picto, null, tint = couleur)
                Column(Modifier.width(IntrinsicSize.Max), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(o.libelle, color = couleur, fontSize = 12.sp, textAlign = TextAlign.Center, maxLines = 1,
                        fontWeight = if (choisi) FontWeight.Bold else FontWeight.Normal)
                    Box(Modifier.fillMaxWidth().height(3.dp).background(if (choisi) Miel else Color.Transparent))
                }
            }
        }
    }
}
