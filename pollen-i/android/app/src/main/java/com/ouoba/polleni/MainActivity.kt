package com.ouoba.polleni

import android.os.Bundle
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
        }
    }

    override fun onStop() { super.onStop(); if (!isChangingConfigurations) modele.enArrierePlan() }
}
