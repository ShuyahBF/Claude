package com.ouoba.polleni.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ouoba.polleni.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ===== Actualités, comme sur auRor : une catégorie à la fois, un bloc par média avec son drapeau (titre fixé en haut),
// illustration, pastilles « Nouveau » et « Traduit vers FR », flèches haut / bas, crédit des photos =====

private val jourHeure = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
private fun enClair(millis: Long): String = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(jourHeure)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EcranActualites(modele: Modele) {
    val contexte = LocalContext.current
    val sources by modele.sources.collectAsState()
    val articles by modele.articles.collectAsState()
    var choisie by remember { mutableStateOf("") }
    var enCours by remember { mutableStateOf(false) }
    var gerer by remember { mutableStateOf(false) }
    var version by remember { mutableIntStateOf(0) }           // relit les préférences après un changement
    val vuAvant = remember { derniereVisite(contexte) }       // visite précédente, avant de la remplacer
    val portee = rememberCoroutineScope()
    val liste = rememberLazyListState()
    fun message(t: String) = Toast.makeText(contexte, t, Toast.LENGTH_LONG).show()

    fun relire() = portee.launch {
        enCours = true
        message("Actualisation en cours…")
        val (total, echecs) = actualiser(contexte)
        message("$total article(s) relu(s)" + if (echecs.isEmpty()) "" else ". Injoignable : ${echecs.joinToString()}")
        noterVisite(contexte)
        version++
        enCours = false
    }
    LaunchedEffect(Unit) { semerMedias(contexte) }
    // Visite enregistrée : la pastille du menu repart à zéro
    LaunchedEffect(articles.size) { noterVisite(contexte) }

    // Seules les catégories qui ont des articles sont montrées
    val categories = remember(sources, articles, version) {
        val avecArticles = articles.map { it.sourceId }.toSet()
        val presentes = sources.filter { it.actif && it.id in avecArticles }.map { it.categorie.ifBlank { "Autres" } }.toSet()
        val connues = lireCategories(contexte)
        connues.filter { it.nom in presentes } + (presentes - connues.map { it.nom }.toSet()).sorted().map { Categorie(it, "📰") }
    }
    val active = categories.firstOrNull { it.nom == choisie } ?: categories.firstOrNull()
    val medias = sources.filter { it.actif && it.categorie.ifBlank { "Autres" } == active?.nom }
        .map { s -> s to articles.filter { it.sourceId == s.id } }.filter { it.second.isNotEmpty() }
    LaunchedEffect(active?.nom) { liste.scrollToItem(0) }

    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp).padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // ---- Barre fixe : titre, date de mise à jour, réglages, actualisation ----
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("📰 Actualités", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                val maj = remember(version, articles) { dernierPassage(contexte) }
                if (maj > 0) Text("Mis à jour le ${enClair(maj)}", fontSize = 12.sp, color = Color.Gray)
            }
            IconButton(onClick = { gerer = true }) { Icon(Icons.Filled.Settings, "Mes Médias") }
            Button(enabled = !enCours, onClick = { relire() }) { Icon(Icons.Filled.Refresh, null); Text(" Actualiser") }
        }
        // ---- Onglets des catégories, avec leur pictogramme ----
        if (categories.size > 1) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            categories.forEach { c ->
                val actif = c.nom == active?.nom
                Column(
                    Modifier.clip(RoundedCornerShape(10.dp)).background(if (actif) Marine else Color.White)
                        .clickable(role = Role.Tab) { choisie = c.nom }.semantics { selected = actif }.padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("${c.icone} ${c.nom}", color = if (actif) Color.White else Marine, fontWeight = if (actif) FontWeight.Bold else FontWeight.Normal)
                    Box(Modifier.width(24.dp).height(3.dp).background(if (actif) Miel else Color.Transparent))
                }
            }
        }
        if (enCours) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (categories.isEmpty() && !enCours) Text("Touchez « Actualiser » (connexion Internet nécessaire). Les articles restent ensuite lisibles hors connexion.")

        Box(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(state = liste, verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 90.dp)) {
                medias.forEach { (source, siens) ->
                    // Le nom du média et son drapeau restent fixés en haut pendant que ses articles défilent
                    stickyHeader(key = "s${source.id}") {
                        val code = paysDe(source)
                        Row(
                            Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(10.dp))
                                .clickable { ouvrir(contexte, siteDe(source.adresse)) }.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (code.isNotEmpty()) Text(drapeau(code), fontSize = 20.sp,
                                modifier = Modifier.padding(end = 8.dp).semantics { contentDescription = PAYS[code] ?: code })
                            Text(source.nom, Modifier.weight(1f), fontWeight = FontWeight.Bold, color = Feuille, fontSize = 17.sp)
                            Icon(Icons.Filled.OpenInNew, "Ouvrir le site de ${source.nom}", tint = Feuille)
                        }
                    }
                    items(siens, key = { it.lien }) { a -> CarteArticle(a, source.nom, vuAvant > 0 && a.premierVu > vuAvant) }
                }
                if (medias.isNotEmpty()) item(key = "credit") {
                    Text("Photos et dessins : © leurs auteurs et médias d'origine, affichés depuis leur site ; les vidéos ne sont pas reprises.",
                        fontSize = 11.sp, color = Color.Gray)
                }
            }
            // ---- Flèches haut / bas, montrées seulement quand elles servent ----
            val enHaut by remember { derivedStateOf { liste.firstVisibleItemIndex > 0 || liste.firstVisibleItemScrollOffset > 200 } }
            val enBas by remember { derivedStateOf { liste.canScrollForward } }
            Column(Modifier.align(Alignment.BottomEnd).padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (enHaut) SmallFloatingActionButton(onClick = { portee.launch { liste.animateScrollToItem(0) } }) {
                    Icon(Icons.Filled.KeyboardArrowUp, "Remonter en haut")
                }
                if (enBas) SmallFloatingActionButton(onClick = { portee.launch { liste.animateScrollToItem(liste.layoutInfo.totalItemsCount.coerceAtLeast(1) - 1) } }) {
                    Icon(Icons.Filled.KeyboardArrowDown, "Descendre en bas")
                }
            }
        }
    }
    if (gerer) FenetreMedias(modele, sources) { gerer = false; version++ }
}

private fun ouvrir(contexte: android.content.Context, adresse: String) {
    try {
        contexte.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(adresse)))
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(contexte, "Aucun navigateur sur ce téléphone", Toast.LENGTH_LONG).show()
    }
}

/** Un article : illustration, titre, pastilles, résumé et lien vers l'article complet chez le média. */
@Composable
private fun CarteArticle(a: Article, media: String, nouveau: Boolean) {
    val contexte = LocalContext.current
    Card(Modifier.fillMaxWidth().clickable { ouvrir(contexte, a.lien) }, colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (a.image.isNotEmpty()) Illustration(a.image)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(a.titre, fontWeight = FontWeight.Bold)
                if (nouveau) Pastille("Nouveau", Color(0xFFC62828), Color.White)
                if (a.traduit) Pastille("🌐 Traduit vers FR", Color(0xFFD6ECFA), Color(0xFF0B4F75))
                if (a.resume.isNotBlank()) Text(a.resume + if (a.ia) "" else " (début de l'article)", fontSize = 13.sp, maxLines = 6, overflow = TextOverflow.Ellipsis)
                if (a.publieLe > 0) Text(enClair(a.publieLe), fontSize = 11.sp, color = Color.Gray)
                Text("Lire l'article complet chez $media →", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Feuille)
            }
        }
    }
}

@Composable
private fun Pastille(texte: String, fond: Color, encre: Color) =
    Text(texte, color = encre, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.background(fond, RoundedCornerShape(50)).padding(horizontal = 8.dp, vertical = 2.dp))

// Images déjà chargées (mémoire limitée à une vingtaine de Mo)
private val images = object : LruCache<String, Bitmap>(20 * 1024) { override fun sizeOf(key: String, value: Bitmap) = value.byteCount / 1024 }

@Composable
private fun Illustration(adresse: String) {
    var image by remember(adresse) { mutableStateOf(images.get(adresse)) }
    var echec by remember(adresse) { mutableStateOf(false) }
    LaunchedEffect(adresse) {
        if (image == null) {
            image = withContext(Dispatchers.IO) {
                runCatching {
                    val octets = telecharger(adresse)
                    val taille = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(octets, 0, octets.size, taille)
                    var reduction = 1
                    while (taille.outWidth / (reduction * 2) >= 320) reduction *= 2
                    BitmapFactory.decodeByteArray(octets, 0, octets.size, BitmapFactory.Options().apply { inSampleSize = reduction })
                }.getOrNull()
            }?.also { images.put(adresse, it) }
            echec = image == null
        }
    }
    // Une image qui ne se charge pas est simplement masquée
    if (!echec) Box(Modifier.size(width = 96.dp, height = 72.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFFEFEFEF))) {
        image?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
    }
}

/** « Mes Médias » : catégories, médias (catégorie, pays, actif), passage quotidien et ajout. */
@Composable
private fun FenetreMedias(modele: Modele, sources: List<Source>, fermer: () -> Unit) {
    val contexte = LocalContext.current
    var categories by remember { mutableStateOf(lireCategories(contexte)) }
    var heure by remember { mutableIntStateOf(heurePassage(contexte)) }
    var nom by remember { mutableStateOf("") }
    var adresse by remember { mutableStateOf("") }
    var categorie by remember { mutableStateOf(categories.firstOrNull()?.nom ?: "") }
    var pays by remember { mutableStateOf("") }
    var nouvelle by remember { mutableStateOf("") }
    var icone by remember { mutableStateOf("📰") }
    var erreur by remember { mutableStateOf("") }
    var aRetirer by remember { mutableStateOf<Source?>(null) }
    var categorieARetirer by remember { mutableStateOf<String?>(null) }
    fun garder(liste: List<Categorie>) { categories = liste; ecrireCategories(contexte, liste) }
    fun dit(t: String) = Toast.makeText(contexte, t, Toast.LENGTH_SHORT).show()
    fun nomPays(code: String) = if (code.isEmpty()) "D'après l'adresse" else "${drapeau(code)} ${PAYS[code]}"

    Fenetre("Mes Médias", Icons.Filled.Newspaper, fermer) {
        Text("Enregistré automatiquement", fontSize = 12.sp, color = Color.Gray)
        Text("Passage quotidien", fontWeight = FontWeight.Bold)
        Liste("Heure du passage", heure, (0..23).toList(), { "%02d:00".format(it) }, { heure = it; reglerHeurePassage(contexte, it); dit("Heure enregistrée") })

        Text("Catégories (${categories.size})", fontWeight = FontWeight.Bold)
        categories.forEach { c ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${c.icone} ${c.nom} (${sources.count { it.categorie == c.nom }})", Modifier.weight(1f))
                IconButton(onClick = { categorieARetirer = c.nom }) { Icon(Icons.Filled.Delete, "Supprimer la catégorie ${c.nom}") }
            }
        }
        Champ(nouvelle, { nouvelle = it.take(40) }, "Nouvelle catégorie", Icons.Filled.Label, "ex. Sport, Cuisine, Santé…")
        Liste("Pictogramme", icone, ICONES, { it }, { icone = it })
        OutlinedButton(onClick = {
            val n = nouvelle.trim()
            erreur = when {
                n.length < 2 -> "Donnez un nom à la catégorie"
                categories.any { it.nom.equals(n, true) } -> "Cette catégorie existe déjà"
                categories.size >= MAX_CATEGORIES -> "$MAX_CATEGORIES catégories au plus"
                else -> { garder(categories + Categorie(n, icone)); nouvelle = ""; dit("Catégorie créée"); "" }
            }
        }) { Icon(Icons.Filled.Add, null); Text(" Créer") }

        Text("Médias suivis (${sources.size})", fontWeight = FontWeight.Bold)
        sources.forEach { s ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(s.actif, { modele.enregistrer(s.copy(actif = it)) })
                        Text("${drapeau(paysDe(s))} ${s.nom}", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                        IconButton(onClick = { aRetirer = s }) { Icon(Icons.Filled.Delete, "Retirer ${s.nom}") }
                    }
                    Text(s.adresse, fontSize = 11.sp, color = Color.Gray)
                    val gardes = modele.articles.value.filter { it.sourceId == s.id }
                    Text(when {
                        s.erreur.isNotEmpty() -> "⚠ ${s.erreur}"
                        s.majLe > 0 -> "${enClair(s.majLe)} · ${gardes.size} article(s) · ${gardes.count { it.image.isNotEmpty() }} image(s)"
                        else -> "Pas encore lu"
                    }, fontSize = 11.sp)
                    Liste("Catégorie", s.categorie, categories.map { it.nom }, { it }, { modele.enregistrer(s.copy(categorie = it)) })
                    Liste("Pays", s.pays, listOf("") + PAYS.keys, ::nomPays, { modele.enregistrer(s.copy(pays = it)) })
                }
            }
        }

        Text("Ajouter un média", fontWeight = FontWeight.Bold)
        Champ(nom, { nom = it.take(60) }, "Nom du média", Icons.Filled.Newspaper)
        Champ(adresse, { adresse = it.take(300) }, "Adresse d'une page ou d'un flux RSS (https://…)", Icons.Filled.RssFeed)
        Liste("Catégorie", categorie, categories.map { it.nom }, { it }, { categorie = it })
        Liste("Pays", pays, listOf("") + PAYS.keys, ::nomPays, { pays = it })
        Text("Un flux RSS (adresse finissant souvent par /feed ou /rss) est plus fiable et fournit les images.", fontSize = 11.sp, color = Color.Gray)
        if (erreur.isNotEmpty()) Text(erreur, fontSize = 12.sp, color = Color(0xFFC62828))
        Button(onClick = {
            erreur = when {
                nom.trim().length < 2 || !adresse.trim().startsWith("https://") -> "Indiquez un nom et une adresse commençant par https://"
                categorie.isBlank() -> "Créez d'abord une catégorie"
                sources.size >= MAX_MEDIAS -> "$MAX_MEDIAS médias au plus"
                else -> {
                    modele.enregistrer(Source(nom = nom.trim(), adresse = adresse.trim(), categorie = categorie, pays = pays))
                    nom = ""; adresse = ""; pays = ""; dit("Média ajouté"); ""
                }
            }
        }) { Icon(Icons.Filled.Add, null); Text(" Ajouter") }
    }

    aRetirer?.let { s ->
        Confirmation("Retirer « ${s.nom} » ?", { aRetirer = null }) { modele.supprimer(s); dit("Média retiré") }
    }
    categorieARetirer?.let { c ->
        val n = sources.count { it.categorie == c }
        Confirmation(if (n > 0) "Supprimer la catégorie « $c » et ses $n média(s) ?" else "Supprimer la catégorie « $c » ?", { categorieARetirer = null }) {
            sources.filter { it.categorie == c }.forEach { modele.supprimer(it) }
            garder(categories.filter { it.nom != c })
            if (categorie == c) categorie = categories.firstOrNull()?.nom ?: ""
            dit("Catégorie supprimée")
        }
    }
}

@Composable
private fun Confirmation(question: String, fermer: () -> Unit, oui: () -> Unit) = AlertDialog(
    onDismissRequest = fermer,
    text = { Text(question) },
    confirmButton = { Button(onClick = { oui(); fermer() }) { Icon(Icons.Filled.Delete, null); Text(" Supprimer") } },
    dismissButton = { TextButton(onClick = fermer) { Icon(Icons.Filled.Close, null); Text(" Annuler") } },
)
