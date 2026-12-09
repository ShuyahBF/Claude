"""Adresse de retour de SAWALI (règle 7 du propriétaire) : POST /api/webhooks/liluvine-retour

Pour un développeur WinDev : c'est une procédure appelée DE L'EXTÉRIEUR par SAWALI (comme un service web). Elle vérifie d'abord un cachet
(la signature), puis agit selon le « type » du retour :
  - `statut`          : un message WhatsApp envoyé a été remis / lu / a échoué → on met à jour le SUIVI du partage de SMS concerné
                        (les messages d'un partage portent un identifiant « smspart-<id du partage>-txt » ou « smspart-<id>-img<n> ») ;
  - `stats_du_jour`   : indicateurs agrégés (nombres seulement, aucune donnée personnelle) pour la synthèse quotidienne de SAWALI ;
  - `desinscription`  : le destinataire a répondu STOP → on le trace (le blocage lui-même est fait par Liluvine) ;
  - `reponse` et autres types : acceptés, jamais gardés (aucun contenu de message n'est conservé).

Sécurité : requête SIGNÉE avec la clé de la plateforme (LILUVINE_WA_HMAC) : X-Timestamp (5 minutes de validité) et
X-Signature = HMAC-SHA256(clé, "<horodatage>.<corps brut>"), comparée en temps constant. Sans clé → 503 ; signature fausse ou périmée → 401.
Jamais de texte de message, ni de numéro complet dans les journaux.

À saisir dans SAWALI (émetteur « paiementmobile » → « URL de retour ») : https://<adresse du serveur auRor>/api/webhooks/liluvine-retour
(« URL des statistiques » laissée vide).
"""
from __future__ import annotations

import hmac
import json
import logging
import re
import time
from datetime import datetime, timezone

from fastapi import APIRouter, HTTPException, Request

import signal_connexion
import version_plateforme
from db import db

journal_serveur = logging.getLogger("uvicorn.error")        # journal visible dans Render
router = APIRouter(prefix="/webhooks", tags=["Retours de SAWALI"])

VALIDITE_SECONDES = 300                                      # un retour signé n'est valable que 5 minutes (contre le rejeu)
# Identifiant d'un message de partage : smspart-<uuid>-txt  ou  smspart-<uuid>-img<n>
# Web 185 : nouvel essai n → smspart-<uuid>-r<n>-txt  ou  smspart-<uuid>-r<n>-img<k>
# Version 187 : texte découpé → txt, txt2, txt3…
RE_MESSAGE = re.compile(r"^smspart-([0-9a-f-]{36})-(?:r(\d{1,2})-)?(txt\d{0,2}|img\d{1,2})$")
# État annoncé par Liluvine → état gardé. Le RANG évite qu'un « remis » tardif écrase un « lu ».
ETATS = {"sent": "envoye", "envoye": "envoye", "delivered": "remis", "remis": "remis", "read": "lu", "lu": "lu", "failed": "echec", "echec": "echec", "error": "echec"}
RANG = {"envoye": 1, "remis": 2, "lu": 3, "echec": 4}


def _court(valeur, taille: int) -> str:
    """Texte court et sûr pour le journal : caractères de contrôle retirés, longueur bornée."""
    return "".join(c for c in str(valeur or "") if c.isprintable())[:taille]


def verifier_signature(brut: bytes, horodatage: str, signature: str) -> dict:
    """Vérifie le cachet de SAWALI et rend le corps JSON ; lève 503 / 401 / 422 sinon."""
    cle = signal_connexion.cle()
    if not cle:
        raise HTTPException(503, "LILUVINE_WA_HMAC non configurée")
    if not horodatage.isdigit() or abs(time.time() - int(horodatage)) > VALIDITE_SECONDES:
        raise HTTPException(401, "Horodatage invalide")
    texte = brut.decode("utf-8", errors="replace")
    if not hmac.compare_digest(signal_connexion.signer(cle, horodatage, texte), signature or ""):
        raise HTTPException(401, "Signature invalide")
    try:
        corps = json.loads(texte or "{}")
    except ValueError:
        raise HTTPException(422, "Corps JSON invalide")
    if not isinstance(corps, dict):
        raise HTTPException(422, "Corps JSON attendu")
    return corps


async def noter_statut(identifiant: str, etat_brut: str, cause: str = "") -> bool:
    """Range l'état d'un message de partage dans le suivi du partage. Rend vrai si le message appartient à un partage connu."""
    m = RE_MESSAGE.match(identifiant or "")
    etat = ETATS.get(str(etat_brut or "").lower())
    if not m or not etat:
        return False
    partage_id, essai, piece = m.group(1), int(m.group(2) or 0), m.group(3)
    fiche = await db.sms_partages.find_one({"id": partage_id}, {"_id": 0, "suivi": 1, "essai": 1})
    if fiche is None:
        return False
    if essai != int(fiche.get("essai") or 0):
        return True                                           # web 185 : nouvelle d'un ANCIEN essai (autre destinataire) : ignorée
    actuel = ((fiche.get("suivi") or {}).get(piece) or {}).get("etat")
    # « remis » et « lu » sont DÉFINITIFS (un échec tardif ne les défait pas) ; un échec, lui, peut être suivi d'un « remis » (nouvel essai de Liluvine)
    if actuel in ("remis", "lu") and (etat == "echec" or RANG[actuel] >= RANG[etat]):
        return True
    if actuel and actuel not in ("echec",) and RANG.get(actuel, 0) >= RANG[etat]:
        return True                                           # état plus avancé déjà connu : on ne recule jamais
    maj = {f"suivi.{piece}": {"etat": etat, "le": datetime.now(timezone.utc).isoformat(), "cause": _court(cause, 80) or None}}
    await db.sms_partages.update_one({"id": partage_id}, {"$set": maj})
    return True


async def stats_du_jour() -> dict:
    """Indicateurs agrégés pour la synthèse de SAWALI : seulement des NOMBRES, jamais de nom, de numéro ni de message."""
    debut = datetime.now(timezone.utc).replace(hour=0, minute=0, second=0, microsecond=0).isoformat()
    ind = [
        {"cle": "comptes", "libelle": "Comptes", "valeur": await db.users.count_documents({})},
        {"cle": "partages_jour", "libelle": "Partages de SMS du jour", "valeur": await db.sms_partages.count_documents({"cree_le": {"$gte": debut}})},
    ]
    return {"indicateurs": ind, "version": version_plateforme.VERSION, "deploye_le": version_plateforme.DEMARRAGE.isoformat()}


@router.post("/liluvine-retour")
async def retour_sawali(request: Request):
    """Adresse de retour signée de SAWALI (voir l'en-tête du module)."""
    corps = verifier_signature(await request.body(), request.headers.get("x-timestamp") or "", request.headers.get("x-signature") or "")
    genre = _court(corps.get("type"), 40)
    if genre == "statut":
        ident = _court(corps.get("id") or corps.get("message_id"), 60)
        etat = _court(corps.get("statut"), 20)
        cause = _court(corps.get("erreur") or corps.get("error") or corps.get("raison") or corps.get("motif"), 80)
        connu = await noter_statut(ident, etat, cause)
        journal_serveur.info("Retour SAWALI : statut=%s partage=%s cause=%s", etat or "-", "oui" if connu else "non", cause or "-")
    else:
        journal_serveur.info("Retour SAWALI : type=%s", genre or "-")
    if genre == "stats_du_jour":
        return await stats_du_jour()
    return {"ok": True}
