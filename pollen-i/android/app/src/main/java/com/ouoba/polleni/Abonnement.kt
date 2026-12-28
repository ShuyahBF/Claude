package com.ouoba.polleni

import android.content.Context
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import org.json.JSONObject

// ===== Abonnement et parrainage : tout est tenu par le serveur (prix, points, paiement) ; rien n'est décidé sur le téléphone =====

data class Formule(val id: String, val nom: String, val prix: Int, val jours: Int, val fonctions: List<String> = emptyList())
data class Souscription(val nom: String, val expireLe: String, val joursRestants: Int, val actif: Boolean)
data class Points(val requis: Int, val points: Int, val valeur: Int, val enCours: Int, val solde: Int, val gagnes: Int, val joursGagnes: Int)
data class Offre(val formules: List<Formule>, val souscriptions: List<Souscription>, val code: String, val aUnParrain: Boolean, val points: Points?)

data class Virement(val reference: String, val montant: String, val adresse: String, val beneficiaire: String, val consigne: String, val qr: String)

object Abonnement {
    /** Remplaçable dans les tests. */
    internal var transport: (Context, String, String, JSONObject?) -> JSONObject = CompteEnLigne::serveur

    private fun memoire(c: Context) = c.getSharedPreferences("abonnement", Context.MODE_PRIVATE)
    fun paiementEnAttente(c: Context): String = memoire(c).getString("paiement", "") ?: ""
    private fun retenirPaiement(c: Context, numero: String) = memoire(c).edit().putString("paiement", numero).apply()

    fun lire(o: JSONObject): Offre {
        fun <T> liste(nom: String, faire: (JSONObject) -> T): List<T> {
            val t = o.optJSONArray(nom) ?: return emptyList()
            return (0 until t.length()).map { faire(t.getJSONObject(it)) }
        }
        val p = o.optJSONObject("points")
        return Offre(
            liste("formules") { Formule(it.getString("id"), it.getString("nom"), it.getInt("prix"), it.getInt("duree_jours"),
                it.optJSONArray("fonctions")?.let { f -> (0 until f.length()).map { i -> f.getString(i) } } ?: emptyList()) },
            liste("abonnements") { Souscription(it.optString("nom"), it.optString("expire_le"), it.optInt("jours_restants"), it.optBoolean("actif")) },
            o.optString("code_parrainage"), o.optBoolean("a_un_parrain"),
            p?.let { Points(it.getInt("requis"), it.getInt("points"), it.getInt("valeur"), it.optInt("filleuls_en_cours"), it.optInt("solde"), it.optInt("gagnes"), it.optInt("jours_gagnes")) },
        )
    }

    fun charger(c: Context): Offre = lire(transport(c, "GET", "/api/abonnement", null))

    /** Ouvre un paiement : rend l'adresse de la page PawaPay et retient son numéro pour le vérifier au retour. */
    fun acheter(c: Context, formuleId: String): String {
        val r = transport(c, "POST", "/api/abonnement/acheter", JSONObject().put("formule_id", formuleId))
        retenirPaiement(c, r.getString("deposit_id"))
        return r.getString("redirect_url")
    }

    /** « paye », « echec », « attente » ou "" s'il n'y a rien à vérifier. */
    fun verifierPaiement(c: Context): String {
        val numero = paiementEnAttente(c)
        if (numero.isEmpty()) return ""
        val statut = transport(c, "POST", "/api/abonnement/verifier", JSONObject().put("deposit_id", numero)).optString("statut")
        if (statut == "paye" || statut == "echec") retenirPaiement(c, "")
        return statut
    }

    /** Demande de virement PI-SPI : QR de la banque, montant et référence à indiquer. */
    fun virement(c: Context, formuleId: String): Virement {
        val r = transport(c, "POST", "/api/abonnement/pispi/demander", JSONObject().put("formule_id", formuleId))
        val b = r.getJSONObject("bloc")
        retenirPaiement(c, r.getString("reference"))
        return Virement(r.getString("reference"), b.optString("montant_texte"), b.optString("adresse_paiement"),
            listOf(b.optString("titulaire"), b.optString("banque")).filter { it.isNotBlank() }.joinToString(" — "),
            b.optString("consigne"), b.optString("qr_data_url").substringAfter("base64,", ""))
    }

    fun declarerVirement(c: Context, reference: String, referenceBancaire: String): String =
        transport(c, "POST", "/api/abonnement/pispi/declarer", JSONObject().put("reference", reference).put("reference_bancaire", referenceBancaire.trim())).optString("statut")

    fun parrain(c: Context, code: String): String =
        transport(c, "POST", "/api/abonnement/parrainage", JSONObject().put("code", code.trim().uppercase())).optString("message")

    fun francs(n: Int) = "%,d".format(n).replace(',', ' ').replace('\u00A0', ' ').replace('\u202F', ' ') + " F"

    fun dateFin(iso: String): String = runCatching { OffsetDateTime.parse(iso).format(DateTimeFormatter.ofPattern("dd/MM/yyyy")) }.getOrDefault("")

    fun texteInvitation(code: String) =
        "Je révise avec Pollen-i. Installe-le depuis ShuyahStore (https://shuyahstore.store) et saisis mon code de parrainage $code avant ton premier abonnement."
}
