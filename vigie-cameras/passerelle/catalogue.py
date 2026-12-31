# =============================================================================
# Vigie — CATALOGUE MONDIAL des marques de caméras (données PURES, sans réseau)
# =============================================================================
# Pour un développeur WinDev : c'est un fichier de données, comme une table de
# référence. Une ligne = une marque, avec ce qu'il faut pour la joindre :
#   nom        : nom affiché dans la liste de suggestions « Fabricant »
#   region     : origine de la marque (Amériques, Europe, Asie-Pacifique)
#   port       : port du flux vidéo RTSP proposé
#   principal  : chemin du flux haute définition
#   secondaire : chemin du flux allégé (plus fluide sur un petit PC)
#   pilotage   : protocole conseillé pour ORIENTER la caméra (voir pilotage.py) :
#                « onvif » (norme), « hikvision », « dahua », « axis », « foscam »,
#                ou « » quand la marque n'a en général pas de moteur.
#
# Dans un chemin, {utilisateur} et {mot_de_passe} sont remplacés par les
# identifiants de la fiche (certaines caméras les veulent DANS le chemin).
#
# HONNÊTETÉ : ces chemins viennent des notices et de l'usage courant ; un
# fabricant peut les changer d'un modèle à l'autre. Ils servent de PROPOSITION :
# « Tester La Connexion » ou « Trouver Le Réglage Tout Seul » tranche toujours.
# =============================================================================

AMERIQUES, EUROPE, ASIE = "Amériques", "Europe", "Asie-Pacifique"

# Chemins partagés par les marques qui revendent le même matériel sous leur nom
_HIK = ("/Streaming/Channels/101", "/Streaming/Channels/102")
_DAHUA = ("/cam/realmonitor?channel=1&subtype=0", "/cam/realmonitor?channel=1&subtype=1")
_XMEYE = ("/user={utilisateur}_password={mot_de_passe}_channel=1_stream=0.sdp?real_stream",
          "/user={utilisateur}_password={mot_de_passe}_channel=1_stream=1.sdp?real_stream")


def _m(nom, region, chemins, port=554, pilotage="onvif"):
    """Fabrique une ligne du catalogue (évite de répéter les noms de colonnes sur 60 lignes)."""
    return {"nom": nom, "region": region, "port": port, "principal": chemins[0], "secondaire": chemins[1], "pilotage": pilotage}


FABRICANTS = [
    # --- Les 16 premières lignes gardent leur ordre d'origine (versions 1.x) ---
    _m("Hikvision", ASIE, _HIK, pilotage="hikvision"),
    _m("Dahua", ASIE, _DAHUA, pilotage="dahua"),
    _m("Amcrest", AMERIQUES, _DAHUA, pilotage="dahua"),
    _m("Imou", ASIE, _DAHUA),
    _m("Axis", EUROPE, ("/axis-media/media.amp", "/axis-media/media.amp?resolution=640x360"), pilotage="axis"),
    _m("Reolink", ASIE, ("/h264Preview_01_main", "/h264Preview_01_sub")),
    _m("TP-Link Tapo", ASIE, ("/stream1", "/stream2")),
    _m("TP-Link VIGI", ASIE, ("/stream1", "/stream2")),
    _m("Foscam", ASIE, ("/videoMain", "/videoSub"), port=88, pilotage="foscam"),
    _m("Uniview", ASIE, ("/media/video1", "/media/video2")),
    _m("Ezviz", ASIE, ("/h264/ch1/main/av_stream", "/h264/ch1/sub/av_stream")),
    _m("Hanwha (Samsung Wisenet)", ASIE, ("/profile1/media.smp", "/profile2/media.smp")),
    _m("Bosch", EUROPE, ("/rtsp_tunnel", "/rtsp_tunnel?inst=2")),
    _m("Vivotek", ASIE, ("/live.sdp", "/live2.sdp")),
    _m("D-Link", ASIE, ("/live1.sdp", "/live2.sdp")),
    _m("Mobotix", EUROPE, ("/mobotix.h264", "/mobotix.mjpeg"), pilotage=""),

    # --- Amériques ---
    _m("Arecont Vision", AMERIQUES, ("/h264.sdp", "/h264.sdp?res=half"), pilotage=""),
    _m("Avigilon", AMERIQUES, ("/defaultPrimary?streamType=u", "/defaultSecondary?streamType=u")),
    _m("Digital Watchdog", AMERIQUES, ("/h264", "/h264"), pilotage=""),
    _m("Epcom", AMERIQUES, _HIK, pilotage="hikvision"),
    _m("Grandstream", AMERIQUES, ("/0", "/4"), pilotage=""),
    _m("IC Realtime", AMERIQUES, _DAHUA, pilotage="dahua"),
    _m("Intelbras", AMERIQUES, _DAHUA, pilotage="dahua"),
    _m("Lorex", AMERIQUES, _DAHUA, pilotage="dahua"),
    _m("LTS", AMERIQUES, _HIK, pilotage="hikvision"),
    _m("Pelco", AMERIQUES, ("/stream1", "/stream2")),
    _m("TRENDnet", AMERIQUES, ("/play1.sdp", "/play2.sdp")),
    _m("Wyze (micrologiciel RTSP)", AMERIQUES, ("/live", "/live"), pilotage=""),

    # --- Europe ---
    _m("ABUS", EUROPE, _HIK, pilotage="hikvision"),
    _m("Dallmeier", EUROPE, ("/encoder1", "/encoder2")),
    _m("INSTAR", EUROPE, ("/11", "/12")),
    _m("Safire", EUROPE, _HIK, pilotage="hikvision"),

    # --- Asie-Pacifique ---
    _m("Annke", ASIE, _HIK, pilotage="hikvision"),
    _m("AVTech", ASIE, ("/live/h264", "/live/mpeg4")),
    _m("CP Plus", ASIE, _DAHUA, pilotage="dahua"),
    _m("Ctronics", ASIE, ("/11", "/12")),
    _m("Edimax", ASIE, ("/ipcam_h264.sdp", "/ipcam.sdp"), pilotage=""),
    _m("Eufy", ASIE, ("/live0", "/live1"), pilotage=""),
    _m("GeoVision", ASIE, ("/CH001.sdp", "/CH002.sdp")),
    _m("HiLook", ASIE, _HIK, pilotage="hikvision"),
    _m("HiWatch", ASIE, _HIK, pilotage="hikvision"),
    _m("Huawei", ASIE, ("/LiveMedia/ch1/Media1", "/LiveMedia/ch1/Media2")),
    _m("iCSee / XMEye (Xiongmai)", ASIE, _XMEYE),
    _m("ieGeek", ASIE, ("/11", "/12")),
    _m("Jennov", ASIE, ("/11", "/12")),
    _m("Mercusys", ASIE, ("/stream1", "/stream2")),
    _m("Milesight", ASIE, ("/main", "/sub")),
    _m("Panasonic / i-PRO", ASIE, ("/MediaInput/h264/stream_1", "/MediaInput/h264/stream_2")),
    _m("Prama", ASIE, _HIK, pilotage="hikvision"),
    _m("Sonoff", ASIE, ("/av_stream/ch0", "/av_stream/ch1")),
    _m("Sony", ASIE, ("/media/video1", "/media/video2")),
    _m("Sricam", ASIE, ("/onvif1", "/onvif2")),
    _m("Swann", ASIE, ("/ch01/0", "/ch01/1")),
    _m("Tiandy", ASIE, ("/1/1", "/1/2")),
    _m("TVT", ASIE, ("/profile1", "/profile2")),
    _m("V380", ASIE, ("/live/ch00_0", "/live/ch00_1")),
    _m("Wansview", ASIE, ("/live/ch0", "/live/ch1")),
    _m("Yi (micrologiciel yi-hack)", ASIE, ("/ch0_0.h264", "/ch0_1.h264"), pilotage=""),
    _m("Yoosee", ASIE, ("/onvif1", "/onvif2")),
    _m("Zmodo", ASIE, ("/tcp/av0_0", "/tcp/av0_1"), pilotage=""),
]

# -----------------------------------------------------------------------------
# Marques qui ne se lisent PAS comme une caméra IP ordinaire : au lieu d'essais
# voués à l'échec, Vigie affiche le bon chemin d'accès (vérifié le 31/12/2026
# dans la documentation des fabricants).
#   mots  : morceaux de nom reconnus (sans majuscules)
#   acces : « api » (interface officielle du fabricant, par Internet),
#           « partenaires » (interface réservée à des sociétés agréées),
#           « reglage » (flux local à activer dans l'application de la marque),
#           « aucun » (pas d'accès officiel connu)
# -----------------------------------------------------------------------------
CONSEILS = [
    {"mots": ["tuya", "smart life", "smartlife"], "acces": "api",
     "texte": "Caméra Tuya / Smart Life : choisissez le protocole « Tuya / Smart Life » ; Vigie demande le flux au service officiel de Tuya (compte développeur gratuit nécessaire)."},
    {"mots": ["nest", "google"], "acces": "api",
     "texte": "Google Nest : le flux passe par l'interface officielle de Google (« Device Access », accord Google du propriétaire). Vigie ne la prend pas encore en charge."},
    {"mots": ["ring"], "acces": "partenaires",
     "texte": "Ring : l'interface officielle d'Amazon est réservée aux partenaires agréés ; aucun flux local. Non lisible par Vigie."},
    {"mots": ["arlo"], "acces": "partenaires",
     "texte": "Arlo : interface réservée aux partenaires du fabricant, flux chiffré ; aucun flux local. Non lisible par Vigie."},
    {"mots": ["blink"], "acces": "aucun",
     "texte": "Blink : aucun accès local ni interface officielle connus. Non lisible par Vigie."},
    {"mots": ["verkada"], "acces": "reglage",
     "texte": "Verkada : activez le flux RTSP local de la caméra dans Verkada Command, puis collez son adresse avec le protocole « Adresse complète »."},
    {"mots": ["unifi", "ubiquiti"], "acces": "reglage",
     "texte": "Ubiquiti UniFi : activez RTSP sur la caméra dans UniFi Protect, puis collez l'adresse donnée (port 7447) avec le protocole « Adresse complète »."},
    {"mots": ["xiaomi", "mi home", "imilab"], "acces": "aucun",
     "texte": "Xiaomi / Imilab : pas de flux standard ni d'interface officielle, la caméra passe par le nuage Xiaomi. Cherchez dans Mi Home une option « RTSP » (rares modèles) ; sinon un relais go2rtc est nécessaire."},
    {"mots": ["ezviz"], "acces": "reglage",
     "texte": "Ezviz : activez d'abord RTSP dans l'application Ezviz (Réglages → Serveur local) ; le mot de passe est le code de vérification collé sous la caméra."},
    {"mots": ["tapo"], "acces": "reglage",
     "texte": "TP-Link Tapo : créez d'abord le « compte de la caméra » dans l'application Tapo (Réglages avancés) ; ce sont ces identifiants qu'il faut saisir ici."},
    {"mots": ["wyze"], "acces": "reglage",
     "texte": "Wyze : le flux RTSP demande le micrologiciel RTSP proposé par Wyze pour certains modèles."},
    {"mots": ["eufy"], "acces": "reglage",
     "texte": "Eufy : activez « RTSP / NAS » dans l'application Eufy (certains modèles seulement, parfois limité aux événements)."},
    {"mots": ["ip webcam", "droidcam"], "acces": "reglage",
     "texte": "Téléphone avec IP Webcam ou DroidCam : protocole « HTTP MJPEG », port 8080 (IP Webcam) ou 4747 (DroidCam), chemin « /video »."},
]


def conseil_pour(marque: str) -> str:
    """Phrase d'avertissement propre à une marque, sinon vide (comparaison sans majuscules)."""
    m = (marque or "").strip().lower()
    if not m:
        return ""
    for c in CONSEILS:
        # « ring » ne doit pas être reconnu dans « Monitoring » : le mot doit COMMENCER un mot de la saisie
        if any(m == mot or m.startswith(mot + " ") or f" {mot}" in f" {m}" for mot in c["mots"]):
            return c["texte"]
    return ""
