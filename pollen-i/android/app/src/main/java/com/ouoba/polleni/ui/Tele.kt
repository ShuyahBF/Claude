package com.ouoba.polleni.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ouoba.polleni.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** À placer dans une page privée : tant qu'elle est ouverte, la télé n'en voit rien. */
@Composable
internal fun PagePrivee() = DisposableEffect(Unit) { Miroir.prive++; onDispose { Miroir.prive-- } }

internal fun erreurTele(e: Throwable) = if (e is IllegalStateException) e.message ?: "Impossible." else "Impossible : vérifiez la connexion Internet."

/** Relier la télé par le code qu'elle affiche, ou arrêter l'affichage. */
@Composable
internal fun FenetreTele(fermer: () -> Unit) {
    val c = LocalContext.current
    val portee = rememberCoroutineScope()
    var code by remember { mutableStateOf("") }
    var attente by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest = fermer, title = { Text("📺 Ma Télé") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (Tele.reliee.isNotEmpty()) Text("✓ Télé reliée. L'écran de Pollen-i s'y affiche. Le journal intime, le portefeuille, la pièce d'identité et le compte restent cachés.")
                if (Tele.reliee.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(Tele.paysage, { Tele.choisirPaysage(c, it); Avis.montrer(c, if (it) "✓ Format télé : téléphone à l'horizontale." else "✓ Format téléphone.", false) })
                    Text("  📺 Format télé (horizontal)\n  enregistré automatiquement", fontSize = 13.sp)
                }
                else {
                    Text("1. Sur la télé, ouvrez le navigateur Internet à l'adresse :")
                    Text(BuildConfig.API_SUIVI.removePrefix("https://") + "/tv", color = Marine, fontSize = 15.sp)
                    Text("2. Saisissez le code à 6 chiffres qu'elle affiche.")
                    OutlinedTextField(code, { code = it.filter(Char::isDigit).take(6) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Code de la télé *") },
                        leadingIcon = { Icon(Icons.Filled.Tv, null) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
            }
        },
        confirmButton = {
            if (Tele.reliee.isNotEmpty()) TextButton(onClick = {
                portee.launch { withContext(Dispatchers.IO) { Tele.arreter(c) }; Avis.montrer(c, "✓ La télé ne reçoit plus rien.", false) }
            }) { Icon(Icons.Filled.Stop, null); Text(" Arrêter") }
            else TextButton(enabled = code.length == 6 && !attente, onClick = {
                attente = true
                Avis.montrer(c, "Liaison avec la télé en cours…", false)
                portee.launch {
                    runCatching { withContext(Dispatchers.IO) { Tele.appairer(c, code) } }
                        .onSuccess { Avis.montrer(c, "✓ Télé reliée.", false); fermer() }
                        .onFailure { Avis.montrer(c, erreurTele(it), true) }
                    attente = false
                }
            }) { Icon(Icons.Filled.Link, null); Text(" Relier") }
        },
        dismissButton = { TextButton(onClick = fermer) { Icon(Icons.Filled.Close, null); Text(" Fermer") } })
}

/** Case « Ma Télé » de la page « Plus ». */
@Composable
internal fun TuileTele(modifier: Modifier) {
    var ouverte by remember { mutableStateOf(false) }
    val c = LocalContext.current
    LaunchedEffect(Unit) { Tele.charger(c) }
    TuilePlus(Icons.Filled.Tv, "Ma Télé", modifier) { ouverte = true }
    if (ouverte) FenetreTele { ouverte = false }
}
