package com.ouoba.vigie

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.util.TypedValue
import android.view.Gravity
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import com.google.android.material.button.MaterialButton
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * ÉCRAN DU DIRECT (mode autonome) : la vidéo d'UNE caméra, lue par le téléphone lui-même, sans passerelle.
 *
 * Pour un développeur WinDev : une fenêtre avec un champ vidéo, une ligne d'état et trois boutons.
 *  - la vidéo : flux RTSP ou HLS lus par le lecteur d'Android (Media3 / ExoPlayer) ; flux MJPEG et image fixe lus image par image ;
 *  - « Capturer » : garde l'image affichée dans le stockage de Vigie (mémoire interne ou carte SD, selon les Réglages) ;
 *  - « Enregistrer » : garde une image toutes les 5 secondes tant que le bouton est actif ;
 *  - visages (si la fiche de la caméra le demande) : une fois par seconde, l'image est analysée SUR LE TÉLÉPHONE (ML Kit, aucun envoi) ;
 *    à chaque nouveau passage d'une personne, une image est gardée. Vigie repère les visages, elle n'identifie personne.
 * Chaque image gardée passe par Stockage.enregistrer, qui applique l'espace réservé et le seuil d'alerte ; le résultat est
 * toujours affiché (jamais d'enregistrement silencieux).
 * L'écran ne fonctionne que tant qu'il est affiché : en le quittant, la lecture s'arrête.
 */
class DirectActivity : AppCompatActivity() {
    // --- ce que l'écran doit ouvrir (reçu de Autonome.ouvrirDirect) ---
    private var cameraId = 0L
    private var nom = ""
    private var type = ""
    private var adresse = ""
    private var utilisateur = ""
    private var motDePasse = ""
    private var detecterVisages = false

    // --- pilotage d'une caméra motorisée (vide = caméra fixe : aucune flèche affichée) ---
    private var pilotageService = ""                                // adresse du service de pilotage ONVIF de la caméra
    private var pilotageJeton = ""                                  // profil à piloter
    private var positions = listOf<Pair<String, String>>()          // positions mémorisées dans la caméra : (jeton, nom)
    private val pilotage = Executors.newSingleThreadExecutor()      // les ordres partent l'un après l'autre, jamais sur le fil de l'écran
    @Volatile private var enMouvement = false
    private var derniereErreurPilotage = 0L

    // --- éléments de l'écran ---
    private lateinit var cadre: FrameLayout
    private lateinit var video: TextureView
    private lateinit var image: ImageView
    private lateinit var etat: TextView
    private lateinit var espace: TextView
    private lateinit var boutonEnregistrer: MaterialButton

    private val principal = Handler(Looper.getMainLooper())
    private val travail = Executors.newSingleThreadExecutor()       // écriture des images : jamais sur le fil de l'écran

    private var lecteur: ExoPlayer? = null
    @Volatile private var lectureImages: Thread? = null
    @Volatile private var derniereImage: Bitmap? = null             // dernière image reçue (flux MJPEG / image fixe)
    private var largeurVideo = 0
    private var hauteurVideo = 0
    private var enDirect = false

    private var enregistrement = false                              // « Enregistrer » actif
    private var detecteur: FaceDetector? = null
    private var analyseEnCours = false
    private val filtre = FiltrePassages()

    // Demande d'autorisation des notifications (Android 13 et plus) : sert à l'ALERTE du stockage. Un refus n'empêche rien :
    // la ligne « Stockage » de cet écran et le bandeau du site préviennent quand même.
    private val demandeNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        cameraId = intent.getLongExtra(CLE_CAMERA_ID, 0)
        nom = intent.getStringExtra(CLE_NOM).orEmpty().ifBlank { "Caméra" }
        type = intent.getStringExtra(CLE_TYPE).orEmpty()
        adresse = intent.getStringExtra(CLE_ADRESSE).orEmpty()
        utilisateur = intent.getStringExtra(CLE_UTILISATEUR).orEmpty()
        motDePasse = intent.getStringExtra(CLE_MOT_DE_PASSE).orEmpty()
        detecterVisages = intent.getBooleanExtra(CLE_VISAGES, false)
        pilotageService = intent.getStringExtra(CLE_PILOTAGE_SERVICE).orEmpty()
        pilotageJeton = intent.getStringExtra(CLE_PILOTAGE_JETON).orEmpty()
        positions = try {
            val liste = org.json.JSONArray(intent.getStringExtra(CLE_PILOTAGE_POSITIONS).orEmpty().ifBlank { "[]" })
            (0 until minOf(liste.length(), 100)).map { liste.getJSONObject(it).let { p -> p.getString("jeton") to p.optString("nom", p.getString("jeton")) } }
        } catch (e: Exception) {
            emptyList()
        }
        if (type !in TYPES || adresse.isBlank()) { finish(); return }

        // L'écran reste allumé pendant le direct
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        dessinerEcran()
        if (detecterVisages) {
            // Réglage « rapide » : repérage seulement (ni contours, ni reconnaissance)
            detecteur = FaceDetection.getClient(FaceDetectorOptions.Builder().setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST).build())
        }
        afficherEspace(null)
        // Une seule fois par ouverture de l'écran (Android ne repose plus la question après deux refus)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && savedInstanceState == null &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            demandeNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // ------------------------------------------------------------------ dessin de l'écran (sans fichier XML : tout est ici)
    private fun dp(valeur: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, valeur.toFloat(), resources.displayMetrics).toInt()

    private fun dessinerEcran() {
        val petrole = ContextCompat.getColor(this, R.color.vigie_petrole)
        val racine = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(petrole) }

        // Bandeau : nom de la caméra et état du flux
        val bandeau = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(12), dp(16), dp(10)) }
        bandeau.addView(TextView(this).apply { text = nom; setTextColor(Color.WHITE); textSize = 18f; setTypeface(typeface, Typeface.BOLD); maxLines = 1 })
        etat = TextView(this).apply { setTextColor(ContextCompat.getColor(this@DirectActivity, R.color.vigie_ambre)); textSize = 13f }
        bandeau.addView(etat)
        racine.addView(bandeau)

        // Zone vidéo (prend toute la place restante) : la vidéo ou l'image y est centrée, sans déformation
        cadre = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        video = TextureView(this)
        image = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER; contentDescription = getString(R.string.direct_description_video, nom) }
        cadre.addView(video, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER))
        cadre.addView(image, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        val flux = type == "rtsp" || type == "hls"
        video.visibility = if (flux) View.VISIBLE else View.GONE
        image.visibility = if (flux) View.GONE else View.VISIBLE
        cadre.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> ajusterVideo() }
        racine.addView(cadre, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        // Ligne de l'espace de stockage
        espace = TextView(this).apply { setTextColor(Color.WHITE); textSize = 12f; setPadding(dp(16), dp(8), dp(16), 0) }
        racine.addView(espace)

        // Pilotage : flèches et zoom « à maintenir », seulement pour une caméra motorisée
        if (pilotageService.isNotEmpty() && pilotageJeton.isNotEmpty()) racine.addView(dessinerPilotage())

        // Boutons (zone tactile de 48 dp au moins)
        val boutons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(dp(12), dp(8), dp(12), dp(12)) }
        fun bouton(texte: Int, action: () -> Unit) = MaterialButton(this).apply {
            setText(texte); isAllCaps = false; minHeight = dp(48); setOnClickListener { action() }
        }
        val poids = { LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(4); marginEnd = dp(4) } }
        boutons.addView(bouton(R.string.direct_capturer) { capturer() }, poids())
        boutonEnregistrer = bouton(R.string.direct_enregistrer) { basculerEnregistrement() }
        boutons.addView(boutonEnregistrer, poids())
        boutons.addView(bouton(R.string.direct_fermer) { finish() }, poids())
        racine.addView(boutons)

        setContentView(racine)
        // Depuis Android 15 l'écran passe sous les barres du téléphone : marges de la taille de ces barres
        WindowCompat.setDecorFitsSystemWindows(window, false)
        ViewCompat.setOnApplyWindowInsetsListener(racine) { vue, marges ->
            val barres = marges.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            vue.updatePadding(left = barres.left, top = barres.top, right = barres.right, bottom = barres.bottom)
            WindowInsetsCompat.CONSUMED
        }
    }

    // ------------------------------------------------------------------ pilotage (caméra motorisée)
    /** Ligne de pilotage : ◀ ▲ ▼ ▶ pour orienter, + et − pour le zoom, puis « Positions » s'il y en a de mémorisées.
     *  Tant que le doigt reste sur un bouton, la caméra bouge ; au relâchement, l'ordre d'arrêt part. */
    @android.annotation.SuppressLint("ClickableViewAccessibility")
    private fun dessinerPilotage(): View {
        val ligne = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(dp(12), dp(8), dp(12), 0) }
        val poids = { LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(2); marginEnd = dp(2) } }
        fun maintenir(signe: String, description: Int, pan: Double, tilt: Double, zoom: Double) = MaterialButton(this).apply {
            text = signe; textSize = 18f; isAllCaps = false; minHeight = dp(48); minWidth = 0; minimumWidth = 0
            setPadding(0, 0, 0, 0)
            contentDescription = getString(description)
            setOnTouchListener { vue, geste ->
                when (geste.actionMasked) {
                    android.view.MotionEvent.ACTION_DOWN -> { vue.isPressed = true; bouger(pan, tilt, zoom) }
                    android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> { vue.isPressed = false; arreterMouvement() }
                }
                true
            }
        }
        ligne.addView(maintenir("◀", R.string.pilotage_gauche, -1.0, 0.0, 0.0), poids())
        ligne.addView(maintenir("▲", R.string.pilotage_haut, 0.0, 1.0, 0.0), poids())
        ligne.addView(maintenir("▼", R.string.pilotage_bas, 0.0, -1.0, 0.0), poids())
        ligne.addView(maintenir("▶", R.string.pilotage_droite, 1.0, 0.0, 0.0), poids())
        ligne.addView(maintenir("＋", R.string.pilotage_zoom_avant, 0.0, 0.0, 1.0), poids())
        ligne.addView(maintenir("−", R.string.pilotage_zoom_arriere, 0.0, 0.0, -1.0), poids())
        if (positions.isNotEmpty()) {
            ligne.addView(MaterialButton(this).apply {
                setText(R.string.pilotage_positions); isAllCaps = false; minHeight = dp(48); maxLines = 1
                setOnClickListener { choisirPosition() }
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(6) })
        }
        return ligne
    }

    /** Envoie un ordre hors du fil de l'écran ; un refus est affiché (au plus un message toutes les 5 secondes). */
    private fun ordre(corps: String, apres: (() -> Unit)? = null) {
        val service = pilotageService
        pilotage.execute {
            try {
                PilotageOnvif.envoyer(service, corps, utilisateur, motDePasse)
                if (apres != null) principal.post { if (!isFinishing && !isDestroyed) apres() }
            } catch (e: PilotageOnvif.Erreur) {
                principal.post {
                    val maintenant = System.currentTimeMillis()
                    if (!isFinishing && !isDestroyed && maintenant - derniereErreurPilotage > 5000) {
                        derniereErreurPilotage = maintenant
                        Toast.makeText(this, e.message, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    private fun bouger(pan: Double, tilt: Double, zoom: Double) {
        enMouvement = true
        // Demi-vitesse : plus facile à doser au doigt. La caméra s'arrête seule après 4 secondes si l'arrêt se perdait.
        ordre(PilotageOnvif.corpsBouger(pilotageJeton, pan * 0.5, tilt * 0.5, zoom * 0.5))
    }

    private fun arreterMouvement() {
        if (!enMouvement) return
        enMouvement = false
        ordre(PilotageOnvif.corpsArreter(pilotageJeton))
    }

    /** Liste des positions mémorisées dans la caméra : un choix y envoie la caméra, et le résultat est annoncé. */
    private fun choisirPosition() {
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(R.string.pilotage_positions_titre)
            .setItems(positions.map { it.second }.toTypedArray()) { _, i ->
                val (jeton, nomPosition) = positions[i]
                Toast.makeText(this, getString(R.string.pilotage_deplacement, nomPosition), Toast.LENGTH_SHORT).show()
                ordre(PilotageOnvif.corpsAller(pilotageJeton, jeton)) {
                    Toast.makeText(this, getString(R.string.pilotage_ordre_recu, nomPosition), Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton(R.string.pilotage_annuler, null)
            .show()
    }

    /** Donne à la zone vidéo les proportions du flux (sinon l'image serait étirée). */
    private fun ajusterVideo() {
        if (largeurVideo <= 0 || hauteurVideo <= 0 || cadre.width <= 0 || cadre.height <= 0) return
        val echelle = minOf(cadre.width.toFloat() / largeurVideo, cadre.height.toFloat() / hauteurVideo)
        val l = (largeurVideo * echelle).toInt()
        val h = (hauteurVideo * echelle).toInt()
        val p = video.layoutParams as FrameLayout.LayoutParams
        if (p.width != l || p.height != h) {
            p.width = l; p.height = h; p.gravity = Gravity.CENTER
            video.layoutParams = p
        }
    }

    private fun dire(texte: String) { etat.text = texte }

    // ------------------------------------------------------------------ cycle de vie : la lecture ne vit que tant que l'écran est visible
    override fun onStart() {
        super.onStart()
        if (!::etat.isInitialized) return
        dire(getString(R.string.direct_connexion))
        if (type == "rtsp" || type == "hls") demarrerLecteur() else demarrerImages()
        principal.postDelayed(tic, 1000)
    }

    override fun onStop() {
        principal.removeCallbacksAndMessages(null)
        lecteur?.release()
        lecteur = null
        lectureImages?.interrupt()
        lectureImages = null
        enDirect = false
        if (enregistrement) basculerEnregistrement()
        arreterMouvement()                                            // écran quitté pendant un mouvement : la caméra s'arrête
        super.onStop()
    }

    override fun onDestroy() {
        detecteur?.close()
        travail.shutdown()
        pilotage.shutdown()                                           // (l'ordre d'arrêt déjà déposé est encore envoyé)
        super.onDestroy()
    }

    // ------------------------------------------------------------------ vidéo RTSP / HLS
    private fun demarrerLecteur() {
        val l = ExoPlayer.Builder(this).build()
        lecteur = l
        l.setVideoTextureView(video)
        l.volume = 0f                                                 // pas de son : c'est une caméra de surveillance
        l.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(etatLecture: Int) {
                when (etatLecture) {
                    Player.STATE_BUFFERING -> if (!enDirect) dire(getString(R.string.direct_connexion))
                    Player.STATE_READY -> { enDirect = true; dire(texteEnDirect()) }
                    Player.STATE_ENDED -> { enDirect = false; dire(getString(R.string.direct_termine)) }
                    else -> Unit
                }
            }

            override fun onVideoSizeChanged(taille: VideoSize) {
                largeurVideo = taille.width; hauteurVideo = taille.height
                ajusterVideo()
                if (enDirect) dire(texteEnDirect())
            }

            override fun onPlayerError(erreur: PlaybackException) {
                enDirect = false
                dire(messageErreur(erreur))
            }
        })
        val source = if (type == "rtsp") {
            // Identifiants dans l'adresse (c'est ainsi que le lecteur RTSP les reçoit), transport TCP : plus fiable en Wi-Fi que l'UDP
            val avecIdentifiants = if (utilisateur.isNotEmpty()) {
                adresse.replaceFirst("://", "://${Uri.encode(utilisateur)}:${Uri.encode(motDePasse)}@")
            } else adresse
            RtspMediaSource.Factory().setForceUseRtpTcp(true).setTimeoutMs(10_000).createMediaSource(MediaItem.fromUri(avecIdentifiants))
        } else {
            val http = DefaultHttpDataSource.Factory().setConnectTimeoutMs(10_000).setReadTimeoutMs(10_000)
            enTeteIdentifiants()?.let { http.setDefaultRequestProperties(mapOf("Authorization" to it)) }
            HlsMediaSource.Factory(http).createMediaSource(MediaItem.fromUri(adresse))
        }
        l.setMediaSource(source)
        l.playWhenReady = true
        l.prepare()
    }

    private fun texteEnDirect() =
        if (largeurVideo > 0) getString(R.string.direct_en_direct_taille, largeurVideo, hauteurVideo) else getString(R.string.direct_en_direct)

    /** Traduit l'échec du lecteur en une phrase utile. Le détail technique n'est jamais affiché (il pourrait contenir l'adresse et ses identifiants). */
    private fun messageErreur(erreur: PlaybackException): String = getString(
        when (erreur.errorCode) {
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED, PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT, PlaybackException.ERROR_CODE_TIMEOUT -> R.string.direct_erreur_injoignable
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS, PlaybackException.ERROR_CODE_IO_NO_PERMISSION -> R.string.direct_erreur_refus
            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED, PlaybackException.ERROR_CODE_DECODING_FAILED, PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES -> R.string.direct_erreur_format
            else -> R.string.direct_erreur_flux
        }
    )

    /** En-tête d'identification HTTP « Basic » (flux HLS, MJPEG, image fixe), ou null sans identifiant. */
    private fun enTeteIdentifiants(): String? =
        if (utilisateur.isEmpty()) null
        else "Basic " + Base64.encodeToString("$utilisateur:$motDePasse".toByteArray(Charsets.UTF_8), Base64.NO_WRAP)

    // ------------------------------------------------------------------ flux MJPEG et image fixe
    private fun demarrerImages() {
        val fil = Thread {
            try {
                if (type == "mjpeg") lireMjpeg() else lireImageFixe()
            } catch (e: InterruptedException) {
                // écran quitté : fin normale
            } catch (e: Exception) {
                if (!Thread.currentThread().isInterrupted) principal.post { enDirect = false; dire(getString(R.string.direct_erreur_injoignable)) }
            }
        }
        lectureImages = fil
        fil.start()
    }

    private fun ouvrir(): HttpURLConnection {
        val c = URL(adresse).openConnection() as HttpURLConnection
        c.connectTimeout = 8000
        c.readTimeout = 10000
        enTeteIdentifiants()?.let { c.setRequestProperty("Authorization", it) }
        if (c.responseCode in listOf(401, 403)) {
            c.disconnect()
            principal.post { enDirect = false; dire(getString(R.string.direct_erreur_refus)) }
            throw InterruptedException()
        }
        if (c.responseCode >= 400) { c.disconnect(); throw java.io.IOException("statut ${c.responseCode}") }
        return c
    }

    /** Image fixe : la photo est relue deux fois par seconde. */
    private fun lireImageFixe() {
        while (!Thread.currentThread().isInterrupted) {
            val c = ouvrir()
            try { montrer(BitmapFactory.decodeStream(c.inputStream)) } finally { c.disconnect() }
            Thread.sleep(500)
        }
    }

    /** MJPEG : le flux est une suite d'images JPEG ; chacune commence par FF D8 et finit par FF D9. */
    private fun lireMjpeg() {
        val c = ouvrir()
        try {
            val flux = BufferedInputStream(c.inputStream, 65536)
            val courante = ByteArrayOutputStream(200_000)
            var precedent = -1
            var dansImage = false
            while (!Thread.currentThread().isInterrupted) {
                val octet = flux.read()
                if (octet < 0) break
                if (!dansImage) {
                    if (precedent == 0xFF && octet == 0xD8) { dansImage = true; courante.reset(); courante.write(0xFF); courante.write(0xD8) }
                } else {
                    courante.write(octet)
                    if (precedent == 0xFF && octet == 0xD9) {
                        dansImage = false
                        val octets = courante.toByteArray()
                        montrer(BitmapFactory.decodeByteArray(octets, 0, octets.size))
                    } else if (courante.size() > TAILLE_IMAGE_MAX) {
                        dansImage = false                               // image démesurée ou flux abîmé : on attend la suivante
                    }
                }
                precedent = octet
            }
        } finally {
            c.disconnect()
        }
        if (!Thread.currentThread().isInterrupted) principal.post { enDirect = false; dire(getString(R.string.direct_termine)) }
    }

    /** Affiche une image reçue (appelée depuis le fil de lecture). */
    private fun montrer(bitmap: Bitmap?) {
        if (bitmap == null) return
        derniereImage = bitmap
        principal.post {
            image.setImageBitmap(bitmap)
            if (!enDirect || largeurVideo != bitmap.width) {
                enDirect = true; largeurVideo = bitmap.width; hauteurVideo = bitmap.height
                dire(texteEnDirect())
            }
        }
    }

    // ------------------------------------------------------------------ image affichée, capture, enregistrement
    /** Copie de l'image affichée en ce moment (largeur limitée à `largeurMax`), ou null si rien n'est encore affiché. */
    private fun imageActuelle(largeurMax: Int): Bitmap? {
        if (!enDirect) return null
        return try {
            if (type == "rtsp" || type == "hls") {
                if (largeurVideo <= 0 || !video.isAvailable) return null
                val l = minOf(largeurVideo, largeurMax)
                video.getBitmap(l, (l.toLong() * hauteurVideo / largeurVideo).toInt().coerceAtLeast(1))
            } else {
                val b = derniereImage ?: return null
                if (b.width <= largeurMax) b else Bitmap.createScaledBitmap(b, largeurMax, (largeurMax.toLong() * b.height / b.width).toInt().coerceAtLeast(1), true)
            }
        } catch (e: OutOfMemoryError) {
            null
        }
    }

    /** Garde l'image affichée dans le stockage ; `annoncer` = afficher le résultat par un message (capture manuelle). */
    private fun garder(typeJournal: String, texte: String, confiance: Double?, annoncer: Boolean) {
        val bitmap = imageActuelle(1920)
        if (bitmap == null) {
            if (annoncer) Toast.makeText(this, R.string.direct_rien_a_capturer, Toast.LENGTH_SHORT).show()
            return
        }
        travail.execute {
            val jpeg = ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray()
            val r = try { Stockage.enregistrer(applicationContext, cameraId, nom, typeJournal, texte, confiance, jpeg) } catch (e: Exception) { null }
            principal.post {
                if (isFinishing || isDestroyed) return@post
                if (r == null) {
                    Toast.makeText(this, R.string.direct_image_non_gardee, Toast.LENGTH_LONG).show()
                    return@post
                }
                afficherEspace(r.bilan)
                if (!r.gardee) {
                    // Espace plein et réglage « arrêter » : on le dit, et l'enregistrement continu s'arrête
                    Toast.makeText(this, R.string.stockage_plein_arret, Toast.LENGTH_LONG).show()
                    if (enregistrement) basculerEnregistrement()
                } else if (annoncer) {
                    Toast.makeText(this, getString(R.string.direct_image_gardee, r.bilan.restantPct), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun capturer() {
        Toast.makeText(this, R.string.direct_capture_en_cours, Toast.LENGTH_SHORT).show()
        garder("capture", getString(R.string.journal_capture), null, annoncer = true)
    }

    private fun basculerEnregistrement() {
        enregistrement = !enregistrement
        boutonEnregistrer.setText(if (enregistrement) R.string.direct_arreter else R.string.direct_enregistrer)
        principal.removeCallbacks(tacheEnregistrement)
        if (enregistrement) {
            Toast.makeText(this, R.string.direct_enregistrement_demarre, Toast.LENGTH_SHORT).show()
            principal.post(tacheEnregistrement)
        } else if (!isFinishing) {
            Toast.makeText(this, R.string.direct_enregistrement_arrete, Toast.LENGTH_SHORT).show()
        }
    }

    /** Enregistrement : une image toutes les 5 secondes. */
    private val tacheEnregistrement = object : Runnable {
        override fun run() {
            if (!enregistrement) return
            garder("capture", getString(R.string.journal_enregistrement), null, annoncer = false)
            principal.postDelayed(this, 5000)
        }
    }

    /** Ligne « Stockage : … libres » (lue dans le stockage si aucun bilan n'est fourni). */
    private fun afficherEspace(bilan: PolitiqueStockage.Bilan?) {
        if (bilan == null) {
            travail.execute {
                val b = try { Stockage.bilanActuel(applicationContext) } catch (e: Exception) { null }
                if (b != null) principal.post { if (!isDestroyed) afficherEspace(b) }
            }
            return
        }
        val mo = bilan.restant / PolitiqueStockage.MO
        espace.text = when (bilan.niveau) {
            PolitiqueStockage.Niveau.OK -> getString(R.string.direct_espace_ok, mo, bilan.restantPct)
            PolitiqueStockage.Niveau.ALERTE -> getString(R.string.direct_espace_alerte, mo, bilan.restantPct)
            PolitiqueStockage.Niveau.PLEIN -> getString(R.string.direct_espace_plein)
        }
        espace.setTextColor(if (bilan.niveau == PolitiqueStockage.Niveau.OK) Color.WHITE else ContextCompat.getColor(this, R.color.vigie_ambre))
    }

    // ------------------------------------------------------------------ visages : une analyse par seconde
    private val tic = object : Runnable {
        override fun run() {
            analyserVisages()
            principal.postDelayed(this, 1000)
        }
    }

    private fun analyserVisages() {
        val d = detecteur ?: return
        if (analyseEnCours) return                                    // l'analyse précédente n'est pas finie : on saute ce tour
        val bitmap = imageActuelle(640) ?: return
        analyseEnCours = true
        d.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { visages ->
                if (isFinishing || isDestroyed) return@addOnSuccessListener
                val n = visages.size
                if (enDirect) dire(if (n > 0) resources.getQuantityString(R.plurals.direct_visages, n, n) else texteEnDirect())
                if (filtre.observer(n, System.currentTimeMillis())) {
                    garder("visage", resources.getQuantityString(R.plurals.journal_visages, n, n), null, annoncer = false)
                }
            }
            .addOnCompleteListener { analyseEnCours = false }
    }

    companion object {
        const val CLE_CAMERA_ID = "camera_id"
        const val CLE_NOM = "nom"
        const val CLE_TYPE = "type"
        const val CLE_ADRESSE = "adresse"
        const val CLE_UTILISATEUR = "utilisateur"
        const val CLE_MOT_DE_PASSE = "mot_de_passe"
        const val CLE_VISAGES = "visages"
        const val CLE_PILOTAGE_SERVICE = "pilotage_service"
        const val CLE_PILOTAGE_JETON = "pilotage_jeton"
        const val CLE_PILOTAGE_POSITIONS = "pilotage_positions"

        /** Types de flux lisibles par le téléphone : vidéo RTSP, vidéo HLS, suite d'images MJPEG, image fixe. */
        val TYPES = setOf("rtsp", "hls", "mjpeg", "image")

        private const val TAILLE_IMAGE_MAX = 8_000_000
    }
}
