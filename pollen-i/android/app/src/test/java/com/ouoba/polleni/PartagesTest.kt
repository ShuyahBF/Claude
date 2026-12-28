package com.ouoba.polleni

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// ===== Un même contact ne compte qu'une fois, quelle que soit l'écriture de son numéro =====
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [34])
class PartagesTest {
    @Test fun unContactNeCompteQuUneFois() {
        val c = ApplicationProvider.getApplicationContext<Context>()
        assertTrue(Partages.noter(c, "70 12 34 56"))
        assertFalse(Partages.noter(c, "+226 70123456"))
        assertFalse(Partages.noter(c, "0022670123456"))
        assertTrue(Partages.noter(c, "76 00 00 00"))
        assertFalse(Partages.noter(c, "123"))
        assertEquals(2, Partages.nombre(c))
    }
}
