package com.ouoba.polleni

import java.net.URLEncoder
import org.json.JSONObject

// ===== Météo : service libre Open-Meteo (aucune clé, aucune donnée personnelle envoyée, seulement le nom de la ville) =====

data class Jour(val date: String, val temps: String, val min: Int, val max: Int, val pluie: Int)
data class Bulletin(val maintenant: Int, val temps: String, val humidite: Int, val vent: Int, val jours: List<Jour>)

/** Les codes météo internationaux, en clair. */
fun tempsEnClair(code: Int): String = when (code) {
    0 -> "☀️ Ciel dégagé"
    1, 2 -> "🌤️ Peu nuageux"
    3 -> "☁️ Couvert"
    45, 48 -> "🌫️ Brouillard"
    in 51..57 -> "🌦️ Bruine"
    in 61..67, in 80..82 -> "🌧️ Pluie"
    in 71..77, 85, 86 -> "❄️ Neige"
    in 95..99 -> "⛈️ Orage"
    else -> "🌡️ Temps variable"
}

fun lireBulletin(json: String): Bulletin {
    val r = JSONObject(json)
    val c = r.getJSONObject("current")
    val d = r.getJSONObject("daily")
    val jours = (0 until d.getJSONArray("time").length()).map { i ->
        Jour(d.getJSONArray("time").getString(i), tempsEnClair(d.getJSONArray("weather_code").getInt(i)),
            d.getJSONArray("temperature_2m_min").getDouble(i).toInt(), d.getJSONArray("temperature_2m_max").getDouble(i).toInt(),
            d.getJSONArray("precipitation_probability_max").optInt(i))
    }
    return Bulletin(c.getDouble("temperature_2m").toInt(), tempsEnClair(c.getInt("weather_code")),
        c.getInt("relative_humidity_2m"), c.getDouble("wind_speed_10m").toInt(), jours)
}

/** Cherche la ville puis son bulletin ; rend le nom trouvé et la réponse à garder. */
fun chercherMeteo(ville: String): Pair<String, String> {
    val trouve = JSONObject(String(telecharger(
        "https://geocoding-api.open-meteo.com/v1/search?count=1&language=fr&name=" + URLEncoder.encode(ville, "UTF-8"))))
        .optJSONArray("results")?.optJSONObject(0) ?: error("Ville introuvable")
    val reponse = String(telecharger(
        "https://api.open-meteo.com/v1/forecast?latitude=${trouve.getDouble("latitude")}&longitude=${trouve.getDouble("longitude")}" +
            "&current=temperature_2m,relative_humidity_2m,wind_speed_10m,weather_code" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max&timezone=auto"))
    lireBulletin(reponse)                                   // vérifie que la réponse est lisible avant de la garder
    return trouve.getString("name") to reponse
}
