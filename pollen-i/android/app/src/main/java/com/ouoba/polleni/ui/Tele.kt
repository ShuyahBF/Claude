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

/** L'écran affiché décrit à la télé ce qu'il montre : elle le reproduit quand elle suit le téléphone. */
@Composable
internal fun PageTele(page: org.json.JSONObject) {
    val texte = page.toString()
    val dernier = rememberUpdatedState(texte)
    SideEffect { Tele.page = texte }
    DisposableEffect(Unit) { onDispose { if (Tele.page == dernier.value) { Tele.page = ""; Tele.defile = 0 } } }
}

/** La hauteur de défilement de l'écran part aussi vers la télé (par pas de 1 %). */
@Composable
internal fun DefilementTele(etat: androidx.compose.foundation.ScrollState) {
    LaunchedEffect(etat.value, etat.maxValue) {
        Tele.defile = if (etat.maxValue in 1 until Int.MAX_VALUE) (etat.value * 100L / etat.maxValue).toInt() * 10 else 0
    }
}

@Composable
internal fun DefilementTele(etat: androidx.compose.foundation.lazy.LazyListState) {
    val hauteur by remember(etat) { derivedStateOf { hauteurListe(etat) } }
    LaunchedEffect(hauteur) { Tele.defile = hauteur }
}

/** Liste paresseuse : rang de la première ligne visible (et sa part cachée) rapporté aux lignes qu'il reste à faire défiler. */
private fun hauteurListe(etat: androidx.compose.foundation.lazy.LazyListState): Int {
    val visibles = etat.layoutInfo.visibleItemsInfo
    val premiere = visibles.firstOrNull() ?: return 0
    if (!etat.canScrollBackward) return 0
    if (!etat.canScrollForward) return 1000
    val cachee = if (premiere.size > 0) -premiere.offset.toFloat() / premiere.size else 0f
    val reste = (etat.layoutInfo.totalItemsCount - visibles.size).coerceAtLeast(1)
    return (((premiere.index + cachee) / reste).coerceIn(0f, 1f) * 100).toInt() * 10
}

internal fun erreurTele(e: Throwable) = if (e is IllegalStateException) e.message ?: "Impossible." else "Impossible : vérifiez la connexion Internet."

/** Une seule fois : saisir le code de la télé. Ensuite elle est retenue, ici et dans le compte. */
@Composable
internal fun FenetreTele(fermer: () -> Unit) {
    val c = LocalContext.current
    val portee = rememberCoroutineScope()
    var saisi by remember { mutableStateOf("") }
    var attente by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest = fermer, title = { Text("📺 Ma Télé") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (Tele.reliee.isNotEmpty()) {
                    Text("✓ Ta télé est reliée. Son code : ${Tele.code.chunked(3).joinToString(" ")}", color = Marine, fontSize = 17.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(Tele.actif, { Tele.choisirActif(c, it); Avis.montrer(c, if (it) "✓ Tes cours partent vers la télé." else "✓ La télé ne reçoit plus rien de nouveau.", false) })
                        Text("  Envoyer mes révisions à la télé\n  enregistré automatiquement", fontSize = 13.sp)
                    }
                    Text("Sur la télé, choisis avec la télécommande : Mes Cours, Mon Planning, Mes Évaluations. Le journal intime, le portefeuille et l'identité n'y vont jamais.", fontSize = 12.sp)
                    Text("Pour commander la télé depuis ce téléphone : active « Suivre mon téléphone » dans le bandeau du haut de la télé.", fontSize = 12.sp, color = Marine)
                } else {
                    Text("1. Sur la télé, ouvre Internet à l'adresse :")
                    Text(BuildConfig.API_SUIVI.removePrefix("https://") + "/tv", color = Marine, fontSize = 15.sp)
                    Text("2. Tape ici les 6 chiffres que la télé montre. Une seule fois.")
                    OutlinedTextField(saisi, { saisi = it.filter(Char::isDigit).take(6) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Code de la télé *") },
                        leadingIcon = { Icon(Icons.Filled.Tv, null) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
            }
        },
        confirmButton = {
            if (Tele.reliee.isEmpty()) TextButton(enabled = saisi.length == 6 && !attente, onClick = {
                attente = true
                Avis.montrer(c, "Liaison avec la télé en cours…", false)
                portee.launch {
                    runCatching { withContext(Dispatchers.IO) { Tele.appairer(c, saisi) } }
                        .onSuccess { Avis.montrer(c, "✓ Télé reliée.", false); fermer() }
                        .onFailure { Avis.montrer(c, erreurTele(it), true) }
                    attente = false
                }
            }) { Icon(Icons.Filled.Link, null); Text(" Relier") }
            else TextButton(onClick = {
                portee.launch {
                    val dit = runCatching { withContext(Dispatchers.IO) { Tele.oublier(c) }; "✓ Télé oubliée." }.getOrElse { erreurTele(it) }
                    Avis.montrer(c, dit, false)
                }
            }) { Icon(Icons.Filled.LinkOff, null); Text(" Oublier Cette Télé") }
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
