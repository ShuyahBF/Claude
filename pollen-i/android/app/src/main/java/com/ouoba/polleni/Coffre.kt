package com.ouoba.polleni

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

// ===== Le journal intime est chiffré avec une clé gardée par le téléphone (elle n'en sort jamais) =====
object Coffre {
    private const val NOM = "pollen_journal"

    private fun cle(): SecretKey {
        val coffre = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (coffre.getKey(NOM, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(NOM, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
            generateKey()
        }
    }

    fun chiffrer(texte: String): String {
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, cle()) }
        return Base64.encodeToString(c.iv + c.doFinal(texte.toByteArray()), Base64.NO_WRAP)
    }

    /** null si la page est illisible (par exemple, données recopiées d'un autre téléphone). */
    fun dechiffrer(texte: String): String? = runCatching {
        val octets = Base64.decode(texte, Base64.NO_WRAP)
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, cle(), GCMParameterSpec(128, octets, 0, 12)) }
        String(c.doFinal(octets, 12, octets.size - 12))
    }.getOrNull()
}
