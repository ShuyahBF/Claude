package com.ouoba.polleni

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import java.io.File

// ===== Les fichiers des pages de cours : dossier privé de l'application =====

fun dossierCours(contexte: Context): File = File(contexte.filesDir, "cours").apply { mkdirs() }

/** L'image de cette page est-elle sur ce téléphone ? (dans l'espace d'un enfant, seules les illustrations créées ici le sont) */
fun imagePresente(contexte: Context, nom: String): Boolean = nom.isNotBlank() && File(dossierCours(contexte), nom).isFile

fun nouveauNom(): String = "page-${System.currentTimeMillis()}-${(0..9999).random()}.jpg"

/** La page réduite et remise droite avant envoi (une photo d'appareil pèse trop lourd pour les données mobiles). */
fun photoAEnvoyer(fichier: File): ByteArray {
    val image = lireImage(fichier, 1200) ?: return fichier.readBytes()
    return java.io.ByteArrayOutputStream().also { image.compress(Bitmap.CompressFormat.JPEG, 80, it) }.toByteArray()
}

// ----- Photos de la sauvegarde en ligne : taille selon la formule (1.42.0) -----
const val PHOTO_STANDARD = 2_000_000          // octets (environ 2 Mo)
const val PHOTO_GRANDE = 5_900_000            // PLATINIUM et comptes LIBRE (environ 6 Mo)

fun limitePhoto(niveau: String): Int = if (niveau == "platinium" || niveau == "libre") PHOTO_GRANDE else PHOTO_STANDARD

/** La photo telle quelle si elle tient dans la limite ; sinon une copie réduite (le fichier du téléphone n'est pas touché). */
fun photoPourSauvegarde(fichier: File, limite: Int): ByteArray {
    if (fichier.length() <= limite) return fichier.readBytes()
    var image = lireImage(fichier, 1600) ?: return fichier.readBytes()
    var qualite = 85
    while (true) {
        val sortie = java.io.ByteArrayOutputStream().also { image.compress(Bitmap.CompressFormat.JPEG, qualite, it) }
        if (sortie.size() <= limite || image.width <= 600) return sortie.toByteArray()
        if (qualite > 60) qualite -= 12                                    // d'abord la qualité, ensuite la taille
        else image = Bitmap.createScaledBitmap(image, image.width * 4 / 5, image.height * 4 / 5, true)
    }
}

/** Adresse prêtée à l'appareil photo pour qu'il enregistre la page dans notre dossier. */
fun adressePhoto(contexte: Context, nom: String): Uri =
    FileProvider.getUriForFile(contexte, "com.ouoba.polleni.fichiers", File(dossierCours(contexte), nom))

/** Copie une image de la galerie dans notre dossier ; rend le nom du fichier, ou null si elle est illisible. */
fun importer(contexte: Context, source: Uri): String? = try {
    val nom = nouveauNom()
    contexte.contentResolver.openInputStream(source)!!.use { entree -> File(dossierCours(contexte), nom).outputStream().use { entree.copyTo(it) } }
    nom
} catch (e: Exception) {
    null
}

/** Lit une image réduite (pour ne pas saturer la mémoire) et remise dans le bon sens. */
fun lireImage(fichier: File, largeurVoulue: Int): Bitmap? {
    if (!fichier.isFile) return null          // page reçue d'une classe : du texte, sans photo
    val mesure = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(fichier.path, mesure)
    if (mesure.outWidth <= 0) return null
    var reduction = 1
    while (minOf(mesure.outWidth, mesure.outHeight) / (reduction * 2) >= largeurVoulue) reduction *= 2
    val image = BitmapFactory.decodeFile(fichier.path, BitmapFactory.Options().apply { inSampleSize = reduction }) ?: return null
    val degres = ExifInterface(fichier.path).rotationDegrees
    return if (degres == 0) image
    else Bitmap.createBitmap(image, 0, 0, image.width, image.height, Matrix().apply { postRotate(degres.toFloat()) }, true)
}
