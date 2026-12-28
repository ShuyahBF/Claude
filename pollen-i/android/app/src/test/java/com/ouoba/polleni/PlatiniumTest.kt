package com.ouoba.polleni

import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// ===== PLATINIUM : le schéma se dessine, la formule est bien exigée, les images de schémas suivent le compte =====
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlatiniumTest {
    @Test fun schemaDessine() {
        val s = JSONObject("""{"titre":"Le cycle de l'eau","elements":[{"type":"boite","x":5,"y":10,"l":30,"h":15,"texte":"(1)"},
            {"type":"cercle","x":60,"y":55,"l":30,"h":30,"texte":"La mer qui s'évapore au soleil"},{"type":"fleche","x":35,"y":20,"x2":65,"y2":60,"texte":"pluie"}]}""")
        val image = Platinium.image(s)
        assertEquals(1000 to 800, image.width to image.height)
        java.io.File(System.getProperty("java.io.tmpdir"), "schema_polleni.png").outputStream().use { image.compress(android.graphics.Bitmap.CompressFormat.PNG, 90, it) }
    }

    @Test fun formuleEtImages() {
        val c = ApplicationProvider.getApplicationContext<android.content.Context>()
        assertFalse(Platinium.ouvert(c))
        Droits.garder(c, JSONObject().put("niveau", "platinium").put("expire_le", "2099-01-01T00:00:00+00:00"))
        assertTrue(Platinium.ouvert(c))
        val export = """{"tables":{"Cours":[{"fichier":"a.jpg"}],"Question":[{"schema":"s.jpg"},{"schema":""}]}}"""
        assertEquals(listOf("a.jpg", "s.jpg"), Donnees.photos(export))
    }
}
