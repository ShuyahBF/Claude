package com.ouoba.polleni.ui

import android.content.Context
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ouoba.polleni.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ===== Météo de ma ville : le dernier bulletin reste lisible hors connexion =====
@Composable
fun EcranMeteo() {
    val contexte = LocalContext.current
    val memoire = remember { contexte.getSharedPreferences("meteo", Context.MODE_PRIVATE) }
    var ville by remember { mutableStateOf(memoire.getString("ville", "Ouagadougou")!!) }
    var reponse by remember { mutableStateOf(memoire.getString("reponse", "")!!) }
    var lu by remember { mutableStateOf(memoire.getString("lu", "")!!) }
    var enCours by remember { mutableStateOf(false) }
    val portee = rememberCoroutineScope()

    fun relire() = portee.launch {
        enCours = true
        Toast.makeText(contexte, "Météo en cours de lecture…", Toast.LENGTH_SHORT).show()
        val resultat = withContext(Dispatchers.IO) { runCatching { chercherMeteo(ville.trim()) } }
        resultat.onSuccess { (nom, json) ->
            ville = nom; reponse = json
            lu = java.time.LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM 'à' HH:mm"))
            memoire.edit().putString("ville", nom).putString("reponse", json).putString("lu", lu).apply()
            Toast.makeText(contexte, "Météo de $nom mise à jour", Toast.LENGTH_SHORT).show()
        }.onFailure { Toast.makeText(contexte, "Météo indisponible : vérifiez la ville et la connexion", Toast.LENGTH_LONG).show() }
        enCours = false
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Météo", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Champ(ville, { ville = it }, "Ma ville", Icons.Filled.Place, "Bobo-Dioulasso")
        Button(modifier = Modifier.fillMaxWidth(), enabled = !enCours && ville.isNotBlank(), onClick = { relire() }) {
            Icon(Icons.Filled.Refresh, null); Text(" Voir La Météo")
        }
        if (enCours) LinearProgressIndicator(Modifier.fillMaxWidth())
        val b = remember(reponse) { if (reponse.isEmpty()) null else runCatching { lireBulletin(reponse) }.getOrNull() }
        if (b != null) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text("${b.maintenant} °C  ${b.temps}", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text("Humidité ${b.humidite} % · Vent ${b.vent} km/h · relevé le $lu")
                }
            }
            b.jours.forEach { j ->
                val date = LocalDate.parse(j.date).format(DateTimeFormatter.ofPattern("EEEE d", Locale.FRANCE))
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Column(Modifier.weight(1f)) { Text(date, fontWeight = FontWeight.Bold); Text("${j.temps} · pluie ${j.pluie} %", fontSize = 12.sp) }
                    Text("${j.min}° / ${j.max}°")
                }
            }
            Text("Données : Open-Meteo.com", fontSize = 11.sp)
        }
    }
}
