package com.ouoba.polleni.ui

import com.ouoba.polleni.Avis
import com.ouoba.polleni.Partages
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Send
import androidx.compose.ui.text.input.KeyboardType
import android.content.ClipData
import android.content.Context
import android.content.Intent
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
    var lien by remember { mutableStateOf(false) }
    if (lien) FenetreEnvoiLien { lien = false }
    Button(modifier = Modifier.fillMaxWidth(), onClick = { lien = true }) {
        Icon(Icons.Filled.Send, null); Spacer(Modifier.width(8.dp)); Text("Envoyer Le Lien Par WhatsApp")
    }
    Text("Lien partagé avec ${Partages.nombre(contexte)} contact(s) différent(s).", style = MaterialTheme.typography.bodySmall)
    OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = {
        portee.launch {
            Avis.montrer(contexte, "Préparation du partage en cours…", false)
            try { partagerApplication(contexte) }
            catch (e: Exception) { Avis.montrer(contexte, "Partage impossible sur ce téléphone", true) }
        }
    }) { Icon(Icons.Filled.Share, null); Spacer(Modifier.width(8.dp)); Text("Partager Pollen-i") }
}

/** Envoi du lien à UN contact par WhatsApp : c'est ce qui permet de compter les contacts différents. */
@Composable
fun FenetreEnvoiLien(code: String = "", fermer: () -> Unit) {
    val contexte = LocalContext.current
    var numero by remember { mutableStateOf("") }
    // Choix dans le répertoire par la fenêtre d'Android : aucune autorisation « Contacts » n'est demandée
    val choisir = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val uri = r.data?.data ?: return@rememberLauncherForActivityResult
        runCatching {
            contexte.contentResolver.query(uri, arrayOf(Phone.NUMBER), null, null, null)?.use { if (it.moveToFirst()) numero = it.getString(0) ?: "" }
        }
    }
    AlertDialog(
        onDismissRequest = fermer,
        title = { Text("Envoyer Le Lien De Pollen-i") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(numero, { numero = it.take(20) }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("Numéro WhatsApp du contact") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = {
                    runCatching { choisir.launch(Intent(Intent.ACTION_PICK, Phone.CONTENT_URI)) }
                        .onFailure { Avis.montrer(contexte, "Répertoire indisponible : saisissez le numéro", true) }
                }) { Icon(Icons.Filled.Contacts, null); Spacer(Modifier.width(8.dp)); Text("Choisir Dans Mes Contacts") }
                Text("Contacts différents déjà servis : ${Partages.nombre(contexte)}", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(enabled = Partages.normaliser(numero) != null, onClick = {
                val adresse = "https://wa.me/${Partages.normaliser(numero)}?text=${Uri.encode(Partages.message(code))}"
                runCatching { contexte.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(adresse)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    .onSuccess {
                        Avis.montrer(contexte, if (Partages.noter(contexte, numero)) "✓ Nouveau contact compté" else "Contact déjà compté", false)
                        fermer()
                    }
                    .onFailure { Avis.montrer(contexte, "Envoi impossible : WhatsApp ou un navigateur est nécessaire", true) }
            }) { Icon(Icons.Filled.Send, null); Spacer(Modifier.width(8.dp)); Text("Envoyer") }
        },
        dismissButton = { TextButton(onClick = fermer) { Icon(Icons.Filled.Close, null); Spacer(Modifier.width(6.dp)); Text("Fermer") } },
    )
}
