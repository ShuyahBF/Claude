package com.ouoba.polleni

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.ouoba.polleni.ui.Application
import com.ouoba.polleni.ui.ThemePollen
import kotlinx.coroutines.launch

/** L'unique fenêtre Android : tout le reste est dessiné par Compose. (FragmentActivity est exigée par la biométrie.) */
class MainActivity : FragmentActivity() {
    private val modele: Modele by viewModels()

    override fun onCreate(etat: Bundle?) {
        super.onCreate(etat)
        setContent { ThemePollen { Application(modele) } }
        if (etat == null) retourGoogle(intent)
    }

    override fun onNewIntent(intention: Intent) {
        super.onNewIntent(intention)
        retourGoogle(intention)
    }

    /** Retour du navigateur après Google : « polleni://google?code=… » (ou lie=1, erreur=…). */
    private fun retourGoogle(intention: Intent?) {
        val adresse = intention?.data?.takeIf { it.scheme == "polleni" && it.host == "google" } ?: return
        fun dire(t: String) = Toast.makeText(this, t, Toast.LENGTH_LONG).show()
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

    override fun onStart() {
        super.onStart()
        modele.auRetour()
        // À chaque ouverture, on réarme l'alarme (certains téléphones les suppriment)
        lifecycleScope.launch {
            Rappels.programmer(applicationContext)
            // Reprise de l'enregistrement des trajets (après un redémarrage, par exemple)
            val p = Base.ouvrir(applicationContext).acces().lireProfil()
            if (p?.suiviTrajets == true) ServiceTrajets.demarrer(applicationContext)
            if (Suivi.actif(applicationContext)) runCatching { Suivi.synchroniser(applicationContext) }
            // Sauvegarde et synchronisation du compte en ligne, sans rien écraser (un conflit attend le choix de l'apprenant)
            if (p != null && CompteEnLigne.connecte(applicationContext)) runCatching { CompteEnLigne.synchroniser(applicationContext) }
        }
    }

    override fun onStop() { super.onStop(); if (!isChangingConfigurations) modele.enArrierePlan() }
}
