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

// ===== Ce que la télé montre pendant qu'on se sert de Pollen-i =====
// Les pages de travail sont redessinées en grandes cartes ; les autres sont recopiées (jamais les autres applications).
// Les pages privées (journal intime, portefeuille, pièce d'identité, compte, mot de passe) ne partent jamais.
object Miroir {
    /** Nombre de pages privées ouvertes : tant qu'il y en a une, rien de l'écran n'est envoyé. */
    var prive = 0
    /** Vrai pendant la lecture d'un cours en plein écran : le lecteur envoie alors le texte en grand. */
    var lecture = false
        set(valeur) { field = valeur; if (valeur) dernier = "" }

    /** Onglet affiché (nom de l'onglet), et vue posée par une fenêtre au premier plan (question d'évaluation). */
    var page = ""
    var premierPlan: JSONObject? = null
    private var eteinte = false

    private val principal = Handler(Looper.getMainLooper())
    private var actif = false
    @Volatile private var envoi = false
    @Volatile private var dernier = ""

    fun demarrer(c: Context) {
        val app = c.applicationContext
        principal.post {
            dernier = ""
            eteinte = false
            if (!actif) { actif = true; tour(app) }
        }
    }

    private fun tour(c: Context) {
        if (!Tele.diffuse) { actif = false; return }
        if (!envoi && !lecture) preparer(fenetres(c))?.let { (cle, fabriquer) ->
            envoi = true
            Thread {
                runCatching {
                    if (eteinte) {                                       // télé éteinte : on attend qu'elle regarde de nouveau
                        if (Tele.allumee(c)) { eteinte = false; dernier = "" }
                    } else {
                        val vue = fabriquer(c)
                        val nouvelle = cle + vue.toString().hashCode()
                        if (nouvelle != dernier) {                        // rien n'a changé : rien n'est renvoyé
                            eteinte = !Tele.envoyer(c, vue)
                            dernier = nouvelle
                        }
                    }
                }.onFailure { dernier = "" }
                envoi = false
            }.start()
        }
        principal.postDelayed({ tour(c) }, if (eteinte) 8000L else 1500L)
    }

    /** Choisit quoi montrer (sur le fil de l'écran) ; la lecture des données se fait ensuite à part. */
    internal fun preparer(fenetres: List<View>): Pair<String, (Context) -> JSONObject>? {
        val visibles = fenetres.filter { it.windowVisibility == View.VISIBLE && it.isShown && it.width > 0 && it.height > 0 }
        if (visibles.isEmpty()) return null                              // Pollen-i n'est pas à l'écran
        val devant = premierPlan
        val onglet = page
        return when {
            prive > 0 -> "prive" to { _ -> Fiches.vue("Pollen-i", listOf(JSONObject().put("titre", "🔒 Page privée").put("lignes", org.json.JSONArray().put("Elle ne s'affiche pas sur la télé.")))) }
            devant != null -> "devant" to { _ -> devant }
            onglet in Fiches.PAGES -> "$onglet|${Espaces.courant}" to { c -> kotlinx.coroutines.runBlocking { Fiches.pour(Espaces.base(c).acces(), onglet) } }
            else -> runCatching { photo(visibles) }.getOrNull()?.let { image -> "image" to { _: Context -> JSONObject().put("image", image) } }
        }
    }

    private fun fenetres(c: Context): List<View> =
        if (Build.VERSION.SDK_INT >= 29) WindowInspector.getGlobalWindowViews() else listOfNotNull(dernierEcran?.get())

    /** Android 8 et 9 : seule la fenêtre principale est connue. */
    var dernierEcran: java.lang.ref.WeakReference<View>? = null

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
