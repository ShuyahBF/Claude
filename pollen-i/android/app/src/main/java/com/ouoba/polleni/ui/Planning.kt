package com.ouoba.polleni.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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

// ===== Le planning : vue d'un jour (par période) ou de toute la semaine (tableau) =====
@Composable
fun EcranPlanning(modele: Modele) {
    val contexte = LocalContext.current
    val seances by modele.seances.collectAsState()
    val matieres by modele.matieres.collectAsState()
    val creneaux by modele.creneaux.collectAsState()
    var semaine by remember { mutableStateOf(false) }
    var jour by remember { mutableIntStateOf(LocalDate.now().dayOfWeek.value) }
    var choisie by remember { mutableStateOf<Seance?>(null) }
    var confirmer by remember { mutableStateOf(false) }
    val lectureSeule = com.ouoba.polleni.Espaces.inscrit()     // planning d'une classe : on le consulte
    val noms = matieres.associate { it.id to it.nom }
    val conflits = decouper(creneaux).second
    val defilement = rememberScrollState()
    PageTele(org.json.JSONObject().put("ecran", if (semaine) "semaine" else "jour").put("jour", jour))
    DefilementTele(defilement)

    fun toast(t: String) = Avis.montrer(contexte, t, true)
    fun generer() { toast("Calcul du planning en cours…"); modele.generer { toast(it) } }

    Column(Modifier.fillMaxSize().verticalScroll(defilement).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BanniereAccueil()                                        // annonces de la régie SAWALI (rien s'il n'y en a pas)
        Text(if (lectureSeule) "Planning De La Classe" else "Mon Planning", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!lectureSeule) Button(onClick = { if (seances.isEmpty()) generer() else confirmer = true }) {
                Icon(Icons.Filled.AutoAwesome, null); Spacer(Modifier.width(6.dp)); Text(if (seances.isEmpty()) "Générer" else "Régénérer")
            }
            FilterChip(!semaine, { semaine = false }, { Text("Jour") })
            FilterChip(semaine, { semaine = true }, { Text("Semaine") })
        }
        // Activités qui tombent sur un créneau d'étude : signalées, et retirées du temps d'étude
        conflits.forEach {
            Text("⚠️ ${JOURS[it.jour - 1]} : « ${it.activite} » chevauche l'étude de ${heure(it.debut)} à ${heure(it.fin)} (temps retiré).",
                color = Color(0xFF9A4D00), fontSize = 13.sp)
        }
        if (seances.isEmpty()) Text(if (lectureSeule) "Aucun planning publié pour le moment." else "Ajoutez vos matières et vos horaires, puis touchez « Générer ».")
        else if (semaine) Tableau(seances, noms) { choisie = it }
        else {
            Liste("Jour", jour, (1..7).toList(), { JOURS[it - 1] }, { jour = it })
            val duJour = seances.filter { it.jour == jour }
            if (duJour.isEmpty()) Text("Aucune séance ce jour-là : reposez-vous.")
            Periode.entries.forEach { p ->
                val liste = duJour.filter { periodeDe(it.debut) == p }
                if (liste.isNotEmpty()) Text(p.libelle, fontWeight = FontWeight.Bold, color = Feuille)
                liste.forEach { s ->
                    val etat = if (s.statutSemaine == semaineDe()) s.statut else Statut.PREVUE
                    Row(Modifier.fillMaxWidth().background(couleurMatiere(s.matiereId), MaterialTheme.shapes.medium)
                        .clickable { choisie = s }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${heure(s.debut)} – ${heure(s.fin)}", Modifier.width(100.dp), fontWeight = FontWeight.Medium)
                        Column(Modifier.weight(1f)) {
                            Text(noms[s.matiereId] ?: "?", fontWeight = FontWeight.Bold)
                            // Les 20 dernières minutes d'une longue séance servent à revoir une notion ancienne
                            if (s.fin - s.debut >= 120) Text("20 dernières minutes : revoir une ancienne leçon", fontSize = 12.sp)
                        }
                        if (etat == Statut.FAITE) Icon(Icons.Filled.CheckCircle, "Faite", tint = Feuille)
                        if (etat == Statut.MANQUEE) Icon(Icons.Filled.Cancel, "Manquée", tint = Color(0xFFB3261E))
                    }
                }
            }
        }
    }

    if (confirmer) AlertDialog(
        onDismissRequest = { confirmer = false },
        title = { Text("Refaire le planning ?") },
        text = { Text("Vos changements manuels et le suivi des séances affichées seront remplacés.") },
        confirmButton = { TextButton(onClick = { confirmer = false; generer() }) { Text("Refaire") } },
        dismissButton = { TextButton(onClick = { confirmer = false }) { Text("Annuler") } },
    )

    choisie?.takeIf { !lectureSeule }?.let { s ->
        Fenetre("${JOURS[s.jour - 1]} ${heure(s.debut)} – ${heure(s.fin)}", Icons.Filled.MenuBook, { choisie = null }) {
            Liste("Matière", s.matiereId, matieres.map { it.id }, { noms[it] ?: "?" }, { modele.changerMatiere(s, it); choisie = null })
            Button(modifier = Modifier.fillMaxWidth(), onClick = { modele.noter(s, Statut.FAITE); choisie = null }) { Text("✅ Séance faite") }
            OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = {
                modele.noter(s, Statut.MANQUEE); choisie = null
                toast("Notée. Cette matière aura un peu plus de temps la semaine prochaine.")
            }) { Text("❌ Séance manquée") }
        }
    }
}

/**
 * Tableau de la semaine, comme sur une feuille de cahier : une colonne par jour, une ligne par tranche horaire.
 * Une séance longue occupe en hauteur toutes les tranches qu'elle couvre.
 */
@Composable
private fun Tableau(seances: List<Seance>, noms: Map<Long, String>, choisir: (Seance) -> Unit) {
    val bornes = seances.flatMap { listOf(it.debut, it.fin) }.distinct().sorted()
    val tranches = bornes.zipWithNext().filter { (d, f) -> seances.any { it.debut < f && it.fin > d } }
    val hauteur = 52

    @Composable
    fun Case(texte: String, largeur: Int, haut: Int, fond: Color, gras: Boolean = false, action: (() -> Unit)? = null) =
        Box(Modifier.width(largeur.dp).height(haut.dp).border(0.5.dp, Color.LightGray).background(fond)
            .then(if (action != null) Modifier.clickable(onClick = action) else Modifier).padding(4.dp), Alignment.Center) {
            Text(texte, fontSize = 12.sp, fontWeight = if (gras) FontWeight.Bold else FontWeight.Normal)
        }

    Row(Modifier.horizontalScroll(rememberScrollState())) {
        Column {
            Case("Horaire", 80, 36, MielClair, true)
            tranches.forEach { (d, f) -> Case("${heure(d)}-${heure(f)}", 80, hauteur, Color.White, true) }
        }
        (1..7).forEach { j ->
            Column {
                Case(JOURS[j - 1], 108, 36, MielClair, true)
                tranches.forEach { (d, f) ->
                    val s = seances.firstOrNull { it.jour == j && it.debut < f && it.fin > d }
                    if (s == null) Case("", 108, hauteur, Color.White)
                    else if (s.debut == d) {
                        val lignes = tranches.count { (a, b) -> a >= s.debut && b <= s.fin }
                        Case(noms[s.matiereId] ?: "?", 108, hauteur * lignes, couleurMatiere(s.matiereId)) { choisir(s) }
                    }
                }
            }
        }
    }
}
