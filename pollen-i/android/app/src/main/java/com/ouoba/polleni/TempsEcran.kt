package com.ouoba.polleni

import android.content.Context
import android.os.SystemClock

// ===== Temps d'écran : 1 h 30 au plus dans Pollen-i, puis une pause de 5 à 30 minutes =====
// Seul le super-administrateur y échappe. Les rappels et alarmes continuent de sonner pendant la pause.
object TempsEcran {
    const val LIMITE = 90 * 60_000L
    val PAUSES = listOf(5, 10, 15, 20, 25, 30)

    /** Remplaçables dans les tests. « depuisDemarrage » ne change pas quand on règle l'heure du téléphone. */
    internal var depuisDemarrage: () -> Long = SystemClock::elapsedRealtime
    internal var horloge: () -> Long = System::currentTimeMillis

    private fun memoire(c: Context) = c.getSharedPreferences("temps_ecran", Context.MODE_PRIVATE)

    fun exempte(c: Context) = Identite.etat(c).optBoolean("super_admin")
    fun pauseChoisie(c: Context) = memoire(c).getInt("pause", 10)
    fun choisirPause(c: Context, minutes: Int) = memoire(c).edit().putInt("pause", minutes.coerceIn(5, 30)).apply()
    fun cumul(c: Context) = memoire(c).getLong("cumul", 0)

    /** Temps écoulé depuis un instant noté : après un redémarrage du téléphone, on se rabat sur l'heure. */
    private fun ecoule(demarrage: Long, mur: Long): Long {
        val d = depuisDemarrage() - demarrage
        return if (d >= 0) d else maxOf(0, horloge() - mur)
    }

    /** Ce qui reste de la pause, en millisecondes (0 = pas de pause). */
    fun restePause(c: Context): Long {
        val m = memoire(c)
        val duree = m.getLong("pauseDuree", 0)
        if (duree == 0L || exempte(c)) return 0
        val reste = duree - ecoule(m.getLong("pauseDemarrage", 0), m.getLong("pauseMur", 0))
        if (reste <= 0) m.edit().remove("pauseDuree").putLong("cumul", 0).apply()
        return maxOf(0, reste)
    }

    /** Pollen-i arrive à l'écran. Une absence au moins égale à la pause choisie vaut une pause : le compteur repart. */
    fun entrer(c: Context) {
        val m = memoire(c)
        if (m.contains("sortieMur") && ecoule(m.getLong("sortieDemarrage", 0), m.getLong("sortieMur", 0)) >= pauseChoisie(c) * 60_000L)
            m.edit().putLong("cumul", 0).apply()
        m.edit().putLong("segment", depuisDemarrage()).remove("sortieMur").apply()
    }

    /** Ajoute le temps passé à l'écran ; au bout de la limite, la pause commence (sa durée est alors figée). */
    fun battre(c: Context) {
        val m = memoire(c)
        val debut = m.getLong("segment", 0)
        if (debut == 0L) return
        val maintenant = depuisDemarrage()
        m.edit().putLong("segment", maintenant).apply()
        if (exempte(c) || restePause(c) > 0) return
        val total = m.getLong("cumul", 0) + maxOf(0, maintenant - debut)
        if (total < LIMITE) m.edit().putLong("cumul", total).apply()
        else m.edit().putLong("cumul", 0).putLong("pauseDuree", pauseChoisie(c) * 60_000L)
            .putLong("pauseDemarrage", maintenant).putLong("pauseMur", horloge()).apply()
    }

    /** Pollen-i quitte l'écran. */
    fun quitter(c: Context) {
        battre(c)
        memoire(c).edit().remove("segment").putLong("sortieDemarrage", depuisDemarrage()).putLong("sortieMur", horloge()).apply()
    }
}
