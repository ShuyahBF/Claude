package com.ouoba.polleni.ui

import kotlinx.coroutines.launch
import android.net.Uri
import android.content.Intent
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

// ===== Lecture d'un cours sur tout l'écran : pages, surlignage, notes et dessin =====

private val SURLIGNEURS = listOf(Color(0xFFFFF176), Color(0xFFA5D6A7), Color(0xFFF8BBD0))
private val NOMS_SURLIGNEURS = listOf("jaune", "vert", "rose")
private val CRAYONS = listOf(Color(0xFFD32F2F), Color(0xFF1565C0), Color(0xFF2E7D32), Color(0xFF111111))
private val NOMS_CRAYONS = listOf("rouge", "bleu", "vert", "noir")

/** « ecriture » faux : classe ou espace d'un enfant, on lit seulement. « avecPhoto » faux : pas de photo chez ce lecteur. */
@Composable
internal fun Lecteur(pages: List<Cours>, depart: Int, ecriture: Boolean, avecPhoto: Boolean, enregistrer: (Cours) -> Unit,
                     matiere: String = "", classe: String = "", fermer: () -> Unit) =
    Dialog(onDismissRequest = fermer, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        var rang by remember { mutableIntStateOf(depart) }
        var photo by remember { mutableStateOf(false) }
        var taille by remember { mutableIntStateOf(18) }
        var enregistreLe by remember { mutableStateOf("") }
        var aExpliquer by remember { mutableStateOf("") }          // passage choisi
        var reserve by remember { mutableStateOf(false) }          // fonction PLATINIUM demandée sans la formule
        var dessine by remember { mutableStateOf(false) }          // illustration en cours
        val contexte = LocalContext.current
        val portee = rememberCoroutineScope()
        val page = pages.getOrNull(rang.coerceIn(0, maxOf(0, pages.size - 1)))
        if (page == null) { fermer(); return@Dialog }
        // Télé reliée : ce qui est à l'écran part aussitôt (page, onglet, surlignages, dessins, défilement)
        var fenetreTele by remember { mutableStateOf(false) }
        var defile by remember(page.id, photo) { mutableIntStateOf(0) }
        var surTele by remember { mutableStateOf("") }
        LaunchedEffect(Unit) { Tele.charger(contexte) }
        if (fenetreTele) FenetreTele { fenetreTele = false }
        val enGrand = aExpliquer.isEmpty() && !reserve && !fenetreTele        // sinon la télé recopie l'écran, fenêtre comprise
        DisposableEffect(enGrand) { Miroir.lecture = enGrand; onDispose { Miroir.lecture = false } }
        LaunchedEffect(Tele.reliee, page.id, page.texte, page.marques, photo, defile, enGrand) {
            if (Tele.reliee.isEmpty() || !enGrand) return@LaunchedEffect
            surTele = "Envoi à la télé…"
            delay(400)
            surTele = runCatching {
                withContext(Dispatchers.IO) { Tele.envoyer(contexte, Tele.vue(contexte, page.chapitre.ifBlank { matiere.ifBlank { "Page De Cours" } }, page, photo && avecPhoto, defile)) }
                "✓ Affiché sur la télé"
            }.getOrElse { erreurTele(it) }
        }
        fun garder(m: Marques) {
            enregistrer(page.copy(marques = m.ecrire()))
            enregistreLe = SimpleDateFormat("HH:mm:ss", Locale.FRANCE).format(Date())
        }
        if (aExpliquer.isNotEmpty()) FenetreExplication(page, matiere, classe, aExpliquer, ::garder) { aExpliquer = "" }
        if (reserve) AlertDialog(onDismissRequest = { reserve = false }, title = { Text("Formule PLATINIUM") },
            text = { Text("Les explications (Liluvine, groupe de révision, parents) et les illustrations sont réservées à la formule PLATINIUM : Plus → Abonnement.") },
            confirmButton = { TextButton(onClick = { reserve = false }) { Text("✓ Compris") } })
        Surface(Modifier.fillMaxSize(), color = Color.White) {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().background(Marine).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = fermer) { Icon(Icons.Filled.Close, "Fermer le plein écran", tint = Color.White) }
                    Text(page.chapitre.ifBlank { "Page De Cours" }, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    IconButton(onClick = { fenetreTele = true }) { Icon(Icons.Filled.Tv, "Afficher sur la télé", tint = if (Tele.reliee.isEmpty()) Color.White else Miel) }
                    if (ecriture) IconButton(enabled = !dessine && page.texte.isNotBlank(), onClick = {
                        if (!Platinium.ouvert(contexte)) reserve = true else {
                            dessine = true
                            Avis.montrer(contexte, "Liluvine dessine l'illustration…", false)
                            portee.launch {
                                val dit = runCatching {
                                    val (fichier, legende) = withContext(Dispatchers.IO) {
                                        val s = Platinium.schema(contexte, matiere.ifBlank { "Cours" }, classe, page.texte, false)
                                        Platinium.dessiner(contexte, s) to (s.optString("titre") + "\n" + s.optString("legende"))
                                    }
                                    enregistrer(Cours(matiereId = page.matiereId, chapitre = page.chapitre, fichier = fichier, texte = legende.trim(),
                                        note = "Illustration de Liluvine", ajouteLe = System.currentTimeMillis()))
                                    "✓ Illustration ajoutée aux pages de ce cours."
                                }.getOrElse { if (it is IllegalStateException) it.message ?: "Impossible." else "Impossible : vérifiez la connexion Internet." }
                                Avis.montrer(contexte, dit, true)
                                dessine = false
                            }
                        }
                    }) { Icon(Icons.Filled.AutoAwesome, "Illustrer cette page (PLATINIUM)", tint = if (page.texte.isBlank()) Color.Gray else Miel) }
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
                        if (photo && avecPhoto) PagePhoto(page, ecriture, ::garder) else PageTexte(page, ecriture, taille, ::garder) { passage ->
                            if (Platinium.ouvert(contexte)) aExpliquer = passage else reserve = true
                        }
                    }
                }
                if (Tele.reliee.isNotEmpty()) Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("📺 $surTele", Modifier.weight(1f), fontSize = 12.sp, color = Marine)
                    if (!photo) {
                        IconButton(enabled = defile > 0, onClick = { defile-- }) { Icon(Icons.Filled.KeyboardArrowUp, "Remonter le texte sur la télé") }
                        IconButton(enabled = defile < 200, onClick = { defile++ }) { Icon(Icons.Filled.KeyboardArrowDown, "Descendre le texte sur la télé") }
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
private fun PageTexte(page: Cours, ecriture: Boolean, taille: Int, garder: (Marques) -> Unit, expliquer: (String) -> Unit) {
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
            // La sélection (ou le passage surligné touché) peut être expliquée : formule PLATINIUM
            if (fin > debut || touche != null) OutlinedButton(onClick = {
                val a = if (fin > debut) debut else touche!!.debut.coerceIn(0, page.texte.length)
                val b = if (fin > debut) fin else touche!!.fin.coerceIn(a, page.texte.length)
                expliquer(page.texte.substring(a, b))
            }) { Icon(Icons.Filled.HelpOutline, null); Text(" Demander Une Explication") }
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
internal fun PagePhoto(page: Cours, ecriture: Boolean, garder: (Marques) -> Unit) {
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

/** Qui doit expliquer le passage : Liluvine, un groupe de révision (mes classes) ou mes parents. */
@Composable
private fun FenetreExplication(page: Cours, matiere: String, classe: String, passage: String, garder: (Marques) -> Unit, fermer: () -> Unit) {
    val c = LocalContext.current
    val portee = rememberCoroutineScope()
    var reponse by remember { mutableStateOf("") }
    var occupe by remember { mutableStateOf(false) }
    var groupes by remember { mutableStateOf<List<Pair<String, String>>?>(null) }
    fun raison(e: Throwable) = if (e is IllegalStateException) e.message ?: "Impossible." else "Impossible : vérifiez la connexion Internet."
    fun faire(annonce: String, travail: () -> String) {
        occupe = true
        Avis.montrer(c, annonce, false)
        portee.launch {
            Avis.montrer(c, runCatching { withContext(Dispatchers.IO) { travail() } }.getOrElse { raison(it) }, true)
            occupe = false
        }
    }
    fun question() = "Peux-tu m'expliquer ce passage${if (matiere.isNotBlank()) " de $matiere" else ""} : « ${passage.take(900)} » ?"
    // Tout message à un proche porte l'identité de l'apprenant
    fun whatsapp(texte: String) = portee.launch {
        val qui = withContext(Dispatchers.IO) { Identite.apprenant(c) }
        runCatching { c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/?text=" + Uri.encode(Identite.messageParent(qui, texte))))) }
            .onFailure { Avis.montrer(c, "WhatsApp est introuvable sur ce téléphone.", true) }
    }
    AlertDialog(onDismissRequest = fermer, title = { Text("Demander Une Explication") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("« ${passage.take(300)} »", fontSize = 13.sp, color = Color.Gray)
                if (reponse.isNotEmpty()) {
                    Text("🐝 Liluvine", fontWeight = FontWeight.Bold)
                    Text(reponse)
                    OutlinedButton(onClick = {
                        val marques = Marques.lire(page.marques)
                        val debut = page.texte.indexOf(passage)
                        if (debut >= 0) {
                            val avec = marques.touche(debut, debut + passage.length)?.let { marques } ?: marques.surligner(debut, debut + passage.length, 0)
                            garder(avec.noter(avec.touche(debut, debut + passage.length)!!, reponse.take(1500)))
                            Avis.montrer(c, "✓ Explication gardée en note.", false)
                        }
                    }) { Icon(Icons.Filled.Save, null); Text(" Garder En Note") }
                } else {
                    Button(modifier = Modifier.fillMaxWidth(), enabled = !occupe, onClick = {
                        faire("Liluvine prépare l'explication…") {
                            reponse = Platinium.expliquer(c, matiere.ifBlank { "Cours" }, classe, page.texte, passage)
                            "✓ Explication reçue."
                        }
                    }) { Text("🐝 À Liluvine") }
                    Text("Le passage et la page sont envoyés à l'IA pour l'explication.", fontSize = 11.sp, color = Color.Gray)
                    OutlinedButton(modifier = Modifier.fillMaxWidth(), enabled = !occupe, onClick = {
                        faire("Lecture de vos groupes…") {
                            val l = Classes.appeler(c, "GET", "").getJSONArray("classes")
                            groupes = (0 until l.length()).map { l.getJSONObject(it).let { g -> g.getString("id") to g.getString("nom") } }
                            if (l.length() == 0) "Aucun groupe : créez-le ou rejoignez-le dans Plus → Mes Classes." else "Choisissez le groupe."
                        }
                    }) { Icon(Icons.Filled.Groups, null); Text(" À Mon Groupe De Révision") }
                    groupes?.forEach { (id, nom) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(nom, Modifier.weight(1f))
                            IconButton(enabled = !occupe, onClick = {
                                faire("Envoi au groupe…") {
                                    Classes.appeler(c, "POST", "/$id/elements", org.json.JSONObject().put("type", "message").put("titre", "Demande d'explication").put("contenu", question()))
                                    "✓ Question envoyée au groupe « $nom » : la réponse arrivera dans Mes Classes."
                                }
                            }) { Icon(Icons.Filled.Send, "Envoyer la question à $nom", tint = Marine) }
                            IconButton(enabled = !occupe, onClick = {
                                faire("Préparation de l'invitation…") {
                                    val code = Classes.appeler(c, "GET", "/$id").getString("code")
                                    portee.launch { whatsapp("Rejoins mon groupe de révision « $nom » dans Pollen-i avec le code $code (Plus → Mes Classes).") }
                                    "✓ Invitation prête dans WhatsApp."
                                }
                            }) { Icon(Icons.Filled.PersonAdd, "Inviter par WhatsApp dans $nom", tint = Marine) }
                        }
                    }
                    OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = { whatsapp(question()) }) { Icon(Icons.Filled.FamilyRestroom, null); Text(" À Mes Parents (WhatsApp)") }
                }
                if (occupe) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton(onClick = fermer) { Icon(Icons.Filled.Close, null); Text(" Fermer") } })
}
