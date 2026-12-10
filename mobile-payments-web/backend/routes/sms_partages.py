"""Partage de SMS de paiement par WhatsApp, par Liluvine (propriétaire, 09/12/2026) : preuves de paiement envoyées à un numéro WhatsApp.

Pour un développeur WinDev :
  - fichier `sms_partages` (la table « SMSPartagés ») : un partage = numéro automatique (SMP-ANNÉE-000001, un compteur par compte), date et heure,
    numéro destinataire, numéro d'origine (le compte qui partage) et les SMS partagés (texte AVEC le solde déjà biffé, jamais le solde) ;
  - le SOLDE est biffé par le site avant l'envoi ET de nouveau ici (`sms_partage.biffer_solde`) : il ne sort jamais ;
  - chaque SMS peut partir EN TEXTE (un seul message qui les regroupe) ou EN IMAGE (une image par SMS, fabriquée par le site) ;
  - l'envoi passe par la transmission WhatsApp de Liluvine (SAWALI) et part EN ARRIÈRE-PLAN (règle 7) : la réponse arrive tout de suite avec le statut
    « en_cours », puis « envoye » ou « echec » (motif lisible) ; le STOP du destinataire est respecté par Liluvine (409) ;
  - l'expéditeur déclare avoir l'accord du destinataire ; 20 partages par jour (aucun plafond pour l'administrateur, web 184), 8 SMS au plus par partage (le site découpe).

Routes (utilisateur connecté) :
    POST /api/sms-partages   {telephone, accord, elements:[{adresse, quand, texte, image?}]}  →  le partage (statut « en_cours »)
    GET  /api/sms-partages                                                                    →  mes partages, du plus récent au plus ancien
    POST /api/sms-partages/{id}/reessayer   {telephone, accord, images?}                      →  renvoie un partage en échec, au même ou à un autre numéro (web 185)
    GET  /api/preuves/{code}   (PUBLIC, sans compte)                                          →  vérification d'une preuve (version 188)

PREUVE INFALSIFIABLE (version 188, propriétaire 10/12/2026) : chaque SMS partagé reçoit un CODE DE VÉRIFICATION de 12 caractères
(≈ 59 bits, impossible à deviner), imprimé en petit sous l'image avec un QR code discret, et ajouté en lien sous le SMS en texte.
Le destinataire ouvre auror.space/v/<code> : le serveur montre le SMS tel qu'il a été partagé (solde masqué). Une image retouchée
(montant, date, n° de transaction…) ne correspond plus à l'original affiché : la fraude se voit.
    GET  /api/sms-partages/intitule                                                           →  l'intitulé de la source (Profil) et sa valeur par défaut
    PUT  /api/sms-partages/intitule   {intitule}                                              →  change l'intitulé ; vide = revenir au numéro du compte

Intitulé de la SOURCE (Profil → réglages) : le nom sous lequel le destinataire voit celui qui partage (ex. « Boutique Awa »). Par défaut : le numéro WhatsApp du compte.
Le numéro d'origine reste toujours enregistré à côté de l'intitulé dans la table.
"""
from __future__ import annotations

import asyncio
import logging
import re
import secrets
import uuid
from datetime import datetime, timedelta, timezone
from typing import Any, Dict, List, Optional, Set

from fastapi import APIRouter, Depends, HTTPException
from pydantic import BaseModel, Field

import signal_connexion
from db import db
from limiteur import limiter_appels_publics
from routes.cartes import poster_a_liluvine
from securite import get_current_user
from sms_partage import biffer_solde, date_heure_fr, message_texte
from ussd import ErreurSaisie, normaliser_telephone

logger = logging.getLogger("paiement_mobile.sms_partages")
router = APIRouter(prefix="/sms-partages", tags=["SMS partagés"])

SANS_ID = {"_id": 0}
# Web 184 (propriétaire 09/12/2026) : « Pour les autres utilisateurs on peut garder 20/jour mais pas pour moi le super admin ».
# 20 partages (paquets de 8 SMS au plus) par 24 h glissantes pour un utilisateur ; AUCUN plafond pour l'administrateur.
PARTAGES_PAR_JOUR = 20
# 8 SMS par requête : taille de PAQUET (images lourdes) ; le site découpe un grand envoi en paquets.
ELEMENTS_MAX = 8
TEXTE_MAX = 480
INTITULE_MAX = 40
IMAGE_MAX = 1_500_000                       # caractères de l'image (data URL) : environ 1 Mo
# Version 188 : le DÉCOUPAGE est fait par SAWALI (lot 520) selon le cas — un bloc en texte libre si la fenêtre de 24 h est ouverte,
# sinon des modèles de 900 caractères. auRor ne coupe plus qu'au-delà de la limite d'un message WhatsApp (4 096, marge comprise).
TEXTE_MESSAGE_MAX = 4000
ESSAIS_MAX = 5                              # web 185 : nouveaux essais d'un même partage, au plus
_taches: Set[asyncio.Task] = set()          # références gardées : Python n'efface pas une tâche d'arrière-plan en cours


# Modèles au NIVEAU DU MODULE : FastAPI ne retrouve pas ceux déclarés dans une fonction
# Alphabet des codes de vérification : sans 0/O, 1/I/L (pas de confusion à la lecture)
ALPHABET_VERIF = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"
RE_VERIF = re.compile(rf"^[{ALPHABET_VERIF}]{{12}}$")


def nouveau_code_verif() -> str:
    """Code de vérification tiré au hasard par le serveur (module `secrets` : hasard cryptographique)."""
    return "".join(secrets.choice(ALPHABET_VERIF) for _ in range(12))


class Element(BaseModel):
    adresse: str = Field(min_length=1, max_length=40)
    quand: int = Field(ge=0)                                  # date du SMS, en millisecondes
    texte: str = Field(min_length=1, max_length=2000)
    image: Optional[str] = Field(default=None, max_length=IMAGE_MAX)   # data URL PNG ou JPEG si ce SMS part en image
    # Version 188 : code de vérification tiré par le site (il est imprimé dans l'image AVANT l'envoi) ; absent → tiré par le serveur
    verif: Optional[str] = Field(default=None, max_length=12)


class Demande(BaseModel):
    telephone: str = Field(min_length=6, max_length=25)
    accord: bool = False
    elements: List[Element] = Field(min_length=1, max_length=ELEMENTS_MAX)


class Reessai(BaseModel):
    """Web 185 — nouvel essai d'un partage en échec : nouveau destinataire (ou le même) et images refabriquées par le site
    (les images ne sont jamais gardées) : {indice du SMS : data URL}."""
    telephone: str = Field(min_length=6, max_length=25)
    accord: bool = False
    images: Dict[str, str] = Field(default_factory=dict)
    # Version 187 (propriétaire, 09/12/2026 : « passe l'envoi des SMS en texte par défaut ») : le nouvel essai part EN TEXTE
    # (un seul message, ou quelques-uns) ; garder_images=True renvoie les SMS « en image » en images (1 message par SMS).
    garder_images: bool = False


class Intitule(BaseModel):
    intitule: str = Field(default="", max_length=INTITULE_MAX)


def nettoyer_intitule(brut: str) -> str:
    """Intitulé sur une seule ligne, sans retour ni caractère de commande, 40 caractères au plus (il part dans un message WhatsApp)."""
    return " ".join("".join(c for c in str(brut or "") if c.isprintable()).split())[:INTITULE_MAX]


def numero_du_compte(user: dict) -> str:
    return str(user.get("telephone") or user.get("email") or "").strip()


async def intitule_du_compte(user_id: str, repli: str) -> str:
    """Intitulé choisi dans le Profil, sinon le numéro WhatsApp du compte."""
    fiche = await db.users.find_one({"id": user_id}, {"_id": 0, "intitule_partage": 1}) or {}
    return nettoyer_intitule(fiche.get("intitule_partage") or "") or repli


def maintenant() -> datetime:
    return datetime.now(timezone.utc)


async def prochain_numero(user_id: str, annee: int) -> str:
    """Numéro automatique SMP-ANNÉE-000001 : un compteur par compte et par année, incrémenté de façon atomique (deux partages simultanés ne reçoivent jamais le même)."""
    filtre = {"user_id": user_id, "cle": f"SMP-{annee}"}
    for _ in range(3):
        try:
            doc = await db.compteurs_pieces.find_one_and_update(filtre, {"$inc": {"n": 1}}, upsert=True, return_document=True, projection={"_id": 0, "n": 1})
            return f"SMP-{annee}-{int(doc['n']):06d}"
        except Exception:                                       # noqa: BLE001 — création simultanée : on recommence
            continue
    doc = await db.compteurs_pieces.find_one_and_update(filtre, {"$inc": {"n": 1}}, return_document=True, projection={"_id": 0, "n": 1})
    return f"SMP-{annee}-{int(doc['n']):06d}"


# Version 186 (propriétaire, 09/12/2026) : refus de WhatsApp (Meta) en anglais → motif en français ET conseil à suivre.
# Clé = morceau du texte anglais renvoyé par Meta (comparaison sans tenir compte des majuscules).
MOTIFS_META = [
    ("healthy ecosystem engagement", "Bloqué par WhatsApp : ce numéro a reçu trop de messages automatiques. Demandez au destinataire "
                                     "d'écrire d'abord « Bonjour » au WhatsApp de Liluvine, puis réessayez (au plus tôt dans 1 h)."),
    ("re-engagement message", "Plus de 24 h sans message du destinataire : demandez-lui d'écrire d'abord « Bonjour » au WhatsApp de Liluvine, puis réessayez."),
    ("message undeliverable", "Message non remis : ce numéro n'a peut-être pas WhatsApp, ou n'a pas accepté les dernières conditions de WhatsApp."),
    ("part of an experiment", "Numéro écarté pour le moment par WhatsApp (essai de Meta) : réessayez plus tard."),
    ("spam rate limit", "Trop de messages envoyés à ce numéro : réessayez plus tard."),
    ("invalid parameter", "WhatsApp refuse ce destinataire : vérifiez qu'il a WhatsApp et que ce n'est pas le numéro de Liluvine lui-même."),
]


def motif_en_francais(brut: Optional[str]) -> Optional[str]:
    """Traduit un motif de refus connu de WhatsApp ; un motif inconnu (ou déjà en français) est rendu tel quel."""
    if not brut:
        return brut
    bas = str(brut).lower()
    return next((fr for cle, fr in MOTIFS_META if cle in bas), brut)


def reception(p: dict) -> dict:
    """Ce que SAWALI nous a dit de la RÉCEPTION (retours de statut WhatsApp) : « lu », « remis », « echec » ou « envoye » (accepté, pas encore de nouvelle).
    Un partage compte 1 message pour les SMS en texte + 1 message par SMS en image ; il est « remis » / « lu » quand TOUS ses messages le sont."""
    textes = int(p.get("nb_textes") or 1) if any(not e.get("en_image") for e in p.get("sms") or []) else 0   # version 187 : texte découpé
    attendus = textes + sum(1 for e in p.get("sms") or [] if e.get("en_image"))
    suivi = p.get("suivi") or {}
    etats = [(v or {}).get("etat") for v in suivi.values()]
    if p.get("statut") != "envoye":
        return {"etat": None, "remis": 0, "lus": 0, "attendus": attendus, "cause": None}
    cause = motif_en_francais(next((v.get("cause") for v in suivi.values() if (v or {}).get("etat") == "echec" and v.get("cause")), None))
    remis = sum(1 for e in etats if e in ("remis", "lu"))
    lus = sum(1 for e in etats if e == "lu")
    if "echec" in etats:
        etat = "echec"
    elif attendus and lus >= attendus:
        etat = "lu"
    elif attendus and remis >= attendus:
        etat = "remis"
    else:
        etat = "envoye"
    return {"etat": etat, "remis": remis, "lus": lus, "attendus": attendus, "cause": cause}


def reessayable(p: dict) -> bool:
    """Web 185 — un partage peut être renvoyé s'il a échoué (envoi refusé, ou message non remis) et n'a pas épuisé ses essais."""
    echoue = p.get("statut") == "echec" or reception(p)["etat"] == "echec"
    return echoue and len(p.get("essais") or []) < ESSAIS_MAX


def adresse_verification() -> str:
    """Adresse publique du site pour les liens de vérification (« https://auror.space »)."""
    return (signal_connexion.url_site() or "https://auror.space").rstrip("/")


def messages_texte(partage: dict, en_texte: List[dict], origine: str) -> List[str]:
    """Version 187 — les SMS en texte, regroupés en messages de TEXTE_MESSAGE_MAX caractères au plus (un SMS n'est jamais coupé).
    Un seul message suffit le plus souvent ; sinon chaque message porte « (k/n) » et la suite de la numérotation."""
    quand = datetime.fromisoformat(partage["cree_le"])
    av = adresse_verification()
    groupes: List[List[dict]] = []
    for e in en_texte:
        if groupes and len(message_texte(partage["numero"], origine, quand, groupes[-1] + [e], partie="9/9", adresse_verif=av)) <= TEXTE_MESSAGE_MAX:
            groupes[-1].append(e)
        else:
            groupes.append([e])
    if len(groupes) == 1:
        return [message_texte(partage["numero"], origine, quand, groupes[0], adresse_verif=av)]
    messages, debut = [], 1
    for k, g in enumerate(groupes, 1):
        messages.append(message_texte(partage["numero"], origine, quand, g, debut=debut, partie=f"{k}/{len(groupes)}", adresse_verif=av))
        debut += len(g)
    return messages


def ident_message(partage: dict, piece: str) -> str:
    """Identifiant d'un message chez Liluvine : smspart-<id>-txt au 1er envoi, smspart-<id>-r<n>-txt au n-ième nouvel essai.
    Il change à chaque essai : sinon Liluvine prendrait le nouvel envoi pour un doublon du premier (idempotence)."""
    n = int(partage.get("essai") or 0)
    return f"smspart-{partage['id']}-{f'r{n}-' if n else ''}{piece}"


def vue(p: dict) -> dict:
    """Le partage tel que le site l'affiche (sans les images : elles ne sont jamais gardées)."""
    v = {k: p.get(k) for k in ("id", "numero", "cree_le", "numero_destinataire", "numero_origine", "intitule_origine", "sms", "statut", "erreur", "envoye_le")}
    v["reception"] = reception(p)
    v["erreur"] = motif_en_francais(p.get("erreur"))         # version 186 : refus en français
    v["essais"] = p.get("essais") or []                      # web 185 : essais précédents (destinataire et motif d'échec)
    v["reessayable"] = reessayable(p)
    return v


async def expedier(partage: dict, images: Dict[int, str]) -> None:
    """Envoie le partage par Liluvine : les SMS en texte dans UN message, chaque SMS en image dans son propre message. Met à jour le statut ; ne lève JAMAIS d'exception."""
    try:
        en_texte = [e for i, e in enumerate(partage["sms"]) if i not in images]
        origine = partage.get("intitule_origine") or partage["numero_origine"]          # l'intitulé choisi dans le Profil, sinon le numéro du compte
        source = f"auRor — {origine}"[:60]
        if en_texte:
            textes = messages_texte(partage, en_texte, origine)
            # Nombre de messages texte gardé pour le suivi de réception (« remis » quand TOUS le sont)
            await db.sms_partages.update_one({"id": partage["id"]}, {"$set": {"nb_textes": len(textes)}})
            for k, texte in enumerate(textes, 1):
                piece = "txt" if k == 1 else f"txt{k}"              # txt, txt2, txt3… (version 187)
                await poster_a_liluvine({"id": ident_message(partage, piece), "to": partage["numero_destinataire"], "source": source, "message": texte})
        for i, data_url in sorted(images.items()):
            e = partage["sms"][i]
            entete, _, b64 = data_url.partition(",")
            mime = entete[5:].split(";")[0] if entete.startswith("data:") else "image/png"
            await poster_a_liluvine({"id": ident_message(partage, f"img{i}"), "to": partage["numero_destinataire"], "source": source,
                                     "message": f"🧾 Preuve de paiement n° {partage['numero']}",
                                     "media": {"type": "image", "contenu_base64": b64, "mime": mime, "nom_fichier": f"sms-{i + 1}.png",
                                               "legende": f"🧾 {partage['numero']} · {e['adresse']} · {date_heure_fr(e['quand'])}"
                                                          + (f" · 🔐 {adresse_verification()}/v/{e['verif']}" if e.get("verif") else "")}})
        await db.sms_partages.update_one({"id": partage["id"]}, {"$set": {"statut": "envoye", "envoye_le": maintenant().isoformat(), "erreur": None}})
    except HTTPException as exc:
        await db.sms_partages.update_one({"id": partage["id"]}, {"$set": {"statut": "echec", "erreur": str(exc.detail)[:200]}})
    except Exception as exc:                                    # noqa: BLE001
        logger.warning("Partage de SMS non envoyé (%s)", type(exc).__name__)
        await db.sms_partages.update_one({"id": partage["id"]}, {"$set": {"statut": "echec", "erreur": "Envoi impossible pour le moment"}})


def lancer(partage: dict, images: Dict[int, str]) -> None:
    """Lance l'envoi EN ARRIÈRE-PLAN (règle 7) : la page répond tout de suite."""
    tache = asyncio.get_running_loop().create_task(expedier(partage, images))
    _taches.add(tache)
    tache.add_done_callback(_taches.discard)


def sans_plafond(user: dict) -> bool:
    """Web 184 : l'administrateur de la plateforme (le propriétaire, « super admin ») partage sans plafond quotidien."""
    return user.get("role") == "admin"


@router.post("", status_code=201, dependencies=[Depends(limiter_appels_publics)])
async def partager(data: Demande, user: dict = Depends(get_current_user)):
    if not signal_connexion.configure():
        raise HTTPException(503, "Le partage par WhatsApp n'est pas configuré sur cette plateforme")
    if not data.accord:
        raise HTTPException(422, "Confirmez que le destinataire est d'accord pour recevoir ces SMS")
    try:
        destinataire = normaliser_telephone(data.telephone).lstrip("+")      # règle du Burkina Faso (8 chiffres → 226…)
    except ErreurSaisie:
        raise HTTPException(422, "Numéro invalide : 8 chiffres au Burkina Faso (ex. 70 00 00 00) ou numéro international")
    # Plafond sur 24 h glissantes : 20 partages pour un utilisateur ; l'administrateur (propriétaire) n'en a pas
    if not sans_plafond(user):
        depuis = (maintenant() - timedelta(hours=24)).isoformat()
        if await db.sms_partages.count_documents({"user_id": user["id"], "cree_le": {"$gte": depuis}}) >= PARTAGES_PAR_JOUR:
            raise HTTPException(429, f"{PARTAGES_PAR_JOUR} partages par jour au maximum : réessayez demain")
    for e in data.elements:
        if e.image is not None and not e.image.startswith(("data:image/png;base64,", "data:image/jpeg;base64,")):
            raise HTTPException(422, "Image invalide (PNG ou JPEG attendu)")
    ts = maintenant()
    # Version 188 : codes de vérification — format contrôlé, jamais deux fois le même (dans la demande ni dans la table)
    codes = [e.verif or nouveau_code_verif() for e in data.elements]
    if any(not RE_VERIF.match(c) for c in codes) or len(set(codes)) != len(codes):
        raise HTTPException(422, "Code de vérification invalide : rechargez la page puis recommencez")
    if await db.sms_partages.find_one({"sms.verif": {"$in": codes}}, {"_id": 1}):
        raise HTTPException(409, "Code de vérification déjà utilisé : recommencez le partage")
    # Le SOLDE est biffé ICI aussi, quoi qu'ait fait le site
    sms = [{"adresse": e.adresse.strip(), "quand": e.quand, "texte": biffer_solde(e.texte.strip())[:TEXTE_MAX], "en_image": e.image is not None,
            "verif": codes[i]} for i, e in enumerate(data.elements)]
    partage = {"id": str(uuid.uuid4()), "user_id": user["id"], "numero": await prochain_numero(user["id"], ts.year), "cree_le": ts.isoformat(),
               "numero_destinataire": destinataire, "numero_origine": numero_du_compte(user), "intitule_origine": await intitule_du_compte(user["id"], numero_du_compte(user)),
               "sms": sms, "statut": "en_cours", "erreur": None, "envoye_le": None}
    await db.sms_partages.insert_one(partage.copy())
    images = {i: e.image for i, e in enumerate(data.elements) if e.image is not None}
    lancer(partage, images)
    return vue(partage)


@router.post("/{partage_id}/reessayer", dependencies=[Depends(limiter_appels_publics)])
async def reessayer(partage_id: str, data: Reessai, user: dict = Depends(get_current_user)):
    """Web 185 (propriétaire, 09/12/2026) : « Réessayer l'envoi en changeant le destinataire ». Le partage garde son numéro SMP ;
    l'essai précédent (destinataire, motif) est noté dans `essais`, le suivi de réception repart de zéro."""
    if not signal_connexion.configure():
        raise HTTPException(503, "Le partage par WhatsApp n'est pas configuré sur cette plateforme")
    partage = await db.sms_partages.find_one({"id": partage_id, "user_id": user["id"]}, SANS_ID)
    if not partage:
        raise HTTPException(404, "Partage introuvable")
    if not reessayable(partage):
        raise HTTPException(409, "Ce partage ne peut pas être renvoyé (il n'est pas en échec, ou les 5 essais sont épuisés)")
    if not data.accord:
        raise HTTPException(422, "Confirmez que le destinataire est d'accord pour recevoir ces SMS")
    try:
        destinataire = normaliser_telephone(data.telephone).lstrip("+")
    except ErreurSaisie:
        raise HTTPException(422, "Numéro invalide : 8 chiffres au Burkina Faso (ex. 70 00 00 00) ou numéro international")
    # Images : une par SMS « en image », refabriquée par le site ; contrôlées comme au premier envoi
    images: Dict[int, str] = {}
    if not data.garder_images:                                 # version 187 : en texte par défaut
        partage["sms"] = [{**e, "en_image": False} for e in partage["sms"]]
    for i, e in enumerate(partage["sms"]):
        if not e.get("en_image"):
            continue
        img = data.images.get(str(i))
        if not img or len(img) > IMAGE_MAX or not img.startswith(("data:image/png;base64,", "data:image/jpeg;base64,")):
            raise HTTPException(422, f"Image du SMS n° {i + 1} manquante ou invalide (PNG ou JPEG attendu)")
        images[i] = img
    ancien = {"le": maintenant().isoformat(), "destinataire": partage["numero_destinataire"],
              "erreur": motif_en_francais(partage.get("erreur")) or reception(partage).get("cause") or "Non remis"}
    essai = int(partage.get("essai") or 0) + 1
    maj = {"numero_destinataire": destinataire, "statut": "en_cours", "erreur": None, "envoye_le": None, "suivi": {}, "essai": essai,
           "sms": partage["sms"], "nb_textes": None}
    await db.sms_partages.update_one({"id": partage_id}, {"$set": maj, "$push": {"essais": ancien}})
    partage.update(maj)
    partage["essais"] = (partage.get("essais") or []) + [ancien]
    lancer(partage, images)
    return vue(partage)


@router.get("")
async def lister(user: dict = Depends(get_current_user)):
    docs = await db.sms_partages.find({"user_id": user["id"]}, SANS_ID).sort("cree_le", -1).to_list(200)
    return {"partages": [vue(p) for p in docs], "par_jour": None if sans_plafond(user) else PARTAGES_PAR_JOUR, "elements_max": ELEMENTS_MAX}


@router.get("/intitule")
async def lire_intitule(user: dict = Depends(get_current_user)):
    defaut = numero_du_compte(user)
    return {"intitule": await intitule_du_compte(user["id"], defaut), "par_defaut": defaut, "personnalise": (await intitule_du_compte(user["id"], "")) != "", "maximum": INTITULE_MAX}


@router.put("/intitule")
async def changer_intitule(data: Intitule, user: dict = Depends(get_current_user)):
    propre = nettoyer_intitule(data.intitule)
    if propre:
        await db.users.update_one({"id": user["id"]}, {"$set": {"intitule_partage": propre}})
    else:                                                      # vide : retour au numéro du compte
        await db.users.update_one({"id": user["id"]}, {"$unset": {"intitule_partage": ""}})
    defaut = numero_du_compte(user)
    return {"intitule": propre or defaut, "par_defaut": defaut, "personnalise": bool(propre), "maximum": INTITULE_MAX}


# ------------------------------------------------------------------------------------------------------------------------------
# Version 188 — VÉRIFICATION PUBLIQUE d'une preuve (sans compte) : la personne qui a reçu une preuve compare avec l'original.
# Ne montre QUE ce que le destinataire a déjà reçu (SMS au solde masqué, n° SMP, date, intitulé de la source) : jamais le numéro
# du destinataire, ni l'identifiant du compte. Limiteur d'appels par adresse IP contre les essais de codes au hasard.
# ------------------------------------------------------------------------------------------------------------------------------
routeur_preuves = APIRouter(prefix="/preuves", tags=["Vérification des preuves"])


@routeur_preuves.get("/{code}", dependencies=[Depends(limiter_appels_publics)])
async def verifier_preuve(code: str):
    propre = re.sub(r"[\s-]", "", str(code or "")).upper()[:20]
    if not RE_VERIF.match(propre):
        raise HTTPException(404, "Preuve introuvable : vérifiez le code (12 caractères)")
    p = await db.sms_partages.find_one({"sms.verif": propre}, SANS_ID)
    if not p:
        raise HTTPException(404, "Preuve introuvable : ce code n'a pas été délivré par auRor")
    e = next(x for x in p["sms"] if x.get("verif") == propre)
    return {"authentique": True, "code": propre, "partage": p["numero"], "partage_le": p["cree_le"],
            "origine": p.get("intitule_origine") or p.get("numero_origine"),
            "sms": {"adresse": e["adresse"], "quand": e["quand"], "texte": e["texte"]}}
