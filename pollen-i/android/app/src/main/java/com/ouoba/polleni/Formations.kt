package com.ouoba.polleni

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast

// ===== « Formations » : le Centre de formations de SAWALI dans un navigateur intégré (comme auRor) =====
// La connexion se fait sur le Centre lui-même (code WhatsApp). L'ouverture est réservée aux abonnés Pollen-i.

/** Seules les pages du Centre restent dans la fenêtre ; tout autre lien (WhatsApp…) s'ouvre dehors. */
fun resteDansLeCentre(adresse: Uri): Boolean =
    adresse.scheme == "https" && (adresse.host == "sawalismartsystems.com" || adresse.host?.endsWith(".sawalismartsystems.com") == true)

class EcranFormations : Activity() {
    private lateinit var page: WebView
    private lateinit var attente: ProgressBar
    private lateinit var racine: FrameLayout
    private lateinit var erreur: TextView
    private var pleinEcran: View? = null
    private var finPleinEcran: WebChromeClient.CustomViewCallback? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val d = resources.displayMetrics.density
        racine = FrameLayout(this)
        val colonne = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; fitsSystemWindows = true; setBackgroundColor(Color.rgb(10, 30, 61)) }

        // Barre du haut : revenir, actualiser, fermer (pictogramme et légende)
        val barre = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding((8 * d).toInt(), (4 * d).toInt(), (8 * d).toInt(), (4 * d).toInt()) }
        fun bouton(texte: String, action: () -> Unit) = Button(this, null, android.R.attr.borderlessButtonStyle).apply {
            text = texte; setTextColor(Color.WHITE); isAllCaps = false; setOnClickListener { action() }
        }
        barre.addView(bouton("← Retour") { reculer() }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        barre.addView(bouton("⟳ Actualiser") {
            Toast.makeText(this, "Actualisation en cours…", Toast.LENGTH_SHORT).show(); erreur.visibility = View.GONE; page.reload()
        }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        barre.addView(bouton("✕ Fermer") { finish() }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        colonne.addView(barre, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        attente = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        colonne.addView(attente, LinearLayout.LayoutParams(MATCH_PARENT, (4 * d).toInt()))

        page = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true                 // la session du Centre y est gardée
            settings.allowFileAccess = false
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    if (resteDansLeCentre(request.url)) return false
                    runCatching { startActivity(Intent(Intent.ACTION_VIEW, request.url)) }
                        .onFailure { Toast.makeText(this@EcranFormations, "Aucune application ne peut ouvrir ce lien", Toast.LENGTH_LONG).show() }
                    return true
                }
                override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                    if (request.isForMainFrame) erreur.visibility = View.VISIBLE
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView, pourcent: Int) {
                    attente.progress = pourcent
                    attente.visibility = if (pourcent < 100) View.VISIBLE else View.INVISIBLE
                }
                // Vidéo en plein écran
                override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                    pleinEcran = view; finPleinEcran = callback
                    view.setBackgroundColor(Color.BLACK)
                    racine.addView(view, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
                }
                override fun onHideCustomView() { quitterPleinEcran() }
            }
        }
        val zone = FrameLayout(this)
        zone.addView(page, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        erreur = TextView(this).apply {
            text = "Le Centre est injoignable.\nVérifiez votre connexion Internet puis touchez « Actualiser »."
            gravity = Gravity.CENTER; setTextColor(Color.BLACK); setBackgroundColor(Color.WHITE); textSize = 16f; visibility = View.GONE
        }
        zone.addView(erreur, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        colonne.addView(zone, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        racine.addView(colonne)
        setContentView(racine)

        if (savedInstanceState == null || page.restoreState(savedInstanceState) == null) page.loadUrl(ADRESSE)
    }

    private fun quitterPleinEcran() {
        pleinEcran?.let { racine.removeView(it) }
        pleinEcran = null
        finPleinEcran?.onCustomViewHidden()
        finPleinEcran = null
    }

    private fun reculer() {
        when {
            pleinEcran != null -> quitterPleinEcran()
            page.canGoBack() -> page.goBack()
            else -> finish()
        }
    }

    @Deprecated("Geste « retour » du téléphone")
    override fun onBackPressed() = reculer()

    override fun onSaveInstanceState(outState: Bundle) { super.onSaveInstanceState(outState); page.saveState(outState) }

    // Le temps passé en formation compte ; à l'heure de la pause, l'écran se ferme et Pollen-i affiche le décompte
    private val battement = android.os.Handler(android.os.Looper.getMainLooper())
    private val compter = object : Runnable {
        override fun run() {
            TempsEcran.battre(applicationContext)
            if (TempsEcran.restePause(applicationContext) > 0) finish() else battement.postDelayed(this, 5000)
        }
    }

    override fun onPause() { battement.removeCallbacks(compter); TempsEcran.quitter(applicationContext); page.onPause(); super.onPause() }          // le son s'arrête quand on quitte la page
    override fun onResume() { super.onResume(); page.onResume(); TempsEcran.entrer(applicationContext); compter.run() }
    override fun onDestroy() { page.destroy(); super.onDestroy() }

    companion object {
        const val ADRESSE = "https://sawalismartsystems.com/centre"
    }
}
