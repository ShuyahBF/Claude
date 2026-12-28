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

    /** La télé reliée (vide = aucune) et son code, gardés sur le téléphone et dans le compte en ligne. */
    var reliee by mutableStateOf("")
        private set
    var code by mutableStateOf("")
        private set
    /** « Afficher sur la télé » : allumé par défaut dès qu'une télé est reliée. */
    var actif by mutableStateOf(true)
        private set
    val diffuse get() = reliee.isNotEmpty() && actif

    private val CRAYONS = intArrayOf(0xFFD32F2F.toInt(), 0xFF1565C0.toInt(), 0xFF2E7D32.toInt(), 0xFF111111.toInt())

    private fun memoire(c: Context) = c.getSharedPreferences("tele", Context.MODE_PRIVATE)
    private fun retenir(c: Context, id: String, son: String) {
        memoire(c).edit().putString("id", id).putString("code", son).apply()
        reliee = id; code = son
        if (diffuse) Miroir.demarrer(c)
    }

    /** Relit la télé du téléphone ; à défaut (nouveau téléphone), celle gardée dans le compte. */
    fun charger(c: Context) {
        actif = memoire(c).getBoolean("actif", true)
        reliee = memoire(c).getString("id", "")!!
        code = memoire(c).getString("code", "")!!
        if (diffuse) Miroir.demarrer(c)
        else if (reliee.isEmpty()) {
            val app = c.applicationContext
            Thread { runCatching { retrouver(app) } }.start()
        }
    }

    fun retrouver(c: Context) {
        val r = transport(c, "GET", "/api/tv/mienne", null)
        if (r.optString("id").isNotEmpty()) retenir(c, r.getString("id"), r.optString("code"))
    }

    fun appairer(c: Context, saisi: String) {
        val r = transport(c, "POST", "/api/tv/appairer", JSONObject().put("code", saisi.filter { it.isDigit() }))
        choisirActif(c, true)
        retenir(c, r.getString("id"), r.optString("code"))
    }

    fun choisirActif(c: Context, oui: Boolean) {
        memoire(c).edit().putBoolean("actif", oui).apply()
        actif = oui
        if (diffuse) Miroir.demarrer(c)
    }

    /** Retire la télé du compte et du téléphone. */
    fun oublier(c: Context) {
        val id = reliee
        if (id.isNotEmpty()) transport(c, "DELETE", "/api/tv/$id", null)
        retenir(c, "", "")
    }

    /** La télé regarde-t-elle en ce moment ? */
    fun allumee(c: Context): Boolean = transport(c, "GET", "/api/tv/mienne", null).optBoolean("allumee")

    /** Envoie ce que la télé doit montrer ; rend faux si elle est éteinte. */
    fun envoyer(c: Context, vue: JSONObject): Boolean {
        val id = reliee
        if (id.isEmpty()) return false
        return try {
            transport(c, "PUT", "/api/tv/$id/vue", vue).optBoolean("allumee", true)
        } catch (e: IllegalStateException) {
            if (e.message?.contains("reliée") == true) retenir(c, "", "")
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
