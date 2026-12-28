package com.ouoba.polleni.ui

import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Image
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.ouoba.polleni.*
import com.ouoba.polleni.R
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch

private fun ouvrirNavigateur(c: Context, adresse: String) = c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(adresse)))

// ===== Mon compte en ligne : connexion, synchronisation, Google, suppression =====
@Composable
fun EcranCompte() {
    PagePrivee()                                   // jamais recopié sur la télé
    val contexte = LocalContext.current
    val portee = rememberCoroutineScope()
    var tour by remember { mutableIntStateOf(0) }                  // relit l'état du compte à l'écran
    var occupe by remember { mutableStateOf(false) }
    var identifiant by remember { mutableStateOf("") }
    var motDePasse by remember { mutableStateOf("") }
    var accord by remember { mutableStateOf(false) }
    var nouveau by remember { mutableStateOf(false) }              // onglet « Nouveau Compte »
    var confirmationPasse by remember { mutableStateOf("") }
    var google by remember { mutableStateOf("") }                  // e-mail Google lié
    var googleDisponible by remember { mutableStateOf(false) }
    var confirmation by remember { mutableStateOf("") }            // « delier » ou « supprimer » : mot de passe redemandé
    var demanderCode by remember { mutableStateOf(false) }         // double authentification activée sur ce compte
    var totp by remember { mutableStateOf("") }
    fun message(t: String) = Avis.montrer(contexte, t, true)

    fun faire(annonce: String, travail: suspend () -> String) = portee.launch {
        occupe = true
        message(annonce)
        message(runCatching { travail() }.getOrElse {
            if (it is SecondFacteurRequis) demanderCode = true
            if (it is IllegalStateException) it.message ?: "Impossible." else "Impossible : vérifiez la connexion Internet." })
        occupe = false
        tour++
    }
    // Au retour du navigateur (Google), l'écran se relit
    val cycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(cycle) {
        val veille = LifecycleEventObserver { _, evenement -> if (evenement == Lifecycle.Event.ON_RESUME) tour++ }
        cycle.addObserver(veille)
        onDispose { cycle.removeObserver(veille) }
    }
    LaunchedEffect(tour) {
        googleDisponible = CompteEnLigne.googleDisponible(contexte)
        if (CompteEnLigne.connecte(contexte)) runCatching { google = CompteEnLigne.moi(contexte).optString("google") }
    }

    key(tour) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Mon Compte En Ligne", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            if (occupe) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (!CompteEnLigne.connecte(contexte)) {
                Text("Gardez vos cours, votre planning et votre journal en ligne, chiffrés, et retrouvez-les sur un autre téléphone.")
                OngletsCompte(nouveau) { nouveau = it }
                Champ(identifiant, { identifiant = it }, "Identifiant Pollen-i : téléphone ou e-mail", Icons.Filled.Badge, "70 00 00 00")
                Text("Il sert seulement à vous reconnaître. Aucun message n'est envoyé et ce n'est pas une connexion à Gmail.", fontSize = 12.sp)
                ChampMotDePasse(motDePasse, { motDePasse = it }, "Mot de passe Pollen-i (8 caractères au moins)")
                if (nouveau) {
                    ChampMotDePasse(confirmationPasse, { confirmationPasse = it }, "Confirmer le mot de passe")
                    Text("Choisissez un mot de passe propre à Pollen-i, pas celui de Gmail. S'il est perdu, personne ne peut relire vos données.", fontSize = 12.sp)
                    Coche("Mon parent ou tuteur est d'accord pour ce compte", accord) { accord = it }
                    Button(modifier = Modifier.fillMaxWidth(), enabled = !occupe && accord, onClick = {
                        if (motDePasse != confirmationPasse) message("Les deux mots de passe sont différents.")
                        else faire("Création du compte en cours…") { CompteEnLigne.entrer(contexte, identifiant, motDePasse, true, accord); CompteEnLigne.synchroniser(contexte) }
                    }) { Icon(Icons.Filled.PersonAdd, null); Text(" Créer Mon Compte") }
                } else {
                    if (demanderCode) Champ(totp, { totp = it }, "Code de l'application d'authentification (ou de secours)", Icons.Filled.Security, "123456")
                    Button(modifier = Modifier.fillMaxWidth(), enabled = !occupe, onClick = {
                        faire("Connexion en cours…") { CompteEnLigne.entrer(contexte, identifiant, motDePasse, false, false, totp); CompteEnLigne.synchroniser(contexte) }
                    }) { Icon(Icons.Filled.Login, null); Text(" Me Connecter") }
                    if (googleDisponible) {
                        HorizontalDivider()
                        OutlinedButton(modifier = Modifier.fillMaxWidth(), enabled = !occupe,
                            onClick = { ouvrirNavigateur(contexte, CompteEnLigne.adresseGoogle(contexte)) }) { Icon(Icons.Filled.AccountCircle, null); Text(" Se Connecter Avec Google") }
                        Text("Google fonctionne après l'avoir lié une fois à votre compte Pollen-i.", fontSize = 12.sp)
                    }
                }
                return@Column
            }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("👤 Connecté : ${CompteEnLigne.identifiant(contexte)}", fontWeight = FontWeight.Bold)
                    OutlinedButton(onClick = { CompteEnLigne.deconnecter(contexte); tour++; message("Déconnecté. Vos données restent sur ce téléphone.") }) {
                        Icon(Icons.Filled.Logout, null); Text(" Me Déconnecter") }
                }
            }
            if (!CompteEnLigne.cleConnue(contexte)) {
                // Connexion par Google sur un nouveau téléphone : le mot de passe est nécessaire pour déchiffrer
                ChampMotDePasse(motDePasse, { motDePasse = it }, "Mot de passe du compte, pour lire vos données")
                if (demanderCode) Champ(totp, { totp = it }, "Code de l'application d'authentification (ou de secours)", Icons.Filled.Security, "123456")
                Button(modifier = Modifier.fillMaxWidth(), enabled = !occupe && motDePasse.isNotEmpty(), onClick = {
                    faire("Vérification en cours…") { CompteEnLigne.entrer(contexte, CompteEnLigne.identifiant(contexte), motDePasse, false, false, totp); CompteEnLigne.synchroniser(contexte) }
                }) { Icon(Icons.Filled.LockOpen, null); Text(" Déverrouiller Mes Données") }
            } else {
                val quand = CompteEnLigne.derniere(contexte)
                Text(if (quand == 0L) "Pas encore synchronisé." else "Dernière synchronisation : ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(quand))}", fontSize = 13.sp)
                if (CompteEnLigne.conflit(contexte)) {
                    Text("⚠ Ce téléphone et la version en ligne ont tous deux changé. Choisissez : l'autre version sera remplacée.", color = MaterialTheme.colorScheme.error)
                    Button(modifier = Modifier.fillMaxWidth(), enabled = !occupe, onClick = { faire("Envoi en cours…") { CompteEnLigne.synchroniser(contexte, Action.ENVOYER) } }) {
                        Icon(Icons.Filled.PhoneAndroid, null); Text(" Garder Ce Téléphone") }
                    OutlinedButton(modifier = Modifier.fillMaxWidth(), enabled = !occupe, onClick = { faire("Réception en cours…") { CompteEnLigne.synchroniser(contexte, Action.RECEVOIR) } }) {
                        Icon(Icons.Filled.CloudDownload, null); Text(" Prendre La Version En Ligne") }
                } else Button(modifier = Modifier.fillMaxWidth(), enabled = !occupe, onClick = { faire("Synchronisation en cours…") { CompteEnLigne.synchroniser(contexte) } }) {
                    Icon(Icons.Filled.Sync, null); Text(" Synchroniser Maintenant") }
                Text("La synchronisation se fait aussi à chaque ouverture de l'application.", fontSize = 12.sp)
            }
            if (google.isNotEmpty()) {
                Text("Google lié : $google", fontSize = 13.sp)
                TextButton(onClick = { confirmation = "delier" }) { Icon(Icons.Filled.LinkOff, null); Text(" Retirer La Liaison Google") }
            } else if (googleDisponible) OutlinedButton(modifier = Modifier.fillMaxWidth(), enabled = !occupe, onClick = {
                portee.launch {
                    message("Ouverture de Google en cours…")
                    runCatching { ouvrirNavigateur(contexte, CompteEnLigne.adresseLiaisonGoogle(contexte)) }.onFailure { message("Impossible d'ouvrir Google.") }
                }
            }) { Icon(Icons.Filled.Link, null); Text(" Lier Mon Compte Google") }
            TextButton(onClick = { confirmation = "supprimer" }) { Icon(Icons.Filled.DeleteForever, null); Text(" Supprimer Mon Compte En Ligne") }
            if (confirmation.isNotEmpty()) {
                ChampMotDePasse(motDePasse, { motDePasse = it }, "Mot de passe, pour confirmer")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = !occupe && motDePasse.isNotEmpty(), onClick = {
                        val quoi = confirmation
                        faire("Envoi en cours…") {
                            if (quoi == "delier") { CompteEnLigne.delierGoogle(contexte, motDePasse); google = ""; confirmation = ""; "Liaison Google retirée." }
                            else { CompteEnLigne.supprimer(contexte, motDePasse); confirmation = ""; "Compte en ligne supprimé. Vos données restent sur ce téléphone." }
                        }
                    }) { Icon(Icons.Filled.Check, null); Text(" Confirmer") }
                    OutlinedButton(onClick = { confirmation = ""; motDePasse = "" }) { Icon(Icons.Filled.Close, null); Text(" Annuler") }
                }
            }
        }
    }
}

/** Deux onglets : l'actif est en blanc gras sur bleu marine, avec un petit trait sous son texte. */
@Composable
private fun OngletsCompte(nouveau: Boolean, choisir: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(false to "J'ai Un Compte", true to "Nouveau Compte").forEach { (valeur, libelle) ->
            val actif = valeur == nouveau
            Column(Modifier.weight(1f).background(if (actif) Marine else Color.Transparent, MaterialTheme.shapes.medium)
                .clickable(role = Role.Tab) { choisir(valeur) }.semantics { selected = actif }.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Column(Modifier.width(IntrinsicSize.Max), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(libelle, color = if (actif) Color.White else Marine, fontWeight = if (actif) FontWeight.Bold else FontWeight.Normal)
                    Box(Modifier.fillMaxWidth().height(3.dp).background(if (actif) Miel else Color.Transparent))
                }
            }
        }
    }
}

/** Moyens de paiement disponibles, centrés sous « Mot de passe oublié » de l'écran d'ouverture (liste à compléter plus tard). */
@Composable
fun LogosPaiement() {
    Text("Paiements disponibles", Modifier.fillMaxWidth(), fontSize = 13.sp, textAlign = TextAlign.Center)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
        // Fond blanc : le logo PawaPay est noir et doit rester lisible en thème sombre
        listOf(R.drawable.logo_pawapay to "PawaPay", R.drawable.logo_pispi to "PI-SPI").forEach { (image, nom) ->
            Surface(color = Color.White, shape = RoundedCornerShape(6.dp)) {
                Image(painterResource(image), nom, Modifier.padding(4.dp).width(55.dp).height(17.dp), contentScale = ContentScale.Fit)
            }
        }
    }
}

