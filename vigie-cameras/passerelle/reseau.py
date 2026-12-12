# =============================================================================
# Vigie — sondage du réseau local : TOUS les appareils, pas seulement ONVIF
# =============================================================================
# ONVIF ne trouve que les caméras qui parlent ONVIF. Beaucoup de caméras grand
# public (Xiaomi, Tapo, Imou…) ne répondent pas : ce module les fait apparaître
# quand même, par une autre méthode, celle d'un inventaire de réseau :
#   1. « réveiller » chaque adresse du réseau (un petit paquet UDP) : le système
#      d'exploitation note alors l'adresse MAC de chaque appareil qui existe
#      (c'est la « table ARP », l'annuaire adresse IP → adresse MAC du PC) ;
#   2. lire cette table ;
#   3. reconnaître le FABRICANT d'après les 3 premiers octets de l'adresse MAC
#      (liste publique des préfixes) et dire si la MAC est fixe ou aléatoire ;
#   4. essayer les ports habituels des caméras sur les appareils trouvés ;
#   5. en déduire un type estimé : caméra probable, caméra possible, autre.
#
# Pour un développeur WinDev : les fonctions du haut du fichier sont PURES
# (elles reçoivent un texte et rendent un résultat : testées hors connexion dans
# tests/test_reseau.py). Seule sonder(), tout en bas, touche au réseau.
#
# Limites dites à l'utilisateur : réseau supposé en /24 (254 adresses, le cas
# d'une box), et le type est une ESTIMATION, jamais une certitude.
# =============================================================================
import ipaddress
import logging
import os
import re
import socket
import subprocess
import sys
import time
import uuid
from concurrent.futures import ThreadPoolExecutor, wait

import httpx

journal = logging.getLogger("vigie.reseau")

ICI = os.path.dirname(os.path.abspath(__file__))

# Liste publique des préfixes MAC (fichier « manuf » de Wireshark, tiré du registre de l'IEEE).
# Elle est téléchargée une fois puis gardée 30 jours dans le dossier de données : AUCUNE adresse MAC
# du réseau n'est envoyée sur Internet, on télécharge la liste entière et on cherche dedans sur place.
ADRESSE_LISTE = "https://www.wireshark.org/download/automated/data/manuf"
FICHIER_LISTE = "fabricants-mac.txt"
DUREE_LISTE = 30 * 24 * 3600            # secondes : au-delà, la liste est téléchargée de nouveau
PAUSE_APRES_ECHEC = 3600                # secondes : sans Internet, on ne réessaie pas à chaque recherche
# Liste RÉDUITE livrée avec la passerelle (fabricants de caméras seulement) : elle sert sans accès Internet.
LISTE_EMBARQUEE = os.path.join(ICI, "modeles", "fabricants-cameras.txt")

# Ports essayés sur chaque appareil trouvé, et ce qu'ils indiquent
PORTS = [554, 8554, 80, 443, 8000, 8080, 37777, 34567, 8899]
PORTS_RTSP = {554, 8554}                # flux vidéo RTSP : presque toujours une caméra ou un enregistreur
PORTS_VIDEO = {37777: "Dahua", 34567: "XMEye", 8899: "ONVIF"}     # ports propres aux caméras et enregistreurs

# Marques qui ne fabriquent (presque) que de la vidéosurveillance : (mot cherché dans le fabricant, marque affichée).
# La marque affichée reprend, quand elle existe, le nom du fabricant dans protocoles.FABRICANTS (pré-remplissage de la fiche).
MARQUES_CAMERAS = [
    ("hikvision", "Hikvision"), ("ezviz", "Ezviz"), ("dahua", "Dahua"), ("huacheng", "Imou"), ("amcrest", "Amcrest"),
    ("axis communications", "Axis"), ("reolink", "Reolink"), ("uniview", "Uniview"), ("hanwha", "Hanwha (Samsung Wisenet)"),
    ("bosch security", "Bosch"), ("vivotek", "Vivotek"), ("mobotix", "Mobotix"), ("foscam", "Foscam"), ("tiandy", "Tiandy"),
    ("wyze", "Wyze"), ("arlo", "Arlo"), ("imilab", "Imilab"), ("xiaoyi", "Yi"),
]
# Marques qui fabriquent AUSSI autre chose (téléphones, prises, routeurs) : la caméra est seulement « possible »
MARQUES_MIXTES = [("xiaomi", "Xiaomi"), ("tp-link", "TP-Link"), ("d-link", "D-Link"), ("tuya", "Tuya")]


class ErreurReseau(RuntimeError):
    """Sondage impossible : message en français, affichable tel quel."""


# -----------------------------------------------------------------------------
# 1. Adresses MAC
# -----------------------------------------------------------------------------
def normaliser_mac(texte: str) -> str:
    """« a:1b:2c:3d:4e:5f » ou « A0-1B-… » → « 0A-1B-2C-3D-4E-5F » (majuscules, tirets, 2 chiffres par octet). Vide si ce n'est pas une MAC."""
    morceaux = re.split(r"[:-]", (texte or "").strip())
    if len(morceaux) != 6 or not all(re.fullmatch(r"[0-9A-Fa-f]{1,2}", m) for m in morceaux):
        return ""
    return "-".join(m.upper().zfill(2) for m in morceaux)


def mac_aleatoire(mac: str) -> bool:
    """Vrai pour une adresse « privée », tirée au hasard par l'appareil (téléphones, tablettes) : le bit « administrée
    localement » est posé, ce qui se voit au 2e chiffre hexadécimal (2, 6, A ou E). Elle ne dit rien du fabricant."""
    mac = normaliser_mac(mac)
    return bool(mac) and mac[1] in "26AE"


def mac_d_appareil(mac: str) -> bool:
    """Faux pour les adresses qui ne désignent pas UN appareil : vide, tout à zéro, diffusion, multidiffusion (1er octet impair)."""
    mac = normaliser_mac(mac)
    return bool(mac) and mac != "00-00-00-00-00-00" and int(mac[:2], 16) % 2 == 0


_IP = re.compile(r"(?<![\d.])(\d{1,3}(?:\.\d{1,3}){3})(?![\d.])")
_MAC = re.compile(r"(?<![0-9A-Fa-f:-])([0-9A-Fa-f]{1,2}(?:[:-][0-9A-Fa-f]{1,2}){5})(?![0-9A-Fa-f:-])")


def lire_table_arp(texte: str) -> dict:
    """Lit une table ARP, quel que soit le système qui l'a écrite, et rend {adresse IP: adresse MAC}.
    Formats compris : « arp -a » de Windows, /proc/net/arp et « ip neigh » de Linux, « arp -an » de macOS.
    Une ligne utile porte une adresse IPv4 ET une adresse MAC d'appareil ; les autres sont ignorées."""
    table = {}
    for ligne in (texte or "").splitlines():
        ip, mac = _IP.search(ligne), _MAC.search(ligne)
        if not ip or not mac or not mac_d_appareil(mac.group(1)):
            continue
        try:
            adresse = ipaddress.IPv4Address(ip.group(1))
        except ValueError:
            continue
        if adresse.is_multicast or adresse.packed[-1] == 255:
            continue
        table[str(adresse)] = normaliser_mac(mac.group(1))
    return table


# -----------------------------------------------------------------------------
# 2. Fabricants
# -----------------------------------------------------------------------------
_LIGNE_FABRICANT = re.compile(r"^([0-9A-Fa-f]{2})[:-]?([0-9A-Fa-f]{2})[:-]?([0-9A-Fa-f]{2})\s+([^\t]*)(?:\t(.*))?$")


def lire_liste_fabricants(texte: str) -> dict:
    """Lit une liste de préfixes MAC et rend {« 7811DC »: « XIAOMI Electronics,CO.,LTD »}.
    Deux formats : celui de Wireshark (« 78:11:DC <espaces> <tab> nom court <tab> nom complet ») et le format réduit
    livré avec la passerelle (« 7811DC <tab> nom »). Les préfixes plus longs (/28, /36) et les commentaires sont ignorés."""
    table = {}
    for ligne in (texte or "").splitlines():
        m = _LIGNE_FABRICANT.match(ligne)
        if not m:
            continue
        nom = (m.group(5) or "").strip() or m.group(4).strip()
        if nom:
            table[(m.group(1) + m.group(2) + m.group(3)).upper()] = nom
    return table


def fabricant_de(mac: str, table: dict) -> str:
    """Fabricant d'une adresse MAC d'après ses 3 premiers octets ; vide si inconnu ou si l'adresse est aléatoire."""
    mac = normaliser_mac(mac)
    if not mac or mac_aleatoire(mac):
        return ""
    return table.get(mac.replace("-", "")[:6], "")


def marque_de(fabricant: str):
    """Rend (marque affichée, « oui » | « possible ») quand le fabricant fait des caméras, sinon ("", "non")."""
    cherche = (fabricant or "").lower()
    for mot, marque in MARQUES_CAMERAS:
        if mot in cherche:
            return marque, "oui"
    for mot, marque in MARQUES_MIXTES:
        if mot in cherche:
            return marque, "possible"
    return "", "non"


# -----------------------------------------------------------------------------
# 3. Routeur du réseau (« passerelle par défaut »)
# -----------------------------------------------------------------------------
def lire_routeur(texte: str) -> str:
    """Adresse du routeur, lue dans la sortie de « route print 0.0.0.0 » (Windows), « ip route » (Linux),
    /proc/net/route (Linux, adresse en hexadécimal inversé) ou « route -n get default » (macOS). Vide si absente."""
    texte = texte or ""
    m = (re.search(r"default via (\d{1,3}(?:\.\d{1,3}){3})", texte)
         or re.search(r"0\.0\.0\.0\s+0\.0\.0\.0\s+(\d{1,3}(?:\.\d{1,3}){3})", texte)
         or re.search(r"gateway:\s*(\d{1,3}(?:\.\d{1,3}){3})", texte))
    if m:
        return m.group(1)
    for ligne in texte.splitlines():
        colonnes = ligne.split()
        # /proc/net/route : interface, destination (00000000 = partout), routeur en hexadécimal, octets à l'envers
        if len(colonnes) >= 3 and colonnes[1] == "00000000" and re.fullmatch(r"[0-9A-Fa-f]{8}", colonnes[2]) and colonnes[2] != "00000000":
            octets = bytes.fromhex(colonnes[2])[::-1]
            return ".".join(str(o) for o in octets)
    return ""


def adresses_du_reseau(ip: str) -> list:
    """Les adresses à sonder autour de `ip` : les 254 du réseau en /24, sans `ip` elle-même."""
    base = ip.rsplit(".", 1)[0]
    return [f"{base}.{i}" for i in range(1, 255) if f"{base}.{i}" != ip]


# -----------------------------------------------------------------------------
# 4. Type estimé d'un appareil
# -----------------------------------------------------------------------------
def classer(ip: str, mac: str, fabricant: str, ports: list, routeur: str = "", ip_locale: str = "") -> dict:
    """Estime ce qu'est un appareil. Rend {type, camera, marque} où camera vaut :
    « oui » (caméra probable), « possible » (à vérifier) ou « non » (routeur, téléphone, PC…).
    L'ordre des règles compte : la plus sûre d'abord."""
    marque, par_marque = marque_de(fabricant)
    ouverts = set(ports or [])
    if ip and ip == routeur:
        return {"type": "Routeur / box", "camera": "non", "marque": ""}
    if ip and ip == ip_locale:
        return {"type": "Passerelle Vigie (ce PC)", "camera": "non", "marque": ""}
    if ouverts & PORTS_RTSP:
        return {"type": f"Caméra {marque} (flux RTSP ouvert)" if marque else "Caméra IP (flux RTSP ouvert)", "camera": "oui", "marque": marque}
    if par_marque == "oui":
        return {"type": f"Caméra {marque} probable", "camera": "oui", "marque": marque}
    propres = [nom for port, nom in PORTS_VIDEO.items() if port in ouverts]
    if propres:
        return {"type": f"Caméra ou enregistreur possible (port {propres[0]} ouvert)", "camera": "possible", "marque": marque}
    if mac_aleatoire(mac):
        return {"type": "Téléphone / tablette (adresse MAC privée)", "camera": "non", "marque": ""}
    if par_marque == "possible":
        return {"type": f"Appareil {marque} (caméra possible)", "camera": "possible", "marque": marque}
    if ouverts & {80, 443, 8000, 8080}:
        return {"type": "Équipement avec page web", "camera": "non", "marque": ""}
    return {"type": "Appareil non identifié", "camera": "non", "marque": ""}


def ordre_d_affichage(appareil: dict):
    """Clé de tri : caméras probables d'abord, puis possibles, puis le reste ; ensuite par adresse (numériquement)."""
    rang = {"oui": 0, "possible": 1}.get(appareil.get("camera"), 2)
    return rang, tuple(int(o) for o in appareil["ip"].split("."))


def assembler(table_arp: dict, fabricants: dict, ports: dict, noms: dict, routeur: str, ip_locale: str, mac_locale: str = "") -> list:
    """Fabrique la liste finale à partir de ce que le sondage a relevé (fonction pure : c'est elle que les tests vérifient).
    `ports` = {ip: [ports ouverts]}, `noms` = {ip: nom DNS}. La passerelle elle-même est ajoutée (elle n'est jamais dans sa propre table ARP)."""
    table = dict(table_arp)
    if ip_locale and ip_locale not in table:
        table[ip_locale] = normaliser_mac(mac_locale)
    appareils = []
    for ip, mac in table.items():
        fabricant = fabricant_de(mac, fabricants)
        ouverts = sorted(ports.get(ip, []))
        appareils.append({
            "ip": ip, "mac": mac, "mac_aleatoire": mac_aleatoire(mac), "fabricant": fabricant,
            "nom": noms.get(ip, ""), "ports": ouverts, **classer(ip, mac, fabricant, ouverts, routeur, ip_locale),
        })
    return sorted(appareils, key=ordre_d_affichage)


# =============================================================================
# 5. Partie qui touche au réseau et au système
# =============================================================================
_fabricants = {"table": None, "complete": False, "lue_le": 0.0, "echec_le": 0.0}


def _lire_fichier(chemin: str) -> str:
    try:
        with open(chemin, encoding="utf-8", errors="replace") as f:
            return f.read()
    except OSError:
        return ""


def charger_fabricants(dossier_donnees: str, telecharger: bool = True) -> tuple:
    """Rend (table des fabricants, liste_complete). La liste complète vient du dossier de données (téléchargée au besoin,
    gardée 30 jours) ; sans elle, la liste réduite livrée avec la passerelle sert seule (fabricants de caméras)."""
    chemin = os.path.join(dossier_donnees, FICHIER_LISTE)
    maintenant = time.time()
    try:
        age = maintenant - os.path.getmtime(chemin)
    except OSError:
        age = None
    if telecharger and (age is None or age > DUREE_LISTE) and maintenant - _fabricants["echec_le"] > PAUSE_APRES_ECHEC:
        try:
            reponse = httpx.get(ADRESSE_LISTE, timeout=10.0, follow_redirects=True)
            reponse.raise_for_status()
            if len(lire_liste_fabricants(reponse.text)) < 1000:
                raise ValueError("liste trop courte")
            os.makedirs(dossier_donnees, exist_ok=True)
            with open(chemin + ".tmp", "w", encoding="utf-8") as f:
                f.write(reponse.text)
            os.replace(chemin + ".tmp", chemin)            # remplacement d'un coup : jamais de fichier à moitié écrit
            _fabricants["table"] = None
        except Exception as e:                             # pas d'Internet, site indisponible… : on fait sans
            journal.info("Liste des fabricants non téléchargée (%s) : liste réduite utilisée.", type(e).__name__)
            _fabricants["echec_le"] = maintenant
    if _fabricants["table"] is None or maintenant - _fabricants["lue_le"] > 600:
        table = lire_liste_fabricants(_lire_fichier(LISTE_EMBARQUEE))
        complete = lire_liste_fabricants(_lire_fichier(chemin))
        table.update(complete)
        _fabricants.update(table=table, complete=len(complete) >= 1000, lue_le=maintenant)
    return _fabricants["table"], _fabricants["complete"]


def _commande(arguments: list) -> str:
    """Lance une commande du système (liste d'arguments FIXE, jamais de texte venu de l'utilisateur) et rend sa sortie."""
    try:
        options = {"creationflags": 0x08000000} if sys.platform == "win32" else {}      # Windows : pas de fenêtre noire
        return subprocess.run(arguments, capture_output=True, timeout=10, text=True, errors="replace", **options).stdout
    except (OSError, subprocess.SubprocessError):
        return ""


def ip_locale() -> str:
    """Adresse IPv4 de ce PC sur son réseau. (La « connexion » UDP n'envoie rien : elle fait seulement choisir la carte réseau.)"""
    prise = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    try:
        prise.connect(("192.0.2.1", 9))
        return prise.getsockname()[0]
    except OSError as e:
        raise ErreurReseau("Recherche impossible : la passerelle n'a pas d'accès au réseau local.") from e
    finally:
        prise.close()


def _table_arp_du_systeme() -> dict:
    if sys.platform == "win32":
        return lire_table_arp(_commande(["arp", "-a"]))
    return lire_table_arp(_lire_fichier("/proc/net/arp") or _commande(["arp", "-an"]))


def _routeur_du_systeme() -> str:
    if sys.platform == "win32":
        return lire_routeur(_commande(["route", "print", "0.0.0.0"]))
    return lire_routeur(_lire_fichier("/proc/net/route") or _commande(["route", "-n", "get", "default"]))


def _reveiller(adresses: list) -> None:
    """Envoie un petit paquet UDP (port 9, « à jeter ») à chaque adresse : pour l'envoyer, le système doit d'abord
    demander l'adresse MAC de l'appareil, et c'est cette réponse qui remplit la table ARP. Deux passes, par paquets de 32
    (tout envoyer d'un coup fait perdre des réponses)."""
    prise = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    try:
        for _ in range(2):
            for debut in range(0, len(adresses), 32):
                for ip in adresses[debut:debut + 32]:
                    try:
                        prise.sendto(b"vigie", (ip, 9))
                    except OSError:
                        pass
                time.sleep(0.15)
    finally:
        prise.close()


def _port_ouvert(ip: str, port: int) -> bool:
    try:
        with socket.create_connection((ip, port), timeout=0.6):
            return True
    except OSError:
        return False


def _nom_dns(ip: str) -> str:
    try:
        nom = socket.gethostbyaddr(ip)[0]
    except OSError:
        return ""
    return "" if nom == ip else nom


def sonder(dossier_donnees: str) -> dict:
    """Sonde le réseau local de la passerelle (10 secondes environ) et rend
    {reseau, ip_locale, routeur, liste_complete, appareils: [{ip, mac, mac_aleatoire, fabricant, marque, nom, ports, type, camera}]}."""
    locale = ip_locale()
    if not ipaddress.IPv4Address(locale).is_private:
        # Garde-fou : on ne sonde jamais des adresses publiques (PC relié directement à Internet)
        raise ErreurReseau("Recherche refusée : la passerelle n'est pas sur un réseau local privé.")
    routeur = _routeur_du_systeme()
    fabricants, complete = charger_fabricants(dossier_donnees)
    _reveiller(adresses_du_reseau(locale))
    time.sleep(1.0)                                         # le temps que les dernières réponses arrivent
    prefixe = locale.rsplit(".", 1)[0] + "."
    table = {ip: mac for ip, mac in _table_arp_du_systeme().items() if ip.startswith(prefixe) and ip != locale}

    ports, noms = {ip: [] for ip in table}, {}
    # (pas de « with » : il attendrait la fin des recherches de nom trop longues ; on les abandonne après 8 secondes)
    taches = ThreadPoolExecutor(max_workers=48)
    try:
        essais = {taches.submit(_port_ouvert, ip, port): (ip, port) for ip in table for port in PORTS}
        recherches = {taches.submit(_nom_dns, ip): ip for ip in list(table) + [locale]}
        wait(list(essais) + list(recherches), timeout=8)    # un nom DNS introuvable peut être long : on n'attend pas plus
        for tache, (ip, port) in essais.items():
            if tache.done() and not tache.cancelled() and tache.result():
                ports[ip].append(port)
        for tache, ip in recherches.items():
            if tache.done() and not tache.cancelled():
                noms[ip] = tache.result()
    finally:
        taches.shutdown(wait=False, cancel_futures=True)

    # Adresse MAC de ce PC : uuid.getnode() la lit sur une carte réseau ; s'il n'y arrive pas il en invente une (bit de
    # multidiffusion posé), qu'on n'affiche pas.
    mac_locale = "-".join(f"{(uuid.getnode() >> decalage) & 0xFF:02X}" for decalage in range(40, -8, -8))
    if not mac_d_appareil(mac_locale):
        mac_locale = ""
    return {
        "reseau": prefixe + "0/24", "ip_locale": locale, "routeur": routeur, "liste_complete": complete,
        "appareils": assembler(table, fabricants, ports, noms, routeur, locale, mac_locale),
    }
