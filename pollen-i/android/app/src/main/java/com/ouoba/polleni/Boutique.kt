package com.ouoba.polleni

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import org.json.JSONObject

// ===== « Plus » → Télécharger et Installer : une autre application de ShuyahStore, sans quitter Pollen-i =====
// La fiche publiée donne l'identifiant et l'empreinte de l'APK ; le fichier est vérifié avant d'être remis à Android,
// qui demande toujours à la personne de confirmer l'installation d'une nouvelle application.

object Boutique {
    private const val API = "https://api.shuyahstore.store/api"

    /** Nom de la version installée sur ce téléphone, ou null si l'application n'y est pas. */
    fun versionInstallee(c: Context, paquet: String): String? = runCatching { c.packageManager.getPackageInfo(paquet, 0).versionName ?: "" }.getOrNull()

    fun ouvrir(c: Context, paquet: String) {
        runCatching { c.packageManager.getLaunchIntentForPackage(paquet)?.let { c.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
    }

    private fun connexion(adresse: String) = (URL(adresse).openConnection() as HttpURLConnection).apply { connectTimeout = 15_000; readTimeout = 60_000 }

    /** Télécharge puis lance l'installation. Rend une phrase d'erreur, ou null si Android a pris la suite. À appeler hors du fil d'affichage. */
    fun installer(c: Context, paquet: String, progres: (Int) -> Unit): String? = try {
        val fiche = connexion("$API/apps/$paquet")
        val json = try { fiche.inputStream.use { String(it.readBytes()) } } finally { fiche.disconnect() }
        val v = JSONObject(json).getJSONObject("app").getJSONObject("version_courante")
        val taille = v.optLong("taille", 0)
        val dossier = File(c.cacheDir, "boutique").apply { deleteRecursively(); mkdirs() }
        val apk = File(dossier, "$paquet.apk")
        val h = MessageDigest.getInstance("SHA-256")
        val source = connexion("$API/versions/${v.getString("id")}/apk")
        try {
            source.inputStream.use { entree -> apk.outputStream().use { sortie ->
                val bloc = ByteArray(65536); var lu = 0L; var dernier = -1
                while (true) {
                    val n = entree.read(bloc); if (n <= 0) break
                    sortie.write(bloc, 0, n); h.update(bloc, 0, n); lu += n
                    val pc = if (taille > 0) (lu * 100 / taille).toInt().coerceAtMost(100) else 0
                    if (pc != dernier) { dernier = pc; progres(pc) }
                }
            } }
        } finally { source.disconnect() }
        val empreinte = h.digest().joinToString("") { "%02x".format(it) }
        val lue = c.packageManager.getPackageArchiveInfo(apk.path, 0)?.packageName
        when {
            empreinte != v.optString("sha256").lowercase() -> "Fichier abîmé pendant le téléchargement : recommencez."
            lue != null && lue != paquet -> "Le fichier reçu n'est pas l'application attendue : installation abandonnée."
            else -> {
                val installateur = c.packageManager.packageInstaller
                val reglages = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
                reglages.setAppPackageName(paquet)
                val numero = installateur.createSession(reglages)
                installateur.openSession(numero).use { session ->
                    session.openWrite("base.apk", 0, apk.length()).use { s -> apk.inputStream().use { it.copyTo(s) }; session.fsync(s) }
                    val drapeaux = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                    session.commit(PendingIntent.getBroadcast(c, numero, Intent(c, RecepteurInstallation::class.java), drapeaux).intentSender)
                }
                null
            }
        }
    } catch (e: Exception) { "Impossible : vérifiez la connexion Internet, puis recommencez." }
}
