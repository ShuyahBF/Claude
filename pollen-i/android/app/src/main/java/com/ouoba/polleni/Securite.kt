package com.ouoba.polleni

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

// ===== Protection du mot de passe / PIN : on ne garde qu'une empreinte salée (PBKDF2), jamais le mot de passe =====
object Securite {
    const val LONGUEUR_MIN = 4

    /** Sel aléatoire : deux mots de passe identiques donnent des empreintes différentes. */
    fun nouveauSel(): String = Base64.getEncoder().encodeToString(ByteArray(16).also { SecureRandom().nextBytes(it) })

    fun empreinte(motDePasse: String, sel: String): String {
        val spec = PBEKeySpec(motDePasse.toCharArray(), Base64.getDecoder().decode(sel), 120_000, 256)
        val octets = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return Base64.getEncoder().encodeToString(octets)
    }

    fun verifier(motDePasse: String, p: Profil): Boolean =
        MessageDigest.isEqual(empreinte(motDePasse, p.sel).toByteArray(), p.empreinte.toByteArray())
}
