package com.ouoba.polleni

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

// ===== Formations : ouvertes aux abonnés seulement, et le navigateur intégré reste sur le Centre =====
@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [34])
class FormationsTest {
    @Test fun seulUnAbonnementEnCoursOuvre() {
        val c = ApplicationProvider.getApplicationContext<Context>()
        assertFalse(Droits.abonne(c))
        Droits.garder(c, JSONObject().put("niveau", "essai").put("essai_fin", "2999-01-01T00:00:00+00:00"))
        assertFalse(Droits.abonne(c))
        Droits.garder(c, JSONObject().put("niveau", "basique").put("expire_le", "2000-01-01T00:00:00+00:00"))
        assertFalse(Droits.abonne(c))
        Droits.garder(c, JSONObject().put("niveau", "basique").put("expire_le", "2999-01-01T00:00:00+00:00"))
        assertTrue(Droits.abonne(c))
    }

    @Test fun seulLeCentreResteDansLaFenetre() {
        assertTrue(resteDansLeCentre(Uri.parse("https://sawalismartsystems.com/centre")))
        assertTrue(resteDansLeCentre(Uri.parse("https://api.sawalismartsystems.com/api/centre/media/1")))
        assertFalse(resteDansLeCentre(Uri.parse("https://wa.me/22600000000")))
        assertFalse(resteDansLeCentre(Uri.parse("https://sawalismartsystems.com.exemple.net/centre")))
        assertFalse(resteDansLeCentre(Uri.parse("http://sawalismartsystems.com/centre")))
    }
}
