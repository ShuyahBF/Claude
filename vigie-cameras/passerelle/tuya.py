# =============================================================================
# Vigie — caméras Tuya / Smart Life : le flux demandé au service OFFICIEL de Tuya
# =============================================================================
# Beaucoup de caméras bon marché (« WIFI CAMERA », « Smart Camera »…) sont des
# caméras Tuya : elles n'ouvrent aucun flux sur le réseau local. Tuya publie une
# interface officielle (« Tuya Cloud OpenAPI ») qui DONNE une adresse de flux
# temporaire. Ce module fait trois choses :
#   1. signer()        : calcule la signature exigée par Tuya (logique PURE, testée
#                        avec les exemples officiels de la documentation Tuya) ;
#   2. Client.jeton()  : demande un jeton d'accès (valable 2 heures environ) ;
#   3. adresse_flux()  : demande l'adresse du flux vidéo de la caméra.
#
# Pour un développeur WinDev : l'équivalent d'un appel REST signé (HMAC-SHA256),
# comme RESTEnvoie avec des en-têtes calculés.
#
# Dans la fiche de la caméra (protocole « tuya ») :
#   hote          = centre de données Tuya du compte (liste finie ci-dessous)
#   chemin        = identifiant de l'appareil (« Device ID »)
#   utilisateur   = « Access ID » du projet Tuya
#   mot_de_passe  = « Access Secret » du projet Tuya (jamais réaffiché, jamais journalisé)
#
# HONNÊTETÉ : la signature est vérifiée par les exemples officiels ; la demande de
# flux suit la documentation Tuya mais n'a pas été essayée sur un vrai compte.
# =============================================================================
import hashlib
import hmac
import json
import time
from urllib.parse import parse_qsl, urlsplit

import httpx

# Centres de données officiels : le projet Tuya et le compte Smart Life doivent être dans le MÊME.
# Liste FINIE : la passerelle n'appelle jamais une autre adresse (pas d'adresse libre saisie par l'utilisateur).
CENTRES = [
    {"hote": "openapi.tuyaeu.com", "nom": "Europe centrale (Afrique, Europe)"},
    {"hote": "openapi-weaz.tuyaeu.com", "nom": "Europe de l'Ouest"},
    {"hote": "openapi.tuyaus.com", "nom": "Amérique de l'Ouest"},
    {"hote": "openapi-ueaz.tuyaus.com", "nom": "Amérique de l'Est"},
    {"hote": "openapi.tuyain.com", "nom": "Inde"},
    {"hote": "openapi.tuyacn.com", "nom": "Chine"},
    {"hote": "openapi-sg.iotbing.com", "nom": "Singapour"},
]
HOTES = {c["hote"] for c in CENTRES}

LIBELLE = "Tuya / Smart Life (flux demandé au service Tuya)"


class ErreurTuya(Exception):
    """Échec côté Tuya : le message est une phrase française affichable telle quelle (jamais de secret dedans)."""


def _adresse_canonique(chemin: str) -> str:
    """Chemin + paramètres triés par nom (exigé par Tuya) : « /a?b=2&a=1 » → « /a?a=1&b=2 »."""
    m = urlsplit(chemin)
    parametres = sorted(parse_qsl(m.query, keep_blank_values=True))
    return m.path + ("?" + "&".join(f"{k}={v}" for k, v in parametres) if parametres else "")


def signer(identifiant: str, secret: str, t: str, methode: str, chemin: str, corps: bytes = b"",
           jeton: str = "", nonce: str = "", entetes_signes: dict = None) -> str:
    """Signature Tuya (version en vigueur depuis le 30/06/2021), en hexadécimal MAJUSCULE.
       texte à signer = MÉTHODE \\n SHA-256 du corps \\n en-têtes signés \\n adresse canonique
       signature      = HMAC-SHA256( identifiant + jeton + t + nonce + texte à signer , secret )
    `jeton` est vide pour la demande de jeton elle-même."""
    lignes_entetes = "".join(f"{k}:{v}\n" for k, v in (entetes_signes or {}).items())
    texte = f"{methode.upper()}\n{hashlib.sha256(corps).hexdigest()}\n{lignes_entetes}\n{_adresse_canonique(chemin)}"
    message = f"{identifiant}{jeton}{t}{nonce}{texte}"
    return hmac.new(secret.encode("utf-8"), message.encode("utf-8"), hashlib.sha256).hexdigest().upper()


class Client:
    """Un client par fiche de caméra. `transport` n'est fourni que par les tests (faux service Tuya, aucun réseau)."""

    def __init__(self, hote: str, identifiant: str, secret: str, transport=None, delai: float = 10.0):
        if hote not in HOTES:
            raise ErreurTuya("Centre de données Tuya inconnu : choisissez-le dans la liste.")
        if not identifiant or not secret:
            raise ErreurTuya("Tuya : indiquez l'« Access ID » et l'« Access Secret » du projet (plateforme développeur Tuya).")
        self._base = f"https://{hote}"
        self._identifiant, self._secret = identifiant.strip(), secret.strip()
        self._http = httpx.Client(timeout=delai, transport=transport)
        self._jeton, self._uid, self._expire = "", "", 0.0

    def fermer(self):
        self._http.close()

    def _appeler(self, methode: str, chemin: str, corps: dict = None, avec_jeton: bool = True) -> dict:
        """Envoie UNE demande signée et rend son champ « result ». Traduit tout refus en français."""
        donnees = json.dumps(corps, separators=(",", ":")).encode("utf-8") if corps is not None else b""
        t = str(int(time.time() * 1000))
        jeton = self.jeton() if avec_jeton else ""
        entetes = {"client_id": self._identifiant, "t": t, "sign_method": "HMAC-SHA256",
                   "sign": signer(self._identifiant, self._secret, t, methode, chemin, donnees, jeton)}
        if jeton:
            entetes["access_token"] = jeton
        if donnees:
            entetes["Content-Type"] = "application/json"
        try:
            reponse = self._http.request(methode, self._base + chemin, content=donnees or None, headers=entetes)
            contenu = reponse.json()
        except httpx.TimeoutException as e:
            raise ErreurTuya("Le service Tuya ne répond pas (délai dépassé) : vérifiez l'accès Internet de la passerelle.") from e
        except (httpx.HTTPError, ValueError) as e:
            raise ErreurTuya("Service Tuya injoignable : vérifiez l'accès Internet de la passerelle.") from e
        if not isinstance(contenu, dict) or not contenu.get("success"):
            raise ErreurTuya(_motif(contenu if isinstance(contenu, dict) else {}))
        return contenu.get("result")

    def jeton(self) -> str:
        """Jeton d'accès, redemandé une minute avant sa fin de validité."""
        if not self._jeton or time.time() > self._expire - 60:
            r = self._appeler("GET", "/v1.0/token?grant_type=1", avec_jeton=False) or {}
            if not r.get("access_token"):
                raise ErreurTuya("Tuya n'a pas donné de jeton d'accès : vérifiez l'« Access ID » et l'« Access Secret ».")
            self._jeton, self._uid = r["access_token"], str(r.get("uid") or "")
            self._expire = time.time() + float(r.get("expire_time") or 7200)
        return self._jeton

    def adresse_flux(self, appareil: str) -> str:
        """Adresse TEMPORAIRE du flux vidéo de l'appareil (RTSP d'abord, HLS sinon). À redemander à chaque connexion."""
        appareil = (appareil or "").strip()
        if not appareil.isalnum():
            raise ErreurTuya("Tuya : indiquez l'identifiant de l'appareil (« Device ID », lettres et chiffres seulement).")
        self.jeton()
        # Chemin de la documentation officielle (avec l'utilisateur du projet), puis chemin court en secours
        chemins = [f"/v1.0/devices/{appareil}/stream/actions/allocate"]
        if self._uid:
            chemins.insert(0, f"/v1.0/users/{self._uid}/devices/{appareil}/stream/actions/allocate")
        dernier = None
        for type_flux in ("rtsp", "hls"):
            for chemin in chemins:
                try:
                    adresse = (self._appeler("POST", chemin, {"type": type_flux}) or {}).get("url") or ""
                except ErreurTuya as e:
                    dernier = e
                    continue
                if adresse.split("://", 1)[0].lower() in ("rtsp", "rtsps", "http", "https"):
                    return adresse
        raise dernier or ErreurTuya("Tuya n'a donné aucune adresse de flux pour cet appareil.")


# Codes de refus les plus courants de Tuya → phrase utile (les autres : le code seul, jamais le message brut anglais)
_MOTIFS = {
    1004: "signature refusée : vérifiez l'« Access Secret » du projet.",
    1010: "jeton refusé : réessayez dans un instant.",
    1106: "accès refusé : reliez le compte Smart Life au projet (« Link Tuya App Account ») et vérifiez le centre de données.",
    2001: "la caméra est hors ligne (éteinte ou sans Wi-Fi).",
    28841101: "service non activé : dans le projet Tuya, autorisez le service « IoT Video Live Stream ».",
    28841105: "service non activé : dans le projet Tuya, autorisez le service « IoT Video Live Stream ».",
}


def _motif(contenu: dict) -> str:
    """Phrase française du refus. Le code de Tuya est toujours cité (utile pour chercher dans sa documentation) ;
    le message anglais brut n'est jamais recopié."""
    code = contenu.get("code")
    if not code:
        return "Tuya : réponse inattendue du service."
    return "Tuya : " + _MOTIFS.get(code, "demande refusée.") + f" (code Tuya {code})"


def adresse_flux(camera: dict, transport=None) -> str:
    """Raccourci utilisé par flux.py : fiche de caméra → adresse temporaire du flux."""
    client = Client((camera.get("hote") or "").strip(), camera.get("utilisateur") or "", camera.get("mot_de_passe") or "", transport)
    try:
        return client.adresse_flux(camera.get("chemin") or "")
    finally:
        client.fermer()
