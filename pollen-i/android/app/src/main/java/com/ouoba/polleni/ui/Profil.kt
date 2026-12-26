package com.ouoba.polleni.ui

import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ouoba.polleni.*

// ===== Profil : identité, niveau (modifiable à tout moment), planning et alertes de Liluvine =====
@Composable
fun EcranProfil(modele: Modele) {
    val contexte = LocalContext.current
    val lu by modele.profil.collectAsState()
    val origine = lu?.profil ?: return
    var p by remember(origine) { mutableStateOf(origine) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Mon Profil", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        BoutonPartager()
        Champ(p.nom, { p = p.copy(nom = it) }, "Nom et prénom", Icons.Filled.Person, "BADINI Awa")
        Champ(p.classe, { p = p.copy(classe = it) }, "Classe ou filière", Icons.Filled.School)
        Champ(p.whatsapp, { p = p.copy(whatsapp = it) }, "Numéro WhatsApp", Icons.Filled.Phone, "70 00 00 00", KeyboardType.Phone)
        Liste("Niveau de compréhension", p.niveau, Niveau.entries, { it.libelle }, { p = p.copy(niveau = it) })
        Liste("Je travaille le mieux", p.meilleurePeriode, Periode.entries, { it.libelle }, { p = p.copy(meilleurePeriode = it) })
        Liste("Durée maximale d'une séance", p.dureeMaxHeures, listOf(1, 2, 3), { "$it h" }, { p = p.copy(dureeMaxHeures = it) })

        Text("Alertes De Liluvine", fontWeight = FontWeight.Bold, color = Feuille)
        Coche("M'alerter (son, vibration, bandeau), même application fermée", p.rappels) { p = p.copy(rappels = it) }
        if (p.rappels) {
            Liste("Me prévenir avant la séance", p.delaiMinutes, listOf(5, 10, 15, 30), { "$it minutes" }, { p = p.copy(delaiMinutes = it) })
            Coche("Me demander à la fin si la séance est faite", p.alerteFin) { p = p.copy(alerteFin = it) }
            ReglagesSon(p) { p = it }
            OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = {
                // L'essai utilise les réglages affichés : on les enregistre, puis on sonne
                modele.enregistrerProfil(p) {
                    Rappels.alerter(contexte, 999_999, "Liluvine : essai", "Si vous entendez ce son, les alertes fonctionnent.")
                }
            }) { Icon(Icons.Filled.NotificationsActive, null); Spacer(Modifier.width(8.dp)); Text("Essayer l'alerte") }
            // Certains téléphones coupent les applications fermées pour économiser la batterie
            TextButton(onClick = { contexte.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }) {
                Text("Les alertes n'arrivent pas ? Réglages de batterie")
            }
        }
        SectionTrajets(modele, p)
        if (biometriePossible(contexte)) Coche("Ouvrir avec mon empreinte ou mon visage", p.biometrie) { p = p.copy(biometrie = it) }
        if (p != origine) Text("Modifié, non enregistré", fontSize = 12.sp)
        Button(modifier = Modifier.fillMaxWidth(), enabled = p != origine && p.nom.isNotBlank(), onClick = {
            modele.enregistrerProfil(p)
            Toast.makeText(contexte, "Profil enregistré", Toast.LENGTH_SHORT).show()
        }) { Text("Enregistrer") }
        Text("Version ${BuildConfig.VERSION_NAME}", fontSize = 12.sp)
    }
}
