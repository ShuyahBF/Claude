package com.ouoba.polleni

import android.content.Context
import android.graphics.Bitmap
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

// ===== Lecture du texte d'une page de cours par l'IA (la photo part au serveur, elle n'y est pas gardée) =====
object Ocr {
    /** Identifiant tiré au hasard, sert seulement à compter les pages du mois. */
    private fun appareil(c: Context): String = c.getSharedPreferences("ocr", Context.MODE_PRIVATE).run {
        getString("appareil", null) ?: UUID.randomUUID().toString().replace("-", "").also { edit().putString("appareil", it).apply() }
    }

    /** Photo réduite (grand côté 1800 points au plus) en JPEG base64, assez nette pour une écriture manuscrite. */
    private fun preparer(fichier: File): String {
        val image = lireImage(fichier, 1100) ?: error("Photo illisible")
        val facteur = 1800f / maxOf(image.width, image.height)
        val reduite = if (facteur < 1f) Bitmap.createScaledBitmap(image, (image.width * facteur).toInt(), (image.height * facteur).toInt(), true) else image
        val sortie = ByteArrayOutputStream()
        reduite.compress(Bitmap.CompressFormat.JPEG, 80, sortie)
        return Base64.encodeToString(sortie.toByteArray(), Base64.NO_WRAP)
    }

    /** Rend le texte lu (vide si la page n'en contient pas) ; l'erreur porte un message à afficher. */
    suspend fun lire(c: Context, fichier: File): String = withContext(Dispatchers.IO) {
        val corps = JSONObject().put("appareil", appareil(c)).put("image", preparer(fichier)).toString().toByteArray()
        val liaison = URL("${BuildConfig.API_SUIVI}/api/ocr").openConnection() as HttpURLConnection
        try {
            liaison.requestMethod = "POST"
            liaison.connectTimeout = 60_000
            liaison.readTimeout = 120_000
            liaison.doOutput = true
            liaison.setRequestProperty("Content-Type", "application/json")
            liaison.outputStream.use { it.write(corps) }
            val code = liaison.responseCode
            val reponse = (if (code < 400) liaison.inputStream else liaison.errorStream)?.use { String(it.readBytes()) } ?: ""
            val json = runCatching { JSONObject(reponse) }.getOrNull() ?: JSONObject()
            check(code == 200) { (json.opt("detail") as? String) ?: "Lecture impossible ($code)." }
            json.getString("texte")
        } finally {
            liaison.disconnect()
        }
    }
}
