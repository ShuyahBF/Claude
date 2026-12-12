package com.ouoba.vigie

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import org.json.JSONArray
import org.json.JSONObject
import java.net.ConnectException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.URLDecoder
import java.util.UUID
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * RECHERCHE DES CAMÉRAS sur le réseau Wi-Fi du téléphone (mode autonome, sans passerelle).
 *
 * Pour un développeur WinDev : deux recherches lancées en même temps, comme deux threads :
 *  1. ONVIF : on envoie à tout le réseau le message normalisé « y a-t-il des caméras ici ? » ; les caméras compatibles répondent ;
 *  2. le SONDAGE : pour chacune des 254 adresses du réseau, on essaie d'ouvrir les ports habituels des caméras (554 = vidéo RTSP…).
 *     Un port qui s'ouvre = un service présent ; un refus immédiat = un appareil allumé sans ce service ; un silence = personne.
 *
 * Limite d'Android : une application ne peut PAS lire les adresses MAC des autres appareils (depuis Android 10). Le fabricant
 * n'est donc pas reconnu ici ; une passerelle (PC) le fait. Le type d'appareil est estimé par le site d'après les ports ouverts.
 * La recherche ne se fait que sur un réseau PRIVÉ (Wi-Fi de la maison ou du bureau), jamais sur Internet ni sur le réseau mobile.
 */
object RechercheReseau {
    /** Ports essayés sur chaque adresse : vidéo RTSP (554, 8554), page web (80, 8000, 8080), ONVIF (8899), Dahua (37777), XMEye (34567). */
    private val PORTS = intArrayOf(554, 80, 8554, 8000, 8080, 8899, 37777, 34567)
    private const val DELAI_PORT_MS = 350
    private const val DUREE_ONVIF_MS = 3500L

    /** Vrai pour une adresse de réseau privé (10.x, 172.16 à 172.31, 192.168.x) ou locale au lien (169.254.x). */
    fun adressePrivee(ip: String): Boolean {
        val n = ip.split(".").mapNotNull { it.toIntOrNull() }
        if (n.size != 4 || n.any { it !in 0..255 }) return false
        return n[0] == 10 || (n[0] == 172 && n[1] in 16..31) || (n[0] == 192 && n[1] == 168) || (n[0] == 169 && n[1] == 254)
    }

    /** Lance la recherche (10 à 15 secondes). Lève IllegalStateException (message en français) si le téléphone n'est pas sur un réseau local. */
    fun chercher(contexte: Context): JSONObject {
        val gestionnaire = contexte.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val reseau = gestionnaire.activeNetwork
        val capacites = reseau?.let { gestionnaire.getNetworkCapabilities(it) }
        val local = capacites != null &&
            (capacites.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || capacites.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
        val liens = if (local) gestionnaire.getLinkProperties(reseau) else null
        val monIp = liens?.linkAddresses?.map { it.address }?.firstOrNull { it is Inet4Address && adressePrivee(it.hostAddress.orEmpty()) }?.hostAddress
            ?: throw IllegalStateException("Connectez le téléphone au Wi-Fi du lieu où se trouvent les caméras : la recherche ne se fait que sur un réseau local.")
        // Routeur (box) : la route par défaut du réseau
        val routeur = liens.routes.firstOrNull { it.isDefaultRoute && it.gateway is Inet4Address }?.gateway?.hostAddress.orEmpty()
        val prefixe = monIp.substringBeforeLast(".")

        // Les deux recherches partent ensemble
        val bassin = Executors.newFixedThreadPool(48)
        try {
            val onvif = bassin.submit(Callable { decouvrirOnvif(contexte) })
            val sondages = (1..254).map { n ->
                val ip = "$prefixe.$n"
                ip to bassin.submit(Callable { sonder(ip) })
            }
            val appareils = JSONArray()
            for ((ip, tache) in sondages) {
                val (vivant, ports) = try { tache.get(20, TimeUnit.SECONDS) } catch (e: Exception) { false to emptyList() }
                if (vivant || ip == monIp) appareils.put(JSONObject().put("ip", ip).put("ports", JSONArray(ports)))
            }
            val cameras = try { onvif.get(10, TimeUnit.SECONDS) } catch (e: Exception) { JSONArray() }
            return JSONObject().put("reseau", "$prefixe.0/24").put("ip_locale", monIp).put("routeur", routeur)
                .put("appareils", appareils).put("onvif", cameras)
        } finally {
            bassin.shutdownNow()
        }
    }

    /** Essaie les ports d'une adresse. Rend (appareil allumé ?, ports ouverts). */
    private fun sonder(ip: String): Pair<Boolean, List<Int>> {
        var vivant = false
        val ouverts = mutableListOf<Int>()
        for ((rang, port) in PORTS.withIndex()) {
            try {
                Socket().use { it.connect(InetSocketAddress(ip, port), DELAI_PORT_MS) }
                ouverts += port
                vivant = true
            } catch (e: SocketTimeoutException) {
                // Silence : personne à cette adresse (ou pare-feu). Après deux silences sans aucun signe de vie, inutile d'insister.
                if (!vivant && rang >= 1) break
            } catch (e: ConnectException) {
                // Refus immédiat : un appareil est bien là, mais sans ce service
                if (e.message?.contains("refused", ignoreCase = true) == true) vivant = true
            } catch (e: Exception) {
                // Adresse injoignable : on passe au port suivant
            }
        }
        return vivant to ouverts
    }

    /** Découverte ONVIF (WS-Discovery) : rend les caméras qui ont répondu, [{hote, port, nom, materiel}]. */
    private fun decouvrirOnvif(contexte: Context): JSONArray {
        // Sans ce « verrou », Android ignore les messages de diffusion du Wi-Fi pour économiser la batterie
        val wifi = contexte.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val verrou = try { wifi?.createMulticastLock("vigie-onvif")?.apply { setReferenceCounted(false); acquire() } } catch (e: Exception) { null }
        val trouvees = LinkedHashMap<String, JSONObject>()
        try {
            DatagramSocket().use { prise ->
                prise.soTimeout = 500
                val message = messageDecouverte().toByteArray(Charsets.UTF_8)
                val diffusion = InetAddress.getByName("239.255.255.250")
                repeat(2) { prise.send(DatagramPacket(message, message.size, diffusion, 3702)) }
                val fin = System.currentTimeMillis() + DUREE_ONVIF_MS
                val tampon = ByteArray(65535)
                while (System.currentTimeMillis() < fin) {
                    val paquet = DatagramPacket(tampon, tampon.size)
                    try { prise.receive(paquet) } catch (e: SocketTimeoutException) { continue }
                    lireReponseOnvif(String(paquet.data, 0, paquet.length, Charsets.UTF_8))?.let { trouvees.putIfAbsent(it.getString("hote"), it) }
                }
            }
        } catch (e: Exception) {
            // Diffusion impossible sur ce réseau : le sondage des ports reste disponible
        } finally {
            try { verrou?.release() } catch (e: Exception) { /* déjà relâché */ }
        }
        return JSONArray(trouvees.values.toList())
    }

    /** Message « y a-t-il des caméras vidéo ici ? » (Probe). Chaque envoi porte un identifiant unique. */
    private fun messageDecouverte(): String =
        "<?xml version=\"1.0\" encoding=\"UTF-8\"?>" +
            "<e:Envelope xmlns:e=\"http://www.w3.org/2003/05/soap-envelope\" xmlns:w=\"http://schemas.xmlsoap.org/ws/2004/08/addressing\" " +
            "xmlns:d=\"http://schemas.xmlsoap.org/ws/2005/04/discovery\" xmlns:dn=\"http://www.onvif.org/ver10/network/wsdl\">" +
            "<e:Header><w:MessageID>uuid:${UUID.randomUUID()}</w:MessageID>" +
            "<w:To>urn:schemas-xmlsoap-org:ws:2005:04:discovery</w:To>" +
            "<w:Action>http://schemas.xmlsoap.org/ws/2005/04/discovery/Probe</w:Action></e:Header>" +
            "<e:Body><d:Probe><d:Types>dn:NetworkVideoTransmitter</d:Types></d:Probe></e:Body></e:Envelope>"

    private val MOTIF_ADRESSES = Regex("<(?:[\\w.-]+:)?XAddrs[^>]*>([^<]*)<")
    private val MOTIF_ADRESSE = Regex("^(https?)://(\\d{1,3}(?:\\.\\d{1,3}){3})(?::(\\d+))?")
    private val MOTIF_NOM = Regex("onvif://www\\.onvif\\.org/name/(\\S+)")
    private val MOTIF_MATERIEL = Regex("onvif://www\\.onvif\\.org/hardware/(\\S+)")

    /** Lit la réponse d'une caméra à la découverte (première adresse IPv4 annoncée) ; null si le message n'en contient pas. */
    fun lireReponseOnvif(xml: String): JSONObject? {
        val adresses = MOTIF_ADRESSES.find(xml)?.groupValues?.get(1)?.trim()?.split(Regex("\\s+")) ?: return null
        val m = adresses.firstNotNullOfOrNull { MOTIF_ADRESSE.find(it) } ?: return null
        val hote = m.groupValues[2]
        if (!adressePrivee(hote)) return null
        val port = m.groupValues[3].toIntOrNull() ?: if (m.groupValues[1] == "https") 443 else 80
        val decoder = { t: String? -> try { URLDecoder.decode(t.orEmpty().substringBefore("<"), "UTF-8") } catch (e: Exception) { "" } }
        return JSONObject().put("hote", hote).put("port", port)
            .put("nom", decoder(MOTIF_NOM.find(xml)?.groupValues?.get(1)))
            .put("materiel", decoder(MOTIF_MATERIEL.find(xml)?.groupValues?.get(1)))
    }
}
