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
    @ColumnInfo(defaultValue = "") val texte: String = "",       // texte de la page, lu par l'IA puis relu par l'apprenant
    @ColumnInfo(defaultValue = "") val marques: String = "",     // surlignages, notes et dessins (voir Marques)
)

/** Une échéance à ne pas manquer. « jour » = numéro du jour (LocalDate.toEpochDay). */
@Entity
data class Echeance(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val titre: String,
    val categorie: String = "",
    val jour: Long,
    val minute: Int = 8 * 60,
    val frequence: String = "UNE_FOIS",
    val jourRef: Int = 1,
    val joursAvant: Int = 3,
    val montant: Long = 0,
    val note: String = "",
    val terminee: Boolean = false,
)

/** Un média suivi (flux RSS ou Atom). */
@Entity
data class Source(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nom: String,
    val adresse: String,
    val categorie: String = "",
    val actif: Boolean = true,
    val pays: String = "",       // code à 2 lettres (drapeau) ; vide = deviné d'après l'adresse
    val majLe: Long = 0,         // dernière lecture réussie
    val erreur: String = "",     // raison du dernier échec, vide si tout va bien
)

/** Un article lu, gardé pour la lecture hors connexion. */
@Entity
data class Article(
    @PrimaryKey val lien: String,
    val sourceId: Long,
    val titre: String,
    val resume: String,
    val publieLe: Long,
    val image: String = "",      // adresse de l'illustration (hébergée par le média, jamais une vidéo)
    val premierVu: Long = 0,     // première apparition sur ce téléphone (pastille « Nouveau »)
    val ia: Boolean = false,     // résumé écrit par l'IA (sinon : début de l'article)
    val traduit: Boolean = false, // article anglais résumé en français
)

/** Un traitement : « heures » = liste « 08:00,20:00 » ; « fin » = 0 quand il n'y a pas de date de fin. */
@Entity
data class Medicament(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nom: String,
    val dose: String = "",
    val heures: String,
    val debut: Long,
    val fin: Long = 0,
    val note: String = "",
)

/** Une prise cochée (une ligne par médicament, jour et heure). */
@Entity(primaryKeys = ["medicamentId", "jour", "heure"])
data class Prise(val medicamentId: Long, val jour: Long, val heure: String)

/** Une page du journal intime : « contenu » est CHIFFRÉ (voir Coffre). */
@Entity
data class Entree(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val quand: Long,
    val humeur: String = "",
    val contenu: String,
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

/** Une question posée par Liluvine sur les cours d'une matière (« theme » = chapitre, vide = toute la matière). */
@Entity
data class Question(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val matiereId: Long,
    val theme: String = "",
    val question: String,
    val attendu: String = "",
    val creeLe: Long,
    @ColumnInfo(defaultValue = "0") val epreuveId: Long = 0,       // évaluation à laquelle la question appartient
    @ColumnInfo(defaultValue = "") val schema: String = "",        // image d'un schéma à annoter (formule PLATINIUM)
)

/** Une évaluation : une série de questions posée à un moment donné sur une matière. */
@Entity
data class Epreuve(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val matiereId: Long,
    val creeLe: Long,
)

/** Une réponse évaluée : chaque essai est gardé, pour mesurer la progression. */
@Entity
data class Reponse(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val questionId: Long,
    val quand: Long,
    val texte: String,
    val vocal: Boolean,
    val delaiSec: Int,
    val note: Double,
    val exactitude: Double,
    val qualite: Double,
    val commentaire: String = "",
    val corrige: String = "",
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
    @Query("SELECT * FROM Position WHERE quand > :depuis ORDER BY quand LIMIT 50") suspend fun positionsDepuis(depuis: Long): List<Position>
    @Query("DELETE FROM Position WHERE quand < :limite") suspend fun purgerPositions(limite: Long)
    @Query("DELETE FROM Position") suspend fun viderPositions()

    @Query("SELECT * FROM Echeance ORDER BY jour, minute") fun echeances(): Flow<List<Echeance>>
    @Query("SELECT * FROM Echeance") suspend fun lireEcheances(): List<Echeance>
    @Upsert suspend fun enregistrer(e: Echeance)
    @Delete suspend fun supprimer(e: Echeance)

    @Query("SELECT * FROM Source ORDER BY categorie, nom") fun sources(): Flow<List<Source>>
    @Query("SELECT * FROM Source") suspend fun lireSources(): List<Source>
    @Upsert suspend fun enregistrer(s: Source)
    @Delete suspend fun supprimer(s: Source)

    @Query("SELECT * FROM Article ORDER BY publieLe DESC") fun articles(): Flow<List<Article>>
    @Query("DELETE FROM Article WHERE sourceId = :source") suspend fun viderArticles(source: Long)
    @Query("SELECT * FROM Article") suspend fun lireArticles(): List<Article>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun ajouterArticles(a: List<Article>)
    @Transaction suspend fun remplacerArticles(source: Long, a: List<Article>) { viderArticles(source); ajouterArticles(a) }

    @Query("SELECT * FROM Medicament ORDER BY nom") fun medicaments(): Flow<List<Medicament>>
    @Query("SELECT * FROM Medicament") suspend fun lireMedicaments(): List<Medicament>
    @Upsert suspend fun enregistrer(m: Medicament)
    @Delete suspend fun supprimer(m: Medicament)
    @Query("SELECT * FROM Prise WHERE jour >= :depuis") fun prises(depuis: Long): Flow<List<Prise>>
    @Query("SELECT * FROM Prise WHERE jour = :jour") suspend fun lirePrises(jour: Long): List<Prise>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun cocher(p: Prise)
    @Delete suspend fun decocher(p: Prise)
    @Query("DELETE FROM Prise WHERE medicamentId = :medicament") suspend fun viderPrises(medicament: Long)

    @Query("SELECT * FROM Entree ORDER BY quand DESC") fun journal(): Flow<List<Entree>>
    @Upsert suspend fun enregistrer(e: Entree)
    @Delete suspend fun supprimer(e: Entree)

    @Query("SELECT * FROM Question ORDER BY creeLe DESC, id") fun questions(): Flow<List<Question>>
    @Upsert suspend fun enregistrer(q: Question)
    @Delete suspend fun effacer(q: Question)
    @Query("SELECT * FROM Reponse ORDER BY quand") fun reponses(): Flow<List<Reponse>>
    @Insert suspend fun enregistrer(r: Reponse)
    @Query("DELETE FROM Reponse WHERE questionId = :question") suspend fun viderReponses(question: Long)
    @Transaction suspend fun supprimer(q: Question) { viderReponses(q.id); effacer(q); purgerEpreuves() }

    @Query("SELECT * FROM Question") suspend fun lireQuestions(): List<Question>
    @Query("SELECT * FROM Reponse") suspend fun lireReponses(): List<Reponse>
    @Query("SELECT * FROM Cours") suspend fun lireCours(): List<Cours>
    @Query("SELECT * FROM Epreuve ORDER BY creeLe DESC") fun epreuves(): Flow<List<Epreuve>>
    @Insert suspend fun ajouter(e: Epreuve): Long
    @Query("DELETE FROM Epreuve WHERE id NOT IN (SELECT epreuveId FROM Question)") suspend fun purgerEpreuves()

    @Transaction suspend fun creerEpreuve(matiereId: Long, quand: Long, questions: List<Question>) {
        val id = ajouter(Epreuve(matiereId = matiereId, creeLe = quand))
        questions.forEach { enregistrer(it.copy(epreuveId = id)) }
    }

    /** Les questions d'avant la version 1.16 (ou reprises d'une ancienne sauvegarde) : une évaluation par matière et par minute. */
    @Transaction suspend fun rangerQuestions() {
        lireQuestions().filter { it.epreuveId == 0L }.groupBy { it.matiereId to it.creeLe / 60_000 }.forEach { (cle, liste) ->
            creerEpreuve(cle.first, liste.minOf { it.creeLe }, liste)
        }
    }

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
@Database(entities = [Profil::class, Matiere::class, Creneau::class, Seance::class, Cours::class, Position::class, Echeance::class, Source::class, Article::class, Medicament::class, Prise::class, Entree::class, Question::class, Reponse::class, Epreuve::class], version = 9, exportSchema = false)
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

        /** Version 7 : les évaluations (séries de questions) ; les questions déjà là sont rangées ensuite par l'application. */
        /** Version 8 : surlignages, notes et dessins sur les pages de cours. */
        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) = db.execSQL("ALTER TABLE Cours ADD COLUMN marques TEXT NOT NULL DEFAULT ''")
        }

        /** Version 9 : questions accompagnées d'un schéma. */
        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) = db.execSQL("ALTER TABLE Question ADD COLUMN `schema` TEXT NOT NULL DEFAULT ''")
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `Epreuve` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `matiereId` INTEGER NOT NULL, `creeLe` INTEGER NOT NULL)")
                db.execSQL("ALTER TABLE Question ADD COLUMN epreuveId INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** Version 6 : les questions de Liluvine et les réponses évaluées. */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `Question` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `matiereId` INTEGER NOT NULL, `theme` TEXT NOT NULL, `question` TEXT NOT NULL, `attendu` TEXT NOT NULL, `creeLe` INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `Reponse` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `questionId` INTEGER NOT NULL, `quand` INTEGER NOT NULL, `texte` TEXT NOT NULL, `vocal` INTEGER NOT NULL, `delaiSec` INTEGER NOT NULL, `note` REAL NOT NULL, `exactitude` REAL NOT NULL, `qualite` REAL NOT NULL, `commentaire` TEXT NOT NULL, `corrige` TEXT NOT NULL)")
            }
        }

        /** Version 5 : texte des pages de cours (lecture par l'IA) ; les pages existantes sont gardées. */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) = db.execSQL("ALTER TABLE Cours ADD COLUMN texte TEXT NOT NULL DEFAULT ''")
        }

        /** Version 4 : actualités comme sur auRor (pays, illustration, nouveauté, résumé par l'IA). */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                listOf("pays TEXT NOT NULL DEFAULT ''", "majLe INTEGER NOT NULL DEFAULT 0", "erreur TEXT NOT NULL DEFAULT ''")
                    .forEach { db.execSQL("ALTER TABLE Source ADD COLUMN $it") }
                listOf("image TEXT NOT NULL DEFAULT ''", "premierVu INTEGER NOT NULL DEFAULT 0", "ia INTEGER NOT NULL DEFAULT 0",
                    "traduit INTEGER NOT NULL DEFAULT 0").forEach { db.execSQL("ALTER TABLE Article ADD COLUMN $it") }
            }
        }

        /** Version 3 : échéances, actualités, médicaments et journal. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `Echeance` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `titre` TEXT NOT NULL, `categorie` TEXT NOT NULL, `jour` INTEGER NOT NULL, `minute` INTEGER NOT NULL, `frequence` TEXT NOT NULL, `jourRef` INTEGER NOT NULL, `joursAvant` INTEGER NOT NULL, `montant` INTEGER NOT NULL, `note` TEXT NOT NULL, `terminee` INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `Source` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `nom` TEXT NOT NULL, `adresse` TEXT NOT NULL, `categorie` TEXT NOT NULL, `actif` INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `Article` (`lien` TEXT NOT NULL, `sourceId` INTEGER NOT NULL, `titre` TEXT NOT NULL, `resume` TEXT NOT NULL, `publieLe` INTEGER NOT NULL, PRIMARY KEY(`lien`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `Medicament` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `nom` TEXT NOT NULL, `dose` TEXT NOT NULL, `heures` TEXT NOT NULL, `debut` INTEGER NOT NULL, `fin` INTEGER NOT NULL, `note` TEXT NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `Prise` (`medicamentId` INTEGER NOT NULL, `jour` INTEGER NOT NULL, `heure` TEXT NOT NULL, PRIMARY KEY(`medicamentId`, `jour`, `heure`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `Entree` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `quand` INTEGER NOT NULL, `humeur` TEXT NOT NULL, `contenu` TEXT NOT NULL)")
            }
        }

        private fun construire(contexte: Context, nom: String) = Room.databaseBuilder(contexte.applicationContext, Base::class.java, nom)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9).build()

        /** MA base : une seule connexion pour toute l'application (alertes et travaux de fond s'en servent toujours). */
        fun ouvrir(contexte: Context): Base = instance ?: synchronized(this) {
            instance ?: construire(contexte, "polleni.db").also { instance = it }
        }

        private val espaces = HashMap<String, Base>()

        /** La base de l'espace d'un enfant suivi : un fichier à part. */
        fun espace(contexte: Context, id: String): Base = synchronized(this) {
            espaces.getOrPut(id) { construire(contexte, "suivi-$id.db") }
        }

        fun fermerEspace(contexte: Context, id: String) = synchronized(this) {
            espaces.remove(id)?.close()
            contexte.applicationContext.deleteDatabase("suivi-$id.db")
        }
    }
}
