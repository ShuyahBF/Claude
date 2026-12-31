package com.ouoba.vigie

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest

/** Tests des messages de pilotage ONVIF (fabrication pure, aucun réseau). Lancement : gradle :app:testDebugUnitTest */
class PilotageOnvifTest {
    @Test
    fun bouger_ne_cite_que_les_axes_demandes() {
        val tourner = PilotageOnvif.corpsBouger("Profil<1>", -0.5, 0.0, 0.0)
        assertTrue(tourner.contains("<tt:PanTilt x=\"-0.50\" y=\"0.00\"/>"))
        assertFalse(tourner.contains("Zoom"))                                  // une caméra sans zoom refuserait l'ordre
        assertTrue(tourner.contains("Profil&lt;1&gt;") && tourner.contains("<tptz:Timeout>PT4S</tptz:Timeout>"))
        val zoomer = PilotageOnvif.corpsBouger("p", 0.0, 0.0, 0.5)
        assertTrue(zoomer.contains("<tt:Zoom x=\"0.50\"/>") && !zoomer.contains("PanTilt"))
    }

    @Test
    fun arreter_et_aller() {
        assertTrue(PilotageOnvif.corpsArreter("p").contains("<tptz:Stop><tptz:ProfileToken>p</tptz:ProfileToken>"))
        assertTrue(PilotageOnvif.corpsAller("p", "3").contains("<tptz:PresetToken>3</tptz:PresetToken>"))
    }

    @Test
    fun base64_valeurs_de_reference() {
        // Exemples de la norme (RFC 4648)
        assertEquals("", PilotageOnvif.base64(ByteArray(0)))
        assertEquals("Zg==", PilotageOnvif.base64("f".toByteArray()))
        assertEquals("Zm8=", PilotageOnvif.base64("fo".toByteArray()))
        assertEquals("Zm9vYmFy", PilotageOnvif.base64("foobar".toByteArray()))
    }

    @Test
    fun le_mot_de_passe_ne_voyage_jamais_en_clair() {
        val nonce = ByteArray(16) { it.toByte() }
        val date = "2026-12-31T10:00:00.000Z"
        val message = PilotageOnvif.enveloppe(PilotageOnvif.corpsArreter("p"), "admin", "tres-secret", nonce, date)
        assertFalse(message.contains("tres-secret"))
        val attendu = PilotageOnvif.base64(MessageDigest.getInstance("SHA-1").digest(nonce + date.toByteArray() + "tres-secret".toByteArray()))
        assertTrue(message.contains(">$attendu</wsse:Password>") && message.contains("<wsse:Username>admin</wsse:Username>"))
        // Sans identifiant : aucun en-tête d'identification
        assertFalse(PilotageOnvif.enveloppe("<x/>", "", "").contains("wsse"))
    }

    @Test
    fun le_service_doit_etre_sur_le_reseau_local() {
        assertTrue(PilotageOnvif.serviceAccepte("http://192.168.1.64:2020/onvif/ptz"))
        assertFalse(PilotageOnvif.serviceAccepte("http://exemple.invalid/onvif/ptz"))
        assertFalse(PilotageOnvif.serviceAccepte("http://8.8.8.8/onvif/ptz"))
        assertFalse(PilotageOnvif.serviceAccepte("file:///etc/passwd"))
    }
}
