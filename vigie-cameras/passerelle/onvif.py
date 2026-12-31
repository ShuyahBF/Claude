# =============================================================================
# Vigie — ONVIF : découverte des caméras du réseau et lecture de leurs flux
# =============================================================================
# ONVIF est la norme commune des caméras IP. Elle permet :
#   1. de TROUVER les caméras du réseau local (« WS-Discovery » : un message
#      envoyé à tout le réseau, chaque caméra répond avec son adresse) ;
#   2. de DEMANDER à une caméra la liste de ses flux vidéo (« profils ») et
#      l'adresse RTSP de chacun.
# Les échanges sont des messages XML (SOAP). Les fonctions qui FABRIQUENT et
# qui LISENT ces messages sont pures (testées hors connexion dans
# tests/test_onvif.py) ; seules decouvrir() et lire_flux() touchent au réseau.
# =============================================================================
import base64
import hashlib
import os
import re
import socket
import time
import uuid
import xml.etree.ElementTree as ET
from datetime import datetime, timezone
from urllib.parse import unquote, urlsplit

import httpx

ADRESSE_DIFFUSION = ("239.255.255.250", 3702)      # adresse « multidiffusion » normalisée de WS-Discovery


class ErreurOnvif(RuntimeError):
    """Échec d'un échange ONVIF : message en français, affichable tel quel."""


# -----------------------------------------------------------------------------
# 1. Découverte
# -----------------------------------------------------------------------------
def message_decouverte() -> str:
    """Message « y a-t-il des caméras vidéo ici ? » (Probe). Chaque envoi porte un identifiant unique."""
    return (
        '<?xml version="1.0" encoding="UTF-8"?>'
        '<e:Envelope xmlns:e="http://www.w3.org/2003/05/soap-envelope" '
        'xmlns:w="http://schemas.xmlsoap.org/ws/2004/08/addressing" '
        'xmlns:d="http://schemas.xmlsoap.org/ws/2005/04/discovery" '
        'xmlns:dn="http://www.onvif.org/ver10/network/wsdl">'
        f"<e:Header><w:MessageID>uuid:{uuid.uuid4()}</w:MessageID>"
        "<w:To>urn:schemas-xmlsoap-org:ws:2005:04:discovery</w:To>"
        "<w:Action>http://schemas.xmlsoap.org/ws/2005/04/discovery/Probe</w:Action></e:Header>"
        "<e:Body><d:Probe><d:Types>dn:NetworkVideoTransmitter</d:Types></d:Probe></e:Body>"
        "</e:Envelope>"
    )


def _sans_espace_de_noms(balise: str) -> str:
    """« {http://…}XAddrs » → « XAddrs » : les caméras n'utilisent pas toutes les mêmes préfixes XML."""
    return balise.rsplit("}", 1)[-1]


def _textes(racine: ET.Element, nom: str) -> list:
    """Tous les textes des balises de ce nom, où qu'elles soient dans le message."""
    return [(el.text or "").strip() for el in racine.iter() if _sans_espace_de_noms(el.tag) == nom]


def _premier(racine: ET.Element, nom: str) -> str:
    valeurs = [t for t in _textes(racine, nom) if t]
    return valeurs[0] if valeurs else ""


def lire_reponse_decouverte(xml: str) -> list:
    """Lit la réponse d'une caméra à la découverte. Rend une liste de fiches
    {adresse, hote, port, nom, materiel} (une caméra peut annoncer plusieurs adresses : on garde la première en IPv4)."""
    try:
        racine = ET.fromstring(xml)
    except ET.ParseError:
        return []
    trouvees = []
    for adresses in _textes(racine, "XAddrs"):
        candidates = [a for a in adresses.split() if a.startswith("http")]
        if not candidates:
            continue
        # Préférer une adresse IPv4 (sans crochets) : plus simple à joindre depuis le réseau local
        adresse = next((a for a in candidates if "[" not in a), candidates[0])
        m = urlsplit(adresse)
        if not m.hostname:
            continue
        # Les « Scopes » décrivent la caméra : onvif://www.onvif.org/name/Hikvision, …/hardware/DS-2CD2043
        portee = " ".join(_textes(racine, "Scopes"))
        nom = re.search(r"onvif://www\.onvif\.org/name/(\S+)", portee)
        materiel = re.search(r"onvif://www\.onvif\.org/hardware/(\S+)", portee)
        trouvees.append({
            "adresse": adresse,
            "hote": m.hostname,
            "port": m.port or (443 if m.scheme == "https" else 80),
            "nom": unquote(nom.group(1)) if nom else "",
            "materiel": unquote(materiel.group(1)) if materiel else "",
        })
    return trouvees


def decouvrir(duree: float = 3.0) -> list:
    """Cherche les caméras ONVIF du réseau local pendant `duree` secondes.
    Envoie le message à tout le réseau puis écoute les réponses ; les doublons (même hôte) sont retirés."""
    prise = socket.socket(socket.AF_INET, socket.SOCK_DGRAM, socket.IPPROTO_UDP)
    prise.setsockopt(socket.IPPROTO_IP, socket.IP_MULTICAST_TTL, 2)
    prise.settimeout(0.5)
    trouvees = {}
    try:
        message = message_decouverte().encode("utf-8")
        # Deux envois : un paquet de découverte peut se perdre (UDP ne garantit rien)
        for _ in range(2):
            try:
                prise.sendto(message, ADRESSE_DIFFUSION)
            except OSError as e:
                raise ErreurOnvif("Recherche impossible : la passerelle n'a pas d'accès au réseau local.") from e
        fin = time.monotonic() + duree
        while time.monotonic() < fin:
            try:
                donnees, _ = prise.recvfrom(65535)
            except socket.timeout:
                continue
            except OSError:
                break
            for fiche in lire_reponse_decouverte(donnees.decode("utf-8", errors="replace")):
                trouvees.setdefault(fiche["hote"], fiche)
    finally:
        prise.close()
    return sorted(trouvees.values(), key=lambda f: f["hote"])


# -----------------------------------------------------------------------------
# 2. Lecture des flux d'une caméra
# -----------------------------------------------------------------------------
def entete_securite(utilisateur: str, mot_de_passe: str, nonce: bytes = None, cree_le: str = None) -> str:
    """En-tête d'identification ONVIF (« WS-UsernameToken »). Le mot de passe ne voyage PAS en clair :
    on envoie une empreinte = base64( SHA-1( nonce + date + mot de passe ) ).
    `nonce` et `cree_le` ne sont fournis que par les tests (valeurs fixes)."""
    if not utilisateur:
        return ""
    nonce = nonce if nonce is not None else os.urandom(16)
    cree_le = cree_le or datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%S.000Z")
    empreinte = base64.b64encode(hashlib.sha1(nonce + cree_le.encode() + mot_de_passe.encode("utf-8")).digest()).decode()
    echappe = utilisateur.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    return (
        '<s:Header><wsse:Security s:mustUnderstand="1" '
        'xmlns:wsse="http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-secext-1.0.xsd" '
        'xmlns:wsu="http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-utility-1.0.xsd">'
        f"<wsse:UsernameToken><wsse:Username>{echappe}</wsse:Username>"
        '<wsse:Password Type="http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-username-token-profile-1.0#PasswordDigest">'
        f"{empreinte}</wsse:Password>"
        '<wsse:Nonce EncodingType="http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-soap-message-security-1.0#Base64Binary">'
        f"{base64.b64encode(nonce).decode()}</wsse:Nonce>"
        f"<wsu:Created>{cree_le}</wsu:Created></wsse:UsernameToken></wsse:Security></s:Header>"
    )


def enveloppe(corps: str, utilisateur: str = "", mot_de_passe: str = "") -> str:
    """Message SOAP complet : en-tête d'identification (si un utilisateur est donné) + la question posée."""
    return (
        '<?xml version="1.0" encoding="UTF-8"?>'
        '<s:Envelope xmlns:s="http://www.w3.org/2003/05/soap-envelope" '
        'xmlns:tds="http://www.onvif.org/ver10/device/wsdl" '
        'xmlns:trt="http://www.onvif.org/ver10/media/wsdl" '
        'xmlns:tptz="http://www.onvif.org/ver20/ptz/wsdl" '
        'xmlns:tt="http://www.onvif.org/ver10/schema">'
        f"{entete_securite(utilisateur, mot_de_passe)}<s:Body>{corps}</s:Body></s:Envelope>"
    )


def lire_profils(xml: str) -> list:
    """Lit la réponse « GetProfiles » : liste de {jeton, nom, largeur, hauteur, codec}."""
    racine = ET.fromstring(xml)
    profils = []
    for el in racine.iter():
        if _sans_espace_de_noms(el.tag) != "Profiles":
            continue
        jeton = el.attrib.get("token", "")
        if not jeton:
            continue
        largeur = hauteur = 0
        codec = ""
        for sous in el.iter():
            nom = _sans_espace_de_noms(sous.tag)
            if nom == "Width" and not largeur:
                largeur = int((sous.text or "0").strip() or 0)
            elif nom == "Height" and not hauteur:
                hauteur = int((sous.text or "0").strip() or 0)
            elif nom == "Encoding" and not codec:
                codec = (sous.text or "").strip()
        profils.append({"jeton": jeton, "nom": _premier(el, "Name") or jeton, "largeur": largeur, "hauteur": hauteur, "codec": codec})
    return profils


def lire_adresse_flux(xml: str) -> str:
    """Lit la réponse « GetStreamUri » : l'adresse RTSP du flux."""
    return _premier(ET.fromstring(xml), "Uri")


def lire_adresse_media(xml: str) -> str:
    """Lit la réponse « GetCapabilities » : adresse du service « Media » de la caméra (vide si absente)."""
    racine = ET.fromstring(xml)
    for el in racine.iter():
        if _sans_espace_de_noms(el.tag) == "Media":
            adresse = _premier(el, "XAddr")
            if adresse:
                return adresse
    return ""


def lire_erreur(xml: str) -> str:
    """Motif d'un refus SOAP (« Fault »), vide si le message n'en est pas un."""
    try:
        racine = ET.fromstring(xml)
    except ET.ParseError:
        return ""
    if not any(_sans_espace_de_noms(el.tag) == "Fault" for el in racine.iter()):
        return ""
    return _premier(racine, "Text") or "refus de la caméra"


def _appeler(client: httpx.Client, adresse: str, corps: str, utilisateur: str, mot_de_passe: str) -> str:
    """Envoie une question SOAP à la caméra et rend sa réponse (XML). Traduit les échecs en français."""
    try:
        reponse = client.post(adresse, content=enveloppe(corps, utilisateur, mot_de_passe).encode("utf-8"),
                              headers={"Content-Type": "application/soap+xml; charset=utf-8"})
    except httpx.TimeoutException as e:
        raise ErreurOnvif("La caméra ne répond pas (délai dépassé) : vérifiez l'adresse et le port ONVIF.") from e
    except httpx.HTTPError as e:
        raise ErreurOnvif("Caméra injoignable : vérifiez l'adresse, le port ONVIF et le réseau.") from e
    motif = lire_erreur(reponse.text)
    if reponse.status_code in (401, 403) or "NotAuthorized" in reponse.text or "not authorized" in motif.lower():
        raise ErreurOnvif("La caméra refuse l'identifiant ou le mot de passe ONVIF.")
    if motif:
        raise ErreurOnvif(f"La caméra a refusé la demande ONVIF ({motif[:120]}).")
    if reponse.status_code >= 400:
        raise ErreurOnvif(f"La caméra a répondu par une erreur ({reponse.status_code}) : ONVIF est-il activé sur cette caméra ?")
    return reponse.text


def _meme_hote(adresse: str, hote: str, port: int) -> str:
    """Certaines caméras annoncent leur service « Media » avec une adresse interne fausse (derrière un routeur) :
    on garde le CHEMIN annoncé, mais l'hôte et le port que l'utilisateur a saisis et qui, eux, répondent."""
    m = urlsplit(adresse)
    return f"http://{hote}:{port}{m.path or '/onvif/Media'}"


def lire_flux(hote: str, port: int, utilisateur: str = "", mot_de_passe: str = "", delai: float = 6.0) -> dict:
    """Interroge une caméra ONVIF. Rend {fabricant, modele, profils: [{nom, largeur, hauteur, codec, flux}]}
    où `flux` est l'adresse RTSP du profil (sans identifiants). Lève ErreurOnvif en français."""
    service = f"http://{hote}:{port}/onvif/device_service"
    # Certaines caméras demandent en plus l'identification HTTP « Digest » : httpx ne s'en sert que si la caméra la réclame
    identification = httpx.DigestAuth(utilisateur, mot_de_passe) if utilisateur else None
    with httpx.Client(timeout=delai, verify=False, follow_redirects=True, auth=identification) as client:  # noqa: S501 — caméra du réseau local, pas de certificat reconnu
        # 1) Fiche d'identité (certaines caméras la donnent sans identification, d'autres non : jamais bloquant)
        fabricant = modele = ""
        try:
            fiche = ET.fromstring(_appeler(client, service, "<tds:GetDeviceInformation/>", utilisateur, mot_de_passe))
            fabricant, modele = _premier(fiche, "Manufacturer"), _premier(fiche, "Model")
        except ErreurOnvif as e:
            if "identifiant" in str(e):
                raise
        except ET.ParseError:
            pass
        # 2) Où est le service vidéo (« Media ») ?
        media = service
        try:
            annonce = lire_adresse_media(_appeler(
                client, service, "<tds:GetCapabilities><tds:Category>Media</tds:Category></tds:GetCapabilities>", utilisateur, mot_de_passe))
            if annonce:
                media = _meme_hote(annonce, hote, port)
        except (ErreurOnvif, ET.ParseError):
            pass                                                   # on essaiera le service principal
        # 3) Les profils (flux principal, flux secondaire…)
        try:
            profils = lire_profils(_appeler(client, media, "<trt:GetProfiles/>", utilisateur, mot_de_passe))
        except ET.ParseError as e:
            raise ErreurOnvif("Réponse ONVIF illisible : cette adresse n'est peut-être pas une caméra ONVIF.") from e
        if not profils:
            raise ErreurOnvif("La caméra n'annonce aucun flux vidéo ONVIF.")
        # 4) L'adresse RTSP de chaque profil
        resultat = []
        for p in profils:
            corps = (
                "<trt:GetStreamUri><trt:StreamSetup><tt:Stream>RTP-Unicast</tt:Stream>"
                "<tt:Transport><tt:Protocol>RTSP</tt:Protocol></tt:Transport></trt:StreamSetup>"
                f"<trt:ProfileToken>{p['jeton']}</trt:ProfileToken></trt:GetStreamUri>"
            )
            try:
                flux = lire_adresse_flux(_appeler(client, media, corps, utilisateur, mot_de_passe))
            except (ErreurOnvif, ET.ParseError):
                continue
            if flux:
                resultat.append({"nom": p["nom"], "largeur": p["largeur"], "hauteur": p["hauteur"], "codec": p["codec"], "flux": flux})
    if not resultat:
        raise ErreurOnvif("La caméra n'a donné l'adresse d'aucun flux vidéo.")
    return {"fabricant": fabricant, "modele": modele, "profils": resultat}


# -----------------------------------------------------------------------------
# 3. Pilotage (orientation et zoom) : service ONVIF « PTZ »
# -----------------------------------------------------------------------------
# Pour un développeur WinDev : quatre ordres simples envoyés à la caméra.
#   bouger   : « tourne à telle vitesse » (la caméra continue jusqu'à l'ordre d'arrêt, ou 4 secondes au plus) ;
#   arrêter  : stoppe le mouvement ;
#   positions: liste des positions mémorisées dans la caméra ; aller à l'une d'elles.
# Les fonctions corps_* fabriquent le message (logique PURE, testée) ; Pilote les envoie.
# -----------------------------------------------------------------------------
PORTS_PILOTAGE = [80, 2020, 8000, 8899, 8080, 5000]      # ports ONVIF les plus répandus (2020 = TP-Link Tapo, 8000 = Reolink, 8899 = OEM)


def _xml(texte: str) -> str:
    """Échappe un texte placé dans un message XML (jeton de profil, numéro de position)."""
    return str(texte).replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace('"', "&quot;")


def corps_bouger(jeton: str, pan: float, tilt: float, zoom: float, duree: int = 4) -> str:
    """Ordre « ContinuousMove ». pan / tilt / zoom vont de -1 à 1 (0 = immobile). Seuls les axes demandés sont cités :
    une caméra sans zoom refuse un ordre qui en parle. La durée limite le mouvement si l'ordre d'arrêt se perdait."""
    vitesse = ""
    if pan or tilt:
        vitesse += f'<tt:PanTilt x="{pan:.2f}" y="{tilt:.2f}"/>'
    if zoom:
        vitesse += f'<tt:Zoom x="{zoom:.2f}"/>'
    return (f"<tptz:ContinuousMove><tptz:ProfileToken>{_xml(jeton)}</tptz:ProfileToken>"
            f"<tptz:Velocity>{vitesse}</tptz:Velocity><tptz:Timeout>PT{int(duree)}S</tptz:Timeout></tptz:ContinuousMove>")


def corps_arreter(jeton: str) -> str:
    return (f"<tptz:Stop><tptz:ProfileToken>{_xml(jeton)}</tptz:ProfileToken>"
            "<tptz:PanTilt>true</tptz:PanTilt><tptz:Zoom>true</tptz:Zoom></tptz:Stop>")


def corps_aller(jeton: str, position: str) -> str:
    return (f"<tptz:GotoPreset><tptz:ProfileToken>{_xml(jeton)}</tptz:ProfileToken>"
            f"<tptz:PresetToken>{_xml(position)}</tptz:PresetToken></tptz:GotoPreset>")


def lire_adresse_pilotage(xml: str) -> str:
    """Réponse « GetCapabilities » : adresse du service de pilotage (vide = caméra fixe)."""
    for el in ET.fromstring(xml).iter():
        if _sans_espace_de_noms(el.tag) == "PTZ":
            adresse = _premier(el, "XAddr")
            if adresse:
                return adresse
    return ""


def lire_jeton_pilotable(xml: str) -> str:
    """Réponse « GetProfiles » : jeton du premier profil qui a un réglage de pilotage (sinon le premier profil)."""
    premier = ""
    for el in ET.fromstring(xml).iter():
        if _sans_espace_de_noms(el.tag) != "Profiles" or not el.attrib.get("token"):
            continue
        premier = premier or el.attrib["token"]
        if any(_sans_espace_de_noms(sous.tag) == "PTZConfiguration" for sous in el):
            return el.attrib["token"]
    return premier


def lire_positions(xml: str) -> list:
    """Réponse « GetPresets » : [{jeton, nom}] ; une position sans nom porte son numéro."""
    positions = []
    for el in ET.fromstring(xml).iter():
        if _sans_espace_de_noms(el.tag) == "Preset" and el.attrib.get("token"):
            jeton = el.attrib["token"]
            positions.append({"jeton": jeton, "nom": _premier(el, "Name") or f"Position {jeton}"})
    return positions


class Pilote:
    """Pilotage ONVIF d'UNE caméra. La première demande interroge la caméra (où est le service de pilotage ? quel profil ?) ;
    le résultat est gardé pour que chaque appui sur une flèche parte tout de suite."""

    def __init__(self, hote: str, port: int, utilisateur: str = "", mot_de_passe: str = "", delai: float = 5.0):
        self.hote, self.port, self.utilisateur, self.mot_de_passe = hote, int(port), utilisateur, mot_de_passe
        identification = httpx.DigestAuth(utilisateur, mot_de_passe) if utilisateur else None
        self._client = httpx.Client(timeout=delai, verify=False, follow_redirects=True, auth=identification)  # noqa: S501 — caméra du réseau local
        self._service = ""          # adresse du service de pilotage
        self._jeton = ""            # profil à piloter

    def fermer(self):
        self._client.close()

    def _demander(self, adresse: str, corps: str) -> str:
        return _appeler(self._client, adresse, corps, self.utilisateur, self.mot_de_passe)

    def preparer(self):
        """Interroge la caméra une seule fois. Lève ErreurOnvif (en français) si elle n'est pas pilotable."""
        if self._service:
            return
        appareil = f"http://{self.hote}:{self.port}/onvif/device_service"
        try:
            capacites = self._demander(appareil, "<tds:GetCapabilities><tds:Category>All</tds:Category></tds:GetCapabilities>")
            annonce, media = lire_adresse_pilotage(capacites), lire_adresse_media(capacites)
        except ET.ParseError as e:
            raise ErreurOnvif("Réponse ONVIF illisible : cette adresse n'est peut-être pas une caméra ONVIF.") from e
        if not annonce:
            raise ErreurOnvif("Cette caméra n'annonce aucun pilotage ONVIF : c'est sans doute une caméra fixe.")
        # (même précaution que pour la vidéo : on garde le chemin annoncé, mais l'hôte et le port qui répondent)
        service = f"http://{self.hote}:{self.port}{urlsplit(annonce).path or '/onvif/PTZ'}"
        adresse_media = _meme_hote(media, self.hote, self.port) if media else appareil
        try:
            jeton = lire_jeton_pilotable(self._demander(adresse_media, "<trt:GetProfiles/>"))
        except ET.ParseError as e:
            raise ErreurOnvif("Réponse ONVIF illisible à la lecture des profils de la caméra.") from e
        if not jeton:
            raise ErreurOnvif("La caméra n'annonce aucun profil à piloter.")
        self._service, self._jeton = service, jeton

    def bouger(self, pan: float, tilt: float, zoom: float):
        self.preparer()
        self._demander(self._service, corps_bouger(self._jeton, pan, tilt, zoom))

    def arreter(self):
        self.preparer()
        self._demander(self._service, corps_arreter(self._jeton))

    def positions(self) -> list:
        self.preparer()
        try:
            return lire_positions(self._demander(self._service, f"<tptz:GetPresets><tptz:ProfileToken>{_xml(self._jeton)}</tptz:ProfileToken></tptz:GetPresets>"))
        except (ErreurOnvif, ET.ParseError):
            return []                                              # pas de positions mémorisées : jamais bloquant

    def aller(self, position: str):
        self.preparer()
        self._demander(self._service, corps_aller(self._jeton, position))


def chercher_port_pilotage(hote: str, utilisateur: str, mot_de_passe: str, ports: list = None, delai: float = 3.0) -> int:
    """Essaie les ports ONVIF usuels EN PARALLÈLE et rend le premier (dans l'ordre de la liste) où le pilotage répond.
    Lève la dernière ErreurOnvif si aucun ne convient (mauvais mot de passe, caméra fixe, ONVIF désactivé…)."""
    from concurrent.futures import ThreadPoolExecutor
    liste = list(dict.fromkeys(ports or PORTS_PILOTAGE))

    def essai(port):
        pilote = Pilote(hote, port, utilisateur, mot_de_passe, delai)
        try:
            pilote.preparer()
            return None
        except ErreurOnvif as e:
            return e
        finally:
            pilote.fermer()

    with ThreadPoolExecutor(max_workers=len(liste)) as piscine:
        resultats = list(piscine.map(essai, liste))
    for port, erreur in zip(liste, resultats):
        if erreur is None:
            return port
    # Le refus le plus parlant : mot de passe refusé > caméra fixe > injoignable
    for mot in ("identifiant", "fixe"):
        for erreur in resultats:
            if mot in str(erreur):
                raise erreur
    raise ErreurOnvif("Aucun service ONVIF ne répond sur cette caméra : activez ONVIF dans ses réglages (et créez-y un compte ONVIF si elle le demande).")
