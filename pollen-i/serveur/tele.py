# -*- coding: utf-8 -*-
"""
« Ma Télé » : afficher Pollen-i sur un téléviseur, en grand et au format de la télé.

La télé ouvre /tv une première fois et reçoit un code à 6 chiffres qui lui reste pour toujours :
il est gardé en base et n'est jamais attribué à une autre télé. L'élève le saisit une seule fois ;
son compte s'en souvient. Ce qui est affiché reste en mémoire du serveur, rien n'en est écrit en base.
"""
import base64
import binascii
import hashlib
import hmac
import secrets
import time
from datetime import datetime, timezone
from pathlib import Path
from typing import List, Optional

from fastapi import FastAPI, Header, HTTPException, Request
from fastapi.responses import HTMLResponse
from pydantic import BaseModel, Field

ALLUMEE_S = 15               # la télé interroge toutes les 2 secondes
IMAGES_MAX = 80              # borne la mémoire : au-delà, les affichages les plus anciens sont oubliés


class Code(BaseModel):
    code: str = Field(..., pattern=r"^\d{6}$")


class Carte(BaseModel):
    titre: str = Field("", max_length=120)
    lignes: List[str] = Field(default_factory=list, max_length=20)


class Vue(BaseModel):
    titre: str = Field("", max_length=200)
    texte: str = Field("", max_length=20000)
    surlignes: List[List[int]] = Field(default_factory=list, max_length=300)   # [début, fin, couleur]
    image: str = Field("", max_length=900_000)                                  # JPEG en base64
    cartes: List[Carte] = Field(default_factory=list, max_length=24)
    position: int = Field(0, ge=0, le=200)                                      # défilement commandé par le téléphone


def empreinte(t: str) -> str:
    return hashlib.sha256(t.encode()).hexdigest()


def monter_tele(app: FastAPI, base) -> None:
    ecrans: dict = {}        # id -> {"vue", "version", "vue_tele"}
    creations: dict = {}
    essais: dict = {}

    def limiter(memoire: dict, cle: str, maxi: int, duree: int, message: str) -> None:
        recents = [t for t in memoire.get(cle, []) if time.time() - t < duree]
        if len(recents) >= maxi:
            raise HTTPException(429, message)
        memoire[cle] = recents + [time.time()]

    def ecran(id_: str) -> dict:
        if id_ not in ecrans and len(ecrans) >= IMAGES_MAX:
            del ecrans[min(ecrans, key=lambda i: ecrans[i]["vue_tele"])]
        # La version part de l'heure : après un redémarrage, elle ne retombe jamais sur une valeur déjà vue
        return ecrans.setdefault(id_, {"vue": None, "version": int(time.time()), "vue_tele": 0.0})

    def allumee(id_: str) -> bool:
        return time.time() - ecrans.get(id_, {}).get("vue_tele", 0) < ALLUMEE_S

    async def de_la_tele(id_: str, x_jeton: Optional[str]) -> dict:
        t = await (await base()).lire_tele(id_)
        if not t or not hmac.compare_digest(t["jeton"], empreinte(x_jeton or "")):
            raise HTTPException(404, "Cette télé n'est pas connue.")
        return t

    async def du_telephone(id_: str, x_jeton: Optional[str]) -> tuple:
        compte = await app.state.compte_de(x_jeton)
        t = await (await base()).lire_tele(id_)
        if not t or compte["_id"] not in t["comptes"]:
            raise HTTPException(404, "La télé n'est plus reliée : saisissez son code.")
        return t, compte

    @app.get("/tv", response_class=HTMLResponse)
    async def page():
        return HTMLResponse((Path(__file__).parent / "tv.html").read_text(encoding="utf-8"), headers={"Cache-Control": "no-store"})

    @app.post("/api/tv", status_code=201)
    async def nouvelle(requete: Request):
        """Première visite d'une télé : un code qui n'a jamais été donné."""
        ip = (requete.headers.get("x-forwarded-for") or (requete.client.host if requete.client else "?")).split(",")[-1].strip()
        limiter(creations, ip, 10, 3600, "Trop de demandes, réessayez plus tard.")
        depot = await base()
        for _ in range(20):
            code = "%06d" % secrets.randbelow(1_000_000)
            if await depot.chercher_tele(code):
                continue
            id_, jeton = secrets.token_urlsafe(12), secrets.token_urlsafe(24)
            await depot.ecrire_tele({"_id": id_, "code": code, "jeton": empreinte(jeton), "comptes": [], "cree_le": datetime.now(timezone.utc).isoformat()})
            return {"id": id_, "jeton": jeton, "code": code}
        raise HTTPException(503, "Aucun code libre pour le moment.")

    @app.get("/api/tv/mienne")
    async def mienne(x_jeton: Optional[str] = Header(None)):
        """La télé gardée dans le compte : retrouvée sur un nouveau téléphone, sans ressaisir le code."""
        compte = await app.state.compte_de(x_jeton)
        connue = compte.get("tele") or {}
        t = await (await base()).lire_tele(connue.get("id", "")) if connue else None
        if not t or compte["_id"] not in t["comptes"]:
            return {"id": "", "code": "", "allumee": False}
        return {"id": t["_id"], "code": t["code"], "allumee": allumee(t["_id"])}

    @app.get("/api/tv/{id_}")
    async def lire(id_: str, v: int = 0, x_jeton: Optional[str] = Header(None)):
        t = await de_la_tele(id_, x_jeton)
        e = ecran(id_)
        e["vue_tele"] = time.time()
        return {"code": t["code"], "appaire": bool(t["comptes"]), "version": e["version"], "vue": e["vue"] if e["version"] != v else None}

    @app.post("/api/tv/appairer")
    async def appairer(d: Code, x_jeton: Optional[str] = Header(None)):
        compte = await app.state.compte_de(x_jeton)
        await app.state.exiger(compte["_id"], "apprenant")
        limiter(essais, compte["_id"], 10, 900, "Trop d'essais : réessayez dans 15 minutes.")
        depot = await base()
        t = await depot.chercher_tele(d.code)
        if not t:
            raise HTTPException(404, "Code inconnu : lisez celui affiché par la télé.")
        if compte["_id"] not in t["comptes"]:                       # la famille peut partager la même télé
            t["comptes"] = (t["comptes"] + [compte["_id"]])[-10:]
            await depot.ecrire_tele(t)
        compte["tele"] = {"id": t["_id"]}
        await depot.ecrire_compte(compte)
        return {"id": t["_id"], "code": t["code"]}

    @app.put("/api/tv/{id_}/vue")
    async def montrer(id_: str, vue: Vue, x_jeton: Optional[str] = Header(None)):
        await du_telephone(id_, x_jeton)
        if vue.image:
            try:
                octets = base64.b64decode(vue.image, validate=True)
            except (binascii.Error, ValueError):
                raise HTTPException(422, "Image illisible.")
            if not octets.startswith(b"\xff\xd8"):
                raise HTTPException(422, "Image illisible.")
        e = ecran(id_)
        e.update(vue=vue.model_dump(), version=e["version"] + 1)
        return {"version": e["version"], "allumee": allumee(id_)}

    @app.delete("/api/tv/{id_}")
    async def oublier(id_: str, x_jeton: Optional[str] = Header(None)):
        """Retire la télé du compte. Son code lui reste."""
        t, compte = await du_telephone(id_, x_jeton)
        depot = await base()
        t["comptes"] = [c for c in t["comptes"] if c != compte["_id"]]
        await depot.ecrire_tele(t)
        compte.pop("tele", None)
        await depot.ecrire_compte(compte)
        ecrans.pop(id_, None)
        return {"ok": True}
