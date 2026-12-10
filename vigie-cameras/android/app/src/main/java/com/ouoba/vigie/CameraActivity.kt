package com.ouoba.vigie

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.method.PasswordTransformationMethod
import android.view.Surface
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.core.view.AccessibilityDelegateCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.core.view.updatePadding
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

/**
 * ÉCRAN « Mode Caméra » = écran de COMMANDE de l'envoi des images à la passerelle Vigie
 * (qui fait elle-même les détections de visages et de plaques).
 *
 * L'envoi lui-même n'est PLUS fait ici : il est fait par le service EnvoiCameraService, qui continue écran éteint
 * et application en arrière-plan. Cet écran sert à :
 *   1. CADRER la scène avec un aperçu (seulement quand l'envoi est arrêté) ;
 *   2. saisir le code de liaison (avec son pictogramme œil) et choisir la caméra avant ou arrière ;
 *   3. DÉMARRER / ARRÊTER l'envoi ;
 *   4. AFFICHER l'état réel de l'envoi (images par seconde, total, erreurs), lu dans EtatEnvoiCamera : on peut fermer cet écran
 *      pendant l'envoi, le rouvrir (notification, ou application) et retrouver l'état exact.
 *
 * Une seule caméra, un seul propriétaire : pendant l'envoi la caméra est au SERVICE (l'aperçu est indisponible) ;
 * au démarrage cet écran libère son aperçu avant de lancer le service, et il le rouvre seulement après l'arrêt du service.
 *
 * Pour un développeur WinDev : une « Activity » est une fenêtre ; onCreate est son code d'initialisation ;
 * le dessin de la fenêtre est dans res/layout/activity_camera.xml.
 */
class CameraActivity : AppCompatActivity() {

    // ---------- Éléments de l'écran (reliés dans onCreate) ----------
    private lateinit var apercu: PreviewView
    private lateinit var texteApercuIndisponible: TextView
    private lateinit var cadreCode: TextInputLayout
    private lateinit var champCode: TextInputEditText
    private lateinit var boutonDemarrer: MaterialButton
    private lateinit var boutonBasculer: MaterialButton
    private lateinit var noteNotifications: TextView
    private lateinit var messageEtat: TextView

    // ---------- Aperçu de cadrage (CameraX) ----------
    private var fournisseur: ProcessCameraProvider? = null

    // Cas d'usage « aperçu » lié à cet écran ; null quand la caméra est libérée
    private var casApercu: Preview? = null

    // Vrai pendant que l'ouverture asynchrone de l'aperçu est en cours (évite deux ouvertures à la fois)
    private var ouvertureApercuEnCours = false

    // Caméra choisie : arrière par défaut, la bascule passe à l'avant (et inversement)
    private var camerArriere = true

    // Vrai entre onStart et onStop : l'aperçu ne s'ouvre que si l'écran est visible
    private var visible = false

    // La demande de l'autorisation des notifications n'est faite qu'une fois par ouverture de l'écran
    private var notificationDejaDemandee = false

    // Dernier état affiché (pour repérer le passage « envoi en cours » → « arrêté sur erreur »)
    private var etatPrecedent: EtatEnvoiCamera.Etat? = null

    // Abonnement à l'état de l'envoi (gardé dans une variable pour pouvoir se désabonner exactement avec le même objet)
    private val abonnement: (EtatEnvoiCamera.Etat) -> Unit = { etat -> afficherEtatEnvoi(etat) }

    // Demande de l'autorisation CAMERA : accordée → on ouvre l'aperçu ; refusée → message clair.
    private val demandeCamera = registerForActivityResult(ActivityResultContracts.RequestPermission()) { accordee ->
        if (accordee) {
            synchroniserApercu()
        } else {
            afficherMessage(getString(R.string.erreur_permission_camera), erreur = true)
            Toast.makeText(this, R.string.erreur_permission_camera, Toast.LENGTH_LONG).show()
        }
    }

    // Demande de l'autorisation des NOTIFICATIONS (Android 13+). Qu'elle soit accordée ou refusée, l'envoi démarre :
    // sans notification visible, il fonctionne quand même (la note d'information sous le bouton le précise).
    private val demandeNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        mettreAJourNoteNotifications()
        demarrer()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Sans adresse enregistrée, le mode caméra ne peut rien envoyer : message et retour
        if (Reglages.adresse(this) == null) {
            Toast.makeText(this, R.string.camera_adresse_manquante, Toast.LENGTH_LONG).show()
            finish()
            return
        }
        setContentView(R.layout.activity_camera)
        ajusterAuxBarresDuTelephone()

        apercu = findViewById(R.id.apercu)
        texteApercuIndisponible = findViewById(R.id.texteApercuIndisponible)
        cadreCode = findViewById(R.id.cadreCode)
        champCode = findViewById(R.id.champCode)
        boutonDemarrer = findViewById(R.id.boutonDemarrer)
        boutonBasculer = findViewById(R.id.boutonBasculer)
        noteNotifications = findViewById(R.id.noteNotifications)
        messageEtat = findViewById(R.id.messageEtat)

        // Pré-remplir avec le code déjà enregistré (première création seulement : après rotation Android garde la saisie)
        if (savedInstanceState == null) champCode.setText(Reglages.codeLiaison(this))
        champCode.doAfterTextChanged { cadreCode.error = null }
        champCode.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_DONE) { basculerEnvoi(); true } else false
        }
        decrireOeil()

        boutonDemarrer.setOnClickListener { basculerEnvoi() }
        boutonBasculer.setOnClickListener { changerDeCamera() }
        findViewById<View>(R.id.boutonBatterie).setOnClickListener { ouvrirReglagesBatterie() }

        // Autorisation de la caméra : demandée à la première ouverture si elle manque (l'aperçu en dépend)
        if (savedInstanceState == null && !autorisationCameraAccordee() && !EtatEnvoiCamera.etat.actif) {
            demandeCamera.launch(Manifest.permission.CAMERA)
        }
    }

    /**
     * L'écran devient visible : on s'abonne à l'état de l'envoi (l'écran se redessine tout de suite avec l'état réel,
     * même si l'envoi tourne depuis longtemps) et on ouvre l'aperçu si l'envoi est arrêté.
     */
    override fun onStart() {
        super.onStart()
        visible = true
        mettreAJourNoteNotifications()
        EtatEnvoiCamera.ecouter(abonnement)
    }

    /** L'écran n'est plus visible : désabonnement (l'envoi, lui, continue dans le service). L'aperçu s'arrête tout seul avec l'écran. */
    override fun onStop() {
        EtatEnvoiCamera.cesserDEcouter(abonnement)
        visible = false
        super.onStop()
    }

    /**
     * Fermeture de l'écran : on libère SEULEMENT l'aperçu de cet écran. Le service d'envoi n'est surtout pas arrêté ici :
     * l'envoi continue tant que l'utilisateur n'appuie pas sur « Arrêter ».
     */
    override fun onDestroy() {
        EtatEnvoiCamera.cesserDEcouter(abonnement)
        fermerApercu()
        super.onDestroy()
    }

    /**
     * Depuis Android 15, l'écran s'étend sous les barres du téléphone : on ajoute des marges égales à leur taille
     * (et à celle du clavier), comme les autres écrans de l'application.
     */
    private fun ajusterAuxBarresDuTelephone() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val racine = findViewById<View>(R.id.racine)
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

    /**
     * Description d'accessibilité du pictogramme œil du champ secret : « Afficher la saisie » quand le code est masqué,
     * « Masquer la saisie » quand il est visible. (Le pictogramme lui-même est celui du champ, avec une zone tactile de 48 dp.)
     */
    private fun decrireOeil() {
        val oeil = cadreCode.findViewById<View>(com.google.android.material.R.id.text_input_end_icon) ?: return
        ViewCompat.setAccessibilityDelegate(oeil, object : AccessibilityDelegateCompat() {
            override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfoCompat) {
                super.onInitializeAccessibilityNodeInfo(host, info)
                val masque = champCode.transformationMethod is PasswordTransformationMethod
                info.contentDescription = getString(if (masque) R.string.afficher_saisie else R.string.masquer_saisie)
            }
        })
    }

    private fun autorisationCameraAccordee() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    /** Vrai si les notifications sont autorisées (toujours vrai avant Android 13 : pas d'autorisation à demander). */
    private fun autorisationNotificationsAccordee() =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** Affiche (ou cache) la note « notifications refusées : l'envoi marche quand même ». */
    private fun mettreAJourNoteNotifications() {
        noteNotifications.visibility = if (autorisationNotificationsAccordee()) View.GONE else View.VISIBLE
    }

    // ============================== APERÇU DE CADRAGE (CameraX) ==============================

    /**
     * Met l'aperçu en accord avec l'état : fermé tant qu'un envoi est actif (la caméra est au service),
     * ouvert seulement si l'écran est visible, l'autorisation accordée et l'envoi arrêté.
     */
    private fun synchroniserApercu() {
        if (EtatEnvoiCamera.etat.actif) {
            fermerApercu()
        } else if (visible && autorisationCameraAccordee() && casApercu == null && !ouvertureApercuEnCours) {
            ouvrirApercu()
        }
    }

    /** Ouvre l'aperçu de cadrage (sans analyse : rien n'est envoyé à ce stade). */
    private fun ouvrirApercu() {
        ouvertureApercuEnCours = true
        val futur = ProcessCameraProvider.getInstance(this)
        futur.addListener({
            ouvertureApercuEnCours = false
            // Ne pas ouvrir si l'écran est fermé, ou si un envoi a démarré pendant l'attente (la caméra est alors au service)
            if (isFinishing || isDestroyed || EtatEnvoiCamera.etat.actif) return@addListener
            val fournisseurCamera = try {
                futur.get()
            } catch (e: Exception) {
                afficherMessage(getString(R.string.erreur_camera_indisponible), erreur = true)
                return@addListener
            }
            fournisseur = fournisseurCamera

            val choix = if (camerArriere) CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.DEFAULT_FRONT_CAMERA
            if (!fournisseurCamera.hasCamera(choix)) {
                // Pas de caméra de ce côté : on le dit, et on revient à l'autre si c'est possible
                val autre = if (camerArriere) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                if (fournisseurCamera.hasCamera(autre)) {
                    camerArriere = !camerArriere
                    synchroniserApercu()
                } else {
                    afficherMessage(getString(R.string.erreur_camera_absente), erreur = true)
                }
                return@addListener
            }

            val nouvelApercu = Preview.Builder().build().also { it.setSurfaceProvider(apercu.surfaceProvider) }
            try {
                // On détache SEULEMENT notre ancien aperçu (jamais unbindAll : la caméra du service ne nous appartient pas)
                casApercu?.let { fournisseurCamera.unbind(it) }
                fournisseurCamera.bindToLifecycle(this, choix, nouvelApercu)
                casApercu = nouvelApercu
            } catch (e: Exception) {
                casApercu = null
                afficherMessage(getString(R.string.erreur_camera_indisponible), erreur = true)
            }
        }, ContextCompat.getMainExecutor(this))
    }

    /** Libère la caméra de cet écran (détache l'aperçu). Sans effet si l'aperçu n'est pas ouvert. */
    private fun fermerApercu() {
        casApercu?.let { cas ->
            try { fournisseur?.unbind(cas) } catch (e: Exception) { /* sans importance */ }
        }
        casApercu = null
    }

    /** Bouton « Changer De Caméra » : arrière ↔ avant (impossible pendant l'envoi : le bouton est alors désactivé). */
    private fun changerDeCamera() {
        if (EtatEnvoiCamera.etat.actif) return
        if (!autorisationCameraAccordee()) {
            demandeCamera.launch(Manifest.permission.CAMERA)
            return
        }
        camerArriere = !camerArriere
        fermerApercu()
        synchroniserApercu()
    }

    // ============================== COMMANDE DE L'ENVOI ==============================

    /** Bouton « Démarrer L'envoi » / « Arrêter L'envoi » (ou touche « Terminé » du clavier). */
    private fun basculerEnvoi() {
        if (EtatEnvoiCamera.etat.actif) arreter() else demarrer()
    }

    /**
     * Contrôle le code, l'adresse et les autorisations, libère l'aperçu, puis lance le service d'envoi.
     * Peut être rappelée après une demande d'autorisation : chaque contrôle est refait.
     */
    private fun demarrer() {
        // Double démarrage : un envoi est déjà demandé ou en cours
        if (EtatEnvoiCamera.etat.actif) return

        // 1. Code de liaison : retirer les espaces glissés par le copier-coller, puis contrôler la forme « 12.xxxx »
        val code = champCode.text?.toString().orEmpty().filterNot { it.isWhitespace() }
        if (code.isEmpty()) { erreurSaisie(getString(R.string.erreur_code_vide)); return }
        if (!FORME_CODE.matches(code)) { erreurSaisie(getString(R.string.erreur_code_invalide)); return }
        val adresse = Reglages.adresse(this)
        if (adresse == null) {
            Toast.makeText(this, R.string.camera_adresse_manquante, Toast.LENGTH_LONG).show()
            finish()
            return
        }
        // 2. Autorisation de la caméra : sinon la demander (l'envoi se lancera en appuyant de nouveau, une fois accordée)
        if (!autorisationCameraAccordee()) {
            demandeCamera.launch(Manifest.permission.CAMERA)
            return
        }
        // 3. Autorisation des notifications (Android 13+) : demandée UNE fois ; refusée, l'envoi démarre quand même
        if (!autorisationNotificationsAccordee() && !notificationDejaDemandee) {
            notificationDejaDemandee = true
            demandeNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }

        // 4. Lancer : le code est enregistré (pour ne pas le ressaisir la prochaine fois)
        Reglages.enregistrerCodeLiaison(this, code)
        val separateur = code.indexOf('.')
        val urlEnvoi = adresse + "/api/telephone/" + code.substring(0, separateur) + "/image"
        val cle = code.substring(separateur + 1)
        val rotation = apercu.display?.rotation ?: Surface.ROTATION_0

        // Libérer la caméra de l'écran, puis annoncer le démarrage (l'état devient « actif » tout de suite : plus de double appui),
        // puis démarrer le service. startForegroundService depuis l'écran VISIBLE : c'est obligatoire pour que le service
        // puisse utiliser la caméra en arrière-plan sous Android 11 et plus.
        fermerApercu()
        EtatEnvoiCamera.annoncerDemarrage()
        try {
            ContextCompat.startForegroundService(this, EnvoiCameraService.intentDemarrage(this, urlEnvoi, cle, camerArriere, rotation))
        } catch (e: Exception) {
            // Android refuse de démarrer le service
            EtatEnvoiCamera.reinitialiser(EtatEnvoiCamera.MotifArret.SERVICE_REFUSE)
            Toast.makeText(this, R.string.erreur_service_refuse, Toast.LENGTH_LONG).show()
        }
    }

    /**
     * Arrête l'envoi : on arrête le service, qui libère caméra, fils, verrous et notification, puis publie l'état « arrêté ».
     * Si le service n'existe pas encore (arrêt demandé tout de suite après « Démarrer »), l'état est remis à « arrêté » ici :
     * le service, en arrivant, voit cet état et s'arrête aussitôt sans rien envoyer.
     */
    private fun arreter() {
        val avaitDemarre = EtatEnvoiCamera.serviceVivant
        try { stopService(Intent(this, EnvoiCameraService::class.java)) } catch (e: Exception) { /* sans importance */ }
        if (!avaitDemarre) EtatEnvoiCamera.reinitialiser(EtatEnvoiCamera.MotifArret.DEMANDE)
    }

    /** Bouton « Régler La Batterie » : ouvre la liste des applications où l'optimisation de la batterie se désactive. */
    private fun ouvrirReglagesBatterie() {
        try {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        } catch (e: Exception) {
            // Réglage absent sur ce téléphone
            Toast.makeText(this, R.string.reglage_batterie_indisponible, Toast.LENGTH_LONG).show()
        }
    }

    // ============================== AFFICHAGE DE L'ÉTAT ==============================

    /**
     * Redessine l'écran d'après l'état RÉEL de l'envoi (publié par le service). Appelée à chaque changement, sur le fil principal.
     * Envoi actif : bouton « Arrêter », code et changement de caméra verrouillés, aperçu remplacé par le texte « indisponible ».
     * Envoi arrêté : bouton « Démarrer », aperçu rouvert, message du dernier arrêt (ou « Prêt »).
     */
    private fun afficherEtatEnvoi(etat: EtatEnvoiCamera.Etat) {
        val actif = etat.actif
        boutonDemarrer.setText(if (actif) R.string.bouton_arreter_envoi else R.string.bouton_demarrer_envoi)
        champCode.isEnabled = !actif
        boutonBasculer.isEnabled = !actif
        apercu.visibility = if (actif) View.INVISIBLE else View.VISIBLE
        texteApercuIndisponible.visibility = if (actif) View.VISIBLE else View.GONE

        // Message d'état
        val erreurDefinitive = !actif && etat.motifArret !in setOf(EtatEnvoiCamera.MotifArret.AUCUN, EtatEnvoiCamera.MotifArret.DEMANDE)
        val erreurPassagere = etat.phase == EtatEnvoiCamera.Phase.RESEAU_COUPE || etat.phase == EtatEnvoiCamera.Phase.TROP_DE_TENTATIVES
        val message = when {
            etat.phase == EtatEnvoiCamera.Phase.DEMARRAGE -> getString(R.string.etat_demarrage)
            etat.phase == EtatEnvoiCamera.Phase.ENVOI -> getString(R.string.etat_envoi, etat.parSeconde, etat.envoyees)
            etat.phase == EtatEnvoiCamera.Phase.RESEAU_COUPE -> getString(R.string.etat_injoignable, etat.envoyees)
            etat.phase == EtatEnvoiCamera.Phase.TROP_DE_TENTATIVES -> getString(R.string.etat_trop_tentatives)
            else -> when (etat.motifArret) {
                EtatEnvoiCamera.MotifArret.AUCUN -> getString(R.string.etat_pret)
                EtatEnvoiCamera.MotifArret.DEMANDE -> getString(R.string.etat_arrete, etat.envoyees)
                EtatEnvoiCamera.MotifArret.CODE_REFUSE -> getString(R.string.erreur_code_refuse)
                EtatEnvoiCamera.MotifArret.CAMERA_SUPPRIMEE -> getString(R.string.erreur_camera_supprimee)
                EtatEnvoiCamera.MotifArret.IMAGE_TROP_GRANDE -> getString(R.string.erreur_image_trop_grande)
                EtatEnvoiCamera.MotifArret.CAMERA_INDISPONIBLE -> getString(R.string.erreur_camera_indisponible)
                EtatEnvoiCamera.MotifArret.SERVICE_REFUSE -> getString(R.string.erreur_service_refuse)
            }
        }
        afficherMessage(message, erreur = erreurDefinitive || erreurPassagere)

        // Passage « envoi en cours » → « arrêté sur erreur » pendant que l'écran est visible : toast en plus du message
        val avant = etatPrecedent
        if (avant != null && avant.actif && erreurDefinitive) Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        etatPrecedent = etat

        // Aperçu : fermé pendant l'envoi, rouvert après l'arrêt du service (la caméra a alors été libérée)
        synchroniserApercu()
    }

    /** Écrit le message d'état (rouge pour une erreur). */
    private fun afficherMessage(message: String, erreur: Boolean) {
        messageEtat.text = message
        messageEtat.setTextColor(ContextCompat.getColor(this, if (erreur) R.color.vigie_erreur else R.color.vigie_encre))
    }

    /** Code de liaison vide ou mal formé : message sous le champ + toast ; rien n'est envoyé. */
    private fun erreurSaisie(message: String) {
        cadreCode.error = message
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        champCode.requestFocus()
    }

    companion object {
        // Forme d'un code de liaison : « <id>.<clé> » (id = chiffres ; clé = lettres, chiffres, « _ » et « - », 16 caractères au moins)
        private val FORME_CODE = Regex("^\\d+\\.[A-Za-z0-9_-]{16,}$")
    }
}
