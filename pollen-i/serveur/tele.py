# -*- coding: utf-8 -*-
"""
« Ma Télé » : afficher sur un téléviseur la page de cours ouverte sur le téléphone.

La télé ouvre /tv et reçoit un code à 6 chiffres ; l'élève le saisit dans Pollen-i (compte connecté).
Le téléphone envoie ensuite ce qu'il veut montrer ; la télé interroge le serveur toutes les 2 secondes.
Rien n'est écrit en base : tout reste en mémoire et s'efface seul (un redémarrage du serveur redonne un code).
"""
import base64
import binascii
import hmac
import secrets
import time
from pathlib import Path
from typing import List, Optional

from fastapi import FastAPI, Header, HTTPException, Request
from fastapi.responses import HTMLResponse
from pydantic import BaseModel, Field

ATTENTE_S = 10 * 60          # un code non utilisé vit 10 minutes
INACTIVE_S = 2 * 3600        # une télé associée sans nouvel envoi est oubliée au bout de 2 heures
TELES_MAX = 80               # borne la mémoire du serveur


class Code(BaseModel):
    code: str = Field(..., pattern=r"^\d{6}$")


class Vue(BaseModel):
    titre: str = Field("", max_length=200)
    texte: str = Field("", max_length=20000)
    surlignes: List[List[int]] = Field(default_factory=list, max_length=300)   # [début, fin, couleur]
    image: str = Field("", max_length=900_000)                                  # JPEG en base64
    position: int = Field(0, ge=0, le=200)                                      # défilement commandé par le téléphone


def monter_tele(app: FastAPI) -> None:
    teles: dict = {}
    creations: dict = {}
    essais: dict = {}

    def limiter(memoire: dict, cle: str, maxi: int, duree: int, message: str) -> None:
        recents = [t for t in memoire.get(cle, []) if time.time() - t < duree]
        if len(recents) >= maxi:
            raise HTTPException(429, message)
        memoire[cle] = recents + [time.time()]

    def menage() -> None:
        maintenant = time.time()
        for id_ in [i for i, t in teles.items() if maintenant - t["vu"] > (INACTIVE_S if t["compte"] else ATTENTE_S)]:
            del teles[id_]

    def de_la_tele(id_: str, x_jeton: Optional[str]) -> dict:
        menage()
        t = teles.get(id_)
        if not t or not hmac.compare_digest(t["jeton"], x_jeton or ""):
            raise HTTPException(404, "Cette télé n'est plus reliée.")
        return t

    async def du_telephone(id_: str, x_jeton: Optional[str]) -> dict:
        compte = await app.state.compte_de(x_jeton)
        menage()
        t = teles.get(id_)
        if not t or t["compte"] != compte["_id"]:
            raise HTTPException(404, "La télé n'est plus reliée : saisissez son nouveau code.")
        return t

    @app.get("/tv", response_class=HTMLResponse)
    async def page():
        return HTMLResponse((Path(__file__).parent / "tv.html").read_text(encoding="utf-8"), headers={"Cache-Control": "no-store"})

    @app.post("/api/tv", status_code=201)
    async def nouvelle(requete: Request):
        ip = (requete.headers.get("x-forwarded-for") or (requete.client.host if requete.client else "?")).split(",")[-1].strip()
        limiter(creations, ip, 30, 3600, "Trop de demandes, réessayez plus tard.")
        menage()
        if len(teles) >= TELES_MAX:
            libres = sorted((t["vu"], i) for i, t in teles.items() if not t["compte"])
            if not libres:
                raise HTTPException(503, "Toutes les places sont prises, réessayez plus tard.")
            del teles[libres[0][1]]
        pris = {t["code"] for t in teles.values()}
        code = next(c for c in iter(lambda: "%06d" % secrets.randbelow(1_000_000), None) if c not in pris)
        id_, jeton = secrets.token_urlsafe(12), secrets.token_urlsafe(24)
        teles[id_] = {"jeton": jeton, "code": code, "compte": "", "vu": time.time(), "version": 0, "vue": None}
        return {"id": id_, "jeton": jeton, "code": code}

    @app.get("/api/tv/{id_}")
    async def lire(id_: str, v: int = 0, x_jeton: Optional[str] = Header(None)):
        t = de_la_tele(id_, x_jeton)
        return {"appaire": bool(t["compte"]), "version": t["version"], "vue": t["vue"] if t["version"] != v else None}

    @app.post("/api/tv/appairer")
    async def appairer(d: Code, x_jeton: Optional[str] = Header(None)):
        compte = await app.state.compte_de(x_jeton)
        await app.state.exiger(compte["_id"], "apprenant")
        limiter(essais, compte["_id"], 10, 900, "Trop d'essais : réessayez dans 15 minutes.")
        menage()
        trouve = next((i for i, t in teles.items() if not t["compte"] and t["code"] == d.code), None)
        if not trouve:
            raise HTTPException(404, "Code inconnu ou expiré : lisez celui affiché par la télé.")
        for autre in [i for i, t in teles.items() if t["compte"] == compte["_id"]]:   # une seule télé par compte
            del teles[autre]
        teles[trouve].update(compte=compte["_id"], code="", vu=time.time())
        return {"id": trouve}

    @app.put("/api/tv/{id_}/vue")
    async def montrer(id_: str, vue: Vue, x_jeton: Optional[str] = Header(None)):
        t = await du_telephone(id_, x_jeton)
        if vue.image:
            try:
                octets = base64.b64decode(vue.image, validate=True)
            except (binascii.Error, ValueError):
                raise HTTPException(422, "Image illisible.")
            if not octets.startswith(b"\xff\xd8"):
                raise HTTPException(422, "Image illisible.")
        t.update(vue=vue.model_dump(), version=t["version"] + 1, vu=time.time())
        return {"version": t["version"]}

    @app.delete("/api/tv/{id_}")
    async def arreter(id_: str, x_jeton: Optional[str] = Header(None)):
        await du_telephone(id_, x_jeton)
        del teles[id_]
        return {"ok": True}
