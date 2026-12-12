package com.ouoba.vigie

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.os.Build
import android.os.Environment
import android.os.StatFs
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * STOCKAGE du mode autonome : où et combien d'images Vigie garde sur le téléphone.
 *
 * Pour un développeur WinDev :
 *  - les RÉGLAGES (emplacement, espace réservé, seuil d'alerte, que faire quand c'est plein, durée de conservation) sont dans un
 *    petit fichier de préférences (comme un INI privé) ;
 *  - le JOURNAL des images est une table SQLite privée (comme un fichier HFSQL local : une ligne par image gardée) ;
 *  - les IMAGES sont des fichiers « <numéro>.jpg » dans le dossier « captures » de l'emplacement choisi :
 *      · « interne » = mémoire interne, dossier privé de l'application ;
 *      · « sd »      = carte SD, dossier de l'application sur la carte (Android/data/com.ouoba.vigie/files).
 *    Aucune autorisation n'est demandée pour ces dossiers ; Android les efface si l'application est désinstallée.
 *
 * Les décisions (niveau OK / ALERTE / PLEIN, images à effacer) sont calculées par PolitiqueStockage (testé à part).
 * Toutes les fonctions qui modifient le stockage sont « synchronisées » : deux écrans ne peuvent pas le modifier en même temps.
 */
object Stockage {
    private const val PREFS = "vigie_stockage"
    private const val CLE_EMPLACEMENT = "emplacement"
    private const val CLE_QUOTA_MO = "quota_mo"
    private const val CLE_SEUIL = "seuil_pct"
    private const val CLE_SI_PLEIN = "si_plein"
    private const val CLE_RETENTION = "retention_jours"
    private const val CLE_DERNIER_NIVEAU = "dernier_niveau"

    const val INTERNE = "interne"
    const val SD = "sd"
    const val EFFACER_ANCIENNES = "effacer_anciennes"
    const val ARRETER = "arreter"

    private const val CANAL = "stockage"
    private const val ID_NOTIFICATION = 4202

    /** Résultat d'un enregistrement d'image : gardée ou non, et le bilan de l'espace après coup. */
    data class Resultat(val gardee: Boolean, val bilan: PolitiqueStockage.Bilan, val effacees: Int)

    // ------------------------------------------------------------------ table du journal
    /** La base SQLite privée du journal (créée au premier usage). */
    private class Base(contexte: Context) : SQLiteOpenHelper(contexte, "vigie_journal.db", null, 1) {
        override fun onCreate(db: SQLiteDatabase) {
            // lieu = emplacement du fichier (« interne » ou « sd ») ; date = millisecondes ; taille = octets
            db.execSQL(
                "CREATE TABLE images (id INTEGER PRIMARY KEY AUTOINCREMENT, camera_id INTEGER NOT NULL, camera_nom TEXT NOT NULL, " +
                    "type TEXT NOT NULL, texte TEXT NOT NULL, confiance REAL, date INTEGER NOT NULL, taille INTEGER NOT NULL, lieu TEXT NOT NULL)"
            )
            db.execSQL("CREATE INDEX images_date ON images(date)")
        }

        override fun onUpgrade(db: SQLiteDatabase, ancienne: Int, nouvelle: Int) { /* première version : rien à migrer */ }
    }

    @Volatile
    private var base: Base? = null

    private fun db(contexte: Context): SQLiteDatabase {
        val b = base ?: synchronized(this) { base ?: Base(contexte.applicationContext).also { base = it } }
        return b.writableDatabase
    }

    // ------------------------------------------------------------------ réglages
    private fun prefs(contexte: Context) = contexte.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun quotaOctets(contexte: Context) =
        prefs(contexte).getInt(CLE_QUOTA_MO, PolitiqueStockage.QUOTA_MO_DEFAUT).toLong() * PolitiqueStockage.MO

    private fun seuil(contexte: Context) = prefs(contexte).getInt(CLE_SEUIL, PolitiqueStockage.SEUIL_PCT_DEFAUT)
    private fun siPlein(contexte: Context) = prefs(contexte).getString(CLE_SI_PLEIN, EFFACER_ANCIENNES) ?: EFFACER_ANCIENNES
    private fun retention(contexte: Context) = prefs(contexte).getInt(CLE_RETENTION, PolitiqueStockage.RETENTION_JOURS_DEFAUT)

    // ------------------------------------------------------------------ emplacements
    /** Racine du dossier de l'application sur la CARTE SD, ou null s'il n'y a pas de carte lisible et inscriptible. */
    private fun racineSd(contexte: Context): File? {
        // getExternalFilesDirs rend le stockage « partagé » du téléphone en premier, puis les supports amovibles (carte SD, clé USB)
        val dossiers = try { contexte.getExternalFilesDirs(null) } catch (e: Exception) { return null }
        for (dossier in dossiers.drop(1)) {
            if (dossier == null) continue
            try {
                val amovible = Environment.isExternalStorageRemovable(dossier)
                val monte = Environment.getExternalStorageState(dossier) == Environment.MEDIA_MOUNTED
                if (amovible && monte) return dossier
            } catch (e: Exception) { /* support illisible : on l'ignore */ }
        }
        return null
    }

    /** Dossier des images d'un emplacement (créé au besoin), ou null si l'emplacement n'est pas disponible. */
    private fun dossier(contexte: Context, lieu: String): File? {
        val racine = if (lieu == SD) racineSd(contexte) ?: return null else contexte.filesDir
        val captures = File(racine, "captures")
        if (!captures.isDirectory && !captures.mkdirs()) return null
        return captures
    }

    /** Emplacement réellement utilisé : celui choisi, ou la mémoire interne si la carte SD choisie a été retirée. */
    private fun lieuEffectif(contexte: Context): String {
        val choisi = prefs(contexte).getString(CLE_EMPLACEMENT, INTERNE) ?: INTERNE
        return if (choisi == SD && dossier(contexte, SD) == null) INTERNE else choisi
    }

    /** Place totale et place libre (octets) du support qui porte ce dossier ; (0, 0) s'il est illisible. */
    private fun place(dossier: File?): Pair<Long, Long> {
        if (dossier == null) return 0L to 0L
        return try {
            val s = StatFs(dossier.path)
            s.totalBytes to s.availableBytes
        } catch (e: Exception) {
            0L to 0L
        }
    }

    // ------------------------------------------------------------------ lecture
    private fun images(contexte: Context, lieu: String): List<PolitiqueStockage.Image> {
        val liste = mutableListOf<PolitiqueStockage.Image>()
        db(contexte).rawQuery("SELECT id, taille, date FROM images WHERE lieu = ? ORDER BY date, id", arrayOf(lieu)).use { c ->
            while (c.moveToNext()) liste += PolitiqueStockage.Image(c.getLong(0), c.getLong(1), c.getLong(2))
        }
        return liste
    }

    private fun bilan(contexte: Context, lieu: String, utilise: Long): PolitiqueStockage.Bilan =
        PolitiqueStockage.bilan(quotaOctets(contexte), utilise, place(dossier(contexte, lieu)).second, seuil(contexte))

    /** Bilan actuel de l'espace (pour l'écran du direct). */
    @Synchronized
    fun bilanActuel(contexte: Context): PolitiqueStockage.Bilan {
        val lieu = lieuEffectif(contexte)
        return bilan(contexte, lieu, images(contexte, lieu).sumOf { it.taille })
    }

    /** Vrai si le réglage est « arrêter d'enregistrer quand l'espace est plein ». */
    fun arreterSiPlein(contexte: Context) = siPlein(contexte) == ARRETER

    /** État complet du stockage, rendu au site (écran Réglages → « Stockage Sur Ce Téléphone »). */
    @Synchronized
    fun etat(contexte: Context): JSONObject {
        val lieu = lieuEffectif(contexte)
        val liste = images(contexte, lieu)
        val utilise = liste.sumOf { it.taille }
        val b = bilan(contexte, lieu, utilise)
        val emplacements = JSONArray()
        for ((code, nom) in listOf(INTERNE to "Mémoire interne", SD to "Carte SD")) {
            val d = dossier(contexte, code)
            val (total, libre) = place(d)
            emplacements.put(JSONObject().put("code", code).put("nom", nom).put("disponible", d != null).put("total", total).put("libre", libre))
        }
        return JSONObject()
            .put("emplacement", lieu)
            .put("sd_retiree", lieu != (prefs(contexte).getString(CLE_EMPLACEMENT, INTERNE) ?: INTERNE))
            .put("emplacements", emplacements)
            .put("quota_mo", prefs(contexte).getInt(CLE_QUOTA_MO, PolitiqueStockage.QUOTA_MO_DEFAUT))
            .put("seuil_pct", seuil(contexte))
            .put("si_plein", siPlein(contexte))
            .put("retention_jours", retention(contexte))
            .put("utilise", utilise)
            .put("fichiers", liste.size)
            .put("capacite", b.capacite)
            .put("restant", b.restant)
            .put("restant_pct", b.restantPct)
            .put("niveau", b.niveau.code)
    }

    /** Journal complet des images (le site filtre, trie et pagine). Dates au format « AAAA-MM-JJTHH:MM:SS », heure du téléphone. */
    @Synchronized
    fun lister(contexte: Context): JSONObject {
        val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
        val lignes = JSONArray()
        db(contexte).rawQuery("SELECT id, camera_id, camera_nom, type, texte, confiance, date, taille FROM images ORDER BY date DESC, id DESC", null).use { c ->
            while (c.moveToNext()) {
                val ligne = JSONObject()
                    .put("id", c.getLong(0)).put("camera_id", c.getLong(1)).put("camera_nom", c.getString(2))
                    .put("type", c.getString(3)).put("texte", c.getString(4))
                    .put("date", format.format(Date(c.getLong(6)))).put("taille", c.getLong(7))
                ligne.put("confiance", if (c.isNull(5)) JSONObject.NULL else c.getDouble(5))
                lignes.put(ligne)
            }
        }
        return JSONObject().put("lignes", lignes)
    }

    /** Fichier d'une image du journal (pour l'afficher dans le site), ou null si elle n'existe plus. */
    fun fichier(contexte: Context, id: Long): File? {
        val lieu = db(contexte).rawQuery("SELECT lieu FROM images WHERE id = ?", arrayOf(id.toString())).use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        } ?: return null
        val f = File(dossier(contexte, lieu) ?: return null, "$id.jpg")
        return if (f.isFile) f else null
    }

    // ------------------------------------------------------------------ écriture
    /** Efface des images (fichier + ligne du journal). Rend le nombre de lignes effacées. */
    private fun effacer(contexte: Context, ids: List<Long>): Int {
        if (ids.isEmpty()) return 0
        val d = db(contexte)
        var n = 0
        for (id in ids) {
            d.rawQuery("SELECT lieu FROM images WHERE id = ?", arrayOf(id.toString())).use { c ->
                if (c.moveToFirst()) dossier(contexte, c.getString(0))?.let { File(it, "$id.jpg").delete() }
            }
            n += d.delete("images", "id = ?", arrayOf(id.toString()))
        }
        return n
    }

    /** Applique la durée de conservation puis l'espace réservé (après un changement de réglage). Rend le nombre d'images effacées. */
    private fun purger(contexte: Context, lieu: String): Int {
        var n = effacer(contexte, PolitiqueStockage.perimees(images(contexte, lieu), System.currentTimeMillis(), retention(contexte)))
        val liste = images(contexte, lieu)
        val b = bilan(contexte, lieu, liste.sumOf { it.taille })
        // L'espace réservé a été réduit sous ce qui est déjà gardé : on efface les plus anciennes jusqu'à tenir dedans
        PolitiqueStockage.aEffacerPourFairePlace(liste, b.capacite, 0)?.let { n += effacer(contexte, it) }
        return n
    }

    /**
     * GARDE une image (JPEG) dans le stockage et l'inscrit au journal.
     *  - espace suffisant : l'image est écrite ;
     *  - espace plein, réglage « effacer les plus anciennes » : on efface juste ce qu'il faut, puis on écrit ;
     *  - espace plein, réglage « arrêter » : rien n'est écrit (gardee = false).
     * Dans tous les cas, l'utilisateur est prévenu par une notification quand le niveau s'aggrave (alerte, puis plein).
     */
    @Synchronized
    fun enregistrer(contexte: Context, cameraId: Long, cameraNom: String, type: String, texte: String, confiance: Double?, jpeg: ByteArray): Resultat {
        val lieu = lieuEffectif(contexte)
        val cible = dossier(contexte, lieu)
        var effacees = effacer(contexte, PolitiqueStockage.perimees(images(contexte, lieu), System.currentTimeMillis(), retention(contexte)))
        var liste = images(contexte, lieu)
        var b = bilan(contexte, lieu, liste.sumOf { it.taille })
        val besoin = jpeg.size.toLong()
        var gardee = false

        if (cible != null) {
            var place = b.restant >= besoin
            if (!place && siPlein(contexte) == EFFACER_ANCIENNES) {
                val ids = PolitiqueStockage.aEffacerPourFairePlace(liste, b.capacite, besoin)
                if (ids != null) {
                    effacees += effacer(contexte, ids)
                    place = true
                }
            }
            if (place) {
                val valeurs = ContentValues().apply {
                    put("camera_id", cameraId); put("camera_nom", cameraNom); put("type", type); put("texte", texte)
                    if (confiance != null) put("confiance", confiance) else putNull("confiance")
                    put("date", System.currentTimeMillis()); put("taille", besoin); put("lieu", lieu)
                }
                val id = db(contexte).insert("images", null, valeurs)
                try {
                    File(cible, "$id.jpg").outputStream().use { it.write(jpeg) }
                    gardee = true
                } catch (e: Exception) {
                    // Écriture impossible (support retiré, plus de place réelle) : la ligne du journal est retirée
                    File(cible, "$id.jpg").delete()
                    db(contexte).delete("images", "id = ?", arrayOf(id.toString()))
                }
            }
        }
        liste = images(contexte, lieu)
        b = bilan(contexte, lieu, liste.sumOf { it.taille })
        // Image refusée faute de place : le niveau annoncé est PLEIN même s'il reste quelques octets
        if (!gardee) b = b.copy(niveau = PolitiqueStockage.Niveau.PLEIN)
        prevenirSiAggravation(contexte, b)
        return Resultat(gardee, b, effacees)
    }

    /** Supprime une image du journal (bouton corbeille du site). */
    @Synchronized
    fun supprimer(contexte: Context, id: Long): JSONObject {
        effacer(contexte, listOf(id))
        memoriserNiveau(contexte)
        return JSONObject().put("ok", true)
    }

    /** Efface TOUTES les images et vide le journal. */
    @Synchronized
    fun vider(contexte: Context): JSONObject {
        val ids = mutableListOf<Long>()
        db(contexte).rawQuery("SELECT id FROM images", null).use { c -> while (c.moveToNext()) ids += c.getLong(0) }
        val n = effacer(contexte, ids)
        memoriserNiveau(contexte)
        return JSONObject().put("effacees", n)
    }

    /**
     * Enregistre de nouveaux réglages (seuls les champs présents changent). Si l'emplacement change, les images déjà gardées
     * sont DÉPLACÉES vers le nouveau support ; puis la durée de conservation et l'espace réservé sont appliqués.
     * Rend l'état complet, avec « deplacees » et « effacees ». Lève IllegalStateException (message en français) si c'est impossible.
     */
    @Synchronized
    fun regler(contexte: Context, demande: JSONObject): JSONObject {
        val p = prefs(contexte)
        val avant = lieuEffectif(contexte)
        val edition = p.edit()
        var deplacees = 0

        if (demande.has("emplacement")) {
            val nouveau = demande.getString("emplacement")
            if (nouveau != INTERNE && nouveau != SD) throw IllegalStateException("Emplacement inconnu.")
            val cible = dossier(contexte, nouveau)
                ?: throw IllegalStateException("La carte SD est absente ou illisible : insérez-la, ou choisissez la mémoire interne.")
            if (nouveau != avant) {
                val source = dossier(contexte, avant)
                val aDeplacer = images(contexte, avant)
                val besoin = aDeplacer.sumOf { it.taille }
                if (besoin > place(cible).second) {
                    throw IllegalStateException("Pas assez de place libre sur le nouvel emplacement pour y déplacer les images déjà gardées. Videz le stockage, ou libérez de la place.")
                }
                for (image in aDeplacer) {
                    val origine = File(source ?: break, "${image.id}.jpg")
                    val arrivee = File(cible, "${image.id}.jpg")
                    try {
                        origine.copyTo(arrivee, overwrite = true)
                        origine.delete()
                        db(contexte).execSQL("UPDATE images SET lieu = ? WHERE id = ?", arrayOf<Any>(nouveau, image.id))
                        deplacees += 1
                    } catch (e: Exception) {
                        // Copie interrompue : l'image reste à son ancien emplacement, on arrête là
                        arrivee.delete()
                        throw IllegalStateException("Le déplacement des images a été interrompu ($deplacees déplacée(s)). Vérifiez la carte SD puis recommencez.")
                    }
                }
            }
            edition.putString(CLE_EMPLACEMENT, nouveau)
        }
        if (demande.has("quota_mo")) edition.putInt(CLE_QUOTA_MO, demande.getInt("quota_mo").coerceIn(50, 1024 * 1024))
        if (demande.has("seuil_pct")) edition.putInt(CLE_SEUIL, demande.getInt("seuil_pct").coerceIn(1, 50))
        if (demande.has("si_plein")) edition.putString(CLE_SI_PLEIN, if (demande.getString("si_plein") == ARRETER) ARRETER else EFFACER_ANCIENNES)
        if (demande.has("retention_jours")) edition.putInt(CLE_RETENTION, demande.getInt("retention_jours").coerceIn(0, 3650))
        // commit (et non apply) : la purge qui suit doit lire les nouvelles valeurs
        edition.commit()

        val effacees = purger(contexte, lieuEffectif(contexte))
        memoriserNiveau(contexte)
        return etat(contexte).put("deplacees", deplacees).put("effacees", effacees)
    }

    // ------------------------------------------------------------------ alerte
    /** Note le niveau actuel sans prévenir (après un réglage ou une suppression : l'utilisateur est devant l'écran). */
    private fun memoriserNiveau(contexte: Context) {
        val lieu = lieuEffectif(contexte)
        val b = bilan(contexte, lieu, images(contexte, lieu).sumOf { it.taille })
        prefs(contexte).edit().putInt(CLE_DERNIER_NIVEAU, b.niveau.ordinal).apply()
    }

    /** Affiche une notification Android quand le niveau s'aggrave (alerte, puis plein) ; jamais deux fois pour le même niveau. */
    private fun prevenirSiAggravation(contexte: Context, b: PolitiqueStockage.Bilan) {
        val p = prefs(contexte)
        val precedent = PolitiqueStockage.Niveau.values().getOrElse(p.getInt(CLE_DERNIER_NIVEAU, 0)) { PolitiqueStockage.Niveau.OK }
        p.edit().putInt(CLE_DERNIER_NIVEAU, b.niveau.ordinal).apply()
        if (!PolitiqueStockage.alerteANotifier(precedent, b.niveau)) return
        val texte = if (b.niveau == PolitiqueStockage.Niveau.PLEIN) {
            if (arreterSiPlein(contexte)) contexte.getString(R.string.stockage_plein_arret) else contexte.getString(R.string.stockage_plein_efface)
        } else {
            contexte.getString(R.string.stockage_alerte, b.restantPct, seuil(contexte))
        }
        try {
            val gestionnaire = NotificationManagerCompat.from(contexte)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val canal = NotificationChannel(CANAL, contexte.getString(R.string.canal_stockage_nom), NotificationManager.IMPORTANCE_DEFAULT)
                canal.description = contexte.getString(R.string.canal_stockage_description)
                gestionnaire.createNotificationChannel(canal)
            }
            // Notifications refusées par l'utilisateur : le bandeau du site et le message de l'écran du direct préviennent quand même
            if (!gestionnaire.areNotificationsEnabled()) return
            val notification = NotificationCompat.Builder(contexte, CANAL)
                .setSmallIcon(R.drawable.ic_alerte)
                .setContentTitle(contexte.getString(R.string.stockage_notif_titre))
                .setContentText(texte)
                .setStyle(NotificationCompat.BigTextStyle().bigText(texte))
                .setAutoCancel(true)
                .build()
            gestionnaire.notify(ID_NOTIFICATION, notification)
        } catch (e: SecurityException) {
            // Autorisation de notifier retirée entre-temps : sans importance
        }
    }
}
