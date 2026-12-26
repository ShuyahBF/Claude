package com.ouoba.polleni.ui

import android.app.TimePickerDialog
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ouoba.polleni.*

// ===== Horaires de la semaine : temps libre pour étudier et activités (sport, cours, repos) =====
@Composable
fun EcranCreneaux(modele: Modele) {
    val creneaux by modele.creneaux.collectAsState()
    var edition by remember { mutableStateOf<Creneau?>(null) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Mes Horaires", Modifier.weight(1f), fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Button(onClick = { edition = Creneau(jour = 1, debut = 420, fin = 600) }) { Icon(Icons.Filled.Add, null); Text("Nouveau") }
        }
        if (creneaux.isEmpty()) OutlinedButton(onClick = { modele.creneauxHabituels() }) {
            Text("Partir de 7h-10h et 15h-17h, du lundi au samedi")
        }
        JOURS.forEachIndexed { i, nomJour ->
            val liste = creneaux.filter { it.jour == i + 1 }
            if (liste.isNotEmpty()) Text(nomJour, fontWeight = FontWeight.Bold, color = Feuille)
            liste.forEach { c ->
                Row(Modifier.fillMaxWidth().background(if (c.bloque) Color(0xFFEDEDED) else MielClair, MaterialTheme.shapes.medium)
                    .clickable { edition = c }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (c.bloque) Icons.Filled.Block else Icons.Filled.MenuBook, null)
                    Spacer(Modifier.width(10.dp))
                    Text("${heure(c.debut)} – ${heure(c.fin)}", Modifier.weight(1f))
                    Text(if (c.bloque) c.libelle.ifBlank { "Activité" } else "Étude")
                }
            }
        }
    }
    edition?.let { c -> FenetreCreneau(c, modele) { edition = null } }
}

@Composable
private fun FenetreCreneau(origine: Creneau, modele: Modele, fermer: () -> Unit) {
    val contexte = LocalContext.current
    var jour by remember { mutableIntStateOf(origine.jour) }
    var debut by remember { mutableIntStateOf(origine.debut) }
    var fin by remember { mutableIntStateOf(origine.fin) }
    var bloque by remember { mutableStateOf(origine.bloque) }
    var libelle by remember { mutableStateOf(origine.libelle) }
    val nouveau = origine.copy(jour = jour, debut = debut, fin = fin, bloque = bloque, libelle = if (bloque) libelle.trim() else "")

    /** Ouvre l'horloge d'Android pour choisir une heure. */
    fun choisir(valeur: Int, recevoir: (Int) -> Unit) =
        TimePickerDialog(contexte, { _, h, m -> recevoir(h * 60 + m) }, valeur / 60, valeur % 60, true).show()

    Fenetre(if (origine.id == 0L) "Nouvel Horaire" else "Modifier L'horaire", Icons.Filled.Schedule, fermer,
        valider = {
            if (fin - debut < 30) Toast.makeText(contexte, "Un horaire dure au moins 30 minutes", Toast.LENGTH_LONG).show()
            else { modele.enregistrer(nouveau); fermer() }
        },
        modifie = nouveau != origine,
    ) {
        Liste("Jour", jour, (1..7).toList(), { JOURS[it - 1] }, { jour = it })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(modifier = Modifier.weight(1f), onClick = { choisir(debut) { debut = it } }) { Text("De ${heure(debut)}") }
            OutlinedButton(modifier = Modifier.weight(1f), onClick = { choisir(fin) { fin = it } }) { Text("À ${heure(fin)}") }
        }
        Coche("Activité (ce n'est pas du temps d'étude)", bloque) { bloque = it }
        if (bloque) Champ(libelle, { libelle = it }, "Activité", Icons.Filled.DirectionsRun, "Sport, cours, repos…")
        if (origine.id != 0L) TextButton(onClick = { modele.supprimer(origine); fermer() }) { Icon(Icons.Filled.Delete, null); Text("Supprimer") }
    }
}
