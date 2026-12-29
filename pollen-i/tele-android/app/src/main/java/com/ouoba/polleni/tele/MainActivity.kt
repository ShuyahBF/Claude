package com.ouoba.polleni.tele

import android.annotation.SuppressLint
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Rational
import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Pollen-i Télé : une seule fenêtre, qui affiche la télé de Pollen-i (page servie par SAWALI).
 * La télécommande pilote la page (flèches, OK, Retour) ; sans réseau, un message et un bouton « Réessayer ».
 */
class MainActivity : Activity() {
    private lateinit var page: WebView
    private lateinit var panne: LinearLayout
    private val adresse get() = Regles.adresse(BuildConfig.ADRESSE, BuildConfig.VERSION_NAME)

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(etat: Bundle?) {
        super.onCreate(etat)
        // L'écran reste allumé pendant les révisions
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // La page de la télé : scripts et mémoire locale (le code de la télé y est gardé)
        page = WebView(this).apply {
            setBackgroundColor(Color.parseColor("#0A1E3D"))
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            // Pont vers la page : son bouton « Quitter » ferme l'application (la page ne peut rien demander d'autre)
            addJavascriptInterface(object {
                @JavascriptInterface fun quitter() { runOnUiThread { finish() } }

                // Petite fenêtre (image dans l'image) : Pollen-i reste visible dans un coin pendant qu'on regarde autre chose
                @JavascriptInterface fun peutPip() = peutPip
                @JavascriptInterface fun pip() { runOnUiThread { reduire() } }

                // Démarrage automatique à l'allumage de la télé
                @JavascriptInterface fun demarrageAuto() = Demarrage.voulu(this@MainActivity)
                @JavascriptInterface fun definirDemarrageAuto(oui: Boolean): String {
                    Demarrage.definir(this@MainActivity, oui)
                    if (!oui || Regles.demarragePossible(Build.VERSION.SDK_INT, Demarrage.autorise(this@MainActivity))) return "ok"
                    // Android 10 et suivants : il faut l'autorisation « afficher par-dessus » ; on ouvre son réglage
                    val ouvert = runCatching {
                        startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                    }.isSuccess
                    return if (ouvert) "autorisation" else "impossible"
                }
            }, "PolleniTele")
            webViewClient = object : WebViewClient() {
                // Aucune autre adresse que la télé de Pollen-i
                override fun shouldOverrideUrlLoading(vue: WebView, demande: WebResourceRequest) =
                    !Regles.permise(demande.url.toString(), BuildConfig.ADRESSE)

                // Page principale injoignable : on le dit, avec « Réessayer »
                override fun onReceivedError(vue: WebView, demande: WebResourceRequest, erreur: WebResourceError) {
                    if (demande.isForMainFrame) montrerPanne(true)
                }
            }
        }

        // Le message de panne, par-dessus la page
        val texte = TextView(this).apply {
            text = "Pas de connexion Internet.\nVérifiez le réseau de la télé, puis réessayez."
            setTextColor(Color.WHITE); textSize = 26f; gravity = Gravity.CENTER
        }
        val essai = Button(this).apply {
            text = "↻  Réessayer"; textSize = 22f
            setOnClickListener { montrerPanne(false); page.loadUrl(adresse) }
        }
        panne = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#0A1E3D")); visibility = View.GONE
            addView(texte)
            addView(essai, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = 48 })
        }
        setContentView(FrameLayout(this).apply { addView(page); addView(panne) })

        if (etat == null) page.loadUrl(adresse) else page.restoreState(etat)
        page.requestFocus()
    }

    /** La télé sait-elle afficher une application en petite fenêtre ? (Android 8 au moins, et pas toutes les télés) */
    private val peutPip get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)

    /** Passe en petite fenêtre, au format de l'écran (16 / 9). */
    private fun reduire() {
        if (!peutPip) return
        runCatching { enterPictureInPictureMode(PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build()) }
    }

    private fun montrerPanne(oui: Boolean) {
        panne.visibility = if (oui) View.VISIBLE else View.GONE
        if (oui) panne.getChildAt(1).requestFocus() else page.requestFocus()
    }

    override fun onSaveInstanceState(etat: Bundle) { super.onSaveInstanceState(etat); page.saveState(etat) }

    /** Télécommande : OK devient Entrée ; Retour ferme d'abord ce qui est ouvert dans la page, puis quitte l'application. */
    override fun dispatchKeyEvent(evenement: KeyEvent): Boolean {
        if (panne.visibility == View.VISIBLE) return super.dispatchKeyEvent(evenement)
        if (evenement.keyCode == KeyEvent.KEYCODE_BACK) {
            if (evenement.action == KeyEvent.ACTION_UP) page.evaluateJavascript("(window.retourTele && window.retourTele()) ? 1 : 0") { if (it != "1") finish() }
            return true
        }
        val code = Regles.touche(evenement.keyCode)
        return super.dispatchKeyEvent(if (code == evenement.keyCode) evenement else KeyEvent(evenement.downTime, evenement.eventTime, evenement.action, code, evenement.repeatCount, evenement.metaState))
    }
}
