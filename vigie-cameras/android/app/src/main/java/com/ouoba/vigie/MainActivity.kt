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

/**
 * ÉCRAN PRINCIPAL : le site de la passerelle Vigie, affiché en plein écran dans une fenêtre web intégrée (WebView).
 *
 * Pour un développeur WinDev : c'est une fenêtre qui ne contient qu'un champ « navigateur ». Le site reste toujours à jour
 * (il vient de la passerelle) : il n'y a rien à réinstaller sur le téléphone quand le site change.
 *
 * Règles de cet écran :
 *  - aucune adresse enregistrée → on ouvre l'écran « Adresse De La Passerelle » à la place ;
 *  - seules les pages de la passerelle se chargent ici ; tout autre lien s'ouvre dans le navigateur du téléphone ;
 *  - bouton Retour = page précédente du site ; à la première page, il quitte l'application ;
 *  - la page principale ne se charge pas → écran natif « Passerelle injoignable » (« Réessayer » / « Changer L'adresse ») ;
 *  - le site peut appeler window.VigieAndroid (voir PontVigie), seulement depuis l'adresse enregistrée.
 */
class MainActivity : AppCompatActivity() {
    // Les éléments de l'écran (reliés dans onCreate)
    private lateinit var web: WebView
    private lateinit var progression: ProgressBar
    private lateinit var ecranErreur: View
    private lateinit var detailErreur: TextView

    // Adresse enregistrée de la passerelle (ex. « http://192.168.1.20:8000 »)
    private var adresse: String = ""

    // Vrai si le chargement en cours de la page principale a échoué
    private var erreurPagePrincipale = false

    // Adresse de la page qui n'a pas pu se charger : c'est elle que « Réessayer » recharge
    private var adresseEnEchec: String? = null

    // Vrai entre l'appui sur « Réessayer » et la fin du chargement : sert à afficher le toast de résultat
    private var nouvelleTentative = false

    // Vrai si la page affichée vient de la passerelle enregistrée. Lu par le pont JavaScript depuis un AUTRE fil,
    // d'où « @Volatile » (la valeur écrite par un fil est vue tout de suite par l'autre).
    @Volatile
    private var pageDeLaPasserelle = false

    // Choix d'un fichier demandé par une page du site (bouton « Parcourir… ») : la réponse du sélecteur d'Android est rendue à la page
    private var choixFichier: ValueCallback<Array<Uri>>? = null
    private val selecteurFichier = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { resultat ->
        choixFichier?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(resultat.resultCode, resultat.data))
        choixFichier = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 1. Pas encore d'adresse : ouvrir l'écran de réglage À LA PLACE de celui-ci, et s'arrêter là
        val adresseEnregistree = Reglages.adresse(this)
        if (adresseEnregistree == null) {
            startActivity(Intent(this, AdresseActivity::class.java))
            finish()
            return
        }
        adresse = adresseEnregistree

        // 2. Charger le dessin de l'écran et relier les éléments
        setContentView(R.layout.activity_main)
        ajusterAuxBarresDuTelephone()
        web = findViewById(R.id.web)
        progression = findViewById(R.id.progression)
        ecranErreur = findViewById(R.id.ecranErreur)
        detailErreur = findViewById(R.id.detailErreur)
        detailErreur.text = getString(R.string.detail_injoignable, adresse)

        // 3. Les deux boutons de l'écran « Passerelle injoignable »
        findViewById<View>(R.id.boutonReessayer).setOnClickListener { reessayer() }
        findViewById<View>(R.id.boutonChangerAdresse).setOnClickListener { ouvrirEcranAdresse() }

        // 4. Régler la fenêtre web, puis charger le site
        preparerFenetreWeb()
        preparerBoutonRetour()
        // Après un arrêt de l'application par Android (mémoire), on retrouve la page où l'on était ; sinon on charge l'accueil du site.
        // (La rotation du téléphone, elle, ne recrée pas l'écran : voir « configChanges » dans AndroidManifest.xml.)
        if (savedInstanceState == null || web.restoreState(savedInstanceState) == null) {
            web.loadUrl(adresse)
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
            // Contenu mixte : mode « compatible » (une page peut afficher des images ou des flux de caméras en http)
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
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
        // « pageDeLaPasserelle » : il ne répond QUE si la page affichée vient de l'adresse enregistrée.
        web.addJavascriptInterface(PontVigie(this) { pageDeLaPasserelle }, "VigieAndroid")

        // --- Événements de navigation (quelle page charger, erreurs de chargement) ---
        web.webViewClient = object : WebViewClient() {
            /** Appelée avant de suivre un lien. Rendre « true » = « je m'en occupe, ne charge pas cette page ici ». */
            override fun shouldOverrideUrlLoading(vue: WebView, demande: WebResourceRequest): Boolean {
                val cible = demande.url
                // Page de la passerelle : elle se charge normalement dans la fenêtre
                if (Reglages.estDeLaPasserelle(this@MainActivity, cible.toString())) return false
                // Contenu intégré dans une page (cadre) : on laisse faire, il ne remplace pas la page principale
                if (!demande.isForMainFrame) return false
                // Tout autre lien (autre site, tel:, mailto:…) : il s'ouvre dans l'application du téléphone prévue pour lui
                ouvrirHorsApplication(cible)
                return true
            }

            /** Une page commence à se charger. */
            override fun onPageStarted(vue: WebView, url: String?, icone: Bitmap?) {
                // Le pont n'est utilisable que si cette page vient de la passerelle enregistrée
                pageDeLaPasserelle = Reglages.estDeLaPasserelle(this@MainActivity, url)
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
                        if (erreurPagePrincipale) R.string.toujours_injoignable else R.string.passerelle_retrouvee,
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

    /** Affiche (ou cache) l'écran natif « Passerelle injoignable » ; la fenêtre web est cachée pendant ce temps. */
    private fun afficherEcranErreur(visible: Boolean) {
        ecranErreur.visibility = if (visible) View.VISIBLE else View.GONE
        web.visibility = if (visible) View.INVISIBLE else View.VISIBLE
    }

    /** Bouton « Réessayer » : toast « … en cours », puis nouveau chargement de la page qui avait échoué (ou de l'accueil du site). */
    private fun reessayer() {
        Toast.makeText(this, R.string.nouvelle_tentative, Toast.LENGTH_SHORT).show()
        nouvelleTentative = true
        web.loadUrl(adresseEnEchec ?: adresse)
    }

    /** Ouvre l'écran « Adresse De La Passerelle » (bouton « Changer L'adresse », ou window.VigieAndroid.changerAdresse() depuis le site). */
    fun ouvrirEcranAdresse() {
        startActivity(Intent(this, AdresseActivity::class.java))
    }

    /** Ouvre l'écran « mode caméra » (window.VigieAndroid.ouvrirModeCamera() depuis le site). */
    fun ouvrirModeCamera() {
        if (isFinishing || isDestroyed) return
        startActivity(Intent(this, CameraActivity::class.java))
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
        // « ::web.isInitialized » : la fenêtre web n'existe pas si l'on est parti vers l'écran de l'adresse dès onCreate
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
}
