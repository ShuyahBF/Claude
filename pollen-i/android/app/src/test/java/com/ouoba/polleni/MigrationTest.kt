package com.ouoba.polleni

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// ===== Un téléphone qui avait la version 1.0 garde son compte après la mise à jour =====
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MigrationTest {
    @Test fun leCompteSurvitALaMiseAJour() {
        val application = ApplicationProvider.getApplicationContext<Application>()
        application.getDatabasePath("polleni.db").parentFile!!.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(application.getDatabasePath("polleni.db"), null).use { db ->
            db.execSQL("CREATE TABLE `Profil` (`id` INTEGER NOT NULL, `nom` TEXT NOT NULL, `classe` TEXT NOT NULL, `whatsapp` TEXT NOT NULL, `niveau` TEXT NOT NULL, `sel` TEXT NOT NULL, `empreinte` TEXT NOT NULL, `biometrie` INTEGER NOT NULL, `rappels` INTEGER NOT NULL, `delaiMinutes` INTEGER NOT NULL, `alerteFin` INTEGER NOT NULL, `meilleurePeriode` TEXT NOT NULL, `dureeMaxHeures` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            db.execSQL("CREATE TABLE `Matiere` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `nom` TEXT NOT NULL, `coefficient` REAL NOT NULL, `difficulte` TEXT NOT NULL, `semestre` TEXT NOT NULL, `ue` TEXT NOT NULL, `credits` INTEGER NOT NULL, `manqueeSemaine` TEXT NOT NULL)")
            db.execSQL("CREATE TABLE `Creneau` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `jour` INTEGER NOT NULL, `debut` INTEGER NOT NULL, `fin` INTEGER NOT NULL, `bloque` INTEGER NOT NULL, `libelle` TEXT NOT NULL)")
            db.execSQL("CREATE TABLE `Seance` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `jour` INTEGER NOT NULL, `debut` INTEGER NOT NULL, `fin` INTEGER NOT NULL, `matiereId` INTEGER NOT NULL, `statut` TEXT NOT NULL, `statutSemaine` TEXT NOT NULL)")
            db.execSQL("INSERT INTO Profil VALUES (1,'BADINI Awa','Tle','','MOYEN','s','e',0,1,10,1,'MATIN',2)")
            db.version = 1
        }
        val p = runBlocking { Base.ouvrir(application).acces().lireProfil() }!!
        assertEquals("BADINI Awa", p.nom)
        assertEquals(80, p.volume)
        assertFalse(p.suiviTrajets)
        assertTrue(runBlocking { Base.ouvrir(application).acces().lireEcheances() }.isEmpty())
    }
}
