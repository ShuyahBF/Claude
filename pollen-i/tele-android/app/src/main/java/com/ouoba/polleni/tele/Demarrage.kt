package com.ouoba.polleni.tele

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings

/**
 * Démarrage automatique : quand la télé s'allume, Pollen-i Télé s'ouvre tout seul si l'option est allumée.
 * L'option se règle dans la page (« Plus » → « Démarrage Automatique ») ; elle est éteinte au départ.
 */
class Demarrage : BroadcastReceiver() {
    override fun onReceive(c: Context, intention: Intent) {
        if (!Regles.estAllumage(intention.action) || !voulu(c)) return
        // Android 10 et suivants refusent d'ouvrir un écran sans l'autorisation « afficher par-dessus » : on n'insiste pas
        if (!Regles.demarragePossible(Build.VERSION.SDK_INT, autorise(c))) return
        runCatching { c.startActivity(Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    companion object {
        private fun reglages(c: Context) = c.getSharedPreferences("tele", Context.MODE_PRIVATE)

        /** L'option choisie par l'utilisateur. */
        fun voulu(c: Context) = reglages(c).getBoolean("demarrage", false)
        fun definir(c: Context, oui: Boolean) = reglages(c).edit().putBoolean("demarrage", oui).apply()

        /** L'autorisation « afficher par-dessus les autres applications », exigée depuis Android 10. */
        fun autorise(c: Context) = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(c)
    }
}
