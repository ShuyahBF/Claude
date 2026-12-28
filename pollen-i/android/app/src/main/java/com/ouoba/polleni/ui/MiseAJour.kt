package com.ouoba.polleni.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.os.Build
import com.ouoba.polleni.Avis
import com.ouoba.polleni.MajAuto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

// ===== Bandeau « nouvelle version » : la version publiée dans ShuyahStore est comparée à celle de ce téléphone =====

/** Nom de la version publiée si elle est plus récente que « installee », sinon chaîne vide. */
fun versionPlusRecente(json: String, installee: Int): String = runCatching {
    val v = JSONObject(json).getJSONObject("app").getJSONObject("version_courante")
    if (v.getInt("version_code") > installee) v.getString("version_nom") else ""
}.getOrDefault("")

private fun ouvrirBoutique(c: Context) = runCatching {
    c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://shuyahstore.store/app/com.ouoba.polleni")))
}

/**
 * La mise à jour se fait toute seule (voir MajAuto). Le bandeau n'apparaît que si une action est nécessaire :
 * donner l'autorisation une fois, ou installer tout de suite (seul moyen sur Android 11 et avant).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BandeauMiseAJour() {
    val contexte = LocalContext.current
    var reportee by rememberSaveable { mutableStateOf("") }        // « Plus tard » : jusqu'à la prochaine ouverture
    var essai by remember { mutableStateOf(0) }
    LaunchedEffect(essai) {
        while (true) {
            withContext(Dispatchers.IO) { MajAuto.preparer(contexte.applicationContext) }
            delay(5 * 60_000L)
        }
    }
    val v = MajAuto.prete.value ?: return
    if (v.nom == reportee) return
    var autorisee by remember { mutableStateOf(MajAuto.autorisee(contexte)) }
    LaunchedEffect(v) { while (true) { autorisee = MajAuto.autorisee(contexte); delay(2_000L) } }
    val portee = rememberCoroutineScope()
    val enCours by MajAuto.enCours
    val echec by MajAuto.echec
    // Sans réponse d'Android après trois minutes, le bouton redevient disponible
    LaunchedEffect(enCours) { if (enCours) { delay(180_000L); MajAuto.enCours.value = false } }
    Column(Modifier.fillMaxWidth().background(Color(0xFFFFF1CC)).padding(horizontal = 12.dp, vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.SystemUpdate, null)
            Spacer(Modifier.width(8.dp))
            Text(if (!autorisee) "Version ${v.nom} : autorisez une fois les mises à jour automatiques"
                else if (Build.VERSION.SDK_INT >= 31 && !MajAuto.dejaRefusee(contexte)) "Version ${v.nom} prête : elle s'installera toute seule quand vous quitterez Pollen-i"
                else "Version ${v.nom} prête à installer")
        }
        if (echec.isNotEmpty()) Text("⚠ Échec : $echec", color = Color(0xFFB3261E), fontSize = 13.sp)
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!autorisee) Button(onClick = { MajAuto.demanderAutorisation(contexte) }) { Icon(Icons.Filled.VerifiedUser, null); Text(" Autoriser") }
            else Button(enabled = !enCours, onClick = {
                Avis.montrer(contexte, "Installation de la mise à jour en cours…", false)
                portee.launch { withContext(Dispatchers.IO) { MajAuto.installer(contexte.applicationContext) } }
            }) {
                Icon(if (echec.isEmpty()) Icons.Filled.Download else Icons.Filled.Refresh, null)
                Text(if (enCours) " Analyse Et Installation…" else if (echec.isEmpty()) " Installer Maintenant" else " Réessayer")
            }
            TextButton(onClick = { ouvrirBoutique(contexte) }) { Icon(Icons.Filled.Storefront, null); Text(" ShuyahStore") }
            TextButton(onClick = { reportee = v.nom }) { Icon(Icons.Filled.Schedule, null); Text(" Plus Tard") }
        }
    }
}
