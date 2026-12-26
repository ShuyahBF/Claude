package com.ouoba.polleni

import android.content.Context
import java.io.ByteArrayInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.time.OffsetDateTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import org.json.JSONArray
import org.json.JSONObject
import javax.xml.parsers.DocumentBuilderFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import org.w3c.dom.Element

// ===== Actualités, comme sur auRor : catégories à pictogramme, médias avec drapeau, illustrations, nouveautés =====
// Le téléphone lit lui-même les flux (ou la page) de chaque média ; le serveur Pollen-i ajoute, pour les médias proposés,
// le résumé quotidien fait par l'IA. Sans lui, c'est le début de l'article qui s'affiche.

private const val ARTICLES_PAR_MEDIA = 6
const val MAX_MEDIAS = 40
const val MAX_CATEGORIES = 12
private const val TAILLE_MAX = 3_000_000

data class Categorie(val nom: String, val icone: String)

/** Catégories et médias proposés : les mêmes que sur auRor. */
private val PROPOSES = listOf(
    Triple("Presse locale", "📰", listOf("Burkina24" to "https://burkina24.com/feed/", "Lefaso.net" to "https://lefaso.net/spip.php?page=backend",
        "Sidwaya" to "https://www.sidwaya.info/feed/", "Wakat Séra" to "https://wakatsera.com/feed/")),
    Triple("Tech", "💻", listOf("Numerama" to "https://www.numerama.com/feed/", "Frandroid" to "https://www.frandroid.com/feed",
        "Le Monde Pixels" to "https://www.lemonde.fr/pixels/rss_full.xml", "Siècle Digital" to "https://siecledigital.fr/feed/",
        "Clubic" to "https://www.clubic.com/feed/news.rss", "Journal du Geek" to "https://www.journaldugeek.com/feed/")),
    Triple("Mode", "👗", listOf("Vogue France" to "https://www.vogue.fr/feed/rss", "Le Monde M Mode" to "https://www.lemonde.fr/m-mode/rss_full.xml",
        "Harper's Bazaar" to "https://www.harpersbazaar.com/rss/all.xml/", "Who What Wear" to "https://www.whowhatwear.com/rss")),
    Triple("Coaching personnel", "🧠", listOf("Psychologies" to "https://www.psychologies.com/rss/",
        "Le Monde Psychologie" to "https://www.lemonde.fr/psychologie/rss_full.xml", "Le Monde M perso" to "https://www.lemonde.fr/m-perso/rss_full.xml",
        "Tiny Buddha" to "https://tinybuddha.com/feed/", "Lifehack" to "https://www.lifehack.org/feed")),
)
val CATEGORIES_PROPOSEES = PROPOSES.map { Categorie(it.first, it.second) }
val MEDIAS_PROPOSES = PROPOSES.flatMap { (categorie, _, medias) -> medias.map { Source(nom = it.first, adresse = it.second, categorie = categorie) } }
/** Médias déjà proposés par les versions précédentes : jamais recréés si l'apprenant les a retirés. */
private val ANCIENS_PROPOSES = setOf("Lefaso.net", "Burkina24", "Sidwaya", "Wakat Séra", "Numerama", "Le Monde Pixels")
val ICONES = listOf("📰", "💻", "👗", "🧠", "⚽", "🎬", "🎵", "💼", "🌍", "🍽️", "🏥", "🚗", "📚", "🌱")

// ----- Pays et drapeaux -----
val PAYS = linkedMapOf("BF" to "Burkina Faso", "CI" to "Côte d'Ivoire", "SN" to "Sénégal", "ML" to "Mali", "NE" to "Niger", "TG" to "Togo",
    "BJ" to "Bénin", "GH" to "Ghana", "NG" to "Nigeria", "CM" to "Cameroun", "GA" to "Gabon", "CG" to "Congo", "CD" to "RD Congo",
    "GN" to "Guinée", "MA" to "Maroc", "DZ" to "Algérie", "TN" to "Tunisie", "EG" to "Égypte", "ZA" to "Afrique du Sud", "FR" to "France",
    "BE" to "Belgique", "CH" to "Suisse", "CA" to "Canada", "GB" to "Royaume-Uni", "US" to "États-Unis", "DE" to "Allemagne",
    "ES" to "Espagne", "IT" to "Italie")
private val PAYS_PAR_DOMAINE = mapOf("lesahel.org" to "NE", "burkina24.com" to "BF", "lefaso.net" to "BF", "sidwaya.info" to "BF",
    "wakatsera.com" to "BF", "numerama.com" to "FR", "frandroid.com" to "FR", "siecledigital.fr" to "FR", "clubic.com" to "FR",
    "journaldugeek.com" to "FR", "psychologies.com" to "FR", "harpersbazaar.com" to "US", "whowhatwear.com" to "US",
    "tinybuddha.com" to "US", "lifehack.org" to "US")

/** « BF » → 🇧🇫 ; vide si le code est absent ou inconnu. */
fun drapeau(code: String): String = code.uppercase().takeIf { it.matches(Regex("[A-Z]{2}")) }
    ?.map { String(Character.toChars(0x1F1E6 + (it - 'A'))) }?.joinToString("") ?: ""

/** Pays d'un média : celui choisi, sinon celui que l'adresse laisse deviner ; vide si inconnu. */
fun paysDe(source: Source): String {
    if (source.pays.uppercase() in PAYS) return source.pays.uppercase()
    val hote = runCatching { URL(source.adresse).host.lowercase().removePrefix("www.") }.getOrDefault("")
    PAYS_PAR_DOMAINE.entries.firstOrNull { hote == it.key || hote.endsWith("." + it.key) }?.let { return it.value }
    val fin = hote.substringAfterLast('.')
    return if (fin == "uk") "GB" else fin.uppercase().takeIf { it in PAYS } ?: ""
}

/** Accueil du site d'un média (quand on touche son nom). */
fun siteDe(adresse: String): String = runCatching { URL(adresse).let { "${it.protocol}://${it.host}" } }.getOrDefault(adresse)

// ----- Catégories réglées par l'apprenant (gardées dans les préférences) -----
private fun memoirePresse(contexte: Context) = contexte.getSharedPreferences("presse", Context.MODE_PRIVATE)

fun lireCategories(contexte: Context): List<Categorie> = runCatching {
    val t = JSONArray(memoirePresse(contexte).getString("categories", null)!!)
    (0 until t.length()).map { t.getJSONObject(it) }.map { Categorie(it.getString("nom"), it.getString("icone")) }
}.getOrDefault(CATEGORIES_PROPOSEES)

fun ecrireCategories(contexte: Context, categories: List<Categorie>) {
    val t = JSONArray()
    categories.forEach { t.put(JSONObject().put("nom", it.nom).put("icone", it.icone)) }
    memoirePresse(contexte).edit().putString("categories", t.toString()).apply()
}

// ----- Passage quotidien, dernière visite, nouveautés -----
fun heurePassage(contexte: Context): Int = memoirePresse(contexte).getInt("heure", 6)
fun reglerHeurePassage(contexte: Context, heure: Int) = memoirePresse(contexte).edit().putInt("heure", heure.coerceIn(0, 23)).apply()
fun dernierPassage(contexte: Context): Long = memoirePresse(contexte).getLong("maj", 0)
fun derniereVisite(contexte: Context): Long = memoirePresse(contexte).getLong("vu", 0)
fun noterVisite(contexte: Context) = memoirePresse(contexte).edit().putLong("vu", System.currentTimeMillis()).apply()

/** Vrai si l'heure choisie est passée aujourd'hui et que rien n'a été relu depuis. */
fun passageDu(dernier: Long, heure: Int, maintenant: ZonedDateTime = ZonedDateTime.now()): Boolean {
    val seuil = maintenant.toLocalDate().atTime(heure, 0).atZone(maintenant.zone)
    return !maintenant.isBefore(seuil) && dernier < seuil.toInstant().toEpochMilli()
}

/** Articles apparus depuis la dernière visite (aucun à la toute première). */
fun nouveautes(articles: List<Article>, sources: List<Source>, vu: Long): Int {
    if (vu == 0L) return 0
    val actifs = sources.filter { it.actif }.map { it.id }.toSet()
    return articles.count { it.sourceId in actifs && it.premierVu > vu }
}

data class ArticleLu(val titre: String, val lien: String, val resume: String, val publieLe: Long, val image: String = "")

/** Texte brut : balises et espaces en trop retirés. */
fun texteSimple(html: String, maxi: Int): String = html
    .replace(Regex("<[^>]*>"), " ")
    .replace("&nbsp;", " ").replace("&#8217;", "’").replace("&#8230;", "…").replace("&quot;", "\"").replace("&amp;", "&")
    .replace(Regex("\\s+"), " ").trim()
    .let { if (it.length > maxi) it.take(maxi).trimEnd() + "…" else it }

private fun dateEnMillis(texte: String): Long {
    val t = texte.trim()
    return runCatching { ZonedDateTime.parse(t, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() }
        .recoverCatching { OffsetDateTime.parse(t).toInstant().toEpochMilli() }
        .getOrDefault(0L)
}

/** Adresse d'une PHOTO ou d'un DESSIN (jamais d'une vidéo ni d'une animation). */
fun imageValide(adresse: String, type: String = "", nature: String = ""): Boolean {
    val u = adresse.trim()
    if (!u.startsWith("https://") || u.length > 600) return false
    if (type.startsWith("video/") || type.startsWith("audio/") || nature == "video" || nature == "audio") return false
    return listOf(".mp4", ".webm", ".mov", ".m4v", ".avi", ".mkv", ".m3u8", ".mpd", ".gif").none { u.substringBefore('?').lowercase().endsWith(it) }
}

/** Image de partage d'une page d'article (og:image ou twitter:image), ou vide. */
fun imageDePage(html: String): String = Regex("<meta[^>]+>", RegexOption.IGNORE_CASE).findAll(html).map { it.value }
    .filter { Regex("""(property|name)\s*=\s*["']?(og:image|twitter:image)""", RegexOption.IGNORE_CASE).containsMatchIn(it) }
    .mapNotNull { Regex("""content\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(it)?.groupValues?.get(1)?.replace("&amp;", "&") }
    .firstOrNull { imageValide(it) } ?: ""

/** Image jointe au flux (media:content, media:thumbnail, enclosure), sinon première image du texte. */
private fun imageDe(e: Element): String {
    for (balise in listOf("media:content", "media:thumbnail", "enclosure")) {
        val n = e.getElementsByTagName(balise)
        for (i in 0 until n.length) {
            val x = n.item(i) as Element
            if (imageValide(x.getAttribute("url"), x.getAttribute("type"), x.getAttribute("medium"))) return x.getAttribute("url").trim()
        }
    }
    for (balise in listOf("content:encoded", "description", "content", "summary")) {
        val texte = e.getElementsByTagName(balise).item(0)?.textContent ?: continue
        val trouve = Regex("""<img[^>]+src\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE).find(texte)?.groupValues?.get(1)
        if (trouve != null && imageValide(trouve)) return trouve
    }
    return ""
}

/** Titres d'articles d'une page d'accueil : liens du même site, hors menus, dont le texte ressemble à un titre. */
fun extraireLiens(html: String, base: String): List<ArticleLu> {
    val utile = html.replace(Regex("(?is)<(nav|header|footer|aside|script|style)\\b.*?</\\1>"), " ")
    fun hote(u: String) = runCatching { URL(u).host.lowercase().removePrefix("www.") }.getOrDefault("")
    return Regex("""(?is)<a\b[^>]*?href\s*=\s*["']([^"'#]+)[^"']*["'][^>]*>(.*?)</a>""").findAll(utile).mapNotNull { m ->
        val lien = runCatching { URL(URL(base), m.groupValues[1].trim()).toString() }.getOrNull() ?: return@mapNotNull null
        val titre = texteSimple(m.groupValues[2], 200)
        if (titre.length < 25 || !lien.startsWith("https://") || hote(lien) != hote(base) || URL(lien).path.trim('/').isEmpty()) null
        else ArticleLu(titre, lien, "", 0)
    }.distinctBy { it.lien }.take(ARTICLES_PAR_MEDIA).toList()
}

/** Lit un flux RSS ou Atom. Une erreur est levée si le contenu n'en est pas un. */
fun lireFlux(octets: ByteArray): List<ArticleLu> {
    // Un flux n'a pas besoin de définir des « entités » : on refuse, pour éviter les fichiers piégés
    require(!String(octets, Charsets.ISO_8859_1).contains("<!ENTITY", ignoreCase = true)) { "Flux refusé" }
    val debut = octets.indexOfFirst { it == '<'.code.toByte() }.coerceAtLeast(0)      // espaces parasites avant le XML
    val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(ByteArrayInputStream(octets, debut, octets.size - debut))
    val elements = listOf("item", "entry").flatMap { nom ->
        val n = document.getElementsByTagName(nom)
        (0 until n.length).map { n.item(it) as Element }
    }
    fun Element.premier(vararg noms: String): String = noms.firstNotNullOfOrNull { getElementsByTagName(it).item(0)?.textContent?.takeIf { t -> t.isNotBlank() } } ?: ""
    return elements.mapNotNull { e ->
        val liens = e.getElementsByTagName("link")
        val lien = (0 until liens.length).map { liens.item(it) as Element }
            .firstNotNullOfOrNull { l ->
                if (l.getAttribute("rel").let { r -> r.isNotEmpty() && r != "alternate" }) null
                else l.getAttribute("href").ifBlank { l.textContent }.trim().takeIf { it.startsWith("https://") || it.startsWith("http://") }
            }
        val titre = texteSimple(e.premier("title"), 200)
        if (lien == null || titre.isEmpty()) null
        else ArticleLu(titre, lien, texteSimple(e.premier("description", "summary", "content:encoded", "content"), 280),
            dateEnMillis(e.premier("pubDate", "published", "updated", "dc:date")), imageDe(e))
    }.take(ARTICLES_PAR_MEDIA)
}

/** Télécharge un flux (connexion sécurisée seulement, taille limitée). */
fun telecharger(adresse: String): ByteArray {
    require(adresse.startsWith("https://")) { "Adresse https:// obligatoire" }
    val c = URL(adresse).openConnection() as HttpURLConnection
    c.connectTimeout = 15_000
    c.readTimeout = 15_000
    c.setRequestProperty("User-Agent", "Mozilla/5.0 (compatible; Pollen-i/1.6)")
    try {
        require(c.responseCode == 200) { "Réponse ${c.responseCode}" }
        val sortie = java.io.ByteArrayOutputStream()
        c.inputStream.use { entree ->
            val tampon = ByteArray(8192)
            while (true) {
                val n = entree.read(tampon)
                if (n < 0) break
                sortie.write(tampon, 0, n)
                require(sortie.size() <= TAILLE_MAX) { "Flux trop gros" }
            }
        }
        return sortie.toByteArray()
    } finally {
        c.disconnect()
    }
}

/** Sème les médias proposés ; à la mise à jour, seuls les NOUVEAUX sont ajoutés (les retraits sont respectés). */
suspend fun semerMedias(contexte: Context) {
    val memoire = memoirePresse(contexte)
    if (memoire.getBoolean("semee2", false)) return
    val acces = Base.ouvrir(contexte).acces()
    val presents = acces.lireSources().map { it.adresse }.toSet()
    val dejaSemee = memoire.getBoolean("semee", false)
    MEDIAS_PROPOSES.filter { it.adresse !in presents && !(dejaSemee && it.nom in ANCIENS_PROPOSES) }.forEach { acces.enregistrer(it) }
    memoire.edit().putBoolean("semee", true).putBoolean("semee2", true).apply()
}

/** Un média : flux RSS / Atom, sinon page web (titres, puis début et image de chaque article). */
private suspend fun lireMedia(adresse: String): List<ArticleLu> = coroutineScope {
    val octets = telecharger(adresse)
    val debut = String(octets, 0, minOf(octets.size, 800), Charsets.ISO_8859_1).lowercase()
    if (listOf("<rss", "<feed", "<rdf:rdf", "<?xml").any { it in debut }) lireFlux(octets)
    else extraireLiens(String(octets), adresse).map { a ->
        async(Dispatchers.IO) {
            val page = runCatching { String(telecharger(a.lien)) }.getOrDefault("")
            val texte = Regex("(?is)<p\\b[^>]*>(.*?)</p>").findAll(page).map { texteSimple(it.groupValues[1], 2000) }.filter { it.length >= 40 }.joinToString(" ")
            a.copy(resume = texteSimple(texte, 280), image = imageDePage(page))
        }
    }.awaitAll()
}

private data class Resume(val resume: String, val ia: Boolean, val traduit: Boolean, val image: String)

/** Résumés du jour faits par le serveur Pollen-i (vide s'il est injoignable). */
private fun resumesDuServeur(): Map<String, Resume> = runCatching {
    val t = JSONObject(String(telecharger(BuildConfig.API_SUIVI + "/api/presse"))).getJSONArray("articles")
    (0 until t.length()).map { t.getJSONObject(it) }.associate {
        it.getString("lien") to Resume(it.optString("resume"), it.optBoolean("ia"), it.optBoolean("traduit"), it.optString("image"))
    }
}.getOrDefault(emptyMap())

/** Relit tous les médias actifs EN PARALLÈLE ; rend le nombre d'articles et les noms des médias injoignables. */
suspend fun actualiser(contexte: Context): Pair<Int, List<String>> = coroutineScope {
    val acces = Base.ouvrir(contexte).acces()
    val serveur = async(Dispatchers.IO) { resumesDuServeur() }
    val resultats = acces.lireSources().filter { it.actif }.map { s ->
        async(Dispatchers.IO) { s to runCatching { lireMedia(s.adresse) } }
    }.awaitAll()
    val resumes = serveur.await()
    val avant = acces.lireArticles().associateBy { it.lien }
    val maintenant = System.currentTimeMillis()
    var total = 0
    resultats.forEach { (source, lu) ->
        val articles = lu.getOrNull().orEmpty()
        if (articles.isEmpty()) {
            // Un média injoignable garde ses anciens articles : lisibles hors connexion
            acces.enregistrer(source.copy(erreur = if (lu.isFailure) "Média injoignable" else "Aucun article trouvé"))
        } else {
            acces.remplacerArticles(source.id, articles.map { a ->
                val ancien = avant[a.lien]
                val r = resumes[a.lien]?.takeIf { it.resume.isNotBlank() }
                // Un résumé de l'IA déjà reçu reste, même si le serveur est injoignable cette fois
                val garde = if (r == null && ancien?.ia == true) ancien else null
                Article(a.lien, source.id, a.titre, r?.resume ?: garde?.resume ?: a.resume, a.publieLe,
                    image = a.image.ifBlank { r?.image?.takeIf { imageValide(it) } ?: ancien?.image.orEmpty() },
                    premierVu = ancien?.premierVu ?: maintenant, ia = r?.ia ?: (garde != null), traduit = r?.traduit ?: (garde?.traduit == true))
            })
            acces.enregistrer(source.copy(erreur = "", majLe = maintenant))
            total += articles.size
        }
    }
    if (total > 0) memoirePresse(contexte).edit().putLong("maj", maintenant).apply()
    total to resultats.filter { it.second.getOrNull().isNullOrEmpty() }.map { it.first.nom }
}
