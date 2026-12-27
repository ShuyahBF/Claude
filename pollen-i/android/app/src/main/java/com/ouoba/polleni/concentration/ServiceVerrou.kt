package com.ouoba.polleni.concentration

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent

/**
 * NIVEAU 2 : verrou des applications. Pendant la plage, quand une application bloquée passe au premier plan, on revient à l'écran d'accueil
 * et on affiche l'écran « Concentration ». Le service ne reçoit que le NOM de l'application affichée : il ne lit jamais le contenu de l'écran.
 * Nécessite l'activation du service dans Paramètres → Accessibilité (à faire une fois).
 */
class ServiceVerrou : AccessibilityService() {
    private var libres: Set<String> = emptySet()
    private var libresLe = 0L
    private var dernierBlocage = 0L
    private var dernierControlePareFeu = 0L

    /**
     * v1.58 (propriétaire, 05/12/2026 : « l'option d'accessibilité du verrou continue de se désactiver ») : Android RETIRE un service d'accessibilité de la liste des services activés
     * quand il plante : il suffit d'une exception non rattrapée dans cette fonction (lecture de la fenêtre, base, démarrage d'écran depuis l'arrière-plan…). Tout le traitement est donc
     * enveloppé : une erreur est notée dans le journal du pare-feu (Niveau 3) au lieu de faire tomber le service.
     */
    override fun onAccessibilityEvent(e: AccessibilityEvent?) {
        try { traiter(e) } catch (t: Throwable) { }
    }

    private fun traiter(e: AccessibilityEvent?) {
        if (e?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val paquet = e.packageName?.toString() ?: return
        // Contrôle du pare-feu (niveau 3) au plus une fois par minute
        if (System.currentTimeMillis() - dernierControlePareFeu > 60_000L) { dernierControlePareFeu = System.currentTimeMillis(); Pare.synchroniser(this) }
        if (!Reglages.verrou(this) || Reglages.minutesRestantes(this) == null) return        // verrou éteint ou hors plage
        // La liste des applications toujours libres est recalculée toutes les 5 minutes (le lanceur ou le clavier peuvent changer)
        val maintenant = System.currentTimeMillis()
        if (maintenant - libresLe > 300_000L) { libres = Applications.toujoursLibres(this); libresLe = maintenant }
        if (!Applications.estBloquee(this, paquet, libres)) return
        if (maintenant - dernierBlocage < 800) return                                          // évite les répétitions rapides
        dernierBlocage = maintenant
        performGlobalAction(GLOBAL_ACTION_HOME)                                                // retour à l'accueil
        startActivity(Intent(this, EcranBloque::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
    }

    /** Le bouton d'accessibilité (Xiaomi : bouton rond sur le bord de l'écran) ouvre la fenêtre « État » de Concentration. */
    override fun onServiceConnected() {
        try { demarrer() } catch (t: Throwable) { }
    }

    private fun demarrer() {
        Reglages.accesDejaActif(this, true)                                       // 1.58 : le service a bien été activé (voir RappelAccessibilite)
        RappelAccessibilite.effacer(this)                                         // la notification « réactivez » n'a plus lieu d'être
        // (Re)démarrage du service d'accessibilité (le système le relance après l'avoir arrêté : économiseur de batterie, mise à jour…) : le pare-feu est remis
        // dans le bon état TOUT DE SUITE, sans attendre un changement de fenêtre (v1.52)
        Thread { try { Pare.appliquer(applicationContext) } catch (e: Throwable) { } }.start()   // remet aussi la garde en vie (1.63)
        try {
            accessibilityButtonController.registerAccessibilityButtonCallback(object : android.accessibilityservice.AccessibilityButtonController.AccessibilityButtonCallback() {
                override fun onClicked(controller: android.accessibilityservice.AccessibilityButtonController) {
                    startActivity(Intent(this@ServiceVerrou, EcranEtat::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
                }
            })
        } catch (e: Exception) { /* appareil sans bouton d'accessibilité */ }
    }

    override fun onInterrupt() {}

    /** Arrêt du service (par le système ou à la main) : l'apprenant est prévenu s'il ne revient pas. */
    override fun onUnbind(intent: Intent?): Boolean {
        RappelAccessibilite.controlerApresArret(this)            // 1.59 : prévient si le service ne revient pas tout seul
        return super.onUnbind(intent)
    }
}
