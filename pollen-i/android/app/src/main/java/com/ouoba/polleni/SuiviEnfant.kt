package com.ouoba.polleni

import android.content.Context
import android.util.Base64
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import org.json.JSONArray
import org.json.JSONObject

// ===== Suivre son enfant DANS Pollen-i =====
// Le parent a, pour chaque enfant, un ESPACE À PART : une copie synchronisée. Ses propres données ne sont pas touchées.
// La clé n'existe que dans le lien : le serveur ne peut rien lire. Le journal intime ne part jamais.

private const val DRAPEAUX_CLE = Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING

private fun appel(methode: String, chemin: String, jeton: String = "", corps: JSONObject? = null) =
    BulletinParents.transport(methode, chemin, jeton, corps?.toString())

private fun refus(r: Pair<Int, JSONObject>) = (r.second.opt("detail") as? String) ?: "Serveur indisponible (${r.first})."


private fun empreinte(t: String) = MessageDigest.getInstance("SHA-256").digest(t.toByteArray()).joinToString("") { "%02x".format(it) }

/** Le droit d'envoyer des changements à l'enfant : seul celui qui a le lien sait le calculer. */
internal fun jetonRetour(cle: String) = empreinte("retour:$cle")


/** Côté ENFANT : publie ses données et reprend ce que le parent a apporté. */
object PartageSuivi {
    private fun memoire(c: Context) = c.getSharedPreferences("suivi_parent", Context.MODE_PRIVATE)
    fun actif(c: Context) = memoire(c).contains("id")
    /** Identifiant de MON partage (vide si je n'en ai pas). */
    fun identifiant(c: Context): String = memoire(c).getString("id", "")!!
    fun lien(c: Context) = "${BuildConfig.API_SUIVI}/suivre-app#${memoire(c).getString("id", "")}.${memoire(c).getString("cle", "")}"

    /** Ce que le parent reçoit : les données d'étude et de santé, ni journal intime ni réglages du téléphone. */
    fun contenu(export: String, nom: String, classe: String, parrainage: JSONObject? = null, partages: Int = 0): String {
        val o = JSONObject(export)
        o.getJSONObject("tables").apply { remove("Entree"); remove("Source") }
        if (parrainage != null) o.put("parrainage", parrainage)
        o.put("partages", partages)
        return o.put("profil", JSONObject()).put("enfant", JSONObject().put("nom", nom).put("classe", classe)).toString()
    }

    /** Mon abonnement et mon parrainage, relus une fois par heure (compte en ligne) ; sans réseau, la dernière lecture. */
    private fun parrainage(c: Context): JSONObject? {
        val m = memoire(c)
        val garde = m.getString("parrainage", null)?.let { JSONObject(it) }
        if (CompteEnLigne.jeton(c) == null || (garde != null && System.currentTimeMillis() - m.getLong("parrainage_le", 0) < 3_600_000)) return garde
        return runCatching {
            val o = Abonnement.charger(c)
            val actif = o.souscriptions.firstOrNull { it.actif }
            val lu = JSONObject().put("code", o.code).put("abonnement", actif?.let { "${it.nom} (${it.joursRestants} j restants)" } ?: "")
            o.points?.let { p -> lu.put("enCours", p.enCours).put("requis", p.requis).put("solde", p.solde).put("gagnes", p.gagnes).put("joursGagnes", p.joursGagnes) }
            m.edit().putString("parrainage", lu.toString()).putLong("parrainage_le", System.currentTimeMillis()).apply()
            lu
        }.getOrDefault(garde)
    }

    /** Un tour : reprendre les apports du parent, puis envoyer mes données. Rend le nombre d'apports repris. */
    suspend fun synchroniser(c: Context, base: Base = Base.ouvrir(c)): Int {
        val m = memoire(c)
        if (!actif(c)) {
            val r = appel("POST", "/api/bulletins")
            check(r.first == 201) { refus(r) }
            val cle = ByteArray(32).also { SecureRandom().nextBytes(it) }
            m.edit().clear().putString("id", r.second.getString("id")).putString("jeton", r.second.getString("jeton"))
                .putString("cle", Base64.encodeToString(cle, DRAPEAUX_CLE)).apply()
        }
        val id = m.getString("id", "")!!
        val jeton = m.getString("jeton", "")!!
        val cleTexte = m.getString("cle", "")!!
        val cle = Base64.decode(cleTexte, DRAPEAUX_CLE)

        var repris = 0
        val retours = appel("GET", "/api/bulletins/$id/retour", jeton)
        if (retours.first == 404) { m.edit().clear().apply(); error("Ce suivi n'existe plus : partagez à nouveau.") }
        val liste = retours.second.optJSONArray("retours") ?: JSONArray()
        var dernier = m.getInt("retour", 0)
        val ids = JSONObject(m.getString("ids", "{}")!!)
        for (i in 0 until liste.length()) {
            val r = liste.getJSONObject(i)
            val n = r.getInt("n")
            if (n <= dernier) continue
            val lot = runCatching { JSONObject(String(Chiffre.dechiffrer(cle, r.getString("donnees")))) }.getOrNull()
            if (lot != null) {
                val copie = lot.getString("base")                          // les correspondances valent pour une même copie
                val corr = ids.optJSONObject(copie) ?: JSONObject().also { ids.put(copie, it) }
                repris += Fusion.appliquer(base, lot.getJSONArray("changements"), corr)
                Platinium.redessiner(c, lot.getJSONArray("changements"))
            }
            dernier = n
            m.edit().putInt("retour", n).putString("ids", ids.toString()).remove("signature").apply()
        }
        if (liste.length() > 0) appel("DELETE", "/api/bulletins/$id/retour?jusqua=$dernier", jeton)
        if (repris > 0) Rappels.programmer(c)

        val profil = base.acces().lireProfil()
        val clair = contenu(Donnees.exporter(base) { null }, profil?.nom ?: "", profil?.classe ?: "", parrainage(c), Partages.nombre(c))
        val signature = empreinte("2" + clair + (CompteEnLigne.jeton(c) != null))
        // Sans changement depuis moins d'un jour, rien n'est renvoyé (le partage s'efface après 30 jours sans envoi)
        if (signature != m.getString("signature", "") || System.currentTimeMillis() - m.getLong("dernier", 0) > 86_400_000) {
            val r = appel("PUT", "/api/bulletins/$id", jeton, JSONObject().put("donnees", Chiffre.chiffrer(cle, clair.toByteArray()))
                .put("retour", empreinte(jetonRetour(cleTexte)))
                // Qui je suis : mon abonnement couvre le suivi gratuit de mon parent
                .put("qui", JSONObject().put("appareil", Droits.appareil(c)).put("empreinte", Droits.empreinte(c)).put("compte", CompteEnLigne.jeton(c) ?: "")))
            if (r.first == 404) { m.edit().clear().apply(); error("Ce suivi n'existe plus : partagez à nouveau.") }
            check(r.first == 200) { refus(r) }
            m.edit().putString("signature", signature).putLong("dernier", System.currentTimeMillis()).apply()
        }
        return repris
    }

    fun arreter(c: Context): Boolean {
        val m = memoire(c)
        val code = runCatching { appel("DELETE", "/api/bulletins/${m.getString("id", "")}", m.getString("jeton", "")!!).first }.getOrDefault(0)
        if (code != 200 && code != 404) return false
        m.edit().clear().apply()
        return true
    }
}

/** Un enfant suivi = un espace. */
data class Suivi1(val id: String, val nom: String, val dernier: Long)

/** Côté PARENT. */
object Espaces {
    /** Espace affiché : vide = le mien. Gardé en mémoire seulement : l'application rouvre toujours sur mon espace. */
    @Volatile var courant = ""
    /** Natures d'espace : « b- » enfant suivi, « k- » classe où je suis inscrit, « a- » classe que j'administre. */
    fun enfant() = courant.startsWith("b-")
    fun inscrit() = courant.startsWith("k-")
    fun administration() = courant.startsWith("a-")
    /** Vrai après un changement d'espace : pas besoin de redemander le mot de passe, et le choix est fait. */
    @Volatile var deverrouille = false
    @Volatile var choisi = false

    private fun memoire(c: Context) = c.getSharedPreferences("espaces", Context.MODE_PRIVATE)
    private fun fiches(c: Context) = JSONObject(memoire(c).getString("liste", "{}")!!)
    private fun ecrire(c: Context, o: JSONObject) = memoire(c).edit().putString("liste", o.toString()).apply()
    private fun copie(c: Context, id: String) = File(c.filesDir, "copie-$id.json")

    fun liste(c: Context): List<Suivi1> = fiches(c).let { o -> o.keys().asSequence().map { id ->
        val f = o.getJSONObject(id); Suivi1(id, f.optString("nom"), f.optLong("dernier")) }.sortedBy { it.nom }.toList() }

    /** Le droit du parent sur cet espace (calculé à partir de la clé du lien). */
    fun acces(c: Context, id: String = courant): String = fiches(c).optJSONObject(id)?.optString("cle")?.let { jetonRetour(it) } ?: ""

    fun parrainage(c: Context, id: String = courant): JSONObject? = fiches(c).optJSONObject(id)?.optJSONObject("parrainage")

    /** Contacts à qui l'enfant a envoyé le lien ; rien tant que son téléphone ne l'a pas transmis. */
    fun partages(c: Context, id: String = courant): Int? = fiches(c).optJSONObject(id)?.let { if (it.has("partages")) it.getInt("partages") else null }

    fun nom(c: Context, id: String = courant): String = fiches(c).optJSONObject(id)?.optString("nom") ?: ""

    /** La base de l'espace demandé. */
    fun base(c: Context, id: String = courant): Base = if (id.isEmpty()) Base.ouvrir(c) else Base.espace(c, id)

    /** Retrouve l'identifiant et la clé dans le lien collé ou ouvert ; null si ce n'en est pas un. */
    fun lireLien(texte: String): Pair<String, String>? =
        Regex("(b-[A-Za-z0-9_-]{10,40})\\.([A-Za-z0-9_-]{43})").find(texte)?.let { it.groupValues[1] to it.groupValues[2] }

    /** Crée l'espace d'un enfant à partir de son lien (mes propres données ne changent pas). Rend son identifiant. */
    suspend fun ajouter(c: Context, lien: String, base: Base? = null, monPartage: String = PartageSuivi.identifiant(c)): String {
        val (id, cle) = lireLien(lien) ?: error("Collez le lien reçu en entier.")
        // Mon propre lien montrerait MES données sous le nom d'un « enfant »
        check(id != monPartage) { "Ce lien envoie VOS données. Demandez celui envoyé depuis le téléphone de votre enfant." }
        val r = appel("GET", "/api/bulletins/$id")
        check(r.first == 200) { refus(r) }
        val clair = runCatching { String(Chiffre.dechiffrer(Base64.decode(cle, DRAPEAUX_CLE), r.second.getString("donnees"))) }.getOrElse { error("Ce lien est incomplet ou abîmé.") }
        check(JSONObject(clair).has("enfant")) { "Ce lien sert à la page Web : demandez à votre enfant « Envoyer Mon Travail À Mon Parent »." }
        val cible = base ?: Base.espace(c, id)
        // L'espace s'ouvre avec mon mot de passe, et ne sonne jamais
        Base.ouvrir(c).acces().lireProfil()?.let { cible.acces().enregistrer(it.copy(rappels = false, suiviTrajets = false)) }
        ecrire(c, fiches(c).put(id, JSONObject().put("cle", cle).put("nom", JSONObject(clair).getJSONObject("enfant").optString("nom"))))
        copie(c, id).delete()
        actualiser(c, id, cible)
        return id
    }

    /** Un tour : envoyer ce que j'ai changé dans la copie, puis reprendre les nouveautés de l'enfant. Rend le message à afficher. */
    suspend fun actualiser(c: Context, id: String, base: Base = Base.espace(c, id)): String {
        val tout = fiches(c)
        val f = tout.optJSONObject(id) ?: return ""
        val cleTexte = f.getString("cle")
        val cle = Base64.decode(cleTexte, DRAPEAUX_CLE)
        fun noter() = ecrire(c, fiches(c).put(id, f.put("dernier", System.currentTimeMillis())))
        var envoyes = 0
        // 1. Mes apports partent d'abord : sans envoi réussi, ma copie n'est pas remplacée
        val reference = copie(c, id)
        if (reference.exists()) {
            val actuel = Donnees.exporter(base) { null }
            val changements = Fusion.changements(reference.readText(), actuel)
            Platinium.joindre(c, changements)
            if (changements.length() > 0) {
                val lot = JSONObject().put("base", f.optString("maj")).put("changements", changements).toString()
                val r = appel("POST", "/api/bulletins/$id/retour", jetonRetour(cleTexte), JSONObject().put("donnees", Chiffre.chiffrer(cle, lot.toByteArray())))
                check(r.first == 201) { refus(r) }
                reference.writeText(actuel)
                envoyes = changements.length()
            }
        }
        // 2. Les nouveautés de l'enfant
        val r = appel("GET", "/api/bulletins/$id")
        check(r.first == 200) { if (r.first == 404) "Votre enfant a arrêté ce suivi." else refus(r) }
        val maj = r.second.optString("maj")
        val recu = maj != f.optString("maj") || !reference.exists()
        if (recu) {
            val clair = String(Chiffre.dechiffrer(cle, r.second.getString("donnees")))
            val avant = if (reference.exists()) reference.readText() else null
            Donnees.importer(base, clair) { it }
            val apres = Donnees.exporter(base) { null }
            reference.writeText(apres)
            // À la création de l'espace tout est nouveau : pas de bulle
            if (avant != null) Nouveautes.ajouter(c, id, Nouveautes.comparer(avant, apres))
            f.put("maj", maj).put("nom", JSONObject(clair).getJSONObject("enfant").optString("nom"))
            JSONObject(clair).optJSONObject("parrainage")?.let { f.put("parrainage", it) }
            if (JSONObject(clair).has("partages")) f.put("partages", JSONObject(clair).getInt("partages"))
        }
        noter()
        return when {
            envoyes > 0 -> "✓ Vos apports sont envoyés ($envoyes)."
            recu -> "✓ Nouveautés reçues."
            else -> "✓ Déjà à jour."
        }
    }

    /** Retire l'espace de ce téléphone (rien ne change chez l'enfant). */
    fun retirer(c: Context, id: String) {
        if (courant == id) courant = ""
        ecrire(c, fiches(c).apply { remove(id) })
        copie(c, id).delete()
        Base.fermerEspace(c, id)
        Nouveautes.oublier(c, id)
    }
}
