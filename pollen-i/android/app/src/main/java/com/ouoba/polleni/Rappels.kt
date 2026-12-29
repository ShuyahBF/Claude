package com.ouoba.polleni

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Date écrite à la française. */
fun dateFr(jour: Long): String = LocalDate.ofEpochDay(jour).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))

// ===== Les alertes de Liluvine : sonores, visuelles, même application fermée =====
// Une seule alarme Android à la fois, à l'heure exacte du prochain moment ; en sonnant, elle arme la suivante.
object Rappels {
    private const val CANAL = "liluvine"
    const val ALERTE = "com.ouoba.polleni.ALERTE"
    const val FAITE = "com.ouoba.polleni.FAITE"
    const val MANQUEE = "com.ouoba.polleni.MANQUEE"
    private const val OPTIONS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

    private fun millis(t: LocalDateTime) = t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    /** Arme la prochaine alarme. « apres » évite de ressonner pour le moment qui vient de sonner. */
    suspend fun programmer(contexte: Context, apres: LocalDateTime = LocalDateTime.now()) {
        val alarmes = contexte.getSystemService(AlarmManager::class.java)
        val base = Base.ouvrir(contexte).acces()
        val intention = Intent(contexte, RecepteurRappels::class.java).setAction(ALERTE)
        alarmes.cancel(PendingIntent.getBroadcast(contexte, 1, intention, OPTIONS))
        val profil = base.lireProfil() ?: return
        if (!profil.rappels) return
        // La prochaine alarme est la plus proche des deux : une séance du planning ou une échéance
        val quand = listOfNotNull(
            prochainesAlertes(base.lireSeances(), profil.delaiMinutes, profil.alerteFin, apres).firstOrNull()?.quand,
            prochainesEcheances(base.lireEcheances(), apres).firstOrNull()?.first,
            prochainesPrises(base.lireMedicaments(), apres).firstOrNull()?.first,
        ).minOrNull() ?: return
        intention.putExtra("quand", quand.toString())
        val action = PendingIntent.getBroadcast(contexte, 1, intention, OPTIONS)
        // Android 12 : l'autorisation « alarmes exactes » peut être retirée ; on se contente alors d'une alarme approchée
        if (Build.VERSION.SDK_INT < 31 || alarmes.canScheduleExactAlarms()) {
            alarmes.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis(quand), action)
        } else {
            alarmes.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis(quand), action)
        }
    }

    /** Canal « urgent » : bandeau à l'écran, son, vibration, voyant. */
    private fun canal(gestion: NotificationManager) {
        val c = NotificationChannel(CANAL, "Alertes De Liluvine", NotificationManager.IMPORTANCE_HIGH)
        c.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT).build())
        c.enableVibration(true)
        c.vibrationPattern = longArrayOf(0, 500, 250, 500)
        c.enableLights(true)
        gestion.createNotificationChannel(c)
    }

    private const val CANAL_MELODIE = "liluvine_melodie"

    /** Canal sans son : le son ou la musique choisi est joué par ServiceSonnerie, au volume choisi. */
    private fun canalMelodie(gestion: NotificationManager) {
        val c = NotificationChannel(CANAL_MELODIE, "Alertes De Liluvine (Mon Son)", NotificationManager.IMPORTANCE_HIGH)
        c.setSound(null, null)
        c.enableVibration(true)
        c.vibrationPattern = longArrayOf(0, 500, 250, 500)
        gestion.createNotificationChannel(c)
    }

    /** Affiche l'alerte et fait sonner. Si Android refuse le service sonore, on garde le son ordinaire. */
    fun alerter(contexte: Context, numero: Int, titre: String, texte: String, seanceANoter: Long? = null) {
        val i = Intent(contexte, ServiceSonnerie::class.java).putExtra("numero", numero).putExtra("titre", titre).putExtra("texte", texte)
        seanceANoter?.let { i.putExtra("seance", it) }
        try {
            contexte.startForegroundService(i)
        } catch (e: IllegalStateException) {
            afficher(contexte, numero, titre, texte, seanceANoter)
        }
    }

    /** Affiche une alerte. Pour la fin d'une séance, deux boutons permettent de la noter sans ouvrir l'application. */
    fun afficher(contexte: Context, numero: Int, titre: String, texte: String, seanceANoter: Long? = null) {
        val gestion = contexte.getSystemService(NotificationManager::class.java)
        canal(gestion)
        gestion.notify(numero, construire(contexte, CANAL, numero, titre, texte, seanceANoter).build())
    }

    /** La notification elle-même (utilisée aussi par le service sonore, sur le canal sans son). */
    fun pourSonnerie(contexte: Context, numero: Int, titre: String, texte: String, seanceANoter: Long?): Notification.Builder {
        canalMelodie(contexte.getSystemService(NotificationManager::class.java))
        return construire(contexte, CANAL_MELODIE, numero, titre, texte, seanceANoter)
    }

    private fun construire(contexte: Context, canal: String, numero: Int, titre: String, texte: String, seanceANoter: Long?): Notification.Builder {
        // Une évaluation (numéros 800 000 et suivants) ouvre directement l'onglet « Eval »
        val evaluation = numero >= 800_000
        val ouvrir = PendingIntent.getActivity(contexte, if (evaluation) 800 else 0, Intent(contexte, MainActivity::class.java).apply { if (evaluation) putExtra("ouvrir", "eval") },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = Notification.Builder(contexte, canal).setSmallIcon(R.drawable.ic_pollen).setContentTitle(titre).setContentText(texte)
            .setStyle(Notification.BigTextStyle().bigText(texte)).setContentIntent(ouvrir).setAutoCancel(true)
            .setCategory(Notification.CATEGORY_REMINDER)
        // Grande image : la pastille de Liluvine (logo de SAWALI + avatar), si le téléphone en a une copie.
        // La petite icône de la barre d'état reste la silhouette de Pollen-i : Android l'impose d'une seule couleur.
        PastilleLiluvine.image(contexte)?.let { n.setLargeIcon(it) }
        if (seanceANoter != null) {
            listOf(FAITE to "✅ Faite", MANQUEE to "❌ Manquée").forEach { (action, libelle) ->
                val i = Intent(contexte, RecepteurRappels::class.java).setAction(action).putExtra("seance", seanceANoter).putExtra("numero", numero)
                val p = PendingIntent.getBroadcast(contexte, numero * 2 + if (action == FAITE) 0 else 1, i, OPTIONS)
                n.addAction(Notification.Action.Builder(null, libelle, p).build())
            }
        }
        return n
    }

    /** Affiche les alertes prévues à ce moment-là. */
    suspend fun sonner(contexte: Context, quand: LocalDateTime) {
        val base = Base.ouvrir(contexte).acces()
        val profil = base.lireProfil() ?: return
        val noms = base.lireMatieres().associate { it.id to it.nom }
        val prenom = profil.nom.substringAfterLast(' ')                 // « BADINI Awa » → « Awa »
        prochainesPrises(base.lireMedicaments(), quand.minusSeconds(1)).filter { it.first == quand }.forEach { (_, m) ->
            alerter(contexte, 600_000 + m.id.toInt(), "Liluvine : l'heure de ton médicament",
                "$prenom, ${m.nom}${if (m.dose.isBlank()) "" else " (${m.dose})"} à ${heure(quand.hour * 60 + quand.minute)}.")
        }
        prochainesEcheances(base.lireEcheances(), quand.minusSeconds(1)).filter { it.first == quand }.forEach { (_, e) ->
            alerter(contexte, 500_000 + e.id.toInt(), "Liluvine : échéance ${delaiEnClair(LocalDate.ofEpochDay(e.jour), quand.toLocalDate())}",
                "$prenom, ${e.titre} — le ${dateFr(e.jour)}.")
        }
        prochainesAlertes(base.lireSeances(), profil.delaiMinutes, profil.alerteFin, quand.minusSeconds(1))
            .filter { it.quand == quand }
            .forEach { a ->
                val matiere = noms[a.seance.matiereId] ?: return@forEach
                val (titre, texte) = when (a.moment) {
                    Moment.AVANT -> "Liluvine : bientôt l'heure" to "$prenom, $matiere commence à ${heure(a.seance.debut)}. Prépare tes cahiers."
                    Moment.DEBUT -> "Liluvine : c'est l'heure !" to "$prenom, place à $matiere jusqu'à ${heure(a.seance.fin)}."
                    Moment.FIN -> "Liluvine : séance terminée ?" to "$matiere : l'as-tu faite ?"
                }
                alerter(contexte, a.seance.id.toInt() * 4 + a.moment.ordinal, titre, texte, a.seance.id.takeIf { a.moment == Moment.FIN })
            }
    }
}

/** Reçoit l'alarme, les boutons de la notification, et les redémarrages ou changements d'heure du téléphone. */
class RecepteurRappels : BroadcastReceiver() {
    override fun onReceive(contexte: Context, intention: Intent) {
        val suite = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                var apres = LocalDateTime.now()
                when (intention.action) {
                    Rappels.ALERTE -> {
                        val quand = intention.getStringExtra("quand")?.let { LocalDateTime.parse(it) }
                        if (quand != null) {
                            Rappels.sonner(contexte, quand)
                            apres = maxOf(apres, quand)
                        }
                    }
                    Rappels.FAITE, Rappels.MANQUEE -> {
                        val statut = if (intention.action == Rappels.FAITE) Statut.FAITE else Statut.MANQUEE
                        Base.ouvrir(contexte).acces().noter(intention.getLongExtra("seance", 0), statut, semaineDe())
                        contexte.getSystemService(NotificationManager::class.java).cancel(intention.getIntExtra("numero", 0))
                    }
                }
                Rappels.programmer(contexte, apres)
                // Après un redémarrage (ou une mise à jour), l'enregistrement des trajets reprend tout seul
                if (intention.action == Intent.ACTION_BOOT_COMPLETED || intention.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
                    val p = Base.ouvrir(contexte).acces().lireProfil()
                    if (p?.suiviTrajets == true && ServiceTrajets.autoriseEnFond(contexte)) runCatching { ServiceTrajets.demarrer(contexte) }
                }
            } finally {
                suite.finish()
            }
        }
    }
}
