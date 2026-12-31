# =============================================================================
# Vigie — protocoles de caméras et fabricants connus (logique PURE, sans réseau)
# =============================================================================
# Pour un développeur WinDev : ce module est un « référentiel » + une procédure
# globale. Il sait transformer la fiche d'une caméra (protocole, hôte, port,
# chemin, identifiants) en l'ADRESSE que le lecteur vidéo doit ouvrir.
# Rien ici ne touche au réseau : tout est testable hors connexion
# (tests/test_protocoles.py).
# =============================================================================
import re
from urllib.parse import quote, urlsplit, urlunsplit

# -----------------------------------------------------------------------------
# Liste FINIE des protocoles proposés dans la liste déroulante du formulaire.
#   code        : valeur enregistrée dans la fiche de la caméra
#   nom         : libellé affiché
#   port        : port proposé par défaut (None = sans objet)
#   champs      : champs du formulaire utiles pour ce protocole
#   aide        : phrase d'aide affichée sous la liste
# -----------------------------------------------------------------------------
PROTOCOLES = [
    {"code": "rtsp", "nom": "RTSP — caméras IP et enregistreurs (le plus courant)", "port": 554,
     "champs": ["hote", "port", "chemin", "identifiants"],
     "aide": "Protocole de presque toutes les caméras IP. Choisissez le fabricant pour pré-remplir le chemin."},
    {"code": "onvif", "nom": "ONVIF — la caméra indique elle-même son flux", "port": 80,
     "champs": ["hote", "port", "identifiants"],
     "aide": "La passerelle interroge la caméra (norme ONVIF) et retrouve seule l'adresse du flux vidéo."},
    {"code": "rtsps", "nom": "RTSPS — RTSP chiffré", "port": 322,
     "champs": ["hote", "port", "chemin", "identifiants"],
     "aide": "Comme RTSP, mais chiffré (caméras récentes)."},
    {"code": "mjpeg", "nom": "HTTP MJPEG — suite d'images par le web", "port": 80,
     "champs": ["hote", "port", "chemin", "identifiants", "securise"],
     "aide": "Anciennes caméras et webcams réseau : la vidéo est une suite d'images JPEG."},
    {"code": "instantane", "nom": "HTTP image fixe — photo JPEG relue en boucle", "port": 80,
     "champs": ["hote", "port", "chemin", "identifiants", "securise"],
     "aide": "La caméra ne donne qu'une photo : la passerelle la relit deux fois par seconde."},
    {"code": "hls", "nom": "HLS — flux web (.m3u8)", "port": 443,
     "champs": ["hote", "port", "chemin", "identifiants", "securise"],
     "aide": "Flux diffusé par un serveur vidéo ou un service en ligne (adresse en .m3u8)."},
    {"code": "rtmp", "nom": "RTMP — flux poussé vers un serveur", "port": 1935,
     "champs": ["hote", "port", "chemin", "identifiants"],
     "aide": "Flux relayé par un serveur RTMP (encodeurs, caméras de diffusion)."},
    {"code": "usb", "nom": "Webcam / caméra USB branchée sur la passerelle", "port": None,
     "champs": ["numero"],
     "aide": "Caméra branchée sur le PC de la passerelle : 0 = première caméra, 1 = deuxième…"},
    {"code": "telephone", "nom": "Téléphone — utiliser un téléphone comme caméra", "port": None,
     "champs": [],
     "aide": "Le téléphone filme avec l'application Vigie (mode caméra) et envoie les images à la passerelle. Un code de liaison est fourni après l'enregistrement."},
    {"code": "tuya", "nom": "Tuya / Smart Life — caméras Wi-Fi vendues avec l'application Smart Life ou Tuya Smart", "port": None,
     "champs": ["tuya"],
     "aide": "Ces caméras n'ont pas de flux local : la passerelle demande le flux au service officiel de Tuya (par Internet). Il faut un projet gratuit sur la plateforme développeur Tuya, relié à votre compte Smart Life."},
    {"code": "fichier", "nom": "Fichier vidéo (essai sans caméra)", "port": None,
     "champs": ["fichier"],
     "aide": "Vidéo déposée dans le dossier « videos » des données de la passerelle : pratique pour essayer les détections."},
    {"code": "url", "nom": "Adresse complète (autre protocole : SRT, UDP, RTP…)", "port": None,
     "champs": ["url", "identifiants"],
     "aide": "Collez l'adresse complète du flux telle que la donne le fabricant."},
]

CODES_PROTOCOLES = {p["code"] for p in PROTOCOLES}

# Schémas acceptés pour une « adresse complète ». « file: » est volontairement
# absent : la passerelle ne doit pas pouvoir lire un fichier quelconque du disque.
SCHEMAS_ACCEPTES = {"rtsp", "rtsps", "rtmp", "rtmps", "http", "https", "udp", "rtp", "srt", "mms", "mmsh"}

# -----------------------------------------------------------------------------
# Fabricants connus : SUGGESTIONS de saisie (le champ reste libre).
# Choisir un fabricant pré-remplit le port et le chemin du flux principal ;
# « secondaire » est le flux allégé (plus fluide sur un petit PC).
# La liste (une soixantaine de marques des trois continents) est dans catalogue.py.
# -----------------------------------------------------------------------------
from catalogue import CONSEILS, FABRICANTS  # noqa: E402,F401 — réexportés : le reste du programme les lit ici


# Texte affiché à la place d'une adresse pour une caméra « téléphone » (il n'y a pas d'adresse à ouvrir)
LIBELLE_TELEPHONE = "Téléphone (application Vigie)"


class ErreurCamera(ValueError):
    """Fiche de caméra incomplète ou incorrecte : le message est en français, affichable tel quel."""


def hote_propre(hote: str) -> str:
    """Nettoie l'hôte saisi : espaces, schéma collé par erreur (« rtsp://192.168.1.10 »), barre finale."""
    h = (hote or "").strip()
    if "://" in h:
        h = h.split("://", 1)[1]
    h = h.split("/", 1)[0]
    # Une adresse IPv6 nue (2001:db8::1) doit être entourée de crochets dans une URL
    if h.count(":") > 1 and not h.startswith("["):
        h = f"[{h}]"
    return h


def _identifiants(utilisateur: str, mot_de_passe: str) -> str:
    """Partie « utilisateur:motdepasse@ » d'une adresse, avec les caractères spéciaux encodés
    (un mot de passe contenant « @ » ou « / » casserait l'adresse sinon). Vide si aucun utilisateur."""
    if not utilisateur:
        return ""
    u = quote(utilisateur, safe="")
    if mot_de_passe:
        return f"{u}:{quote(mot_de_passe, safe='')}@"
    return f"{u}@"


def _chemin_propre(chemin: str) -> str:
    """Le chemin commence toujours par « / »."""
    c = (chemin or "").strip()
    return c if c.startswith("/") else f"/{c}"


def _remplir_chemin(chemin: str, utilisateur: str, mot_de_passe: str) -> str:
    """Certaines caméras (XMEye, iCSee…) veulent les identifiants DANS le chemin : les jokers {utilisateur} et
    {mot_de_passe} du chemin sont remplacés par ceux de la fiche (caractères spéciaux encodés)."""
    return chemin.replace("{utilisateur}", quote(utilisateur, safe="")).replace("{mot_de_passe}", quote(mot_de_passe, safe=""))


def construire_adresse(camera: dict, avec_identifiants: bool = True):
    """Rend ce que le lecteur vidéo doit ouvrir pour cette caméra :
       - un ENTIER pour une webcam USB (numéro du périphérique) ;
       - sinon une adresse (texte).
    `avec_identifiants=False` : adresse sans utilisateur ni mot de passe (affichage, image fixe HTTP).
    Lève ErreurCamera (message en français) si la fiche est incomplète."""
    protocole = camera.get("protocole") or ""
    if protocole not in CODES_PROTOCOLES:
        raise ErreurCamera("Protocole inconnu : choisissez-en un dans la liste.")

    # --- Webcam USB : un simple numéro ---
    if protocole == "usb":
        try:
            numero = int(str(camera.get("chemin") or "0").strip() or "0")
        except ValueError:
            raise ErreurCamera("Le numéro de la webcam doit être un nombre entier (0, 1, 2…).") from None
        if not 0 <= numero <= 63:
            raise ErreurCamera("Le numéro de la webcam doit être compris entre 0 et 63.")
        return numero

    # --- Téléphone : aucune adresse à ouvrir, c'est le téléphone qui ENVOIE ses images à la passerelle ---
    if protocole == "telephone":
        return LIBELLE_TELEPHONE

    # --- Tuya / Smart Life : aucune adresse fixe, le flux est demandé au service Tuya à chaque connexion (voir tuya.py) ---
    if protocole == "tuya":
        if not (camera.get("hote") or "").strip():
            raise ErreurCamera("Tuya : choisissez le centre de données de votre compte.")
        appareil = (camera.get("chemin") or "").strip()
        if not appareil.isalnum():
            raise ErreurCamera("Tuya : indiquez l'identifiant de l'appareil (« Device ID », lettres et chiffres seulement).")
        if not (camera.get("utilisateur") or "").strip():
            raise ErreurCamera("Tuya : indiquez l'« Access ID » du projet.")
        return f"Tuya (appareil {appareil[:4]}…{appareil[-4:]})"

    # --- Fichier vidéo : seulement un NOM de fichier (le dossier est imposé par la passerelle) ---
    if protocole == "fichier":
        nom = (camera.get("chemin") or "").strip()
        if not nom:
            raise ErreurCamera("Indiquez le nom du fichier vidéo (déposé dans le dossier « videos »).")
        if "/" in nom or "\\" in nom or nom.startswith("."):
            raise ErreurCamera("Indiquez seulement le NOM du fichier, sans dossier.")
        return nom

    ident = _identifiants(camera.get("utilisateur") or "", camera.get("mot_de_passe") or "") if avec_identifiants else ""

    # --- Adresse complète collée par l'utilisateur ---
    if protocole == "url":
        url = (camera.get("url") or "").strip()
        morceaux = urlsplit(url)
        if morceaux.scheme.lower() not in SCHEMAS_ACCEPTES or not morceaux.netloc:
            raise ErreurCamera("Adresse incorrecte : elle doit commencer par rtsp://, http://, https://, rtmp://, srt://, udp:// ou rtp://.")
        hote_port = morceaux.netloc.rsplit("@", 1)[-1]          # l'adresse sans identifiants collés
        deja = morceaux.netloc.rsplit("@", 1)[0] + "@" if "@" in morceaux.netloc else ""
        if not avec_identifiants:
            prefixe = ""
        else:
            prefixe = ident or deja                              # les champs du formulaire priment sur ceux collés dans l'adresse
        return urlunsplit((morceaux.scheme, prefixe + hote_port, morceaux.path, morceaux.query, ""))

    # --- Protocoles « hôte + port + chemin » ---
    hote = hote_propre(camera.get("hote") or "")
    if not hote:
        raise ErreurCamera("Indiquez l'adresse de la caméra (ex. 192.168.1.64).")
    port = camera.get("port")
    try:
        port = int(port) if port not in (None, "") else None
    except (TypeError, ValueError):
        raise ErreurCamera("Le port doit être un nombre (ex. 554).") from None
    if port is not None and not 1 <= port <= 65535:
        raise ErreurCamera("Le port doit être compris entre 1 et 65535.")

    if protocole == "onvif":
        # ONVIF n'est pas un flux : c'est le service qui DONNE l'adresse du flux (voir onvif.py)
        return f"http://{hote}:{port or 80}/onvif/device_service"

    if protocole in ("mjpeg", "instantane", "hls"):
        schema = "https" if camera.get("securise") else "http"
    else:
        schema = protocole                                       # rtsp, rtsps, rtmp
    partie_port = f":{port}" if port else ""
    chemin = _chemin_propre(camera.get("chemin") or "")
    if "{" in chemin:
        # Sans identifiants demandés (affichage, image fixe) : le mot de passe du chemin est remplacé par des points
        chemin = _remplir_chemin(chemin, camera.get("utilisateur") or "", (camera.get("mot_de_passe") or "") if avec_identifiants else "••••")
    return f"{schema}://{ident}{hote}{partie_port}{chemin}"


# « password=secret_channel=1 » (XMEye) ou « pwd=secret&… » : la valeur s'arrête à « _channel= », à « & » ou à la fin
_MOT_DE_PASSE_DANS_CHEMIN = re.compile(r"(?i)(?<![a-z])(password|passwd|pwd)=.*?(?=_channel=|&|$)")


def masquer(adresse) -> str:
    """Adresse AFFICHABLE : le mot de passe est remplacé par « •••• ». Ne jamais afficher ni journaliser l'adresse réelle."""
    if not isinstance(adresse, str):
        return f"Webcam n° {adresse}"
    if "://" not in adresse:
        return adresse                                           # webcam, nom de fichier, libellé « téléphone » : rien à masquer
    schema, reste = adresse.split("://", 1)
    autorite, barre, suite = reste.partition("/")
    if "@" in autorite:
        ident, hote = autorite.rsplit("@", 1)
        utilisateur = ident.split(":", 1)[0]
        autorite = f"{utilisateur}:••••@{hote}" if ":" in ident else f"{utilisateur}@{hote}"
    # Mot de passe écrit DANS le chemin ou les paramètres (« password=…_channel=1 », « &pwd=… ») : masqué lui aussi
    suite = _MOT_DE_PASSE_DANS_CHEMIN.sub(lambda m: f"{m.group(1)}=••••", suite)
    return f"{schema}://{autorite}{barre}{suite}"


def decomposer_flux(uri: str) -> dict:
    """Découpe l'adresse de flux rendue par une caméra ONVIF (« rtsp://192.168.1.64:554/Streaming/Channels/101?… »)
    en champs de fiche : protocole, hôte, port, chemin. Les identifiants éventuels sont retirés."""
    m = urlsplit(uri.strip())
    schema = m.scheme.lower()
    if schema not in ("rtsp", "rtsps") or not m.hostname:
        raise ErreurCamera("La caméra a rendu une adresse de flux inattendue.")
    chemin = m.path or "/"
    if m.query:
        chemin += f"?{m.query}"
    return {"protocole": schema, "hote": m.hostname, "port": m.port or (554 if schema == "rtsp" else 322), "chemin": chemin}
