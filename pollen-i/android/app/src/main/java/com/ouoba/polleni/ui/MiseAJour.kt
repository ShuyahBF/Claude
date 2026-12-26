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
import com.ouoba.polleni.BuildConfig
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject

// ===== Bandeau « nouvelle version » : la version publiée dans ShuyahStore est comparée à celle de ce téléphone =====

/** Nom de la version publiée si elle est plus récente que « installee », sinon chaîne vide. */
fun versionPlusRecente(json: String, installee: Int): String = runCatching {
    val v = JSONObject(json).getJSONObject("app").getJSONObject("version_courante")
    if (v.getInt("version_code") > installee) v.getString("version_nom") else ""
}.getOrDefault("")

private fun lire(): String = runCatching {
    val c = URL("https://api.shuyahstore.store/api/apps/com.ouoba.polleni").openConnection() as HttpURLConnection
    c.connectTimeout = 15_000
    c.readTimeout = 20_000
    try { c.inputStream.use { String(it.readBytes()) } } finally { c.disconnect() }
}.getOrDefault("")

private fun ouvrirBoutique(c: Context) = runCatching {
    c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://shuyahstore.store/app/com.ouoba.polleni")))
}

@Composable
fun BandeauMiseAJour() {
    val contexte = LocalContext.current
    var version by remember { mutableStateOf("") }
    var reportee by rememberSaveable { mutableStateOf("") }        // « Plus tard » : jusqu'à la prochaine ouverture
    LaunchedEffect(Unit) {
        while (true) {
            version = withContext(Dispatchers.IO) { versionPlusRecente(lire(), BuildConfig.VERSION_CODE) }
            delay(5 * 60_000L)
        }
    }
    if (version.isEmpty() || version == reportee) return
    Column(Modifier.fillMaxWidth().background(Color(0xFFFFF1CC)).padding(horizontal = 12.dp, vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.SystemUpdate, null)
            Spacer(Modifier.width(8.dp))
            Text("Nouvelle version $version disponible")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { ouvrirBoutique(contexte) }) { Icon(Icons.Filled.Download, null); Text(" Mettre À Jour") }
            TextButton(onClick = { reportee = version }) { Icon(Icons.Filled.Schedule, null); Text(" Plus Tard") }
        }
    }
}
