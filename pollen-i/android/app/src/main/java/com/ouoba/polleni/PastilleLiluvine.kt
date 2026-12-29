package com.ouoba.polleni

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

// ===== La pastille de Liluvine : logo de SAWALI SMART SYSTEMS fusionné avec l'avatar de Liluvine =====
// L'image est préparée par SAWALI (lot 663) et servie à toutes les applications : Pollen-i ne garde aucune copie dans son programme.
// En résumé (pour un développeur WinDev) :
//   - à l'ouverture de l'application, on télécharge la pastille si la copie du téléphone a plus de 24 heures ;
//   - chaque alerte de Liluvine l'affiche comme GRANDE image de la notification ;
//   - sans copie (jamais eu Internet) : l'alerte s'affiche comme avant, sans grande image. Rien n'est bloqué.
object PastilleLiluvine {
    /** Adresse publique de la pastille chez SAWALI (192 pixels : la taille d'une grande icône de notification). */
    const val ADRESSE = "https://api.sawalismartsystems.com/api/liluvine/pastille.png?taille=192"
    const val DUREE_MS = 24 * 3600 * 1000L          // la copie du téléphone est relue une fois par jour
    const val POIDS_MAXI = 512 * 1024               // une réponse plus lourde n'est pas une pastille : refusée

    /** Remplacé par les tests : rend les octets de l'image, ou null si le téléchargement échoue. */
    var transport: () -> ByteArray? = ::surLeReseau

    private fun fichier(contexte: Context) = File(contexte.filesDir, "pastille_liluvine.png")

    /** Faut-il retélécharger ? Oui s'il n'y a pas de copie, si elle a plus de 24 h, ou si l'horloge a reculé. Calcul pur, testé. */
    fun aRafraichir(dateCopieMs: Long, maintenantMs: Long): Boolean =
        dateCopieMs <= 0 || maintenantMs < dateCopieMs || maintenantMs - dateCopieMs >= DUREE_MS

    /** Les octets reçus sont-ils une vraie image PNG de taille raisonnable ? (On ne garde jamais autre chose.) */
    fun estUnePastille(octets: ByteArray?): Boolean =
        octets != null && octets.size in 100..POIDS_MAXI &&
            octets[0] == 0x89.toByte() && octets[1] == 'P'.code.toByte() && octets[2] == 'N'.code.toByte() && octets[3] == 'G'.code.toByte()

    private fun surLeReseau(): ByteArray? {
        val liaison = URL(ADRESSE).openConnection() as HttpURLConnection
        return try {
            liaison.connectTimeout = 8_000
            liaison.readTimeout = 8_000
            if (liaison.responseCode != 200) null
            else liaison.inputStream.use { flux ->
                // Lecture bornée : on s'arrête dès que le poids maximum est dépassé
                val tampon = java.io.ByteArrayOutputStream()
                val bloc = ByteArray(8192)
                while (true) {
                    val n = flux.read(bloc)
                    if (n < 0) break
                    tampon.write(bloc, 0, n)
                    if (tampon.size() > POIDS_MAXI) return null
                }
                tampon.toByteArray()
            }
        } catch (e: Exception) {
            null                                     // pas d'Internet : on garde la copie que l'on a
        } finally {
            liaison.disconnect()
        }
    }

    /** À appeler HORS du fil de l'écran. Télécharge la pastille si la copie est absente ou trop ancienne. Rend vrai si elle a été renouvelée.
     *  Un échec ne supprime jamais la copie existante. */
    fun rafraichir(contexte: Context, maintenantMs: Long = System.currentTimeMillis()): Boolean {
        val copie = fichier(contexte)
        if (!aRafraichir(if (copie.exists()) copie.lastModified() else 0, maintenantMs)) return false
        val octets = runCatching { transport() }.getOrNull()
        if (!estUnePastille(octets)) return false
        // Écriture dans un fichier provisoire puis remplacement : jamais de fichier à moitié écrit
        val provisoire = File(contexte.filesDir, "pastille_liluvine.tmp")
        provisoire.writeBytes(octets!!)
        if (!provisoire.renameTo(copie)) { copie.delete(); provisoire.renameTo(copie) }
        copie.setLastModified(maintenantMs)
        return true
    }

    /** L'image à poser sur une notification, ou null s'il n'y a pas (encore) de copie lisible sur le téléphone. */
    fun image(contexte: Context): Bitmap? {
        val copie = fichier(contexte)
        if (!copie.exists()) return null
        return runCatching { BitmapFactory.decodeFile(copie.path) }.getOrNull()
    }
}
