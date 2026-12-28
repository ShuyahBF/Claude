package com.ouoba.polleni.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ouoba.polleni.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// ===== Lecture d'un cours sur tout l'écran : pages, surlignage, notes et dessin =====

private val SURLIGNEURS = listOf(Color(0xFFFFF176), Color(0xFFA5D6A7), Color(0xFFF8BBD0))
private val NOMS_SURLIGNEURS = listOf("jaune", "vert", "rose")
private val CRAYONS = listOf(Color(0xFFD32F2F), Color(0xFF1565C0), Color(0xFF2E7D32), Color(0xFF111111))
private val NOMS_CRAYONS = listOf("rouge", "bleu", "vert", "noir")

/** « ecriture » faux : classe ou espace d'un enfant, on lit seulement. « avecPhoto » faux : pas de photo chez ce lecteur. */
@Composable
internal fun Lecteur(pages: List<Cours>, depart: Int, ecriture: Boolean, avecPhoto: Boolean, enregistrer: (Cours) -> Unit, fermer: () -> Unit) =
    Dialog(onDismissRequest = fermer, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        var rang by remember { mutableIntStateOf(depart) }
        var photo by remember { mutableStateOf(false) }
        var taille by remember { mutableIntStateOf(18) }
        var enregistreLe by remember { mutableStateOf("") }
        val page = pages.getOrNull(rang.coerceIn(0, maxOf(0, pages.size - 1)))
        if (page == null) { fermer(); return@Dialog }
        fun garder(m: Marques) {
            enregistrer(page.copy(marques = m.ecrire()))
            enregistreLe = SimpleDateFormat("HH:mm:ss", Locale.FRANCE).format(Date())
        }
        Surface(Modifier.fillMaxSize(), color = Color.White) {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().background(Marine).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = fermer) { Icon(Icons.Filled.Close, "Fermer le plein écran", tint = Color.White) }
                    Text(page.chapitre.ifBlank { "Page De Cours" }, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    if (!photo) {
                        TextButton(onClick = { taille = maxOf(12, taille - 2) }) { Text("A−", color = Color.White, fontSize = 16.sp) }
                        TextButton(onClick = { taille = minOf(34, taille + 2) }) { Text("A+", color = Color.White, fontSize = 20.sp) }
                    }
                }
                if (avecPhoto) Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(false to "📄 Texte", true to "🖼️ Photo").forEach { (valeur, nom) ->
                        val choisi = photo == valeur
                        // Onglet actif : blanc en gras sur bleu marine, petit trait miel sous le texte
                        Column(Modifier.background(if (choisi) Marine else Color.Transparent, MaterialTheme.shapes.medium)
                            .clickable(role = Role.Tab) { photo = valeur }.padding(horizontal = 18.dp, vertical = 8.dp).width(IntrinsicSize.Max),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(nom, color = if (choisi) Color.White else Marine, fontWeight = if (choisi) FontWeight.Bold else FontWeight.Normal, maxLines = 1)
                            Box(Modifier.fillMaxWidth().height(3.dp).background(if (choisi) Miel else Color.Transparent))
                        }
                    }
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    key(page.id) {
                        if (photo && avecPhoto) PagePhoto(page, ecriture, ::garder) else PageTexte(page, ecriture, taille, ::garder)
                    }
                }
                if (enregistreLe.isNotEmpty()) Text("✓ Enregistré automatiquement à $enregistreLe", color = Color(0xFF2E7D32), fontSize = 12.sp,
                    modifier = Modifier.align(Alignment.CenterHorizontally))
                Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(enabled = rang > 0, onClick = { rang-- }) { Icon(Icons.Filled.ChevronLeft, null); Text("Précédente") }
                    Text("${rang + 1} / ${pages.size}", Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center, fontWeight = FontWeight.Bold)
                    OutlinedButton(enabled = rang < pages.size - 1, onClick = { rang++ }) { Text("Suivante"); Icon(Icons.Filled.ChevronRight, null) }
                }
            }
        }
    }

/** Le texte de la page : on sélectionne des mots (appui long), puis on surligne ou on note. */
@Composable
private fun PageTexte(page: Cours, ecriture: Boolean, taille: Int, garder: (Marques) -> Unit) {
    val marques = Marques.lire(page.marques)
    var selection by remember { mutableStateOf(TextRange.Zero) }
    var noter by remember { mutableStateOf<Surligne?>(null) }
    var note by remember { mutableStateOf("") }
    val debut = selection.min.coerceIn(0, page.texte.length)
    val fin = selection.max.coerceIn(0, page.texte.length)
    val touche = marques.touche(debut, fin)
    val couleurs = AnnotatedString.Builder(page.texte).apply {
        marques.surlignes.forEach { s ->
            val a = s.debut.coerceIn(0, page.texte.length)
            val b = s.fin.coerceIn(0, page.texte.length)
            if (b > a) addStyle(SpanStyle(background = SURLIGNEURS[s.couleur.coerceIn(0, SURLIGNEURS.lastIndex)]), a, b)
        }
    }.toAnnotatedString()

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (page.texte.isBlank()) Text("Le texte de cette page n'est pas encore lu : fermez, touchez la page puis « Lire Le Texte (IA) ».")
            else BasicTextField(TextFieldValue(page.texte, TextRange(debut, fin)), { selection = it.selection }, Modifier.fillMaxWidth(), readOnly = true,
                textStyle = TextStyle(fontSize = taille.sp, lineHeight = (taille * 1.45f).sp, color = Marine),
                visualTransformation = VisualTransformation { TransformedText(couleurs, OffsetMapping.Identity) })
            marques.surlignes.filter { it.note.isNotBlank() }.forEach { s ->
                val extrait = page.texte.substring(s.debut.coerceIn(0, page.texte.length), s.fin.coerceIn(0, page.texte.length)).take(60)
                Text("📝 « $extrait » : ${s.note}", fontSize = 14.sp,
                    modifier = Modifier.fillMaxWidth().background(SURLIGNEURS[s.couleur.coerceIn(0, SURLIGNEURS.lastIndex)], MaterialTheme.shapes.small).padding(8.dp))
            }
        }
        if (ecriture && page.texte.isNotBlank()) Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            if (fin == debut && touche == null) Text("Appuyez longuement sur un mot, puis étirez la sélection pour surligner ou noter.", fontSize = 12.sp, color = Color.Gray)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SURLIGNEURS.forEachIndexed { i, couleur ->
                    Pastille(couleur, "Surligner en ${NOMS_SURLIGNEURS[i]}", fin > debut, false) { garder(marques.surligner(debut, fin, i)) }
                }
                TextButton(enabled = touche != null || fin > debut || debut > 0, onClick = {
                    Marques.paragraphe(page.texte, debut, fin).let { selection = TextRange(it.first, it.second) }
                }) { Text("¶ Paragraphe") }
                IconButton(enabled = touche != null || fin > debut, onClick = {
                    val cible = touche ?: marques.surligner(debut, fin, 0).also(garder).touche(debut, fin)
                    note = cible?.note ?: ""
                    noter = cible
                }) { Icon(Icons.Filled.EditNote, "Ajouter une note", tint = if (touche != null || fin > debut) Marine else Color.LightGray) }
                IconButton(enabled = touche != null, onClick = {
                    val zone = if (fin > debut) debut to fin else touche!!.debut to touche.fin
                    garder(marques.effacer(zone.first, zone.second))
                }) { Icon(Icons.Filled.FormatColorReset, "Effacer le surlignage", tint = if (touche != null) Marine else Color.LightGray) }
            }
        }
    }
    noter?.let { cible ->
        AlertDialog(onDismissRequest = { noter = null }, title = { Text("Ma Note") },
            text = { OutlinedTextField(note, { note = it.take(500) }, label = { Text("Note sur ce passage") }) },
            confirmButton = { TextButton(enabled = note != cible.note, onClick = {
                val actuelles = Marques.lire(page.marques)
                garder((actuelles.takeIf { cible in it.surlignes } ?: actuelles.surligner(cible.debut, cible.fin, cible.couleur)).let { m ->
                    m.noter(m.touche(cible.debut, cible.fin) ?: cible, note) })
                noter = null
            }) { Icon(Icons.Filled.Check, null); Text(" Enregistrer") } },
            dismissButton = { TextButton(onClick = { noter = null }) { Icon(Icons.Filled.Close, null); Text(" Annuler") } })
    }
}

/** La photo de la page : pincer pour agrandir, ou crayon pour dessiner par-dessus (l'image d'origine n'est jamais modifiée). */
@Composable
private fun PagePhoto(page: Cours, ecriture: Boolean, garder: (Marques) -> Unit) {
    val contexte = LocalContext.current
    val image by produceState<android.graphics.Bitmap?>(null, page.fichier) {
        value = withContext(Dispatchers.IO) { lireImage(File(dossierCours(contexte), page.fichier), 1600) }
    }
    val marques = Marques.lire(page.marques)
    val dernieres by rememberUpdatedState(marques)
    val sauver by rememberUpdatedState(garder)
    var dessin by remember { mutableStateOf(false) }
    var crayon by remember { mutableIntStateOf(0) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var decalage by remember { mutableStateOf(Offset.Zero) }
    var enCours by remember { mutableStateOf<List<Float>>(emptyList()) }
    var confirmer by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth().clipToBounds().pointerInput(dessin) {
            if (!dessin) detectTransformGestures { _, deplacement, facteur, _ ->
                zoom = (zoom * facteur).coerceIn(1f, 5f)
                decalage = if (zoom == 1f) Offset.Zero else decalage + deplacement
            }
        }, Alignment.Center) {
            val bitmap = image
            if (bitmap == null) Text("Photo absente sur ce téléphone.")
            else Box(Modifier.graphicsLayer { scaleX = zoom; scaleY = zoom; translationX = decalage.x; translationY = decalage.y }
                .aspectRatio(bitmap.width.toFloat() / bitmap.height)) {
                Image(bitmap.asImageBitmap(), "Page de cours", Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
                Canvas(Modifier.fillMaxSize().pointerInput(dessin, crayon) {
                    if (!dessin) return@pointerInput
                    fun point(p: Offset) = listOf((p.x / size.width).coerceIn(0f, 1f), (p.y / size.height).coerceIn(0f, 1f))
                    detectDragGestures(onDragStart = { enCours = point(it) }, onDrag = { c, _ -> c.consume(); enCours = enCours + point(c.position) },
                        onDragEnd = { if (enCours.size >= 4) sauver(dernieres.copy(traits = dernieres.traits + Trait(crayon, enCours))); enCours = emptyList() },
                        onDragCancel = { enCours = emptyList() })
                }) {
                    (marques.traits + Trait(crayon, enCours)).forEach { t ->
                        if (t.points.size < 4) return@forEach
                        val chemin = Path()
                        chemin.moveTo(t.points[0] * size.width, t.points[1] * size.height)
                        for (i in 2 until t.points.size - 1 step 2) chemin.lineTo(t.points[i] * size.width, t.points[i + 1] * size.height)
                        drawPath(chemin, CRAYONS[t.couleur.coerceIn(0, CRAYONS.lastIndex)], style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                }
            }
        }
        if (ecriture) Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = dessin, onClick = { dessin = !dessin }, label = { Text("Dessiner") }, leadingIcon = { Icon(Icons.Filled.Edit, null) })
            if (dessin) CRAYONS.forEachIndexed { i, couleur -> Pastille(couleur, "Crayon ${NOMS_CRAYONS[i]}", true, crayon == i) { crayon = i } }
            Spacer(Modifier.weight(1f))
            IconButton(enabled = marques.traits.isNotEmpty(), onClick = { confirmer = false; garder(marques.copy(traits = marques.traits.dropLast(1))) }) {
                Icon(Icons.Filled.Undo, "Annuler le dernier trait") }
            IconButton(enabled = marques.traits.isNotEmpty(), onClick = {
                if (confirmer) { garder(marques.copy(traits = emptyList())); confirmer = false }
                else { confirmer = true; Avis.montrer(contexte, "Touchez encore la corbeille pour effacer tous les dessins.", false) }
            }) { Icon(Icons.Filled.Delete, "Effacer tous les dessins") }
        }
    }
}

@Composable
private fun Pastille(couleur: Color, nom: String, active: Boolean, choisie: Boolean, toucher: () -> Unit) {
    Box(Modifier.size(34.dp).background(if (active) couleur else couleur.copy(alpha = 0.3f), CircleShape)
        .border(if (choisie) 3.dp else 1.dp, if (choisie) Marine else Color.Gray, CircleShape)
        .clickable(enabled = active, onClickLabel = nom, role = Role.Button, onClick = toucher))
}
