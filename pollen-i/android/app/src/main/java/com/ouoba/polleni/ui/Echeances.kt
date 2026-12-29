package com.ouoba.polleni.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ouoba.polleni.*
import java.time.LocalDate

// ===== Rappels d'échéances : liste triable, une fenêtre pour créer et modifier =====
private val COLONNES = listOf("Échéance" to 1.4f, "Date" to 1f, "Montant" to 0.8f)

@Composable
fun EcranEcheances(modele: Modele) {
    val toutes by modele.echeances.collectAsState()
    var ouverte by remember { mutableStateOf<Echeance?>(null) }
    var voirTerminees by remember { mutableStateOf(false) }
    var colonne by remember { mutableIntStateOf(-1) }       // -1 = ordre d'origine (par date)
    var croissant by remember { mutableStateOf(true) }
    val aujourdhui = LocalDate.now()

    var liste = toutes.filter { it.terminee == voirTerminees }
    if (colonne >= 0) {
        liste = when (colonne) {
            0 -> liste.sortedBy { simplifier(it.titre) }
            1 -> liste.sortedBy { it.jour * 1440 + it.minute }
            else -> liste.sortedBy { it.montant }
        }
        if (!croissant) liste = liste.reversed()
        if (colonne == 2) liste = liste.sortedBy { it.montant == 0L }       // les montants vides restent en dernier
    }

    val defilement = rememberScrollState()
    PageTele(org.json.JSONObject().put("ecran", "echeances").put("terminees", voirTerminees).put("tri", colonne).put("sens", if (croissant) 1 else -1))
    DefilementTele(defilement)
    Column(Modifier.fillMaxSize().verticalScroll(defilement).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Rappels D'Échéances", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Button(modifier = Modifier.fillMaxWidth(), onClick = {
            ouverte = Echeance(titre = "", jour = aujourdhui.plusDays(7).toEpochDay())
        }) { Icon(Icons.Filled.Add, null); Spacer(Modifier.width(6.dp)); Text("Nouvelle Échéance") }
        Coche("Voir les échéances terminées", voirTerminees) { voirTerminees = it }
        if (liste.isEmpty()) Text(if (voirTerminees) "Aucune échéance terminée." else "Aucune échéance. Ajoutez une inscription, des frais, un devoir à rendre…")
        else {
            Row(Modifier.fillMaxWidth()) {
                COLONNES.forEachIndexed { i, (nom, poids) ->
                    val active = colonne == i
                    Text("$nom " + if (!active) "⇅" else if (croissant) "▲" else "▼",
                        Modifier.weight(poids).clickable {
                            if (!active) { colonne = i; croissant = true } else if (croissant) croissant = false else colonne = -1
                        }.padding(vertical = 8.dp),
                        fontWeight = FontWeight.Bold, color = if (active) Color(0xFF9A6200) else Marine,
                        textAlign = if (i == 2) TextAlign.End else TextAlign.Start)
                }
            }
            liste.forEach { e ->
                val jour = LocalDate.ofEpochDay(e.jour)
                Card(Modifier.fillMaxWidth().clickable { ouverte = e }) {
                    Column(Modifier.padding(8.dp)) {
                        Row(verticalAlignment = Alignment.Top) {
                            Text(e.titre, Modifier.weight(1.4f), fontWeight = FontWeight.Bold)
                            Text(dateFr(e.jour), Modifier.weight(1f), fontSize = 13.sp)
                            Text(if (e.montant > 0) "%,d F".format(e.montant) else "—", Modifier.weight(0.8f), fontSize = 13.sp, textAlign = TextAlign.End)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val retard = !e.terminee && jour.isBefore(aujourdhui)
                            Text(listOf(e.categorie, if (e.terminee) "terminée" else delaiEnClair(jour, aujourdhui)).filter { it.isNotBlank() }.joinToString(" · "),
                                Modifier.weight(1f), fontSize = 12.sp, color = if (retard) Color(0xFFB00020) else Color.Unspecified)
                            if (!e.terminee) TextButton(onClick = { modele.faite(e) }) { Icon(Icons.Filled.CheckCircle, null); Text(" C'est fait") }
                        }
                    }
                }
            }
        }
    }
    ouverte?.let { e -> FenetreEcheance(e, modele) { ouverte = null } }
}

@Composable
private fun FenetreEcheance(origine: Echeance, modele: Modele, fermer: () -> Unit) {
    val contexte = LocalContext.current
    var e by remember { mutableStateOf(origine) }
    var montant by remember { mutableStateOf(if (origine.montant > 0) origine.montant.toString() else "") }
    var joursAvant by remember { mutableStateOf(origine.joursAvant.toString()) }
    var manque by remember { mutableStateOf(false) }
    var confirmer by remember { mutableStateOf(false) }
    val nouvelle = e.copy(titre = e.titre.trim(), montant = montant.toLongOrNull() ?: 0,
        joursAvant = joursAvant.toIntOrNull()?.coerceIn(0, 60) ?: 0, jourRef = LocalDate.ofEpochDay(e.jour).dayOfMonth)

    Fenetre(if (origine.id == 0L) "Nouvelle Échéance" else "Modifier L'Échéance", Icons.Filled.Event, fermer,
        valider = { if (nouvelle.titre.isBlank()) manque = true else { modele.enregistrer(nouvelle.copy(terminee = false)); fermer() } },
        modifie = nouvelle != origine) {
        Champ(e.titre, { e = e.copy(titre = it); manque = false }, "Intitulé *", Icons.Filled.Edit, "Inscription au concours")
        if (manque) Text("L'intitulé est obligatoire.", color = Color(0xFFB00020), fontSize = 12.sp)
        Champ(e.categorie, { e = e.copy(categorie = it) }, "Catégorie", Icons.Filled.Label)
        Liste("Catégories proposées", e.categorie, CATEGORIES_ECHEANCE, { it.ifBlank { "Choisir…" } }, { e = e.copy(categorie = it) })
        OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = {
            val d = LocalDate.ofEpochDay(e.jour)
            DatePickerDialog(contexte, { _, a, m, j -> e = e.copy(jour = LocalDate.of(a, m + 1, j).toEpochDay()) }, d.year, d.monthValue - 1, d.dayOfMonth).show()
        }) { Icon(Icons.Filled.CalendarMonth, null); Text("  Date : ${dateFr(e.jour)}") }
        OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = {
            TimePickerDialog(contexte, { _, h, m -> e = e.copy(minute = h * 60 + m) }, e.minute / 60, e.minute % 60, true).show()
        }) { Icon(Icons.Filled.Schedule, null); Text("  Heure du rappel : %02d:%02d".format(e.minute / 60, e.minute % 60)) }
        Champ(joursAvant, { joursAvant = it.filter(Char::isDigit) }, "Prévenir combien de jours avant", Icons.Filled.NotificationsActive, clavier = KeyboardType.Number)
        Liste("Répétition", Frequence.valueOf(e.frequence), Frequence.entries, { it.libelle }, { e = e.copy(frequence = it.name) })
        Champ(montant, { montant = it.filter(Char::isDigit) }, "Montant en FCFA (facultatif)", Icons.Filled.Payments, clavier = KeyboardType.Number)
        Champ(e.note, { e = e.copy(note = it) }, "Note", Icons.Filled.Notes)
        if (origine.id != 0L) TextButton(onClick = { if (confirmer) { modele.supprimer(origine); fermer() } else confirmer = true }) {
            Icon(Icons.Filled.Delete, null); Text(if (confirmer) "Toucher encore pour supprimer" else "Supprimer")
        }
    }
}
