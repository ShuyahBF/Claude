# Tests du filtre des événements (logique pure) et de la chaîne complète sur un FICHIER vidéo :
# lecture du flux → détection d'un visage et lecture d'une plaque → lignes au journal avec leur vignette.
import os
import time

import cv2
import numpy as np
import pytest

from detection import Detecteurs
from flux import ErreurFlux, FiltreEvenements, Lecteur, essayer_connexion, purger_anciennes
from stockage import Stockage

IMAGES = os.path.join(os.path.dirname(os.path.abspath(__file__)), "images")


def test_plaque_notee_apres_deux_lectures_puis_silence():
    f = FiltreEvenements()
    assert f.plaques_a_noter(["11AB1234"], 0.0) == []              # 1re lecture : pas encore sûre
    assert f.plaques_a_noter(["11AB1234"], 0.5) == ["11AB1234"]    # 2e lecture en moins de 5 s : notée
    assert f.plaques_a_noter(["11AB1234"], 1.0) == []              # voiture toujours là : pas de doublon
    assert f.plaques_a_noter(["11AB1234"], 30.0) == []
    # Plus d'une minute après : la voiture est revenue, nouvelle ligne (après deux lectures de nouveau)
    assert f.plaques_a_noter(["11AB1234"], 70.0) == []
    assert f.plaques_a_noter(["11AB1234"], 70.5) == ["11AB1234"]


def test_lecture_isolee_jamais_notee():
    f = FiltreEvenements()
    assert f.plaques_a_noter(["11AB1Z34"], 0.0) == []
    assert f.plaques_a_noter(["11AB1Z34"], 6.0) == []              # deux lectures trop espacées : erreurs de lecture probables
    assert f.plaques_a_noter(["AA", "BB"], 7.0) == []


def test_passage_d_un_visage():
    f = FiltreEvenements()
    assert f.nouveau_passage(1, 0.0) is False                      # vu une fois : à confirmer
    assert f.nouveau_passage(1, 0.5) is True                       # confirmé : un passage
    assert f.nouveau_passage(2, 1.0) is False                      # même passage
    assert f.nouveau_passage(0, 2.0) is False                      # visage perdu un instant : le passage continue
    assert f.nouveau_passage(1, 3.0) is False
    assert f.nouveau_passage(1, 3.5) is False
    assert f.nouveau_passage(0, 10.0) is False                     # plus de 5 s sans visage : passage terminé
    assert f.nouveau_passage(1, 11.0) is False
    assert f.nouveau_passage(1, 11.5) is True                      # nouveau passage


def fabriquer_video(chemin: str):
    """Vidéo d'essai de 4 secondes : 2 s de l'image de la plaque, puis 2 s de l'image du visage (640 x 480)."""
    def cadrer(nom):
        image = cv2.imread(os.path.join(IMAGES, nom))
        h, l = image.shape[:2]
        rapport = min(640 / l, 480 / h)
        image = cv2.resize(image, (int(l * rapport), int(h * rapport)))
        fond = np.zeros((480, 640, 3), np.uint8)
        fond[: image.shape[0], : image.shape[1]] = image
        return fond

    ecrivain = cv2.VideoWriter(chemin, cv2.VideoWriter_fourcc(*"MJPG"), 10, (640, 480))
    assert ecrivain.isOpened()
    for nom in ("plaque.jpg", "visage.jpg"):
        image = cadrer(nom)
        for _ in range(20):
            ecrivain.write(image)
    ecrivain.release()


@pytest.fixture()
def stockage(tmp_path):
    s = Stockage(str(tmp_path))
    yield s
    s.fermer()


def test_essai_de_connexion_sur_un_fichier(stockage):
    fabriquer_video(os.path.join(stockage.dossier_videos, "essai.avi"))
    image = essayer_connexion({"protocole": "fichier", "chemin": "essai.avi"}, stockage.dossier_videos)
    assert image.shape == (480, 640, 3)
    with pytest.raises(ErreurFlux, match="introuvable"):
        essayer_connexion({"protocole": "fichier", "chemin": "absent.avi"}, stockage.dossier_videos)
    with pytest.raises(ErreurFlux, match="adresse de la caméra"):
        essayer_connexion({"protocole": "rtsp", "hote": ""}, stockage.dossier_videos)


def test_chaine_complete_visage_et_plaque(stockage):
    fabriquer_video(os.path.join(stockage.dossier_videos, "essai.avi"))
    camera_id = stockage.ajouter_camera({"nom": "Entrée", "protocole": "fichier", "chemin": "essai.avi",
                                         "detecter_visages": 1, "detecter_plaques": 1, "cadence": 10})
    lecteur = Lecteur(stockage.camera(camera_id), stockage, Detecteurs())
    lecteur.start()
    try:
        fin = time.monotonic() + 60                                 # large : le premier lancement télécharge les modèles des plaques
        types = set()
        while time.monotonic() < fin and types != {"visage", "plaque"}:
            time.sleep(0.3)
            types = {d["type"] for d in stockage.detections()["lignes"]}
        assert lecteur.etat == "en_direct"
        assert lecteur.image_jpeg()[:2] == b"\xff\xd8"              # une image JPEG est prête pour le direct
        assert lecteur.resume()["largeur"] == 640
    finally:
        lecteur.arreter()
        lecteur.join(5)
    lignes = stockage.detections()["lignes"]
    plaque = next(d for d in lignes if d["type"] == "plaque")
    visage = next(d for d in lignes if d["type"] == "visage")
    assert plaque["texte"] == "5AU5341" and plaque["camera_nom"] == "Entrée" and plaque["confiance"] > 0.9
    assert visage["texte"] == "1 visage"
    # Chaque ligne a sa vignette sur le disque
    for d in (plaque, visage):
        assert os.path.isfile(os.path.join(stockage.dossier_vignettes, d["vignette"]))
    # La vidéo tourne en boucle pendant l'essai, mais la même plaque n'est notée qu'une fois par minute
    assert sum(1 for d in lignes if d["type"] == "plaque") == 1


def test_camera_injoignable_passe_en_erreur(stockage):
    camera_id = stockage.ajouter_camera({"nom": "Absente", "protocole": "fichier", "chemin": "absent.avi"})
    lecteur = Lecteur(stockage.camera(camera_id), stockage, Detecteurs())
    lecteur.start()
    try:
        fin = time.monotonic() + 5
        while time.monotonic() < fin and lecteur.etat != "erreur":
            time.sleep(0.1)
        assert lecteur.etat == "erreur" and "introuvable" in lecteur.message
        assert lecteur.image_jpeg() is None
    finally:
        lecteur.arreter()
        lecteur.join(5)
    assert lecteur.etat == "arret"


def test_purge_selon_la_duree_de_conservation(stockage):
    ancien = stockage.ajouter_detection(1, "Cam", "plaque", "AA1111", 0.9)
    recent = stockage.ajouter_detection(1, "Cam", "plaque", "BB2222", 0.9)
    # On vieillit la première ligne de 40 jours et on lui donne une vignette
    stockage._base.execute("UPDATE detections SET date = '2020-01-01T00:00:00+00:00', vignette = 'v.jpg' WHERE id = ?", (ancien,))
    stockage._base.commit()
    open(os.path.join(stockage.dossier_vignettes, "v.jpg"), "wb").close()
    assert purger_anciennes(stockage) == 1                          # 30 jours par défaut
    assert [d["id"] for d in stockage.detections()["lignes"]] == [recent]
    assert not os.path.exists(os.path.join(stockage.dossier_vignettes, "v.jpg"))
    stockage.ecrire_reglage("retention_jours", "0")                 # 0 = tout garder
    assert purger_anciennes(stockage) == 0
