# =============================================================================
# Vigie — PILOTAGE des caméras motorisées (orientation et zoom)
# =============================================================================
# Pour un développeur WinDev : une « classe de base » et ses variantes. Quel que
# soit le fabricant, l'écran n'envoie que quatre ordres :
#     bouger(pan, tilt, zoom)   pan : -1 gauche … +1 droite ; tilt : -1 bas … +1 haut ; zoom : -1 … +1
#     arreter()
#     positions()               positions mémorisées dans la caméra (ONVIF seulement)
#     aller(position)
# Chaque fabricant a sa façon de les recevoir ; ce module traduit :
#     onvif      la NORME, comprise par la plupart des caméras motorisées (voir onvif.py)
#     hikvision  interface « ISAPI »   (Hikvision, HiLook, HiWatch, Annke, LTS, Safire, ABUS, Epcom, Prama)
#     dahua      interface « CGI »     (Dahua, Amcrest, Lorex, CP Plus, Intelbras, IC Realtime)
#     axis       interface « VAPIX »   (Axis)
#     foscam     interface « CGI »     (Foscam)
# La fonction `ordres` est PURE (aucun réseau) : elle fabrique les demandes HTTP,
# et c'est elle que les tests vérifient.
#
# HONNÊTETÉ : ces ordres suivent la documentation publique des fabricants ; ils
# n'ont pas été essayés sur de vraies caméras depuis cet environnement.
# =============================================================================
from urllib.parse import quote

import httpx

import onvif

# Liste FINIE proposée dans la liste déroulante « Pilotage » du formulaire
TYPES = [
    {"code": "", "nom": "Aucun (caméra fixe)", "port": None,
     "aide": "La caméra ne bouge pas, ou vous ne souhaitez pas la piloter depuis Vigie."},
    {"code": "onvif", "nom": "ONVIF — la norme (la plupart des caméras motorisées)", "port": None,
     "aide": "À essayer en premier. Port laissé vide : Vigie le cherche seule (80, 2020, 8000, 8899…). ONVIF doit être activé dans la caméra."},
    {"code": "hikvision", "nom": "Hikvision ISAPI (Hikvision, HiLook, Annke, LTS, Safire, ABUS…)", "port": 80,
     "aide": "Interface propre à Hikvision et aux marques qui revendent son matériel. Port de la page web de la caméra."},
    {"code": "dahua", "nom": "Dahua CGI (Dahua, Amcrest, Lorex, CP Plus, Intelbras…)", "port": 80,
     "aide": "Interface propre à Dahua et aux marques qui revendent son matériel. Port de la page web de la caméra."},
    {"code": "axis", "nom": "Axis VAPIX", "port": 80,
     "aide": "Interface propre aux caméras Axis. Port de la page web de la caméra."},
    {"code": "foscam", "nom": "Foscam CGI", "port": 88,
     "aide": "Interface propre aux caméras Foscam (port 88 en général)."},
]
CODES = {t["code"] for t in TYPES}
PORTS = {t["code"]: t["port"] for t in TYPES}

# Protocoles de flux qui ont une ADRESSE de caméra sur le réseau local : les seuls qu'on peut piloter
PROTOCOLES_PILOTABLES = ("rtsp", "rtsps", "onvif", "mjpeg", "instantane", "hls")


class ErreurPilotage(Exception):
    """Pilotage impossible : phrase française affichable telle quelle (jamais d'adresse ni de mot de passe dedans)."""


def _sens(valeur: float) -> int:
    """-1, 0 ou +1 selon le signe (les interfaces par « direction » n'ont pas de vitesse fine)."""
    return (valeur > 0.05) - (valeur < -0.05)


def ordres(type_: str, pan: float, tilt: float, zoom: float, utilisateur: str = "", mot_de_passe: str = "", precedent: dict = None) -> list:
    """Traduit un ordre en demandes HTTP : liste de (méthode, chemin, corps). pan = tilt = zoom = 0 signifie ARRÊT.
    `precedent` = le dernier mouvement lancé {pan, tilt, zoom} : certaines interfaces (Dahua) exigent de le nommer pour l'arrêter."""
    arret = not (_sens(pan) or _sens(tilt) or _sens(zoom))

    if type_ == "hikvision":
        # Vitesses de -100 à 100 ; l'arrêt est le même ordre avec des zéros
        corps = ('<?xml version="1.0" encoding="UTF-8"?><PTZData>'
                 f"<pan>{round(pan * 60)}</pan><tilt>{round(tilt * 60)}</tilt><zoom>{round(zoom * 60)}</zoom></PTZData>")
        return [("PUT", "/ISAPI/PTZCtrl/channels/1/continuous", corps)]

    if type_ == "axis":
        return [("GET", f"/axis-cgi/com/ptz.cgi?continuouspantiltmove={round(pan * 50)},{round(tilt * 50)}&continuouszoommove={round(zoom * 50)}", "")]

    if type_ == "dahua":
        def code(p, t, z):
            if z:
                return "ZoomTele" if z > 0 else "ZoomWide"
            return {(0, 1): "Up", (0, -1): "Down", (-1, 0): "Left", (1, 0): "Right",
                    (-1, 1): "LeftUp", (1, 1): "RightUp", (-1, -1): "LeftDown", (1, -1): "RightDown"}.get((p, t), "")
        if arret:
            avant = precedent or {}
            c = code(_sens(avant.get("pan", 0)), _sens(avant.get("tilt", 0)), _sens(avant.get("zoom", 0))) or "Up"
            return [("GET", f"/cgi-bin/ptz.cgi?action=stop&channel=1&code={c}&arg1=0&arg2=0&arg3=0", "")]
        return [("GET", f"/cgi-bin/ptz.cgi?action=start&channel=1&code={code(_sens(pan), _sens(tilt), _sens(zoom))}&arg1=4&arg2=4&arg3=0", "")]

    if type_ == "foscam":
        # Foscam attend les identifiants DANS l'adresse : elle ne doit donc jamais être affichée ni journalisée
        fin = f"&usr={quote(utilisateur, safe='')}&pwd={quote(mot_de_passe, safe='')}"
        def cgi(commande):
            return ("GET", f"/cgi-bin/CGIProxy.fcgi?cmd={commande}{fin}", "")
        if arret:
            return [cgi("ptzStopRun"), cgi("zoomStop")]
        if _sens(zoom):
            return [cgi("zoomIn" if zoom > 0 else "zoomOut")]
        nom = {(0, 1): "ptzMoveUp", (0, -1): "ptzMoveDown", (-1, 0): "ptzMoveLeft", (1, 0): "ptzMoveRight",
               (-1, 1): "ptzMoveTopLeft", (1, 1): "ptzMoveTopRight", (-1, -1): "ptzMoveBottomLeft", (1, -1): "ptzMoveBottomRight"}[(_sens(pan), _sens(tilt))]
        return [cgi(nom)]

    raise ErreurPilotage("Type de pilotage inconnu : choisissez-le dans la liste.")


class PiloteHttp:
    """Pilotage par l'interface web propre à un fabricant (hikvision, dahua, axis, foscam)."""

    def __init__(self, type_: str, hote: str, port: int, utilisateur: str = "", mot_de_passe: str = "", delai: float = 5.0, transport=None):
        self.type, self.utilisateur, self.mot_de_passe = type_, utilisateur, mot_de_passe
        self._base = f"http://{hote}:{int(port)}"
        # Hikvision, Dahua et Axis demandent l'identification HTTP « Digest » ; Foscam lit les identifiants dans l'adresse
        identification = httpx.DigestAuth(utilisateur, mot_de_passe) if utilisateur and type_ != "foscam" else None
        self._client = httpx.Client(timeout=delai, auth=identification, transport=transport)
        self._precedent = {}

    def fermer(self):
        self._client.close()

    def _envoyer(self, liste: list):
        for methode, chemin, corps in liste:
            try:
                reponse = self._client.request(methode, self._base + chemin, content=corps.encode("utf-8") if corps else None,
                                               headers={"Content-Type": "application/xml"} if corps else None)
            except httpx.TimeoutException:
                raise ErreurPilotage("La caméra ne répond pas à l'ordre de pilotage (délai dépassé) : vérifiez le port de pilotage.") from None
            except httpx.HTTPError:
                # (« from None » : le détail technique contient l'adresse, donc parfois le mot de passe — il n'est pas gardé)
                raise ErreurPilotage("Caméra injoignable pour le pilotage : vérifiez l'adresse et le port de pilotage.") from None
            if reponse.status_code in (401, 403):
                raise ErreurPilotage("La caméra refuse l'identifiant ou le mot de passe pour le pilotage.")
            if reponse.status_code == 404:
                raise ErreurPilotage("Cette caméra ne connaît pas cette interface de pilotage : essayez « ONVIF » ou un autre type.")
            if reponse.status_code >= 400:
                raise ErreurPilotage(f"La caméra a refusé l'ordre de pilotage (erreur {reponse.status_code}) : caméra fixe, ou type de pilotage inadapté.")
            # Foscam répond 200 même en cas de refus : le résultat est dans le texte (« <result>0</result> » = accepté)
            if self.type == "foscam" and "<result>" in reponse.text and "<result>0</result>" not in reponse.text:
                raise ErreurPilotage("La caméra Foscam a refusé l'ordre : vérifiez l'identifiant et le mot de passe.")

    def preparer(self):
        """Vérifie que l'interface répond SANS bouger la caméra : un ordre d'arrêt est sans effet sur une caméra immobile."""
        self.arreter()

    def bouger(self, pan: float, tilt: float, zoom: float):
        self._envoyer(ordres(self.type, pan, tilt, zoom, self.utilisateur, self.mot_de_passe))
        self._precedent = {"pan": pan, "tilt": tilt, "zoom": zoom}

    def arreter(self):
        self._envoyer(ordres(self.type, 0, 0, 0, self.utilisateur, self.mot_de_passe, self._precedent))
        self._precedent = {}

    def positions(self) -> list:
        return []                                                  # positions mémorisées : par ONVIF seulement

    def aller(self, position: str):
        raise ErreurPilotage("Les positions mémorisées ne sont disponibles qu'avec le pilotage ONVIF.")


class PiloteOnvif:
    """Habille onvif.Pilote pour rendre les mêmes erreurs que les autres pilotes."""

    def __init__(self, hote: str, port: int, utilisateur: str = "", mot_de_passe: str = ""):
        self._pilote = onvif.Pilote(hote, port, utilisateur, mot_de_passe)

    def fermer(self):
        self._pilote.fermer()

    def _faire(self, action, *arguments):
        try:
            return action(*arguments)
        except onvif.ErreurOnvif as e:
            raise ErreurPilotage(str(e)) from e

    def preparer(self):
        self._faire(self._pilote.preparer)

    def bouger(self, pan, tilt, zoom):
        # ONVIF accepte une vitesse de -1 à 1 : demi-vitesse, plus facile à doser à l'écran
        self._faire(self._pilote.bouger, pan * 0.5, tilt * 0.5, zoom * 0.5)

    def arreter(self):
        self._faire(self._pilote.arreter)

    def positions(self) -> list:
        return self._faire(self._pilote.positions)

    def aller(self, position: str):
        self._faire(self._pilote.aller, position)


def port_de(camera: dict):
    """Port de pilotage d'une fiche : celui saisi, sinon celui du type ; None = à chercher (ONVIF)."""
    port = camera.get("pilotage_port")
    if port:
        return int(port)
    type_ = camera.get("pilotage") or ""
    if type_ == "onvif" and camera.get("protocole") == "onvif":
        return int(camera.get("port") or 80)                       # la fiche donne déjà le port ONVIF de la caméra
    return PORTS.get(type_)


def controler(camera: dict):
    """Refuse une fiche dont le pilotage ne peut pas fonctionner (message en français)."""
    type_ = camera.get("pilotage") or ""
    if type_ not in CODES:
        raise ErreurPilotage("Type de pilotage inconnu : choisissez-le dans la liste.")
    if type_ and camera.get("protocole") not in PROTOCOLES_PILOTABLES:
        raise ErreurPilotage("Le pilotage demande une caméra jointe par son adresse sur le réseau (RTSP, ONVIF, HTTP).")
    port = camera.get("pilotage_port")
    if port is not None and not 1 <= int(port) <= 65535:
        raise ErreurPilotage("Le port de pilotage doit être compris entre 1 et 65535.")


def creer(camera: dict, hote: str):
    """Fabrique le pilote d'une fiche. `hote` = adresse nettoyée de la caméra. ONVIF sans port connu : il est cherché."""
    controler(camera)
    type_ = camera.get("pilotage") or ""
    if not type_:
        raise ErreurPilotage("Aucun pilotage n'est réglé pour cette caméra (bouton crayon de sa fiche).")
    utilisateur, mot_de_passe = camera.get("utilisateur") or "", camera.get("mot_de_passe") or ""
    port = port_de(camera)
    if type_ == "onvif":
        if not port:
            try:
                port = onvif.chercher_port_pilotage(hote, utilisateur, mot_de_passe)
            except onvif.ErreurOnvif as e:
                raise ErreurPilotage(str(e)) from e
        return PiloteOnvif(hote, port, utilisateur, mot_de_passe), port
    return PiloteHttp(type_, hote, port, utilisateur, mot_de_passe), port
