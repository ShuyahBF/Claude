package com.ouoba.vigie

import android.content.Context
import android.net.Uri

/**
 * RÉGLAGES de l'application : l'adresse de la passerelle Vigie (facultative : sans adresse, c'est le « mode découverte »), gardée sur le téléphone.
 *
 * Pour un développeur WinDev : « SharedPreferences » est l'équivalent d'un petit fichier INI privé de l'application
 * (INIEcrit / INILit) : on y range des valeurs simples par leur nom. Il reste en place quand on ferme l'application
 * et disparaît quand on la désinstalle.
 *
 * « object » = un module unique (comme une collection de procédures globales) : on écrit Reglages.adresse(…) sans rien créer.
 */
object Reglages {
    // Nom du fichier de réglages et nom de la valeur gardée
    private const val FICHIER = "vigie_reglages"
    private const val CLE_ADRESSE = "adresse_passerelle"
    private const val CLE_CODE_LIAISON = "code_liaison"

    /** Domaine VIRTUEL sous lequel l'application sert le site du « mode découverte » (fichiers embarqués dans l'application, jamais d'Internet). */
    const val DOMAINE_DECOUVERTE = "appassets.androidplatform.net"

    /** Page d'accueil du site LOCAL embarqué : depuis la version 2.0, c'est le « mode autonome » (dossier assets/autonome ; le téléphone gère
     *  lui-même de vraies caméras). Le nom « découverte » des constantes date de l'ancien site de démonstration. */
    const val PAGE_DECOUVERTE = "https://$DOMAINE_DECOUVERTE/assets/autonome/index.html"

    /** Rend le CODE DE LIAISON du mode caméra enregistré (secret, gardé dans les préférences privées de l'application), ou « » s'il n'y en a pas. */
    fun codeLiaison(contexte: Context): String =
        contexte.getSharedPreferences(FICHIER, Context.MODE_PRIVATE).getString(CLE_CODE_LIAISON, null).orEmpty()

    /** Enregistre le code de liaison (déjà contrôlé). */
    fun enregistrerCodeLiaison(contexte: Context, code: String) {
        contexte.getSharedPreferences(FICHIER, Context.MODE_PRIVATE)
            .edit()
            .putString(CLE_CODE_LIAISON, code)
            .apply()
    }

    /** Rend l'adresse enregistrée (ex. « http://192.168.1.20:8000 »), ou null si aucune adresse n'a encore été enregistrée. */
    fun adresse(contexte: Context): String? =
        contexte.getSharedPreferences(FICHIER, Context.MODE_PRIVATE)
            .getString(CLE_ADRESSE, null)
            ?.takeIf { it.isNotBlank() }

    /** Efface l'adresse enregistrée : l'application revient au « mode découverte ». Le code de liaison de la caméra est gardé. */
    fun effacerAdresse(contexte: Context) {
        contexte.getSharedPreferences(FICHIER, Context.MODE_PRIVATE)
            .edit()
            .remove(CLE_ADRESSE)
            .apply()
    }

    /** Enregistre l'adresse (déjà normalisée et vérifiée) sur le téléphone. */
    fun enregistrer(contexte: Context, adresse: String) {
        contexte.getSharedPreferences(FICHIER, Context.MODE_PRIVATE)
            .edit()
            .putString(CLE_ADRESSE, adresse)
            .apply()
    }

    /**
     * NORMALISE ce que l'utilisateur a saisi, pour obtenir toujours la même forme d'adresse :
     *  - retire les espaces (début, fin, et ceux glissés au milieu par le clavier) ;
     *  - ajoute « http:// » s'il n'y a pas de préfixe (« 192.168.1.20:8000 » devient « http://192.168.1.20:8000 ») ;
     *  - retire le ou les « / » de la fin.
     * Rend null si la saisie est vide ou n'est pas une adresse valable (pas de nom de machine, autre chose que http / https).
     */
    fun normaliser(saisie: String): String? {
        // 1. Retirer tous les espaces
        var texte = saisie.filterNot { it.isWhitespace() }
        if (texte.isEmpty()) return null

        // 2. Ajouter « http:// » si aucun préfixe n'a été saisi
        if (!texte.contains("://")) texte = "http://$texte"

        // 3. Retirer les « / » de fin
        texte = texte.trimEnd('/')

        // 4. Contrôler : préfixe http ou https, et un nom de machine (ou une adresse IP) présent
        val uri = Uri.parse(texte)
        val prefixe = uri.scheme?.lowercase()
        if (prefixe != "http" && prefixe != "https") return null
        if (uri.host.isNullOrBlank()) return null

        // 5. Écrire le préfixe en minuscules (« HTTP://… » devient « http://… »), le reste est gardé tel quel
        return prefixe + texte.substring(prefixe.length)
    }

    /**
     * Rend l'ORIGINE d'une adresse : préfixe + machine + port (ex. « http://192.168.1.20:8000 »), sans la page.
     * Deux adresses de même origine appartiennent au même site. Rend null si l'adresse n'est pas une adresse web.
     */
    fun origine(adresse: String?): String? {
        if (adresse.isNullOrBlank()) return null
        val uri = Uri.parse(adresse)
        val prefixe = uri.scheme?.lowercase() ?: return null
        val machine = uri.host?.lowercase() ?: return null
        if (prefixe != "http" && prefixe != "https") return null
        // Port absent de l'adresse : c'est le port habituel du préfixe (80 pour http, 443 pour https)
        val port = if (uri.port != -1) uri.port else if (prefixe == "https") 443 else 80
        return "$prefixe://$machine:$port"
    }

    /** Vrai si l'adresse donnée appartient au site de la passerelle enregistrée (même préfixe, même machine, même port). */
    fun estDeLaPasserelle(contexte: Context, adresse: String?): Boolean {
        val attendue = origine(adresse(contexte)) ?: return false
        return origine(adresse) == attendue
    }

    /** Vrai si l'adresse donnée appartient au site LOCAL du mode découverte (https, domaine virtuel de l'application, port habituel). */
    fun estDeLaDecouverte(adresse: String?): Boolean {
        if (adresse.isNullOrBlank()) return false
        val uri = Uri.parse(adresse)
        return uri.scheme.equals("https", ignoreCase = true) &&
            uri.host.equals(DOMAINE_DECOUVERTE, ignoreCase = true) &&
            (uri.port == -1 || uri.port == 443)
    }
}
