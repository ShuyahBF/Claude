package com.ouoba.polleni.ui

import kotlinx.coroutines.launch
import com.ouoba.polleni.Tele
import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.WindowInsets
import com.ouoba.polleni.nombreATraiter
import com.ouoba.polleni.BuildConfig
import com.ouoba.polleni.BulletinParents
import com.ouoba.polleni.Droits
import com.ouoba.polleni.Module
import com.ouoba.polleni.PartageSuivi
import com.ouoba.polleni.Avis
import com.ouoba.polleni.ClasseEspaces
import com.ouoba.polleni.Espaces
import com.ouoba.polleni.Nouveautes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.ouoba.polleni.Modele
import com.ouoba.polleni.actualiser
import com.ouoba.polleni.dernierPassage
import com.ouoba.polleni.derniereVisite
import com.ouoba.polleni.heurePassage
import com.ouoba.polleni.nouveautes
import com.ouoba.polleni.passageDu

// ===== Aiguillage : inscription, verrou, puis les onglets. La barre « Pollen-i » reste sur tous les écrans. =====

enum class Onglet(val libelle: String, val picto: ImageVector, val enBas: Boolean = false, val dansPlus: Boolean = false) {
    PLANNING("Planning", Icons.Filled.CalendarMonth, enBas = true),
    MATIERES("Matières", Icons.Filled.MenuBook, enBas = true),
    COURS("Cours", Icons.Filled.PhotoCamera, enBas = true),
    EVAL("Eval", Icons.Filled.School, enBas = true),
    PLUS("Plus", Icons.Filled.Apps, enBas = true),
    ECHEANCES("Échéances", Icons.Filled.Event, dansPlus = true),
    ACTUALITES("Actualités", Icons.Filled.Newspaper, dansPlus = true),
    MEDICAMENTS("Mes Médicaments", Icons.Filled.Medication, dansPlus = true),
    METEO("Météo", Icons.Filled.WbSunny, dansPlus = true),
    JOURNAL("Journal Intime", Icons.Filled.AutoStories, dansPlus = true),
    COMPTE("Mon Compte En Ligne", Icons.Filled.CloudSync, dansPlus = true),
    CONCENTRATION("Concentration", Icons.Filled.CenterFocusStrong, dansPlus = true),
    ABONNEMENT("Abonnement", Icons.Filled.WorkspacePremium, dansPlus = true),
    CLASSES("Mes Classes", Icons.Filled.Groups, dansPlus = true),
    PARENTS("Mes Parents", Icons.Filled.FamilyRestroom, dansPlus = true),
    PORTEFEUILLE("Portefeuille", Icons.Filled.Wallet, dansPlus = true),
    CRENEAUX("Mes Horaires", Icons.Filled.Schedule),       // dans la barre du haut
    PROFIL("Mon Profil", Icons.Filled.Person),             // dans la barre du haut
}

/** Barre horizontale en haut de chaque écran : le nom de l'application, puis les raccourcis. */
@Composable
private fun BarreAppli(actions: @Composable RowScope.() -> Unit = {}, retour: String? = null) {
    Column(Modifier.fillMaxWidth().background(Marine)) {
    Row(Modifier.fillMaxWidth().background(Marine).statusBarsPadding().height(56.dp).padding(start = if (retour != null) 4.dp else 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        // La flèche « écran précédent » juste avant le titre : aucune ligne de plus, l'écran garde toute sa hauteur
        if (retour != null) {
            val arriere = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
            IconButton(onClick = { arriere?.onBackPressed() }) { Icon(Icons.Filled.ArrowBack, "Écran précédent", tint = Color.White) }
        }
        Text("Pollen-i", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        actions()
    }
    }
}

@Composable
private fun SousLaBarre(actions: @Composable RowScope.() -> Unit = {}, retour: String? = null, contenu: @Composable BoxScope.() -> Unit) {
    Column(Modifier.fillMaxSize()) {
        BarreAppli(actions, retour)
        BandeauMiseAJour()
        Box(Modifier.weight(1f).fillMaxWidth().consumeWindowInsets(WindowInsets.statusBars), content = contenu)
    }
}

@Composable
fun Application(modele: Modele) {
    val lu by modele.profil.collectAsState()
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        val profil = lu?.profil
        // Profil ouvert : la discussion du support porte son nom et son numéro ; sinon celle de la page d'ouverture
        val ouvert = profil != null && modele.ouvert
        val nomProfil = if (ouvert) profil!!.nom else ""
        val numeroProfil = if (ouvert) profil!!.whatsapp else ""
        CompositionLocalProvider(LocalSupport provides rememberSupport(ouvert, nomProfil)) {
            Box(Modifier.fillMaxSize()) {
                when {
                    lu == null -> SousLaBarre {}                         // lecture de la base en cours
                    profil == null -> SousLaBarre { EcranInscription(modele) }
                    !modele.ouvert -> SousLaBarre { EcranVerrou(modele, profil) }
                    else -> PorteAcces { Principal(modele, profil.rappels) }
                }
                key(ouvert) { FenetreSupport(nomProfil, numeroProfil) }
                GardeTempsEcran()                                  // 1 h 30 au plus, puis la pause
                val ici = androidx.compose.ui.platform.LocalContext.current
                // La télé reçoit les changements au fil de l'eau (rien n'est envoyé si rien n'a changé)
                LaunchedEffect(Unit) {
                    com.ouoba.polleni.Tele.charger(ici)
                    while (true) {
                        withContext(Dispatchers.IO) { runCatching { com.ouoba.polleni.Tele.synchroniser(ici) } }
                        kotlinx.coroutines.delay(if (com.ouoba.polleni.Tele.suit) 3_000L else 15_000L)
                    }
                }
                // La télé veut-elle suivre ? Question toutes les 4 s si elle est allumée, sinon toutes les 30 s
                LaunchedEffect(com.ouoba.polleni.Tele.diffuse) {
                    while (com.ouoba.polleni.Tele.diffuse) {
                        val allumee = withContext(Dispatchers.IO) { runCatching { com.ouoba.polleni.Tele.regarder(ici) }.getOrDefault(false) }
                        kotlinx.coroutines.delay(if (allumee) 4_000L else 30_000L)
                    }
                }
                // Chaque changement de page part vers la télé, après que ses révisions y sont à jour
                val ou = if (com.ouoba.polleni.Tele.suit) com.ouoba.polleni.Tele.ou()?.toString() else null
                LaunchedEffect(ou) {
                    if (ou == null) return@LaunchedEffect
                    kotlinx.coroutines.delay(300)
                    withContext(Dispatchers.IO) {
                        runCatching { com.ouoba.polleni.Tele.synchroniser(ici) }
                        runCatching { com.ouoba.polleni.Tele.envoyerOu(ici, org.json.JSONObject(ou)) }
                    }
                }
            }
        }
    }
}

/** Toujours visible tant que la télé suit le téléphone, avec de quoi l'arrêter. */
@Composable
private fun BandeauSuivi() {
    val c = LocalContext.current
    val portee = rememberCoroutineScope()
    Row(Modifier.fillMaxWidth().background(Color(0xFF0A1E3D)).padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("📺 La télé suit mon téléphone", Modifier.weight(1f), color = Color.White, fontSize = 13.sp)
        TextButton(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp), modifier = Modifier.heightIn(min = 32.dp), onClick = {
            portee.launch {
                val dit = withContext(Dispatchers.IO) { runCatching { com.ouoba.polleni.Tele.arreterSuivi(c); "✓ La télé ne suit plus le téléphone." }.getOrElse { erreurTele(it) } }
                Avis.montrer(c, dit, false)
            }
        }) { Icon(Icons.Filled.Close, null, tint = Color(0xFFF6A35B)); Text(" Arrêter", color = Color(0xFFF6A35B), fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun Principal(modele: Modele, rappels: Boolean) {
    var onglet by remember { mutableStateOf(Onglet.PLANNING) }
    val enfant = Espaces.courant                       // vide = mon espace
    SideEffect { com.ouoba.polleni.Tele.onglet = onglet.name }
    DisposableEffect(Unit) { onDispose { com.ouoba.polleni.Tele.onglet = "" } }
    // Les écrans déjà vus, pour revenir en arrière
    val historique = remember { mutableStateListOf<Onglet>() }
    fun aller(vers: Onglet) {
        if (vers == onglet) return
        historique.add(onglet)
        if (historique.size > 30) historique.removeAt(0)
        onglet = vers
    }
    // Android 13 et plus : sans cette autorisation, aucune alerte de Liluvine ne peut s'afficher
    val demande = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(rappels) { if (rappels && Build.VERSION.SDK_INT >= 33) demande.launch(Manifest.permission.POST_NOTIFICATIONS) }

    // Pastille des actualités : articles apparus depuis la dernière visite ; relecture du jour si elle est due
    val contexte = LocalContext.current
    val sources by modele.sources.collectAsState()
    val articles by modele.articles.collectAsState()
    var vu by remember { mutableLongStateOf(derniereVisite(contexte)) }
    LaunchedEffect(Unit) {
        if (dernierPassage(contexte) > 0 && passageDu(dernierPassage(contexte), heurePassage(contexte))) actualiser(contexte)
    }
    LaunchedEffect(onglet) { vu = derniereVisite(contexte) }
    val nouveaux = if (onglet == Onglet.ACTUALITES) 0 else nouveautes(articles, sources, vu)

    // Bulle de l'onglet « Eval » : évaluations qui attendent encore une réponse
    val questions by modele.questions.collectAsState()
    val reponses by modele.reponses.collectAsState()
    val aTraiter = remember(questions, reponses) { nombreATraiter(questions, reponses) }
    LaunchedEffect(questions.size) { modele.rangerQuestions() }

    val tourNouveautes = Nouveautes.version.intValue
    val nouvellesEnfant = remember(tourNouveautes, enfant) { if (enfant.isEmpty()) emptyMap() else Nouveautes.lire(contexte, enfant) }
    val nouvellesEspaces = remember(tourNouveautes) { if (enfant.isEmpty()) Espaces.liste(contexte).sumOf { Nouveautes.total(contexte, it.id) } else 0 }
    val nouvellesClasses = remember(tourNouveautes) { if (enfant.isEmpty()) ClasseEspaces.liste(contexte).sumOf { Nouveautes.total(contexte, it.cle) } else 0 }
    LaunchedEffect(onglet, tourNouveautes) { if (enfant.isNotEmpty()) Nouveautes.vu(contexte, enfant, onglet.name) }

    // Droits (essai, formule) : relus à l'ouverture et à chaque changement d'écran ; la bulletin des parents suit
    var droit by remember { mutableStateOf(Droits.courant(contexte)) }
    LaunchedEffect(onglet) { droit = withContext(Dispatchers.IO) { Droits.actualiser(contexte) } }
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { if (BulletinParents.actif(contexte)) runCatching { BulletinParents.publier(contexte) } } }
    val heureSure = Droits.maintenant(contexte)
    val toujours = listOf(Onglet.PLUS, Onglet.ABONNEMENT, Onglet.COMPTE, Onglet.PROFIL, Onglet.PARENTS)
    val module = when (onglet) { Onglet.JOURNAL -> Module.JOURNAL; Onglet.CONCENTRATION -> Module.CONCENTRATION; Onglet.PORTEFEUILLE -> Module.PORTEFEUILLE; else -> null }
    val permis = ongletsPermis()
    val horsEspace = permis != null && onglet !in permis
    if (horsEspace) onglet = Onglet.PLANNING
    val verrouille = (droit.bloque(heureSure) && onglet !in toujours) || (module != null && !droit.permet(module, heureSure))

    var quitter by remember { mutableStateOf(false) }
    if (quitter) AlertDialog(
        onDismissRequest = { quitter = false },
        title = { Text("Quitter Pollen-i ?") },
        text = { Text("L'application se ferme et redemandera votre mot de passe. Vos alertes restent actives.") },
        confirmButton = { Button(onClick = { quitter = false; modele.verrouiller(); (contexte as? android.app.Activity)?.finishAndRemoveTask() }) {
            Icon(Icons.Filled.ExitToApp, null); Text(" Quitter") } },
        dismissButton = { TextButton(onClick = { quitter = false }) { Text("Annuler") } },
    )

    SousLaBarre({
        listOf(Onglet.CRENEAUX, Onglet.PROFIL).filter { permis == null || it in permis }.forEach { o ->
            IconButton(onClick = { aller(o) }, modifier = Modifier.semantics { selected = o == onglet }) {
                val teinte = if (o == onglet) Miel else Color.White
                if (o == Onglet.PROFIL) IconeProfil(o.picto, o.libelle, teinte) else Icon(o.picto, o.libelle, tint = teinte)
            }
        }
        BoutonSupport(Color.White)
        IconButton(onClick = { quitter = true }) { Icon(Icons.Filled.ExitToApp, "Quitter", tint = Color.White) }
    }, retour = if (historique.isNotEmpty() || onglet.dansPlus) onglet.libelle else null) {
        // La flèche et la touche Retour ramènent à l'écran précédent (ou au menu « Plus » s'il n'y en a pas)
        BackHandler(historique.isNotEmpty() || onglet.dansPlus) {
            onglet = if (historique.isNotEmpty()) historique.removeAt(historique.lastIndex) else Onglet.PLUS
        }
        // Lien de suivi ouvert depuis la page reçue par le parent
        LaunchedEffect(modele.suiviDemande.value) { if (modele.suiviDemande.value != null) aller(Onglet.PARENTS) }
        LaunchedEffect(modele.classeDemande.value) { if (modele.classeDemande.value != null) aller(Onglet.CLASSES) }
        // Partage et suivi : l'enfant reprend les apports du parent et publie ; le parent synchronise sa copie
        var dernierTour by remember { mutableLongStateOf(0L) }
        LaunchedEffect(onglet) {
            if (System.currentTimeMillis() - dernierTour < 60_000) return@LaunchedEffect
            dernierTour = System.currentTimeMillis()
            val apports = withContext(Dispatchers.IO) {
                when {
                    Espaces.enfant() -> { runCatching { Espaces.actualiser(contexte, enfant) }; 0 }
                    enfant.isNotEmpty() -> { runCatching { ClasseEspaces.synchroniser(contexte, enfant) }; 0 }
                    else -> {
                        // Dans mon espace : relève des enfants suivis et des classes, puis mon propre partage
                        Espaces.liste(contexte).forEach { runCatching { Espaces.actualiser(contexte, it.id) } }
                        ClasseEspaces.liste(contexte).forEach { runCatching { ClasseEspaces.synchroniser(contexte, it.cle) } }
                        if (PartageSuivi.actif(contexte)) runCatching { PartageSuivi.synchroniser(contexte) }.getOrDefault(0) else 0
                    }
                }
            }
            if (apports > 0) Avis.montrer(contexte, "👨‍👩‍👧 Votre parent a apporté $apports changement(s).", true)
        }
        // Qui suit un enfant choisit son espace à l'ouverture
        var choix by remember { mutableStateOf(!Espaces.choisi && (Espaces.liste(contexte).isNotEmpty() || ClasseEspaces.liste(contexte).isNotEmpty())) }
        if (choix) ChoixEspace { choix = false; Espaces.choisi = true }
        Scaffold(bottomBar = { BarreOnglets(if (onglet.dansPlus) Onglet.PLUS else onglet, nouveaux, aTraiter, if (enfant.isEmpty()) null else nouvellesEnfant, nouvellesEspaces + nouvellesClasses) { aller(it) } }) { marges ->
            Column(Modifier.fillMaxSize().padding(marges)) {
            if (com.ouoba.polleni.Tele.suit) BandeauSuivi()
            if (enfant.isNotEmpty()) Row(Modifier.fillMaxWidth().background(Miel), verticalAlignment = Alignment.CenterVertically) {
                Text(when {
                    Espaces.enfant() -> "👨‍👩‍👧 Espace de ${Espaces.nom(contexte)}"
                    Espaces.administration() -> "🏫 ${ClasseEspaces.nom(contexte, enfant)} (j'administre)"
                    else -> "🏫 Classe ${ClasseEspaces.nom(contexte, enfant)}"
                } + " · toucher pour changer", Modifier.weight(1f).clickable { choix = true }.padding(8.dp), fontSize = 13.sp, color = Marine)
                if (!Espaces.enfant()) BoutonClasse(enfant)
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (verrouille) EcranVerrouille(droit.bloque(heureSure), module, { aller(Onglet.PARENTS) }) { aller(Onglet.ABONNEMENT) }
                else when (onglet) {
                    Onglet.CLASSES -> EcranClasses(modele) { aller(Onglet.COMPTE) }
                    Onglet.PARENTS -> EcranParents(modele)
                    Onglet.PLANNING -> EcranPlanning(modele)
                    Onglet.MATIERES -> EcranMatieres(modele)
                    Onglet.COURS -> EcranCours(modele)
                    Onglet.ECHEANCES -> EcranEcheances(modele)
                    Onglet.EVAL -> EcranEvaluation(modele)
                    Onglet.PLUS -> EcranPlus(nouveaux, nouvellesEnfant, nouvellesEspaces, nouvellesClasses) { aller(it) }
                    Onglet.ACTUALITES -> EcranActualites(modele)
                    Onglet.MEDICAMENTS -> EcranMedicaments(modele)
                    Onglet.METEO -> EcranMeteo()
                    Onglet.JOURNAL -> EcranJournal(modele)
                    Onglet.CRENEAUX -> EcranCreneaux(modele)
                    Onglet.PROFIL -> EcranProfil(modele)
                    Onglet.COMPTE -> EcranCompte()
                    Onglet.ABONNEMENT -> EcranAbonnement { aller(Onglet.COMPTE) }
                    Onglet.CONCENTRATION -> com.ouoba.polleni.concentration.EcranConcentration()
                    Onglet.PORTEFEUILLE -> com.ouoba.polleni.portefeuille.EcranPortefeuille { aller(Onglet.PLUS) }
                }
            }
            }
        }
    }
}

/** Écrans disponibles dans l'espace d'un enfant suivi. */
private val ONGLETS_CLASSE = setOf(Onglet.PLANNING, Onglet.COURS, Onglet.EVAL, Onglet.PLUS, Onglet.CLASSES)
private val ONGLETS_ADMINISTRATION = setOf(Onglet.PLANNING, Onglet.MATIERES, Onglet.COURS, Onglet.EVAL, Onglet.PLUS, Onglet.CRENEAUX, Onglet.CLASSES)

/** Les écrans de l'espace affiché ; null dans mon propre espace (tout est permis). */
private fun ongletsPermis(): Set<Onglet>? = when {
    Espaces.enfant() -> ONGLETS_ENFANT
    Espaces.inscrit() -> ONGLETS_CLASSE
    Espaces.administration() -> ONGLETS_ADMINISTRATION
    else -> null
}

private val ONGLETS_ENFANT = setOf(Onglet.PLANNING, Onglet.MATIERES, Onglet.COURS, Onglet.EVAL, Onglet.PLUS, Onglet.ECHEANCES,
    Onglet.MEDICAMENTS, Onglet.CRENEAUX, Onglet.PARENTS)

/** Le menu « Plus » : les autres services de Pollen-i, en pictogrammes posés sur la page (aucun fond de bouton). */
/** Case de la page « Plus » : pictogramme et libellé, sans cadre ; la même pour tous les services. */
@Composable
internal fun TuilePlus(picto: ImageVector, libelle: String, modifier: Modifier, actif: Boolean = true, bulle: @Composable BoxScope.() -> Unit = {}, ouvrir: () -> Unit) {
    Column(modifier.clickable(enabled = actif, role = Role.Button, onClick = ouvrir).padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box {
            Icon(picto, null, tint = Feuille, modifier = Modifier.padding(horizontal = 10.dp).size(44.dp))
            bulle()
        }
        Text(libelle, fontSize = 12.sp, textAlign = TextAlign.Center)
    }
}

/** « Plus » → Guide : le guide d'utilisation en ligne (module par module) s'ouvre dans le navigateur du téléphone. */
@Composable
private fun TuileGuide(modifier: Modifier) {
    val c = LocalContext.current
    TuilePlus(Icons.Filled.Help, "Guide", modifier) {
        Avis.montrer(c, "Ouverture du guide en cours…", false)
        // Aucun navigateur sur le téléphone : on le dit au lieu de fermer l'application
        runCatching { c.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(ADRESSE_GUIDE))) }
            .onFailure { Avis.montrer(c, "Aucun navigateur pour ouvrir le guide : $ADRESSE_GUIDE") }
    }
}

internal const val ADRESSE_GUIDE = "https://api.sawalismartsystems.com/pollen-i/aide"

/** « Plus » → À Propos : l'éditeur, les droits, la version, et comment joindre l'équipe et Liluvine. */
@Composable
private fun TuileAPropos(modifier: Modifier) {
    val c = LocalContext.current
    var ouverte by remember { mutableStateOf(false) }
    // Ouvre un courriel, un appel ou le site ; sans application pour le faire, on le dit
    fun ouvrir(adresse: String) {
        runCatching { c.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(adresse))) }
            .onFailure { Avis.montrer(c, "Aucune application pour ouvrir : $adresse") }
    }
    TuilePlus(Icons.Filled.Info, "À Propos", modifier) { ouverte = true }
    if (ouverte) AlertDialog(
        onDismissRequest = { ouverte = false },
        title = { Text("À Propos De Pollen-i", fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Pollen-i", fontWeight = FontWeight.Bold, color = Marine)
                Text("Plateforme d'aide aux études : planning, cours, évaluations, progression.")
                Text("Version ${com.ouoba.polleni.BuildConfig.VERSION_NAME} · déployée le ${com.ouoba.polleni.BuildConfig.DEPLOYE_LE}", fontSize = 12.sp, color = Color.Gray)
                Text("Éditeur", fontWeight = FontWeight.Bold, color = Marine)
                Text("SAWALI SMART SYSTEMS SARL — Ouagadougou, Burkina Faso")
                Text("© 2026 SAWALI SMART SYSTEMS SARL. Tous droits réservés. Pollen-i, Liluvine et leurs logos appartiennent à SAWALI SMART SYSTEMS.", fontSize = 12.sp)
                Text("Nous Joindre", fontWeight = FontWeight.Bold, color = Marine)
                TextButton(onClick = { ouvrir("mailto:contact@sawalismartsystems.com") }) { Icon(Icons.Filled.Email, null); Text(" contact@sawalismartsystems.com") }
                TextButton(onClick = { ouvrir("tel:+22625658165") }) { Icon(Icons.Filled.Phone, null); Text(" +226 25 65 81 65") }
                TextButton(onClick = { ouvrir("https://sawalismartsystems.com") }) { Icon(Icons.Filled.Public, null); Text(" sawalismartsystems.com") }
                Text("Liluvine, Ta Coach", fontWeight = FontWeight.Bold, color = Marine)
                // Liluvine répond sur WhatsApp à ce numéro
                TextButton(onClick = { ouvrir("https://wa.me/22625658165") }) { Icon(Icons.Filled.Chat, null); Text(" WhatsApp : +226 25 65 81 65") }
            }
        },
        confirmButton = { TextButton(onClick = { ouverte = false }) { Icon(Icons.Filled.Close, null); Text(" Fermer") } },
    )
}

@Composable
internal fun EcranPlus(nouveaux: Int, enfant: Map<String, Int> = emptyMap(), espaces: Int = 0, classes: Int = 0, ouvrir: (Onglet) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Plus De Services", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        val onglets = Onglet.entries.filter { o -> o.dansPlus && ongletsPermis().let { it == null || o in it } }
        val tuiles: List<@Composable (Modifier) -> Unit> = onglets.map<Onglet, @Composable (Modifier) -> Unit> { o ->
            { m ->
                TuilePlus(o.picto, o.libelle, m, bulle = {
                    if (o == Onglet.ACTUALITES && nouveaux > 0) Box(Modifier.align(Alignment.TopEnd)) { Compteur(nouveaux) }
                    val n = if (o == Onglet.PARENTS) espaces else if (o == Onglet.CLASSES) classes else enfant[o.name] ?: 0
                    if (n > 0) Box(Modifier.align(Alignment.TopEnd)) { Compteur(n, "nouveauté(s)") }
                }) { ouvrir(o) }
            }
        } + listOf<@Composable (Modifier) -> Unit>({ TuileIdentite(it) }, { TuileFormations(it) }, { TuileTempsEcran(it) }, { TuileTele(it) }, { TuileGuide(it) }, { TuileAPropos(it) })
        tuiles.chunked(3).forEach { rangee ->
            Row(Modifier.fillMaxWidth()) {
                rangee.forEach { it(Modifier.weight(1f)) }
                repeat(3 - rangee.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        TelechargerEtInstaller()
    }
}

/** L'onglet actif, et lui seul : texte blanc en gras sur bleu marine, petit trait miel sous le texte. */
@Composable
private fun BarreOnglets(actif: Onglet, nouveaux: Int, aTraiter: Int, enfant: Map<String, Int>?, espaces: Int, choisir: (Onglet) -> Unit) {
    Column(Modifier.fillMaxWidth().background(Color.White).navigationBarsPadding()) {
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Onglet.entries.filter { it.enBas }.forEach { o ->
            val choisi = o == actif
            val couleur = if (choisi) Color.White else Marine
            Column(
                Modifier.weight(1f).background(if (choisi) Marine else Color.Transparent, MaterialTheme.shapes.medium)
                    .clickable(role = Role.Tab) { choisir(o) }.semantics { selected = choisi }.padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box {
                    Icon(o.picto, null, tint = couleur, modifier = Modifier.padding(horizontal = 14.dp))
                    if (enfant == null || (!Espaces.enfant() && o == Onglet.EVAL)) {
                        if (o == Onglet.PLUS && nouveaux + espaces > 0) Box(Modifier.align(Alignment.TopEnd)) { Compteur(nouveaux + espaces, "nouveauté(s)") }
                        if (o == Onglet.EVAL && aTraiter > 0) Box(Modifier.align(Alignment.TopEnd)) { Compteur(aTraiter, "évaluation(s) à traiter") }
                    } else {
                        // Espace d'un enfant : la bulle dit ce qu'il a apporté ; « Plus » réunit ses échéances et ses médicaments
                        val n = if (o == Onglet.PLUS) (enfant["ECHEANCES"] ?: 0) + (enfant["MEDICAMENTS"] ?: 0) else enfant[o.name] ?: 0
                        if (n > 0) Box(Modifier.align(Alignment.TopEnd)) { Compteur(n, "nouveauté(s)") }
                    }
                }
                Column(Modifier.width(IntrinsicSize.Max), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(o.libelle, color = couleur, fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 1,
                        fontWeight = if (choisi) FontWeight.Bold else FontWeight.Normal)
                    Box(Modifier.fillMaxWidth().height(3.dp).background(if (choisi) Miel else Color.Transparent))
                }
            }
        }
    }
    Text("Version ${BuildConfig.VERSION_NAME}", fontSize = 10.sp, color = Color.Gray, textAlign = TextAlign.End,
        modifier = Modifier.fillMaxWidth().padding(end = 8.dp, bottom = 2.dp))
    }
}

/** Pastille rouge avec le nombre (99+ au plus). */
@Composable
private fun Compteur(nombre: Int, quoi: String = "nouvel(s) article(s)") = Text(if (nombre > 99) "99+" else "$nombre", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold,
    modifier = Modifier.background(Color(0xFFC62828), RoundedCornerShape(50)).padding(horizontal = 5.dp)
        .semantics { contentDescription = "$nombre $quoi" })

