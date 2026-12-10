package com.ouoba.vigie

import android.graphics.ImageFormat
import android.graphics.Rect
import android.graphics.YuvImage
import android.os.SystemClock
import androidx.camera.core.ImageProxy
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * ENVOYEUR D'IMAGES : transforme chaque image de la caméra en JPEG et l'envoie à la passerelle Vigie.
 * Utilisé par le service d'envoi (EnvoiCameraService), une instance par session d'envoi.
 *
 * Contrat réseau (inchangé) : PUT {adresse}/api/telephone/{id}/image, corps = le JPEG,
 * en-têtes « X-Cle-Vigie » (la clé du code de liaison) et « X-Rotation » (rotation à appliquer à l'image, en degrés).
 *
 * Fonctionnement (pour un développeur WinDev) :
 *  - CameraX appelle `analyser` pour CHAQUE image, sur un fil d'analyse (jamais sur le fil de l'écran) ;
 *  - `analyser` ne garde qu'environ 4 images par seconde, et seulement si l'envoi précédent est terminé : les autres sont jetées
 *    (jamais de file d'attente, sinon la mémoire gonflerait) ;
 *  - l'image gardée est convertie en JPEG puis confiée à UN SEUL fil d'envoi, qui la poste ;
 *  - le résultat de chaque envoi met à jour les compteurs ; une erreur DÉFINITIVE (401, 404, 413) est signalée par `surErreurDefinitive`.
 *
 * @param urlEnvoi            adresse complète du dépôt d'images (adresse de la passerelle + /api/telephone/<id>/image)
 * @param cleLiaison          clé secrète du code de liaison (partie après le point)
 * @param surErreurDefinitive appelée UNE fois, depuis le fil d'envoi, quand la passerelle refuse définitivement (le service doit alors tout arrêter)
 */
class EnvoyeurImages(
    private val urlEnvoi: String,
    private val cleLiaison: String,
    private val surErreurDefinitive: (ResultatEnvoi) -> Unit,
) {
    /** Résultat possible d'un envoi d'image (selon le code de réponse de la passerelle). */
    enum class ResultatEnvoi { OK, CODE_REFUSE, CAMERA_SUPPRIMEE, IMAGE_TROP_GRANDE, TROP_DE_TENTATIVES, INJOIGNABLE }

    // Vrai tant que l'envoyeur travaille ; faux après `arreter` (les images suivantes sont alors ignorées)
    private val actif = AtomicBoolean(true)

    // UN SEUL fil pour l'envoi réseau : créé une fois, libéré dans `arreter` (aucun fil n'est créé par image)
    private val filEnvoi: ExecutorService = Executors.newSingleThreadExecutor()

    // Vrai pendant qu'une image est en cours d'envoi : on n'en prépare pas une autre
    private val envoiEnCours = AtomicBoolean(false)

    // Heure (horloge du système, en ms) avant laquelle on ne prend pas d'image : régulation à ~4 images/s, ou pause de 2 s après un échec
    @Volatile
    private var prochaineImageApres = 0L

    // Connexion en cours (pour la couper tout de suite à l'arrêt)
    @Volatile
    private var connexionCourante: HttpURLConnection? = null

    /** Nombre d'images acceptées par la passerelle depuis le démarrage. */
    val envoyees = AtomicInteger(0)

    /** Résultat du DERNIER envoi (null tant qu'aucun envoi n'a abouti ou échoué). Lu par le service pour décrire l'état. */
    @Volatile
    var dernierResultat: ResultatEnvoi? = null
        private set

    /**
     * Appelée par CameraX pour CHAQUE image, sur le fil d'analyse.
     * On garde l'image seulement si l'envoyeur est actif, si l'heure de la prochaine image est passée (≈ 4 images/s)
     * et si l'envoi précédent est terminé. L'image CameraX est TOUJOURS fermée (bloc finally) : sinon CameraX n'en livrerait plus aucune.
     */
    fun analyser(image: ImageProxy) {
        try {
            if (!actif.get()) return
            val maintenant = SystemClock.elapsedRealtime()
            if (maintenant < prochaineImageApres) return
            // compareAndSet : « passe de faux à vrai » en une seule opération (un seul gagnant) ; faux = un envoi est encore en cours
            if (!envoiEnCours.compareAndSet(false, true)) return
            val rotation = image.imageInfo.rotationDegrees
            val jpeg: ByteArray
            try {
                jpeg = versJpeg(image)
            } catch (e: Throwable) {
                // Conversion impossible (format inattendu, mémoire) : on libère le verrou et on passe à l'image suivante
                envoiEnCours.set(false)
                return
            }
            prochaineImageApres = maintenant + INTERVALLE_IMAGES_MS
            // Confier l'envoi au fil d'envoi. Le verrou est rendu dans « envoyer ».
            try {
                filEnvoi.execute { envoyer(jpeg, rotation) }
            } catch (e: Exception) {
                // Fil d'envoi déjà arrêté
                envoiEnCours.set(false)
            }
        } finally {
            image.close()
        }
    }

    /** Arrête tout : plus aucune image n'est prise, la connexion en cours est coupée, le fil d'envoi est libéré. Peut être appelée plusieurs fois. */
    fun arreter() {
        actif.set(false)
        try { connexionCourante?.disconnect() } catch (e: Exception) { /* sans importance */ }
        filEnvoi.shutdownNow()
    }

    /** Envoie UNE image à la passerelle (sur le fil d'envoi) et traite la réponse. */
    private fun envoyer(jpeg: ByteArray, rotation: Int) {
        val resultat = try {
            posterImage(jpeg, rotation)
        } catch (e: Exception) {
            ResultatEnvoi.INJOIGNABLE
        }
        envoiEnCours.set(false)
        // Résultat d'un envoi arrêté entre-temps : ignoré
        if (!actif.get()) return
        dernierResultat = resultat
        when (resultat) {
            ResultatEnvoi.OK -> envoyees.incrementAndGet()
            // Erreurs qui peuvent passer : pause de 2 s avant la nouvelle tentative
            ResultatEnvoi.INJOIGNABLE, ResultatEnvoi.TROP_DE_TENTATIVES ->
                prochaineImageApres = SystemClock.elapsedRealtime() + PAUSE_APRES_ECHEC_MS
            // Erreurs définitives : on prévient le service (une seule fois : `actif` passe à faux)
            ResultatEnvoi.CODE_REFUSE, ResultatEnvoi.CAMERA_SUPPRIMEE, ResultatEnvoi.IMAGE_TROP_GRANDE ->
                if (actif.getAndSet(false)) surErreurDefinitive(resultat)
        }
    }

    /**
     * Fait la requête réseau : PUT {adresse}/api/telephone/{id}/image, avec la clé et la rotation en en-têtes
     * et le JPEG en corps. Délais de 5 s. Le code de réponse HTTP donne le résultat (voir ResultatEnvoi).
     */
    private fun posterImage(jpeg: ByteArray, rotation: Int): ResultatEnvoi {
        val connexion = URL(urlEnvoi).openConnection() as HttpURLConnection
        connexionCourante = connexion
        try {
            connexion.requestMethod = "PUT"
            connexion.connectTimeout = DELAI_RESEAU_MS
            connexion.readTimeout = DELAI_RESEAU_MS
            connexion.doOutput = true
            connexion.useCaches = false
            connexion.setRequestProperty("X-Cle-Vigie", cleLiaison)
            connexion.setRequestProperty("X-Rotation", rotation.toString())
            connexion.setRequestProperty("Content-Type", "image/jpeg")
            // Longueur annoncée d'avance : l'image part telle quelle, sans copie intermédiaire
            connexion.setFixedLengthStreamingMode(jpeg.size)
            connexion.outputStream.use { it.write(jpeg) }
            val code = connexion.responseCode
            // Lire (et jeter) la réponse pour que la connexion soit proprement terminée
            try {
                (if (code in 200..299) connexion.inputStream else connexion.errorStream)?.use { it.readBytes() }
            } catch (e: Exception) { /* sans importance */ }
            return when (code) {
                200 -> ResultatEnvoi.OK
                401 -> ResultatEnvoi.CODE_REFUSE
                404 -> ResultatEnvoi.CAMERA_SUPPRIMEE
                413 -> ResultatEnvoi.IMAGE_TROP_GRANDE
                429 -> ResultatEnvoi.TROP_DE_TENTATIVES
                else -> ResultatEnvoi.INJOIGNABLE
            }
        } finally {
            connexionCourante = null
            connexion.disconnect()
        }
    }

    // ============================== CONVERSION DE L'IMAGE ==============================

    /**
     * Transforme une image de la caméra (format YUV : 3 « plans » Y, U, V) en JPEG de qualité 70.
     * Étapes : on reconstruit un tableau « NV21 » (Y puis V et U entrelacés, le format que sait compresser Android),
     * puis YuvImage.compressToJpeg fait le JPEG. La rotation n'est PAS appliquée ici : la passerelle la fait (en-tête X-Rotation).
     */
    private fun versJpeg(image: ImageProxy): ByteArray {
        val nv21 = versNv21(image)
        val sortie = ByteArrayOutputStream(nv21.size / 4)
        YuvImage(nv21, ImageFormat.NV21, image.width, image.height, null)
            .compressToJpeg(Rect(0, 0, image.width, image.height), QUALITE_JPEG, sortie)
        return sortie.toByteArray()
    }

    /**
     * Lit les 3 plans YUV de l'image et les range en NV21.
     *  - plan Y (luminosité) : une ligne = « rowStride » octets en mémoire, dont seuls « largeur » sont utiles ;
     *  - plans U et V (couleur) : une valeur pour 2x2 pixels ; « pixelStride » = écart entre deux valeurs voisines
     *    (1 ou 2 selon le téléphone), « rowStride » = écart entre deux lignes. On lit donc valeur par valeur.
     * NV21 attend V puis U, en alternance, après tout le plan Y.
     */
    private fun versNv21(image: ImageProxy): ByteArray {
        val largeur = image.width
        val hauteur = image.height
        val sortie = ByteArray(largeur * hauteur * 3 / 2)

        // --- Plan Y ---
        val planY = image.planes[0]
        val tamponY = planY.buffer
        val pasLigneY = planY.rowStride
        var position = 0
        for (ligne in 0 until hauteur) {
            tamponY.position(ligne * pasLigneY)
            tamponY.get(sortie, position, largeur)
            position += largeur
        }

        // --- Plans V puis U entrelacés ---
        val planU = image.planes[1]
        val planV = image.planes[2]
        val tamponU = planU.buffer
        val tamponV = planV.buffer
        val pasLigneC = planU.rowStride
        val pasPixelC = planU.pixelStride
        val pasLigneV = planV.rowStride
        val pasPixelV = planV.pixelStride
        for (ligne in 0 until hauteur / 2) {
            for (colonne in 0 until largeur / 2) {
                sortie[position++] = tamponV.get(ligne * pasLigneV + colonne * pasPixelV)
                sortie[position++] = tamponU.get(ligne * pasLigneC + colonne * pasPixelC)
            }
        }
        return sortie
    }

    private companion object {
        // Une image au plus toutes les 250 ms, soit 4 images par seconde
        const val INTERVALLE_IMAGES_MS = 250L

        // Après un échec réseau : 2 secondes d'attente avant la nouvelle tentative
        const val PAUSE_APRES_ECHEC_MS = 2000L

        // Délai de connexion et de lecture : 5 secondes
        const val DELAI_RESEAU_MS = 5000

        // Qualité du JPEG (0 à 100)
        const val QUALITE_JPEG = 70
    }
}
