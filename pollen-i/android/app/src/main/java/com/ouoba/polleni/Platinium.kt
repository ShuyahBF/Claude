package com.ouoba.polleni

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import java.io.File
import org.json.JSONObject
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

// ===== Formule PLATINIUM : explications, illustrations et schémas à annoter =====
object Platinium {
    /** Remplaçable dans les tests. */
    internal var transport: (Context, String, String, JSONObject?) -> JSONObject = CompteEnLigne::serveur

    // La formule de CE téléphone, même dans l'espace d'un enfant : le serveur vérifie celui qui demande
    fun ouvert(c: Context): Boolean = Droits.miens(c).niveau in listOf("platinium", "libre")

    private fun demande(c: Context, matiere: String, classe: String, cours: String) = JSONObject().put("appareil", Droits.appareil(c))
        .put("empreinte", Droits.empreinte(c)).put("matiere", matiere).put("classe", classe).put("cours", cours.take(8000))

    fun expliquer(c: Context, matiere: String, classe: String, cours: String, selection: String): String =
        transport(c, "POST", "/api/platinium/expliquer", demande(c, matiere, classe, cours).put("selection", selection.take(1500))).getString("explication")

    fun schema(c: Context, matiere: String, classe: String, cours: String, question: Boolean): JSONObject =
        transport(c, "POST", "/api/platinium/schema", demande(c, matiere, classe, cours).put("mode", if (question) "question" else "illustration"))

    /** Dessine le schéma reçu et le range parmi les images de cours : il s'annote comme une photo. Rend le nom du fichier. */
    fun dessiner(c: Context, schema: JSONObject): String {
        val image = image(schema)
        val nom = nouveauNom()
        File(dossierCours(c), nom).outputStream().use { image.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        return nom
    }

    // ----- Illustration créée par le parent : sa description (du texte) voyage, l'image est redessinée chez l'enfant -----
    private val NOM_IMAGE = Regex("^[A-Za-z0-9_-]{1,80}\\.jpg$")

    fun garderPourEnfant(c: Context, fichier: String, schema: JSONObject) = File(dossierCours(c), "$fichier.schema").writeText(schema.toString())

    /** Chez le parent : ajoute la description à chaque nouvelle page illustrée qui part vers l'enfant. */
    fun joindre(c: Context, changements: org.json.JSONArray) {
        for (i in 0 until changements.length()) {
            val x = changements.getJSONObject(i)
            if (x.optString("t") != "Cours" || x.optString("op") != "ajout") continue
            val fiche = File(dossierCours(c), x.getJSONObject("ligne").optString("fichier") + ".schema")
            if (fiche.isFile) x.put("schema", JSONObject(fiche.readText()))
        }
    }

    /** Chez l'enfant : redessine les images reçues. Le nom est contrôlé, rien n'est jamais écrasé. */
    fun redessiner(c: Context, changements: org.json.JSONArray) {
        for (i in 0 until changements.length()) {
            val x = changements.getJSONObject(i)
            val schema = x.optJSONObject("schema") ?: continue
            val nom = x.optJSONObject("ligne")?.optString("fichier") ?: continue
            val cible = File(dossierCours(c).apply { mkdirs() }, nom)
            if (!NOM_IMAGE.matches(nom) || cible.exists()) continue
            runCatching { val image = image(schema); cible.outputStream().use { image.compress(Bitmap.CompressFormat.JPEG, 92, it) } }
        }
    }

    fun image(schema: JSONObject): Bitmap {
        val largeur = 1000
        val hauteur = 800
        val marge = 90f                                            // place du titre
        val b = Bitmap.createBitmap(largeur, hauteur, Bitmap.Config.ARGB_8888)
        val toile = Canvas(b)
        toile.drawColor(Color.WHITE)
        val encre = 0xFF0A1E3D.toInt()
        val trait = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 4f; color = encre }
        val fond = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = 0xFFFFF3CD.toInt() }
        val lettres = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = encre; textAlign = Paint.Align.CENTER }
        fun x(v: Double) = (20 + v / 100 * (largeur - 40)).toFloat()
        fun y(v: Double) = (marge + v / 100 * (hauteur - marge - 20)).toFloat()
        // Texte coupé en lignes et réduit s'il le faut pour tenir dans sa zone
        fun ecrire(texte: String, zone: RectF) {
            if (texte.isBlank()) return
            var taille = 30f
            var lignes: List<String>
            while (true) {
                lettres.textSize = taille
                lignes = texte.split(" ").fold(mutableListOf<String>()) { l, mot ->
                    if (l.isNotEmpty() && lettres.measureText(l.last() + " " + mot) <= zone.width() - 12) l[l.lastIndex] = l.last() + " " + mot else l.add(mot)
                    l
                }
                if (taille <= 16f || (lignes.size * taille * 1.2f <= zone.height() && lignes.all { lettres.measureText(it) <= zone.width() - 12 })) break
                taille -= 2f
            }
            var ligne = zone.centerY() - lignes.size * taille * 1.2f / 2 + taille
            lignes.forEach { toile.drawText(it, zone.centerX(), ligne, lettres); ligne += taille * 1.2f }
        }
        ecrire(schema.optString("titre"), RectF(20f, 10f, largeur - 20f, marge - 10))
        val elements = schema.optJSONArray("elements") ?: return b
        for (i in 0 until elements.length()) {
            val e = elements.getJSONObject(i)
            if (e.optString("type") == "fleche") {
                val x1 = x(e.optDouble("x")); val y1 = y(e.optDouble("y")); val x2 = x(e.optDouble("x2")); val y2 = y(e.optDouble("y2"))
                toile.drawLine(x1, y1, x2, y2, trait)
                val angle = atan2(y2 - y1, x2 - x1)
                val pointe = Path().apply {
                    moveTo(x2, y2)
                    lineTo(x2 - 22 * cos(angle - 0.45f), y2 - 22 * sin(angle - 0.45f))
                    lineTo(x2 - 22 * cos(angle + 0.45f), y2 - 22 * sin(angle + 0.45f))
                    close()
                }
                toile.drawPath(pointe, Paint(trait).apply { style = Paint.Style.FILL })
                // Le mot de la flèche est posé sur une étiquette blanche : le trait ne le barre pas
                val mot = e.optString("texte")
                if (mot.isNotBlank()) {
                    lettres.textSize = 30f
                    val demi = minOf(100f, lettres.measureText(mot) / 2 + 10)
                    val zone = RectF((x1 + x2) / 2 - demi, (y1 + y2) / 2 - 22, (x1 + x2) / 2 + demi, (y1 + y2) / 2 + 22)
                    toile.drawRect(zone, Paint().apply { color = Color.WHITE })
                    ecrire(mot, zone)
                }
            } else {
                val zone = RectF(x(e.optDouble("x")), y(e.optDouble("y")),
                    x(minOf(100.0, e.optDouble("x") + e.optDouble("l", 20.0))), y(minOf(100.0, e.optDouble("y") + e.optDouble("h", 10.0))))
                when (e.optString("type")) {
                    "boite" -> { toile.drawRoundRect(zone, 18f, 18f, fond); toile.drawRoundRect(zone, 18f, 18f, trait) }
                    "cercle" -> { toile.drawOval(zone, fond); toile.drawOval(zone, trait) }
                }
                ecrire(e.optString("texte"), zone)
            }
        }
        return b
    }
}
