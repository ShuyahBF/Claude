package com.ouoba.vigie

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.webkit.WebViewAssetLoader
import java.io.ByteArrayInputStream
import java.io.FileInputStream
import org.json.JSONObject

/**
 * ÉCRAN PRINCIPAL : le site de Vigie, affiché en plein écran dans une fenêtre web intégrée (WebView).
 *
 * Pour un développeur WinDev : c'est une fenêtre qui ne contient qu'un champ « navigateur ». Deux modes :
 *  - MODE PASSERELLE (une adresse est enregistrée) : le site vient de la passerelle ; il reste toujours à jour,
 *    rien à réinstaller sur le téléphone quand le site change ;
 *  - MODE AUTONOME (aucune adresse enregistrée : c'est le cas à l'installation) : on affiche le site LOCAL embarqué dans
 *    l'application (dossier assets/autonome). Le téléphone fait tout lui-même : fiches des caméras, recherche sur le Wi-Fi,
 *    direct, images gardées et gestion du stockage (voir Autonome, DirectActivity, Stockage). Aucune passerelle à installer.
 *    Ce site est servi sur https://appassets.androidplatform.net (domaine virtuel, via WebViewAssetLoader) ; il ne peut joindre
 *    AUCUN réseau lui-même : tout passe par les fonctions de l'application (window.VigieAndroid.appeler).
 *    (Dans le code, ce mode garde son ancien nom « modeDecouverte » : avant la version 2.0, le site local était une démonstration.)
 *
 * Règles de cet écran :
 *  - une adresse est facultative : « Changer L'adresse » (ou le site, via le pont) ouvre l'écran « Adresse De La Passerelle » ;
 *    une adresse validée recharge le site de la passerelle ; « quitterLaPasserelle » retire l'adresse et revient au mode découverte ;
 *  - mode passerelle : seules les pages de la passerelle se chargent ici ; tout autre lien s'ouvre dans le navigateur du téléphone ;
 *  - mode découverte : seul le site local se charge ; un lien vers l'extérieur (touché par l'utilisateur) s'ouvre dans le navigateur, le reste est bloqué ;
 *  - bouton Retour = page précédente du site ; à la première page, il quitte l'application ;
 *  - la page principale ne se charge pas → écran natif (« Passerelle injoignable », ou « Mode découverte indisponible ») ;
 *  - le site peut appeler window.VigieAndroid (voir PontVigie), seulement depuis une origine autorisée
 *    (adresse enregistrée en mode passerelle ; site local en mode découverte).
 */
class MainActivity : AppCompatActivity() {
    // Les éléments de l'écran (reliés dans onCreate)
    private lateinit var web: WebView
    private lateinit var progression: ProgressBar
    private lateinit var ecranErreur: View
    private lateinit var detailErreur: TextView

    // Adresse enregistrée de la passerelle (ex. « http://192.168.1.20:8000 ») ; texte vide en mode découverte
    private var adresse: String = ""

    // Page d'accueil à charger : le site de la passerelle, ou la page du mode découverte
    private var pageAccueil: String = ""

    /**
     * Vrai quand l'application n'a PAS d'adresse et affiche le site LOCAL du mode découverte. Fixé une fois dans onCreate
     * (tout changement de mode relance l'écran). Lu par le pont et par le filtre réseau depuis d'AUTRES fils : d'où @Volatile.
     */
    @Volatile
    var modeDecouverte = false
        private set

    // Sert les fichiers embarqués (assets) sous https://appassets.androidplatform.net/assets/… sans jamais utiliser « file:// »
    private lateinit var chargeurAssets: WebViewAssetLoader

    // Vrai si le chargement en cours de la page principale a échoué
    private var erreurPagePrincipale = false

    // Adresse de la page qui n'a pas pu se charger : c'est elle que « Réessayer » recharge
    private var adresseEnEchec: String? = null

    // Vrai entre l'appui sur « Réessayer » et la fin du chargement : sert à afficher le toast de résultat
    private var nouvelleTentative = false

    // Vrai si la page affichée vient d'une origine autorisée à utiliser le pont : la passerelle enregistrée (mode passerelle)
    // ou le site local (mode découverte). Lu par le pont JavaScript depuis un AUTRE fil,
    // d'où « @Volatile » (la valeur écrite par un fil est vue tout de suite par l'autre).
    @Volatile
    private var pageAutorisee = false

    // Choix d'un fichier demandé par une page du site (bouton « Parcourir… ») : la réponse du sélecteur d'Android est rendue à la page
    private var choixFichier: ValueCallback<Array<Uri>>? = null
    private val selecteurFichier = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { resultat ->
        choixFichier?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(resultat.resultCode, resultat.data))
        choixFichier = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 1. Mode : avec une adresse enregistrée, le site de la passerelle ; sans adresse, le mode découverte (jamais d'écran bloquant)
        val adresseEnregistree = Reglages.adresse(this)
        modeDecouverte = adresseEnregistree == null
        adresse = adresseEnregistree.orEmpty()
        pageAccueil = adresseEnregistree ?: Reglages.PAGE_DECOUVERTE

        // 2. Charger le dessin de l'écran et relier les éléments
        setContentView(R.layout.activity_main)
        ajusterAuxBarresDuTelephone()
        web = findViewById(R.id.web)
        progression = findViewById(R.id.progression)
        ecranErreur = findViewById(R.id.ecranErreur)
        detailErreur = findViewById(R.id.detailErreur)
        if (modeDecouverte) {
            // Écran d'erreur du mode découverte : le site local est absent de cette version de l'application
            findViewById<TextView>(R.id.titreErreur).setText(R.string.titre_decouverte_absente)
            detailErreur.setText(R.string.detail_decouverte_absente)
            findViewById<TextView>(R.id.boutonChangerAdresse).setText(R.string.bouton_saisir_adresse)
        } else {
            detailErreur.text = getString(R.string.detail_injoignable, adresse)
        }

        // 3. Les deux boutons de l'écran d'erreur
        findViewById<View>(R.id.boutonReessayer).setOnClickListener { reessayer() }
        findViewById<View>(R.id.boutonChangerAdresse).setOnClickListener { ouvrirEcranAdresse() }

        // 4. Régler la fenêtre web, puis charger le site
        preparerFenetreWeb()
        preparerBoutonRetour()
        // Après un arrêt de l'application par Android (mémoire), on retrouve la page où l'on était (si le mode n'a pas changé) ;
        // sinon on charge l'accueil du site.
        // (La rotation du téléphone, elle, ne recrée pas l'écran : voir « configChanges » dans AndroidManifest.xml.)
        val memeMode = savedInstanceState?.getBoolean(CLE_MODE_DECOUVERTE) == modeDecouverte
        if (savedInstanceState == null || !memeMode || web.restoreState(savedInstanceState) == null) {
            web.loadUrl(pageAccueil)
        }
    }

    /**
     * Depuis Android 15, l'écran s'étend sous la barre d'état et la barre de navigation du téléphone.
     * On ajoute des marges intérieures de la taille de ces barres (et du clavier quand il est ouvert) : le site n'est jamais caché dessous,
     * et le fond nuit pétrole de l'écran colore les barres.
     */
    private fun ajusterAuxBarresDuTelephone() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val racine = findViewById<View>(R.id.racine)
        // Pictogrammes clairs dans les barres (elles sont sombres)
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

    /** Réglages de la fenêtre web : ce que le site a le droit de faire, et ce que l'application fait à chaque événement. */
    // Le site de la passerelle a besoin de JavaScript (c'est une application React) : l'avertissement d'Android est donc sans objet ici.
    @SuppressLint("SetJavaScriptEnabled")
    private fun preparerFenetreWeb() {
        web.settings.apply {
            // JavaScript : indispensable au site
            javaScriptEnabled = true
            // Stockage du navigateur (localStorage) : le site y garde par exemple la session ouverte
            domStorageEnabled = true
            // Contenu mixte : mode « compatible » pour le site de la passerelle (une page peut afficher des images ou des flux de caméras en http) ;
            // jamais en mode découverte (site local en https, aucun contenu externe)
            mixedContentMode = if (modeDecouverte) WebSettings.MIXED_CONTENT_NEVER_ALLOW else WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            // Les flux vidéo des caméras peuvent démarrer sans que l'utilisateur ait à toucher l'écran
            mediaPlaybackRequiresUserGesture = false
            // La page s'adapte à la largeur du téléphone
            useWideViewPort = true
            loadWithOverviewMode = true
            // Le site n'a pas à lire les fichiers du téléphone par des adresses « file:// »
            allowFileAccess = false
            allowContentAccess = false
        }

        // Le pont window.VigieAndroid. Il est posé une fois pour toutes, mais chaque fonction vérifie
        // « pageAutorisee » : il ne répond QUE si la page affichée vient de l'adresse enregistrée (ou du site local en mode découverte).
        web.addJavascriptInterface(PontVigie(this) { pageAutorisee }, "VigieAndroid")

        // Chargeur des fichiers embarqués : « https://appassets.androidplatform.net/assets/demo/index.html » lit le fichier assets/demo/index.html
        chargeurAssets = WebViewAssetLoader.Builder()
            .setDomain(Reglages.DOMAINE_DECOUVERTE)
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            // Mode autonome : « /captures/12.jpg » = l'image n° 12 gardée par Vigie (mémoire interne ou carte SD)
            .addPathHandler("/captures/") { chemin ->
                val id = Regex("^(\\d{1,18})\\.jpg$").find(chemin)?.groupValues?.get(1)?.toLongOrNull()
                val fichier = id?.let { Stockage.fichier(applicationContext, it) }
                if (fichier == null) null else try {
                    WebResourceResponse("image/jpeg", null, FileInputStream(fichier))
                } catch (e: Exception) {
                    null
                }
            }
            .build()

        // --- Événements de navigation (quelle page charger, erreurs de chargement) ---
        web.webViewClient = object : WebViewClient() {
            /** Appelée avant de suivre un lien. Rendre « true » = « je m'en occupe, ne charge pas cette page ici ». */
            override fun shouldOverrideUrlLoading(vue: WebView, demande: WebResourceRequest): Boolean {
                val cible = demande.url
                // MODE DÉCOUVERTE : seul le site local se charge. Un lien vers l'extérieur ne s'ouvre (dans le navigateur) que
                // si l'utilisateur l'a touché et que c'est un lien web ; tout le reste est bloqué.
                if (modeDecouverte) {
                    if (Reglages.estDeLaDecouverte(cible.toString())) return false
                    val prefixe = cible.scheme?.lowercase()
                    if (demande.isForMainFrame && demande.hasGesture() && (prefixe == "http" || prefixe == "https")) ouvrirHorsApplication(cible)
                    return true
                }
                // MODE PASSERELLE : le site local (domaine virtuel) n'a rien à faire ici
                if (Reglages.estDeLaDecouverte(cible.toString())) return true
                // Page de la passerelle : elle se charge normalement dans la fenêtre
                if (Reglages.estDeLaPasserelle(this@MainActivity, cible.toString())) return false
                // Contenu intégré dans une page (cadre) : on laisse faire, il ne remplace pas la page principale
                if (!demande.isForMainFrame) return false
                // Tout autre lien (autre site, tel:, mailto:…) : il s'ouvre dans l'application du téléphone prévue pour lui
                ouvrirHorsApplication(cible)
                return true
            }

            /**
             * Filtre RÉSEAU : appelée pour chaque ressource demandée par la page (script, image, appel du site…), sur un fil secondaire.
             *  - mode découverte : les fichiers du domaine virtuel sont lus dans les assets de l'application ; TOUTE autre requête est
             *    refusée (403) : le site local ne peut joindre aucun réseau ;
             *  - mode passerelle : le domaine virtuel est refusé (le site local n'est pas servi) ; le reste suit son cours normal.
             */
            override fun shouldInterceptRequest(vue: WebView, demande: WebResourceRequest): WebResourceResponse? {
                val domaineLocal = demande.url.host.equals(Reglages.DOMAINE_DECOUVERTE, ignoreCase = true)
                if (modeDecouverte) {
                    if (domaineLocal && demande.url.scheme.equals("https", ignoreCase = true)) {
                        // Fichier introuvable dans les assets (mode découverte non construit) : réponse 404
                        return chargeurAssets.shouldInterceptRequest(demande.url) ?: reponseVide(404, "Not Found")
                    }
                    return reponseVide(403, "Forbidden")
                }
                if (domaineLocal) return reponseVide(403, "Forbidden")
                return super.shouldInterceptRequest(vue, demande)
            }

            /** Une page commence à se charger. */
            override fun onPageStarted(vue: WebView, url: String?, icone: Bitmap?) {
                // Le pont n'est utilisable que si cette page vient d'une origine autorisée (passerelle enregistrée, ou site local en mode découverte)
                pageAutorisee = if (modeDecouverte) Reglages.estDeLaDecouverte(url) else Reglages.estDeLaPasserelle(this@MainActivity, url)
                erreurPagePrincipale = false
                progression.progress = 0
                progression.visibility = View.VISIBLE
            }

            /** Un élément n'a pas pu être chargé. Seule l'erreur de la PAGE PRINCIPALE compte (pas une image ou un flux manquant). */
            override fun onReceivedError(vue: WebView, demande: WebResourceRequest, erreur: WebResourceError) {
                if (!demande.isForMainFrame) return
                erreurPagePrincipale = true
                adresseEnEchec = demande.url.toString()
                afficherEcranErreur(true)
            }

            /**
             * Réponse d'erreur HTTP (404…). En mode découverte, la page principale vient des assets de l'application :
             * un 404 signifie que le mode découverte n'a pas été construit dans cette version, d'où l'écran d'erreur.
             * (En mode passerelle, le comportement habituel est conservé : seules les erreurs réseau comptent.)
             */
            override fun onReceivedHttpError(vue: WebView, demande: WebResourceRequest, reponse: WebResourceResponse) {
                if (modeDecouverte && demande.isForMainFrame && reponse.statusCode >= 400) {
                    erreurPagePrincipale = true
                    adresseEnEchec = demande.url.toString()
                    afficherEcranErreur(true)
                }
            }

            /** Le chargement de la page est terminé (réussi ou non). */
            override fun onPageFinished(vue: WebView, url: String?) {
                progression.visibility = View.GONE
                // Page chargée sans erreur : on montre le site (et on cache l'écran « Passerelle injoignable » s'il était affiché)
                if (!erreurPagePrincipale) {
                    adresseEnEchec = null
                    afficherEcranErreur(false)
                }
                // Après un appui sur « Réessayer » : toast de résultat (jamais d'actualisation silencieuse)
                if (nouvelleTentative) {
                    nouvelleTentative = false
                    Toast.makeText(
                        this@MainActivity,
                        when {
                            modeDecouverte -> if (erreurPagePrincipale) R.string.decouverte_toujours_absente else R.string.decouverte_chargee
                            else -> if (erreurPagePrincipale) R.string.toujours_injoignable else R.string.passerelle_retrouvee
                        },
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }

        // --- Événements de la page elle-même (avancement du chargement, choix d'un fichier) ---
        web.webChromeClient = object : WebChromeClient() {
            /** Avancement du chargement, de 0 à 100 : il fait avancer la fine barre en haut de l'écran. */
            override fun onProgressChanged(vue: WebView, pourcentage: Int) {
                progression.progress = pourcentage
            }

            /** Une page demande un fichier (bouton « Parcourir… ») : on ouvre le sélecteur de fichiers d'Android (aucune autorisation requise). */
            override fun onShowFileChooser(
                vue: WebView,
                reponse: ValueCallback<Array<Uri>>,
                parametres: FileChooserParams,
            ): Boolean {
                // Une demande précédente restée sans réponse est annulée
                choixFichier?.onReceiveValue(null)
                choixFichier = reponse
                return try {
                    selecteurFichier.launch(parametres.createIntent())
                    true
                } catch (e: Exception) {
                    // Aucun sélecteur de fichiers sur ce téléphone : on répond « rien choisi » à la page
                    choixFichier = null
                    reponse.onReceiveValue(null)
                    true
                }
            }
        }
    }

    /** Bouton Retour du téléphone : page précédente du site s'il y en a une ; sinon on quitte l'application. */
    private fun preparerBoutonRetour() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val siteAffiche = ecranErreur.visibility != View.VISIBLE
                if (siteAffiche && web.canGoBack()) {
                    web.goBack()
                } else {
                    finish()
                }
            }
        })
    }

    /** Fabrique une réponse HTTP sans contenu (code d'erreur donné) : sert à refuser ou à déclarer introuvable une requête. */
    private fun reponseVide(code: Int, message: String) =
        WebResourceResponse("text/plain", "utf-8", code, message, emptyMap(), ByteArrayInputStream(ByteArray(0)))

    /** Affiche (ou cache) l'écran natif d'erreur (« Passerelle injoignable » ou « Mode découverte indisponible ») ; la fenêtre web est cachée pendant ce temps. */
    private fun afficherEcranErreur(visible: Boolean) {
        ecranErreur.visibility = if (visible) View.VISIBLE else View.GONE
        web.visibility = if (visible) View.INVISIBLE else View.VISIBLE
    }

    /** Bouton « Réessayer » : toast « … en cours », puis nouveau chargement de la page qui avait échoué (ou de l'accueil). */
    private fun reessayer() {
        Toast.makeText(this, R.string.nouvelle_tentative, Toast.LENGTH_SHORT).show()
        nouvelleTentative = true
        web.loadUrl(adresseEnEchec ?: pageAccueil)
    }

    /**
     * Rend au site local le résultat d'un appel window.VigieAndroid.appeler (voir PontVigie.appeler) : on exécute dans la page
     * window.__vigieNatif(numéro, réussi, résultat). Le résultat est passé comme un TEXTE JavaScript échappé (JSONObject.quote),
     * jamais comme du code. Appelable depuis n'importe quel fil.
     */
    fun repondreAuSite(numero: String, reussi: Boolean, resultat: String) {
        runOnUiThread {
            if (isFinishing || isDestroyed || !::web.isInitialized || !modeDecouverte || !pageAutorisee) return@runOnUiThread
            web.evaluateJavascript("window.__vigieNatif&&window.__vigieNatif(${JSONObject.quote(numero)},$reussi,${JSONObject.quote(resultat)})", null)
        }
    }

    /** Ouvre l'écran « Adresse De La Passerelle » (bouton « Changer L'adresse », ou window.VigieAndroid.changerAdresse() depuis le site). */
    fun ouvrirEcranAdresse() {
        startActivity(Intent(this, AdresseActivity::class.java))
    }

    /** Ouvre l'écran « mode caméra » (window.VigieAndroid.ouvrirModeCamera() depuis le site). Il exige une adresse enregistrée. */
    fun ouvrirModeCamera() {
        if (isFinishing || isDestroyed) return
        if (Reglages.adresse(this) == null) {
            Toast.makeText(this, R.string.camera_adresse_manquante, Toast.LENGTH_LONG).show()
            return
        }
        startActivity(Intent(this, CameraActivity::class.java))
    }

    /**
     * Retire l'adresse de la passerelle et revient au mode découverte (window.VigieAndroid.quitterLaPasserelle() depuis le site).
     * L'envoi de la caméra en cours (qui visait cette passerelle) est arrêté. L'écran est relancé de zéro : il charge alors le site local.
     */
    fun quitterLaPasserelle() {
        if (isFinishing || isDestroyed || modeDecouverte) return
        Reglages.effacerAdresse(this)
        try { stopService(Intent(this, EnvoiCameraService::class.java)) } catch (e: Exception) { /* sans importance */ }
        Toast.makeText(this, R.string.retour_decouverte, Toast.LENGTH_LONG).show()
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        finish()
    }

    /** Ouvre un lien HORS de l'application : navigateur pour un site, composeur pour « tel: », messagerie pour « mailto: »… */
    private fun ouvrirHorsApplication(cible: Uri) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, cible).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            // Aucune application du téléphone ne sait ouvrir ce lien
            Toast.makeText(this, R.string.aucune_application_lien, Toast.LENGTH_SHORT).show()
        }
    }

    /** Android s'apprête à mettre l'application de côté : on note où en est la fenêtre web, pour la retrouver ensuite. */
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        // On note aussi le mode : l'état de la fenêtre web n'est repris que dans le même mode
        outState.putBoolean(CLE_MODE_DECOUVERTE, modeDecouverte)
        if (::web.isInitialized) web.saveState(outState)
    }

    /** Fermeture de l'écran : libérer proprement la fenêtre web (elle consomme beaucoup de mémoire). */
    override fun onDestroy() {
        if (::web.isInitialized) {
            choixFichier?.onReceiveValue(null)
            choixFichier = null
            web.stopLoading()
            web.removeJavascriptInterface("VigieAndroid")
            (web.parent as? ViewGroup)?.removeView(web)
            web.destroy()
        }
        super.onDestroy()
    }

    private companion object {
        // Nom sous lequel le mode (passerelle / découverte) est gardé dans l'état sauvegardé de l'écran
        const val CLE_MODE_DECOUVERTE = "mode_decouverte"
    }
}
