package com.ouoba.polleni

import android.content.Context
import java.io.ByteArrayInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.time.OffsetDateTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import javax.xml.parsers.DocumentBuilderFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import org.w3c.dom.Element

// ===== Suivi des actualités : le téléphone lit directement les flux RSS / Atom des médias =====

private const val ARTICLES_PAR_MEDIA = 8
private const val TAILLE_MAX = 3_000_000

/** Médias proposés au départ (les mêmes flux que sur auRor) : nom, adresse, catégorie. */
val MEDIAS_PROPOSES = listOf(
    Source(nom = "Lefaso.net", adresse = "https://lefaso.net/spip.php?page=backend", categorie = "Presse locale"),
    Source(nom = "Burkina24", adresse = "https://burkina24.com/feed/", categorie = "Presse locale"),
    Source(nom = "Sidwaya", adresse = "https://www.sidwaya.info/feed/", categorie = "Presse locale"),
    Source(nom = "Wakat Séra", adresse = "https://wakatsera.com/feed/", categorie = "Presse locale"),
    Source(nom = "Numerama", adresse = "https://www.numerama.com/feed/", categorie = "Tech"),
    Source(nom = "Le Monde Pixels", adresse = "https://www.lemonde.fr/pixels/rss_full.xml", categorie = "Tech"),
)

data class ArticleLu(val titre: String, val lien: String, val resume: String, val publieLe: Long)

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
            dateEnMillis(e.premier("pubDate", "published", "updated", "dc:date")))
    }.take(ARTICLES_PAR_MEDIA)
}

/** Télécharge un flux (connexion sécurisée seulement, taille limitée). */
fun telecharger(adresse: String): ByteArray {
    require(adresse.startsWith("https://")) { "Adresse https:// obligatoire" }
    val c = URL(adresse).openConnection() as HttpURLConnection
    c.connectTimeout = 15_000
    c.readTimeout = 15_000
    c.setRequestProperty("User-Agent", "Mozilla/5.0 (compatible; Pollen-i/1.2)")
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

/** Sème les médias proposés, une seule fois (l'apprenant peut ensuite les retirer). */
suspend fun semerMedias(contexte: Context) {
    val memoire = contexte.getSharedPreferences("presse", Context.MODE_PRIVATE)
    if (memoire.getBoolean("semee", false)) return
    val acces = Base.ouvrir(contexte).acces()
    MEDIAS_PROPOSES.forEach { acces.enregistrer(it) }
    memoire.edit().putBoolean("semee", true).apply()
}

/** Relit tous les médias actifs EN PARALLÈLE ; rend le nombre d'articles et les noms des médias injoignables. */
suspend fun actualiser(contexte: Context): Pair<Int, List<String>> = coroutineScope {
    val acces = Base.ouvrir(contexte).acces()
    val resultats = acces.lireSources().filter { it.actif }.map { s ->
        async(Dispatchers.IO) { s to runCatching { lireFlux(telecharger(s.adresse)) }.getOrNull() }
    }.awaitAll()
    var total = 0
    resultats.forEach { (source, articles) ->
        // Un média injoignable garde ses anciens articles : lisibles hors connexion
        if (!articles.isNullOrEmpty()) {
            acces.remplacerArticles(source.id, articles.map { Article(it.lien, source.id, it.titre, it.resume, it.publieLe) })
            total += articles.size
        }
    }
    total to resultats.filter { it.second.isNullOrEmpty() }.map { it.first.nom }
}
