package com.ouoba.polleni

import android.content.Context
import java.security.MessageDigest

// ===== Partages du lien de l'application : on compte les CONTACTS différents, pas les envois =====
// Seule une empreinte de chaque numéro est gardée sur le téléphone : ni le numéro ni le nom, et rien ne part au serveur.
object Partages {
    const val LIEN = "https://shuyahstore.store/app/com.ouoba.polleni"

    private fun memoire(c: Context) = c.getSharedPreferences("partages", Context.MODE_PRIVATE)
    private fun connus(c: Context): Set<String> = memoire(c).getStringSet("contacts", emptySet()) ?: emptySet()

    /** Numéro réduit à sa forme internationale : « 70 12 34 56 », « +226 70123456 » et « 00226… » sont le même contact. */
    fun normaliser(numero: String): String? {
        var n = numero.filter { it.isDigit() }.removePrefix("00")
        if (n.length == 8) n = "226$n"                        // numéro local du Burkina Faso
        return n.takeIf { it.length in 10..15 }
    }

    /** Retient ce contact ; vrai s'il n'avait encore jamais reçu le lien. */
    fun noter(c: Context, numero: String): Boolean {
        val n = normaliser(numero) ?: return false
        val empreinte = MessageDigest.getInstance("SHA-256").digest(n.toByteArray()).joinToString("") { "%02x".format(it) }
        val anciens = connus(c)
        if (empreinte in anciens) return false
        memoire(c).edit().putStringSet("contacts", anciens + empreinte).apply()
        return true
    }

    /** Nombre de contacts différents à qui le lien a été envoyé. */
    fun nombre(c: Context): Int = connus(c).size

    fun message(code: String = "") =
        if (code.isBlank()) "Je révise avec Pollen-i. Installe-le depuis ShuyahStore : $LIEN"
        else "${Abonnement.texteInvitation(code)} $LIEN"
}
