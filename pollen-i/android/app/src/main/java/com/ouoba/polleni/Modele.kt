package com.ouoba.polleni

import android.app.Application
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Enveloppe qui distingue « pas encore lu » (null) de « lu, mais aucun profil ». */
data class Lu(val profil: Profil?)

// ===== Le « cerveau » des écrans : lit la base et exécute les actions =====
class Modele(application: Application) : AndroidViewModel(application) {
    /** Écran demandé de l'extérieur (ex. « Réglages » de la fenêtre de concentration) ; repris puis effacé par l'affichage. */
    val ongletDemande = androidx.compose.runtime.mutableStateOf<String?>(null)

    /** Demande de lien de suivi ouvert depuis la page reçue par le parent. */
    val suiviDemande = androidx.compose.runtime.mutableStateOf<String?>(null)

    /** Code d'inscription à une classe reçu par un lien. */
    val classeDemande = androidx.compose.runtime.mutableStateOf<String?>(null)

    // Les écrans montrent l'espace choisi : le mien, ou la copie d'un enfant suivi
    private val acces = Espaces.base(application).acces()
    private val partage = SharingStarted.Eagerly

    val profil = acces.profil().map { Lu(it) }.stateIn(viewModelScope, partage, null)
    val matieres = acces.matieres().stateIn(viewModelScope, partage, emptyList())
    val creneaux = acces.creneaux().stateIn(viewModelScope, partage, emptyList())
    val seances = acces.seances().stateIn(viewModelScope, partage, emptyList())

    val cours = acces.cours().stateIn(viewModelScope, partage, emptyList())
    val questions = acces.questions().stateIn(viewModelScope, partage, emptyList())
    val reponses = acces.reponses().stateIn(viewModelScope, partage, emptyList())
    val epreuves = acces.epreuves().stateIn(viewModelScope, partage, emptyList())
    fun rangerQuestions() = viewModelScope.launch { acces.rangerQuestions() }
    /** Nouvelle évaluation demandée à la main. */
    suspend fun composer(c: android.content.Context, matiere: Matiere, theme: String, pages: List<Cours>, nombre: Int, classe: String, niveau: String) =
        Epreuves.composer(c, acces, matiere, theme, pages, nombre, classe, niveau)
    fun enregistrer(q: Question) = viewModelScope.launch { acces.enregistrer(q) }
    /** Question à schéma : elle forme à elle seule une évaluation. */
    suspend fun ajouterSchema(matiere: Matiere, theme: String, fichier: String, question: String, attendu: String) {
        val maintenant = System.currentTimeMillis()
        acces.creerEpreuve(matiere.id, maintenant, listOf(Question(matiereId = matiere.id, theme = theme, question = question, attendu = attendu,
            creeLe = maintenant, schema = fichier)))
    }
    fun enregistrer(r: Reponse) = viewModelScope.launch { acces.enregistrer(r) }
    fun supprimer(q: Question) = viewModelScope.launch { acces.supprimer(q) }
    val positions = acces.positions().stateIn(viewModelScope, partage, emptyList())

    val echeances = acces.echeances().stateIn(viewModelScope, partage, emptyList())
    val sources = acces.sources().stateIn(viewModelScope, partage, emptyList())
    val articles = acces.articles().stateIn(viewModelScope, partage, emptyList())

    val medicaments = acces.medicaments().stateIn(viewModelScope, partage, emptyList())
    val prises = acces.prises(LocalDate.now().toEpochDay()).stateIn(viewModelScope, partage, emptyList())
    val journal = acces.journal().stateIn(viewModelScope, partage, emptyList())

    // Verrouillage : l'application redemande le mot de passe après 5 minutes passées en arrière-plan
    var ouvert by mutableStateOf(Espaces.deverrouille.also { Espaces.deverrouille = false })
        private set
    private var quitteeA = 0L
    fun ouvrir() { ouvert = true }
    fun verrouiller() { ouvert = false }
    fun enArrierePlan() { quitteeA = SystemClock.elapsedRealtime() }
    fun auRetour() { if (quitteeA > 0 && SystemClock.elapsedRealtime() - quitteeA > 5 * 60_000) ouvert = false }

    private suspend fun rearmer() = Rappels.programmer(getApplication())

    /** Création du compte local. Le calcul de l'empreinte est lent exprès : on le fait hors de l'écran. */
    fun creerCompte(nom: String, classe: String, whatsapp: String, niveau: Niveau, motDePasse: String, biometrie: Boolean) = viewModelScope.launch {
        val p = withContext(Dispatchers.Default) {
            val sel = Securite.nouveauSel()
            Profil(nom = nom, classe = classe, whatsapp = whatsapp, niveau = niveau, sel = sel,
                empreinte = Securite.empreinte(motDePasse, sel), biometrie = biometrie)
        }
        acces.enregistrer(p)
        ouvrir()
    }

    fun verifier(motDePasse: String, resultat: (Boolean) -> Unit) = viewModelScope.launch {
        // Toujours MON mot de passe actuel, même dans l'espace d'un enfant
        val p = Base.ouvrir(getApplication()).acces().lireProfil() ?: return@launch
        val bon = withContext(Dispatchers.Default) { Securite.verifier(motDePasse, p) }
        if (bon) ouvrir()
        resultat(bon)
    }

    /** « Mot de passe oublié » : sans serveur, la seule issue est de tout effacer. */
    fun toutEffacer() = viewModelScope.launch {
        ServiceTrajets.arreter(getApplication())
        Suivi.arreter(getApplication())
        getApplication<Application>().getSharedPreferences("suivi", 0).edit().clear().apply()
        getApplication<Application>().getSharedPreferences("presse", 0).edit().clear().apply()
        getApplication<Application>().getSharedPreferences("meteo", 0).edit().clear().apply()
        getApplication<Application>().getSharedPreferences("compte", 0).edit().clear().apply()
        getApplication<Application>().getSharedPreferences("suivi_parent", 0).edit().clear().apply()
        getApplication<Application>().getSharedPreferences("bulletin", 0).edit().clear().apply()
        withContext(Dispatchers.IO) { Espaces.liste(getApplication()).forEach { Espaces.retirer(getApplication(), it.id) }; ClasseEspaces.toutRetirer(getApplication()) }
        withContext(Dispatchers.IO) {
            Base.ouvrir(getApplication()).clearAllTables()
            dossierCours(getApplication()).deleteRecursively()
        }
        rearmer()
    }

    fun enregistrerProfil(p: Profil, apres: () -> Unit = {}) = viewModelScope.launch { acces.enregistrer(p); rearmer(); apres() }
    fun enregistrer(m: Matiere) = viewModelScope.launch { acces.enregistrer(m) }
    fun supprimer(m: Matiere) = viewModelScope.launch { acces.supprimerSeancesDe(m.id); acces.supprimer(m); rearmer() }
    fun enregistrer(c: Creneau) = viewModelScope.launch { acces.enregistrer(c) }
    fun supprimer(c: Creneau) = viewModelScope.launch { acces.supprimer(c) }

    /** Ajoute d'un coup les horaires courants, du lundi au samedi (seulement si aucun créneau n'existe). */
    fun creneauxHabituels() = viewModelScope.launch {
        if (acces.lireCreneaux().isNotEmpty()) return@launch
        acces.ajouter((1..6).flatMap { j -> listOf(Creneau(jour = j, debut = 420, fin = 600), Creneau(jour = j, debut = 900, fin = 1020)) })
    }

    /** Recalcule le planning de la semaine et rend un message de résultat (affiché en toast). */
    fun generer(message: (String) -> Unit) = viewModelScope.launch {
        val p = acces.lireProfil() ?: return@launch
        val passee = semaineDe(LocalDate.now().minusWeeks(1))
        val r = generer(acces.lireMatieres(), acces.lireCreneaux(), p.meilleurePeriode, p.dureeMaxHeures, passee)
        if (r.seances.isEmpty()) {
            message("Ajoutez au moins une matière et un créneau libre")
            return@launch
        }
        acces.remplacerPlanning(r.seances)
        rearmer()
        val total = r.minutesParMatiere.values.sum()
        val oubliees = acces.lireMatieres().size - r.minutesParMatiere.size
        message("Planning prêt : ${r.seances.size} séances, ${heure(total)} d'étude" +
            if (oubliees > 0) " ($oubliees matière(s) sans place : ajoutez des créneaux)" else "")
    }

    fun enregistrer(c: Cours) = viewModelScope.launch { acces.enregistrer(c) }
    fun supprimer(c: Cours) = viewModelScope.launch {
        acces.supprimer(c)
        withContext(Dispatchers.IO) { File(dossierCours(getApplication()), c.fichier).delete() }
    }
    fun effacerTrajets() = viewModelScope.launch { acces.viderPositions() }

    fun enregistrer(e: Echeance) = viewModelScope.launch { acces.enregistrer(e); rearmer() }
    fun supprimer(e: Echeance) = viewModelScope.launch { acces.supprimer(e); rearmer() }
    /** « C'est fait » : une échéance qui revient passe à la période suivante, les autres sont terminées. */
    fun faite(e: Echeance) = enregistrer(
        Frequence.valueOf(e.frequence).let { f ->
            if (f == Frequence.UNE_FOIS) e.copy(terminee = true)
            else e.copy(jour = echeanceSuivante(LocalDate.ofEpochDay(e.jour), f, e.jourRef, LocalDate.now()).toEpochDay())
        })
    fun enregistrer(s: Source) = viewModelScope.launch { acces.enregistrer(s) }
    fun supprimer(s: Source) = viewModelScope.launch { acces.viderArticles(s.id); acces.supprimer(s) }

    fun enregistrer(m: Medicament) = viewModelScope.launch { acces.enregistrer(m); rearmer() }
    fun supprimer(m: Medicament) = viewModelScope.launch { acces.viderPrises(m.id); acces.supprimer(m); rearmer() }
    fun cocher(p: Prise, pris: Boolean) = viewModelScope.launch { if (pris) acces.cocher(p) else acces.decocher(p) }
    fun enregistrer(e: Entree) = viewModelScope.launch { acces.enregistrer(e) }
    fun supprimer(e: Entree) = viewModelScope.launch { acces.supprimer(e) }

    fun noter(s: Seance, statut: Statut) = viewModelScope.launch { acces.noter(s.id, statut, semaineDe()) }

    /** Changement manuel de la matière d'une séance. */
    fun changerMatiere(s: Seance, matiereId: Long) = viewModelScope.launch {
        acces.enregistrer(s.copy(matiereId = matiereId, statut = Statut.PREVUE))
        rearmer()
    }
}
