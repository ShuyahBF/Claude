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
import java.util.Locale
import java.util.Date
import java.time.LocalDate
import java.text.SimpleDateFormat
import org.json.JSONArray
import org.json.JSONObject

// ===== « Ma Télé » : de quoi réviser sur grand écran =====
// Le téléphone dépose le planning, les cours et leurs photos, les évaluations et les échéances ;
// la télé les parcourt ensuite toute seule. Le journal intime, le portefeuille, l'identité et le compte n'y vont jamais.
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

    /** La télé a activé « Suivre mon téléphone » : elle va sur la même page, avec son propre affichage. */
    var suit by mutableStateOf(false)
        private set

    // Où se trouve l'utilisateur. La télé est le MIROIR du téléphone : chaque écran décrit ici ce qu'il montre
    // (écran, colonne triée, filtre), en texte JSON ; « defile » est sa hauteur de défilement (0 en haut, 1000 en bas).
    // La page lue ou la question ouverte par-dessus passent devant. Vide = rien à montrer.
    var onglet by mutableStateOf("")
    var page by mutableStateOf("")
    var defile by mutableStateOf(0)
    var lecture by mutableStateOf("")
    var question by mutableStateOf("")
    private val MONTRES = setOf("PLANNING", "MATIERES", "COURS", "EVAL", "ECHEANCES", "MEDICAMENTS")

    /** L'écran à reproduire sur la télé ; null = page privée ou sans équivalent, la télé reste où elle est. */
    fun ou(): JSONObject? {
        val dessus = question.ifEmpty { lecture }
        if (dessus.isNotEmpty()) return JSONObject(dessus).also { o ->
            // La page lue garde la matière et le filtre de chapitre de la liste d'où elle vient (même « 2 / 5 » sur la télé)
            val liste = if (page.isEmpty()) null else JSONObject(page)
            if (o.optString("ecran") == "lecture" && liste?.optString("ecran") == "pages")
                o.put("matiere", liste.optLong("matiere")).put("chapitre", liste.optString("chapitre"))
        }
        return when {
            onglet == "PLUS" -> JSONObject().put("ecran", "accueil")
            onglet in MONTRES && page.isNotEmpty() -> JSONObject(page).put("defile", defile)
            else -> null
        }
    }

    private val CRAYONS = intArrayOf(0xFFD32F2F.toInt(), 0xFF1565C0.toInt(), 0xFF2E7D32.toInt(), 0xFF111111.toInt())

    private fun memoire(c: Context) = c.getSharedPreferences("tele", Context.MODE_PRIVATE)
    private fun retenir(c: Context, id: String, son: String) {
        memoire(c).edit().putString("id", id).putString("code", son).apply()
        if (id != reliee) suit = false
        reliee = id; code = son
        dernier = ""
    }

    /** Relit la télé du téléphone ; à défaut (nouveau téléphone), celle gardée dans le compte. */
    fun charger(c: Context) {
        actif = memoire(c).getBoolean("actif", true)
        reliee = memoire(c).getString("id", "")!!
        code = memoire(c).getString("code", "")!!
        if (reliee.isEmpty()) {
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
        if (!oui) suit = false                   // le téléphone coupé n'est plus suivi, même si la télé le demande
        dernier = ""
    }

    /** Retire la télé du compte et du téléphone. */
    fun oublier(c: Context) {
        val id = reliee
        if (id.isNotEmpty()) transport(c, "DELETE", "/api/tv/$id", null)
        retenir(c, "", "")
    }

    /** Demande à la télé si elle veut suivre le téléphone ; rend vrai si elle est allumée. */
    fun regarder(c: Context): Boolean {
        if (!diffuse) { suit = false; return false }
        val r = transport(c, "GET", "/api/tv/mienne", null)
        suit = r.optBoolean("suivre") && r.optBoolean("allumee")
        return r.optBoolean("allumee")
    }

    /** « Arrêter » sur le téléphone : la bascule de la télé se remet à zéro. */
    fun arreterSuivi(c: Context) {
        val id = reliee
        suit = false
        if (id.isNotEmpty()) transport(c, "PUT", "/api/tv/$id/suivre", JSONObject().put("suivre", false))
    }

    /** Dit à la télé sur quelle page aller. */
    fun envoyerOu(c: Context, ou: JSONObject) {
        val id = reliee
        if (id.isEmpty() || !actif || !suit) return
        try {
            val r = transport(c, "PUT", "/api/tv/$id/ou", ou)
            if (!r.optBoolean("suivre", true)) suit = false
        } catch (e: IllegalStateException) {
            if (e.message?.contains("reliée") == true) retenir(c, "", "")
            throw e
        }
    }

    private var dernier = ""                 // empreinte du dernier dépôt : rien n'est renvoyé si rien n'a changé
    private const val PAGES_MAX = 150

    private fun empreinte(texte: String) = Integer.toHexString(texte.hashCode())

    /** Ce que la télé reçoit, et la façon de fabriquer chaque photo dont elle a besoin. */
    internal suspend fun dossier(c: Context, base: Acces): Pair<JSONObject, Map<String, () -> String>> {
        val photos = LinkedHashMap<String, () -> String>()
        fun photo(prefixe: String, nom: String, traits: List<Trait> = emptyList()): String {
            val fichier = File(dossierCours(c), nom)
            if (nom.isBlank() || !fichier.isFile || photos.size >= PAGES_MAX) return ""
            val cle = prefixe + "-" + empreinte(nom + fichier.length() + traits)
            photos[cle] = { image(fichier, traits) }
            return cle
        }
        fun <T> liste(elements: List<T>, faire: (T) -> JSONObject) = JSONArray(elements.map(faire))
        base.rangerQuestions()
        val reponses = base.lireReponses().groupBy { it.questionId }
        val semaine = semaineDe()
        val o = JSONObject()
        // Le parent travaille dans l'espace de son enfant : la télé affiche le nom de l'apprenant suivi
        o.put("eleve", if (Espaces.enfant()) Espaces.nom(c).take(60) else "")
        o.put("matieres", liste(base.lireMatieres()) { JSONObject().put("id", it.id).put("nom", it.nom).put("coef", it.coefficient) })
        o.put("planning", liste(base.lireSeances()) { s ->
            val statut = if (s.statutSemaine != semaine) "" else when (s.statut) { Statut.FAITE -> "faite"; Statut.MANQUEE -> "manquee"; else -> "" }
            JSONObject().put("jour", s.jour).put("debut", s.debut).put("fin", s.fin).put("matiere", s.matiereId).put("statut", statut)
        })
        o.put("cours", liste(base.lireCours().sortedWith(compareBy({ it.matiereId }, { it.ajouteLe })).takeLast(PAGES_MAX)) { p ->
            val marques = Marques.lire(p.marques)
            JSONObject().put("id", p.id).put("matiere", p.matiereId).put("chapitre", p.chapitre).put("note", p.note).put("texte", p.texte.take(8000))
                .put("image", photo("p${p.id}", p.fichier, marques.traits))
                .put("surlignes", JSONArray(marques.surlignes.take(100).map { JSONArray().put(it.debut).put(it.fin).put(it.couleur).put(it.note) }))
        })
        val series = base.lireQuestions().groupBy { it.epreuveId }.values.sortedByDescending { serie -> serie.minOf { it.creeLe } }.take(30)
        o.put("evaluations", liste(series) { serie ->
            val quand = serie.minOf { it.creeLe }
            JSONObject().put("id", serie.first().epreuveId).put("matiere", serie.first().matiereId).put("date", jourMois(quand))
                .put("quand", SimpleDateFormat("dd/MM HH:mm", Locale.FRANCE).format(Date(quand)))
                .put("questions", liste(serie.sortedBy { it.id }) { q ->
                    val essais = reponses[q.id].orEmpty()
                    val x = JSONObject().put("id", q.id).put("q", q.question).put("schema", photo("q${q.id}", q.schema)).put("theme", q.theme).put("essais", essais.size)
                    // La correction ne part qu'après la réponse : la télé ne doit pas souffler
                    val r = essais.maxByOrNull { it.quand }
                    if (r == null) x.put("note", JSONObject.NULL)
                    else x.put("note", r.note).put("reponse", r.texte).put("commentaire", r.commentaire).put("corrige", r.corrige)
                        .put("exactitude", r.exactitude).put("qualite", r.qualite).put("duree", Evaluation.duree(r.delaiSec))
                })
        })
        // Progression : chaque réponse évaluée (les 300 dernières), sans le texte de la réponse
        val questions = base.lireQuestions().associateBy { it.id }
        o.put("reponses", liste(reponses.values.flatten().sortedBy { it.quand }.takeLast(300).filter { it.questionId in questions }) { r ->
            val q = questions.getValue(r.questionId)
            JSONObject().put("id", r.id).put("question", r.questionId).put("matiere", q.matiereId).put("theme", q.theme).put("ms", r.quand)
                .put("quand", SimpleDateFormat("dd/MM HH:mm", Locale.FRANCE).format(Date(r.quand)))
                .put("note", r.note).put("exactitude", r.exactitude).put("qualite", r.qualite).put("delai", r.delaiSec).put("vocal", r.vocal)
        })
        // Échéances : celles qui restent d'abord, puis les terminées les plus récentes (60 en tout), comme les deux listes du téléphone
        val aujourdhui = LocalDate.now()
        val echeances = base.lireEcheances().sortedBy { it.jour }
        o.put("echeances", liste((echeances.filter { !it.terminee } + echeances.filter { it.terminee }.reversed()).take(60).sortedBy { it.jour }) {
            val d = LocalDate.ofEpochDay(it.jour)
            JSONObject().put("titre", it.titre).put("categorie", it.categorie).put("date", "%02d/%02d".format(d.dayOfMonth, d.monthValue))
                .put("jour", it.jour).put("date_fr", dateFr(it.jour)).put("montant", it.montant).put("terminee", it.terminee)
                .put("delai", if (it.terminee) "" else delaiEnClair(d, aujourdhui)).put("retard", !it.terminee && d.isBefore(aujourdhui))
        })
        val medicaments = base.lireMedicaments()
        o.put("medicaments", liste(medicaments) {
            JSONObject().put("nom", it.nom).put("dose", it.dose).put("heures", it.heures)
                .put("periode", "du ${dateFr(it.debut)}" + if (it.fin == 0L) "" else " au ${dateFr(it.fin)}")
        })
        // Les prises d'aujourd'hui, cochées ou non
        val jour = aujourdhui.toEpochDay()
        val faites = base.lirePrises(jour).mapTo(HashSet()) { it.medicamentId to it.heure }
        o.put("prises", liste(medicaments.filter { it.debut <= jour && (it.fin == 0L || jour <= it.fin) }
            .flatMap { m -> m.heures.split(',').map { h -> h to m } }.sortedBy { it.first }) { (h, m) ->
            JSONObject().put("heure", h).put("nom", m.nom).put("dose", m.dose).put("faite", (m.id to h) in faites)
        })
        return o to photos
    }

    private fun jourMois(ms: Long) = SimpleDateFormat("dd/MM", Locale.FRANCE).format(Date(ms))

    /** Dépose ce qui a changé, puis les photos que la télé n'a pas encore. Rend vrai si quelque chose est parti. */
    suspend fun synchroniser(c: Context, base: Acces = Espaces.base(c).acces()): Boolean {
        val id = reliee
        if (id.isEmpty() || !actif) return false
        val (contenu, photos) = dossier(c, base)
        val marque = id + empreinte(contenu.toString())
        if (marque == dernier) return false
        try {
            val r = transport(c, "PUT", "/api/tv/$id/dossier", JSONObject().put("dossier", contenu).put("images", JSONArray(photos.keys.toList())))
            val manquantes = r.optJSONArray("manquantes") ?: JSONArray()
            for (i in 0 until manquantes.length()) {
                val cle = manquantes.getString(i)
                val image = photos[cle]?.invoke().orEmpty()
                if (image.isNotEmpty()) transport(c, "PUT", "/api/tv/$id/image/$cle", JSONObject().put("image", image))
            }
        } catch (e: IllegalStateException) {
            if (e.message?.contains("reliée") == true) retenir(c, "", "")
            throw e
        }
        dernier = marque
        return true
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
