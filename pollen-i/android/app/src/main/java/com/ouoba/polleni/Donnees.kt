package com.ouoba.polleni

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

// ===== Les « fichiers de données » (équivalent d'une analyse HFSQL) =====

/** L'apprenant : une seule fiche par téléphone (id = 1). Le mot de passe n'est jamais gardé, seulement son empreinte. */
@Entity
data class Profil(
    @PrimaryKey val id: Int = 1,
    val nom: String,
    val classe: String,
    val whatsapp: String = "",
    val niveau: Niveau = Niveau.MOYEN,
    val sel: String,
    val empreinte: String,
    val biometrie: Boolean = false,
    /** Alertes de Liluvine : activées dès le départ. */
    val rappels: Boolean = true,
    val delaiMinutes: Int = 10,
    val alerteFin: Boolean = true,
    val meilleurePeriode: Periode = Periode.MATIN,
    val dureeMaxHeures: Int = 2,
    /** Alerte : volume (0 à 100), son ou musique choisi (vide = son du téléphone), sonner même en mode silencieux. */
    val volume: Int = 80,
    val sonUri: String = "",
    val sonNom: String = "",
    val sonneEnSilencieux: Boolean = false,
    /** Enregistrement des trajets : désactivé tant que l'apprenant (ou son parent) ne l'a pas demandé. */
    val suiviTrajets: Boolean = false,
)

/** Une page de cours photographiée (ou importée), rangée par matière et chapitre. */
@Entity
data class Cours(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val matiereId: Long,
    val chapitre: String = "",
    val fichier: String,          // nom du fichier image dans le dossier « cours » de l'application
    val note: String = "",
    val ajouteLe: Long,           // date et heure en millisecondes
)

/** Un point d'un trajet. */
@Entity
data class Position(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val quand: Long,
    val latitude: Double,
    val longitude: Double,
    val precisionMetres: Int,
)

/** Une matière. Coefficient 1 par défaut. Semestre, UE et crédits ne servent qu'au régime LMD. */
@Entity
data class Matiere(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nom: String,
    val coefficient: Double = 1.0,
    val difficulte: Difficulte = Difficulte.MOYENNE,
    val semestre: String = "",
    val ue: String = "",
    val credits: Int = 0,
    /** Semaine (date du lundi) où une séance de cette matière a été manquée : elle pèse alors un peu plus. */
    val manqueeSemaine: String = "",
)

/** Un créneau de la semaine : libre pour étudier, ou bloqué par une activité (sport, cours…). jour : 1 = lundi. */
@Entity
data class Creneau(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val jour: Int,
    val debut: Int,          // en minutes depuis minuit (7 h = 420)
    val fin: Int,
    val bloque: Boolean = false,
    val libelle: String = "",
)

/** Une séance du planning hebdomadaire. */
@Entity
data class Seance(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val jour: Int,
    val debut: Int,
    val fin: Int,
    val matiereId: Long,
    val statut: Statut = Statut.PREVUE,
    /** Semaine (date du lundi) à laquelle le statut « faite » ou « manquée » se rapporte. */
    val statutSemaine: String = "",
)

// ===== Les listes finies =====
enum class Niveau(val libelle: String) { SIMPLE("Simple"), MOYEN("Moyen"), AVANCE("Avancé") }
enum class Difficulte(val libelle: String, val facteur: Double) { FACILE("Facile", 1.0), MOYENNE("Moyenne", 1.25), DIFFICILE("Difficile", 1.5) }
enum class Periode(val libelle: String) { MATIN("Matin"), APRES_MIDI("Après-Midi"), SOIR("Soir") }
enum class Statut { PREVUE, FAITE, MANQUEE }

// ===== Les requêtes (équivalent des HAjoute / HModifie / HSupprime) =====
@Dao
interface Acces {
    @Query("SELECT * FROM Profil WHERE id = 1") fun profil(): Flow<Profil?>
    @Query("SELECT * FROM Profil WHERE id = 1") suspend fun lireProfil(): Profil?
    @Upsert suspend fun enregistrer(p: Profil)

    @Query("SELECT * FROM Matiere ORDER BY id") fun matieres(): Flow<List<Matiere>>
    @Query("SELECT * FROM Matiere ORDER BY id") suspend fun lireMatieres(): List<Matiere>
    @Upsert suspend fun enregistrer(m: Matiere)
    @Delete suspend fun supprimer(m: Matiere)

    @Query("SELECT * FROM Creneau ORDER BY jour, debut") fun creneaux(): Flow<List<Creneau>>
    @Query("SELECT * FROM Creneau ORDER BY jour, debut") suspend fun lireCreneaux(): List<Creneau>
    @Upsert suspend fun enregistrer(c: Creneau)
    @Insert suspend fun ajouter(c: List<Creneau>)
    @Delete suspend fun supprimer(c: Creneau)

    @Query("SELECT * FROM Seance ORDER BY jour, debut") fun seances(): Flow<List<Seance>>
    @Query("SELECT * FROM Seance ORDER BY jour, debut") suspend fun lireSeances(): List<Seance>
    @Upsert suspend fun enregistrer(s: Seance)
    @Insert suspend fun ajouterSeances(s: List<Seance>)
    @Query("DELETE FROM Seance") suspend fun viderSeances()
    @Query("DELETE FROM Seance WHERE matiereId = :id") suspend fun supprimerSeancesDe(id: Long)

    @Query("SELECT * FROM Cours ORDER BY ajouteLe") fun cours(): Flow<List<Cours>>
    @Upsert suspend fun enregistrer(c: Cours)
    @Delete suspend fun supprimer(c: Cours)

    @Query("SELECT * FROM Position ORDER BY quand DESC") fun positions(): Flow<List<Position>>
    @Insert suspend fun ajouter(p: Position)
    @Query("DELETE FROM Position WHERE quand < :limite") suspend fun purgerPositions(limite: Long)
    @Query("DELETE FROM Position") suspend fun viderPositions()

    /** Remplace tout le planning d'un seul bloc (transaction : tout ou rien). */
    @Transaction suspend fun remplacerPlanning(s: List<Seance>) { viderSeances(); ajouterSeances(s) }

    /** Marque une séance faite ou manquée ; une séance manquée pèsera plus la semaine suivante. */
    @Transaction suspend fun noter(id: Long, statut: Statut, semaine: String) {
        val s = lireSeances().firstOrNull { it.id == id } ?: return
        enregistrer(s.copy(statut = statut, statutSemaine = semaine))
        if (statut == Statut.MANQUEE) lireMatieres().firstOrNull { it.id == s.matiereId }?.let { enregistrer(it.copy(manqueeSemaine = semaine)) }
    }
}

/** La base de données du téléphone. */
@Database(entities = [Profil::class, Matiere::class, Creneau::class, Seance::class, Cours::class, Position::class], version = 2, exportSchema = false)
abstract class Base : RoomDatabase() {
    abstract fun acces(): Acces

    companion object {
        @Volatile private var instance: Base? = null

        /** Passage de la version 1 à la version 2 : on ajoute des colonnes et des fichiers, sans rien perdre. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                listOf("volume INTEGER NOT NULL DEFAULT 80", "sonUri TEXT NOT NULL DEFAULT ''", "sonNom TEXT NOT NULL DEFAULT ''",
                    "sonneEnSilencieux INTEGER NOT NULL DEFAULT 0", "suiviTrajets INTEGER NOT NULL DEFAULT 0")
                    .forEach { db.execSQL("ALTER TABLE Profil ADD COLUMN $it") }
                db.execSQL("CREATE TABLE IF NOT EXISTS `Cours` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `matiereId` INTEGER NOT NULL, `chapitre` TEXT NOT NULL, `fichier` TEXT NOT NULL, `note` TEXT NOT NULL, `ajouteLe` INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `Position` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `quand` INTEGER NOT NULL, `latitude` REAL NOT NULL, `longitude` REAL NOT NULL, `precisionMetres` INTEGER NOT NULL)")
            }
        }

        /** Une seule connexion ouverte pour toute l'application. */
        fun ouvrir(contexte: Context): Base = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(contexte.applicationContext, Base::class.java, "polleni.db").addMigrations(MIGRATION_1_2).build().also { instance = it }
        }
    }
}
