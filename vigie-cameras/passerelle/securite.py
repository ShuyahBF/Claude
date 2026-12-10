# =============================================================================
# Vigie — accès à la passerelle : mot de passe, sessions, billets d'image
# =============================================================================
# La passerelle montre des images de vidéosurveillance : RIEN n'est accessible
# sans s'être connecté avec le mot de passe choisi au premier lancement.
#   - le mot de passe n'est jamais gardé : seulement son EMPREINTE (scrypt, avec
#     un « sel » aléatoire) dans les réglages ;
#   - après connexion, le navigateur reçoit un JETON de session (12 heures) qu'il
#     renvoie dans l'en-tête « Authorization » de chaque demande ;
#   - une balise <img> ne peut pas envoyer d'en-tête : pour la vidéo en direct
#     et les vignettes, l'écran demande un BILLET de courte durée (5 minutes)
#     qu'il met dans l'adresse de l'image. Le jeton de session, lui, ne passe
#     jamais dans une adresse.
# =============================================================================
import base64
import hashlib
import hmac
import os
import secrets
import threading
import time

LONGUEUR_MIN_MOT_DE_PASSE = 8
DUREE_BILLET_S = 300
ESSAIS_MAX = 5                       # essais de connexion par adresse et par minute


def empreinte(mot_de_passe: str, sel: bytes = None) -> str:
    """Empreinte du mot de passe au format « sel$empreinte » (base64). scrypt est volontairement lent :
    deviner le mot de passe par essais successifs devient très long."""
    sel = sel if sel is not None else os.urandom(16)
    cle = hashlib.scrypt(mot_de_passe.encode("utf-8"), salt=sel, n=2**14, r=8, p=1, dklen=32)
    return f"{base64.b64encode(sel).decode()}${base64.b64encode(cle).decode()}"


def verifier(mot_de_passe: str, enregistree: str) -> bool:
    """Compare un mot de passe saisi à l'empreinte enregistrée (comparaison à temps constant)."""
    try:
        sel_b64, _ = enregistree.split("$", 1)
        attendue = empreinte(mot_de_passe, base64.b64decode(sel_b64))
    except (ValueError, TypeError):
        return False
    return hmac.compare_digest(attendue, enregistree)


def nouveau_jeton() -> str:
    return secrets.token_urlsafe(32)


class Billets:
    """Billets de courte durée pour les adresses d'images (gardés en mémoire seulement)."""

    def __init__(self):
        self._billets = {}
        self._verrou = threading.Lock()

    def creer(self) -> str:
        billet = secrets.token_urlsafe(24)
        with self._verrou:
            t = time.monotonic()
            self._billets = {b: fin for b, fin in self._billets.items() if fin > t}      # ménage des billets finis
            self._billets[billet] = t + DUREE_BILLET_S
        return billet

    def valide(self, billet: str) -> bool:
        with self._verrou:
            return self._billets.get(billet or "", 0) > time.monotonic()

    def vider(self):
        with self._verrou:
            self._billets = {}


class Limiteur:
    """Frein aux essais de mot de passe : 5 essais par minute et par adresse, puis refus pendant le reste de la minute."""

    def __init__(self, maximum: int = ESSAIS_MAX, fenetre_s: float = 60.0):
        self._maximum, self._fenetre = maximum, fenetre_s
        self._essais = {}
        self._verrou = threading.Lock()

    def autorise(self, adresse: str) -> bool:
        t = time.monotonic()
        with self._verrou:
            recents = [e for e in self._essais.get(adresse, []) if t - e < self._fenetre]
            if len(recents) >= self._maximum:
                self._essais[adresse] = recents
                return False
            recents.append(t)
            self._essais[adresse] = recents
            return True
