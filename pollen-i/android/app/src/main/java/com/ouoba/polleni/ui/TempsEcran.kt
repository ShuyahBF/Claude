package com.ouoba.polleni.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ouoba.polleni.*
import kotlinx.coroutines.delay

/** Compte le temps d'écran et pose la pause PAR-DESSUS l'application : rien de ce qui était en cours n'est perdu. */
@Composable
internal fun GardeTempsEcran() {
    val c = LocalContext.current
    var reste by remember { mutableStateOf(TempsEcran.restePause(c)) }
    LaunchedEffect(Unit) {
        while (true) {
            TempsEcran.battre(c)
            reste = TempsEcran.restePause(c)
            delay(1000)
        }
    }
    if (reste <= 0) return
    Dialog(onDismissRequest = {}, properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = false, dismissOnClickOutside = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Filled.Bedtime, null, Modifier.size(64.dp))
                Text("C'est L'heure De La Pause", fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                val secondes = (reste + 999) / 1000
                Text("%d:%02d".format(secondes / 60, secondes % 60), fontSize = 48.sp, fontWeight = FontWeight.Bold)
                Text("Vous avez passé 1 h 30 sur Pollen-i. Posez le téléphone, reposez vos yeux, buvez de l'eau et bougez un peu.", textAlign = TextAlign.Center)
                Text("Vos rappels continuent de sonner.", fontSize = 13.sp, textAlign = TextAlign.Center)
            }
        }
    }
}

/** Case « Temps D'écran » de la page « Plus » : temps déjà passé et durée de la pause, au choix de l'utilisateur. */
@Composable
internal fun TuileTempsEcran(modifier: Modifier) {
    val c = LocalContext.current
    var ouverte by remember { mutableStateOf(false) }
    TuilePlus(Icons.Filled.Timer, "Temps D'écran", modifier) { ouverte = true }
    if (!ouverte) return
    var choix by remember { mutableStateOf(TempsEcran.pauseChoisie(c)) }
    var liste by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest = { ouverte = false }, title = { Text("Temps D'écran") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (TempsEcran.exempte(c)) Text("Super-administrateur : aucune limite.")
                else {
                    val minutes = TempsEcran.cumul(c) / 60_000
                    Text("Temps passé depuis la dernière pause : $minutes min sur 90.")
                    Text("Après 1 h 30, Pollen-i s'arrête le temps de la pause.")
                }
                Box {
                    OutlinedButton(onClick = { liste = true }) { Icon(Icons.Filled.Bedtime, null); Text(" Pause : $choix min ▾") }
                    DropdownMenu(liste, { liste = false }) {
                        TempsEcran.PAUSES.forEach { DropdownMenuItem(text = { Text("$it min") }, onClick = { choix = it; liste = false }) }
                    }
                }
                if (choix != TempsEcran.pauseChoisie(c)) Text("Modifié, non enregistré", fontSize = 12.sp)
            }
        },
        confirmButton = {
            TextButton(enabled = choix != TempsEcran.pauseChoisie(c), onClick = {
                TempsEcran.choisirPause(c, choix); Avis.montrer(c, "✓ Pause de $choix minutes enregistrée.", false); ouverte = false
            }) { Icon(Icons.Filled.Check, null); Text(" Enregistrer") }
        },
        dismissButton = { TextButton(onClick = { ouverte = false }) { Icon(Icons.Filled.Close, null); Text(" Fermer") } })
}
