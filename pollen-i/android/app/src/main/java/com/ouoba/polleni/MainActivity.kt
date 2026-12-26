package com.ouoba.polleni

import android.Manifest
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.fragment.app.FragmentActivity
import androidx.webkit.WebViewAssetLoader
import java.io.ByteArrayInputStream

/**
 * L'unique écran : le site de Pollen-i, embarqué dans l'application, affiché dans une fenêtre web (WebView).
 * Pour un développeur WinDev : une fenêtre qui ne contient qu'un champ « navigateur ».
 * Aucune autorisation Internet : tout reste sur le téléphone.
 */
class MainActivity : FragmentActivity() {
    private lateinit var web: WebView
    private val notifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(etat: Bundle?) {
        super.onCreate(etat)
        web = WebView(this)
        setContentView(web)
        // Ne pas dessiner sous la barre d'état, la barre de navigation ni le clavier
        ViewCompat.setOnApplyWindowInsetsListener(web) { vue, marges ->
            val m = marges.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            (vue.parent as android.view.View).updatePadding(m.left, m.top, m.right, m.bottom)
            marges
        }
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true          // les données de l'apprenant (localStorage)
        web.settings.allowFileAccess = false
        val chargeur = WebViewAssetLoader.Builder().addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this)).build()
        web.webViewClient = object : WebViewClient() {
            // Seuls les fichiers embarqués sont servis ; toute autre adresse reçoit une réponse vide
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse =
                chargeur.shouldInterceptRequest(request.url) ?: WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                request.url.host != WebViewAssetLoader.DEFAULT_DOMAIN
        }
        web.webChromeClient = WebChromeClient()
        web.addJavascriptInterface(Pont(), "PolleniAndroid")
        if (etat == null || web.restoreState(etat) == null) web.loadUrl("https://${WebViewAssetLoader.DEFAULT_DOMAIN}/assets/site/index.html")
    }

    override fun onSaveInstanceState(etat: Bundle) { super.onSaveInstanceState(etat); web.saveState(etat) }

    /** Fonctions d'Android que le site peut appeler (window.PolleniAndroid). */
    inner class Pont {
        @JavascriptInterface
        fun biometriePossible(): Boolean =
            BiometricManager.from(this@MainActivity).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS

        /** Affiche la demande d'empreinte ; en cas de réussite, prévient le site. */
        @JavascriptInterface
        fun demanderBiometrie() = runOnUiThread {
            val rappel = object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    web.evaluateJavascript("window.__polleniBiometrie && window.__polleniBiometrie()", null)
                }
            }
            BiometricPrompt(this@MainActivity, ContextCompat.getMainExecutor(this@MainActivity), rappel).authenticate(
                BiometricPrompt.PromptInfo.Builder().setTitle("Ouvrir Pollen-i").setNegativeButtonText("Utiliser le mot de passe")
                    .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK).build()
            )
        }

        /** Garde la liste des rappels de la semaine et arme le prochain. */
        @JavascriptInterface
        fun programmerRappels(json: String) {
            getSharedPreferences(Rappels.FICHIER, Context.MODE_PRIVATE).edit().putString(Rappels.LISTE, json).apply()
            Rappels.programmer(this@MainActivity)
            if (Build.VERSION.SDK_INT >= 33 && json != "[]") runOnUiThread { notifications.launch(Manifest.permission.POST_NOTIFICATIONS) }
        }
    }
}
