package com.ouoba.polleni

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// ===== La porte ne se ferme que si le serveur applique les règles ; un message au parent porte l'identité =====
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [34])
class IdentiteTest {
    @Test fun porteEtMessage() {
        val c = ApplicationProvider.getApplicationContext<Context>()
        assertTrue(Identite.admis(c))
        val avant = Identite.transport
        try {
            Identite.transport = { _, _, _, _ -> JSONObject().put("regles", true).put("acces", false) }
            Identite.actualiser(c)
            assertFalse(Identite.admis(c))
            Identite.transport = { _, _, _, _ -> throw java.io.IOException("hors ligne") }
            Identite.actualiser(c)
            assertFalse(Identite.admis(c))                      // sans réseau : la dernière réponse reste
            Identite.transport = { _, _, _, _ -> JSONObject().put("regles", false) }
            Identite.actualiser(c)
            assertTrue(Identite.admis(c))
        } finally { Identite.transport = avant }
        assertEquals("👤 BADINI Ali (Tle D)\nBonjour", Identite.messageParent("BADINI Ali (Tle D)", "Bonjour"))
    }
}
