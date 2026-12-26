package com.ouoba.polleni.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.ouoba.polleni.*
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch

private fun ouvrirNavigateur(c: Context, adresse: String) = c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(adresse)))

// ===== Mon compte en ligne : connexion, synchronisation, Google, suppression =====
@Composable
fun EcranCompte() {
    val contexte = LocalContext.current
    val portee = rememberCoroutineScope()
    var tour by remember { mutableIntStateOf(0) }                  // relit l'état du compte à l'écran
    var occupe by remember { mutableStateOf(false) }
    var identifiant by remember { mutableStateOf("") }
    var motDePasse by remember { mutableStateOf("") }
    var accord by remember { mutableStateOf(false) }
    var google by remember { mutableStateOf("") }                  // e-mail Google lié
    var googleDisponible by remember { mutableStateOf(false) }
    var confirmation by remember { mutableStateOf("") }            // « delier » ou « supprimer » : mot de passe redemandé
    fun message(t: String) = Toast.makeText(contexte, t, Toast.LENGTH_LONG).show()

    fun faire(annonce: String, travail: suspend () -> String) = portee.launch {
        occupe = true
        message(annonce)
        message(runCatching { travail() }.getOrElse { if (it is IllegalStateException) it.message ?: "Impossible." else "Impossible : vérifiez la connexion Internet." })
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
                Champ(identifiant, { identifiant = it }, "E-mail ou numéro de téléphone", Icons.Filled.Person, "awa.badini@gmail.com")
                ChampMotDePasse(motDePasse, { motDePasse = it }, "Mot de passe (8 caractères au moins)")
                Text("Ce mot de passe chiffre vos données : s'il est perdu, personne ne peut les relire.", fontSize = 12.sp)
                Button(modifier = Modifier.fillMaxWidth(), enabled = !occupe, onClick = {
                    faire("Connexion en cours…") { CompteEnLigne.entrer(contexte, identifiant, motDePasse, false, false); CompteEnLigne.synchroniser(contexte) }
                }) { Icon(Icons.Filled.Login, null); Text(" Me Connecter") }
                Coche("Mon parent ou tuteur est d'accord pour ce compte", accord) { accord = it }
                OutlinedButton(modifier = Modifier.fillMaxWidth(), enabled = !occupe && accord, onClick = {
                    faire("Création du compte en cours…") { CompteEnLigne.entrer(contexte, identifiant, motDePasse, true, accord); CompteEnLigne.synchroniser(contexte) }
                }) { Icon(Icons.Filled.PersonAdd, null); Text(" Créer Mon Compte") }
                if (googleDisponible) OutlinedButton(modifier = Modifier.fillMaxWidth(), enabled = !occupe,
                    onClick = { ouvrirNavigateur(contexte, CompteEnLigne.adresseGoogle()) }) { Icon(Icons.Filled.AccountCircle, null); Text(" Se Connecter Avec Google") }
                return@Column
            }
            Text("👤 ${CompteEnLigne.identifiant(contexte)}", fontWeight = FontWeight.Bold)
            if (!CompteEnLigne.cleConnue(contexte)) {
                // Connexion par Google sur un nouveau téléphone : le mot de passe est nécessaire pour déchiffrer
                ChampMotDePasse(motDePasse, { motDePasse = it }, "Mot de passe du compte, pour lire vos données")
                Button(modifier = Modifier.fillMaxWidth(), enabled = !occupe && motDePasse.isNotEmpty(), onClick = {
                    faire("Vérification en cours…") { CompteEnLigne.entrer(contexte, CompteEnLigne.identifiant(contexte), motDePasse, false, false); CompteEnLigne.synchroniser(contexte) }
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
            OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = { CompteEnLigne.deconnecter(contexte); tour++; message("Déconnecté. Vos données restent sur ce téléphone.") }) {
                Icon(Icons.Filled.Logout, null); Text(" Me Déconnecter") }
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
