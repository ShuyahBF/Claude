"""Évaluation : Liluvine écrit des questions à partir des pages lues, puis note les réponses (IA chez SAWALI).

Rien n'est gardé ici : les questions et les réponses restent sur le téléphone. Des plafonds limitent le coût :
par téléphone et par mois, et pour tout le serveur et par jour."""
import hashlib
import hmac
import json
import os
import time
from datetime import datetime, timedelta, timezone
from typing import List

import httpx
from fastapi import HTTPException
from pydantic import BaseModel, Field


class Appareil(BaseModel):
    appareil: str = Field(pattern=r"^[a-f0-9]{32}$")            # identifiant tiré au hasard à l'installation
    matiere: str = Field(min_length=1, max_length=120)
    classe: str = Field("", max_length=80)
    niveau: str = Field("", max_length=20)


class DemandeQuestions(Appareil):
    theme: str = Field("", max_length=200)
    textes: str = Field(min_length=40, max_length=14_000)
    nombre: int = Field(5, ge=1, le=10)
    deja: List[str] = Field(default_factory=list, max_length=40)


class DemandeCorrection(Appareil):
    question: str = Field(min_length=3, max_length=800)
    attendu: str = Field("", max_length=1500)
    reponse: str = Field(min_length=1, max_length=4000)
    cours: str = Field("", max_length=8000)


def monter_evaluation(app, base, transport=None):
    async def relayer(chemin: str, demande: Appareil, genre: str, mois_maxi: int, jour_maxi: int, refus: str):
        cle = os.environ.get("LILUVINE_WA_HMAC", "").strip()
        if not cle:
            raise HTTPException(503, "L'évaluation n'est pas encore activée.")
        depot = await base()
        maintenant = datetime.now(timezone.utc)
        compteurs = [(f"{genre}:mois:{maintenant:%Y-%m}:{demande.appareil}", mois_maxi, maintenant + timedelta(days=40), refus),
                     (f"{genre}:jour:{maintenant:%Y-%m-%d}", jour_maxi, maintenant + timedelta(days=2), "Trop de demandes aujourd'hui : réessayez demain.")]
        pris, rang = [], 0
        for nom, maxi, expire, message in compteurs:
            n = await depot.compter(nom, maxi, expire)
            if not n:
                for p in pris:
                    await depot.rendre(p)
                raise HTTPException(429, message)
            pris.append(nom)
            rang = rang or n
        corps = json.dumps(demande.model_dump(exclude={"appareil"}), ensure_ascii=False)
        ts = str(int(time.time()))
        entetes = {"Content-Type": "application/json", "X-Emetteur": "polleni", "X-Timestamp": ts,
                   "X-Signature": hmac.new(cle.encode(), f"{ts}.{corps}".encode(), hashlib.sha256).hexdigest()}
        sawali = os.environ.get("SAWALI_URL", "https://api.sawalismartsystems.com").rstrip("/")
        try:
            async with httpx.AsyncClient(timeout=90, transport=transport) as client:
                r = await client.post(f"{sawali}/api{chemin}", content=corps.encode(), headers=entetes)
            r.raise_for_status()
            resultat = dict(r.json())
        except (httpx.HTTPError, ValueError, TypeError):
            for p in pris:
                await depot.rendre(p)                          # un échec ne consomme pas le quota
            raise HTTPException(502, "Liluvine n'a pas pu répondre : réessayez dans un instant.")
        return {**resultat, "reste": max(0, mois_maxi - rang)}

    @app.post("/api/eval/questions")
    async def questions(d: DemandeQuestions):
        maxi = int(os.environ.get("EVAL_QUESTIONS_PAR_MOIS", "40"))
        return await relayer("/polleni-plateformes/eval/questions", d, "evalq", maxi, int(os.environ.get("EVAL_QUESTIONS_PAR_JOUR", "200")),
                             f"Limite de {maxi} séries de questions ce mois atteinte.")

    @app.post("/api/eval/corriger")
    async def corriger(d: DemandeCorrection):
        maxi = int(os.environ.get("EVAL_CORRECTIONS_PAR_MOIS", "300"))
        return await relayer("/polleni-plateformes/eval/corriger", d, "evalc", maxi, int(os.environ.get("EVAL_CORRECTIONS_PAR_JOUR", "1500")),
                             f"Limite de {maxi} corrections ce mois atteinte.")
