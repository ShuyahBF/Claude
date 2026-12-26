package com.ouoba.polleni

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

// ===== Le résultat annoncé après l'envoi de l'invitation au parent =====
class RemiseTest {
    @Test fun refusAnnonceClairement() = runBlocking {
        val reponses = mutableListOf("", Suivi.NON_REMISE)
        assertTrue(Suivi.suiteEnvoi(pause = 0) { reponses.removeAt(0) }.contains("NON REMISE"))
        assertTrue(Suivi.suiteEnvoi(pause = 0) { "remise" }.contains("remise sur le WhatsApp"))
        assertTrue(Suivi.suiteEnvoi(pause = 0) { "" }.contains("pas encore confirmée"))
    }
}
