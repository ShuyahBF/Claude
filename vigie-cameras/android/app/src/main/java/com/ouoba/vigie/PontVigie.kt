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
 * SÉCURITÉ : chaque fonction commence par vérifier que la page affichée vient bien d'une origine autorisée (« pageAutorisee ») :
 * l'adresse ENREGISTRÉE de la passerelle, ou, en mode découverte, le site local https://appassets.androidplatform.net.
 * Une page d'une autre origine qui appellerait le pont n'obtient rien.
 *
 * Seules les fonctions marquées @JavascriptInterface sont visibles du site.
 * Android les appelle sur un fil SECONDAIRE : pour toucher à l'écran, il faut repasser par le fil principal (runOnUiThread).
 *
 * @param ecran         l'écran principal (pour ouvrir l'écran de l'adresse)
 * @param pageAutorisee rend vrai si la page affichée en ce moment est une page autorisée (passerelle enregistrée, ou site local du mode découverte)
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

    /** Rend vrai quand le site LOCAL du mode découverte est affiché (aucune passerelle) ; faux sur le site de la passerelle. */
    @JavascriptInterface
    fun modeDecouverte(): Boolean {
        if (!pageAutorisee()) return false
        return ecran.modeDecouverte
    }

    /**
     * Retire l'adresse de la passerelle enregistrée et recharge le site local du mode découverte.
     * Sans effet si l'application est déjà en mode découverte.
     */
    @JavascriptInterface
    fun quitterLaPasserelle() {
        if (!pageAutorisee()) return
        if (ecran.modeDecouverte) return
        ecran.runOnUiThread { ecran.quitterLaPasserelle() }
    }

    /**
     * MODE AUTONOME : appelle une fonction de l'application (recherche des caméras, direct, journal, stockage… voir Autonome).
     * Depuis le site : window.VigieAndroid.appeler("12", "stockage.etat", "{}") ; la réponse revient plus tard par
     * window.__vigieNatif("12", réussi, résultat en JSON) : le travail est fait sur un fil secondaire, l'écran ne se fige pas.
     * Réservé au site LOCAL embarqué dans l'application : le site d'une passerelle n'y a pas accès.
     */
    @JavascriptInterface
    fun appeler(numero: String, nom: String, json: String) {
        if (!pageAutorisee() || !ecran.modeDecouverte) return
        // Le numéro d'appel revient dans du JavaScript : seuls des chiffres sont acceptés
        if (numero.isEmpty() || numero.length > 12 || !numero.all { it.isDigit() }) return
        Autonome.executer(ecran.applicationContext, nom, json) { reussi, resultat -> ecran.repondreAuSite(numero, reussi, resultat) }
    }

    /** Rend le numéro de version de l'application (ex. « 1.2.0 ») ; texte vide pour une page non autorisée. */
    @JavascriptInterface
    fun versionApplication(): String {
        if (!pageAutorisee()) return ""
        return BuildConfig.VERSION_NAME
    }
}
