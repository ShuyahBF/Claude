package com.ouoba.vigie

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.activity.OnBackPressedCallback
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

/**
 * ÉCRAN « Adresse De La Passerelle ».
 *
 * C'est l'écran de réglage, ouvert À LA DEMANDE (jamais obligatoire : sans adresse, l'application s'utilise en « mode découverte »).
 * L'utilisateur saisit l'adresse du PC où la passerelle Vigie est installée, puis appuie sur « Vérifier Et Enregistrer » :
 *   1. la saisie est normalisée (« http:// » ajouté si besoin, « / » final retiré) ;
 *   2. l'application interroge la passerelle (dans un fil secondaire, 6 secondes au plus) ;
 *   3. si c'est bien une passerelle Vigie : l'adresse est enregistrée et le site s'affiche ; sinon un message explique le problème.
 *
 * Pour un développeur WinDev : une « Activity » est une fenêtre ; onCreate est son « code d'initialisation » ;
 * le dessin de la fenêtre est dans res/layout/activity_adresse.xml.
 */
class AdresseActivity : AppCompatActivity() {
    // Les éléments de l'écran (reliés dans onCreate). « lateinit » = « sera rempli un peu plus tard, avant le premier usage ».
    private lateinit var cadreAdresse: TextInputLayout
    private lateinit var champAdresse: TextInputEditText
    private lateinit var boutonVerifier: MaterialButton
    private lateinit var boutonRetourDecouverte: MaterialButton
    private lateinit var attente: ProgressBar
    private lateinit var messageEtat: TextView

    // Vrai pendant une vérification : empêche d'en lancer deux à la fois
    private var verificationEnCours = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Charger le dessin de l'écran
        setContentView(R.layout.activity_adresse)
        ajusterAuxBarresDuTelephone()

        // Bouton retour du téléphone : on ferme cet écran (on retombe sur l'écran principal). Si cet écran était seul dans la
        // pile (application relancée par Android), on ouvre l'écran principal, qui affiche le mode découverte s'il n'y a pas d'adresse.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (isTaskRoot) startActivity(Intent(this@AdresseActivity, MainActivity::class.java))
                finish()
            }
        })

        // Relier les variables aux éléments de l'écran (par leur identifiant dans le fichier XML)
        cadreAdresse = findViewById(R.id.cadreAdresse)
        champAdresse = findViewById(R.id.champAdresse)
        boutonVerifier = findViewById(R.id.boutonVerifier)
        boutonRetourDecouverte = findViewById(R.id.boutonRetourDecouverte)
        attente = findViewById(R.id.attente)
        messageEtat = findViewById(R.id.messageEtat)

        // Pré-remplir avec l'adresse déjà enregistrée (cas « Changer L'adresse ») ; rien à la première ouverture.
        // savedInstanceState == null : première création de l'écran (après une rotation, Android remet lui-même la saisie en cours)
        if (savedInstanceState == null) {
            Reglages.adresse(this)?.let { champAdresse.setText(it) }
        }

        // Dès que l'utilisateur corrige sa saisie, le message d'erreur sous le champ disparaît (l'aide revient)
        champAdresse.doAfterTextChanged { cadreAdresse.error = null }

        // Bouton « Utiliser Ce Téléphone Comme Caméra » : ouvre le mode caméra (il exige une adresse déjà enregistrée)
        findViewById<View>(R.id.boutonModeCamera).setOnClickListener {
            if (Reglages.adresse(this) == null) {
                Toast.makeText(this, R.string.camera_adresse_manquante, Toast.LENGTH_LONG).show()
            } else {
                startActivity(Intent(this, CameraActivity::class.java))
            }
        }

        // Appui sur le bouton → vérifier
        boutonVerifier.setOnClickListener { verifierEtEnregistrer() }

        // « Retour Au Mode Découverte » : visible seulement si une adresse est enregistrée ; l'efface et rouvre l'application sans passerelle
        boutonRetourDecouverte.visibility = if (Reglages.adresse(this) != null) View.VISIBLE else View.GONE
        boutonRetourDecouverte.setOnClickListener { retourAuModeDecouverte() }

        // Touche « Terminé » du clavier → même action que le bouton
        champAdresse.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_DONE) {
                verifierEtEnregistrer()
                true
            } else {
                false
            }
        }
    }

    /**
     * Depuis Android 15, l'écran s'étend SOUS la barre d'état (en haut) et la barre de navigation (en bas).
     * On ajoute donc des marges intérieures égales à la taille de ces barres (et du clavier quand il est ouvert),
     * pour que rien ne soit caché dessous. Le fond nuit pétrole de l'écran colore ainsi ces barres.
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

    /** Action du bouton « Vérifier Et Enregistrer ». */
    private fun verifierEtEnregistrer() {
        if (verificationEnCours) return

        // 1. Contrôler et normaliser la saisie
        val saisie = champAdresse.text?.toString().orEmpty()
        if (saisie.isBlank()) {
            signalerErreurDeSaisie(getString(R.string.erreur_adresse_vide))
            return
        }
        val adresse = Reglages.normaliser(saisie)
        if (adresse == null) {
            signalerErreurDeSaisie(getString(R.string.erreur_adresse_invalide))
            return
        }
        // Montrer à l'utilisateur l'adresse telle qu'elle sera enregistrée
        champAdresse.setText(adresse)
        champAdresse.setSelection(adresse.length)
        cadreAdresse.error = null

        // 2. Prévenir tout de suite : message d'état + toast « … en cours » (jamais de vérification silencieuse)
        afficherOccupation(true)
        afficherEtat(getString(R.string.verification_en_cours), erreur = false)
        Toast.makeText(this, R.string.verification_en_cours, Toast.LENGTH_SHORT).show()

        // 3. Interroger la passerelle dans un fil SECONDAIRE (un appel réseau sur le fil principal figerait l'écran, Android l'interdit)
        Thread {
            val resultat = VerificationPasserelle.verifier(adresse)
            // 4. Revenir sur le fil principal pour toucher à l'écran
            runOnUiThread {
                // L'écran a pu être fermé pendant l'attente : dans ce cas, ne rien faire
                if (!isFinishing && !isDestroyed) traiterResultat(adresse, resultat)
            }
        }.start()
    }

    /** Suite de la vérification, sur le fil principal : toast de résultat, puis enregistrement et ouverture du site si tout va bien. */
    private fun traiterResultat(adresse: String, resultat: VerificationPasserelle.Resultat) {
        afficherOccupation(false)
        when (resultat) {
            is VerificationPasserelle.Resultat.Trouvee -> {
                val message = getString(
                    R.string.passerelle_trouvee,
                    resultat.version ?: getString(R.string.version_inconnue)
                )
                afficherEtat(message, erreur = false)
                Toast.makeText(this, message, Toast.LENGTH_LONG).show()

                // Enregistrer l'adresse sur le téléphone. Si c'est une AUTRE passerelle, l'envoi de caméra en cours (vers l'ancienne) est arrêté.
                val ancienne = Reglages.adresse(this)
                Reglages.enregistrer(this, adresse)
                if (ancienne != null && ancienne != adresse) arreterEnvoiCamera()

                // Ouvrir l'écran du site en repartant de zéro (NEW_TASK + CLEAR_TASK ferme les écrans ouverts,
                // y compris un ancien écran du site resté sur l'ancienne adresse), puis fermer cet écran
                startActivity(
                    Intent(this, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                )
                finish()
            }

            is VerificationPasserelle.Resultat.Injoignable -> signalerEchec(getString(R.string.erreur_injoignable))
            is VerificationPasserelle.Resultat.DelaiDepasse -> signalerEchec(getString(R.string.erreur_delai))
            is VerificationPasserelle.Resultat.PasVigie -> signalerEchec(
                if (resultat.code != null) getString(R.string.erreur_pas_vigie_code, resultat.code)
                else getString(R.string.erreur_pas_vigie)
            )
        }
    }

    /** Bouton « Retour Au Mode Découverte » : retire l'adresse enregistrée, arrête l'envoi de caméra en cours, et rouvre l'application en mode découverte. */
    private fun retourAuModeDecouverte() {
        Reglages.effacerAdresse(this)
        arreterEnvoiCamera()
        Toast.makeText(this, R.string.retour_decouverte, Toast.LENGTH_LONG).show()
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
        finish()
    }

    /** Arrête le service d'envoi de la caméra s'il tourne (il visait l'ancienne passerelle). Sans effet sinon. */
    private fun arreterEnvoiCamera() {
        try { stopService(Intent(this, EnvoiCameraService::class.java)) } catch (e: Exception) { /* sans importance */ }
    }

    /** Saisie vide ou non valable : message sous le champ (à la place de l'aide) + toast ; rien n'est appelé sur le réseau. */
    private fun signalerErreurDeSaisie(message: String) {
        cadreAdresse.error = message
        afficherEtat("", erreur = false)
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        champAdresse.requestFocus()
    }

    /** La vérification a échoué : message d'état en rouge + toast ; l'adresse n'est PAS enregistrée. */
    private fun signalerEchec(message: String) {
        afficherEtat(message, erreur = true)
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    /** Écrit le message d'état sous le bouton (rouge pour une erreur, couleur du texte sinon). */
    private fun afficherEtat(message: String, erreur: Boolean) {
        messageEtat.text = message
        messageEtat.setTextColor(ContextCompat.getColor(this, if (erreur) R.color.vigie_erreur else R.color.vigie_encre))
    }

    /** Pendant la vérification : bouton et champ désactivés, rond d'attente visible. */
    private fun afficherOccupation(occupe: Boolean) {
        verificationEnCours = occupe
        boutonVerifier.isEnabled = !occupe
        champAdresse.isEnabled = !occupe
        attente.visibility = if (occupe) View.VISIBLE else View.GONE
    }
}
