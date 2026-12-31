# Tests de la fabrication des adresses de flux (aucun accès réseau).
import pytest

from protocoles import ErreurCamera, construire_adresse, decomposer_flux, masquer


def test_rtsp_avec_identifiants_encodes():
    # Un mot de passe avec « @ », « / » et « : » ne doit pas casser l'adresse
    cam = {"protocole": "rtsp", "hote": "192.168.1.64", "port": 554, "chemin": "/Streaming/Channels/101",
           "utilisateur": "admin", "mot_de_passe": "p@ss/w:rd"}
    assert construire_adresse(cam) == "rtsp://admin:p%40ss%2Fw%3Ard@192.168.1.64:554/Streaming/Channels/101"


def test_rtsp_sans_identifiants_et_chemin_sans_barre():
    cam = {"protocole": "rtsp", "hote": " rtsp://192.168.1.10/ ", "port": None, "chemin": "stream1"}
    assert construire_adresse(cam) == "rtsp://192.168.1.10/stream1"


def test_http_securise_ou_non():
    cam = {"protocole": "mjpeg", "hote": "cam.local", "port": 8080, "chemin": "/video.mjpg", "securise": False}
    assert construire_adresse(cam) == "http://cam.local:8080/video.mjpg"
    assert construire_adresse({**cam, "securise": True, "protocole": "hls", "port": None}) == "https://cam.local/video.mjpg"


def test_image_fixe_sans_identifiants_dans_l_adresse():
    cam = {"protocole": "instantane", "hote": "10.0.0.5", "port": 80, "chemin": "/snap.jpg", "utilisateur": "u", "mot_de_passe": "m"}
    assert construire_adresse(cam, False) == "http://10.0.0.5:80/snap.jpg"


def test_webcam_usb():
    assert construire_adresse({"protocole": "usb", "chemin": "1"}) == 1
    assert construire_adresse({"protocole": "usb", "chemin": ""}) == 0
    with pytest.raises(ErreurCamera):
        construire_adresse({"protocole": "usb", "chemin": "abc"})


def test_fichier_sans_dossier():
    assert construire_adresse({"protocole": "fichier", "chemin": "essai.mp4"}) == "essai.mp4"
    for interdit in ("../secret.mp4", "/etc/passwd", "a\\b.mp4", ".cache"):
        with pytest.raises(ErreurCamera):
            construire_adresse({"protocole": "fichier", "chemin": interdit})


def test_adresse_complete():
    cam = {"protocole": "url", "url": "srt://10.0.0.9:9000?mode=caller"}
    assert construire_adresse(cam) == "srt://10.0.0.9:9000?mode=caller"
    # Les identifiants du formulaire remplacent ceux collés dans l'adresse
    cam = {"protocole": "url", "url": "rtsp://vieux:secret@10.0.0.9/live", "utilisateur": "admin", "mot_de_passe": "x y"}
    assert construire_adresse(cam) == "rtsp://admin:x%20y@10.0.0.9/live"
    assert construire_adresse(cam, False) == "rtsp://10.0.0.9/live"
    # Lire un fichier quelconque du disque par « file: » est refusé
    for interdit in ("file:///etc/passwd", "/etc/passwd", "ftp://x/y", ""):
        with pytest.raises(ErreurCamera):
            construire_adresse({"protocole": "url", "url": interdit})


def test_fiches_incompletes():
    with pytest.raises(ErreurCamera):
        construire_adresse({"protocole": "rtsp", "hote": ""})
    with pytest.raises(ErreurCamera):
        construire_adresse({"protocole": "rtsp", "hote": "h", "port": 70000})
    with pytest.raises(ErreurCamera):
        construire_adresse({"protocole": "inconnu", "hote": "h"})


def test_onvif_rend_l_adresse_du_service():
    assert construire_adresse({"protocole": "onvif", "hote": "192.168.1.64", "port": 8000}) == "http://192.168.1.64:8000/onvif/device_service"


def test_masquer_le_mot_de_passe():
    assert masquer("rtsp://admin:secret@192.168.1.64:554/a?b=1") == "rtsp://admin:••••@192.168.1.64:554/a?b=1"
    assert masquer("rtsp://192.168.1.64/a") == "rtsp://192.168.1.64/a"
    assert masquer(0) == "Webcam n° 0"
    assert "secret" not in masquer("rtsp://admin:se%40cret@h/a@b")


def test_decomposer_un_flux_onvif():
    assert decomposer_flux("rtsp://admin:x@192.168.1.64:554/Streaming/Channels/101?transportmode=unicast") == {
        "protocole": "rtsp", "hote": "192.168.1.64", "port": 554, "chemin": "/Streaming/Channels/101?transportmode=unicast"}
    assert decomposer_flux("rtsp://192.168.1.70/live")["port"] == 554
    with pytest.raises(ErreurCamera):
        decomposer_flux("http://192.168.1.64/video")


def test_reference_du_mode_decouverte_a_jour():
    """Le site en « mode découverte » embarque une copie des protocoles : elle doit être identique à la réalité."""
    import exporter_reference
    with open(exporter_reference.CHEMIN, encoding="utf-8") as f:
        assert f.read() == exporter_reference.contenu(), "Relancez : python exporter_reference.py"


def test_identifiants_dans_le_chemin_xmeye():
    # Caméras XMEye / iCSee : les identifiants sont écrits DANS le chemin (jokers du catalogue)
    cam = {"protocole": "rtsp", "hote": "192.0.2.9", "port": 554, "utilisateur": "admin", "mot_de_passe": "s3_cr&t",
           "chemin": "/user={utilisateur}_password={mot_de_passe}_channel=1_stream=0.sdp?real_stream"}
    adresse = construire_adresse(cam)
    assert "/user=admin_password=s3_cr%26t_channel=1_stream=0.sdp?real_stream" in adresse
    # Affichage : le mot de passe n'apparaît NULLE PART (ni avant « @ », ni dans le chemin)
    assert "s3_cr" not in masquer(adresse) and "password=••••_channel=1" in masquer(adresse)
    assert "s3_cr" not in construire_adresse(cam, False)


def test_catalogue_mondial_complet_et_coherent():
    from catalogue import CONSEILS, FABRICANTS, conseil_pour
    noms = [f["nom"] for f in FABRICANTS]
    assert len(noms) >= 60 and len(set(noms)) == len(noms)                      # aucune marque en double
    assert {f["region"] for f in FABRICANTS} == {"Amériques", "Europe", "Asie-Pacifique"}
    for f in FABRICANTS:
        assert f["principal"].startswith("/") and f["secondaire"].startswith("/") and 1 <= f["port"] <= 65535
        assert f["pilotage"] in ("", "onvif", "hikvision", "dahua", "axis", "foscam")
    # Marques « nuage » : un conseil, jamais un faux positif sur un mot voisin
    assert "Tuya" in conseil_pour("Smart Life") and "partenaires" in conseil_pour("Ring")
    assert conseil_pour("Monitoring") == "" and conseil_pour("Hikvision") == "" and conseil_pour("") == ""
    assert all(c["acces"] in ("api", "partenaires", "reglage", "aucun") for c in CONSEILS)
