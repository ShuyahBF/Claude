package com.ouoba.polleni

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

// ===== Enregistre les trajets de l'apprenant, pour sa sécurité =====
// Toujours visible (notification permanente), gardé uniquement sur le téléphone, effacé après 30 jours.

/** Un point par 2 minutes et 50 mètres suffit, et ménage la batterie. */
private const val INTERVALLE_MS = 120_000L
private const val DISTANCE_M = 50f
const val JOURS_CONSERVES = 30

/** Lien de carte d'un point, à ouvrir ou à envoyer à un proche. */
fun lienCarte(latitude: Double, longitude: Double): String = "https://maps.google.com/?q=%.6f,%.6f".format(Locale.US, latitude, longitude)

/** Date avant laquelle les points sont effacés. */
fun limiteConservation(maintenant: Long): Long = maintenant - JOURS_CONSERVES * 86_400_000L

class ServiceTrajets : Service(), LocationListener {
    private val travail = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var dernier = 0L
    private var ecoute = false

    override fun onBind(intent: Intent?): IBinder? = null

    @SuppressLint("MissingPermission")                        // vérifiée juste au-dessus par autorise()
    override fun onStartCommand(intention: Intent?, drapeaux: Int, numeroDemarrage: Int): Int {
        if (!autorise(this)) { stopSelf(); return START_NOT_STICKY }
        enCours = true
        val gestion = getSystemService(NotificationManager::class.java)
        gestion.createNotificationChannel(NotificationChannel("trajets", "Enregistrement Des Trajets", NotificationManager.IMPORTANCE_LOW))
        val ouvrir = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, "trajets").setSmallIcon(R.drawable.ic_pollen).setContentTitle("Pollen-i enregistre vos trajets")
            .setContentText(if (Suivi.actif(this)) "Partagés avec votre parent. Profil → Ma Sécurité pour arrêter." else "Pour votre sécurité. Profil → Ma Sécurité pour arrêter.").setContentIntent(ouvrir).setOngoing(true).build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(NUMERO, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION) else startForeground(NUMERO, n)
        if (!ecoute) {
            val positions = getSystemService(LocationManager::class.java)
            listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
                .filter { it in positions.allProviders }
                .forEach { positions.requestLocationUpdates(it, INTERVALLE_MS, DISTANCE_M, this); ecoute = true }
        }
        return START_STICKY
    }

    override fun onLocationChanged(l: Location) {
        // Le GPS et le réseau peuvent répondre ensemble : un seul point par minute
        val maintenant = System.currentTimeMillis()
        if (maintenant - dernier < 60_000) return
        dernier = maintenant
        travail.launch {
            val acces = Base.ouvrir(this@ServiceTrajets).acces()
            acces.ajouter(Position(quand = maintenant, latitude = l.latitude, longitude = l.longitude, precisionMetres = l.accuracy.toInt()))
            acces.purgerPositions(limiteConservation(maintenant))
            // Suivi accepté par un parent : on envoie (sans réseau, les points partiront au prochain passage)
            if (Suivi.actif(this@ServiceTrajets)) runCatching { Suivi.synchroniser(this@ServiceTrajets) }
        }
    }

    // Exigées par les anciens Android
    override fun onProviderEnabled(provider: String) {}
    override fun onProviderDisabled(provider: String) {}
    @Deprecated("Ancien Android")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}

    override fun onDestroy() {
        enCours = false
        getSystemService(LocationManager::class.java).removeUpdates(this)
        travail.cancel()
        super.onDestroy()
    }

    companion object {
        private const val NUMERO = 888_888
        @Volatile var enCours = false

        fun autorise(contexte: Context): Boolean =
            contexte.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                contexte.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

        /** Exigé pour reprendre sans que l'application soit ouverte : localisation « toujours autoriser ». */
        fun autoriseEnFond(contexte: Context): Boolean = autorise(contexte) && (Build.VERSION.SDK_INT < 29 ||
            contexte.checkSelfPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION) == PackageManager.PERMISSION_GRANTED)

        /** Application à l'écran, ou redémarrage du téléphone avec « toujours autoriser ». */
        fun demarrer(contexte: Context) {
            if (autorise(contexte)) contexte.startForegroundService(Intent(contexte, ServiceTrajets::class.java))
        }

        fun arreter(contexte: Context) { contexte.stopService(Intent(contexte, ServiceTrajets::class.java)) }
    }
}
