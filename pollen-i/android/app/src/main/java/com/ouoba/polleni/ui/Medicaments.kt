package com.ouoba.polleni.ui

import android.app.DatePickerDialog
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
import java.time.LocalDate
import java.time.LocalTime

// ===== Mes médicaments : les prises d'aujourd'hui à cocher, puis les traitements =====
@Composable
fun EcranMedicaments(modele: Modele) {
    val medicaments by modele.medicaments.collectAsState()
    val prises by modele.prises.collectAsState()
    var ouvert by remember { mutableStateOf<Medicament?>(null) }
    val jour = LocalDate.now().toEpochDay()
    val dujour = medicaments.filter { it.debut <= jour && (it.fin == 0L || jour <= it.fin) }
        .flatMap { m -> m.heures.split(',').map { it to m } }.sortedBy { it.first }

    val defilement = rememberScrollState()
    PageTele(org.json.JSONObject().put("ecran", "medicaments"))
    DefilementTele(defilement)
    Column(Modifier.fillMaxSize().verticalScroll(defilement).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Mes Médicaments", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Button(modifier = Modifier.fillMaxWidth(), onClick = { ouvert = Medicament(nom = "", heures = "08:00", debut = jour) }) {
            Icon(Icons.Filled.Add, null); Text(" Nouveau Traitement")
        }
        if (dujour.isNotEmpty()) Text("Aujourd'hui", fontWeight = FontWeight.Bold, color = Feuille)
        dujour.forEach { (h, m) ->
            val prise = Prise(m.id, jour, h)
            val faite = prise in prises
            val retard = !faite && LocalTime.parse(h).isBefore(LocalTime.now())
            Row(Modifier.fillMaxWidth().clickable { modele.cocher(prise, !faite) }, verticalAlignment = Alignment.CenterVertically) {
                Checkbox(faite, { modele.cocher(prise, it) })
                Text("$h  ${m.nom} ${m.dose}", Modifier.weight(1f))
                if (retard) Text("en retard", color = Color(0xFFB00020), fontSize = 12.sp)
            }
        }
        if (medicaments.isNotEmpty()) Text("Mes traitements", fontWeight = FontWeight.Bold, color = Feuille)
        medicaments.forEach { m ->
            Card(Modifier.fillMaxWidth().clickable { ouvert = m }) {
                Column(Modifier.padding(10.dp)) {
                    Text("${m.nom} ${m.dose}", fontWeight = FontWeight.Bold)
                    Text("${m.heures.replace(",", " · ")} · du ${dateFr(m.debut)}" + if (m.fin == 0L) "" else " au ${dateFr(m.fin)}", fontSize = 12.sp)
                }
            }
        }
        Text("Pollen-i rappelle seulement vos prises : suivez toujours l'avis de votre médecin ou pharmacien.", fontSize = 11.sp)
    }
    ouvert?.let { m -> FenetreMedicament(m, modele) { ouvert = null } }
}

@Composable
private fun FenetreMedicament(origine: Medicament, modele: Modele, fermer: () -> Unit) {
    val contexte = LocalContext.current
    var m by remember { mutableStateOf(origine) }
    var erreur by remember { mutableStateOf("") }
    var confirmer by remember { mutableStateOf(false) }

    @Composable
    fun choixDate(libelle: String, valeur: Long, changer: (Long) -> Unit) =
        OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = {
            val d = if (valeur == 0L) LocalDate.now() else LocalDate.ofEpochDay(valeur)
            DatePickerDialog(contexte, { _, a, mo, j -> changer(LocalDate.of(a, mo + 1, j).toEpochDay()) }, d.year, d.monthValue - 1, d.dayOfMonth).show()
        }) { Icon(Icons.Filled.CalendarMonth, null); Text("  $libelle : ${if (valeur == 0L) "sans fin" else dateFr(valeur)}") }

    Fenetre(if (origine.id == 0L) "Nouveau Traitement" else "Modifier Le Traitement", Icons.Filled.Medication, fermer, modifie = m != origine,
        valider = {
            val heures = heuresPropres(m.heures)
            erreur = when {
                m.nom.isBlank() -> "Le nom du médicament est obligatoire."
                heures == null -> "Heures à écrire ainsi : 08:00 20:00 (6 au plus)."
                m.fin != 0L && m.fin < m.debut -> "La fin est avant le début."
                else -> ""
            }
            if (erreur.isEmpty()) { modele.enregistrer(m.copy(nom = m.nom.trim(), heures = heures!!)); fermer() }
        }) {
        Champ(m.nom, { m = m.copy(nom = it) }, "Médicament *", Icons.Filled.Medication)
        Champ(m.dose, { m = m.copy(dose = it) }, "Dose", Icons.Filled.Scale, "1 comprimé")
        Champ(m.heures, { m = m.copy(heures = it) }, "Heures des prises *", Icons.Filled.Schedule, "08:00 20:00")
        choixDate("Début", m.debut) { m = m.copy(debut = it) }
        choixDate("Fin", m.fin) { m = m.copy(fin = it) }
        if (m.fin != 0L) TextButton(onClick = { m = m.copy(fin = 0) }) { Text("Sans date de fin") }
        Champ(m.note, { m = m.copy(note = it) }, "Note", Icons.Filled.Notes)
        if (erreur.isNotEmpty()) Text(erreur, color = Color(0xFFB00020), fontSize = 12.sp)
        if (origine.id != 0L) TextButton(onClick = { if (confirmer) { modele.supprimer(origine); fermer() } else confirmer = true }) {
            Icon(Icons.Filled.Delete, null); Text(if (confirmer) "Toucher encore pour supprimer" else "Supprimer")
        }
    }
}
