package com.ouoba.polleni.portefeuille

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.ouoba.polleni.Coffre
import com.ouoba.polleni.Ocr
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * PHOTOS DES TICKETS : réduites puis gardées CHIFFRÉES (clé du Keystore Android) dans le dossier privé de l'application, hors de la galerie.
 * Le texte est lu par le service de lecture de Pollen-i (celui des pages de cours) : la photo part au serveur, elle n'y est pas gardée.
 */
object Pieces {
    private fun dossier(c: Context) = File(c.filesDir, "tickets").also { it.mkdirs() }

    suspend fun charger(c: Context, uri: Uri, maxPx: Int = 1600): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            c.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, limites) }
            var echantillon = 1
            while (maxOf(limites.outWidth, limites.outHeight) / echantillon > 2400) echantillon *= 2
            val options = BitmapFactory.Options().apply { inSampleSize = echantillon }
            val brut = c.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) } ?: return@withContext null
            val plusGrand = maxOf(brut.width, brut.height)
            if (plusGrand <= maxPx) brut else {
                val f = maxPx.toFloat() / plusGrand
                Bitmap.createScaledBitmap(brut, (brut.width * f).toInt(), (brut.height * f).toInt(), true)
            }
        } catch (e: Exception) { null }
    }

    private fun octets(image: Bitmap) = ByteArrayOutputStream().also { image.compress(Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray()

    suspend fun enregistrer(c: Context, image: Bitmap): String = withContext(Dispatchers.IO) {
        val nom = UUID.randomUUID().toString() + ".enc"
        File(dossier(c), nom).writeText(Coffre.chiffrer(Base64.encodeToString(octets(image), Base64.NO_WRAP)))
        nom
    }

    suspend fun lire(c: Context, nom: String?): Bitmap? = withContext(Dispatchers.IO) {
        if (nom.isNullOrBlank()) return@withContext null
        try {
            val clair = Coffre.dechiffrer(File(dossier(c), nom).readText()) ?: return@withContext null
            val o = Base64.decode(clair, Base64.NO_WRAP)
            BitmapFactory.decodeByteArray(o, 0, o.size)
        } catch (e: Exception) { null }
    }

    fun supprimer(c: Context, nom: String?) { if (!nom.isNullOrBlank()) File(dossier(c), nom).delete() }

    /** Texte lu sur l'image ; vide si la lecture est impossible (hors connexion, limite atteinte). */
    suspend fun lireTexte(c: Context, image: Bitmap): String = withContext(Dispatchers.IO) {
        val provisoire = File(c.cacheDir, "ocr_ticket.jpg")
        try { provisoire.writeBytes(octets(image)); Ocr.lire(c, provisoire) } catch (e: Exception) { "" } finally { provisoire.delete() }
    }
}
