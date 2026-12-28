package com.ouoba.polleni.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import android.content.Intent
import android.net.Uri
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.ouoba.polleni.*

// ===== Création du compte et déverrouillage =====

fun biometriePossible(contexte: android.content.Context): Boolean =
    BiometricManager.from(contexte).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS

/** Demande l'empreinte ou le visage : Android répond seulement « reconnu » ou non. */
fun demanderBiometrie(activite: FragmentActivity, reussi: () -> Unit) {
    val rappel = object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = reussi()
    }
    BiometricPrompt(activite, ContextCompat.getMainExecutor(activite), rappel).authenticate(
        BiometricPrompt.PromptInfo.Builder().setTitle("Ouvrir Pollen-i").setNegativeButtonText("Utiliser le mot de passe")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK).build()
    )
}

@Composable
fun EcranInscription(modele: Modele) {
    PagePrivee()                                   // jamais recopié sur la télé
    val contexte = LocalContext.current
    var nom by remember { mutableStateOf("") }
    var classe by remember { mutableStateOf("") }
    var whatsapp by remember { mutableStateOf("") }
    var niveau by remember { mutableStateOf(Niveau.MOYEN) }
    var passe by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var biometrie by remember { mutableStateOf(false) }
    var accord by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Bienvenue", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text("Créez votre compte. Il reste sur ce téléphone.")
        Champ(nom, { nom = it }, "Nom et prénom *", Icons.Filled.Person, "BADINI Awa")
        Champ(classe, { classe = it }, "Classe ou filière *", Icons.Filled.School, "Terminale D, Licence 2 Droit…")
        Champ(whatsapp, { whatsapp = it }, "Numéro WhatsApp (facultatif)", Icons.Filled.Phone, "70 00 00 00", KeyboardType.Phone)
        Liste("Niveau de compréhension", niveau, Niveau.entries, { it.libelle }, { niveau = it })
        ChampMotDePasse(passe, { passe = it }, "Mot de passe ou PIN *")
        ChampMotDePasse(confirmation, { confirmation = it }, "Confirmer *")
        if (biometriePossible(contexte)) Coche("Ouvrir aussi avec mon empreinte ou mon visage", biometrie) { biometrie = it }
        Coche("Je suis majeur(e), ou mon parent / tuteur est d'accord *", accord) { accord = it }
        Button(modifier = Modifier.fillMaxWidth(), onClick = {
            val erreur = when {
                nom.isBlank() || classe.isBlank() -> "Indiquez votre nom et votre classe"
                passe.length < Securite.LONGUEUR_MIN -> "Mot de passe : ${Securite.LONGUEUR_MIN} caractères au moins"
                passe != confirmation -> "Les deux saisies sont différentes"
                !accord -> "L'accord est nécessaire"
                else -> null
            }
            if (erreur != null) Avis.montrer(contexte, erreur, true)
            else modele.creerCompte(nom.trim(), classe.trim(), whatsapp.trim(), niveau, passe, biometrie)
        }) { Text("Créer mon compte") }
        PiedAccueil()
    }
}

@Composable
fun EcranVerrou(modele: Modele, profil: Profil) {
    PagePrivee()                                   // jamais recopié sur la télé
    val contexte = LocalContext.current
    val activite = contexte as? FragmentActivity
    var passe by remember { mutableStateOf("") }
    var oubli by remember { mutableStateOf(false) }
    val biometrie = profil.biometrie && activite != null && biometriePossible(contexte)

    LaunchedEffect(Unit) { if (biometrie) demanderBiometrie(activite!!) { modele.ouvrir() } }

    // La connexion reste au milieu ; le pied de page (à partir du trait) est calé en bas de l'écran
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.White).safeDrawingPadding()) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight).padding(24.dp), Arrangement.SpaceBetween) {
    Spacer(Modifier.height(1.dp))
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
        Text("Bonjour ${profil.nom}", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        ChampMotDePasse(passe, { passe = it }, "Mot de passe ou PIN")
        Button(modifier = Modifier.fillMaxWidth(), onClick = {
            modele.verifier(passe) { bon -> if (!bon) Avis.montrer(contexte, "Mot de passe incorrect", false) }
        }) { Text("Ouvrir") }
        if (biometrie) OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = { demanderBiometrie(activite!!) { modele.ouvrir() } }) {
            Icon(Icons.Filled.Fingerprint, null); Spacer(Modifier.width(8.dp)); Text("Empreinte ou visage")
        }
        // Google ouvre l'application seulement s'il a été lié au compte en ligne de ce téléphone
        var google by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { google = CompteEnLigne.googleDisponible(contexte) }
        if (google) OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = {
            if (CompteEnLigne.identifiant(contexte).isEmpty())
                Avis.montrer(contexte, "Ouvrez avec votre mot de passe, puis créez votre compte en ligne et liez Google (Plus → Mon Compte En Ligne).", true)
            else {
                CompteEnLigne.demanderDeverrouillage(contexte)
                runCatching { contexte.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(CompteEnLigne.adresseGoogle(contexte)))) }
            }
        }) { Icon(Icons.Filled.AccountCircle, null); Spacer(Modifier.width(8.dp)); Text("Ouvrir Avec Google") }
        TextButton(modifier = Modifier.align(Alignment.CenterHorizontally), onClick = { oubli = true }) { Text("Mot de passe oublié ?") }
        LogosPaiement()
    }
    PiedAccueil()
    }
    }
    if (oubli) AlertDialog(
        onDismissRequest = { oubli = false },
        title = { Text("Tout effacer ?") },
        text = { Text("Sans compte en ligne, le mot de passe ne peut pas être retrouvé. Recommencer efface définitivement votre profil, vos matières, vos créneaux et votre planning.") },
        confirmButton = { TextButton(onClick = { modele.toutEffacer(); oubli = false }) { Text("Effacer définitivement") } },
        dismissButton = { TextButton(onClick = { oubli = false }) { Text("Annuler") } },
    )
}
