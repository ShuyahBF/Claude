# Tests de l'API de la passerelle, de bout en bout, avec un client de test (aucune caméra réelle :
# la « caméra » est un fichier vidéo fabriqué par le test).
import os

import pytest
from fastapi.testclient import TestClient

from serveur import creer_application
from test_flux import fabriquer_video

MOT_DE_PASSE = "sesame-ouvre-toi"


@pytest.fixture()
def client(tmp_path):
    site = tmp_path / "site"
    site.mkdir()
    (site / "index.html").write_text("<html>Vigie</html>", encoding="utf-8")
    app = creer_application(str(tmp_path / "donnees"), str(site), demarrer_lecteurs=False)
    with TestClient(app) as c:
        yield c
    app.state.gestionnaire.tout_arreter()


@pytest.fixture()
def connecte(client):
    """Client déjà connecté : le mot de passe est créé, le jeton est dans les en-têtes."""
    jeton = client.post("/api/initialiser", json={"mot_de_passe": MOT_DE_PASSE}).json()["jeton"]
    client.headers["Authorization"] = f"Bearer {jeton}"
    return client


def test_premier_lancement_puis_connexion(client):
    assert client.get("/api/etat").json()["initialise"] is False
    assert client.get("/api/version").json()["application"] == "vigie"
    # Mot de passe trop court refusé, en français
    r = client.post("/api/initialiser", json={"mot_de_passe": "court"})
    assert r.status_code == 422 and "8 caractères" in r.json()["detail"]
    assert client.post("/api/initialiser", json={"mot_de_passe": MOT_DE_PASSE}).status_code == 200
    assert client.get("/api/etat").json()["initialise"] is True
    # Une fois créé, le mot de passe ne peut plus être « réinitialisé » par cette route
    assert client.post("/api/initialiser", json={"mot_de_passe": "autre-mot-de-passe"}).status_code == 409
    assert client.post("/api/connexion", json={"mot_de_passe": "faux"}).status_code == 401
    jeton = client.post("/api/connexion", json={"mot_de_passe": MOT_DE_PASSE}).json()["jeton"]
    assert client.get("/api/cameras", headers={"Authorization": f"Bearer {jeton}"}).status_code == 200
    # Déconnexion : le jeton ne vaut plus rien
    client.post("/api/deconnexion", headers={"Authorization": f"Bearer {jeton}"})
    assert client.get("/api/cameras", headers={"Authorization": f"Bearer {jeton}"}).status_code == 401


def test_rien_sans_connexion(client):
    for methode, adresse in [("get", "/api/cameras"), ("get", "/api/detections"), ("get", "/api/reference"), ("get", "/api/reglages"),
                             ("post", "/api/billet"), ("post", "/api/onvif/decouvrir"), ("post", "/api/reseau/sonder"), ("delete", "/api/detections"),
                             ("get", "/api/cameras/1/etat")]:
        assert getattr(client, methode)(adresse).status_code == 401, adresse
    # Les adresses d'images exigent un billet valide
    for adresse in ("/api/cameras/1/direct.mjpg", "/api/cameras/1/image.jpg", "/api/detections/1/vignette.jpg",
                    "/api/cameras/1/image.jpg?billet=invente"):
        assert client.get(adresse).status_code == 401, adresse


def test_frein_aux_essais_de_mot_de_passe(client):
    client.post("/api/initialiser", json={"mot_de_passe": MOT_DE_PASSE})
    codes = [client.post("/api/connexion", json={"mot_de_passe": "faux"}).status_code for _ in range(7)]
    assert codes[:5] == [401] * 5 and codes[5:] == [429, 429]


def test_fiches_de_cameras(connecte):
    fiche = {"nom": "Portail", "emplacement": "Entrée Nord", "protocole": "rtsp", "fabricant": "Hikvision", "hote": "192.168.1.64",
             "port": 554, "chemin": "/Streaming/Channels/101", "utilisateur": "admin", "mot_de_passe": "tres-secret"}
    r = connecte.post("/api/cameras", json=fiche)
    assert r.status_code == 201
    creee = r.json()
    # Le mot de passe ne sort JAMAIS : ni dans la fiche, ni dans l'adresse affichée
    assert "mot_de_passe" not in creee and creee["a_mot_de_passe"] is True
    assert creee["adresse"] == "rtsp://admin:••••@192.168.1.64:554/Streaming/Channels/101"
    assert "tres-secret" not in connecte.get("/api/cameras").text
    assert creee["direct"]["etat"] == "arret"
    # Modification SANS retaper le mot de passe : il est conservé
    r = connecte.put(f"/api/cameras/{creee['id']}", json={**fiche, "nom": "Portail Principal", "mot_de_passe": None})
    assert r.json()["nom"] == "Portail Principal" and r.json()["a_mot_de_passe"] is True
    assert connecte.app.state.stockage.camera(creee["id"])["mot_de_passe"] == "tres-secret"
    # Fiche incomplète : refus lisible
    r = connecte.post("/api/cameras", json={"nom": "Sans hôte", "protocole": "rtsp"})
    assert r.status_code == 422 and "adresse de la caméra" in r.json()["detail"]
    r = connecte.post("/api/cameras", json={"nom": "", "protocole": "rtsp", "hote": "h", "port": 99999})
    assert r.status_code == 422 and "Nom" in r.json()["detail"] and "Port" in r.json()["detail"]
    r = connecte.post("/api/cameras", json={"nom": "Fichier", "protocole": "url", "url": "file:///etc/passwd"})
    assert r.status_code == 422
    assert connecte.delete(f"/api/cameras/{creee['id']}").status_code == 200
    assert connecte.get("/api/cameras").json() == []
    assert connecte.put(f"/api/cameras/{creee['id']}", json=fiche).status_code == 404


def test_reference_du_formulaire(connecte):
    ref = connecte.get("/api/reference").json()
    codes = [p["code"] for p in ref["protocoles"]]
    assert {"rtsp", "onvif", "mjpeg", "instantane", "hls", "rtmp", "usb", "fichier", "url"} <= set(codes)
    assert any(f["nom"] == "Hikvision" for f in ref["fabricants"])
    assert ref["detecteurs"]["visages"]["disponible"] is True


def test_essai_de_connexion_direct_et_journal(connecte):
    stockage = connecte.app.state.stockage
    fabriquer_video(os.path.join(stockage.dossier_videos, "essai.avi"))
    fiche = {"nom": "Essai", "protocole": "fichier", "chemin": "essai.avi", "cadence": 10}
    # Bouton « Tester la connexion » : image d'aperçu et dimensions
    essai = connecte.post("/api/cameras/tester", json=fiche).json()
    assert (essai["largeur"], essai["hauteur"]) == (640, 480) and essai["image"].startswith("data:image/jpeg;base64,")
    r = connecte.post("/api/cameras/tester", json={**fiche, "chemin": "absent.avi"})
    assert r.status_code == 502 and "introuvable" in r.json()["detail"]
    camera = connecte.post("/api/cameras", json=fiche).json()
    billet = connecte.post("/api/billet").json()["billet"]
    # Image seule : ne démarre pas la caméra (image d'attente)
    r = connecte.get(f"/api/cameras/{camera['id']}/image.jpg?billet={billet}")
    assert r.status_code == 200 and r.content[:2] == b"\xff\xd8"
    assert connecte.get(f"/api/cameras/{camera['id']}/etat").json()["etat"] == "arret"
    # Ouverture du direct : la caméra démarre et les détections arrivent au journal
    import time
    fin, lignes = time.monotonic() + 60, []
    while time.monotonic() < fin and {d["type"] for d in lignes} != {"visage", "plaque"}:
        connecte.get(f"/api/cameras/{camera['id']}/etat?regarder=true")
        time.sleep(0.3)
        lignes = connecte.get("/api/detections").json()["lignes"]
    assert {d["type"] for d in lignes} == {"visage", "plaque"}
    assert connecte.get(f"/api/cameras/{camera['id']}/etat").json()["etat"] == "en_direct"
    plaque = next(d for d in lignes if d["type"] == "plaque")
    r = connecte.get(f"/api/detections/{plaque['id']}/vignette.jpg?billet={billet}")
    assert r.status_code == 200 and r.content[:2] == b"\xff\xd8"
    resume = connecte.get("/api/resume").json()
    assert resume["cameras"] == 1 and resume["en_direct"] == 1 and resume["total"]["plaque"] >= 1
    # Suppression d'une ligne : la vignette part avec
    assert connecte.delete(f"/api/detections/{plaque['id']}").status_code == 200
    assert not os.path.exists(os.path.join(stockage.dossier_vignettes, plaque["vignette"]))
    assert connecte.delete(f"/api/cameras/{camera['id']}").status_code == 200


def test_journal_trie_cote_serveur_avant_la_pagination(connecte):
    stockage = connecte.app.state.stockage
    for texte, confiance in [("BB22", 0.7), ("", 0.99), ("aa11", 0.9), ("Éé33", 0.8), ("CC44", 0.6)]:
        stockage.ajouter_detection(1, "Portail" if texte != "CC44" else "Garage", "plaque" if texte else "visage", texte, confiance)

    def textes(**parametres):
        return [d["texte"] for d in connecte.get("/api/detections", params=parametres).json()["lignes"]]

    # Sans accents ni majuscules, les vides TOUJOURS en dernier, dans les deux sens
    assert textes(tri="texte", sens="asc") == ["aa11", "BB22", "CC44", "Éé33", ""]
    assert textes(tri="texte", sens="desc") == ["Éé33", "CC44", "BB22", "aa11", ""]
    # Les nombres se trient comme des nombres
    assert textes(tri="confiance", sens="desc")[0] == ""
    assert textes(tri="confiance", sens="asc")[0] == "CC44"
    # Le tri porte sur TOUTES les lignes, pas sur la page affichée : page 2 de 2 lignes = 3e et 4e du classement
    assert textes(tri="texte", sens="asc", taille=2, page=2) == ["CC44", "Éé33"]
    page = connecte.get("/api/detections", params={"taille": 2}).json()
    assert page["total"] == 5 and len(page["lignes"]) == 2
    # Filtres : type, caméra (par recherche sans accents), colonne de tri inconnue = tri par date
    assert textes(type="visage") == [""]
    assert textes(recherche="ee3") == ["Éé33"]
    assert textes(recherche="GARAGE") == ["CC44"]
    assert len(textes(tri="colonne; DROP TABLE detections")) == 5
    assert connecte.delete("/api/detections").json()["effacees"] == 5
    assert connecte.get("/api/detections").json()["total"] == 0


def test_reglages_et_changement_de_mot_de_passe(connecte):
    assert connecte.get("/api/reglages").json()["retention_jours"] == 30
    assert connecte.put("/api/reglages", json={"retention_jours": 7}).json()["retention_jours"] == 7
    r = connecte.put("/api/reglages", json={"retention_jours": -1})
    assert r.status_code == 422 and "au moins 0" in r.json()["detail"]
    ancien_jeton = connecte.headers["Authorization"]
    assert connecte.put("/api/mot-de-passe", json={"ancien": "faux", "nouveau": "nouveau-secret-1"}).status_code == 403
    r = connecte.put("/api/mot-de-passe", json={"ancien": MOT_DE_PASSE, "nouveau": "nouveau-secret-1"})
    assert r.status_code == 200
    # L'ancienne session est fermée partout ; la nouvelle fonctionne
    assert connecte.get("/api/cameras", headers={"Authorization": ancien_jeton}).status_code == 401
    assert connecte.get("/api/cameras", headers={"Authorization": f"Bearer {r.json()['jeton']}"}).status_code == 200
    # Le mot de passe n'est gardé que sous forme d'empreinte
    assert "nouveau-secret-1" not in connecte.app.state.stockage.lire_reglage("mot_de_passe")


def test_site_et_adresses_inconnues(client):
    assert "Vigie" in client.get("/").text
    assert "Vigie" in client.get("/cameras/12").text                # page gérée par le site lui-même
    assert client.get("/api/inconnue").status_code == 404
    # Aucune sortie du dossier du site
    assert "Vigie" in client.get("/..%2F..%2Fdonnees%2Fvigie.db").text
    assert client.get("/api/version").headers["cache-control"] == "no-store"


def test_telephone_comme_camera(connecte):
    """Un téléphone envoie ses images : liaison par code secret, refus des faux codes, redressement, détection au journal."""
    import threading
    import time

    import cv2

    fiche = {"nom": "Téléphone du portail", "protocole": "telephone", "detecter_visages": True, "detecter_plaques": False, "cadence": 10}
    camera = connecte.post("/api/cameras", json=fiche).json()
    assert camera["adresse"] == "Téléphone (application Vigie)"
    assert "mot_de_passe" not in camera and "cle" not in str(camera)             # la clé ne sort JAMAIS de la fiche
    identifiant = camera["id"]
    code = connecte.get(f"/api/cameras/{identifiant}/liaison").json()["code"]
    numero, cle = code.split(".", 1)
    assert numero == str(identifiant) and len(cle) >= 16

    # Le code de liaison est réservé à la personne connectée
    anonyme = TestClient(connecte.app)
    assert anonyme.get(f"/api/cameras/{identifiant}/liaison").status_code == 401

    # Refus : mauvaise clé (401), caméra inconnue (404), corps qui n'est pas un JPEG (422)
    jpeg = open(os.path.join(os.path.dirname(__file__), "images", "visage.jpg"), "rb").read()
    envoi = lambda i, c, corps, rot="0": anonyme.put(f"/api/telephone/{i}/image", content=corps, headers={"X-Cle-Vigie": c, "X-Rotation": rot})
    assert envoi(identifiant, "mauvaise", jpeg).status_code == 401
    assert envoi(9999, cle, jpeg).status_code == 404
    assert envoi(identifiant, cle, b"pas une image").status_code == 422
    assert envoi(identifiant, cle, b"\xff\xd8" + b"0" * 3_100_000).status_code == 413

    # Le téléphone tient l'image « couchée » : il demande une rotation de 90° ; la passerelle la redresse avant la détection
    couchee = cv2.imencode(".jpg", cv2.rotate(cv2.imdecode(__import__("numpy").frombuffer(jpeg, "uint8"), 1), cv2.ROTATE_90_COUNTERCLOCKWISE))[1].tobytes()
    arret = threading.Event()

    def telephone():
        while not arret.is_set():
            envoi(identifiant, cle, couchee, "90")
            time.sleep(0.1)

    fil = threading.Thread(target=telephone, daemon=True)
    fil.start()
    try:
        fin, lignes = time.monotonic() + 60, []
        while time.monotonic() < fin and not lignes:
            connecte.get(f"/api/cameras/{identifiant}/etat?regarder=true")
            time.sleep(0.3)
            lignes = connecte.get("/api/detections").json()["lignes"]
        assert lignes and lignes[0]["type"] == "visage"
        etat = connecte.get(f"/api/cameras/{identifiant}/etat").json()
        assert etat["etat"] == "en_direct" and (etat["largeur"], etat["hauteur"]) == tuple(cv2.imdecode(__import__("numpy").frombuffer(jpeg, "uint8"), 1).shape[1::-1])
        # « Tester la connexion » montre la dernière image reçue
        essai = connecte.post("/api/cameras/tester", json={**fiche, "id": identifiant}).json()
        assert essai["image"].startswith("data:image/jpeg;base64,")
    finally:
        arret.set()
        fil.join(5)

    # Nouveau code : l'ancien est refusé tout de suite
    nouveau = connecte.post(f"/api/cameras/{identifiant}/liaison/renouveler").json()["code"]
    assert nouveau != code
    assert envoi(identifiant, cle, jpeg).status_code == 401
    assert envoi(identifiant, nouveau.split(".", 1)[1], jpeg).status_code == 200
    # Modifier la fiche ne change pas la clé (le téléphone déjà lié reste accepté)
    connecte.put(f"/api/cameras/{identifiant}", json={**fiche, "nom": "Portail"})
    assert connecte.get(f"/api/cameras/{identifiant}/liaison").json()["code"] == nouveau
    # Une caméra qui n'est pas un téléphone n'a pas de code de liaison
    autre = connecte.post("/api/cameras", json={"nom": "Autre", "protocole": "usb", "chemin": "0"}).json()
    assert connecte.get(f"/api/cameras/{autre['id']}/liaison").status_code == 404
    assert connecte.delete(f"/api/cameras/{identifiant}").status_code == 200


def test_sondage_du_reseau(connecte, monkeypatch):
    # Le sondage lui-même est simulé : aucun paquet ne part pendant les tests
    import reseau
    monkeypatch.setattr(reseau, "sonder", lambda dossier: {"reseau": "192.168.1.0/24", "ip_locale": "192.168.1.69", "routeur": "192.168.1.254",
                                                           "liste_complete": True, "appareils": [{"ip": "192.168.1.65", "camera": "possible"}]})
    r = connecte.post("/api/reseau/sonder")
    assert r.status_code == 200 and r.json()["appareils"][0]["ip"] == "192.168.1.65"

    def sans_reseau(dossier):
        raise reseau.ErreurReseau("Recherche impossible : la passerelle n'a pas d'accès au réseau local.")
    monkeypatch.setattr(reseau, "sonder", sans_reseau)
    r = connecte.post("/api/reseau/sonder")
    assert r.status_code == 502 and "réseau local" in r.json()["detail"]


def test_trouver_le_reglage_exige_la_connexion_et_explique_l_echec(client, connecte, monkeypatch):
    # Sans jeton : refusé
    assert client.post("/api/cameras/trouver", json={"hote": "192.0.2.9"}, headers={"Authorization": "Bearer faux"}).status_code == 401
    import serveur
    monkeypatch.setattr(serveur.modeles, "trouver", lambda *a, **k: {"fiche": None, "essais": 7})
    r = connecte.post("/api/cameras/trouver", json={"hote": "192.0.2.9", "marque": "Xiaomi"})
    assert r.status_code == 404 and "Mi Home" in r.json()["detail"] and "7 essais" in r.json()["detail"]


def test_pilotage_par_l_api(connecte, monkeypatch):
    """Fiche avec pilotage, pavé du direct (bouger / arrêter / aller), arrêt d'office, et fiche Tuya contrôlée."""
    import time

    import pilotage

    ordres = []

    class FauxPilote:
        def preparer(self): ordres.append("preparer")
        def bouger(self, pan, tilt, zoom): ordres.append(("bouger", pan, tilt, zoom))
        def arreter(self): ordres.append("arreter")
        def positions(self): return [{"jeton": "1", "nom": "Portail"}]
        def aller(self, position): ordres.append(("aller", position))
        def fermer(self): ordres.append("fermer")

    monkeypatch.setattr(pilotage, "creer", lambda camera, hote: (FauxPilote(), 2020))
    fiche = {"nom": "Dôme", "protocole": "rtsp", "hote": "192.0.2.20", "port": 554, "chemin": "/stream1", "pilotage": "onvif"}
    camera = connecte.post("/api/cameras", json=fiche).json()
    assert camera["pilotage"] == "onvif" and camera["pilotage_port"] is None
    ident = camera["id"]
    assert connecte.get(f"/api/cameras/{ident}/pilotage").json() == {"type": "onvif", "positions": [{"jeton": "1", "nom": "Portail"}]}
    assert connecte.post(f"/api/cameras/{ident}/pilotage", json={"action": "bouger", "pan": 1}).status_code == 200
    assert connecte.post(f"/api/cameras/{ident}/pilotage", json={"action": "arreter"}).status_code == 200
    assert connecte.post(f"/api/cameras/{ident}/pilotage", json={"action": "aller", "position": "1"}).status_code == 200
    assert ordres[-3:] == [("bouger", 1.0, 0.0, 0.0), "arreter", ("aller", "1")]
    # Refus : ordre inconnu, vitesse hors bornes, type de pilotage inconnu, webcam USB « pilotée »
    assert connecte.post(f"/api/cameras/{ident}/pilotage", json={"action": "danser"}).status_code == 422
    assert connecte.post(f"/api/cameras/{ident}/pilotage", json={"action": "bouger", "pan": 5}).status_code == 422
    assert connecte.post("/api/cameras", json={**fiche, "pilotage": "magie"}).status_code == 422
    assert connecte.post("/api/cameras", json={"nom": "W", "protocole": "usb", "chemin": "0", "pilotage": "onvif"}).status_code == 422
    # Essai du formulaire : rend le port trouvé
    assert connecte.post("/api/pilotage/essayer", json={**fiche, "nom": ""}).json() == {"port": 2020, "positions": 1}
    # Caméra sans pilotage : rien à piloter, jamais d'erreur à l'ouverture du direct
    fixe = connecte.post("/api/cameras", json={**fiche, "nom": "Fixe", "pilotage": ""}).json()
    assert connecte.get(f"/api/cameras/{fixe['id']}/pilotage").json() == {"type": "", "positions": []}
    # Modifier la fiche referme le pilote gardé en mémoire
    connecte.put(f"/api/cameras/{ident}", json={**fiche, "pilotage_port": 8899})
    assert "fermer" in ordres
    # La référence du formulaire donne les listes finies (pilotages, centres Tuya, conseils de marques)
    ref = connecte.get("/api/reference").json()
    assert [p["code"] for p in ref["pilotages"]][:2] == ["", "onvif"] and len(ref["fabricants"]) >= 60
    assert any(c["hote"] == "openapi.tuyaeu.com" for c in ref["centres_tuya"]) and ref["conseils"]
    # Fiche Tuya : centre de données hors liste refusé ; fiche correcte acceptée, secret jamais rendu
    tuya_ok = {"nom": "Salon", "protocole": "tuya", "hote": "openapi.tuyaeu.com", "chemin": "bf12345678abcdef", "utilisateur": "idprojet", "mot_de_passe": "secretprojet"}
    assert connecte.post("/api/cameras", json={**tuya_ok, "hote": "exemple.invalid"}).status_code == 422
    r = connecte.post("/api/cameras", json=tuya_ok).json()
    assert r["adresse"] == "Tuya (appareil bf12…cdef)" and "secretprojet" not in str(r)
    time.sleep(0.05)
