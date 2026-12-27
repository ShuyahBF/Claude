package com.ouoba.polleni

import com.ouoba.polleni.lireVersionPubliee
import com.ouoba.polleni.ui.versionPlusRecente
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// ===== Le bandeau n'apparaît que pour une version plus récente =====
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MiseAJourTest {
    @Test fun seulementSiPlusRecente() {
        val json = """{"app":{"version_courante":{"version_code":12,"version_nom":"1.11.0"}}}"""
        assertEquals("1.11.0", versionPlusRecente(json, 11))
        assertEquals("", versionPlusRecente(json, 12))
        assertEquals("", versionPlusRecente("", 1))
    }

    // La fiche publiée donne le numéro, l'identifiant à télécharger et l'empreinte à vérifier
    @Test
    fun la_version_a_telecharger_est_lue_en_entier() {
        val fiche = """{"app":{"version_courante":{"id":"abc","version_code":16,"version_nom":"1.14.0","sha256":"AB12"}}}"""
        val v = lireVersionPubliee(fiche, 15)!!
        assertEquals("abc", v.id)
        assertEquals("ab12", v.sha256)
        assertEquals(null, lireVersionPubliee(fiche, 16))
        assertEquals(null, lireVersionPubliee("", 1))
    }

    @Test fun laRaisonDUnEchecDitCeQuAndroidARepondu() {
        val message = raisonEchec(3, "INSTALL_FAILED_ABORTED")
        assertEquals(true, message.contains("interrompue") && message.contains("code 3") && message.contains("INSTALL_FAILED_ABORTED"))
        assertEquals(true, raisonEchec(2, null).endsWith("(code 2)"))
    }
}
