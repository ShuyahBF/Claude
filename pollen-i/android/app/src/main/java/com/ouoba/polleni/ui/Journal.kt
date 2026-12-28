package com.ouoba.polleni.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ouoba.polleni.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

// ===== Journal intime : chiffré, gardé sur le téléphone. La conversation avec la coach viendra avec le serveur. =====
private val HUMEURS = listOf("", "😀 Très bien", "🙂 Bien", "😐 Moyen", "😟 Inquiet(e)", "😢 Triste", "😴 Fatigué(e)")

/** Questions écrites à l'avance (ce n'est pas une intelligence artificielle) pour aider à commencer. */
private val QUESTIONS = listOf(
    "Qu'est-ce qui t'a rendu(e) fier(ère) aujourd'hui ?",
    "Quelle leçon as-tu mieux comprise, et grâce à quoi ?",
    "Qu'est-ce qui t'inquiète en ce moment ? À qui pourrais-tu en parler ?",
    "Quel petit pas feras-tu demain ?",
    "De quoi as-tu besoin pour mieux te reposer ?",
)

@Composable
fun EcranJournal(modele: Modele) {
    PagePrivee()                                   // jamais recopié sur la télé
    val entrees by modele.journal.collectAsState()
    var ouverte by remember { mutableStateOf<Entree?>(null) }
    val question = QUESTIONS[(LocalDate.now().toEpochDay() % QUESTIONS.size).toInt()]
    val format = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")

    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Journal Intime", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text("🌸 La question de Liluvine", fontWeight = FontWeight.Bold, color = Feuille)
                Text(question)
                Text("La conversation avec Liluvine, ta coach, arrivera avec la connexion au serveur.", fontSize = 11.sp)
            }
        }
        Button(modifier = Modifier.fillMaxWidth(), onClick = { ouverte = Entree(quand = System.currentTimeMillis(), contenu = "") }) {
            Icon(Icons.Filled.Edit, null); Text(" Écrire Dans Mon Journal")
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(entrees, key = { it.id }) { e ->
                val texte = remember(e.contenu) { Coffre.dechiffrer(e.contenu) ?: "(page illisible)" }
                Card(Modifier.fillMaxWidth().clickable { ouverte = e }) {
                    Column(Modifier.padding(10.dp)) {
                        Text(Instant.ofEpochMilli(e.quand).atZone(ZoneId.systemDefault()).format(format) + "  " + e.humeur, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(texte, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
    ouverte?.let { e -> FenetreEntree(e, modele) { ouverte = null } }
}

@Composable
private fun FenetreEntree(origine: Entree, modele: Modele, fermer: () -> Unit) {
    val contexte = LocalContext.current
    val avant = remember { if (origine.contenu.isEmpty()) "" else Coffre.dechiffrer(origine.contenu) ?: "" }
    var texte by remember { mutableStateOf(avant) }
    var humeur by remember { mutableStateOf(origine.humeur) }
    var confirmer by remember { mutableStateOf(false) }

    Fenetre("Ma Page", Icons.Filled.AutoStories, fermer, modifie = texte != avant || humeur != origine.humeur, valider = {
        if (texte.isNotBlank()) {
            runCatching { Coffre.chiffrer(texte) }
                .onSuccess { modele.enregistrer(origine.copy(humeur = humeur, contenu = it)); fermer() }
                .onFailure { Avis.montrer(contexte, "Ce téléphone refuse le chiffrement : page non enregistrée", true) }
        }
    }) {
        Liste("Mon humeur", humeur, HUMEURS, { it.ifBlank { "Choisir…" } }, { humeur = it })
        OutlinedTextField(texte, { texte = it }, Modifier.fillMaxWidth(), label = { Text("Aujourd'hui…") }, minLines = 6)
        if (origine.id != 0L) TextButton(onClick = { if (confirmer) { modele.supprimer(origine); fermer() } else confirmer = true }) {
            Icon(Icons.Filled.Delete, null); Text(if (confirmer) "Toucher encore pour supprimer" else "Supprimer")
        }
    }
}
