package com.ouoba.polleni.ui

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.net.Uri
import android.widget.VideoView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.ouoba.polleni.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

// ===== Bannières de la régie publicitaire de SAWALI sur la page d'accueil =====
// L'application ne parle qu'au serveur Pollen-i, qui relaie : aucune donnée de l'apprenant n'est envoyée.
// Rien n'est affiché sans annonce ou sans Internet.

data class Annonce(val id: String, val image: String, val lien: String, val video: Boolean, val annonceur: String)

private const val TAILLE_MAXI = 6 * 1024 * 1024          // image refusée au-delà de 6 Mo

/** Lit la réponse du serveur ; seules les adresses https sont gardées. */
fun lireAnnonces(json: String): List<Annonce> = runCatching {
    val liste = JSONObject(json).getJSONArray("annonces")
    (0 until liste.length()).map { liste.getJSONObject(it) }
        .map { Annonce(it.getString("id"), it.getString("image"), it.optString("url"), it.optBoolean("video"), it.optString("annonceur")) }
        .filter { it.image.startsWith("https://") }
}.getOrDefault(emptyList())

/** Petit appel au serveur Pollen-i (lecture, ou « geste » : impression / clic). */
private fun demander(chemin: String, geste: Boolean = false): ByteArray? = runCatching {
    val c = URL(if (chemin.startsWith("https://")) chemin else BuildConfig.API_SUIVI + chemin).openConnection() as HttpURLConnection
    c.connectTimeout = 15_000
    c.readTimeout = 30_000
    if (geste) c.requestMethod = "POST"
    try {
        if (c.responseCode != 200 || c.contentLengthLong > TAILLE_MAXI) null else c.inputStream.use { it.readBytes() }
    } finally {
        c.disconnect()
    }
}.getOrNull()

/** Charge l'image en la réduisant à environ 1280 points de large (mémoire du téléphone). */
private fun charger(adresse: String): Bitmap? {
    val octets = demander(adresse) ?: return null
    val taille = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(octets, 0, octets.size, taille)
    var reduction = 1
    while (taille.outWidth / (reduction * 2) >= 1280) reduction *= 2
    return BitmapFactory.decodeByteArray(octets, 0, octets.size, BitmapFactory.Options().apply { inSampleSize = reduction })
}

/** Carrousel : change d'annonce toutes les 5 secondes, comme sur auRor. */
@Composable
fun BanniereAccueil() {
    val contexte = LocalContext.current
    val portee = rememberCoroutineScope()
    var annonces by remember { mutableStateOf<List<Annonce>>(emptyList()) }
    var rang by remember { mutableIntStateOf(0) }
    var son by remember { mutableStateOf(false) }                 // les vidéos démarrent sans le son
    LaunchedEffect(Unit) {
        annonces = withContext(Dispatchers.IO) { demander("/api/publicites")?.let { lireAnnonces(String(it)) } ?: emptyList() }
    }
    if (annonces.isEmpty()) return
    val a = annonces[rang.mod(annonces.size)]
    LaunchedEffect(a.id) { withContext(Dispatchers.IO) { demander("/api/publicites/${a.id}/impression", geste = true) } }
    // Son activé : on ne coupe pas la vidéo en cours
    LaunchedEffect(annonces.size, son) { while (annonces.size > 1 && !son) { delay(5_000); rang++ } }
    val courant = rang.mod(annonces.size)

    Column {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 6f).clip(RoundedCornerShape(12.dp)).background(Color(0xFFEFEFEF))
            .clickable {
                portee.launch {
                    withContext(Dispatchers.IO) { demander("/api/publicites/${a.id}/clic", geste = true) }
                    if (a.lien.startsWith("https://") || a.lien.startsWith("http://"))
                        runCatching { contexte.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(a.lien))) }
                }
            }) {
            key(a.id) {
                if (a.video) Video(a.image, son) else {
                    var image by remember { mutableStateOf<Bitmap?>(null) }
                    LaunchedEffect(Unit) { image = withContext(Dispatchers.IO) { charger(a.image) } }
                    image?.let { Image(it.asImageBitmap(), "Annonce ${a.annonceur}", Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                }
            }
            Text("ANNONCE" + if (a.annonceur.isBlank()) "" else " · ${a.annonceur}", fontSize = 10.sp, color = Color.White,
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp).background(Color(0x8C000000), RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 2.dp))
            if (a.video) IconButton(onClick = { son = !son }, modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).background(Color(0x8C000000), CircleShape)) {
                Icon(if (son) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff, if (son) "Couper le son de l'annonce" else "Activer le son de l'annonce", tint = Color.White)
            }
            if (annonces.size > 1) {
                IconButton(onClick = { rang-- }, modifier = Modifier.align(Alignment.CenterStart).background(Color(0x66000000), CircleShape)) {
                    Icon(Icons.Filled.ChevronLeft, "Annonce précédente", tint = Color.White) }
                IconButton(onClick = { rang++ }, modifier = Modifier.align(Alignment.CenterEnd).background(Color(0x66000000), CircleShape)) {
                    Icon(Icons.Filled.ChevronRight, "Annonce suivante", tint = Color.White) }
                Row(Modifier.align(Alignment.BottomCenter).padding(6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    annonces.indices.forEach { i ->
                        Box(Modifier.size(8.dp).background(if (i == courant) Color.White else Color(0x80FFFFFF), CircleShape).clickable { rang = i })
                    }
                }
            }
        }
    }
}

/** Vidéo en boucle, muette tant que l'on n'a pas touché le bouton du son. */
@Composable
private fun Video(adresse: String, son: Boolean) {
    var lecteur by remember { mutableStateOf<MediaPlayer?>(null) }
    AndroidView(modifier = Modifier.fillMaxSize(), factory = { contexte ->
        VideoView(contexte).apply {
            setVideoURI(Uri.parse(adresse))
            setOnPreparedListener { it.isLooping = true; it.setVolume(0f, 0f); lecteur = it; start() }
            setOnErrorListener { _, _, _ -> true }               // vidéo illisible : pas de message d'erreur
        }
    })
    LaunchedEffect(son, lecteur) { runCatching { val v = if (son) 1f else 0f; lecteur?.setVolume(v, v) } }
}
