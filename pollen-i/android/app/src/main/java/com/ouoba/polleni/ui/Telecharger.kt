package com.ouoba.polleni.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ouoba.polleni.concentration.AuRetour
import com.ouoba.polleni.Avis
import com.ouoba.polleni.Boutique
import com.ouoba.polleni.MajAuto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ===== « Plus » : télécharger et installer auRor et ShuyahStore, en un toucher =====

private data class AutreAppli(val paquet: String, val nom: String, val picto: ImageVector)

private val AUTRES = listOf(
    AutreAppli("com.ouoba.mobilepay.direct", "auRor", Icons.Filled.AccountBalanceWallet),
    AutreAppli("com.shuyah.store", "ShuyahStore", Icons.Filled.Storefront),
)

@Composable
internal fun TelechargerEtInstaller() {
    val c = LocalContext.current
    val portee = rememberCoroutineScope()
    var retour by remember { mutableIntStateOf(0) }                 // relu au retour d'une installation
    AuRetour { retour++ }
    var enCours by remember { mutableStateOf<String?>(null) }
    var pourcent by remember { mutableIntStateOf(0) }

    Text("Télécharger Et Installer", fontSize = 18.sp, fontWeight = FontWeight.Bold)
    Row(Modifier.fillMaxWidth()) {
        AUTRES.forEach { a ->
            val version = remember(retour) { Boutique.versionInstallee(c, a.paquet) }
            Column(Modifier.weight(1f).clickable(enabled = enCours == null, role = Role.Button) {
                when {
                    version != null -> Boutique.ouvrir(c, a.paquet)
                    !MajAuto.autorisee(c) -> {
                        Avis.montrer(c, "Autorisez d'abord Pollen-i à installer des applications, puis touchez de nouveau ${a.nom}.", true)
                        MajAuto.demanderAutorisation(c)
                    }
                    else -> {
                        enCours = a.paquet; pourcent = 0
                        Avis.montrer(c, "Téléchargement de ${a.nom} en cours…", false)
                        portee.launch {
                            val erreur = withContext(Dispatchers.IO) { Boutique.installer(c.applicationContext, a.paquet) { pourcent = it } }
                            enCours = null
                            if (erreur != null) Avis.montrer(c, erreur, true)
                        }
                    }
                }
            }.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(a.picto, null, tint = Feuille, modifier = Modifier.size(44.dp))
                Text(a.nom, fontSize = 13.sp, textAlign = TextAlign.Center)
                Text(when {
                    enCours == a.paquet -> "Téléchargement $pourcent %"
                    version != null -> "Installée · Ouvrir"
                    else -> "Installer"
                }, fontSize = 11.sp, textAlign = TextAlign.Center)
            }
        }
        Spacer(Modifier.weight(1f))
    }
}
