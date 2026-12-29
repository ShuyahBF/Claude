package com.ouoba.polleni

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.ouoba.polleni.ui.Application
import com.ouoba.polleni.ui.ThemePollen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** L'unique fenêtre Android : tout le reste est dessiné par Compose. (FragmentActivity est exigée par la biométrie.) */
class MainActivity : FragmentActivity() {
    private val modele: Modele by viewModels()

    override fun onCreate(etat: Bundle?) {
        super.onCreate(etat)
        val app = applicationContext
        BulletinParents.compte = { CompteEnLigne.jeton(app) ?: "" }
        setContent { ThemePollen { Application(modele) } }
        if (etat == null) retourGoogle(intent)
        if (etat == null) ouvrirDemande(intent)
    }

    override fun onNewIntent(intention: Intent) {
        super.onNewIntent(intention)
        retourGoogle(intention)
        ouvrirDemande(intention)
    }

    /** La fenêtre « État » de la concentration peut demander d'ouvrir ses réglages. */
    private fun ouvrirDemande(intention: Intent?) {
        // Invitation à une classe : « polleni://classe?code=… »
        intention?.data?.takeIf { it.scheme == "polleni" && it.host == "classe" }?.getQueryParameter("code")?.let { code ->
            Espaces.courant.let { if (it.isNotEmpty()) Avis.montrer(this, "Revenez à « Mon Espace » pour rejoindre la classe.", true) else modele.classeDemande.value = code.take(12) }
        }
        if (intention?.getStringExtra("ouvrir") == "concentration") modele.ongletDemande.value = "concentration"
        if (intention?.getStringExtra("ouvrir") == "eval") modele.ongletDemande.value = "eval"
        intention?.data?.takeIf { it.scheme == "polleni" && it.host == "suivi" }?.getQueryParameter("c")?.let {
            if (Espaces.courant.isEmpty()) modele.suiviDemande.value = it
        }
    }

    /** Retour du navigateur après Google : « polleni://google?code=… » (ou lie=1, erreur=…). */
    private fun retourGoogle(intention: Intent?) {
        val adresse = intention?.data?.takeIf { it.scheme == "polleni" && it.host == "google" } ?: return
        fun dire(t: String) = Avis.montrer(this, t, true)
        adresse.getQueryParameter("lie")?.let { dire("✓ Compte Google lié.") }
        adresse.getQueryParameter("erreur")?.let {
            dire(mapOf("aucun_compte" to "Aucun compte Pollen-i n'est lié à ce compte Google : connectez-vous avec votre mot de passe, puis liez Google.",
                "deja_lie" to "Ce compte Google est déjà lié à un autre compte.", "refuse" to "Connexion Google annulée.")[it] ?: "La connexion Google a échoué : recommencez.")
        }
        adresse.getQueryParameter("code")?.let { code ->
            lifecycleScope.launch {
                dire("Connexion Google en cours…")
                runCatching { CompteEnLigne.entrerParGoogle(applicationContext, code) }
                    .onSuccess { ouvrirApplication -> if (ouvrirApplication) modele.ouvrir(); dire("✓ Connecté avec Google."); if (CompteEnLigne.cleConnue(applicationContext)) runCatching { CompteEnLigne.synchroniser(applicationContext) } }
                    .onFailure { dire(if (it is IllegalStateException) it.message ?: "Connexion impossible." else "Impossible : vérifiez la connexion Internet.") }
            }
        }
    }

    /** Temps d'écran : compté seulement quand Pollen-i est au premier plan. */
    override fun onResume() { super.onResume(); TempsEcran.entrer(applicationContext) }
    override fun onPause() { TempsEcran.quitter(applicationContext); super.onPause() }

    override fun onStart() {
        super.onStart()
        modele.auRetour()
        // Mise à jour automatique : Pollen-i est à l'écran, rien ne doit s'installer maintenant
        MajAuto.aLEcran = true
        MajAuto.annulerProchain(this)
        // Concentration : pare-feu, garde en vie et réveils remis dans l'état voulu
        Thread { runCatching { com.ouoba.polleni.concentration.Pare.appliquer(applicationContext) } }.start()
        // Pastille de Liluvine (grande image des alertes) : relue chez SAWALI une fois par jour, en arrière-plan
        Thread { runCatching { PastilleLiluvine.rafraichir(applicationContext) } }.start()
        // À chaque ouverture, on réarme l'alarme (certains téléphones les suppriment)
        lifecycleScope.launch {
            Rappels.programmer(applicationContext)
            // Évaluations programmées : réveil réarmé, et celles dont l'heure est passée sont préparées
            Epreuves.planifier(applicationContext)
            runCatching { withContext(Dispatchers.IO) { Epreuves.preparer(applicationContext) } }
            // Reprise de l'enregistrement des trajets (après un redémarrage, par exemple)
            val p = Base.ouvrir(applicationContext).acces().lireProfil()
            if (p?.suiviTrajets == true) ServiceTrajets.demarrer(applicationContext)
            if (Suivi.actif(applicationContext)) runCatching { Suivi.synchroniser(applicationContext) }
            // Sauvegarde et synchronisation du compte en ligne, sans rien écraser (un conflit attend le choix de l'apprenant)
            if (p != null && CompteEnLigne.connecte(applicationContext)) runCatching { CompteEnLigne.synchroniser(applicationContext) }
        }
    }

    override fun onStop() {
        super.onStop()
        if (isChangingConfigurations) return
        modele.enArrierePlan()
        val app = applicationContext
        if (PartageSuivi.actif(app)) kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch { runCatching { PartageSuivi.synchroniser(app) } }
        // Écran quitté : un passage est programmé dans quelques minutes pour installer la mise à jour
        MajAuto.aLEcran = false
        MajAuto.programmer(this)
    }
}
