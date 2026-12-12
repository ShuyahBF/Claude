# Tests de « Trouver le réglage tout seul » : aucun réseau, l'essai est simulé.
import modeles


def test_marque_reconnue_passe_en_premier():
    c = modeles.candidats("Hikvision", [554, 80])
    assert c[0] == {"protocole": "rtsp", "port": 554, "chemin": "/Streaming/Channels/101"}
    assert c[1]["chemin"] == "/Streaming/Channels/102"
    assert c[-1]["protocole"] == "onvif"                     # ONVIF en dernier recours


def test_marque_proche_tplink_et_ports_vus():
    c = modeles.candidats("TP-Link", [554, 2020])
    assert c[0]["chemin"] == "/stream1" and c[0]["port"] == 554
    assert {"protocole": "onvif", "port": 2020, "chemin": ""} in c


def test_sans_information_on_essaie_les_generiques():
    c = modeles.candidats("", [])
    assert len(c) > 20 and {e["port"] for e in c if e["protocole"] == "rtsp"} == {554, 8554}


def test_conseil_xiaomi():
    assert "Mi Home" in modeles.conseil_pour("Xiaomi") and modeles.conseil_pour("Hikvision") == ""


def test_trouver_rend_le_premier_de_la_liste_qui_marche():
    # Deux chemins marchent ; on doit retenir le plus prioritaire de la liste, quel que soit celui qui répond le plus vite
    def essayer(fiche):
        if fiche["chemin"] in ("/stream1", "/11") and fiche["protocole"] == "rtsp":
            return "IMAGE"
        raise RuntimeError("non")
    r = modeles.trouver({"hote": "192.0.2.5", "utilisateur": "admin", "mot_de_passe": "x"}, essayer, "TP-Link", [554])
    assert r["fiche"] == {"protocole": "rtsp", "port": 554, "chemin": "/stream1"} and r["image"] == "IMAGE"


def test_trouver_aucun():
    def essayer(fiche): raise RuntimeError("non")
    r = modeles.trouver({"hote": "192.0.2.5"}, essayer, "", [])
    assert r["fiche"] is None and r["essais"] > 0
