package com.ouoba.polleni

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
}
