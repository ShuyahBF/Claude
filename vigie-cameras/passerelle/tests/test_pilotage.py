# Tests du pilotage (orientation, zoom) : fabrication des ordres de chaque fabricant (logique pure), puis pilotage ONVIF
# complet contre une FAUSSE caméra (petit serveur web lancé par le test sur cette machine ; aucune vraie caméra).
import threading
from http.server import BaseHTTPRequestHandler, HTTPServer

import httpx
import pytest

import onvif
import pilotage


def test_ordres_hikvision():
    (methode, chemin, corps), = pilotage.ordres("hikvision", 1, 0, 0)
    assert methode == "PUT" and chemin == "/ISAPI/PTZCtrl/channels/1/continuous"
    assert "<pan>60</pan><tilt>0</tilt><zoom>0</zoom>" in corps
    assert "<pan>0</pan><tilt>0</tilt><zoom>0</zoom>" in pilotage.ordres("hikvision", 0, 0, 0)[0][2]       # arrêt = zéros


def test_ordres_dahua_l_arret_nomme_le_mouvement_lance():
    assert "action=start&channel=1&code=LeftUp" in pilotage.ordres("dahua", -1, 1, 0)[0][1]
    assert "code=ZoomTele" in pilotage.ordres("dahua", 0, 0, 1)[0][1]
    arret = pilotage.ordres("dahua", 0, 0, 0, precedent={"pan": 1, "tilt": 0, "zoom": 0})[0][1]
    assert "action=stop" in arret and "code=Right" in arret


def test_ordres_axis_et_foscam():
    assert pilotage.ordres("axis", 0, -1, 0)[0][1] == "/axis-cgi/com/ptz.cgi?continuouspantiltmove=0,-50&continuouszoommove=0"
    (_, chemin, _), = pilotage.ordres("foscam", 0, 1, 0, "admin", "p@ss&1")
    assert "cmd=ptzMoveUp" in chemin and "pwd=p%40ss%261" in chemin                 # mot de passe encodé dans l'adresse
    assert [c.split("cmd=")[1].split("&")[0] for _, c, _ in pilotage.ordres("foscam", 0, 0, 0)] == ["ptzStopRun", "zoomStop"]
    with pytest.raises(pilotage.ErreurPilotage):
        pilotage.ordres("inconnu", 1, 0, 0)


def test_pilote_http_erreurs_en_francais_sans_secret():
    def repondre(demande):
        return httpx.Response(401)
    p = pilotage.PiloteHttp("foscam", "192.0.2.8", 88, "admin", "tres-secret", transport=httpx.MockTransport(repondre))
    with pytest.raises(pilotage.ErreurPilotage) as e:
        p.bouger(1, 0, 0)
    assert "refuse" in str(e.value) and "tres-secret" not in str(e.value) and "192.0.2.8" not in str(e.value)


def test_controle_de_la_fiche():
    pilotage.controler({"protocole": "rtsp", "pilotage": "onvif", "pilotage_port": None})
    with pytest.raises(pilotage.ErreurPilotage):
        pilotage.controler({"protocole": "usb", "pilotage": "onvif"})               # une webcam USB n'a pas d'adresse à piloter
    with pytest.raises(pilotage.ErreurPilotage):
        pilotage.controler({"protocole": "rtsp", "pilotage": "telepathie"})
    assert pilotage.port_de({"pilotage": "foscam"}) == 88 and pilotage.port_de({"pilotage": "onvif", "protocole": "rtsp"}) is None
    assert pilotage.port_de({"pilotage": "onvif", "protocole": "onvif", "port": 8899}) == 8899


def test_messages_onvif_de_pilotage():
    corps = onvif.corps_bouger("Profil<1>", 0.5, 0, 0)
    assert 'PanTilt x="0.50" y="0.00"' in corps and "Zoom" not in corps and "Profil&lt;1&gt;" in corps and "PT4S" in corps
    assert "<tt:Zoom" in onvif.corps_bouger("p", 0, 0, -0.5) and "PanTilt" not in onvif.corps_bouger("p", 0, 0, -0.5)
    assert "<tptz:PresetToken>3</tptz:PresetToken>" in onvif.corps_aller("p", "3")


# ---------------------------------------------------------------- fausse caméra ONVIF motorisée
ENV = '<s:Envelope xmlns:s="http://www.w3.org/2003/05/soap-envelope" xmlns:tt="http://www.onvif.org/ver10/schema" xmlns:tptz="http://www.onvif.org/ver20/ptz/wsdl" xmlns:trt="http://www.onvif.org/ver10/media/wsdl"><s:Body>%s</s:Body></s:Envelope>'


def lancer_fausse_camera(motorisee=True):
    recus = []

    class Camera(BaseHTTPRequestHandler):
        def do_POST(self):
            corps = self.rfile.read(int(self.headers.get("Content-Length", 0))).decode()
            recus.append((self.path, corps))
            if "GetCapabilities" in corps:
                # (adresses annoncées volontairement FAUSSES, comme derrière un routeur : seul leur chemin doit être gardé)
                ptz = "<tt:PTZ><tt:XAddr>http://10.9.9.9/onvif/ptz_service</tt:XAddr></tt:PTZ>" if motorisee else ""
                reponse = f"<tt:Capabilities><tt:Media><tt:XAddr>http://10.9.9.9/onvif/media_service</tt:XAddr></tt:Media>{ptz}</tt:Capabilities>"
            elif "GetProfiles" in corps:
                reponse = ('<trt:GetProfilesResponse><trt:Profiles token="fixe"><tt:Name>a</tt:Name></trt:Profiles>'
                           '<trt:Profiles token="mobile"><tt:Name>b</tt:Name><tt:PTZConfiguration token="z"/></trt:Profiles></trt:GetProfilesResponse>')
            elif "GetPresets" in corps:
                reponse = '<tptz:GetPresetsResponse><tptz:Preset token="1"><tt:Name>Portail</tt:Name></tptz:Preset><tptz:Preset token="2"/></tptz:GetPresetsResponse>'
            else:
                reponse = "<ok/>"
            donnees = (ENV % reponse).encode()
            self.send_response(200)
            self.send_header("Content-Length", str(len(donnees)))
            self.end_headers()
            self.wfile.write(donnees)

        def log_message(self, *a):                                   # pas de bruit dans la sortie des tests
            pass

    serveur = HTTPServer(("127.0.0.1", 0), Camera)
    threading.Thread(target=serveur.serve_forever, daemon=True).start()
    return serveur, recus


def test_pilotage_onvif_complet_contre_une_fausse_camera():
    serveur, recus = lancer_fausse_camera()
    try:
        port = serveur.server_address[1]
        pilote, trouve = pilotage.creer({"protocole": "rtsp", "pilotage": "onvif", "pilotage_port": port, "utilisateur": "admin", "mot_de_passe": "x"}, "127.0.0.1")
        assert trouve == port
        assert pilote.positions() == [{"jeton": "1", "nom": "Portail"}, {"jeton": "2", "nom": "Position 2"}]
        pilote.bouger(-1, 0, 0)
        pilote.arreter()
        pilote.aller("2")
        pilote.fermer()
    finally:
        serveur.shutdown()
    chemins = [c for c, _ in recus]
    # Le chemin annoncé est gardé, mais sur l'hôte qui répond ; le profil choisi est celui qui a un pilotage
    assert "/onvif/ptz_service" in chemins and "/onvif/media_service" in chemins
    mouvement = next(c for _, c in recus if "ContinuousMove" in c)
    assert "<tptz:ProfileToken>mobile</tptz:ProfileToken>" in mouvement and 'x="-0.50"' in mouvement
    assert "wsse:UsernameToken" in mouvement and ">x<" not in mouvement            # identification, mot de passe jamais en clair
    assert any("<tptz:Stop>" in c for _, c in recus) and any("GotoPreset" in c for _, c in recus)
    assert sum("GetCapabilities" in c for _, c in recus) == 1                        # la caméra n'est interrogée qu'une fois


def test_camera_fixe_et_recherche_du_port():
    serveur, _ = lancer_fausse_camera(motorisee=False)
    try:
        with pytest.raises(onvif.ErreurOnvif) as e:
            onvif.chercher_port_pilotage("127.0.0.1", "admin", "x", [serveur.server_address[1]], delai=2)
        assert "fixe" in str(e.value)
    finally:
        serveur.shutdown()
    serveur, _ = lancer_fausse_camera()
    try:
        bon = serveur.server_address[1]
        assert onvif.chercher_port_pilotage("127.0.0.1", "admin", "x", [1, bon], delai=2) == bon   # le port 1 ne répond pas
    finally:
        serveur.shutdown()
