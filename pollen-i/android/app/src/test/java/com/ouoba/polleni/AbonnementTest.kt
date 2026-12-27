package com.ouoba.polleni

import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

// ===== Abonnement : lecture de l'offre, paiement retenu jusqu'à sa confirmation =====
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AbonnementTest {
    private val vrai = Abonnement.transport

    @After fun rendre() { Abonnement.transport = vrai }

    @Test fun offreEtPaiement() {
        var statut = "attente"
        Abonnement.transport = { _, _, chemin, _ ->
            JSONObject(when {
                chemin.endsWith("acheter") -> """{"deposit_id":"dep-123456","redirect_url":"https://pay.test/x"}"""
                chemin.endsWith("verifier") -> """{"statut":"$statut"}"""
                else -> """{"formules":[{"id":"polleni-365","nom":"Basique annuelle","prix":10000,"duree_jours":365}],
                    "abonnements":[{"nom":"Basique annuelle","expire_le":"2028-01-31T10:00:00+00:00","jours_restants":400,"actif":true}],
                    "code_parrainage":"POABC234","a_un_parrain":false,"points":{"requis":10,"points":30,"valeur":100,"filleuls_en_cours":3,"solde":0,"gagnes":30,"jours_gagnes":109}}"""
            })
        }
        val c = RuntimeEnvironment.getApplication()
        val o = Abonnement.charger(c)
        assertEquals("10 000 F", Abonnement.francs(o.formules.single().prix))
        assertEquals(109, o.points!!.joursGagnes); assertEquals("31/01/2028", Abonnement.dateFin(o.souscriptions.single().expireLe))
        assertEquals("", Abonnement.verifierPaiement(c))
        assertEquals("https://pay.test/x", Abonnement.acheter(c, "polleni-365"))
        assertEquals("attente", Abonnement.verifierPaiement(c)); assertEquals("dep-123456", Abonnement.paiementEnAttente(c))
        statut = "paye"
        assertEquals("paye", Abonnement.verifierPaiement(c)); assertEquals("", Abonnement.paiementEnAttente(c))
    }
}
