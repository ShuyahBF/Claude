package com.ouoba.vigie

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.ImageFormat
import android.graphics.Rect
import android.graphics.YuvImage
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.method.PasswordTransformationMethod
import android.util.Size
import android.view.Surface
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.core.view.AccessibilityDelegateCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.core.view.updatePadding
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import java.io.ByteArrayOutputStream
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * ÉCRAN « Mode Caméra » : le téléphone filme avec sa caméra et ENVOIE les images à la passerelle Vigie
 * (qui fait elle-même les détections de visages et de plaques).
 *
 * Fonctionnement, en gros (pour un développeur WinDev) :
 *   1. CameraX (bibliothèque de Google) ouvre la caméra et fournit deux flux d'images :
 *        - l'APERÇU, affiché à l'écran pour cadrer ;
 *        - l'ANALYSE (ImageAnalysis) : une image après l'autre, remise à la procédure « analyser » sur un fil dédié.
 *   2. « analyser » ne garde qu'environ 4 images par seconde, et seulement si l'envoi précédent est terminé ;
 *      l'image gardée est transformée en JPEG puis confiée à UN SEUL fil d'envoi (« fil d'envoi »), qui la poste à la passerelle.
 *      Les images en trop sont simplement jetées : on ne fait jamais de file d'attente (sinon la mémoire gonflerait).
 *   3. Le résultat de chaque envoi (accepté, refusé, réseau coupé) met à jour la zone d'état de l'écran.
 *
 * Il n'y a PAS de service d'arrière-plan : si l'écran quitte l'avant-plan (touche Accueil, appel…), l'envoi s'arrête proprement.
 * Tant que l'envoi tourne, l'écran reste allumé (FLAG_KEEP_SCREEN_ON).
 */
class CameraActivity : AppCompatActivity() {

    // ---------- Éléments de l'écran (reliés dans onCreate) ----------
    private lateinit var apercu: PreviewView
    private lateinit var cadreCode: TextInputLayout
    private lateinit var champCode: TextInputEditText
    private lateinit var boutonDemarrer: MaterialButton
    private lateinit var boutonBasculer: MaterialButton
    private lateinit var messageEtat: TextView

    // ---------- CameraX ----------
    private var fournisseur: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var analyse: ImageAnalysis? = null
    // Caméra choisie : arrière par défaut, la bascule passe à l'avant (et inversement)
    private var camerArriere = true

    // ---------- Fils de travail ----------
    // Un fil pour l'ANALYSE des images (CameraX y appelle « analyser ») et UN SEUL fil pour l'ENVOI réseau.
    // Créés une fois pour toute la vie de l'écran, libérés dans onDestroy : aucun fil n'est créé par image.
    private val filAnalyse: ExecutorService = Executors.newSingleThreadExecutor()
    private val filEnvoi: ExecutorService = Executors.newSingleThreadExecutor()
    // Pour revenir sur le fil principal (le seul autorisé à toucher à l'écran)
    private val filPrincipal = Handler(Looper.getMainLooper())

    // ---------- État de l'envoi ----------
    // Vrai tant que l'utilisateur n'a pas arrêté l'envoi (lu par le fil d'analyse : d'où @Volatile)
    @Volatile private var envoiActif = false
    // Numéro de la session d'envoi : incrémenté à chaque Démarrer/Arrêter. Un résultat réseau qui arrive d'une
    // ancienne session (arrêtée entre-temps) est ignoré.
    private val numeroSession = AtomicInteger(0)
    // Vrai pendant qu'une image est en cours d'envoi : on n'en prépare pas une autre
    private val envoiEnCours = AtomicBoolean(false)
    // Heure (horloge du système, en ms) avant laquelle on ne prend pas d'image : régulation à ~4 images/s, ou pause de 2 s après un échec
    @Volatile private var prochaineImageApres = 0L
    // Compteurs d'images acceptées par la passerelle
    private val totalEnvoyees = AtomicInteger(0)
    private var totalALaSecondePrecedente = 0
    // Message d'erreur passager (réseau coupé…) ; null quand tout va bien. Touché seulement sur le fil principal.
    private var erreurPassagere: String? = null
    // Paramètres de la session, figés au démarrage (lus par le fil d'envoi)
    @Volatile private var urlEnvoi = ""
    @Volatile private var cleLiaison = ""
    // Connexion en cours (pour la couper tout de suite à l'arrêt)
    @Volatile private var connexionCourante: java.net.HttpURLConnection? = null

    // Demande de l'autorisation CAMERA. Le résultat arrive ici : accordée → on ouvre la caméra ; refusée → message clair.
    private val demandeAutorisation = registerForActivityResult(ActivityResultContracts.RequestPermission()) { accordee ->
        if (accordee) {
            ouvrirCamera()
        } else {
            afficherEtat(getString(R.string.erreur_permission_camera), erreur = true)
            Toast.makeText(this, R.string.erreur_permission_camera, Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Sans adresse enregistrée, le mode caméra ne peut rien envoyer : message et retour
        if (Reglages.adresse(this) == null) {
            Toast.makeText(this, R.string.camera_adresse_manquante, Toast.LENGTH_LONG).show()
            finish()
            return
        }
        setContentView(R.layout.activity_camera)
        ajusterAuxBarresDuTelephone()

        apercu = findViewById(R.id.apercu)
        cadreCode = findViewById(R.id.cadreCode)
        champCode = findViewById(R.id.champCode)
        boutonDemarrer = findViewById(R.id.boutonDemarrer)
        boutonBasculer = findViewById(R.id.boutonBasculer)
        messageEtat = findViewById(R.id.messageEtat)

        // Pré-remplir avec le code déjà enregistré (première création seulement : après rotation Android garde la saisie)
        if (savedInstanceState == null) champCode.setText(Reglages.codeLiaison(this))
        champCode.doAfterTextChanged { cadreCode.error = null }
        champCode.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_DONE) { basculerEnvoi(); true } else false
        }
        decrireOeil()

        boutonDemarrer.setOnClickListener { basculerEnvoi() }
        boutonBasculer.setOnClickListener { changerDeCamera() }

        afficherEtat(getString(R.string.etat_pret), erreur = false)

        // Ouvrir tout de suite l'aperçu si l'autorisation est déjà accordée ; sinon la demander
        if (autorisationAccordee()) ouvrirCamera() else demandeAutorisation.launch(Manifest.permission.CAMERA)
    }

    /**
     * Depuis Android 15, l'écran s'étend sous les barres du téléphone : on ajoute des marges égales à leur taille
     * (et à celle du clavier), comme les autres écrans de l'application.
     */
    private fun ajusterAuxBarresDuTelephone() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val racine = findViewById<View>(R.id.racine)
        WindowCompat.getInsetsController(window, racine).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        ViewCompat.setOnApplyWindowInsetsListener(racine) { vue, marges ->
            val barres = marges.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.ime()
            )
            vue.updatePadding(left = barres.left, top = barres.top, right = barres.right, bottom = barres.bottom)
            WindowInsetsCompat.CONSUMED
        }
    }

    /**
     * Description d'accessibilité du pictogramme œil du champ secret : « Afficher la saisie » quand le code est masqué,
     * « Masquer la saisie » quand il est visible. (Le pictogramme lui-même est celui du champ, avec une zone tactile de 48 dp.)
     */
    private fun decrireOeil() {
        val oeil = cadreCode.findViewById<View>(com.google.android.material.R.id.text_input_end_icon) ?: return
        ViewCompat.setAccessibilityDelegate(oeil, object : AccessibilityDelegateCompat() {
            override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfoCompat) {
                super.onInitializeAccessibilityNodeInfo(host, info)
                val masque = champCode.transformationMethod is PasswordTransformationMethod
                info.contentDescription = getString(if (masque) R.string.afficher_saisie else R.string.masquer_saisie)
            }
        })
    }

    private fun autorisationAccordee() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    // ============================== CAMÉRA (CameraX) ==============================

    /** Ouvre la caméra (aperçu + analyse). Appelée quand l'autorisation est accordée, et à chaque changement de caméra. */
    private fun ouvrirCamera() {
        val futur = ProcessCameraProvider.getInstance(this)
        futur.addListener({
            // L'écran a pu être fermé pendant l'attente
            if (isFinishing || isDestroyed) return@addListener
            val fournisseurCamera = try {
                futur.get()
            } catch (e: Exception) {
                afficherEtat(getString(R.string.erreur_camera_indisponible), erreur = true)
                return@addListener
            }
            fournisseur = fournisseurCamera

            val choix = if (camerArriere) CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.DEFAULT_FRONT_CAMERA
            if (!fournisseurCamera.hasCamera(choix)) {
                // Pas de caméra de ce côté : on le dit, et on revient à l'autre si c'est possible
                val autre = if (camerArriere) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                if (fournisseurCamera.hasCamera(autre)) {
                    camerArriere = !camerArriere
                    ouvrirCamera()
                } else {
                    afficherEtat(getString(R.string.erreur_camera_absente), erreur = true)
                }
                return@addListener
            }

            // Aperçu : s'affiche dans la zone « apercu »
            val casAperçu = Preview.Builder().build().also { it.setSurfaceProvider(apercu.surfaceProvider) }

            // Analyse : une résolution visée d'environ 1280 x 720, et STRATEGY_KEEP_ONLY_LATEST = si l'analyse est
            // en retard, CameraX jette les images intermédiaires et ne donne que la plus récente (jamais de file d'attente).
            val selecteur = ResolutionSelector.Builder()
                .setResolutionStrategy(ResolutionStrategy(Size(1280, 720), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
                .build()
            val casAnalyse = ImageAnalysis.Builder()
                .setResolutionSelector(selecteur)
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                .build()
            // Si l'envoi tourne déjà (changement de caméra en cours d'envoi), on rebranche l'analyse tout de suite
            if (envoiActif) casAnalyse.setAnalyzer(filAnalyse) { image -> analyser(image) }

            try {
                // On détache l'ancienne caméra, puis on attache la nouvelle à la vie de l'écran :
                // CameraX l'arrête et la relance tout seul avec l'écran (onStop / onStart).
                fournisseurCamera.unbindAll()
                camera = fournisseurCamera.bindToLifecycle(this, choix, casAperçu, casAnalyse)
                analyse = casAnalyse
            } catch (e: Exception) {
                analyse = null
                afficherEtat(getString(R.string.erreur_camera_indisponible), erreur = true)
            }
        }, ContextCompat.getMainExecutor(this))
    }

    /** Bouton « Changer De Caméra » : arrière ↔ avant. */
    private fun changerDeCamera() {
        if (!autorisationAccordee()) {
            demandeAutorisation.launch(Manifest.permission.CAMERA)
            return
        }
        camerArriere = !camerArriere
        ouvrirCamera()
    }

    /**
     * Le téléphone a tourné (l'écran n'est pas recréé, voir le manifeste) : on indique à l'analyse la nouvelle orientation
     * de l'écran, pour que « rotationDegrees » de chaque image reste exact (la passerelle redresse l'image avec cette valeur).
     */
    override fun onConfigurationChanged(nouvelle: android.content.res.Configuration) {
        super.onConfigurationChanged(nouvelle)
        analyse?.targetRotation = apercu.display?.rotation ?: Surface.ROTATION_0
    }

    // ============================== ENVOI ==============================

    /** Bouton « Démarrer L'envoi » / « Arrêter L'envoi ». */
    private fun basculerEnvoi() {
        if (envoiActif) {
            arreter(getString(R.string.etat_arrete, totalEnvoyees.get()), erreur = false)
        } else {
            demarrer()
        }
    }

    /** Contrôle le code, l'adresse et l'autorisation, puis lance l'envoi. */
    private fun demarrer() {
        // 1. Code de liaison : retirer les espaces glissés par le copier-coller, puis contrôler la forme « 12.xxxx »
        val code = champCode.text?.toString().orEmpty().filterNot { it.isWhitespace() }
        if (code.isEmpty()) { erreurSaisie(getString(R.string.erreur_code_vide)); return }
        if (!FORME_CODE.matches(code)) { erreurSaisie(getString(R.string.erreur_code_invalide)); return }
        val adresse = Reglages.adresse(this)
        if (adresse == null) {
            Toast.makeText(this, R.string.camera_adresse_manquante, Toast.LENGTH_LONG).show()
            finish()
            return
        }
        // 2. Autorisation de la caméra : sinon la demander (l'envoi se lancera en appuyant de nouveau, une fois accordée)
        if (!autorisationAccordee()) {
            demandeAutorisation.launch(Manifest.permission.CAMERA)
            return
        }
        // 3. La caméra doit être ouverte (l'analyse existe)
        val casAnalyse = analyse
        if (casAnalyse == null) {
            ouvrirCamera()
            afficherEtat(getString(R.string.erreur_camera_indisponible), erreur = true)
            return
        }

        // 4. Figer les paramètres de la session. Le code est enregistré (pour ne pas le ressaisir la prochaine fois).
        Reglages.enregistrerCodeLiaison(this, code)
        val separateur = code.indexOf('.')
        urlEnvoi = adresse + "/api/telephone/" + code.substring(0, separateur) + "/image"
        cleLiaison = code.substring(separateur + 1)
        numeroSession.incrementAndGet()
        totalEnvoyees.set(0)
        totalALaSecondePrecedente = 0
        erreurPassagere = null
        envoiEnCours.set(false)
        prochaineImageApres = 0L
        envoiActif = true

        // 5. Écran maintenu allumé, bouton en mode « Arrêter », analyse branchée, compteur d'état relancé
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        boutonDemarrer.setText(R.string.bouton_arreter_envoi)
        champCode.isEnabled = false
        afficherEtat(getString(R.string.etat_demarrage), erreur = false)
        casAnalyse.setAnalyzer(filAnalyse) { image -> analyser(image) }
        filPrincipal.removeCallbacks(miseAJourEtat)
        filPrincipal.postDelayed(miseAJourEtat, 1000)
    }

    /** Arrête l'envoi (bouton, erreur définitive, ou écran qui quitte l'avant-plan) et affiche le message donné. */
    private fun arreter(message: String, erreur: Boolean) {
        val etaitActif = envoiActif
        envoiActif = false
        numeroSession.incrementAndGet()          // les résultats encore attendus de l'ancienne session seront ignorés
        filPrincipal.removeCallbacks(miseAJourEtat)
        // Débrancher l'analyse : plus aucune image n'est livrée à « analyser »
        try { analyse?.clearAnalyzer() } catch (e: Exception) { /* caméra déjà fermée : rien à faire */ }
        // Couper la connexion en cours pour ne pas attendre son délai
        try { connexionCourante?.disconnect() } catch (e: Exception) { /* sans importance */ }
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (::boutonDemarrer.isInitialized) {
            boutonDemarrer.setText(R.string.bouton_demarrer_envoi)
            champCode.isEnabled = true
            if (etaitActif || erreur) afficherEtat(message, erreur)
        }
    }

    /**
     * Appelée par CameraX pour CHAQUE image, sur le fil d'analyse (jamais sur le fil principal).
     * Règle : on garde l'image seulement si l'envoi est actif, si l'heure de la prochaine image est passée (≈ 4 images/s)
     * et si l'envoi précédent est terminé. Sinon elle est simplement ignorée. L'image CameraX est TOUJOURS fermée
     * (bloc finally) : sinon CameraX n'en livrerait plus aucune.
     */
    private fun analyser(image: ImageProxy) {
        try {
            if (!envoiActif) return
            val maintenant = android.os.SystemClock.elapsedRealtime()
            if (maintenant < prochaineImageApres) return
            // compareAndSet : « passe de faux à vrai » en une seule opération (un seul gagnant) ; faux = un envoi est encore en cours
            if (!envoiEnCours.compareAndSet(false, true)) return
            val session = numeroSession.get()
            val jpeg: ByteArray
            val rotation = image.imageInfo.rotationDegrees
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
                filEnvoi.execute { envoyer(jpeg, rotation, session) }
            } catch (e: Exception) {
                // Fil d'envoi déjà arrêté (écran fermé)
                envoiEnCours.set(false)
            }
        } finally {
            image.close()
        }
    }

    /** Envoie UNE image à la passerelle (sur le fil d'envoi) et traite la réponse. */
    private fun envoyer(jpeg: ByteArray, rotation: Int, session: Int) {
        val resultat = try {
            posterImage(jpeg, rotation)
        } catch (e: Exception) {
            ResultatEnvoi.INJOIGNABLE
        }
        envoiEnCours.set(false)
        // Résultat d'une session déjà arrêtée : ignoré
        if (session != numeroSession.get()) return
        if (resultat != ResultatEnvoi.OK) {
            // Pause de 2 s avant la prochaine image (nouvelle tentative) pour les erreurs qui peuvent passer
            prochaineImageApres = android.os.SystemClock.elapsedRealtime() + PAUSE_APRES_ECHEC_MS
        }
        filPrincipal.post {
            // Revenir sur le fil principal ; l'écran ou la session ont pu changer entre-temps
            if (isFinishing || isDestroyed || session != numeroSession.get()) return@post
            when (resultat) {
                ResultatEnvoi.OK -> { totalEnvoyees.incrementAndGet(); erreurPassagere = null }
                ResultatEnvoi.INJOIGNABLE -> erreurPassagere = getString(R.string.etat_injoignable, totalEnvoyees.get())
                ResultatEnvoi.TROP_DE_TENTATIVES -> erreurPassagere = getString(R.string.etat_trop_tentatives)
                ResultatEnvoi.CODE_REFUSE -> {
                    arreter(getString(R.string.erreur_code_refuse), erreur = true)
                    Toast.makeText(this, R.string.erreur_code_refuse, Toast.LENGTH_LONG).show()
                }
                ResultatEnvoi.CAMERA_SUPPRIMEE -> {
                    arreter(getString(R.string.erreur_camera_supprimee), erreur = true)
                    Toast.makeText(this, R.string.erreur_camera_supprimee, Toast.LENGTH_LONG).show()
                }
                ResultatEnvoi.IMAGE_TROP_GRANDE -> {
                    arreter(getString(R.string.erreur_image_trop_grande), erreur = true)
                    Toast.makeText(this, R.string.erreur_image_trop_grande, Toast.LENGTH_LONG).show()
                }
            }
            if (envoiActif && erreurPassagere != null) afficherEtat(erreurPassagere!!, erreur = true)
        }
    }

    /**
     * Fait la requête réseau : PUT {adresse}/api/telephone/{id}/image, avec la clé et la rotation en en-têtes
     * et le JPEG en corps. Délais de 5 s. Le code de réponse HTTP donne le résultat (voir ResultatEnvoi).
     */
    private fun posterImage(jpeg: ByteArray, rotation: Int): ResultatEnvoi {
        val connexion = java.net.URL(urlEnvoi).openConnection() as java.net.HttpURLConnection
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

    /** Résultat possible d'un envoi d'image (selon le code de réponse de la passerelle). */
    private enum class ResultatEnvoi { OK, CODE_REFUSE, CAMERA_SUPPRIMEE, IMAGE_TROP_GRANDE, TROP_DE_TENTATIVES, INJOIGNABLE }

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

    // ============================== AFFICHAGE DE L'ÉTAT ==============================

    /**
     * Tâche répétée chaque seconde pendant l'envoi : calcule le nombre d'images par seconde (différence du compteur)
     * et met à jour la zone d'état. En cas d'erreur passagère, c'est le message d'erreur qui reste affiché.
     */
    private val miseAJourEtat = object : Runnable {
        override fun run() {
            if (!envoiActif || isFinishing || isDestroyed) return
            val total = totalEnvoyees.get()
            val parSeconde = total - totalALaSecondePrecedente
            totalALaSecondePrecedente = total
            val erreur = erreurPassagere
            if (erreur != null) afficherEtat(erreur, erreur = true)
            else afficherEtat(getString(R.string.etat_envoi, parSeconde, total), erreur = false)
            filPrincipal.postDelayed(this, 1000)
        }
    }

    /** Écrit le message d'état (rouge pour une erreur). */
    private fun afficherEtat(message: String, erreur: Boolean) {
        messageEtat.text = message
        messageEtat.setTextColor(ContextCompat.getColor(this, if (erreur) R.color.vigie_erreur else R.color.vigie_encre))
    }

    /** Code de liaison vide ou mal formé : message sous le champ + toast ; rien n'est envoyé. */
    private fun erreurSaisie(message: String) {
        cadreCode.error = message
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        champCode.requestFocus()
    }

    // ============================== CYCLE DE VIE ==============================

    /**
     * L'écran quitte l'avant-plan (touche Accueil, appel, écran verrouillé…) : l'envoi est arrêté proprement.
     * Il n'y a pas de service d'arrière-plan : Android coupe de toute façon la caméra à ce moment.
     */
    override fun onStop() {
        if (envoiActif) arreter(getString(R.string.etat_arrete, totalEnvoyees.get()), erreur = false)
        super.onStop()
    }

    /** Fermeture de l'écran : tout est arrêté et les deux fils de travail sont libérés (aucun fil ne reste vivant). */
    override fun onDestroy() {
        envoiActif = false
        numeroSession.incrementAndGet()
        filPrincipal.removeCallbacksAndMessages(null)
        try { analyse?.clearAnalyzer() } catch (e: Exception) { /* sans importance */ }
        try { connexionCourante?.disconnect() } catch (e: Exception) { /* sans importance */ }
        try { fournisseur?.unbindAll() } catch (e: Exception) { /* sans importance */ }
        filAnalyse.shutdownNow()
        filEnvoi.shutdownNow()
        super.onDestroy()
    }

    companion object {
        // Forme d'un code de liaison : « <id>.<clé> » (id = chiffres ; clé = lettres, chiffres, « _ » et « - », 16 caractères au moins)
        private val FORME_CODE = Regex("^\\d+\\.[A-Za-z0-9_-]{16,}$")
        // Une image au plus toutes les 250 ms, soit 4 images par seconde
        private const val INTERVALLE_IMAGES_MS = 250L
        // Après un échec réseau : 2 secondes d'attente avant la nouvelle tentative
        private const val PAUSE_APRES_ECHEC_MS = 2000L
        // Délai de connexion et de lecture : 5 secondes
        private const val DELAI_RESEAU_MS = 5000
        // Qualité du JPEG (0 à 100)
        private const val QUALITE_JPEG = 70
    }
}
