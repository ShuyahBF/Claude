package com.ouoba.polleni

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.view.View
import android.view.inspector.WindowInspector
import java.io.ByteArrayOutputStream
import org.json.JSONObject

// ===== Recopie de l'écran de Pollen-i sur la télé =====
// Seules les fenêtres de Pollen-i sont photographiées (jamais les autres applications ni les notifications).
// Les pages privées (journal intime, portefeuille, pièce d'identité, compte, mot de passe) ne partent jamais.
object Miroir {
    /** Nombre de pages privées ouvertes : tant qu'il y en a une, rien de l'écran n'est envoyé. */
    var prive = 0
    /** Vrai pendant la lecture d'un cours en plein écran : le lecteur envoie alors le texte en grand. */
    var lecture = false
        set(valeur) { field = valeur; if (valeur) dernier = "" }

    private val principal = Handler(Looper.getMainLooper())
    private var actif = false
    @Volatile private var envoi = false
    @Volatile private var dernier = ""

    fun demarrer(c: Context) {
        val app = c.applicationContext
        principal.post {
            dernier = ""
            if (!actif) { actif = true; tour(app) }
        }
    }

    private fun tour(c: Context) {
        if (Tele.reliee.isEmpty()) { actif = false; return }
        if (!envoi && !lecture) vue(fenetres(c))?.let { vue ->
            val cle = vue.getString("texte") + vue.getString("image").hashCode()
            if (cle != dernier) {                                                 // rien n'a bougé : rien n'est renvoyé
                envoi = true
                dernier = cle
                Thread {
                    runCatching { Tele.envoyer(c, vue) }.onFailure { dernier = "" }
                    envoi = false
                }.start()
            }
        }
        principal.postDelayed({ tour(c) }, 1500)
    }

    private fun fenetres(c: Context): List<View> =
        if (Build.VERSION.SDK_INT >= 29) WindowInspector.getGlobalWindowViews() else listOfNotNull(dernierEcran?.get())

    /** Android 8 et 9 : seule la fenêtre principale est connue. */
    var dernierEcran: java.lang.ref.WeakReference<View>? = null

    /** Ce qui doit partir : l'image des fenêtres visibles, ou un cadenas sur une page privée. Rien si Pollen-i n'est pas à l'écran. */
    internal fun vue(fenetres: List<View>): JSONObject? {
        val visibles = fenetres.filter { it.windowVisibility == View.VISIBLE && it.isShown && it.width > 0 && it.height > 0 }
        if (visibles.isEmpty()) return null
        fun message(texte: String, image: String) = JSONObject().put("titre", "").put("texte", texte).put("image", image)
        if (prive > 0) return message("🔒 Page privée : elle ne s'affiche pas sur la télé.", "")
        return runCatching { message("", photo(visibles)) }.getOrNull()
    }

    private fun photo(vues: List<View>): String {
        val place = IntArray(2)
        val largeur = vues.maxOf { v -> v.getLocationOnScreen(place); place[0] + v.width }
        val hauteur = vues.maxOf { v -> v.getLocationOnScreen(place); place[1] + v.height }
        val echelle = minOf(1f, 1280f / maxOf(largeur, hauteur))
        val bitmap = Bitmap.createBitmap((largeur * echelle).toInt(), (hauteur * echelle).toInt(), Bitmap.Config.RGB_565)
        val toile = Canvas(bitmap)
        toile.scale(echelle, echelle)
        vues.forEachIndexed { i, v ->
            v.getLocationOnScreen(place)
            val plein = v.width >= largeur && v.height >= hauteur - place[1]
            if (i > 0 && !plein) toile.drawColor(Color.argb(110, 0, 0, 0))        // fenêtre par-dessus : le fond est assombri
            toile.save()
            toile.translate(place[0].toFloat(), place[1].toFloat())
            v.draw(toile)
            toile.restore()
        }
        var qualite = 70
        while (true) {
            val sortie = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, qualite, sortie)
            val texte = Base64.encodeToString(sortie.toByteArray(), Base64.NO_WRAP)
            if (texte.length <= 880_000 || qualite <= 30) return texte
            qualite -= 20
        }
    }
}
