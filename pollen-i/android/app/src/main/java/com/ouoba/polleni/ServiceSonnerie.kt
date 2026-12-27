package com.ouoba.polleni

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

// ===== Joue le son ou la musique choisi pour l'alerte, au volume choisi (30 secondes au plus) =====
class ServiceSonnerie : Service() {
    private var lecteur: MediaPlayer? = null
    private val travail = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val minuteur = Handler(Looper.getMainLooper())
    private val arret = Runnable { terminer() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intention: Intent?, drapeaux: Int, numeroDemarrage: Int): Int {
        if (intention == null || intention.action == ARRETER) { terminer(); return START_NOT_STICKY }
        enCours = true
        val numero = intention.getIntExtra("numero", 1)
        val seance = intention.getLongExtra("seance", 0).takeIf { it != 0L }
        val stop = PendingIntent.getService(this, 0, Intent(this, ServiceSonnerie::class.java).setAction(ARRETER), PendingIntent.FLAG_IMMUTABLE)
        // Android exige une notification pendant qu'un service joue : c'est l'alerte elle-même, avec « Arrêter »
        val notification = Rappels.pourSonnerie(this, numero, intention.getStringExtra("titre") ?: "Pollen-i", intention.getStringExtra("texte") ?: "", seance)
            .addAction(Notification.Action.Builder(null, "🔇 Arrêter le son", stop).build())
            .setDeleteIntent(stop).build()
        startForeground(numero, notification)
        travail.launch { jouer() }
        minuteur.removeCallbacks(arret)
        minuteur.postDelayed(arret, 30_000)
        return START_NOT_STICKY
    }

    private suspend fun jouer() {
        val p = Base.ouvrir(this).acces().lireProfil() ?: return terminer()
        lecteur?.release()
        val usage = if (p.sonneEnSilencieux) AudioAttributes.USAGE_ALARM else AudioAttributes.USAGE_NOTIFICATION_RINGTONE
        val defaut = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val choisi = if (p.sonUri.isEmpty()) defaut else Uri.parse(p.sonUri)
        // Si la musique choisie n'existe plus, on revient au son du téléphone
        lecteur = preparer(this, choisi, usage, p.volume) ?: preparer(this, defaut, usage, p.volume)
        lecteur?.setOnCompletionListener { terminer() }
        lecteur?.start() ?: terminer()
    }

    private fun preparer(contexte: Context, son: Uri, usage: Int, volume: Int): MediaPlayer? = try {
        MediaPlayer().apply {
            setAudioAttributes(AudioAttributes.Builder().setUsage(usage).build())
            setDataSource(contexte, son)
            prepare()
            setVolume(volume / 100f, volume / 100f)
        }
    } catch (e: Exception) {
        null
    }

    /** Coupe le son ; la notification reste affichée. */
    private fun terminer() {
        lecteur?.release()
        lecteur = null
        minuteur.removeCallbacks(arret)
        stopForeground(STOP_FOREGROUND_DETACH)
        stopSelf()
    }

    override fun onDestroy() { enCours = false; lecteur?.release(); travail.cancel(); super.onDestroy() }

    companion object {
        const val ARRETER = "com.ouoba.polleni.SILENCE"
        @Volatile var enCours = false        // une alarme sonne : pas de mise à jour à ce moment
    }
}
