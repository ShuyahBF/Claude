package com.ouoba.polleni.ui

import android.content.Context
import android.media.RingtoneManager
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.HeadsetMic
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.ouoba.polleni.MessageSupport
import com.ouoba.polleni.SupportSawali
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ===== Support SAWALI : pictogramme casque, fenêtre de discussion, réponses signalées (mêmes éléments que sur auRor) =====

/** L'état de la discussion, partagé par tous les écrans : la fenêtre reste ouverte quand on change d'onglet. */
class EtatSupport(val ouvertSurLeProfil: Boolean) {
    var actif by mutableStateOf(false)
    var ouvert by mutableStateOf(false)
    var reduit by mutableStateOf(false)
    var nonLus by mutableIntStateOf(0)
    var nouveau by mutableStateOf(false)          // réponse arrivée fenêtre déployée : elle clignote
    var requete by mutableStateOf("")
    var erreur by mutableStateOf("")
    var envoi by mutableStateOf(false)
    var messages by mutableStateOf(listOf<MessageSupport>())
    var dernier = ""                              // date du dernier message reçu

    /** Fermée : ouvre ; rabattue : déploie ; déployée : ferme. */
    fun basculer() {
        if (!ouvert) { ouvert = true; reduit = false } else if (reduit) reduit = false else ouvert = false
    }

    suspend fun lire(c: Context, nom: String) {
        val deploye = ouvert && !reduit
        val id = SupportSawali.identifiant(c)
        // Page verrouillée : seulement ce qui est arrivé après la dernière lecture faite avec le profil ouvert
        if (!ouvertSurLeProfil && dernier.isEmpty()) dernier = SupportSawali.masque(c)
        try {
            val fil = withContext(Dispatchers.IO) { SupportSawali.fil(id, nom, dernier, deploye) }
            if (deploye) {
                if (fil.messages.isNotEmpty()) {
                    if (dernier.isNotEmpty() && fil.messages.any { !it.deMoi }) { sonner(c); nouveau = true }
                    dernier = fil.messages.last().le
                    messages = (messages + fil.messages).distinctBy { it.id }
                }
                requete = fil.requete
                nonLus = 0
            } else {
                if (fil.nonLus > nonLus) sonner(c)
                nonLus = fil.nonLus
            }
            if (ouvertSurLeProfil && fil.messages.isNotEmpty()) SupportSawali.masquer(c, fil.messages.last().le)
            erreur = ""
        } catch (e: Exception) {
            if (deploye) erreur = (e as? IllegalStateException)?.message ?: "Support SAWALI injoignable : réessayez dans un instant."
        }
    }

    private fun sonner(c: Context) {
        runCatching { RingtoneManager.getRingtone(c, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))?.play() }
    }
}

val LocalSupport = staticCompositionLocalOf<EtatSupport?> { null }

/** Relit le fil : toutes les 5 s fenêtre ouverte, toutes les 60 s fermée ; rien quand l'application est en arrière-plan. */
@Composable
fun rememberSupport(ouvertSurLeProfil: Boolean, nomProfil: String): EtatSupport {
    val contexte = LocalContext.current
    val cycle = LocalLifecycleOwner.current
    val etat = remember(ouvertSurLeProfil) { EtatSupport(ouvertSurLeProfil) }
    LaunchedEffect(etat) { etat.actif = withContext(Dispatchers.IO) { SupportSawali.actif() } }
    LaunchedEffect(etat, etat.actif, etat.ouvert, etat.reduit) {
        if (etat.actif) cycle.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                etat.lire(contexte, nomProfil.ifBlank { SupportSawali.nom(contexte) })
                delay(if (etat.ouvert) 5_000L else 60_000L)
            }
        }
    }
    LaunchedEffect(etat.nouveau) { if (etat.nouveau) { delay(15_000); etat.nouveau = false } }
    return etat
}

/** Cadre de la fenêtre : marine au repos ; à l'arrivée d'un message, un mince filet rouge clignote (le fond reste blanc). */
@Composable
private fun filet(clignote: Boolean): BorderStroke {
    if (!clignote) return BorderStroke(1.dp, Marine)
    val rouge by rememberInfiniteTransition(label = "filet").animateColor(Color(0xFFDC2626), Color(0x22DC2626),
        infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "rouge")
    return BorderStroke(2.dp, rouge)
}

@Composable
private fun clignotement(actif: Boolean): Modifier {
    if (!actif) return Modifier
    val alpha by rememberInfiniteTransition(label = "support").animateFloat(1f, 0.35f, infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "alpha")
    return Modifier.alpha(alpha)
}

/** Le casque, avec la pastille des réponses non lues. Absent tant que le support n'est pas configuré. */
@Composable
fun BoutonSupport(teinte: Color = Marine, modifier: Modifier = Modifier) {
    val support = LocalSupport.current ?: return
    if (!support.actif) return
    Box(modifier.then(clignotement(support.nonLus > 0))) {
        IconButton(onClick = { support.basculer() }) { Icon(Icons.Filled.HeadsetMic, "Assistance — écrire au support SAWALI", tint = teinte) }
        if (support.nonLus > 0) Text("${support.nonLus}", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.TopEnd).background(Color(0xFFC62828), RoundedCornerShape(50)).padding(horizontal = 5.dp))
    }
}

/** La fenêtre, étroite et posée en bas à droite : l'écran derrière reste utilisable. */
@Composable
fun BoxScope.FenetreSupport(nomProfil: String, numeroProfil: String) {
    val support = LocalSupport.current ?: return
    if (!support.actif || !support.ouvert) return
    if (support.reduit) {
        Surface(
            onClick = { support.reduit = false }, shape = RoundedCornerShape(50), shadowElevation = 8.dp, color = Color.White,
            border = filet(support.nonLus > 0),
            modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 8.dp, bottom = 76.dp),
        ) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.HeadsetMic, null, tint = Marine)
                Text("  Support SAWALI" + if (support.nonLus > 0) " (${support.nonLus})" else "", color = Color.Black, fontWeight = FontWeight.Bold)
                Icon(Icons.Filled.KeyboardArrowUp, "Déployer la fenêtre du support", tint = Color.Gray)
            }
        }
        return
    }
    val contexte = LocalContext.current
    val portee = rememberCoroutineScope()
    var texte by remember { mutableStateOf("") }
    var nom by remember { mutableStateOf(nomProfil.ifBlank { SupportSawali.nom(contexte) }) }
    var pays by remember { mutableStateOf(PAYS.first()) }
    var numero by remember { mutableStateOf(numeroProfil.ifBlank { SupportSawali.contact(contexte) }) }
    val liste = rememberLazyListState()
    LaunchedEffect(support.messages.size) { if (support.messages.isNotEmpty()) liste.scrollToItem(support.messages.size - 1) }

    fun envoyer() {
        val t = texte.trim()
        if (t.isEmpty() || support.envoi) return
        val chiffres = numero.filter { it.isDigit() }
        val complet = when {
            chiffres.isEmpty() -> ""
            numero.startsWith("+") -> "+$chiffres"
            numero.startsWith("00") -> numero.filter { it.isDigit() || it == '+' }
            pays.indicatif.isEmpty() || (chiffres.startsWith(pays.indicatif) && chiffres.length > 9) -> "+$chiffres"
            else -> "+${pays.indicatif}$chiffres"
        }
        support.envoi = true
        portee.launch {
            try {
                SupportSawali.retenir(contexte, nom, numero)
                val id = SupportSawali.identifiant(contexte)
                withContext(Dispatchers.IO) { SupportSawali.envoyer(id, nom, complet, support.ouvertSurLeProfil, t) }
                texte = ""
                support.lire(contexte, nom)
            } catch (e: Exception) {
                support.erreur = (e as? IllegalStateException)?.message ?: "Envoi impossible : votre message est conservé, réessayez."
            }
            support.envoi = false
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp), shadowElevation = 12.dp, color = Color.White, border = filet(support.nouveau),
        modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().imePadding().padding(8.dp)
            .widthIn(max = 288.dp).heightIn(max = 460.dp).fillMaxHeight(0.7f)
            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false); support.nouveau = false } },
    ) {
        Column {
            Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Support SAWALI", fontWeight = FontWeight.Bold, color = Color.Black)
                    Text(support.requete.ifEmpty { "Posez votre question, nous vous répondons ici." }, fontSize = 11.sp, color = Color.Gray,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = { support.reduit = true }) { Icon(Icons.Filled.KeyboardArrowDown, "Rabattre la fenêtre") }
                IconButton(onClick = { support.ouvert = false }) { Icon(Icons.Filled.Close, "Fermer la fenêtre du support") }
            }
            HorizontalDivider()
            LazyColumn(Modifier.weight(1f).fillMaxWidth().background(Color(0xFFFBF8F1)), state = liste,
                contentPadding = PaddingValues(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (support.messages.isEmpty()) item { Text("Aucun message pour l'instant.", fontStyle = FontStyle.Italic, fontSize = 13.sp, color = Color.Gray) }
                items(support.messages, key = { it.id }) { Bulle(it) }
            }
            if (support.erreur.isNotEmpty()) Text(support.erreur, color = Color(0xFFB91C1C), fontSize = 12.sp,
                modifier = Modifier.fillMaxWidth().background(Color(0xFFFEF2F2)).padding(horizontal = 12.dp, vertical = 4.dp))
            Column(Modifier.padding(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                // Profil ouvert : nom et numéro du profil, grisés. Sinon : saisie (numéro obligatoire)
                Saisie(nom, { nom = it.take(80) }, "Votre nom", actif = nomProfil.isBlank())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (numeroProfil.isBlank()) ChoixPays(pays) { pays = it }
                    Saisie(numero, { numero = it.take(30) }, "70 00 00 00", actif = numeroProfil.isBlank(), clavier = KeyboardType.Phone,
                        modifier = Modifier.weight(1f))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Saisie(texte, { texte = it.take(2000) }, "Votre message…", lignes = 2, modifier = Modifier.weight(1f))
                    FilledIconButton(onClick = { envoyer() }, enabled = !support.envoi && texte.isNotBlank()) { Icon(Icons.Filled.Send, "Envoyer") }
                }
                if (support.envoi) Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                    Text("  Patientez…", fontSize = 12.sp, color = Color.Black)
                }
            }
        }
    }
}

@Composable
private fun Saisie(valeur: String, changer: (String) -> Unit, indication: String, modifier: Modifier = Modifier.fillMaxWidth(),
                   actif: Boolean = true, lignes: Int = 1, clavier: KeyboardType = KeyboardType.Text) {
    OutlinedTextField(valeur, changer, modifier, enabled = actif, maxLines = lignes, singleLine = lignes == 1,
        placeholder = { Text(indication, fontSize = 13.sp) }, textStyle = LocalTextStyle.current.copy(fontSize = 13.sp),
        keyboardOptions = KeyboardOptions(keyboardType = clavier))
}

private data class Pays(val drapeau: String, val indicatif: String)

private val PAYS = listOf(Pays("🇧🇫", "226"), Pays("🇨🇮", "225"), Pays("🇲🇱", "223"), Pays("🇳🇪", "227"), Pays("🇹🇬", "228"), Pays("🇧🇯", "229"),
    Pays("🇸🇳", "221"), Pays("🇬🇭", "233"), Pays("🇫🇷", "33"), Pays("🌍", ""))

@Composable
private fun ChoixPays(choisi: Pays, choisir: (Pays) -> Unit) {
    var ouvert by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { ouvert = true }, contentPadding = PaddingValues(horizontal = 6.dp)) {
            Text(choisi.drapeau + if (choisi.indicatif.isEmpty()) "" else " +${choisi.indicatif}", fontSize = 13.sp)
        }
        DropdownMenu(ouvert, { ouvert = false }) {
            PAYS.forEach { p ->
                DropdownMenuItem(text = { Text(p.drapeau + if (p.indicatif.isEmpty()) " Autre pays (écrire +…)" else " +${p.indicatif}") },
                    onClick = { choisir(p); ouvert = false })
            }
        }
    }
}

private fun heure(iso: String) = runCatching {
    OffsetDateTime.parse(iso).atZoneSameInstant(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm"))
}.getOrDefault("")

@Composable
private fun Bulle(m: MessageSupport) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (m.deMoi) Arrangement.End else Arrangement.Start) {
        val fond = if (m.systeme) Color(0xFFFFFBEB) else if (m.deMoi) Marine else Color.White
        val encre = if (m.deMoi && !m.systeme) Color.White else Color.Black
        Column(Modifier.widthIn(max = 220.dp).background(fond, RoundedCornerShape(14.dp)).padding(horizontal = 10.dp, vertical = 6.dp)) {
            if (!m.deMoi && !m.systeme) Text(m.auteur, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
            if (m.texte.isNotEmpty()) Text(m.texte, fontSize = 13.sp, color = encre)
            Text(heure(m.le), fontSize = 10.sp, color = encre.copy(alpha = 0.6f), modifier = Modifier.align(Alignment.End))
        }
    }
}
