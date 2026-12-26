package com.ouoba.polleni

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import org.json.JSONArray

// ===== Rappels : une seule alarme à la fois, celle de la prochaine séance ; elle arme la suivante =====
object Rappels {
    const val FICHIER = "rappels"
    const val LISTE = "liste"
    private const val CANAL = "seances"

    /** Prochain rappel d'une séance (jour 1 = lundi, début en minutes) : 10 minutes avant son début. */
    private fun prochain(jour: Int, debut: Int, maintenant: LocalDateTime): LocalDateTime {
        var moment = LocalDateTime.of(
            maintenant.toLocalDate().with(TemporalAdjusters.nextOrSame(DayOfWeek.of(jour))), LocalTime.of(debut / 60, debut % 60)
        ).minusMinutes(10)
        while (!moment.isAfter(maintenant)) moment = moment.plusWeeks(1)
        return moment
    }

    fun programmer(contexte: Context) {
        val alarmes = contexte.getSystemService(AlarmManager::class.java)
        val intention = Intent(contexte, RecepteurRappels::class.java).setAction("com.ouoba.polleni.RAPPEL")
        val drapeaux = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        alarmes.cancel(PendingIntent.getBroadcast(contexte, 1, intention, drapeaux))

        val json = contexte.getSharedPreferences(FICHIER, Context.MODE_PRIVATE).getString(LISTE, "[]")
        val liste = JSONArray(json)
        val maintenant = LocalDateTime.now()
        val (moment, texte) = (0 until liste.length()).map { liste.getJSONObject(it) }
            .map { prochain(it.getInt("jour"), it.getInt("debut"), maintenant) to it.getString("texte") }
            .minByOrNull { it.first } ?: return
        intention.putExtra("texte", texte)
        // Alarme « à peu près à l'heure » : ne demande aucune autorisation spéciale
        alarmes.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP, moment.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
            PendingIntent.getBroadcast(contexte, 1, intention, drapeaux)
        )
    }

    fun afficher(contexte: Context, texte: String) {
        val gestion = contexte.getSystemService(NotificationManager::class.java)
        gestion.createNotificationChannel(NotificationChannel(CANAL, "Rappels De Séances", NotificationManager.IMPORTANCE_DEFAULT))
        val ouvrir = PendingIntent.getActivity(contexte, 0, Intent(contexte, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        gestion.notify(
            1, Notification.Builder(contexte, CANAL).setSmallIcon(R.drawable.ic_pollen).setContentTitle("Pollen-i : bientôt l'heure")
                .setContentText(texte).setContentIntent(ouvrir).setAutoCancel(true).build()
        )
    }
}

/** Reçoit l'alarme (affiche le rappel) et le redémarrage du téléphone (réarme l'alarme). */
class RecepteurRappels : BroadcastReceiver() {
    override fun onReceive(contexte: Context, intention: Intent) {
        intention.getStringExtra("texte")?.let { Rappels.afficher(contexte, it) }
        Rappels.programmer(contexte)
    }
}
