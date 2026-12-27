package com.ouoba.polleni.concentration

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

/** Exécute « agir » chaque fois que la personne revient sur l'écran (après un réglage du système, une installation…). */
@Composable
fun AuRetour(agir: () -> Unit) {
    val proprietaire = LocalLifecycleOwner.current
    DisposableEffect(proprietaire) {
        val observateur = LifecycleEventObserver { _, evenement -> if (evenement == Lifecycle.Event.ON_RESUME) agir() }
        proprietaire.lifecycle.addObserver(observateur)
        onDispose { proprietaire.lifecycle.removeObserver(observateur) }
    }
}
