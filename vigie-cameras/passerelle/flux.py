# =============================================================================
# Vigie — lecture des flux vidéo et branchement des détections
# =============================================================================
# Pour un développeur WinDev : chaque caméra regardée a son propre « thread »
# (class Lecteur) qui :
#   1. ouvre le flux selon le protocole de la fiche (RTSP, ONVIF, MJPEG…) ;
#   2. lit les images en continu et garde la DERNIÈRE en mémoire ;
#   3. quelques fois par seconde (la « cadence »), passe l'image aux détections
#      (visages, plaques) et note les événements nouveaux au journal ;
#   4. se reconnecte seul si le flux tombe (attente de plus en plus longue).
# Le Gestionnaire tient la liste des lecteurs : il démarre celui d'une caméra
# quand quelqu'un la regarde (ou si sa surveillance continue est active) et
# l'arrête quand plus personne ne la regarde.
# =============================================================================
import logging
import os
import threading
import time
from datetime import datetime, timedelta, timezone

import cv2
import httpx
import numpy as np

import onvif
import tuya
from detection import Detecteurs, decouper, dessiner
from protocoles import ErreurCamera, construire_adresse, decomposer_flux, hote_propre
from stockage import Stockage

journal = logging.getLogger("vigie.flux")

# RTSP par TCP : plus fiable que l'UDP à travers le Wi-Fi et les routeurs (images moins abîmées).
os.environ.setdefault("OPENCV_FFMPEG_CAPTURE_OPTIONS", "rtsp_transport;tcp")

DELAI_OUVERTURE_MS = 8000            # au-delà, la caméra est considérée comme injoignable
DELAI_LECTURE_MS = 8000              # au-delà sans image, le flux est considéré comme tombé
LARGEUR_DIFFUSION = 1280             # l'image envoyée aux écrans est réduite à cette largeur au plus
ARRET_SANS_SPECTATEUR_S = 30         # un lecteur non surveillé s'arrête 30 s après le dernier regard


class ErreurFlux(RuntimeError):
    """Flux impossible à ouvrir ou interrompu : message en français, affichable tel quel."""


# -----------------------------------------------------------------------------
# Sources d'images : une classe par façon d'obtenir une image
# -----------------------------------------------------------------------------
class SourceVideo:
    """Flux lu par OpenCV / FFmpeg : RTSP, RTSPS, RTMP, MJPEG, HLS, SRT, webcam USB, fichier vidéo."""

    def __init__(self, adresse, fichier: bool = False):
        self._fichier = fichier
        self._adresse = adresse
        self._capture = None
        self._pause = 0.0
        self._ouvrir()

    def _ouvrir(self):
        if isinstance(self._adresse, int):
            self._capture = cv2.VideoCapture(self._adresse)        # webcam : pilote par défaut du système
        else:
            self._capture = cv2.VideoCapture(self._adresse, cv2.CAP_FFMPEG, [
                cv2.CAP_PROP_OPEN_TIMEOUT_MSEC, DELAI_OUVERTURE_MS, cv2.CAP_PROP_READ_TIMEOUT_MSEC, DELAI_LECTURE_MS])
        if not self._capture.isOpened():
            self.fermer()
            if isinstance(self._adresse, int):
                raise ErreurFlux("Aucune webcam à ce numéro sur le PC de la passerelle.")
            if self._fichier:
                raise ErreurFlux("Fichier vidéo introuvable ou illisible dans le dossier « videos » de la passerelle.")
            raise ErreurFlux("Connexion impossible : vérifiez l'adresse, le port, le chemin du flux, l'identifiant et le mot de passe.")
        if self._fichier:
            # Un fichier se lit aussi vite que le disque le permet : on le ralentit à sa vitesse normale
            ips = self._capture.get(cv2.CAP_PROP_FPS) or 25
            self._pause = 1.0 / min(max(ips, 1), 60)

    def lire(self):
        """Rend l'image suivante (tableau numpy), ou None si le flux est tombé."""
        ok, image = self._capture.read()
        if not ok and self._fichier:
            # Fin du fichier : on reprend au début (lecture en boucle pour les essais)
            self._capture.set(cv2.CAP_PROP_POS_FRAMES, 0)
            ok, image = self._capture.read()
        if self._pause:
            time.sleep(self._pause)
        return image if ok else None

    def fermer(self):
        if self._capture is not None:
            self._capture.release()
            self._capture = None


class SourceInstantane:
    """Caméra qui ne donne qu'une photo JPEG par le web : on la redemande deux fois par seconde."""

    def __init__(self, adresse: str, utilisateur: str, mot_de_passe: str):
        self._adresse = adresse
        self._utilisateur, self._mot_de_passe = utilisateur, mot_de_passe
        identification = httpx.BasicAuth(utilisateur, mot_de_passe) if utilisateur else None
        self._client = httpx.Client(timeout=DELAI_OUVERTURE_MS / 1000, verify=False, auth=identification, follow_redirects=True)  # noqa: S501 — caméra locale
        self._premiere = self._telecharger()                       # vérifie tout de suite que la caméra répond

    def _telecharger(self):
        try:
            reponse = self._client.get(self._adresse)
            if reponse.status_code == 401 and self._utilisateur and "digest" in reponse.headers.get("www-authenticate", "").lower():
                # La caméra réclame l'identification « Digest » au lieu de « Basic » : on recommence avec
                self._client.auth = httpx.DigestAuth(self._utilisateur, self._mot_de_passe)
                reponse = self._client.get(self._adresse)
        except httpx.HTTPError as e:
            raise ErreurFlux("Caméra injoignable : vérifiez l'adresse, le port et le réseau.") from e
        if reponse.status_code in (401, 403):
            raise ErreurFlux("La caméra refuse l'identifiant ou le mot de passe.")
        if reponse.status_code >= 400:
            raise ErreurFlux(f"La caméra a répondu par une erreur ({reponse.status_code}) : vérifiez le chemin de l'image.")
        image = cv2.imdecode(np.frombuffer(reponse.content, np.uint8), cv2.IMREAD_COLOR)
        if image is None:
            raise ErreurFlux("L'adresse ne rend pas une image JPEG : vérifiez le chemin (ou choisissez le protocole MJPEG).")
        return image

    def lire(self):
        if self._premiere is not None:
            image, self._premiere = self._premiere, None
            return image
        time.sleep(0.5)
        try:
            return self._telecharger()
        except ErreurFlux:
            return None

    def fermer(self):
        self._client.close()


class DepotTelephones:
    """Boîte aux lettres des téléphones qui servent de caméra (mode « caméra » de l'application Vigie).
    Le téléphone ENVOIE ses images à la passerelle (PUT /api/telephone/{id}/image) ; ici on ne garde que la
    DERNIÈRE image de chaque téléphone, avec un numéro qui augmente à chaque image (comme un compteur).
    Le lecteur de la caméra attend une image plus récente que la dernière qu'il a vue."""

    def __init__(self):
        self._attente = threading.Condition()
        self._images = {}                    # id de la caméra → (numéro, octets JPEG, rotation en degrés, heure de réception)

    def deposer(self, camera_id: int, octets: bytes, rotation: int):
        """Appelé à chaque image reçue du téléphone ; réveille le lecteur qui attend."""
        with self._attente:
            numero = self._images.get(camera_id, (0,))[0] + 1
            self._images[camera_id] = (numero, octets, rotation, time.monotonic())
            self._attente.notify_all()

    def numero(self, camera_id: int) -> int:
        with self._attente:
            return self._images.get(camera_id, (0,))[0]

    def attendre(self, camera_id: int, apres: int, delai: float):
        """Attend une image de numéro > `apres`, au plus `delai` secondes. Rend (numéro, octets, rotation) ou None."""
        fin = time.monotonic() + delai
        with self._attente:
            while True:
                actuelle = self._images.get(camera_id)
                if actuelle and actuelle[0] > apres:
                    return actuelle[0], actuelle[1], actuelle[2]
                reste = fin - time.monotonic()
                if reste <= 0:
                    return None
                self._attente.wait(reste)

    def derniere(self, camera_id: int, age_max: float = 10.0):
        """Dernière image reçue si elle a moins de `age_max` secondes (pour « Tester la connexion »), sinon None."""
        with self._attente:
            actuelle = self._images.get(camera_id)
        if actuelle and time.monotonic() - actuelle[3] <= age_max:
            return decoder_image_telephone(actuelle[1], actuelle[2])
        return None

    def oublier(self, camera_id: int):
        with self._attente:
            self._images.pop(camera_id, None)


def decoder_image_telephone(octets: bytes, rotation: int):
    """Transforme les octets JPEG reçus en image, redressée selon la rotation indiquée par le téléphone
    (90 = le téléphone demande de tourner l'image de 90° dans le sens des aiguilles d'une montre). None si le JPEG est abîmé."""
    image = cv2.imdecode(np.frombuffer(octets, np.uint8), cv2.IMREAD_COLOR)
    if image is None:
        return None
    tourner = {90: cv2.ROTATE_90_CLOCKWISE, 180: cv2.ROTATE_180, 270: cv2.ROTATE_90_COUNTERCLOCKWISE}.get(rotation)
    return cv2.rotate(image, tourner) if tourner is not None else image


class SourceTelephone:
    """Téléphone-caméra : les images ne sont pas LUES par la passerelle, elles lui sont ENVOYÉES (voir DepotTelephones)."""
    message_coupure = "Plus d'image du téléphone : l'application Vigie est-elle ouverte en mode caméra, avec « Démarrer L'envoi » ?"

    def __init__(self, depot: DepotTelephones, camera_id: int):
        self._depot, self._camera_id = depot, camera_id
        self._vu = depot.numero(camera_id)                         # on n'attend que les images POSTÉRIEURES à l'ouverture

    def lire(self):
        fin = time.monotonic() + DELAI_LECTURE_MS / 1000
        while time.monotonic() < fin:
            recu = self._depot.attendre(self._camera_id, self._vu, fin - time.monotonic())
            if recu is None:
                return None
            self._vu = recu[0]
            image = decoder_image_telephone(recu[1], recu[2])
            if image is not None:                                  # une image abîmée est ignorée, on attend la suivante
                return image
        return None

    def fermer(self):
        pass


def ouvrir_source(camera: dict, dossier_videos: str, depot: DepotTelephones = None):
    """Ouvre la source d'images d'une fiche de caméra. Lève ErreurFlux (en français) en cas d'échec."""
    try:
        protocole = camera.get("protocole")
        if protocole == "telephone":
            if depot is None:
                raise ErreurFlux("Un téléphone se connecte par l'application Vigie (mode caméra), pas depuis la passerelle.")
            return SourceTelephone(depot, int(camera["id"]))
        if protocole == "onvif":
            # ONVIF : on demande d'abord à la caméra l'adresse de son flux principal, puis on l'ouvre en RTSP
            construire_adresse(camera, False)                      # contrôle de la fiche (hôte, port) : lève ErreurCamera si incomplète
            resultat = onvif.lire_flux(hote_propre(camera.get("hote") or ""), int(camera.get("port") or 80),
                                       camera.get("utilisateur") or "", camera.get("mot_de_passe") or "")
            fiche = {**decomposer_flux(resultat["profils"][0]["flux"]),
                     "utilisateur": camera.get("utilisateur"), "mot_de_passe": camera.get("mot_de_passe")}
            return SourceVideo(construire_adresse(fiche))
        if protocole == "tuya":
            # Tuya / Smart Life : le service officiel de Tuya donne une adresse de flux TEMPORAIRE, redemandée à chaque connexion
            construire_adresse(camera)                             # contrôle de la fiche : lève ErreurCamera si incomplète
            return SourceVideo(tuya.adresse_flux(camera))
        if protocole == "instantane":
            return SourceInstantane(construire_adresse(camera, False), camera.get("utilisateur") or "", camera.get("mot_de_passe") or "")
        if protocole == "fichier":
            return SourceVideo(os.path.join(dossier_videos, construire_adresse(camera)), fichier=True)
        return SourceVideo(construire_adresse(camera))
    except (ErreurCamera, onvif.ErreurOnvif, tuya.ErreurTuya) as e:
        raise ErreurFlux(str(e)) from e


def essayer_connexion(camera: dict, dossier_videos: str, delai: float = 20.0) -> np.ndarray:
    """Essai de connexion du formulaire : ouvre le flux, lit UNE image et referme. Rend l'image.
    L'essai tourne dans un fil à part pour ne jamais bloquer le serveur au-delà de `delai` secondes."""
    resultat = {}

    def essai():
        source = None
        try:
            source = ouvrir_source(camera, dossier_videos)
            for _ in range(30):                                    # les premières images d'un flux sont parfois vides
                image = source.lire()
                if image is not None and image.size:
                    resultat["image"] = image
                    return
            resultat["erreur"] = "Connexion établie, mais la caméra n'envoie aucune image."
        except ErreurFlux as e:
            resultat["erreur"] = str(e)
        except Exception:                                          # noqa: BLE001 — jamais d'erreur technique brute à l'écran
            journal.exception("Essai de connexion")
            resultat["erreur"] = "Essai impossible : erreur inattendue de la passerelle."
        finally:
            if source is not None:
                source.fermer()

    fil = threading.Thread(target=essai, daemon=True)
    fil.start()
    fil.join(delai)
    if "image" in resultat:
        return resultat["image"]
    raise ErreurFlux(resultat.get("erreur") or "La caméra ne répond pas (délai dépassé).")


# -----------------------------------------------------------------------------
# Filtre des événements : ne pas noter 50 fois la même voiture arrêtée devant la caméra
# -----------------------------------------------------------------------------
class FiltreEvenements:
    """Décide QUAND une détection devient une ligne du journal (logique pure, testée dans tests/test_flux.py).
       - plaque : la même lecture doit être vue 2 fois en 5 s (une lecture isolée est souvent une erreur),
                  puis elle n'est plus notée pendant 60 s ;
       - visage : un « passage » est noté quand un visage est vu 2 fois de suite ; le passage se termine
                  après 5 s sans visage (le prochain visage sera un nouveau passage)."""

    def __init__(self, confirmations: int = 2, fenetre_s: float = 5.0, silence_plaque_s: float = 60.0, silence_visage_s: float = 5.0):
        self.confirmations, self.fenetre_s = confirmations, fenetre_s
        self.silence_plaque_s, self.silence_visage_s = silence_plaque_s, silence_visage_s
        self._vues = {}              # plaque → [nombre de lectures, heure de la première]
        self._notees = {}            # plaque → heure de la dernière ligne au journal
        self._suite_visages = 0
        self._passage_en_cours = False
        self._dernier_visage = 0.0

    def plaques_a_noter(self, textes: list, t: float) -> list:
        a_noter = []
        for texte in textes:
            nombre, debut = self._vues.get(texte, (0, t))
            if t - debut > self.fenetre_s:
                nombre, debut = 0, t                               # lecture trop ancienne : on recompte
            nombre += 1
            self._vues[texte] = (nombre, debut)
            if nombre >= self.confirmations and t - self._notees.get(texte, -1e9) > self.silence_plaque_s:
                self._notees[texte] = t
                a_noter.append(texte)
        # Ménage : oublier les lectures et les notes trop anciennes (la mémoire ne grossit pas)
        self._vues = {k: v for k, v in self._vues.items() if t - v[1] <= self.fenetre_s}
        self._notees = {k: v for k, v in self._notees.items() if t - v <= self.silence_plaque_s}
        return a_noter

    def nouveau_passage(self, nombre_visages: int, t: float) -> bool:
        if nombre_visages > 0:
            self._suite_visages += 1
            self._dernier_visage = t
            if not self._passage_en_cours and self._suite_visages >= self.confirmations:
                self._passage_en_cours = True
                return True
            return False
        self._suite_visages = 0
        if self._passage_en_cours and t - self._dernier_visage > self.silence_visage_s:
            self._passage_en_cours = False
        return False


# -----------------------------------------------------------------------------
# Le lecteur d'UNE caméra
# -----------------------------------------------------------------------------
class Lecteur(threading.Thread):
    def __init__(self, camera: dict, stockage: Stockage, detecteurs: Detecteurs, depot: DepotTelephones = None):
        super().__init__(daemon=True, name=f"camera-{camera['id']}")
        self.camera = camera
        self._stockage, self._detecteurs, self._depot = stockage, detecteurs, depot
        self._arret = threading.Event()
        self._verrou = threading.Lock()
        self._image = None                    # dernière image reçue
        self._numero = 0                      # numéro de la dernière image (pour savoir s'il y en a une nouvelle)
        self._detections = []                 # détections de la dernière analyse (tracées sur chaque image jusqu'à la suivante)
        self._jpeg = (0, None)                # (numéro, image compressée) : évite de recompresser la même image pour chaque spectateur
        self._filtre = FiltreEvenements()
        self._derniere_analyse = 0.0
        self.etat = "connexion"               # connexion | en_direct | erreur | arret
        self.message = ""
        self.ips = 0.0                        # images par seconde reçues
        self.dernier_acces = time.monotonic()

    # ------------------------------------------------------------ vie du fil
    def arreter(self):
        self._arret.set()

    def toucher(self):
        """Quelqu'un regarde cette caméra : repousse l'arrêt automatique."""
        self.dernier_acces = time.monotonic()

    def run(self):
        attente = 2.0
        while not self._arret.is_set():
            source = None
            try:
                self.etat, self.message = "connexion", ""
                source = ouvrir_source(self.camera, self._stockage.dossier_videos, self._depot)
                detecteur_visages = self._detecteurs.nouveau_detecteur_visages() if self.camera.get("detecter_visages") else None
                compteur, debut = 0, time.monotonic()
                while not self._arret.is_set():
                    image = source.lire()
                    if image is None or not image.size:
                        raise ErreurFlux(getattr(source, "message_coupure", "Le flux vidéo s'est interrompu : nouvelle tentative en cours."))
                    self.etat, attente = "en_direct", 2.0
                    with self._verrou:
                        self._image = image
                        self._numero += 1
                    # Images par seconde, recalculées chaque seconde
                    compteur += 1
                    ecoule = time.monotonic() - debut
                    if ecoule >= 1.0:
                        self.ips, compteur, debut = round(compteur / ecoule, 1), 0, time.monotonic()
                    self._analyser(image, detecteur_visages)
            except ErreurFlux as e:
                self.etat, self.message = "erreur", str(e)
            except Exception:                                      # noqa: BLE001 — un lecteur ne doit jamais mourir en silence
                journal.exception("Lecteur de la caméra %s", self.camera.get("id"))
                self.etat, self.message = "erreur", "Erreur inattendue de lecture : nouvelle tentative en cours."
            finally:
                if source is not None:
                    source.fermer()
            # Nouvelle tentative après 2 s, 4 s, 8 s… 30 s au plus (ne pas marteler une caméra éteinte)
            if self._arret.wait(attente):
                break
            attente = min(attente * 2, 30.0)
        self.etat = "arret"

    # ------------------------------------------------------------ détections
    def _analyser(self, image, detecteur_visages):
        """Passe l'image aux détections demandées, à la cadence de la fiche (analyses par seconde)."""
        veut_plaques = bool(self.camera.get("detecter_plaques"))
        if detecteur_visages is None and not veut_plaques:
            if self._detections:
                self._detections = []
            return
        cadence = min(max(float(self.camera.get("cadence") or 2), 0.2), 10.0)
        t = time.monotonic()
        if t - self._derniere_analyse < 1.0 / cadence:
            return
        self._derniere_analyse = t
        trouvees = []
        if detecteur_visages is not None:
            trouvees += detecteur_visages.detecter(image)
        if veut_plaques:
            trouvees += self._detecteurs.plaques(image)
        self._detections = trouvees
        self._noter(image, trouvees, t)

    def _noter(self, image, trouvees: list, t: float):
        """Écrit au journal les événements NOUVEAUX (voir FiltreEvenements) avec leur vignette."""
        visages = [d for d in trouvees if d["type"] == "visage"]
        # Une plaque n'est notée que si elle est lisible : 4 caractères au moins, lecture sûre à 60 %
        plaques = {d["texte"]: d for d in trouvees if d["type"] == "plaque" and len(d["texte"]) >= 4 and d["confiance"] >= 0.6}
        for texte in self._filtre.plaques_a_noter(list(plaques), t):
            d = plaques[texte]
            self._enregistrer("plaque", texte, d["confiance"], d.get("region", ""), image, d)
        if self._filtre.nouveau_passage(len(visages), t):
            principal = max(visages, key=lambda d: d["l"] * d["h"])     # le visage le plus grand = le plus proche
            libelle = "1 visage" if len(visages) == 1 else f"{len(visages)} visages"
            self._enregistrer("visage", libelle, principal["confiance"], "", image, principal)

    def _enregistrer(self, type_: str, texte: str, confiance: float, region: str, image, d: dict):
        identifiant = self._stockage.ajouter_detection(self.camera["id"], self.camera.get("nom") or "", type_, texte, confiance, region)
        try:
            nom = f"{identifiant}.jpg"
            ok, jpeg = cv2.imencode(".jpg", decouper(image, d), [cv2.IMWRITE_JPEG_QUALITY, 85])
            if ok:
                with open(os.path.join(self._stockage.dossier_vignettes, nom), "wb") as f:
                    f.write(jpeg.tobytes())
                self._stockage.noter_vignette(identifiant, nom)
        except OSError:
            journal.warning("Vignette de la détection %s non enregistrée (disque plein ?)", identifiant)

    # ------------------------------------------------------------ pour le serveur web
    def image_jpeg(self):
        """Dernière image, cadres tracés, compressée en JPEG. None tant qu'aucune image n'est arrivée."""
        with self._verrou:
            image, numero, detections = self._image, self._numero, list(self._detections)
        if image is None:
            return None
        if self._jpeg[0] == numero:
            return self._jpeg[1]
        dessin = dessiner(image, detections) if detections else image
        if dessin.shape[1] > LARGEUR_DIFFUSION:
            rapport = LARGEUR_DIFFUSION / dessin.shape[1]
            dessin = cv2.resize(dessin, (LARGEUR_DIFFUSION, int(dessin.shape[0] * rapport)))
        ok, jpeg = cv2.imencode(".jpg", dessin, [cv2.IMWRITE_JPEG_QUALITY, 75])
        if not ok:
            return None
        self._jpeg = (numero, jpeg.tobytes())
        return self._jpeg[1]

    def numero(self) -> int:
        return self._numero

    def resume(self) -> dict:
        with self._verrou:
            image, detections = self._image, list(self._detections)
        return {
            "etat": self.etat, "message": self.message, "ips": self.ips,
            "largeur": int(image.shape[1]) if image is not None else 0,
            "hauteur": int(image.shape[0]) if image is not None else 0,
            "visages": sum(1 for d in detections if d["type"] == "visage"),
            "plaques": [d["texte"] for d in detections if d["type"] == "plaque" and d["texte"]],
        }


# -----------------------------------------------------------------------------
# Le gestionnaire de tous les lecteurs
# -----------------------------------------------------------------------------
class Gestionnaire:
    def __init__(self, stockage: Stockage, detecteurs: Detecteurs):
        self._stockage, self._detecteurs = stockage, detecteurs
        self.depot = DepotTelephones()       # images envoyées par les téléphones qui servent de caméra
        self._lecteurs = {}
        self._verrou = threading.Lock()
        self._arret = threading.Event()
        self._menage = None

    def demarrer(self):
        """Au lancement de la passerelle : démarre les caméras en surveillance continue et le fil de ménage."""
        for camera in self._stockage.cameras():
            if camera.get("surveillance"):
                self.lecteur(camera["id"])
        self._menage = threading.Thread(target=self._faire_le_menage, daemon=True, name="menage")
        self._menage.start()

    def lecteur(self, camera_id: int):
        """Rend le lecteur de la caméra, en le démarrant si besoin. None si la caméra n'existe pas."""
        with self._verrou:
            actuel = self._lecteurs.get(camera_id)
            if actuel is not None and actuel.is_alive():
                actuel.toucher()
                return actuel
            camera = self._stockage.camera(camera_id)
            if camera is None:
                return None
            nouveau = Lecteur(camera, self._stockage, self._detecteurs, self.depot)
            self._lecteurs[camera_id] = nouveau
            nouveau.start()
            return nouveau

    def resume(self, camera_id: int) -> dict:
        """État d'une caméra SANS la démarrer (pour la liste des caméras)."""
        with self._verrou:
            actuel = self._lecteurs.get(camera_id)
        if actuel is None or not actuel.is_alive():
            return {"etat": "arret", "message": "", "ips": 0, "largeur": 0, "hauteur": 0, "visages": 0, "plaques": []}
        return actuel.resume()

    def arreter(self, camera_id: int):
        with self._verrou:
            actuel = self._lecteurs.pop(camera_id, None)
        if actuel is not None:
            actuel.arreter()

    def relancer(self, camera_id: int):
        """Après la modification d'une fiche : le lecteur repart avec les nouveaux réglages."""
        self.arreter(camera_id)
        camera = self._stockage.camera(camera_id)
        if camera and camera.get("surveillance"):
            self.lecteur(camera_id)

    def tout_arreter(self):
        self._arret.set()
        with self._verrou:
            lecteurs, self._lecteurs = list(self._lecteurs.values()), {}
        for l in lecteurs:
            l.arreter()

    def _faire_le_menage(self):
        """Toutes les 10 s : arrête les lecteurs que plus personne ne regarde.
        Toutes les heures : efface les détections plus anciennes que la durée de conservation."""
        derniere_purge = 0.0
        while not self._arret.wait(10):
            with self._verrou:
                inutiles = [i for i, l in self._lecteurs.items()
                            if not l.camera.get("surveillance") and time.monotonic() - l.dernier_acces > ARRET_SANS_SPECTATEUR_S]
                arretes = [self._lecteurs.pop(i) for i in inutiles]
            for l in arretes:
                l.arreter()
            if time.monotonic() - derniere_purge > 3600:
                derniere_purge = time.monotonic()
                try:
                    purger_anciennes(self._stockage)
                except Exception:                                  # noqa: BLE001 — le ménage ne doit jamais arrêter la passerelle
                    journal.exception("Purge des anciennes détections")


def purger_anciennes(stockage: Stockage) -> int:
    """Efface les détections plus anciennes que le réglage « conservation » (30 jours par défaut ; 0 = tout garder)."""
    try:
        jours = int(stockage.lire_reglage("retention_jours", "30"))
    except ValueError:
        jours = 30
    if jours <= 0:
        return 0
    limite = (datetime.now(timezone.utc) - timedelta(days=jours)).isoformat(timespec="seconds")
    return stockage.purger_detections(limite)
