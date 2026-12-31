# =============================================================================
# Vigie — serveur web de la passerelle (FastAPI)
# =============================================================================
# C'est le programme à lancer sur le PC du réseau des caméras :
#     uvicorn serveur:app --host 0.0.0.0 --port 8000
# Il fait trois choses :
#   1. l'API (adresses /api/…) : fiches des caméras, essai de connexion,
#      découverte ONVIF, sondage du réseau, vidéo en direct, journal des détections, réglages ;
#   2. la vidéo en direct au format MJPEG (suite d'images JPEG) : lisible par
#      n'importe quel navigateur et par l'application Android, sans module ;
#   3. le site web lui-même (dossier ../site/dist, s'il a été construit).
#
# Pour un développeur WinDev : chaque fonction décorée « @app.get / post… »
# est l'équivalent d'une procédure de webservice REST ; ce qu'elle rend est
# transformé en JSON. « Depends(connecte) » = contrôle de session avant
# d'entrer dans la procédure.
# =============================================================================
import asyncio
import base64
import hmac
import logging
import os
import threading
from contextlib import asynccontextmanager
from datetime import datetime, timezone
from typing import Optional

import cv2
import numpy as np
from fastapi import Depends, FastAPI, Header, HTTPException, Query, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import FileResponse, JSONResponse, Response, StreamingResponse
from pydantic import BaseModel, Field

import modeles
import onvif
import pilotage
import reseau
import tuya
from detection import Detecteurs
from flux import ErreurFlux, Gestionnaire, essayer_connexion, purger_anciennes
from protocoles import CONSEILS, FABRICANTS, PROTOCOLES, ErreurCamera, construire_adresse, decomposer_flux, hote_propre, masquer
from securite import LONGUEUR_MIN_MOT_DE_PASSE, Billets, Limiteur, empreinte, nouveau_jeton, verifier
from stockage import Stockage
from version import VERSION

logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(name)s : %(message)s")
journal = logging.getLogger("vigie")
# La bibliothèque HTTP écrit chaque adresse appelée dans le journal ; or certaines caméras (Foscam) reçoivent leur mot de passe
# DANS l'adresse : ce journal est réduit aux avertissements pour qu'aucun mot de passe n'y soit jamais écrit.
logging.getLogger("httpx").setLevel(logging.WARNING)

ICI = os.path.dirname(os.path.abspath(__file__))

IMAGE_TELEPHONE_MAX = 3_000_000      # octets : au-delà, l'image reçue d'un téléphone est refusée (un JPEG de 1280×720 fait ~100 Ko)


# -----------------------------------------------------------------------------
# Formes des données reçues (contrôlées automatiquement avant d'entrer dans les procédures)
# -----------------------------------------------------------------------------
class MotDePasse(BaseModel):
    mot_de_passe: str = Field(min_length=1, max_length=200)


class ChangementMotDePasse(BaseModel):
    ancien: str = Field(min_length=1, max_length=200)
    nouveau: str = Field(min_length=LONGUEUR_MIN_MOT_DE_PASSE, max_length=200)


class FicheCamera(BaseModel):
    nom: str = Field(min_length=1, max_length=80)
    emplacement: str = Field(default="", max_length=120)
    protocole: str = Field(min_length=1, max_length=20)
    fabricant: str = Field(default="", max_length=60)
    hote: str = Field(default="", max_length=255)
    port: Optional[int] = Field(default=None, ge=1, le=65535)
    chemin: str = Field(default="", max_length=500)
    securise: bool = False
    utilisateur: str = Field(default="", max_length=120)
    # None = « ne pas toucher au mot de passe enregistré » (modification d'une fiche sans le retaper)
    mot_de_passe: Optional[str] = Field(default=None, max_length=200)
    url: str = Field(default="", max_length=1000)
    detecter_visages: bool = True
    detecter_plaques: bool = True
    surveillance: bool = False
    cadence: float = Field(default=2, ge=0.2, le=10)
    # Pilotage (orientation, zoom) : « » = caméra fixe ; port vide = port habituel du type, ou cherché (ONVIF)
    pilotage: str = Field(default="", max_length=20)
    pilotage_port: Optional[int] = Field(default=None, ge=1, le=65535)


class OrdrePilotage(BaseModel):
    """Un appui sur le pavé de pilotage du direct."""
    action: str = Field(max_length=10)                       # « bouger », « arreter » ou « aller »
    pan: float = Field(default=0, ge=-1, le=1)               # -1 gauche … +1 droite
    tilt: float = Field(default=0, ge=-1, le=1)              # -1 bas … +1 haut
    zoom: float = Field(default=0, ge=-1, le=1)              # -1 élargir … +1 rapprocher
    position: str = Field(default="", max_length=64)         # jeton d'une position mémorisée (action « aller »)


class EssaiCamera(FicheCamera):
    nom: str = Field(default="Essai", max_length=80)
    id: Optional[int] = None         # fiche existante : son mot de passe enregistré sert si le champ est laissé vide


class DemandeOnvif(BaseModel):
    hote: str = Field(min_length=1, max_length=255)
    port: int = Field(default=80, ge=1, le=65535)
    utilisateur: str = Field(default="", max_length=120)
    mot_de_passe: str = Field(default="", max_length=200)


class DemandeTrouver(BaseModel):
    """« Trouver le réglage tout seul » : l'adresse et le mot de passe suffisent."""
    hote: str = Field(min_length=1, max_length=255)
    utilisateur: str = Field(default="admin", max_length=120)
    mot_de_passe: str = Field(default="", max_length=200)
    marque: str = Field(default="", max_length=80)          # fabricant reconnu par la recherche du réseau (facultatif)
    ports: list = Field(default_factory=list, max_length=20)  # ports vus ouverts (facultatif)


class Reglages(BaseModel):
    retention_jours: int = Field(ge=0, le=3650)


# Libellés lisibles des champs, pour les refus de saisie en français
LIBELLES = {
    "nom": "Nom", "emplacement": "Emplacement", "protocole": "Protocole", "fabricant": "Fabricant", "hote": "Adresse de la caméra",
    "port": "Port", "chemin": "Chemin du flux", "utilisateur": "Identifiant", "mot_de_passe": "Mot de passe", "url": "Adresse complète",
    "cadence": "Analyses par seconde", "pilotage": "Pilotage", "pilotage_port": "Port de pilotage", "retention_jours": "Durée de conservation", "ancien": "Mot de passe actuel", "nouveau": "Nouveau mot de passe",
}


def refus_en_francais(erreur: dict) -> str:
    """Traduit UN refus de saisie (d'après son TYPE, jamais d'après le texte anglais) en phrase française."""
    champ = LIBELLES.get(str(erreur.get("loc", ["", ""])[-1]), "Saisie")
    type_, contexte = erreur.get("type", ""), erreur.get("ctx", {}) or {}
    if type_ == "missing":
        return f"{champ} : champ obligatoire."
    if type_ == "string_too_short":
        return f"{champ} : {contexte.get('min_length', 1)} caractère(s) au minimum."
    if type_ == "string_too_long":
        return f"{champ} : {contexte.get('max_length')} caractères au maximum."
    if type_ in ("greater_than_equal", "less_than_equal"):
        borne = contexte.get("ge", contexte.get("le"))
        return f"{champ} : la valeur doit être {'au moins' if type_ == 'greater_than_equal' else 'au plus'} {borne}."
    if type_.startswith(("int_", "float_")):
        return f"{champ} : un nombre est attendu."
    return f"{champ} : valeur incorrecte."


def image_d_attente() -> bytes:
    """Image sombre envoyée tant que la caméra n'a donné aucune image (le texte d'état est affiché par l'écran)."""
    fond = np.full((360, 640, 3), (36, 31, 11), np.uint8)          # nuit pétrole #0b1f24
    cv2.circle(fond, (320, 180), 26, (134, 124, 14), 3)
    cv2.circle(fond, (320, 180), 8, (5, 183, 242), -1)
    return cv2.imencode(".jpg", fond)[1].tobytes()


def creer_application(dossier_donnees: str = None, dossier_site: str = None, demarrer_lecteurs: bool = True) -> FastAPI:
    """Fabrique l'application. Les tests l'appellent avec un dossier de données temporaire."""
    dossier_donnees = dossier_donnees or os.environ.get("VIGIE_DONNEES") or os.path.join(ICI, "donnees")
    dossier_site = dossier_site or os.path.join(ICI, "..", "site", "dist")
    stockage = Stockage(dossier_donnees)
    detecteurs = Detecteurs()
    gestionnaire = Gestionnaire(stockage, detecteurs)
    billets = Billets()
    limiteur = Limiteur()
    limiteur_cles = Limiteur(maximum=20)       # frein aux codes de liaison faux envoyés au même endroit (20 par minute et par adresse)
    attente_jpeg = image_d_attente()

    @asynccontextmanager
    async def vie(_app):
        # Au lancement : caméras en surveillance continue + ménage ; à l'arrêt : tout refermer proprement
        if demarrer_lecteurs:
            gestionnaire.demarrer()
        yield
        gestionnaire.tout_arreter()

    app = FastAPI(title="Vigie — passerelle des caméras", version=VERSION, lifespan=vie, docs_url=None, redoc_url=None)
    app.state.stockage, app.state.gestionnaire = stockage, gestionnaire

    # ------------------------------------------------------------ règles communes
    @app.middleware("http")
    async def en_tetes_de_securite(request: Request, call_next):
        reponse = await call_next(request)
        reponse.headers["X-Content-Type-Options"] = "nosniff"
        reponse.headers["Referrer-Policy"] = "no-referrer"         # les billets d'image ne fuient pas vers d'autres sites
        if request.url.path.startswith("/api/"):
            reponse.headers["Cache-Control"] = "no-store"          # jamais d'image de surveillance gardée par le navigateur
        return reponse

    @app.exception_handler(RequestValidationError)
    async def saisie_refusee(_request, exc: RequestValidationError):
        # Refus de saisie en FRANÇAIS ; ce que l'utilisateur a envoyé n'est jamais recopié dans la réponse
        return JSONResponse(status_code=422, content={"detail": " ".join(refus_en_francais(e) for e in exc.errors()[:3])})

    def initialise() -> bool:
        return bool(stockage.lire_reglage("mot_de_passe"))

    def connecte(authorization: str = Header(default="")) -> str:
        """Contrôle de session : l'en-tête « Authorization: Bearer <jeton> » doit porter une session en cours."""
        jeton = authorization[7:] if authorization.lower().startswith("bearer ") else ""
        if not jeton or not stockage.session_valide(jeton):
            raise HTTPException(401, "Session expirée : reconnectez-vous.")
        return jeton

    def billet_valide(billet: str = Query(default="")):
        """Contrôle des adresses d'images (<img>) : un billet de courte durée, demandé par l'écran connecté."""
        if not billets.valide(billet):
            raise HTTPException(401, "Billet d'image expiré : actualisez la page.")

    def camera_ou_404(camera_id: int) -> dict:
        camera = stockage.camera(camera_id)
        if camera is None:
            raise HTTPException(404, "Cette caméra n'existe plus.")
        return camera

    def fiche_publique(camera: dict) -> dict:
        """Fiche telle qu'elle sort de l'API : JAMAIS le mot de passe ; l'adresse est montrée masquée."""
        fiche = {c: v for c, v in camera.items() if c != "mot_de_passe"}
        fiche["a_mot_de_passe"] = bool(camera.get("mot_de_passe"))
        for champ in ("securise", "detecter_visages", "detecter_plaques", "surveillance"):
            fiche[champ] = bool(camera.get(champ))
        try:
            fiche["adresse"] = masquer(construire_adresse(camera))
        except ErreurCamera:
            fiche["adresse"] = ""
        fiche["direct"] = gestionnaire.resume(camera["id"])
        return fiche

    def controler(fiche: dict):
        """Refuse une fiche que le lecteur ne saurait pas ouvrir (message en français)."""
        try:
            construire_adresse(fiche)
            if fiche.get("protocole") == "tuya" and (fiche.get("hote") or "").strip() not in tuya.HOTES:
                raise ErreurCamera("Centre de données Tuya inconnu : choisissez-le dans la liste.")
            pilotage.controler(fiche)
        except (ErreurCamera, pilotage.ErreurPilotage) as e:
            raise HTTPException(422, str(e)) from e

    # ------------------------------------------------------------ pilotage (orientation, zoom)
    # Un pilote par caméra, gardé en mémoire : chaque appui sur une flèche part tout de suite. Il est refait quand la fiche change.
    pilotes = {}                    # camera_id → {"pilote", "verrou", "minuterie"}
    verrou_pilotes = threading.Lock()

    def oublier_pilote(camera_id: int):
        with verrou_pilotes:
            ancien = pilotes.pop(camera_id, None)
        if ancien:
            if ancien["minuterie"]:
                ancien["minuterie"].cancel()
            ancien["pilote"].fermer()

    def pilote_de(camera: dict) -> dict:
        """Rend le pilote de la caméra (créé au premier besoin). 502 en français si la caméra n'est pas pilotable."""
        with verrou_pilotes:
            connu = pilotes.get(camera["id"])
        if connu:
            return connu
        try:
            pilote, _port = pilotage.creer(camera, hote_propre(camera.get("hote") or ""))
        except pilotage.ErreurPilotage as e:
            raise HTTPException(502, str(e)) from e
        connu = {"pilote": pilote, "verrou": threading.Lock(), "minuterie": None}
        with verrou_pilotes:
            pilotes[camera["id"]] = connu
        return connu

    # ------------------------------------------------------------ accès
    @app.get("/api/version")
    def version():
        """Sans connexion : sert à l'application Android (« est-ce bien une passerelle Vigie ? ») et au bandeau de nouvelle version."""
        return {"application": "vigie", "version": VERSION}

    @app.get("/api/etat")
    def etat():
        """Premier lancement (aucun mot de passe choisi) ou non ?"""
        return {"initialise": initialise(), "version": VERSION}

    @app.post("/api/initialiser")
    def initialiser(saisie: MotDePasse, request: Request):
        """Premier lancement : choix du mot de passe d'accès. Impossible une fois qu'il existe."""
        if initialise():
            raise HTTPException(409, "La passerelle a déjà un mot de passe : connectez-vous.")
        if len(saisie.mot_de_passe) < LONGUEUR_MIN_MOT_DE_PASSE:
            raise HTTPException(422, f"Mot de passe : {LONGUEUR_MIN_MOT_DE_PASSE} caractères au minimum.")
        stockage.ecrire_reglage("mot_de_passe", empreinte(saisie.mot_de_passe))
        jeton = nouveau_jeton()
        stockage.ouvrir_session(jeton)
        journal.info("Mot de passe d'accès créé depuis %s", request.client.host if request.client else "?")
        return {"jeton": jeton}

    @app.post("/api/connexion")
    def connexion(saisie: MotDePasse, request: Request):
        adresse = request.client.host if request.client else "?"
        if not limiteur.autorise(adresse):
            raise HTTPException(429, "Trop d'essais : patientez une minute avant de réessayer.")
        if not initialise() or not verifier(saisie.mot_de_passe, stockage.lire_reglage("mot_de_passe")):
            raise HTTPException(401, "Mot de passe incorrect.")
        jeton = nouveau_jeton()
        stockage.ouvrir_session(jeton)
        return {"jeton": jeton}

    @app.post("/api/deconnexion")
    def deconnexion(jeton: str = Depends(connecte)):
        stockage.fermer_session(jeton)
        return {"ok": True}

    @app.put("/api/mot-de-passe")
    def changer_mot_de_passe(saisie: ChangementMotDePasse, _=Depends(connecte)):
        if not verifier(saisie.ancien, stockage.lire_reglage("mot_de_passe")):
            raise HTTPException(403, "Le mot de passe actuel est incorrect.")
        stockage.ecrire_reglage("mot_de_passe", empreinte(saisie.nouveau))
        # Tous les appareils sont déconnectés, celui-ci reçoit une nouvelle session
        stockage.fermer_toutes_les_sessions()
        billets.vider()
        jeton = nouveau_jeton()
        stockage.ouvrir_session(jeton)
        return {"jeton": jeton}

    @app.post("/api/billet")
    def billet(_=Depends(connecte)):
        return {"billet": billets.creer()}

    # ------------------------------------------------------------ référentiel et accueil
    @app.get("/api/reference")
    def reference(_=Depends(connecte)):
        """Listes du formulaire : protocoles (liste finie), fabricants (suggestions), état des deux détections."""
        return {"protocoles": PROTOCOLES, "fabricants": FABRICANTS, "conseils": CONSEILS, "pilotages": pilotage.TYPES,
                "centres_tuya": tuya.CENTRES, "detecteurs": detecteurs.disponibilite()}

    @app.get("/api/resume")
    def resume(_=Depends(connecte)):
        """Compteurs de l'accueil : caméras, caméras en direct, détections depuis minuit (heure UTC de la passerelle)."""
        cameras = stockage.cameras()
        minuit = datetime.now(timezone.utc).replace(hour=0, minute=0, second=0, microsecond=0).isoformat(timespec="seconds")
        return {
            "cameras": len(cameras),
            "en_direct": sum(1 for c in cameras if gestionnaire.resume(c["id"])["etat"] == "en_direct"),
            "aujourd_hui": stockage.compter_detections(minuit),
            "total": stockage.compter_detections(),
        }

    # ------------------------------------------------------------ caméras
    @app.get("/api/cameras")
    def lister_cameras(_=Depends(connecte)):
        return [fiche_publique(c) for c in stockage.cameras()]

    @app.post("/api/cameras", status_code=201)
    def creer_camera(saisie: FicheCamera, _=Depends(connecte)):
        fiche = saisie.model_dump()
        fiche["mot_de_passe"] = fiche["mot_de_passe"] or ""
        if fiche["protocole"] == "telephone":
            fiche["mot_de_passe"] = nouveau_jeton()                # la clé de liaison est choisie par la passerelle, jamais saisie
        controler(fiche)
        identifiant = stockage.ajouter_camera(fiche)
        gestionnaire.relancer(identifiant)
        return fiche_publique(stockage.camera(identifiant))

    @app.put("/api/cameras/{camera_id}")
    def modifier_camera(camera_id: int, saisie: FicheCamera, _=Depends(connecte)):
        ancienne = camera_ou_404(camera_id)
        fiche = saisie.model_dump()
        if fiche["mot_de_passe"] is None:
            fiche["mot_de_passe"] = ancienne.get("mot_de_passe") or ""     # champ laissé vide : on garde l'ancien
        if fiche["protocole"] == "telephone":
            # La clé de liaison reste celle d'origine (sinon le téléphone déjà lié serait refusé) ; on en crée une si la fiche n'en avait pas
            fiche["mot_de_passe"] = (ancienne.get("mot_de_passe") if ancienne.get("protocole") == "telephone" else "") or nouveau_jeton()
        controler(fiche)
        stockage.modifier_camera(camera_id, fiche)
        oublier_pilote(camera_id)                                  # adresse ou identifiants peut-être changés
        gestionnaire.relancer(camera_id)
        return fiche_publique(stockage.camera(camera_id))

    @app.delete("/api/cameras/{camera_id}")
    def supprimer_camera(camera_id: int, _=Depends(connecte)):
        camera_ou_404(camera_id)
        gestionnaire.arreter(camera_id)
        oublier_pilote(camera_id)
        gestionnaire.depot.oublier(camera_id)
        stockage.supprimer_camera(camera_id)
        return {"ok": True}

    @app.post("/api/cameras/tester")
    def tester_camera(saisie: EssaiCamera, _=Depends(connecte)):
        """Bouton « Tester la connexion » : ouvre le flux avec les valeurs du formulaire (même non enregistrées),
        lit une image et la rend pour l'aperçu. Dure au plus une vingtaine de secondes."""
        fiche = saisie.model_dump()
        if fiche["mot_de_passe"] is None:
            ancienne = stockage.camera(fiche["id"]) if fiche.get("id") else None
            fiche["mot_de_passe"] = (ancienne or {}).get("mot_de_passe") or ""
        controler(fiche)
        if fiche["protocole"] == "telephone":
            # Un téléphone ne se « teste » pas depuis la passerelle : on montre la dernière image qu'il a envoyée (moins de 10 s)
            image = gestionnaire.depot.derniere(fiche["id"]) if fiche.get("id") else None
            if image is None:
                raise HTTPException(502, "Aucune image reçue du téléphone : enregistrez la caméra, ouvrez l'application Vigie en mode caméra, collez le code de liaison puis touchez « Démarrer L'envoi ».")
        else:
            try:
                image = essayer_connexion(fiche, stockage.dossier_videos)
            except ErreurFlux as e:
                raise HTTPException(502, str(e)) from e
        hauteur, largeur = image.shape[:2]
        apercu = cv2.resize(image, (640, int(640 * hauteur / largeur))) if largeur > 640 else image
        jpeg = cv2.imencode(".jpg", apercu, [cv2.IMWRITE_JPEG_QUALITY, 80])[1].tobytes()
        return {"largeur": largeur, "hauteur": hauteur, "adresse": masquer(construire_adresse(fiche)),
                "image": "data:image/jpeg;base64," + base64.b64encode(jpeg).decode()}

    @app.get("/api/cameras/{camera_id}/pilotage")
    def lire_pilotage(camera_id: int, _=Depends(connecte)):
        """À l'ouverture du direct : la caméra est-elle pilotable, et quelles positions a-t-elle en mémoire ?"""
        camera = camera_ou_404(camera_id)
        if not camera.get("pilotage"):
            return {"type": "", "positions": []}
        p = pilote_de(camera)
        try:
            with p["verrou"]:
                p["pilote"].preparer()
                return {"type": camera["pilotage"], "positions": p["pilote"].positions()}
        except pilotage.ErreurPilotage as e:
            oublier_pilote(camera_id)                              # la prochaine demande repartira de zéro
            raise HTTPException(502, str(e)) from e

    @app.post("/api/cameras/{camera_id}/pilotage")
    def piloter(camera_id: int, ordre: OrdrePilotage, _=Depends(connecte)):
        """Pavé du direct : « bouger » tant que le bouton est tenu, « arreter » quand il est relâché, « aller » à une position.
        SÉCURITÉ : tout mouvement est arrêté d'office au bout de 4 secondes si l'ordre d'arrêt ne vient pas (réseau coupé, écran fermé)."""
        camera = camera_ou_404(camera_id)
        if ordre.action not in ("bouger", "arreter", "aller"):
            raise HTTPException(422, "Ordre de pilotage inconnu.")
        p = pilote_de(camera)

        def arret_d_office():
            try:
                with p["verrou"]:
                    p["pilote"].arreter()
            except pilotage.ErreurPilotage:
                pass

        try:
            with p["verrou"]:
                if p["minuterie"]:
                    p["minuterie"].cancel()
                    p["minuterie"] = None
                if ordre.action == "bouger":
                    p["pilote"].bouger(ordre.pan, ordre.tilt, ordre.zoom)
                    p["minuterie"] = threading.Timer(4.0, arret_d_office)
                    p["minuterie"].daemon = True
                    p["minuterie"].start()
                elif ordre.action == "arreter":
                    p["pilote"].arreter()
                else:
                    p["pilote"].aller(ordre.position)
        except pilotage.ErreurPilotage as e:
            raise HTTPException(502, str(e)) from e
        return {"ok": True}

    @app.post("/api/pilotage/essayer")
    def essayer_pilotage(saisie: EssaiCamera, _=Depends(connecte)):
        """Bouton « Essayer Le Pilotage » du formulaire : vérifie que la caméra répond, SANS la faire bouger.
        ONVIF sans port : les ports usuels sont essayés en parallèle ; le port trouvé est rendu pour remplir le champ."""
        fiche = saisie.model_dump()
        if fiche["mot_de_passe"] is None:
            ancienne = stockage.camera(fiche["id"]) if fiche.get("id") else None
            fiche["mot_de_passe"] = (ancienne or {}).get("mot_de_passe") or ""
        if not fiche.get("pilotage"):
            raise HTTPException(422, "Choisissez d'abord un type de pilotage.")
        try:
            pilotage.controler(fiche)
            pilote, port = pilotage.creer(fiche, hote_propre(fiche.get("hote") or ""))
        except pilotage.ErreurPilotage as e:
            raise HTTPException(502, str(e)) from e
        try:
            pilote.preparer()
            return {"port": port, "positions": len(pilote.positions())}
        except pilotage.ErreurPilotage as e:
            raise HTTPException(502, str(e)) from e
        finally:
            pilote.fermer()

    @app.post("/api/cameras/trouver")
    def trouver_reglage(saisie: DemandeTrouver, _=Depends(connecte)):
        """Essaie les réglages usuels (marque reconnue, chemins génériques, ONVIF) jusqu'à obtenir une image.
        Rend le protocole, le port et le chemin trouvés + un aperçu ; l'utilisateur n'a plus qu'à enregistrer."""
        conseil = modeles.conseil_pour(saisie.marque)
        base = {"hote": saisie.hote, "utilisateur": saisie.utilisateur, "mot_de_passe": saisie.mot_de_passe, "nom": "Essai"}
        ports = [p for p in saisie.ports if isinstance(p, int)]
        trouve = modeles.trouver(base, lambda fiche: essayer_connexion(fiche, stockage.dossier_videos, delai=6.0), saisie.marque, ports)
        if not trouve["fiche"]:
            raise HTTPException(404, (conseil + " " if conseil else "") +
                                f"Aucun réglage connu n'a fonctionné ({trouve['essais']} essais). Vérifiez l'identifiant et le mot de passe, "
                                "ou choisissez le protocole à la main.")
        image = trouve["image"]
        hauteur, largeur = image.shape[:2]
        apercu = cv2.resize(image, (640, int(640 * hauteur / largeur))) if largeur > 640 else image
        jpeg = cv2.imencode(".jpg", apercu, [cv2.IMWRITE_JPEG_QUALITY, 80])[1].tobytes()
        return {**trouve["fiche"], "essais": trouve["essais"], "largeur": largeur, "hauteur": hauteur,
                "image": "data:image/jpeg;base64," + base64.b64encode(jpeg).decode()}

    # ------------------------------------------------------------ téléphone utilisé comme caméra
    def code_de_liaison(camera: dict) -> str:
        """Code à coller dans l'application : « <numéro de la caméra>.<clé secrète> »."""
        return f"{camera['id']}.{camera.get('mot_de_passe') or ''}"

    def camera_telephone_ou_404(camera_id: int) -> dict:
        camera = camera_ou_404(camera_id)
        if camera.get("protocole") != "telephone":
            raise HTTPException(404, "Cette caméra n'est pas un téléphone.")
        return camera

    @app.get("/api/cameras/{camera_id}/liaison")
    def lire_liaison(camera_id: int, _=Depends(connecte)):
        """Le code de liaison d'un téléphone (secret : réservé à la personne connectée)."""
        return {"code": code_de_liaison(camera_telephone_ou_404(camera_id))}

    @app.post("/api/cameras/{camera_id}/liaison/renouveler")
    def renouveler_liaison(camera_id: int, _=Depends(connecte)):
        """Nouveau code de liaison : l'ancien cesse de marcher tout de suite (téléphone perdu, code divulgué)."""
        camera_telephone_ou_404(camera_id)
        stockage.modifier_camera(camera_id, {"mot_de_passe": nouveau_jeton()})
        return {"code": code_de_liaison(stockage.camera(camera_id))}

    @app.put("/api/telephone/{camera_id}/image")
    async def recevoir_image_telephone(camera_id: int, request: Request, x_cle_vigie: str = Header(default=""), x_rotation: str = Header(default="0")):
        """Le téléphone envoie ICI chaque image (corps = JPEG). Pas de session : la clé du code de liaison (en-tête
        X-Cle-Vigie) fait office d'identification, comparée en temps constant."""
        adresse = request.client.host if request.client else "?"
        camera = stockage.camera(camera_id)
        if camera is None or camera.get("protocole") != "telephone":
            raise HTTPException(404, "Cette caméra n'existe plus sur la passerelle.")
        cle = camera.get("mot_de_passe") or ""
        if not cle or not hmac.compare_digest(cle.encode(), x_cle_vigie.encode()):
            if not limiteur_cles.autorise(adresse):
                raise HTTPException(429, "Trop de codes de liaison refusés : patientez une minute.")
            raise HTTPException(401, "Code de liaison refusé.")
        if int(request.headers.get("content-length") or 0) > IMAGE_TELEPHONE_MAX:
            raise HTTPException(413, "Image trop grande.")
        corps = await request.body()
        if len(corps) > IMAGE_TELEPHONE_MAX:
            raise HTTPException(413, "Image trop grande.")
        if corps[:2] != b"\xff\xd8":
            raise HTTPException(422, "Une image JPEG est attendue.")
        rotation = int(x_rotation) if x_rotation in ("0", "90", "180", "270") else 0
        gestionnaire.depot.deposer(camera_id, corps, rotation)
        if camera.get("surveillance"):
            gestionnaire.lecteur(camera_id)                        # surveillance continue : les détections tournent dès que le téléphone envoie
        return {"ok": True}

    @app.get("/api/cameras/{camera_id}/etat")
    def etat_camera(camera_id: int, regarder: bool = False, _=Depends(connecte)):
        """État du direct. `regarder=true` : l'écran du direct est ouvert, la caméra est démarrée et maintenue en marche."""
        camera_ou_404(camera_id)
        if regarder:
            lecteur = gestionnaire.lecteur(camera_id)
            return lecteur.resume() if lecteur else gestionnaire.resume(camera_id)
        return gestionnaire.resume(camera_id)

    @app.get("/api/cameras/{camera_id}/direct.mjpg", dependencies=[Depends(billet_valide)])
    async def direct(camera_id: int, request: Request):
        """Vidéo en direct : une suite d'images JPEG envoyées sur la même connexion (« multipart »), cadres des détections tracés.
        12 images par seconde au plus : suffisant pour surveiller, léger pour le réseau et le téléphone."""
        camera_ou_404(camera_id)

        async def images():
            dernier, dernier_envoi = -1, 0.0
            boucle = asyncio.get_running_loop()
            while not await request.is_disconnected():
                lecteur = gestionnaire.lecteur(camera_id)           # (re)démarre la caméra et repousse son arrêt automatique
                if lecteur is None:
                    break
                jpeg, numero = None, lecteur.numero()
                if numero != dernier:
                    jpeg = lecteur.image_jpeg()
                    dernier = numero
                elif boucle.time() - dernier_envoi > 1.0:
                    # Pas de nouvelle image depuis une seconde : on renvoie la dernière (ou l'image d'attente) pour garder la connexion vivante
                    jpeg = lecteur.image_jpeg() if lecteur.etat == "en_direct" else attente_jpeg
                if jpeg:
                    dernier_envoi = boucle.time()
                    yield b"--image\r\nContent-Type: image/jpeg\r\nContent-Length: " + str(len(jpeg)).encode() + b"\r\n\r\n" + jpeg + b"\r\n"
                await asyncio.sleep(0.08)

        return StreamingResponse(images(), media_type="multipart/x-mixed-replace; boundary=image")

    @app.get("/api/cameras/{camera_id}/image.jpg", dependencies=[Depends(billet_valide)])
    def image(camera_id: int):
        """Une seule image (vignette de la liste des caméras). Ne démarre PAS la caméra : image d'attente si elle est arrêtée."""
        camera_ou_404(camera_id)
        jpeg = None
        if gestionnaire.resume(camera_id)["etat"] == "en_direct":
            jpeg = gestionnaire.lecteur(camera_id).image_jpeg()
        return Response(jpeg or attente_jpeg, media_type="image/jpeg")

    # ------------------------------------------------------------ ONVIF
    @app.post("/api/onvif/decouvrir")
    def onvif_decouvrir(_=Depends(connecte)):
        """Cherche les caméras ONVIF du réseau local (3 secondes)."""
        try:
            return {"cameras": onvif.decouvrir(3.0)}
        except onvif.ErreurOnvif as e:
            raise HTTPException(502, str(e)) from e

    # ------------------------------------------------------------ sondage du réseau (tous les appareils)
    @app.post("/api/reseau/sonder")
    def reseau_sonder(_=Depends(connecte)):
        """Liste les appareils du réseau local de la passerelle (10 secondes environ) : adresse, adresse MAC fixe ou
        aléatoire, fabricant, ports de caméra ouverts, type estimé. Complète ONVIF, qui ne voit que les caméras ONVIF."""
        try:
            return reseau.sonder(dossier_donnees)
        except reseau.ErreurReseau as e:
            raise HTTPException(502, str(e)) from e

    @app.post("/api/onvif/flux")
    def onvif_flux(saisie: DemandeOnvif, _=Depends(connecte)):
        """Demande à une caméra ONVIF ses flux vidéo. Chaque flux est rendu découpé en champs de fiche (protocole, hôte, port, chemin)."""
        hote = hote_propre(saisie.hote)
        try:
            resultat = onvif.lire_flux(hote, saisie.port, saisie.utilisateur, saisie.mot_de_passe)
        except onvif.ErreurOnvif as e:
            raise HTTPException(502, str(e)) from e
        profils = []
        for p in resultat["profils"]:
            try:
                champs = decomposer_flux(p["flux"])
            except ErreurCamera:
                continue
            # L'hôte saisi répond, celui que la caméra annonce est parfois une adresse interne : on garde le premier
            champs["hote"] = hote
            profils.append({"nom": p["nom"], "largeur": p["largeur"], "hauteur": p["hauteur"], "codec": p["codec"], **champs})
        if not profils:
            raise HTTPException(502, "La caméra n'a donné aucun flux RTSP utilisable.")
        return {"fabricant": resultat["fabricant"], "modele": resultat["modele"], "profils": profils}

    # ------------------------------------------------------------ journal des détections
    @app.get("/api/detections")
    def lister_detections(type: str = "", camera_id: Optional[int] = None, recherche: str = Query(default="", max_length=80),
                          tri: str = "date", sens: str = "desc", page: int = Query(default=1, ge=1),
                          taille: int = Query(default=50, ge=1, le=200), _=Depends(connecte)):
        """Journal filtré, trié CÔTÉ SERVEUR sur toutes les lignes, puis paginé (règle des tableaux)."""
        return stockage.detections(type, camera_id, recherche, tri, sens, page, taille)

    @app.get("/api/detections/{detection_id}/vignette.jpg", dependencies=[Depends(billet_valide)])
    def vignette(detection_id: int):
        d = stockage.detection(detection_id)
        if d is None or not d.get("vignette"):
            raise HTTPException(404, "Image introuvable.")
        # basename : le nom vient de la base, mais on interdit quand même toute sortie du dossier des vignettes
        chemin = os.path.join(stockage.dossier_vignettes, os.path.basename(d["vignette"]))
        if not os.path.isfile(chemin):
            raise HTTPException(404, "Image effacée.")
        return FileResponse(chemin, media_type="image/jpeg")

    @app.delete("/api/detections/{detection_id}")
    def supprimer_detection(detection_id: int, _=Depends(connecte)):
        if not stockage.supprimer_detection(detection_id):
            raise HTTPException(404, "Cette détection n'existe plus.")
        return {"ok": True}

    @app.delete("/api/detections")
    def vider_detections(_=Depends(connecte)):
        return {"effacees": stockage.purger_detections()}

    # ------------------------------------------------------------ réglages
    @app.get("/api/reglages")
    def lire_reglages(_=Depends(connecte)):
        return {"retention_jours": int(stockage.lire_reglage("retention_jours", "30")), "version": VERSION,
                "detecteurs": detecteurs.disponibilite(verifier_plaques=True)}

    @app.put("/api/reglages")
    def ecrire_reglages(saisie: Reglages, _=Depends(connecte)):
        stockage.ecrire_reglage("retention_jours", str(saisie.retention_jours))
        return {"retention_jours": saisie.retention_jours, "effacees": purger_anciennes(stockage)}

    # ------------------------------------------------------------ le site web
    @app.get("/{chemin:path}", include_in_schema=False)
    def site(chemin: str):
        """Sert les fichiers du site construit (site/dist). Toute autre adresse rend la page d'accueil :
        c'est le site (React) qui gère ses propres pages."""
        if chemin.startswith("api/"):
            raise HTTPException(404, "Adresse inconnue.")
        racine = os.path.realpath(dossier_site)
        cible = os.path.realpath(os.path.join(racine, chemin))
        # La cible doit rester DANS le dossier du site (aucun « ../ » ne permet d'en sortir)
        if chemin and cible.startswith(racine + os.sep) and os.path.isfile(cible):
            return FileResponse(cible)
        accueil = os.path.join(racine, "index.html")
        if os.path.isfile(accueil):
            return FileResponse(accueil, headers={"Cache-Control": "no-cache"})
        return JSONResponse({"detail": "Passerelle Vigie en marche. Le site n'est pas encore construit (dossier site/dist absent)."})

    return app


# Application lancée par « uvicorn serveur:app »
app = creer_application()
