package com.ouoba.polleni.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ouoba.polleni.BuildConfig
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject

// ===== Bas de la page d'ouverture, comme sur auRor : IP, état du serveur, version déployée, contact =====

enum class EtatServeur(val libelle: String, val couleur: Color) {
    VERIFICATION("Vérification du serveur…", Color(0xFF9CA3AF)), ACTIF("Serveur actif", Color(0xFF22C55E)),
    LENT("Réseau lent", Color(0xFFF59E0B)), INJOIGNABLE("Serveur injoignable", Color(0xFFEF4444))
}

/** Interroge le serveur et mesure le temps de réponse (au-delà de 2 secondes : réseau lent). */
private fun verifierServeur(): Pair<EtatServeur, String> {
    val debut = SystemClock.elapsedRealtime()
    return try {
        val c = URL("${BuildConfig.API_SUIVI}/api/sante").openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 10_000
        try {
            if (c.responseCode != 200) EtatServeur.INJOIGNABLE to "" else {
                val ip = JSONObject(c.inputStream.use { String(it.readBytes()) }).optString("ip")
                (if (SystemClock.elapsedRealtime() - debut > 2_000) EtatServeur.LENT else EtatServeur.ACTIF) to ip
            }
        } finally {
            c.disconnect()
        }
    } catch (e: SocketTimeoutException) {
        EtatServeur.LENT to ""                          // pas de réponse en 10 s : pas une panne prouvée
    } catch (e: Exception) {
        EtatServeur.INJOIGNABLE to ""
    }
}

private fun ouvrir(c: Context, adresse: String) = runCatching { c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(adresse))) }

@Composable
fun PiedAccueil() {
    val contexte = LocalContext.current
    var etat by remember { mutableStateOf(EtatServeur.VERIFICATION) }
    var ip by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        while (true) {
            val (e, adresse) = withContext(Dispatchers.IO) { verifierServeur() }
            etat = e
            if (adresse.isNotEmpty()) ip = adresse
            delay(30_000)
        }
    }
    Column(Modifier.fillMaxWidth()) {
        HorizontalDivider()
        Spacer(Modifier.height(8.dp))
        if (ip.isNotEmpty()) Text("IP : $ip", fontSize = 10.sp, color = Color.Gray)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).background(etat.couleur, CircleShape))
            Spacer(Modifier.width(8.dp))
            Text(etat.libelle, fontSize = 12.sp, color = Color.Gray)
        }
        Text("Version ${BuildConfig.VERSION_NAME} · déployée le ${BuildConfig.DEPLOYE_LE}", fontSize = 12.sp, color = Color.Gray)
        Row {
            TextButton(onClick = { ouvrir(contexte, "mailto:contact@sawalismartsystems.com") }) { Icon(Icons.Filled.Email, null); Text(" Nous Écrire") }
            TextButton(onClick = { ouvrir(contexte, "tel:+22625658165") }) { Icon(Icons.Filled.Phone, null); Text(" +226 25 65 81 65") }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { ouvrir(contexte, "https://sawalismartsystems.com") }, modifier = Modifier.weight(1f)) {
                Text("Powered by Sawali Smart Systems", fontSize = 12.sp)
            }
            BoutonSupport()                             // en bas à droite, comme sur auRor
        }
    }
}
