package com.ouoba.polleni.ui

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ouoba.polleni.Avis
import com.ouoba.polleni.Droits
import com.ouoba.polleni.EcranFormations
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ===== « Plus » : icône Formations, réservée aux abonnés (toutes formules) =====
@Composable
internal fun CarteFormations() {
    val c = LocalContext.current
    val portee = rememberCoroutineScope()
    var verification by remember { mutableStateOf(false) }
    var refus by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth().clickable(enabled = !verification, role = Role.Button) {
        verification = true
        Avis.montrer(c, "Vérification de votre abonnement en cours…", false)
        portee.launch {
            val permis = withContext(Dispatchers.IO) { Droits.actualiser(c); Droits.abonne(c) }
            verification = false
            if (permis) c.startActivity(Intent(c, EcranFormations::class.java)) else refus = true
        }
    }) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Filled.School, null, tint = Feuille, modifier = Modifier.size(44.dp))
            Column {
                Text("Formations", fontWeight = FontWeight.Bold)
                Text("Modules du Centre, connexion par code WhatsApp. Réservé aux abonnés.", fontSize = 12.sp)
            }
        }
    }
    if (refus) AlertDialog(
        onDismissRequest = { refus = false },
        title = { Text("Abonnement Nécessaire") },
        text = { Text("Les Formations s'ouvrent avec un abonnement en cours, quelle que soit la formule (l'essai ne suffit pas). Voyez Plus → Abonnement. Si vous venez de payer, vérifiez votre connexion et réessayez.") },
        confirmButton = { TextButton(onClick = { refus = false }) { Text("✓ Compris") } },
    )
}
