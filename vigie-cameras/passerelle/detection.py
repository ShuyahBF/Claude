# =============================================================================
# Vigie — les deux détections branchées sur le flux vidéo
# =============================================================================
#   1. VISAGES (personnes)   : modèle YuNet d'OpenCV (fichier modeles/*.onnx,
#      232 Ko, fourni avec la passerelle). Il REPÈRE un visage dans l'image
#      (un cadre) ; il ne dit PAS à qui il appartient : aucune identification.
#   2. PLAQUES (véhicules)   : bibliothèque « fast-alpr » : repère la plaque
#      puis LIT ses caractères (et estime le pays). Ses deux modèles (11 Mo)
#      sont téléchargés une fois, au premier usage, puis gardés sur le PC.
# Tout se calcule SUR la passerelle : aucune image ne part vers Internet.
#
# Pour un développeur WinDev : chaque détection rend un tableau de structures
#   {type, x, y, l, h, confiance, texte, region}
# où (x, y) est le coin haut-gauche du cadre, (l, h) sa largeur et sa hauteur,
# en pixels de l'image d'origine.
# =============================================================================
import logging
import os
import threading

import cv2
import numpy as np

journal = logging.getLogger("vigie.detection")

DOSSIER_MODELES = os.path.join(os.path.dirname(os.path.abspath(__file__)), "modeles")
MODELE_VISAGES = "face_detection_yunet_2023mar.onnx"

LARGEUR_ANALYSE_VISAGES = 960        # une image plus large est réduite avant l'analyse (plus rapide, même résultat utile)
SEUIL_VISAGE = 0.7                   # en dessous, le « visage » est trop incertain pour être gardé
SEUIL_PLAQUE = 0.4                   # seuil du repérage de la plaque (la lecture a son propre contrôle, voir flux.py)

# Couleurs des cadres (ordre Bleu, Vert, Rouge d'OpenCV) : charte Vigie
COULEUR_VISAGE = (134, 124, 14)      # sarcelle #0e7c86
COULEUR_PLAQUE = (5, 183, 242)       # ambre #f2b705


class DetecteurVisages:
    """Un détecteur de visages. À créer UNE FOIS PAR FIL de lecture : l'objet OpenCV garde en mémoire la taille
    de la dernière image et n'est pas prévu pour être partagé entre deux caméras."""

    def __init__(self, chemin_modele: str):
        self._yunet = cv2.FaceDetectorYN.create(chemin_modele, "", (320, 320), SEUIL_VISAGE, 0.3, 50)
        self._taille = (0, 0)

    def detecter(self, image: np.ndarray) -> list:
        hauteur, largeur = image.shape[:2]
        # Réduction des grandes images : le détecteur travaille sur 960 px de large au plus
        echelle = min(1.0, LARGEUR_ANALYSE_VISAGES / float(largeur))
        petite = cv2.resize(image, (int(largeur * echelle), int(hauteur * echelle))) if echelle < 1.0 else image
        taille = (petite.shape[1], petite.shape[0])
        if taille != self._taille:
            self._yunet.setInputSize(taille)
            self._taille = taille
        _, visages = self._yunet.detect(petite)
        resultat = []
        for v in (visages if visages is not None else []):
            # v = [x, y, largeur, hauteur, 10 coordonnées de repères (yeux, nez, bouche), score]
            x, y, l, h = (float(n) / echelle for n in v[:4])
            x, y = max(0, int(x)), max(0, int(y))
            l, h = min(int(l), largeur - x), min(int(h), hauteur - y)
            if l < 12 or h < 12:
                continue                                           # trop petit pour être exploitable
            resultat.append({"type": "visage", "x": x, "y": y, "l": l, "h": h,
                             "confiance": round(float(v[-1]), 3), "texte": "", "region": ""})
        return resultat


class Detecteurs:
    """Point d'entrée unique des détections. Charge les modèles à la demande et dit lesquels sont disponibles."""

    def __init__(self, dossier_modeles: str = DOSSIER_MODELES):
        self.chemin_visages = os.path.join(dossier_modeles, MODELE_VISAGES)
        self._lecteur_plaques = None
        self._erreur_plaques = ""
        self._verrou_plaques = threading.Lock()

    # ------------------------------------------------------------------ visages
    def visages_disponibles(self) -> bool:
        return os.path.isfile(self.chemin_visages) and hasattr(cv2, "FaceDetectorYN")

    def nouveau_detecteur_visages(self):
        """Rend un détecteur de visages pour un fil de lecture, ou None si le modèle manque."""
        if not self.visages_disponibles():
            return None
        try:
            return DetecteurVisages(self.chemin_visages)
        except cv2.error as e:
            journal.warning("Modèle de visages illisible : %s", e)
            return None

    # ------------------------------------------------------------------ plaques
    def _charger_plaques(self):
        """Charge fast-alpr au premier besoin. Un échec (bibliothèque absente, pas d'Internet au premier lancement)
        est retenu et expliqué à l'écran : la passerelle continue de fonctionner sans la lecture des plaques."""
        if self._lecteur_plaques is not None or self._erreur_plaques:
            return
        try:
            from fast_alpr import ALPR                           # import tardif : la bibliothèque est optionnelle
            self._lecteur_plaques = ALPR(detector_conf_thresh=SEUIL_PLAQUE)
        except ImportError:
            self._erreur_plaques = "La bibliothèque de lecture des plaques (fast-alpr) n'est pas installée sur la passerelle."
        except Exception as e:                                    # noqa: BLE001 — téléchargement du modèle impossible, fichier abîmé…
            journal.warning("Lecture des plaques indisponible : %s", e)
            self._erreur_plaques = ("Les modèles de lecture des plaques n'ont pas pu être chargés : "
                                    "au premier lancement, la passerelle doit avoir accès à Internet pour les télécharger.")

    def plaques(self, image: np.ndarray) -> list:
        """Repère et lit les plaques de l'image. Liste vide si la lecture est indisponible."""
        with self._verrou_plaques:                                # un seul calcul à la fois : le modèle est partagé entre les caméras
            self._charger_plaques()
            if self._lecteur_plaques is None:
                return []
            trouvees = self._lecteur_plaques.predict(image)
        hauteur, largeur = image.shape[:2]
        resultat = []
        for p in trouvees:
            cadre = p.detection.bounding_box
            x, y = max(0, int(cadre.x1)), max(0, int(cadre.y1))
            l, h = min(int(cadre.x2), largeur) - x, min(int(cadre.y2), hauteur) - y
            if l < 8 or h < 4:
                continue
            texte, confiance, region = "", float(p.detection.confidence), ""
            if p.ocr is not None and p.ocr.text:
                texte = "".join(c for c in p.ocr.text.upper() if c.isalnum())
                notes = p.ocr.confidence
                # La lecture rend une note par caractère : on garde la moyenne
                confiance = float(sum(notes) / len(notes)) if isinstance(notes, (list, tuple)) and notes else float(notes or 0)
                region = p.ocr.region or ""
            resultat.append({"type": "plaque", "x": x, "y": y, "l": l, "h": h,
                             "confiance": round(confiance, 3), "texte": texte, "region": region})
        return resultat

    def disponibilite(self, verifier_plaques: bool = False) -> dict:
        """État des deux détections pour l'écran. `verifier_plaques=True` charge réellement le modèle des plaques
        (peut durer quelques secondes au premier lancement)."""
        if verifier_plaques:
            with self._verrou_plaques:
                self._charger_plaques()
        return {
            "visages": {"disponible": self.visages_disponibles(),
                        "message": "" if self.visages_disponibles() else "Le modèle de visages est absent du dossier « modeles » de la passerelle."},
            "plaques": {"disponible": not self._erreur_plaques, "message": self._erreur_plaques},
        }


def dessiner(image: np.ndarray, detections: list) -> np.ndarray:
    """Trace les cadres sur une COPIE de l'image : sarcelle pour un visage, ambre pour une plaque (avec le texte lu au-dessus)."""
    copie = image.copy()
    epaisseur = max(2, image.shape[1] // 480)
    for d in detections:
        couleur = COULEUR_PLAQUE if d["type"] == "plaque" else COULEUR_VISAGE
        x, y, l, h = d["x"], d["y"], d["l"], d["h"]
        cv2.rectangle(copie, (x, y), (x + l, y + h), couleur, epaisseur)
        if d["type"] == "plaque" and d.get("texte"):
            echelle = max(0.6, image.shape[1] / 1100)
            (tl, th), _ = cv2.getTextSize(d["texte"], cv2.FONT_HERSHEY_SIMPLEX, echelle, 2)
            haut = max(0, y - th - 10)
            # Étiquette pleine derrière le texte pour qu'il reste lisible sur n'importe quel fond
            cv2.rectangle(copie, (x, haut), (x + tl + 10, haut + th + 10), couleur, -1)
            cv2.putText(copie, d["texte"], (x + 5, haut + th + 4), cv2.FONT_HERSHEY_SIMPLEX, echelle, (20, 20, 20), 2, cv2.LINE_AA)
    return copie


def decouper(image: np.ndarray, d: dict, marge: float = 0.35) -> np.ndarray:
    """Découpe la zone d'une détection avec une marge autour (vignette gardée au journal)."""
    hauteur, largeur = image.shape[:2]
    mx, my = int(d["l"] * marge), int(d["h"] * marge)
    x1, y1 = max(0, d["x"] - mx), max(0, d["y"] - my)
    x2, y2 = min(largeur, d["x"] + d["l"] + mx), min(hauteur, d["y"] + d["h"] + my)
    return image[y1:y2, x1:x2]
