package com.ouoba.polleni

import android.app.Application
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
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
    private val acces = Base.ouvrir(application).acces()
    private val partage = SharingStarted.Eagerly

    val profil = acces.profil().map { Lu(it) }.stateIn(viewModelScope, partage, null)
    val matieres = acces.matieres().stateIn(viewModelScope, partage, emptyList())
    val creneaux = acces.creneaux().stateIn(viewModelScope, partage, emptyList())
    val seances = acces.seances().stateIn(viewModelScope, partage, emptyList())

    // Verrouillage : l'application redemande le mot de passe après 5 minutes passées en arrière-plan
    var ouvert by mutableStateOf(false)
        private set
    private var quitteeA = 0L
    fun ouvrir() { ouvert = true }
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
        val p = acces.lireProfil() ?: return@launch
        val bon = withContext(Dispatchers.Default) { Securite.verifier(motDePasse, p) }
        if (bon) ouvrir()
        resultat(bon)
    }

    /** « Mot de passe oublié » : sans serveur, la seule issue est de tout effacer. */
    fun toutEffacer() = viewModelScope.launch {
        withContext(Dispatchers.IO) { Base.ouvrir(getApplication()).clearAllTables() }
        rearmer()
    }

    fun enregistrerProfil(p: Profil) = viewModelScope.launch { acces.enregistrer(p); rearmer() }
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

    fun noter(s: Seance, statut: Statut) = viewModelScope.launch { acces.noter(s.id, statut, semaineDe()) }

    /** Changement manuel de la matière d'une séance. */
    fun changerMatiere(s: Seance, matiereId: Long) = viewModelScope.launch {
        acces.enregistrer(s.copy(matiereId = matiereId, statut = Statut.PREVUE))
        rearmer()
    }
}
