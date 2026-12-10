package com.ouoba.vigie

import android.webkit.JavascriptInterface

/**
 * PONT JavaScript : les fonctions de l'application que le SITE de la passerelle peut appeler.
 *
 * Dans une page du site, on écrit par exemple :
 *     if (window.VigieAndroid) { window.VigieAndroid.changerAdresse(); }
 *     const version = window.VigieAndroid.versionApplication();   // "1.0.0"
 * (« window.VigieAndroid » n'existe que dans l'application Android ; dans un navigateur ordinaire il est absent.)
 *
 * SÉCURITÉ : chaque fonction commence par vérifier que la page affichée vient bien de l'adresse ENREGISTRÉE de la passerelle
 * (« pageAutorisee »). Une page d'une autre origine qui appellerait le pont n'obtient rien.
 *
 * Seules les fonctions marquées @JavascriptInterface sont visibles du site.
 * Android les appelle sur un fil SECONDAIRE : pour toucher à l'écran, il faut repasser par le fil principal (runOnUiThread).
 *
 * @param ecran         l'écran principal (pour ouvrir l'écran de l'adresse)
 * @param pageAutorisee rend vrai si la page affichée en ce moment est une page de la passerelle enregistrée
 */
class PontVigie(
    private val ecran: MainActivity,
    private val pageAutorisee: () -> Boolean,
) {
    /** Ouvre l'écran « Adresse De La Passerelle » (pour changer de passerelle). */
    @JavascriptInterface
    fun changerAdresse() {
        if (!pageAutorisee()) return
        ecran.runOnUiThread { ecran.ouvrirEcranAdresse() }
    }

    /**
     * Ouvre l'écran « mode caméra » (le téléphone filme et envoie les images à la passerelle).
     * Depuis le site : window.VigieAndroid.ouvrirModeCamera()
     */
    @JavascriptInterface
    fun ouvrirModeCamera() {
        if (!pageAutorisee()) return
        ecran.runOnUiThread { ecran.ouvrirModeCamera() }
    }

    /** Rend le numéro de version de l'application (ex. « 1.0.0 ») ; texte vide pour une page non autorisée. */
    @JavascriptInterface
    fun versionApplication(): String {
        if (!pageAutorisee()) return ""
        return BuildConfig.VERSION_NAME
    }
}
