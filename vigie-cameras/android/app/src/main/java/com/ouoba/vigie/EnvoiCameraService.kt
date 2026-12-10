package com.ouoba.vigie

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.util.Size
import android.view.OrientationEventListener
import android.view.Surface
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * SERVICE D'ENVOI DE LA CAMÉRA : il filme et envoie les images à la passerelle, MÊME ÉCRAN ÉTEINT ou application en arrière-plan.
 *
 * Pour un développeur WinDev : un « service de premier plan » est un traitement qui continue à tourner sans fenêtre.
 * Android l'accepte à condition d'afficher une NOTIFICATION permanente (ici « Vigie envoie la caméra du téléphone », avec un bouton « Arrêter »).
 *
 * Qui fait quoi :
 *  - CameraActivity (écran de commande) : saisie du code, cadrage, boutons Démarrer / Arrêter, affichage de l'état ;
 *  - ce service : possède la caméra (analyse seule, sans aperçu) pendant l'envoi ; EnvoyeurImages convertit et envoie les images ;
 *  - EtatEnvoiCamera : l'état que le service publie et que l'écran affiche.
 *
 * C'est un LifecycleService : CameraX lie la caméra à la vie du SERVICE (elle reste ouverte tant que le service existe).
 *
 * Une seule caméra, un seul propriétaire à la fois : l'écran libère son aperçu AVANT de démarrer le service, et ne le rouvre qu'après l'arrêt.
 *
 * Arrêt : bouton « Arrêter » (écran ou notification), erreur définitive de la passerelle (401, 404, 413), caméra inutilisable,
 * ou destruction du service par Android. Dans tous les cas `arreterTout` libère caméra, fils, verrous et notification.
 * START_NOT_STICKY : si Android tue le service, il n'est PAS relancé tout seul (il repartirait avec des données périmées).
 */
class EnvoiCameraService : LifecycleService() {

    // ---------- Session d'envoi ----------
    private var envoyeur: EnvoyeurImages? = null

    // CameraX : fournisseur (partagé par toute l'application) et cas d'usage « analyse » créé par ce service
    private var fournisseur: ProcessCameraProvider? = null
    private var analyse: ImageAnalysis? = null

    // Fil d'ANALYSE : CameraX y appelle l'envoyeur pour chaque image. Un seul, libéré à l'arrêt.
    private var filAnalyse: ExecutorService? = null

    // Fil principal : tâche répétée chaque seconde (état, notification, renouvellement du verrou)
    private val principal = Handler(Looper.getMainLooper())

    // Vrai pendant qu'une session tourne ; `termine` passe à vrai à l'arrêt complet (arreterTout ne s'exécute qu'une fois)
    private var enCours = false
    private var termine = false

    // Verrous qui gardent le téléphone éveillé écran éteint (relâchés dans arreterTout)
    private var verrouCpu: PowerManager.WakeLock? = null
    private var verrouWifi: WifiManager.WifiLock? = null

    // Détecte l'orientation réelle du téléphone (le service n'a pas d'écran qui tourne)
    private var detecteurOrientation: OrientationEventListener? = null

    // Pour calculer les images par seconde, et ne réécrire la notification que si son texte change
    private var totalALaSecondePrecedente = 0
    private var texteNotificationAffiche: String? = null
    private var tourDeBoucle = 0

    override fun onCreate() {
        super.onCreate()
        EtatEnvoiCamera.serviceVivant = true
        creerCanalNotification()
    }

    /**
     * Android nous remet une demande : démarrer l'envoi, ou l'arrêter (bouton de la notification).
     * RÈGLE ANDROID : après startForegroundService, startForeground DOIT être appelé dans les 5 secondes : on le fait tout de suite.
     */
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)

        // --- Arrêt demandé (bouton « Arrêter » de la notification) ---
        if (intent?.action == ACTION_ARRETER) {
            arreterTout(EtatEnvoiCamera.MotifArret.DEMANDE)
            return START_NOT_STICKY
        }

        // --- Passage au premier plan : obligatoire, avant tout autre travail ---
        if (!entrerAuPremierPlan(getString(R.string.notif_demarrage))) {
            arreterTout(EtatEnvoiCamera.MotifArret.SERVICE_REFUSE)
            return START_NOT_STICKY
        }

        // --- Seule la demande de démarrage est acceptée (une intention vide ou inconnue = relance du système : on ne repart pas) ---
        if (intent?.action != ACTION_DEMARRER) {
            arreterTout(EtatEnvoiCamera.MotifArret.DEMANDE)
            return START_NOT_STICKY
        }
        // Double démarrage : une session tourne déjà, on ne fait rien de plus
        if (enCours || termine) return START_NOT_STICKY
        // L'écran avait annoncé le démarrage ; si l'état est déjà « arrêté », l'utilisateur a annulé entre-temps
        if (!EtatEnvoiCamera.etat.actif) {
            arreterTout(EtatEnvoiCamera.MotifArret.DEMANDE)
            return START_NOT_STICKY
        }

        // --- Lire les paramètres de la session ---
        val url = intent.getStringExtra(EXTRA_URL)
        val cle = intent.getStringExtra(EXTRA_CLE)
        if (url.isNullOrEmpty() || cle.isNullOrEmpty()) {
            arreterTout(EtatEnvoiCamera.MotifArret.SERVICE_REFUSE)
            return START_NOT_STICKY
        }
        val arriere = intent.getBooleanExtra(EXTRA_ARRIERE, true)
        val rotation = intent.getIntExtra(EXTRA_ROTATION, Surface.ROTATION_0)

        // --- Démarrer ---
        enCours = true
        totalALaSecondePrecedente = 0
        // Une éventuelle notification « envoi arrêté » d'une session précédente est retirée
        gestionnaireNotifications().cancel(ID_NOTIFICATION_ARRET)
        envoyeur = EnvoyeurImages(url, cle) { resultat ->
            // Erreur définitive signalée par le fil d'envoi : l'arrêt se fait sur le fil principal
            principal.post { arreterTout(motifDe(resultat)) }
        }
        filAnalyse = Executors.newSingleThreadExecutor()
        prendreLesVerrous()
        EtatEnvoiCamera.publier(EtatEnvoiCamera.Etat(EtatEnvoiCamera.Phase.DEMARRAGE, 0, 0, EtatEnvoiCamera.MotifArret.AUCUN))
        ouvrirCamera(arriere, rotation)
        demarrerDetecteurOrientation()
        principal.postDelayed(tache, 1000)
        return START_NOT_STICKY
    }

    /** Destruction du service (arrêt demandé par stopService, ou décision d'Android) : tout est libéré, une seule fois. */
    override fun onDestroy() {
        arreterTout(EtatEnvoiCamera.MotifArret.DEMANDE)
        EtatEnvoiCamera.serviceVivant = false
        super.onDestroy()
    }

    // ============================== CAMÉRA ==============================

    /**
     * Ouvre la caméra en ANALYSE SEULE (pas d'aperçu : l'écran n'est pas là) et la lie à la vie du service.
     * @param arriere  vrai = caméra arrière, faux = caméra avant (repli sur l'autre si elle n'existe pas)
     * @param rotation orientation de l'écran au moment du démarrage (Surface.ROTATION_*) ; ensuite le détecteur d'orientation prend le relais
     */
    private fun ouvrirCamera(arriere: Boolean, rotation: Int) {
        val futur = ProcessCameraProvider.getInstance(this)
        futur.addListener({
            // Le service a pu être arrêté pendant l'attente
            if (termine) return@addListener
            val fournisseurCamera = try {
                futur.get()
            } catch (e: Exception) {
                arreterTout(EtatEnvoiCamera.MotifArret.CAMERA_INDISPONIBLE)
                return@addListener
            }
            fournisseur = fournisseurCamera

            // Choix de la caméra, avec repli sur l'autre côté
            val voulue = if (arriere) CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.DEFAULT_FRONT_CAMERA
            val autre = if (arriere) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
            val choix = when {
                fournisseurCamera.hasCamera(voulue) -> voulue
                fournisseurCamera.hasCamera(autre) -> autre
                else -> {
                    arreterTout(EtatEnvoiCamera.MotifArret.CAMERA_INDISPONIBLE)
                    return@addListener
                }
            }

            // Analyse : résolution visée ~1280 x 720 ; STRATEGY_KEEP_ONLY_LATEST = si l'analyse est en retard,
            // CameraX jette les images intermédiaires et ne donne que la plus récente (jamais de file d'attente).
            val selecteur = ResolutionSelector.Builder()
                .setResolutionStrategy(ResolutionStrategy(Size(1280, 720), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
                .build()
            val casAnalyse = ImageAnalysis.Builder()
                .setResolutionSelector(selecteur)
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                .setTargetRotation(rotation)
                .build()
            val fil = filAnalyse
            if (fil == null) {
                arreterTout(EtatEnvoiCamera.MotifArret.CAMERA_INDISPONIBLE)
                return@addListener
            }
            casAnalyse.setAnalyzer(fil) { image ->
                val courant = envoyeur
                if (courant != null) courant.analyser(image) else image.close()
            }

            try {
                // La caméra appartient au service : on détache tout cas d'usage resté lié par l'écran, puis on lie l'analyse à CE service
                fournisseurCamera.unbindAll()
                fournisseurCamera.bindToLifecycle(this, choix, casAnalyse)
                analyse = casAnalyse
            } catch (e: Exception) {
                arreterTout(EtatEnvoiCamera.MotifArret.CAMERA_INDISPONIBLE)
            }
        }, ContextCompat.getMainExecutor(this))
    }

    /**
     * Le téléphone peut tourner pendant l'envoi sans qu'aucun écran ne s'en occupe : ce détecteur lit les capteurs
     * et met à jour la rotation de l'analyse, pour que « X-Rotation » reste exact (la passerelle redresse l'image avec cette valeur).
     */
    private fun demarrerDetecteurOrientation() {
        val detecteur = object : OrientationEventListener(this) {
            override fun onOrientationChanged(degres: Int) {
                if (degres == ORIENTATION_UNKNOWN) return
                // Correspondance « degrés du capteur » → constante Surface.ROTATION_* (par quarts de tour)
                val rotation = when {
                    degres >= 315 || degres < 45 -> Surface.ROTATION_0
                    degres < 135 -> Surface.ROTATION_270
                    degres < 225 -> Surface.ROTATION_180
                    else -> Surface.ROTATION_90
                }
                analyse?.targetRotation = rotation
            }
        }
        if (detecteur.canDetectOrientation()) {
            detecteur.enable()
            detecteurOrientation = detecteur
        }
    }

    // ============================== VERROUS (téléphone éveillé) ==============================

    /**
     * Garde le processeur éveillé (WakeLock partiel) et le Wi-Fi actif (WifiLock) écran éteint.
     * Le WakeLock a un délai de sécurité de 10 minutes renouvelé chaque minute par `tache` : si le service disparaissait sans les libérer, il expirerait seul.
     */
    @Suppress("DEPRECATION")
    private fun prendreLesVerrous() {
        try {
            val energie = getSystemService(Context.POWER_SERVICE) as PowerManager
            verrouCpu = energie.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Vigie:envoiCamera").apply {
                setReferenceCounted(false)
                acquire(DUREE_VERROU_MS)
            }
        } catch (e: Exception) { /* verrou indisponible : l'envoi se poursuit sans lui */ }
        try {
            val wifi = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            verrouWifi = wifi.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "Vigie:envoiCamera").apply {
                setReferenceCounted(false)
                acquire()
            }
        } catch (e: Exception) { /* sans importance (téléphone sans Wi-Fi, ou autorisation absente) */ }
    }

    /** Relâche les deux verrous (sans erreur s'ils n'ont jamais été pris). */
    private fun relacherLesVerrous() {
        try { if (verrouCpu?.isHeld == true) verrouCpu?.release() } catch (e: Exception) { /* sans importance */ }
        try { if (verrouWifi?.isHeld == true) verrouWifi?.release() } catch (e: Exception) { /* sans importance */ }
        verrouCpu = null
        verrouWifi = null
    }

    // ============================== ÉTAT, NOTIFICATION ==============================

    /**
     * Tâche répétée chaque seconde, sur le fil principal : calcule les images par seconde, publie l'état pour l'écran,
     * met à jour la notification si son texte change, et renouvelle le verrou du processeur (une fois par minute).
     */
    private val tache = object : Runnable {
        override fun run() {
            val courant = envoyeur
            if (termine || courant == null) return
            val total = courant.envoyees.get()
            val parSeconde = total - totalALaSecondePrecedente
            totalALaSecondePrecedente = total
            // Phase d'après le résultat du dernier envoi
            val phase = when (courant.dernierResultat) {
                null -> EtatEnvoiCamera.Phase.DEMARRAGE
                EnvoyeurImages.ResultatEnvoi.OK -> EtatEnvoiCamera.Phase.ENVOI
                EnvoyeurImages.ResultatEnvoi.TROP_DE_TENTATIVES -> EtatEnvoiCamera.Phase.TROP_DE_TENTATIVES
                else -> EtatEnvoiCamera.Phase.RESEAU_COUPE
            }
            EtatEnvoiCamera.publier(EtatEnvoiCamera.Etat(phase, total, parSeconde, EtatEnvoiCamera.MotifArret.AUCUN))
            // Notification : texte court selon la phase (le nombre d'images n'y figure pas, pour ne pas la réécrire chaque seconde)
            val texte = getString(
                when (phase) {
                    EtatEnvoiCamera.Phase.DEMARRAGE -> R.string.notif_demarrage
                    EtatEnvoiCamera.Phase.ENVOI -> R.string.notif_envoi
                    EtatEnvoiCamera.Phase.TROP_DE_TENTATIVES -> R.string.notif_trop
                    else -> R.string.notif_reseau
                }
            )
            if (texte != texteNotificationAffiche) mettreAJourNotification(texte)
            // Renouvelle le délai de sécurité du verrou (toutes les 60 secondes)
            tourDeBoucle++
            if (tourDeBoucle % 60 == 0) {
                try { verrouCpu?.acquire(DUREE_VERROU_MS) } catch (e: Exception) { /* sans importance */ }
            }
            principal.postDelayed(this, 1000)
        }
    }

    /** Crée le canal de notification « Envoi de la caméra » (importance BASSE : pas de son). Obligatoire depuis Android 8. */
    private fun creerCanalNotification() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val canal = NotificationChannel(CANAL, getString(R.string.canal_envoi_nom), NotificationManager.IMPORTANCE_LOW)
        canal.description = getString(R.string.canal_envoi_description)
        gestionnaireNotifications().createNotificationChannel(canal)
    }

    private fun gestionnaireNotifications() = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    /** Intention « rouvrir l'écran Mode Caméra » (appui sur la notification). */
    private fun intentionOuvrirEcran(): PendingIntent {
        val ouvrir = Intent(this, CameraActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(this, 0, ouvrir, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    /** Construit la notification permanente : titre, texte d'état, bouton « Arrêter ». */
    private fun construireNotification(texte: String) = NotificationCompat.Builder(this, CANAL)
        .setSmallIcon(R.drawable.ic_camera)
        .setContentTitle(getString(R.string.notif_titre))
        .setContentText(texte)
        .setColor(ContextCompat.getColor(this, R.color.vigie_sarcelle))
        .setContentIntent(intentionOuvrirEcran())
        .addAction(
            0,
            getString(R.string.notif_arreter),
            PendingIntent.getService(this, 1, intentArret(this), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        )
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setCategory(NotificationCompat.CATEGORY_SERVICE)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        .build()

    /** Passe le service au premier plan (type caméra). Rend faux si Android refuse (le service doit alors s'arrêter). */
    private fun entrerAuPremierPlan(texte: String): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                // Android 11+ : le type « caméra » est déclaré (et exigé dès Android 14)
                ServiceCompat.startForeground(
                    this,
                    ID_NOTIFICATION,
                    construireNotification(texte),
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
                )
            } else {
                // Android 10 et avant : le type « caméra » n'existe pas encore, aucune restriction à ce sujet
                startForeground(ID_NOTIFICATION, construireNotification(texte))
            }
            texteNotificationAffiche = texte
            true
        } catch (e: Exception) {
            // Refus d'Android (service démarré depuis l'arrière-plan, autorisation caméra retirée…)
            false
        }
    }

    /** Réécrit la notification permanente avec un nouveau texte d'état. */
    private fun mettreAJourNotification(texte: String) {
        texteNotificationAffiche = texte
        try {
            gestionnaireNotifications().notify(ID_NOTIFICATION, construireNotification(texte))
        } catch (e: Exception) { /* notifications refusées : sans importance */ }
    }

    /** Notification ordinaire « envoi arrêté » après une ERREUR (l'utilisateur n'a peut-être plus l'écran sous les yeux). */
    private fun signalerArretParErreur(motif: EtatEnvoiCamera.MotifArret) {
        val message = getString(
            when (motif) {
                EtatEnvoiCamera.MotifArret.CODE_REFUSE -> R.string.erreur_code_refuse
                EtatEnvoiCamera.MotifArret.CAMERA_SUPPRIMEE -> R.string.erreur_camera_supprimee
                EtatEnvoiCamera.MotifArret.IMAGE_TROP_GRANDE -> R.string.erreur_image_trop_grande
                EtatEnvoiCamera.MotifArret.CAMERA_INDISPONIBLE -> R.string.erreur_camera_indisponible
                else -> R.string.erreur_service_refuse
            }
        )
        val notification = NotificationCompat.Builder(this, CANAL)
            .setSmallIcon(R.drawable.ic_camera)
            .setContentTitle(getString(R.string.notif_arret_titre))
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setColor(ContextCompat.getColor(this, R.color.vigie_erreur))
            .setContentIntent(intentionOuvrirEcran())
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        try {
            gestionnaireNotifications().notify(ID_NOTIFICATION_ARRET, notification)
        } catch (e: Exception) { /* notifications refusées : sans importance */ }
    }

    // ============================== ARRÊT ==============================

    /** Traduit une erreur définitive de l'envoyeur en motif d'arrêt. */
    private fun motifDe(resultat: EnvoyeurImages.ResultatEnvoi) = when (resultat) {
        EnvoyeurImages.ResultatEnvoi.CODE_REFUSE -> EtatEnvoiCamera.MotifArret.CODE_REFUSE
        EnvoyeurImages.ResultatEnvoi.CAMERA_SUPPRIMEE -> EtatEnvoiCamera.MotifArret.CAMERA_SUPPRIMEE
        EnvoyeurImages.ResultatEnvoi.IMAGE_TROP_GRANDE -> EtatEnvoiCamera.MotifArret.IMAGE_TROP_GRANDE
        else -> EtatEnvoiCamera.MotifArret.DEMANDE
    }

    /**
     * ARRÊT COMPLET ET PROPRE, exécuté une seule fois : tâche répétée, détecteur d'orientation, analyse et caméra,
     * connexion et fil d'envoi, fil d'analyse, verrous, notification permanente, puis fin du service.
     * L'état « arrêté » est publié APRÈS la libération de la caméra : l'écran peut alors rouvrir son aperçu sans conflit.
     * @param motif pourquoi on s'arrête (une erreur de la passerelle ou de la caméra ajoute une notification « envoi arrêté »)
     */
    private fun arreterTout(motif: EtatEnvoiCamera.MotifArret) {
        if (termine) return
        termine = true
        enCours = false
        principal.removeCallbacksAndMessages(null)
        try { detecteurOrientation?.disable() } catch (e: Exception) { /* sans importance */ }
        detecteurOrientation = null
        // Caméra : débrancher l'analyse puis détacher SON cas d'usage (pas celui d'un autre écran)
        try { analyse?.clearAnalyzer() } catch (e: Exception) { /* caméra déjà fermée */ }
        try { analyse?.let { fournisseur?.unbind(it) } } catch (e: Exception) { /* sans importance */ }
        analyse = null
        // Réseau et fils
        val total = envoyeur?.envoyees?.get() ?: 0
        envoyeur?.arreter()
        envoyeur = null
        filAnalyse?.shutdownNow()
        filAnalyse = null
        relacherLesVerrous()
        // Dire à l'écran que c'est fini, puis retirer la notification permanente et terminer le service
        val parErreur = motif != EtatEnvoiCamera.MotifArret.DEMANDE && motif != EtatEnvoiCamera.MotifArret.AUCUN
        if (parErreur) signalerArretParErreur(motif)
        EtatEnvoiCamera.publier(EtatEnvoiCamera.Etat(EtatEnvoiCamera.Phase.ARRETE, total, 0, motif))
        try { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) } catch (e: Exception) { /* sans importance */ }
        stopSelf()
    }

    companion object {
        // Actions des intentions envoyées au service
        const val ACTION_DEMARRER = "com.ouoba.vigie.action.DEMARRER_ENVOI"
        const val ACTION_ARRETER = "com.ouoba.vigie.action.ARRETER_ENVOI"

        // Paramètres de la demande de démarrage
        private const val EXTRA_URL = "url"
        private const val EXTRA_CLE = "cle"
        private const val EXTRA_ARRIERE = "arriere"
        private const val EXTRA_ROTATION = "rotation"

        // Notification permanente, notification « envoi arrêté », et canal
        private const val ID_NOTIFICATION = 4101
        private const val ID_NOTIFICATION_ARRET = 4102
        private const val CANAL = "envoi_camera"

        // Délai de sécurité du verrou du processeur (renouvelé chaque minute pendant l'envoi) : 10 minutes
        private const val DUREE_VERROU_MS = 10 * 60 * 1000L

        /** Intention de DÉMARRAGE : adresse d'envoi complète, clé de liaison, caméra choisie, orientation de l'écran. */
        fun intentDemarrage(contexte: Context, urlEnvoi: String, cle: String, arriere: Boolean, rotation: Int): Intent =
            Intent(contexte, EnvoiCameraService::class.java)
                .setAction(ACTION_DEMARRER)
                .putExtra(EXTRA_URL, urlEnvoi)
                .putExtra(EXTRA_CLE, cle)
                .putExtra(EXTRA_ARRIERE, arriere)
                .putExtra(EXTRA_ROTATION, rotation)

        /** Intention d'ARRÊT (bouton de la notification). */
        fun intentArret(contexte: Context): Intent =
            Intent(contexte, EnvoiCameraService::class.java).setAction(ACTION_ARRETER)
    }
}
