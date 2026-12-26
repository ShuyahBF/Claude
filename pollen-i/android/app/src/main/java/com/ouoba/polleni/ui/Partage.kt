package com.ouoba.polleni.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ===== Partager l'application : on envoie son fichier d'installation (WhatsApp, Bluetooth…), même sans Internet =====
private suspend fun partagerApplication(contexte: Context) {
    val copie = withContext(Dispatchers.IO) {
        val dossier = File(contexte.cacheDir, "partage").apply { mkdirs() }
        File(contexte.applicationInfo.sourceDir).copyTo(File(dossier, "pollen-i.apk"), overwrite = true)
    }
    val uri = FileProvider.getUriForFile(contexte, "com.ouoba.polleni.fichiers", copie)
    val envoi = Intent(Intent.ACTION_SEND).setType("application/vnd.android.package-archive")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .putExtra(Intent.EXTRA_TEXT, "Pollen-i : mes révisions organisées avec Liluvine (planning, cours, échéances, actualités). Disponible sur ShuyahStore.")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    envoi.clipData = ClipData.newRawUri("Pollen-i", uri)
    contexte.startActivity(Intent.createChooser(envoi, "Partager Pollen-i"))
}

@Composable
fun BoutonPartager() {
    val contexte = LocalContext.current
    val portee = rememberCoroutineScope()
    OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = {
        portee.launch {
            Toast.makeText(contexte, "Préparation du partage en cours…", Toast.LENGTH_SHORT).show()
            try { partagerApplication(contexte) }
            catch (e: Exception) { Toast.makeText(contexte, "Partage impossible sur ce téléphone", Toast.LENGTH_LONG).show() }
        }
    }) { Icon(Icons.Filled.Share, null); Spacer(Modifier.width(8.dp)); Text("Partager Pollen-i") }
}
