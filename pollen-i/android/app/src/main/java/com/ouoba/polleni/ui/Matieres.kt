package com.ouoba.polleni.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ouoba.polleni.*
import java.text.Normalizer

// Matières courantes proposées (la saisie reste libre)
private val SUGGESTIONS = listOf(
    "Mathématiques", "Français", "Physique-Chimie", "SVT", "Philosophie", "Histoire-Géographie", "Anglais",
    "Culture Générale", "Psychotechnique", "Économie", "Droit", "Informatique", "Comptabilité", "Allemand",
)

/** Texte sans accents ni majuscules, pour trier et comparer. */
fun simplifier(t: String): String = Normalizer.normalize(t, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase()

// ===== Liste des matières : colonnes triables (croissant, décroissant, ordre d'origine) =====
@Composable
fun EcranMatieres(modele: Modele) {
    val matieres by modele.matieres.collectAsState()
    val seances by modele.seances.collectAsState()
    var edition by remember { mutableStateOf<Matiere?>(null) }
    var colonne by remember { mutableIntStateOf(0) }
    var sens by remember { mutableIntStateOf(0) }       // 0 = ordre d'origine, 1 = croissant, -1 = décroissant
    val minutes = seances.groupBy { it.matiereId }.mapValues { e -> e.value.sumOf { it.fin - it.debut } }
    val lignes = androidx.compose.foundation.lazy.rememberLazyListState()
    PageTele(org.json.JSONObject().put("ecran", "matieres").put("tri", colonne).put("sens", sens))
    DefilementTele(lignes)

    val triees = if (sens == 0) matieres else {
        val base = when (colonne) {
            0 -> matieres.sortedBy { simplifier(it.nom) }
            1 -> matieres.sortedBy { it.coefficient }
            else -> matieres.sortedBy { minutes[it.id] ?: 0 }
        }
        if (sens == 1) base else base.reversed()
    }

    @Composable
    fun RowScope.Entete(titre: String, numero: Int, part: Float) {
        val actif = sens != 0 && colonne == numero
        Text(titre + if (!actif) " ⇅" else if (sens == 1) " ▲" else " ▼",
            Modifier.weight(part).clickable {
                if (colonne != numero) { colonne = numero; sens = 1 } else sens = if (sens == 1) -1 else if (sens == -1) 0 else 1
            }.padding(8.dp),
            color = if (actif) Color(0xFFB36B00) else Marine, fontWeight = FontWeight.Bold, fontSize = 13.sp,
            textAlign = if (numero == 0) TextAlign.Start else TextAlign.End)
    }

    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Mes Matières", Modifier.weight(1f), fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Button(onClick = { edition = Matiere(nom = "") }) { Icon(Icons.Filled.Add, null); Text("Nouvelle") }
        }
        Row(Modifier.fillMaxWidth().background(MielClair)) {
            Entete("Matière", 0, 2f); Entete("Coef.", 1, 1f); Entete("Par semaine", 2, 1.3f)
        }
        if (matieres.isEmpty()) Text("Aucune matière pour le moment.")
        LazyColumn(state = lignes) {
            items(triees, key = { it.id }) { m ->
                Row(Modifier.fillMaxWidth().clickable { edition = m }.padding(vertical = 14.dp, horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(2f), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(12.dp).background(couleurMatiere(m.id), MaterialTheme.shapes.small))
                        Spacer(Modifier.width(8.dp))
                        Text(m.nom)
                    }
                    Text(nombre(m.coefficient), Modifier.weight(1f), textAlign = TextAlign.End)
                    Text(minutes[m.id]?.let { heure(it) } ?: "—", Modifier.weight(1.3f), textAlign = TextAlign.End)
                }
                HorizontalDivider()
            }
        }
    }
    edition?.let { m -> FenetreMatiere(m, modele) { edition = null } }
}

/** 2.0 → « 2 », 1.5 → « 1,5 ». */
private fun nombre(v: Double): String = if (v % 1.0 == 0.0) v.toInt().toString() else v.toString().replace('.', ',')

/** La même fenêtre sert à créer et à modifier. */
@Composable
private fun FenetreMatiere(origine: Matiere, modele: Modele, fermer: () -> Unit) {
    var nom by remember { mutableStateOf(origine.nom) }
    var coef by remember { mutableStateOf(nombre(origine.coefficient)) }
    var difficulte by remember { mutableStateOf(origine.difficulte) }
    var lmd by remember { mutableStateOf(origine.semestre.isNotEmpty() || origine.ue.isNotEmpty() || origine.credits > 0) }
    var semestre by remember { mutableStateOf(origine.semestre) }
    var ue by remember { mutableStateOf(origine.ue) }
    var credits by remember { mutableStateOf(if (origine.credits > 0) origine.credits.toString() else "") }

    val nouvelle = origine.copy(
        nom = nom.trim(),
        coefficient = coef.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 && it <= 50 } ?: 1.0,
        difficulte = difficulte,
        semestre = if (lmd) semestre.trim() else "", ue = if (lmd) ue.trim() else "",
        credits = if (lmd) (credits.toIntOrNull() ?: 0).coerceIn(0, 60) else 0,
    )

    Fenetre(if (origine.id == 0L) "Nouvelle Matière" else "Modifier La Matière", Icons.Filled.MenuBook, fermer,
        valider = if (nom.isBlank()) null else ({ modele.enregistrer(nouvelle); fermer() }),
        modifie = nouvelle != origine,
    ) {
        Champ(nom, { nom = it }, "Nom de la matière *", Icons.Filled.MenuBook)
        val propositions = SUGGESTIONS.filter { nom.isNotBlank() && simplifier(it).contains(simplifier(nom)) && it != nom }.take(3)
        propositions.forEach { s -> SuggestionChip(onClick = { nom = s }, label = { Text(s) }) }
        Champ(coef, { coef = it }, "Coefficient (1 par défaut)", Icons.Filled.Scale, clavier = KeyboardType.Decimal)
        Liste("Difficulté pour moi", difficulte, Difficulte.entries, { it.libelle }, { difficulte = it })
        Coche("Régime LMD (semestre, UE, crédits)", lmd) { lmd = it }
        if (lmd) {
            Champ(semestre, { semestre = it }, "Semestre", exemple = "S3")
            Champ(ue, { ue = it }, "Unité d'enseignement (UE)")
            Champ(credits, { credits = it }, "Crédits (remplacent le coefficient)", clavier = KeyboardType.Number)
        }
        if (origine.id != 0L) TextButton(onClick = { modele.supprimer(origine); fermer() }) {
            Icon(Icons.Filled.Delete, null); Text("Supprimer cette matière et ses séances")
        }
    }
}
