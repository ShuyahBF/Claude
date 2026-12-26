package com.ouoba.polleni.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ouoba.polleni.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

// ===== Suivi des actualités : titres et résumés média par média, lien vers l'article complet =====
@Composable
fun EcranActualites(modele: Modele) {
    val contexte = LocalContext.current
    val sources by modele.sources.collectAsState()
    val articles by modele.articles.collectAsState()
    var categorie by remember { mutableStateOf("Toutes") }
    var enCours by remember { mutableStateOf(false) }
    var gerer by remember { mutableStateOf(false) }
    val portee = rememberCoroutineScope()
    fun message(t: String) = Toast.makeText(contexte, t, Toast.LENGTH_LONG).show()

    fun relire() = portee.launch {
        enCours = true
        message("Actualisation en cours…")
        val (total, echecs) = actualiser(contexte)
        message("$total article(s) relu(s)" + if (echecs.isEmpty()) "" else ". Injoignable : ${echecs.joinToString()}")
        enCours = false
    }
    LaunchedEffect(Unit) { semerMedias(contexte) }

    val choisies = sources.filter { it.actif && (categorie == "Toutes" || it.categorie == categorie) }
    val heure = DateTimeFormatter.ofPattern("dd/MM HH:mm")

    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Actualités", Modifier.weight(1f), fontSize = 22.sp, fontWeight = FontWeight.Bold)
            IconButton(onClick = { gerer = true }) { Icon(Icons.Filled.Settings, "Mes Médias") }
            Button(enabled = !enCours, onClick = { relire() }) { Icon(Icons.Filled.Refresh, null); Text(" Actualiser") }
        }
        Liste("Catégorie", categorie, listOf("Toutes") + sources.map { it.categorie }.filter { it.isNotBlank() }.distinct(), { it }, { categorie = it })
        if (enCours) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (articles.isEmpty() && !enCours) Text("Touchez « Actualiser » (connexion Internet nécessaire). Les articles restent ensuite lisibles hors connexion.")
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            choisies.forEach { s ->
                val siens = articles.filter { it.sourceId == s.id }
                if (siens.isNotEmpty()) item(key = "s${s.id}") { Text(s.nom, fontWeight = FontWeight.Bold, color = Feuille, fontSize = 17.sp) }
                items(siens, key = { it.lien }) { a ->
                    Card(Modifier.fillMaxWidth().clickable {
                        try { contexte.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(a.lien))) }
                        catch (e: ActivityNotFoundException) { message("Aucun navigateur sur ce téléphone") }
                    }) {
                        Column(Modifier.padding(10.dp)) {
                            Text(a.titre, fontWeight = FontWeight.Bold)
                            Text(a.resume, fontSize = 13.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                            if (a.publieLe > 0) Text(Instant.ofEpochMilli(a.publieLe).atZone(ZoneId.systemDefault()).format(heure), fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
    if (gerer) FenetreMedias(modele, sources) { gerer = false }
}

/** Choisir les médias suivis, en ajouter un par l'adresse de son flux RSS, en retirer. */
@Composable
private fun FenetreMedias(modele: Modele, sources: List<Source>, fermer: () -> Unit) {
    var nom by remember { mutableStateOf("") }
    var adresse by remember { mutableStateOf("") }
    var categorie by remember { mutableStateOf("") }
    var erreur by remember { mutableStateOf("") }
    Fenetre("Mes Médias", Icons.Filled.Newspaper, fermer) {
        sources.forEach { s ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(s.actif, { modele.enregistrer(s.copy(actif = it)) })
                Text("${s.nom} (${s.categorie})", Modifier.weight(1f))
                IconButton(onClick = { modele.supprimer(s) }) { Icon(Icons.Filled.Delete, "Retirer ${s.nom}") }
            }
        }
        Text("Ajouter un média", fontWeight = FontWeight.Bold)
        Champ(nom, { nom = it }, "Nom", Icons.Filled.Newspaper)
        Champ(adresse, { adresse = it }, "Adresse du flux RSS (https://…)", Icons.Filled.RssFeed)
        Champ(categorie, { categorie = it }, "Catégorie", Icons.Filled.Label)
        if (erreur.isNotEmpty()) Text(erreur, fontSize = 12.sp)
        Button(onClick = {
            if (nom.isBlank() || !adresse.trim().startsWith("https://")) erreur = "Indiquez un nom et une adresse commençant par https://"
            else {
                modele.enregistrer(Source(nom = nom.trim(), adresse = adresse.trim(), categorie = categorie.trim().ifBlank { "Autres" }))
                nom = ""; adresse = ""; categorie = ""; erreur = ""
            }
        }) { Icon(Icons.Filled.Add, null); Text(" Ajouter") }
    }
}
