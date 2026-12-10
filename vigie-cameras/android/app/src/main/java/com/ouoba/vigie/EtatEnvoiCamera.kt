package com.ouoba.vigie

import android.os.Handler
import android.os.Looper

/**
 * ÉTAT PARTAGÉ de l'envoi de la caméra : ce que le SERVICE d'envoi (EnvoiCameraService) annonce, et que l'ÉCRAN (CameraActivity) affiche.
 *
 * Pour un développeur WinDev : c'est une « variable globale » de l'application avec un système d'abonnement. Le service y écrit l'état
 * (chaque seconde) ; l'écran s'abonne quand il est visible et se redessine à chaque changement. Comme l'état vit dans la mémoire de
 * l'application, il suit l'envoi même si l'écran est fermé puis rouvert pendant que le service tourne.
 *
 * Règle : TOUT se passe sur le fil principal (celui de l'écran). `publier` peut être appelée de n'importe quel fil : elle repasse seule par le fil principal.
 */
object EtatEnvoiCamera {
    /** Où en est l'envoi. */
    enum class Phase {
        /** Aucun envoi. */
        ARRETE,

        /** Le service démarre, aucune image n'a encore été envoyée. */
        DEMARRAGE,

        /** Les images partent normalement. */
        ENVOI,

        /** Le réseau ou la passerelle ne répond pas : nouvelle tentative toutes les 2 secondes. */
        RESEAU_COUPE,

        /** La passerelle demande de ralentir (code 429) : nouvelle tentative dans 2 secondes. */
        TROP_DE_TENTATIVES,
    }

    /** Pourquoi l'envoi s'est arrêté (utile seulement quand la phase est ARRETE). */
    enum class MotifArret {
        /** Jamais arrêté depuis le lancement de l'application (ou nouvel envoi en cours). */
        AUCUN,

        /** L'utilisateur a appuyé sur « Arrêter » (écran ou notification), ou le système a arrêté le service. */
        DEMANDE,

        /** Erreur 401 : la passerelle refuse le code de liaison. */
        CODE_REFUSE,

        /** Erreur 404 : la caméra a été supprimée dans la passerelle. */
        CAMERA_SUPPRIMEE,

        /** Erreur 413 : la passerelle refuse les images (trop grandes). */
        IMAGE_TROP_GRANDE,

        /** Impossible d'ouvrir la caméra du téléphone. */
        CAMERA_INDISPONIBLE,

        /** Android a refusé de démarrer le service (ou il n'a jamais démarré). */
        SERVICE_REFUSE,
    }

    /**
     * Photo de l'état à un instant (elle ne change jamais : un nouvel état = un nouvel objet).
     * @param phase      où en est l'envoi
     * @param envoyees   nombre d'images acceptées par la passerelle depuis le démarrage
     * @param parSeconde images acceptées pendant la dernière seconde
     * @param motifArret pourquoi l'envoi est arrêté (AUCUN tant qu'il tourne)
     */
    data class Etat(
        val phase: Phase,
        val envoyees: Int,
        val parSeconde: Int,
        val motifArret: MotifArret,
    ) {
        /** Vrai tant qu'un envoi est demandé ou en cours (de « Démarrer » jusqu'à l'arrêt complet du service). */
        val actif: Boolean get() = phase != Phase.ARRETE
    }

    // Fil principal et abonnés (touchés seulement depuis le fil principal)
    private val principal = Handler(Looper.getMainLooper())
    private val abonnes = mutableListOf<(Etat) -> Unit>()

    /** État courant. Écrit seulement par `appliquer` (fil principal) ; @Volatile pour pouvoir être lu depuis un autre fil. */
    @Volatile
    var etat: Etat = Etat(Phase.ARRETE, 0, 0, MotifArret.AUCUN)
        private set

    /** Vrai tant que le service existe (posé par le service dans onCreate, retiré dans onDestroy). Sert à détecter un service jamais démarré. */
    @Volatile
    var serviceVivant: Boolean = false

    /** Contrôle différé : si le service n'a pas démarré quelques secondes après la demande, on remet l'état à « arrêté ». */
    private val controleDemarrage = Runnable {
        if (!serviceVivant && etat.phase == Phase.DEMARRAGE) {
            appliquer(Etat(Phase.ARRETE, 0, 0, MotifArret.SERVICE_REFUSE))
        }
    }

    /**
     * L'écran s'abonne : il est tout de suite appelé avec l'état courant, puis à chaque changement.
     * À faire dans onStart ; à défaire dans onStop avec `cesserDEcouter` (sinon l'écran fermé resterait référencé).
     */
    fun ecouter(abonne: (Etat) -> Unit) {
        if (!abonnes.contains(abonne)) abonnes.add(abonne)
        abonne(etat)
    }

    /** L'écran se désabonne. */
    fun cesserDEcouter(abonne: (Etat) -> Unit) {
        abonnes.remove(abonne)
    }

    /** Publie un nouvel état (de n'importe quel fil). */
    fun publier(nouvel: Etat) {
        if (Looper.myLooper() == Looper.getMainLooper()) appliquer(nouvel) else principal.post { appliquer(nouvel) }
    }

    /**
     * L'écran annonce « un envoi démarre » AVANT de lancer le service : l'état devient tout de suite « actif ».
     * Ainsi un second appui sur « Démarrer » est ignoré, et l'aperçu de l'écran ne reprend pas la caméra pendant que le service s'installe.
     * Si le service ne démarre pas dans les 8 secondes, l'état revient à « arrêté » (motif SERVICE_REFUSE).
     */
    fun annoncerDemarrage() {
        publier(Etat(Phase.DEMARRAGE, 0, 0, MotifArret.AUCUN))
        principal.removeCallbacks(controleDemarrage)
        principal.postDelayed(controleDemarrage, 8000)
    }

    /** Remet l'état à « arrêté » avec le motif donné (échec immédiat du lancement, arrêt demandé avant que le service existe…). */
    fun reinitialiser(motif: MotifArret) {
        principal.removeCallbacks(controleDemarrage)
        publier(Etat(Phase.ARRETE, 0, 0, motif))
    }

    /** Applique l'état et prévient les abonnés (fil principal uniquement). On parcourt une COPIE : un abonné peut se retirer pendant l'appel. */
    private fun appliquer(nouvel: Etat) {
        etat = nouvel
        // Dès que le service a pris la main, le contrôle différé n'a plus lieu d'être
        if (nouvel.phase != Phase.DEMARRAGE) principal.removeCallbacks(controleDemarrage)
        abonnes.toList().forEach { it(nouvel) }
    }
}
