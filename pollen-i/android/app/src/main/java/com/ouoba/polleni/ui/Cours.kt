package com.ouoba.polleni.ui

import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ouoba.polleni.*
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ===== Mes cours : pages photographiées depuis le cahier, rangées par matière et chapitre =====
@Composable
fun EcranCours(modele: Modele) {
    val contexte = LocalContext.current
    val matieres by modele.matieres.collectAsState()
    val cours by modele.cours.collectAsState()
    var matiere by rememberSaveable { mutableLongStateOf(0L) }
    var chapitre by rememberSaveable { mutableStateOf("") }
    var enCours by rememberSaveable { mutableStateOf("") }        // photo en train d'être prise
    var ouvert by remember { mutableStateOf<Cours?>(null) }
    var plein by remember { mutableStateOf<Long?>(null) }         // page lue sur tout l'écran
    val lectureSeule = Espaces.inscrit()     // cours d'une classe : on les lit
    val portee = rememberCoroutineScope()

    if (matiere == 0L) matieres.firstOrNull()?.let { matiere = it.id }
    val lignes = androidx.compose.foundation.lazy.rememberLazyListState()
    PageTele(org.json.JSONObject().put("ecran", "pages").put("matiere", matiere).put("chapitre", chapitre.trim().take(80)))
    DefilementTele(lignes)
    val choix = matieres.map { it.id } + if (cours.any { c -> matieres.none { it.id == c.matiereId } }) listOf(-1L) else emptyList()
    val pages = cours.filter { c ->
        val dansLaMatiere = if (matiere == -1L) matieres.none { it.id == c.matiereId } else c.matiereId == matiere
        dansLaMatiere && (chapitre.isBlank() || simplifier(c.chapitre).contains(simplifier(chapitre)))
    }

    fun ajouter(nom: String) =
        modele.enregistrer(Cours(matiereId = matiere, chapitre = chapitre.trim(), fichier = nom, ajouteLe = System.currentTimeMillis()))

    val photo = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { reussie ->
        val fichier = File(dossierCours(contexte), enCours)
        if (reussie && fichier.length() > 0) ajouter(enCours) else fichier.delete()
    }
    val galerie = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(20)) { adresses ->
        if (adresses.isNotEmpty()) portee.launch {
            Avis.montrer(contexte, "Importation en cours…", false)
            val noms = withContext(Dispatchers.IO) { adresses.mapNotNull { importer(contexte, it) } }
            noms.forEach { ajouter(it) }
            Avis.montrer(contexte, "${noms.size} page(s) ajoutée(s)", false)
        }
    }

    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(if (lectureSeule) "Cours De La Classe" else "Mes Cours", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        if (matieres.isEmpty()) {
            Text(if (lectureSeule) "Aucun cours publié pour le moment." else "Créez d'abord vos matières (onglet « Matières »), puis photographiez vos cours.")
            return@Column
        }
        Liste("Matière", matiere, choix, { id -> matieres.firstOrNull { it.id == id }?.nom ?: "Sans matière" }, { matiere = it })
        Champ(chapitre, { chapitre = it }, if (lectureSeule) "Chapitre (filtre)" else "Chapitre (filtre, et rangement des nouvelles pages)", Icons.Filled.Bookmark)
        if (!lectureSeule) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = matiere > 0, onClick = {
                enCours = nouveauNom()
                try { photo.launch(adressePhoto(contexte, enCours)) }
                catch (e: ActivityNotFoundException) { Avis.montrer(contexte, "Aucun appareil photo disponible", true) }
            }) { Icon(Icons.Filled.PhotoCamera, null); Spacer(Modifier.width(6.dp)); Text("Photographier") }
            OutlinedButton(enabled = matiere > 0, onClick = {
                galerie.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }) { Icon(Icons.Filled.Image, null); Spacer(Modifier.width(6.dp)); Text("Importer") }
        }
        Text("${pages.size} page(s)", fontSize = 12.sp)
        if (Espaces.administration()) Text("Les inscrits reçoivent le texte des pages, pas les photos : touchez chaque page puis « Lire Le Texte (IA) ».",
            fontSize = 12.sp, color = Marine)
        LazyColumn(state = lignes, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(pages, key = { it.id }) { c ->
                Card(Modifier.fillMaxWidth().clickable { ouvert = c }) {
                    Row(Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (!lectureSeule && (!Espaces.enfant() || imagePresente(contexte, c.fichier))) Vignette(c.fichier, 220, Modifier.width(110.dp).aspectRatio(0.75f), ContentScale.Crop)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(c.chapitre.ifBlank { "Sans chapitre" }, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(c.texte.ifBlank { if (lectureSeule) "Texte pas encore lu par le créateur." else if (Espaces.enfant()) "Texte pas encore reçu : votre enfant doit lire la page par l'IA, puis ouvrir Pollen-i avec Internet." else "Texte pas encore lu : touchez la page puis « Lire Le Texte (IA) »." },
                                fontSize = 12.sp, maxLines = if (Espaces.enfant()) 40 else 8, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { plein = c.id }) { Icon(Icons.Filled.Fullscreen, "Lire sur tout l'écran", tint = Marine) }
                    }
                }
            }
        }
    }
    ouvert?.let { c -> if (lectureSeule) FenetreLecture(c) { ouvert = null } else FenetrePage(c, matieres, modele) { ouvert = null } }
    plein?.let { depart ->
        Lecteur(pages, pages.indexOfFirst { it.id == depart }.coerceAtLeast(0), ecriture = !lectureSeule && !Espaces.enfant(),
            avecPhoto = !lectureSeule && !Espaces.enfant(), enregistrer = { modele.enregistrer(it) },
            matiere = matieres.firstOrNull { it.id == matiere }?.nom ?: "", classe = modele.profil.value?.profil?.classe ?: "") { plein = null }
    }
}

/** La page d'une classe : le texte lu sur la photo (les photos restent chez le créateur). */
@Composable
private fun FenetreLecture(page: Cours, fermer: () -> Unit) {
    AlertDialog(
        onDismissRequest = fermer,
        title = { Text(page.chapitre.ifBlank { "Page De Cours" }) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(page.texte.ifBlank { "Le texte de cette page n'a pas encore été lu par le créateur de la classe." }, fontSize = 14.sp)
            }
        },
        confirmButton = { TextButton(onClick = fermer) { Icon(Icons.Filled.Close, null); Text(" Fermer") } },
    )
}

/** Image lue hors de l'écran (l'interface ne se fige pas). */
@Composable
private fun Vignette(nom: String, largeur: Int, modifier: Modifier, ajustement: ContentScale) {
    val contexte = LocalContext.current
    val image by produceState<android.graphics.Bitmap?>(null, nom, largeur) {
        value = withContext(Dispatchers.IO) { lireImage(File(dossierCours(contexte), nom), largeur) }
    }
    Box(modifier, Alignment.Center) {
        image?.let { Image(it.asImageBitmap(), "Page de cours", Modifier.fillMaxSize(), contentScale = ajustement) }
            ?: Icon(Icons.Filled.Image, "Image en cours de lecture")
    }
}

/** Voir une page (pincer pour agrandir), changer son chapitre, sa matière, sa note, ou la supprimer. */
@Composable
private fun FenetrePage(origine: Cours, matieres: List<Matiere>, modele: Modele, fermer: () -> Unit) {
    var chapitre by remember { mutableStateOf(origine.chapitre) }
    var note by remember { mutableStateOf(origine.note) }
    var matiere by remember { mutableLongStateOf(origine.matiereId) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var decalageX by remember { mutableFloatStateOf(0f) }
    var decalageY by remember { mutableFloatStateOf(0f) }
    var confirmer by remember { mutableStateOf(false) }
    var base by remember { mutableStateOf(origine) }              // dernière version enregistrée
    var texte by remember { mutableStateOf(origine.texte) }
    var lecture by remember { mutableStateOf(false) }
    val contexte = LocalContext.current
    val portee = rememberCoroutineScope()
    val pressePapiers = LocalClipboardManager.current
    val nouvelle = base.copy(chapitre = chapitre.trim(), note = note.trim(), matiereId = matiere, texte = texte.trim(),
        marques = Marques.lire(base.marques).recaler(base.texte, texte.trim()).ecrire())

    // La photo part au serveur ; le texte reçu est enregistré aussitôt (annoncé), puis relu et corrigé par l'apprenant
    fun lire() = portee.launch {
        lecture = true
        Avis.montrer(contexte, "Lecture de la page en cours…", false)
        val message = runCatching { Ocr.lire(contexte, File(dossierCours(contexte), origine.fichier)) }.fold({ lu ->
            if (lu.isBlank()) "Aucun texte trouvé sur cette photo." else {
                texte = lu
                base = base.copy(texte = lu, marques = Marques.lire(base.marques).recaler(base.texte, lu).ecrire())
                modele.enregistrer(base)
                "✓ Texte lu et enregistré : relisez-le."
            }
        }, { if (it is IllegalStateException) it.message ?: "Lecture impossible." else "Impossible : vérifiez la connexion Internet." })
        Avis.montrer(contexte, message, true)
        lecture = false
    }

    Fenetre("Page De Cours", Icons.Filled.MenuBook, fermer, valider = { modele.enregistrer(nouvelle); fermer() }, modifie = nouvelle != origine) {
        val sansImage = Espaces.enfant() && !imagePresente(contexte, origine.fichier)     // l'illustration créée par le parent se voit chez lui
        if (!sansImage) Box(Modifier.fillMaxWidth().height(if (texte.isBlank()) 320.dp else 220.dp).clipToBounds().pointerInput(Unit) {
            detectTransformGestures { _, deplacement, facteur, _ ->
                zoom = (zoom * facteur).coerceIn(1f, 5f)
                decalageX = if (zoom == 1f) 0f else decalageX + deplacement.x
                decalageY = if (zoom == 1f) 0f else decalageY + deplacement.y
            }
        }) {
            Vignette(origine.fichier, 1200, Modifier.fillMaxSize().graphicsLayer {
                scaleX = zoom; scaleY = zoom; translationX = decalageX; translationY = decalageY
            }, ContentScale.Fit)
        }
        if (texte.isNotBlank()) {
            OutlinedTextField(texte, { texte = it }, Modifier.fillMaxWidth().heightIn(max = if (sansImage) 4000.dp else 260.dp),
                label = { Text("Texte lu par l'IA : à relire") }, leadingIcon = { Icon(Icons.Filled.Notes, null) })
            TextButton(onClick = {
                pressePapiers.setText(AnnotatedString(texte))
                Avis.montrer(contexte, "Texte copié", false)
            }) { Icon(Icons.Filled.ContentCopy, null); Text(" Copier le texte") }
        }
        if (!Espaces.enfant()) Button(enabled = !lecture, onClick = { lire() }) {
            Icon(Icons.Filled.DocumentScanner, null); Spacer(Modifier.width(6.dp))
            Text(if (lecture) "Lecture en cours…" else if (texte.isBlank()) "Lire Le Texte (IA)" else "Relire Avec L'IA")
        }
        if (lecture) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (!Espaces.enfant()) Text("La photo est envoyée au serveur pour être lue, elle n'y est pas gardée.", fontSize = 12.sp)
        else if (texte.isBlank()) Text("Aucun texte reçu pour cette page.", fontSize = 13.sp)
        Liste("Matière", matiere, matieres.map { it.id }, { id -> matieres.firstOrNull { it.id == id }?.nom ?: "Sans matière" }, { matiere = it })
        Champ(chapitre, { chapitre = it }, "Chapitre", Icons.Filled.Bookmark)
        Champ(note, { note = it }, "Ma note", Icons.Filled.Edit)
        TextButton(onClick = { if (confirmer) { modele.supprimer(base); fermer() } else confirmer = true }) {
            Icon(Icons.Filled.Delete, null); Text(if (confirmer) "Toucher encore pour supprimer définitivement" else "Supprimer cette page")
        }
    }
}
