package com.ouoba.polleni.ui

import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ouoba.polleni.Profil

// ===== Réglages de l'alerte : volume, son du téléphone ou musique =====
@Composable
fun ReglagesSon(p: Profil, changer: (Profil) -> Unit) {
    val contexte = LocalContext.current

    // Liste des sonneries d'Android
    val sonneries = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        @Suppress("DEPRECATION")
        val uri: Uri? = if (Build.VERSION.SDK_INT >= 33) r.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
        else r.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
        if (uri != null) changer(p.copy(sonUri = uri.toString(), sonNom = RingtoneManager.getRingtone(contexte, uri)?.getTitle(contexte) ?: "Sonnerie"))
    }
    // Une musique du téléphone (on garde le droit de la relire plus tard)
    val musique = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            contexte.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            val nom = contexte.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { c -> if (c.moveToFirst()) c.getString(0) else null } ?: "Ma musique"
            changer(p.copy(sonUri = uri.toString(), sonNom = nom))
        }
    }

    Text("Son de l'alerte : ${p.sonNom.ifBlank { "son du téléphone" }}")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(modifier = Modifier.weight(1f), onClick = {
            sonneries.launch(Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALL)
                .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false))
        }) { Icon(Icons.Filled.NotificationsActive, null); Spacer(Modifier.width(4.dp)); Text("Sonnerie") }
        OutlinedButton(modifier = Modifier.weight(1f), onClick = { musique.launch(arrayOf("audio/*")) }) {
            Icon(Icons.Filled.MusicNote, null); Spacer(Modifier.width(4.dp)); Text("Musique")
        }
    }
    Text("Volume : ${p.volume} %")
    Slider(p.volume.toFloat(), { changer(p.copy(volume = it.toInt())) }, valueRange = 0f..100f)
    Coche("Sonner même si le téléphone est en silencieux", p.sonneEnSilencieux) { changer(p.copy(sonneEnSilencieux = it)) }
}
