package com.ouoba.polleni

import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.mutableStateOf
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONObject

// ===== Mise à jour automatique : l'apprenant n'a plus à passer par ShuyahStore =====
// 1) la version publiée est lue et son APK téléchargé sans rien montrer, puis son empreinte vérifiée ;
// 2) elle s'installe quand Pollen-i n'est plus à l'écran (jamais au milieu d'un travail) ;
// 3) si Android exige une confirmation (première autorisation, Android 11 et avant), un seul bouton dans le bandeau.
// Android refuse de lui-même tout APK signé par une autre clé que celle de l'application installée.

private const val API = "https://api.shuyahstore.store/api"

data class VersionPubliee(val code: Int, val nom: String, val id: String, val sha256: String)

/** Version publiée plus récente que « installee », sinon rien (fiche absente ou illisible comprise). */
fun lireVersionPubliee(json: String, installee: Int): VersionPubliee? = runCatching {
    val v = JSONObject(json).getJSONObject("app").getJSONObject("version_courante")
    val code = v.getInt("version_code")
    if (code <= installee) null else VersionPubliee(code, v.getString("version_nom"), v.optString("id"), v.optString("sha256").lowercase())
}.getOrNull()

object MajAuto {
    /** APK téléchargé et vérifié, prêt à installer (observé par le bandeau). */
    val prete = mutableStateOf<VersionPubliee?>(null)
    /** Pollen-i est à l'écran : on n'installe jamais à ce moment sans que la personne le demande. */
    @Volatile var aLEcran = false
    private const val TRAVAIL_SOON = 701
    private const val TRAVAIL_PERIODIQUE = 702

    private fun fichier(c: Context, v: VersionPubliee) = File(File(c.cacheDir, "maj"), "polleni-${v.code}.apk")

    private fun ouvrir(adresse: String) = (URL(adresse).openConnection() as HttpURLConnection).apply { connectTimeout = 15_000; readTimeout = 60_000 }

    private fun empreinte(f: File): String {
        val h = MessageDigest.getInstance("SHA-256")
        f.inputStream().use { entree -> val bloc = ByteArray(65536); while (true) { val n = entree.read(bloc); if (n <= 0) break; h.update(bloc, 0, n) } }
        return h.digest().joinToString("") { "%02x".format(it) }
    }

    /** Lit la fiche et télécharge l'APK si nécessaire. Sans Internet : rien, on réessaiera. À appeler hors du fil d'affichage. */
    @Synchronized
    fun preparer(c: Context) {
        runCatching {
            val fiche = ouvrir("$API/apps/com.ouoba.polleni")
            val json = try { fiche.inputStream.use { String(it.readBytes()) } } finally { fiche.disconnect() }
            val v = lireVersionPubliee(json, BuildConfig.VERSION_CODE) ?: run { prete.value = null; File(c.cacheDir, "maj").deleteRecursively(); return }
            val cible = fichier(c, v)
            if (!cible.exists() || empreinte(cible) != v.sha256) {
                File(c.cacheDir, "maj").deleteRecursively(); cible.parentFile?.mkdirs()
                val partiel = File(cible.path + ".part")
                val source = ouvrir("$API/versions/${v.id}/apk")
                try { source.inputStream.use { e -> partiel.outputStream().use { s -> e.copyTo(s) } } } finally { source.disconnect() }
                if (empreinte(partiel) != v.sha256 || !partiel.renameTo(cible)) { partiel.delete(); return }
            }
            // Le fichier doit bien être Pollen-i, dans la version annoncée
            val apk = c.packageManager.getPackageArchiveInfo(cible.path, 0)
            if (apk != null && apk.packageName != c.packageName) { cible.delete(); return }
            prete.value = v
        }
    }

    /** Android a-t-il l'autorisation « installer des applications inconnues » pour Pollen-i (une seule fois) ? */
    fun autorisee(c: Context) = c.packageManager.canRequestPackageInstalls()

    fun demanderAutorisation(c: Context) {
        runCatching { c.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${c.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    /** Installe l'APK prêt. Sur Android 12 et plus, sans aucune question si Android le permet. */
    fun installer(c: Context) {
        val v = prete.value ?: return
        val apk = fichier(c, v)
        if (!apk.exists() || !autorisee(c)) return
        runCatching {
            val installateur = c.packageManager.packageInstaller
            val reglages = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            reglages.setAppPackageName(c.packageName)
            if (Build.VERSION.SDK_INT >= 31) reglages.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            val numero = installateur.createSession(reglages)
            installateur.openSession(numero).use { session ->
                session.openWrite("base.apk", 0, apk.length()).use { sortie -> apk.inputStream().use { it.copyTo(sortie) }; session.fsync(sortie) }
                val retour = Intent(c, RecepteurInstallation::class.java)
                val drapeaux = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                session.commit(PendingIntent.getBroadcast(c, numero, retour, drapeaux).intentSender)
            }
        }
    }

    /** Installation discrète : écran quitté, Android 12+, autorisation donnée, et rien d'important en cours. */
    fun installerSiDiscret(c: Context) {
        if (Build.VERSION.SDK_INT < 31 || aLEcran || ServiceSonnerie.enCours) return
        // Une plage de concentration est en cours : une mise à jour peut couper le verrou (Android désactive l'accessibilité), on attend sa fin
        if (com.ouoba.polleni.concentration.Reglages.minutesRestantesPlage(c) != null) return
        // Trajets en cours sans « toujours autoriser » : la mise à jour les arrêterait jusqu'à la prochaine ouverture
        if (ServiceTrajets.enCours && !ServiceTrajets.autoriseEnFond(c)) return
        installer(c)
    }

    /** Un passage quelques minutes après avoir quitté l'écran, et un passage deux fois par jour. */
    fun programmer(c: Context) {
        // Un refus d'Android ne doit jamais fermer l'application : la mise à jour se fera à l'écran
        runCatching { planifier(c) }
    }

    private fun planifier(c: Context) {
        val travaux = c.getSystemService(JobScheduler::class.java) ?: return
        val service = ComponentName(c, TravailMaj::class.java)
        travaux.schedule(JobInfo.Builder(TRAVAIL_SOON, service).setMinimumLatency(3 * 60_000L).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build())
        if (travaux.getPendingJob(TRAVAIL_PERIODIQUE) == null)
            travaux.schedule(JobInfo.Builder(TRAVAIL_PERIODIQUE, service).setPeriodic(12 * 60 * 60_000L).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).build())
    }

    fun annulerProchain(c: Context) { runCatching { c.getSystemService(JobScheduler::class.java)?.cancel(TRAVAIL_SOON) } }
}

/** Travail de fond confié à Android : préparer puis installer, sans rien afficher. */
class TravailMaj : JobService() {
    override fun onStartJob(parametres: JobParameters): Boolean {
        CoroutineScope(Dispatchers.IO).launch {
            MajAuto.preparer(applicationContext)
            MajAuto.installerSiDiscret(applicationContext)
            jobFinished(parametres, false)
        }
        return true
    }

    override fun onStopJob(parametres: JobParameters) = false
}

/** Réponse d'Android à une installation : la confirmation n'est montrée que si Pollen-i est à l'écran. */
class RecepteurInstallation : BroadcastReceiver() {
    override fun onReceive(contexte: Context, intention: Intent) {
        val etat = intention.getIntExtra(PackageInstaller.EXTRA_STATUS, -1)
        if (etat != PackageInstaller.STATUS_PENDING_USER_ACTION) {
            // Installation demandée depuis « Plus » : le résultat est dit à la personne
            if (MajAuto.aLEcran) Avis.montrer(contexte, if (etat == PackageInstaller.STATUS_SUCCESS) "✓ Application installée." else "Installation abandonnée ou refusée par Android.", true)
            return
        }
        if (!MajAuto.aLEcran) return
        @Suppress("DEPRECATION")
        val confirmation = intention.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return
        runCatching { contexte.startActivity(confirmation.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}
