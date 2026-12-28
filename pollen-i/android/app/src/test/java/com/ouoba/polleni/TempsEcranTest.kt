package com.ouoba.polleni

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Temps d'écran : la limite de 1 h 30, la pause choisie et l'exception du super-administrateur
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TempsEcranTest {
    private val c: Context = ApplicationProvider.getApplicationContext()
    private var ms = 1_000_000L
    private var heure = 50_000_000L
    private fun passer(minutes: Int) { ms += minutes * 60_000L; heure += minutes * 60_000L }

    @Before fun preparer() {
        c.getSharedPreferences("temps_ecran", 0).edit().clear().commit()
        c.getSharedPreferences("identite", 0).edit().clear().commit()
        TempsEcran.depuisDemarrage = { ms }
        TempsEcran.horloge = { heure }
    }

    @Test fun pauseApresUneHeureTrenteEtDureeFigee() {
        TempsEcran.choisirPause(c, 20)
        TempsEcran.entrer(c)
        passer(89); TempsEcran.battre(c)
        assertEquals(0L, TempsEcran.restePause(c))
        passer(1); TempsEcran.battre(c)
        assertEquals(20 * 60_000L, TempsEcran.restePause(c))
        TempsEcran.choisirPause(c, 5)                                  // ne raccourcit pas la pause en cours
        heure += 24 * 3_600_000L                                       // ni le réglage de l'heure du téléphone
        passer(10)
        assertEquals(10 * 60_000L, TempsEcran.restePause(c))
        passer(10)
        assertEquals(0L, TempsEcran.restePause(c))
        assertEquals(0L, TempsEcran.cumul(c))
    }

    @Test fun uneAbsenceAussiLongueQueLaPauseRemetLeCompteurAZero() {
        TempsEcran.entrer(c); passer(60); TempsEcran.quitter(c)
        passer(4); TempsEcran.entrer(c)
        assertEquals(60 * 60_000L, TempsEcran.cumul(c))                // absence trop courte : le temps reste compté
        TempsEcran.quitter(c)
        passer(10); TempsEcran.entrer(c)
        assertEquals(0L, TempsEcran.cumul(c))
    }

    @Test fun leSuperAdministrateurNAPasDeLimite() {
        c.getSharedPreferences("identite", 0).edit().putString("etat", """{"super_admin":true}""").commit()
        TempsEcran.entrer(c); passer(300); TempsEcran.battre(c)
        assertEquals(0L, TempsEcran.restePause(c))
    }

    @Test fun laPauseResteEntreCinqEtTrenteMinutes() {
        TempsEcran.choisirPause(c, 1); assertEquals(5, TempsEcran.pauseChoisie(c))
        TempsEcran.choisirPause(c, 90); assertEquals(30, TempsEcran.pauseChoisie(c))
    }
}
