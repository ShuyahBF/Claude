"""Numéros d'enregistrement des pièces attachées aux paiements (FCT-2026-000012, RCU-2026-000003…) — UN compteur par compte auRor.

Pour un développeur WinDev : le numéro doit être unique quel que soit le téléphone qui enregistre la pièce. Le compteur vit donc sur le SERVEUR, rattaché au
compte (numéro WhatsApp / e-mail = le compte connecté), un compteur par préfixe et par année. Chaque appel réserve un bloc de numéros d'un coup, de façon
atomique : deux téléphones qui numérotent en même temps ne reçoivent jamais le même numéro. Le serveur ne voit ni la photo ni son contenu, seulement un compteur.

Route (utilisateur connecté) :
    POST /api/pieces/numeros   {prefixe, annee, nombre, plancher}  →  {numeros:[«FCT-2026-000001», …]}
        « plancher » : plus grand numéro déjà utilisé sur un téléphone (pièces numérotées avant ce service) ; le compteur ne repart jamais en dessous.
"""
from __future__ import annotations

from typing import List

from fastapi import APIRouter, Depends
from pydantic import BaseModel, Field
from pymongo.errors import DuplicateKeyError

from db import db
from limiteur import limiter_appels_publics
from securite import get_current_user

PREFIXES = ("TCK", "FCT", "RCU", "LST", "PCE")        # ticket, facture, reçu, liste de courses, autre pièce (même liste que le site : lib/piecesNumeros.js)
NOMBRE_MAX = 200

router = APIRouter(prefix="/pieces", tags=["Pièces des paiements"])


# Modèle au NIVEAU DU MODULE : FastAPI ne retrouve pas les modèles déclarés dans une fonction
class Demande(BaseModel):
    prefixe: str = Field(pattern="^(TCK|FCT|RCU|LST|PCE)$")
    annee: int = Field(ge=2000, le=2100)
    nombre: int = Field(ge=0, le=NOMBRE_MAX)       # 0 : seulement relever le plancher (aucun numéro consommé)
    plancher: int = Field(default=0, ge=0, le=999_999)


def formater(prefixe: str, annee: int, n: int) -> str:
    """Même écriture que le site : PRÉFIXE-ANNÉE-000001."""
    return f"{prefixe}-{annee}-{n:06d}"


@router.post("/numeros", dependencies=[Depends(limiter_appels_publics)])
async def reserver_numeros(data: Demande, user: dict = Depends(get_current_user)) -> dict:
    cle = f"{data.prefixe}-{data.annee}"
    filtre = {"user_id": user["id"], "cle": cle}
    for _ in range(3):                                     # une création simultanée par deux téléphones peut échouer une fois : on recommence
        try:
            if data.plancher:                              # le compteur ne repart jamais en dessous d'un numéro déjà utilisé
                await db.compteurs_pieces.update_one(filtre, {"$max": {"n": data.plancher}}, upsert=True)
            doc = await db.compteurs_pieces.find_one_and_update(filtre, {"$inc": {"n": data.nombre}}, upsert=True, return_document=True, projection={"_id": 0, "n": 1})
            break
        except DuplicateKeyError:
            continue
    else:
        doc = await db.compteurs_pieces.find_one_and_update(filtre, {"$inc": {"n": data.nombre}}, return_document=True, projection={"_id": 0, "n": 1})
    fin = int(doc["n"])
    return {"numeros": [formater(data.prefixe, data.annee, n) for n in range(fin - data.nombre + 1, fin + 1)]}
