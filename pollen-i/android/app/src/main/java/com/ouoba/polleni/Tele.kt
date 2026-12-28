package com.ouoba.polleni

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.ByteArrayOutputStream
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

// ===== « Ma Télé » : la page de cours du téléphone affichée sur un téléviseur, après saisie de son code =====
object Tele {
    /** Remplaçable dans les tests : (contexte, méthode, chemin, corps) -> réponse. */
    internal var transport: (Context, String, String, JSONObject?) -> JSONObject = CompteEnLigne::serveur

    /** Identifiant de la télé reliée (vide = aucune) ; les écrans se mettent à jour tout seuls. */
    var reliee by mutableStateOf("")
        private set

    private val CRAYONS = intArrayOf(0xFFD32F2F.toInt(), 0xFF1565C0.toInt(), 0xFF2E7D32.toInt(), 0xFF111111.toInt())

    private fun memoire(c: Context) = c.getSharedPreferences("tele", Context.MODE_PRIVATE)

    /** « Format télé » : tant qu'une télé est reliée, le téléphone passe à l'horizontale pour la remplir. */
    var paysage by mutableStateOf(true)
        private set
    fun choisirPaysage(c: Context, oui: Boolean) { memoire(c).edit().putBoolean("paysage", oui).apply(); paysage = oui }
    val couche get() = reliee.isNotEmpty() && paysage
    private fun retenir(c: Context, id: String) { memoire(c).edit().putString("id", id).apply(); reliee = id; if (id.isNotEmpty()) Miroir.demarrer(c) }
    fun charger(c: Context) { paysage = memoire(c).getBoolean("paysage", true); reliee = memoire(c).getString("id", "")!!; if (reliee.isNotEmpty()) Miroir.demarrer(c) }

    fun appairer(c: Context, code: String) {
        val r = transport(c, "POST", "/api/tv/appairer", JSONObject().put("code", code.filter { it.isDigit() }))
        retenir(c, r.getString("id"))
    }

    /** La télé est oubliée même sans réseau : elle s'efface d'elle-même côté serveur. */
    fun arreter(c: Context) {
        val id = reliee
        retenir(c, "")
        if (id.isNotEmpty()) runCatching { transport(c, "DELETE", "/api/tv/$id", null) }
    }

    fun envoyer(c: Context, vue: JSONObject) {
        val id = reliee
        if (id.isEmpty()) return
        try {
            transport(c, "PUT", "/api/tv/$id/vue", vue)
        } catch (e: IllegalStateException) {
            if (e.message?.contains("reliée") == true) retenir(c, "")          // la télé a changé de code
            throw e
        }
    }

    /** Ce que la télé montre : le texte avec ses surlignages, ou la photo avec ses dessins ; une illustration montre les deux. */
    fun vue(c: Context, titre: String, page: Cours, photo: Boolean, position: Int = 0): JSONObject {
        val marques = Marques.lire(page.marques)
        val illustration = page.note == "Illustration de Liluvine"
        val image = if ((photo || illustration) && page.fichier.isNotBlank()) image(File(dossierCours(c), page.fichier), marques.traits) else ""
        val texte = if (photo && image.isNotEmpty()) "" else page.texte.take(20000)
        return JSONObject().put("titre", titre.take(200)).put("texte", texte).put("image", image).put("position", position)
            .put("surlignes", JSONArray(if (texte.isEmpty()) emptyList() else marques.surlignes.take(300).map { JSONArray().put(it.debut).put(it.fin).put(it.couleur) }))
    }

    /** La photo et ses dessins en un seul JPEG, assez léger pour le serveur. */
    private fun image(fichier: File, traits: List<Trait>): String {
        var bitmap = lireImage(fichier, 1280)?.copy(Bitmap.Config.ARGB_8888, true) ?: return ""
        val toile = Canvas(bitmap)
        val crayon = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND; strokeWidth = maxOf(4f, bitmap.width / 160f) }
        traits.filter { it.points.size >= 4 }.forEach { t ->
            crayon.color = CRAYONS[t.couleur.coerceIn(0, CRAYONS.lastIndex)]
            val chemin = Path().apply {
                moveTo(t.points[0] * bitmap.width, t.points[1] * bitmap.height)
                for (i in 2 until t.points.size - 1 step 2) lineTo(t.points[i] * bitmap.width, t.points[i + 1] * bitmap.height)
            }
            toile.drawPath(chemin, crayon)
        }
        var qualite = 80
        while (true) {
            val sortie = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, qualite, sortie)
            val texte = Base64.encodeToString(sortie.toByteArray(), Base64.NO_WRAP)
            if (texte.length <= 880_000) return texte
            if (qualite > 40) qualite -= 20 else bitmap = Bitmap.createScaledBitmap(bitmap, bitmap.width * 3 / 4, bitmap.height * 3 / 4, true)
        }
    }
}
