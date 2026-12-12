# =============================================================================
# Vigie — « Trouver le réglage tout seul » (logique PURE + essai en parallèle)
# =============================================================================
# But (demande du propriétaire, 12/12/2026) : l'utilisateur ne saisit presque rien.
# Il donne l'adresse trouvée par la recherche du réseau, le mot de passe de la caméra,
# et la passerelle ESSAIE les réglages usuels (port et chemin du flux) jusqu'à
# obtenir une image. Les caméras bon marché ne se ressemblent pas : on essaie
#   1. les chemins du FABRICANT reconnu (Hikvision, TP-Link, D-Link, Dahua…),
#   2. puis une liste de chemins « génériques » très répandus sur les modèles chinois,
#   3. puis ONVIF (la caméra donne elle-même son flux).
# Pour un développeur WinDev : `candidats` fabrique la liste des essais (aucun réseau,
# testable), `trouver` les lance 4 par 4 en parallèle et rend le premier qui marche.
# =============================================================================
from concurrent.futures import ThreadPoolExecutor, as_completed
from typing import Callable, List, Optional

from protocoles import FABRICANTS

# Chemins RTSP « génériques » : OEM chinois (XMEye, Hisilicon, Anyka…), marques bon marché.
CHEMINS_GENERIQUES = [
    "/Streaming/Channels/101", "/stream1", "/live/ch00_0", "/11", "/1", "/h264", "/live.sdp", "/onvif1",
    "/cam/realmonitor?channel=1&subtype=0", "/user=admin_password=_channel=1_stream=0.sdp?real_stream",
    "/live/main", "/ch0_0.h264", "/av0_0", "/videoMain", "/media/video1", "/h264_stream", "/MediaInput/h264",
    "/12", "/stream2", "/live1.sdp",
]
PORTS_RTSP = [554, 8554, 88, 10554]
PORTS_ONVIF = [2020, 80, 8000, 8899]          # 2020 = TP-Link Tapo ; 8899 = nombreuses caméras chinoises

# Marques dont le flux n'est PAS du RTSP ordinaire : conseil affiché au lieu d'un essai inutile
CONSEILS = {
    "xiaomi": "Les caméras Xiaomi n'ouvrent en général pas de flux standard : elles passent par le nuage Xiaomi. Cherchez dans l'application Mi Home une option « RTSP » (certains modèles l'ont) ; sinon une passerelle go2rtc est nécessaire.",
    "imilab": "Les caméras Imilab suivent le principe Xiaomi : activez l'option RTSP dans leur application si elle existe.",
}


def _marque_connue(marque: str) -> Optional[dict]:
    """Retrouve le fabricant du référentiel dont le nom commence comme la marque reconnue (« TP-Link » → « TP-Link Tapo »)."""
    m = (marque or "").strip().lower()
    if not m:
        return None
    for f in FABRICANTS:
        nom = f["nom"].lower()
        if nom.startswith(m) or m.startswith(nom.split(" ")[0]):
            return f
    return None


def conseil_pour(marque: str) -> str:
    """Phrase d'avertissement propre à une marque, sinon vide."""
    m = (marque or "").strip().lower()
    return next((t for cle, t in CONSEILS.items() if cle in m), "")


def candidats(marque: str = "", ports: Optional[List[int]] = None) -> List[dict]:
    """Liste ORDONNÉE des essais : [{protocole, port, chemin}]. Le fabricant reconnu passe d'abord, puis les chemins génériques,
    puis ONVIF. Les ports vus ouverts par la recherche du réseau passent avant les autres ; sans information, tous sont essayés."""
    vus = [p for p in (ports or []) if isinstance(p, int)]
    rtsp = [p for p in PORTS_RTSP if p in vus] or ([554] if not vus else [])
    if not vus:
        rtsp = PORTS_RTSP[:2]
    onvif = [p for p in PORTS_ONVIF if p in vus] or ([] if vus else PORTS_ONVIF[:2])
    chemins: List[str] = []
    f = _marque_connue(marque)
    if f:
        chemins += [f["principal"], f["secondaire"]]
        if f["port"] not in rtsp:
            rtsp = [f["port"]] + rtsp
    chemins += [c for c in CHEMINS_GENERIQUES if c not in chemins]
    essais = [{"protocole": "rtsp", "port": p, "chemin": c} for p in rtsp for c in chemins]
    essais += [{"protocole": "onvif", "port": p, "chemin": ""} for p in onvif]
    return essais


def trouver(base: dict, essayer: Callable[[dict], object], marque: str = "", ports: Optional[List[int]] = None,
            parallele: int = 4, maximum: int = 60) -> dict:
    """Lance les essais 4 par 4 (règle de parallélisation) et rend {"fiche": …, "image": …, "essais": n} pour le PREMIER
    qui rend une image, ou {"fiche": None, "essais": n}. `essayer(fiche)` rend une image ou lève une exception (cf. flux.essayer_connexion).
    Les essais sont lancés dans l'ordre : le résultat retenu est le premier de la LISTE qui a marché, pas le plus rapide."""
    liste = candidats(marque, ports)[:maximum]
    def un(i):
        fiche = {**base, **liste[i]}
        try:
            return i, fiche, essayer(fiche)
        except Exception:                                             # noqa: BLE001 — un essai raté n'arrête jamais les autres
            return i, fiche, None

    with ThreadPoolExecutor(max_workers=parallele) as piscine:
        futurs = [piscine.submit(un, i) for i in range(len(liste))]
        gagnant = None
        # On avance dans la liste DANS L'ORDRE : le premier essai terminé avec une image l'emporte. On n'attend que les essais
        # qui le précèdent ; dès qu'il est connu, les essais encore en attente sont annulés.
        for f in futurs:
            _, fiche, image = f.result()
            if image is not None:
                gagnant = (fiche, image)
                break
        for f in futurs:
            f.cancel()
    if gagnant is None:
        return {"fiche": None, "essais": len(liste)}
    fiche, image = gagnant
    return {"fiche": {k: fiche.get(k) for k in ("protocole", "port", "chemin")}, "image": image, "essais": len(liste)}
