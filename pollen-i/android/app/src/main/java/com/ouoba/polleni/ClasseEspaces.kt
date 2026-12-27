package com.ouoba.polleni

import android.content.Context
import java.net.URLEncoder
import org.json.JSONArray
import org.json.JSONObject

// ===== Une classe est un espace à part : le créateur l'administre avec les écrans habituels, les inscrits la reçoivent =====

data class EspaceClasse(val cle: String, val nom: String, val admin: Boolean)

object ClasseEspaces {
    /** Ce qui compose une classe : ni journal, ni santé, ni réponses du créateur. */
    private val PARTAGEES = listOf("Matiere", "Cours", "Seance", "Epreuve", "Question")

    private fun memoire(c: Context) = c.getSharedPreferences("classes_espaces", Context.MODE_PRIVATE)
    private fun fiche(c: Context, cle: String) = memoire(c).getString(cle, null)?.let { JSONObject(it) }
    private fun ecrire(c: Context, cle: String, f: JSONObject) = memoire(c).edit().putString(cle, f.toString()).apply()

    fun cle(id: String, admin: Boolean) = (if (admin) "a-" else "k-") + id

    fun liste(c: Context): List<EspaceClasse> = memoire(c).all.keys.mapNotNull { cle ->
        fiche(c, cle)?.let { EspaceClasse(cle, it.optString("nom"), cle.startsWith("a-")) }
    }.sortedBy { it.nom }

    fun nom(c: Context, cle: String) = fiche(c, cle)?.optString("nom") ?: ""

    /** Le contenu publié : les matières, le texte des cours, le planning et les évaluations de l'espace. */
    fun publication(export: String): String {
        val tables = JSONObject(export).getJSONObject("tables")
        val garde = JSONObject()
        PARTAGEES.forEach { garde.put(it, tables.optJSONArray(it) ?: JSONArray()) }
        return JSONObject().put("v", 1).put("profil", JSONObject()).put("tables", garde).toString()
    }

    /** Crée l'espace de la classe sur ce téléphone (ou le rouvre), puis le met à jour. Rend sa clé. */
    suspend fun ouvrir(c: Context, id: String, nom: String, admin: Boolean, base: Base? = null): String {
        val cle = cle(id, admin)
        val cible = base ?: Base.espace(c, cle)
        if (fiche(c, cle) == null) {
            // L'espace s'ouvre avec mon mot de passe, et ne sonne jamais
            Base.ouvrir(c).acces().lireProfil()?.let { cible.acces().enregistrer(it.copy(rappels = false, suiviTrajets = false)) }
            ecrire(c, cle, JSONObject().put("nom", nom))
        }
        synchroniser(c, cle, cible)
        return cle
    }

    /** Inscrit : reçoit les nouveautés et envoie sa progression. Créateur : publie ce qu'il a changé. */
    suspend fun synchroniser(c: Context, cle: String, base: Base = Base.espace(c, cle)): String {
        val f = fiche(c, cle) ?: return ""
        val id = cle.drop(2)
        return if (cle.startsWith("a-")) publier(c, cle, id, f, base) else recevoir(c, cle, id, f, base)
    }

    private suspend fun recevoir(c: Context, cle: String, id: String, f: JSONObject, base: Base): String {
        val r = try {
            Classes.appeler(c, "GET", "/$id/contenu?depuis=" + URLEncoder.encode(f.optString("maj"), "UTF-8"))
        } catch (e: Exception) {
            if (e.message != "Classe introuvable.") throw e
            // Retiré de la classe (ou classe supprimée) : la copie s'en va, sauf tant qu'elle est à l'écran
            if (Espaces.courant != cle) retirer(c, cle)
            return "Vous n'êtes plus inscrit à cette classe."
        }
        val maj = r.optString("maj")
        var recu = false
        if (maj.isNotEmpty() && maj != f.optString("maj")) {
            val avant = Donnees.exporter(base) { null }
            // Seules les tables de la classe sont remplacées : mes réponses restent
            Donnees.importer(base, r.getString("contenu")) { it }
            if (f.optString("maj").isNotEmpty()) Nouveautes.ajouter(c, cle, Nouveautes.comparer(avant, Donnees.exporter(base) { null }))
            recu = true
        }
        ecrire(c, cle, f.put("maj", maj).put("nom", r.optString("nom", f.optString("nom"))))
        // Ma progression part au créateur quand elle a changé
        val bilan = BulletinParents.contenu(base.acces(), setOf("evaluations"))
        val progres = JSONObject().put("progression", bilan.getJSONArray("progression")).put("evaluations", bilan.getJSONArray("evaluations"))
        if (progres.toString() != f.optString("envoye")) {
            Classes.appeler(c, "PUT", "/$id/progression", progres)
            ecrire(c, cle, f.put("envoye", progres.toString()))
        }
        return when {
            maj.isEmpty() -> "Le créateur n'a encore rien publié."
            recu -> "✓ Nouveautés de la classe reçues."
            else -> "✓ Déjà à jour."
        }
    }

    private suspend fun publier(c: Context, cle: String, id: String, f: JSONObject, base: Base): String {
        // Premier passage sur ce téléphone : reprendre ce qui est déjà publié, pour ne pas l'effacer
        if (!f.optBoolean("pret")) {
            val r = Classes.appeler(c, "GET", "/$id/contenu")
            if (r.optString("contenu").isNotEmpty()) {
                Donnees.importer(base, r.getString("contenu")) { it }
                f.put("envoye", publication(Donnees.exporter(base) { null }))
            }
            ecrire(c, cle, f.put("pret", true))
        }
        val contenu = publication(Donnees.exporter(base) { null })
        if (contenu == f.optString("envoye")) return "✓ Déjà publié."
        val vide = JSONObject(contenu).getJSONObject("tables").let { t -> PARTAGEES.all { t.getJSONArray(it).length() == 0 } }
        if (vide && f.optString("envoye").isEmpty()) return "Ajoutez des matières, puis publiez."
        Classes.appeler(c, "PUT", "/$id/contenu", JSONObject().put("contenu", contenu))
        ecrire(c, cle, f.put("envoye", contenu))
        return "✓ Classe publiée."
    }

    /** Retire l'espace de ce téléphone (quitter la classe, ou en avoir été retiré). */
    fun retirer(c: Context, cle: String) {
        if (Espaces.courant == cle) Espaces.courant = ""
        memoire(c).edit().remove(cle).apply()
        Base.fermerEspace(c, cle)
        Nouveautes.oublier(c, cle)
    }

    fun toutRetirer(c: Context) = liste(c).forEach { retirer(c, it.cle) }
}
