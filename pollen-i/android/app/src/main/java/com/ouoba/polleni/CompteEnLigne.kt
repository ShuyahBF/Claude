package com.ouoba.polleni

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.util.Base64
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

// ===== Compte en ligne : tout est chiffré sur le téléphone avant de partir. Le mot de passe n'en sort jamais. =====

enum class Action { RIEN, ENVOYER, RECEVOIR, CHOISIR }

/** Que faire ? « connue » = version en ligne déjà vue par ce téléphone ; « modifie » = changé ici depuis. */
fun decider(connue: Int, serveur: Int, modifie: Boolean, vide: Boolean): Action = when {
    serveur == 0 -> if (vide) Action.RIEN else Action.ENVOYER
    serveur == connue -> if (modifie) Action.ENVOYER else Action.RIEN
    vide || (connue > 0 && !modifie) -> Action.RECEVOIR
    else -> Action.CHOISIR                       // les deux côtés ont changé : l'apprenant décide, rien n'est écrasé
}

/** Le compte a la double authentification : il faut le code de l'application d'authentification. */
class SecondFacteurRequis : IllegalStateException("Saisissez le code de votre application d'authentification, puis recommencez.")

object Chiffre {
    private fun deriver(motDePasse: String, sel: String): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(PBEKeySpec(motDePasse.toCharArray(), sel.toByteArray(), 210_000, 256)).encoded

    /** Ce qui sert à se connecter : ne permet pas de lire les données. */
    fun preuve(identifiant: String, motDePasse: String): String = deriver(motDePasse, "polleni-preuve:$identifiant").joinToString("") { "%02x".format(it) }

    /** Ce qui sert à chiffrer : reste sur le téléphone. */
    fun cle(identifiant: String, motDePasse: String): ByteArray = deriver(motDePasse, "polleni-donnees:$identifiant")

    fun chiffrer(cle: ByteArray, clair: ByteArray): String {
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, SecretKeySpec(cle, "AES"), GCMParameterSpec(128, iv)) }
        return Base64.encodeToString(iv + c.doFinal(clair), Base64.NO_WRAP)
    }

    fun dechiffrer(cle: ByteArray, texte: String): ByteArray {
        val o = Base64.decode(texte, Base64.NO_WRAP)
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, SecretKeySpec(cle, "AES"), GCMParameterSpec(128, o, 0, 12)) }
        return c.doFinal(o, 12, o.size - 12)
    }

    /** Même règle que le serveur : e-mail en minuscules, ou chiffres du numéro (8 chiffres = Burkina). null si invalide. */
    fun normaliser(identifiant: String): String? {
        val t = identifiant.trim().lowercase()
        if (Regex("[^@\\s]+@[^@\\s]+\\.[a-z]{2,}").matches(t)) return t
        var n = t.replace(Regex("[\\s.\\-()+]"), "")
        if (Regex("\\d{8}").matches(n)) n = "226$n"
        return n.takeIf { Regex("\\d{10,15}").matches(it) }
    }
}

/** Lecture et remplacement des données du téléphone (équivalent WinDev : exporter puis recharger les fichiers). */
object Donnees {
    private val TABLES = listOf("Matiere", "Creneau", "Seance", "Cours", "Echeance", "Source", "Medicament", "Prise", "Entree", "Question", "Reponse", "Epreuve")
    // Propres à CE téléphone, jamais envoyés : verrou, empreinte, son choisi, enregistrement des trajets
    private val PROFIL = listOf("nom", "classe", "whatsapp", "niveau", "rappels", "delaiMinutes", "alerteFin", "meilleurePeriode",
        "dureeMaxHeures", "volume", "sonneEnSilencieux")

    private fun lignes(db: androidx.sqlite.db.SupportSQLiteDatabase, requete: String): JSONArray = db.query(requete).use { c ->
        val liste = JSONArray()
        while (c.moveToNext()) {
            val o = JSONObject()
            for (i in 0 until c.columnCount) o.put(c.getColumnName(i), when (c.getType(i)) {
                android.database.Cursor.FIELD_TYPE_INTEGER -> c.getLong(i)
                android.database.Cursor.FIELD_TYPE_FLOAT -> c.getDouble(i)
                android.database.Cursor.FIELD_TYPE_NULL -> JSONObject.NULL
                else -> c.getString(i)
            })
            liste.put(o)
        }
        liste
    }

    /** « lireJournal » déchiffre une page du journal avec la clé du téléphone (null si impossible : elle part telle quelle). */
    fun exporter(base: Base, lireJournal: (String) -> String? = Coffre::dechiffrer): String {
        val db = base.openHelper.writableDatabase
        val tables = JSONObject()
        TABLES.forEach { tables.put(it, lignes(db, "SELECT * FROM `$it` ORDER BY rowid")) }
        val journal = tables.getJSONArray("Entree")
        for (i in 0 until journal.length()) journal.getJSONObject(i).let { e ->
            lireJournal(e.getString("contenu"))?.let { e.put("clair", it); e.remove("contenu") }
        }
        val profil = lignes(db, "SELECT ${PROFIL.joinToString()} FROM Profil WHERE id = 1")
        return JSONObject().put("v", 1).put("profil", if (profil.length() > 0) profil.getJSONObject(0) else JSONObject())
            .put("tables", tables).toString()
    }

    /** Vrai si l'apprenant n'a encore rien saisi (les médias d'actualités, ajoutés tout seuls, ne comptent pas). */
    fun vide(export: String): Boolean = JSONObject(export).getJSONObject("tables").let { t -> TABLES.filter { it != "Source" }.all { t.getJSONArray(it).length() == 0 } }

    fun photos(export: String): List<String> = JSONObject(export).getJSONObject("tables").let { t ->
        val cours = t.getJSONArray("Cours").let { l -> (0 until l.length()).map { l.getJSONObject(it).getString("fichier") } }
        val schemas = t.optJSONArray("Question")?.let { l -> (0 until l.length()).map { l.getJSONObject(it).optString("schema") } } ?: emptyList()
        (cours + schemas).filter { Regex("[A-Za-z0-9._-]{1,80}").matches(it) }.distinct()
    }

    /** Remplace les données d'un seul bloc (tout ou rien). */
    fun importer(base: Base, export: String, ecrireJournal: (String) -> String = Coffre::chiffrer) {
        val o = JSONObject(export)
        val tables = o.getJSONObject("tables")
        val db = base.openHelper.writableDatabase
        fun valeurs(ligne: JSONObject, connues: Set<String>) = ContentValues().apply {
            ligne.keys().forEach { k ->
                if (k in connues) when (val v = ligne.get(k)) {
                    JSONObject.NULL -> putNull(k)
                    is Int -> put(k, v.toLong())
                    is Long -> put(k, v)
                    is Double -> put(k, v)
                    else -> put(k, v.toString())
                }
            }
        }
        fun colonnes(table: String) = db.query("PRAGMA table_info(`$table`)").use { c ->
            buildSet { while (c.moveToNext()) add(c.getString(1)) }
        }
        db.beginTransaction()
        try {
            TABLES.forEach { table ->
                val liste = tables.optJSONArray(table) ?: return@forEach
                val connues = colonnes(table)
                db.execSQL("DELETE FROM `$table`")
                for (i in 0 until liste.length()) {
                    val ligne = liste.getJSONObject(i)
                    if (table == "Entree" && ligne.has("clair")) ligne.put("contenu", ecrireJournal(ligne.getString("clair")))
                    db.insert(table, SQLiteDatabase.CONFLICT_REPLACE, valeurs(ligne, connues))
                }
            }
            db.execSQL("DELETE FROM Article")
            val profil = valeurs(o.getJSONObject("profil"), PROFIL.toSet())
            if (profil.size() > 0) db.update("Profil", SQLiteDatabase.CONFLICT_REPLACE, profil, "id = 1", null)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        base.invalidationTracker.refreshVersionsAsync()          // les écrans se redessinent
    }
}

object CompteEnLigne {
    private val verrou = Mutex()
    private fun memoire(c: Context) = c.getSharedPreferences("compte", Context.MODE_PRIVATE)

    fun connecte(c: Context) = memoire(c).getString("jeton", null) != null
    fun identifiant(c: Context): String = memoire(c).getString("identifiant", "")!!
    fun conflit(c: Context) = memoire(c).getBoolean("conflit", false)
    fun derniere(c: Context) = memoire(c).getLong("derniere", 0)
    private fun cle(c: Context): ByteArray? = memoire(c).getString("cle", null)?.let { Coffre.dechiffrer(it) }?.let { Base64.decode(it, Base64.NO_WRAP) }
    fun cleConnue(c: Context) = memoire(c).getString("cle", null) != null
    /** Jeton de la session en cours (null si déconnecté). */
    fun jeton(c: Context): String? = memoire(c).getString("jeton", null)

    /** Appel au serveur ; renvoie (code, réponse). */
    private fun appeler(c: Context, methode: String, chemin: String, corps: JSONObject? = null): Pair<Int, JSONObject> {
        val liaison = URL("${BuildConfig.API_SUIVI}$chemin").openConnection() as HttpURLConnection
        try {
            liaison.requestMethod = methode
            liaison.connectTimeout = 60_000
            liaison.readTimeout = 90_000
            memoire(c).getString("jeton", null)?.let { liaison.setRequestProperty("X-Jeton", it) }
            if (corps != null) {
                liaison.doOutput = true
                liaison.setRequestProperty("Content-Type", "application/json")
                liaison.outputStream.use { it.write(corps.toString().toByteArray()) }
            }
            val code = liaison.responseCode
            val texte = (if (code < 400) liaison.inputStream else liaison.errorStream)?.use { String(it.readBytes()) } ?: ""
            return code to (runCatching { JSONObject(texte) }.getOrNull() ?: JSONObject())
        } finally {
            liaison.disconnect()
        }
    }

    private fun exiger(r: Pair<Int, JSONObject>): JSONObject {
        check(r.first in 200..299) { (r.second.opt("detail") as? String) ?: "Impossible pour le moment (${r.first})." }
        return r.second
    }

    /** Appel avec la session du compte (abonnements) ; les refus du serveur deviennent un message clair. */
    fun serveur(c: Context, methode: String, chemin: String, corps: JSONObject? = null): JSONObject = exiger(appeler(c, methode, chemin, corps))

    private fun ouvrirSession(c: Context, r: JSONObject) {
        val m = memoire(c)
        val autre = identifiant(c) != r.getString("identifiant")
        m.edit().apply {
            if (autre) clear()                                     // autre compte : rien de l'ancien n'est réutilisé
            putString("jeton", r.getString("jeton")); putString("identifiant", r.getString("identifiant"))
            remove("par_google")
        }.apply()
    }

    /** Création ou connexion : garde la session et la clé de chiffrement (protégée par le coffre du téléphone). */
    suspend fun entrer(c: Context, saisie: String, motDePasse: String, creation: Boolean, accordParent: Boolean, totp: String = "") = withContext(Dispatchers.IO) {
        val id = Chiffre.normaliser(saisie) ?: error("Saisissez un e-mail ou un numéro de téléphone.")
        check(motDePasse.length >= 8) { "Le mot de passe doit avoir au moins 8 caractères." }
        val corps = JSONObject().put("identifiant", id).put("preuve", Chiffre.preuve(id, motDePasse))
        if (creation) corps.put("accord_parent", accordParent) else if (totp.isNotBlank()) corps.put("totp", totp.trim())
        val reponse = exiger(appeler(c, "POST", if (creation) "/api/comptes" else "/api/comptes/connexion", corps))
        if (reponse.optBoolean("second_facteur")) throw SecondFacteurRequis()
        ouvrirSession(c, reponse)
        memoire(c).edit().putString("cle", Coffre.chiffrer(Base64.encodeToString(Chiffre.cle(id, motDePasse), Base64.NO_WRAP))).apply()
    }

    /** « Ouvrir Avec Google » demandé depuis la page d'ouverture (retenu 5 minutes : le navigateur passe devant). */
    fun demanderDeverrouillage(c: Context) = memoire(c).edit().putLong("deverrouiller", System.currentTimeMillis()).apply()

    /**
     * Code à usage unique reçu au retour de Google. La clé des données, elle, vient toujours du mot de passe.
     * Rend vrai s'il faut ouvrir l'application : seulement avec le compte déjà présent sur ce téléphone.
     */
    suspend fun entrerParGoogle(c: Context, code: String): Boolean = withContext(Dispatchers.IO) {
        val ouvrir = System.currentTimeMillis() - memoire(c).getLong("deverrouiller", 0) < 5 * 60_000
        memoire(c).edit().remove("deverrouiller").apply()
        val r = exiger(appeler(c, "POST", "/api/google/echange", JSONObject().put("code", code)))
        check(!ouvrir || r.getString("identifiant") == identifiant(c)) { "Ce compte Google n'est pas celui de ce téléphone." }
        ouvrirSession(c, r)
        memoire(c).edit().putBoolean("par_google", true).apply()
        ouvrir
    }

    suspend fun moi(c: Context): JSONObject = withContext(Dispatchers.IO) {
        exiger(appeler(c, "GET", "/api/comptes/moi")).also { retenirGoogle(c, it) }
    }
    /** L'e-mail Google lié est retenu : à l'ouverture, Google ne redemande plus de choisir le compte. */
    private fun retenirGoogle(c: Context, moi: JSONObject) = memoire(c).edit().putString("google", moi.optString("google")).apply()

    suspend fun googleDisponible(c: Context) = withContext(Dispatchers.IO) { runCatching { appeler(c, "GET", "/api/google/config").second.optBoolean("disponible") }.getOrDefault(false) }
    fun adresseGoogle(c: Context): String = "${BuildConfig.API_SUIVI}/api/google/demarrer" +
        (memoire(c).getString("google", "")!!.let { if (it.isEmpty()) "" else "?indice=" + java.net.URLEncoder.encode(it, "UTF-8") })
    suspend fun adresseLiaisonGoogle(c: Context): String = withContext(Dispatchers.IO) { exiger(appeler(c, "POST", "/api/google/lier-url")).getString("url") }

    private fun preuve(c: Context, motDePasse: String) = JSONObject().put("preuve", Chiffre.preuve(identifiant(c), motDePasse))
    suspend fun delierGoogle(c: Context, motDePasse: String) = withContext(Dispatchers.IO) { exiger(appeler(c, "POST", "/api/google/delier", preuve(c, motDePasse))) }

    /** La clé est gardée : une reconnexion par Google sur ce téléphone ne redemande pas le mot de passe. */
    fun deconnecter(c: Context) = memoire(c).edit().remove("jeton").remove("conflit").remove("par_google").apply()

    /** Vrai si la session en cours a été ouverte avec Google. */
    fun parGoogle(c: Context) = connecte(c) && memoire(c).getBoolean("par_google", false)

    suspend fun supprimer(c: Context, motDePasse: String) = withContext(Dispatchers.IO) {
        exiger(appeler(c, "POST", "/api/comptes/supprimer", preuve(c, motDePasse)))
        memoire(c).edit().clear().apply()
    }

    /** Un tour de synchronisation. « choix » tranche un conflit (ENVOYER ou RECEVOIR). Rend le message à afficher. */
    suspend fun synchroniser(c: Context, choix: Action? = null): String = withContext(Dispatchers.IO) {
        verrou.withLock {
            check(connecte(c)) { "Connectez-vous d'abord." }
            val cle = cle(c) ?: error("Saisissez votre mot de passe pour lire vos données sur ce téléphone.")
            val m = memoire(c)
            val base = Base.ouvrir(c)
            val export = Donnees.exporter(base)
            val signature = MessageDigest.getInstance("SHA-256").digest(export.toByteArray()).joinToString("") { "%02x".format(it) }
            val serveur = exiger(appeler(c, "GET", "/api/comptes/moi")).also { retenirGoogle(c, it) }.getInt("version")
            val action = choix ?: decider(m.getInt("version", 0), serveur, signature != m.getString("signature", ""), Donnees.vide(export))
            fun noter(version: Int, s: String) = m.edit().putInt("version", version).putString("signature", s)
                .putLong("derniere", System.currentTimeMillis()).putBoolean("conflit", false).apply()
            when (action) {
                Action.RIEN -> { noter(serveur, signature); "✓ Tout est déjà à jour." }
                Action.CHOISIR -> { m.edit().putBoolean("conflit", true).apply(); "Deux versions différentes : choisissez laquelle garder." }
                Action.ENVOYER -> {
                    val enLigne = exiger(appeler(c, "GET", "/api/comptes/photos")).getJSONArray("photos")
                    val presentes = (0 until enLigne.length()).map { enLigne.getString(it) }.toSet()
                    val noms = Donnees.photos(export)
                    noms.filter { it !in presentes }.forEach { nom ->
                        val f = File(dossierCours(c), nom)
                        if (f.exists()) {
                            val limite = limitePhoto(Droits.courant(c).niveau)
                            fun deposer(max: Int) = appeler(c, "PUT", "/api/comptes/photos/$nom",
                                JSONObject().put("contenu", Chiffre.chiffrer(cle, photoPourSauvegarde(f, max))))
                            var reponse = deposer(limite)
                            // Formule changée depuis la dernière réponse connue : le serveur refuse, on réduit et on renvoie
                            if (reponse.first == 413 && limite > PHOTO_STANDARD) reponse = deposer(PHOTO_STANDARD)
                            exiger(reponse)
                        }
                    }
                    val corps = JSONObject().put("contenu", Chiffre.chiffrer(cle, export.toByteArray())).put("base_version", serveur).put("photos", JSONArray(noms))
                    noter(exiger(appeler(c, "PUT", "/api/comptes/donnees", corps)).getInt("version"), signature)
                    "✓ Vos données sont enregistrées en ligne."
                }
                Action.RECEVOIR -> {
                    val r = exiger(appeler(c, "GET", "/api/comptes/donnees"))
                    val recu = String(Chiffre.dechiffrer(cle, r.getString("contenu")))
                    // Les photos d'abord : une coupure laisse les données du téléphone intactes
                    Donnees.photos(recu).filter { !File(dossierCours(c), it).exists() }.forEach { nom ->
                        val p = appeler(c, "GET", "/api/comptes/photos/$nom")
                        if (p.first != 404) File(dossierCours(c), nom).writeBytes(Chiffre.dechiffrer(cle, exiger(p).getString("contenu")))
                    }
                    File(c.filesDir, "avant-reception.bin").writeText(Chiffre.chiffrer(cle, export.toByteArray()))   // copie de secours
                    Donnees.importer(base, recu)
                    val apres = MessageDigest.getInstance("SHA-256").digest(Donnees.exporter(base).toByteArray()).joinToString("") { "%02x".format(it) }
                    noter(r.getInt("version"), apres)
                    Rappels.programmer(c)
                    "✓ Vos données en ligne sont arrivées sur ce téléphone."
                }
            }
        }
    }
}
