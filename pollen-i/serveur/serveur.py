"""Serveur Pollen-i : suivi des trajets d'un apprenant par son parent, avec l'accord des deux.

Principes (l'apprenant est souvent mineur) :
  - les positions arrivent CHIFFRÉES par le téléphone ; la clé n'est que dans le lien donné au parent (après le « # »,
    jamais envoyé au serveur) : le serveur ne peut pas lire les trajets ;
  - rien n'est accepté tant que le parent n'a pas donné son accord ;
  - l'apprenant comme le parent peuvent tout arrêter et effacer ;
  - tout s'efface après 7 jours sans nouvelle position.
Variable d'environnement : MONGO_URL (chaîne de connexion MongoDB Atlas).
"""
import hashlib
import hmac
import os
import secrets
import time
from datetime import datetime, timedelta, timezone
from pathlib import Path
from typing import List, Optional

from fastapi import FastAPI, Header, HTTPException, Request
from fastapi.responses import HTMLResponse
from pydantic import BaseModel, Field

from depot import DepotMongo

POINTS_MAX = 500
CONSERVATION = timedelta(days=7)
CREATIONS_PAR_HEURE = 20


class Accord(BaseModel):
    invitation: str = Field(min_length=10, max_length=80)
    nom: str = Field(min_length=2, max_length=60)
    accord: bool


class Point(BaseModel):
    quand: int = Field(ge=0)
    donnees: str = Field(min_length=20, max_length=400)     # position chiffrée (base64)


class Envoi(BaseModel):
    points: List[Point] = Field(min_length=1, max_length=50)


def empreinte(jeton: str) -> str:
    """On ne garde jamais un jeton tel quel, seulement son empreinte."""
    return hashlib.sha256(jeton.encode()).hexdigest()


def creer_application(depot=None) -> FastAPI:
    app = FastAPI(title="Pollen-i", docs_url=None, redoc_url=None)
    creations = {}                                          # adresse -> heures des dernières créations

    async def base():
        nonlocal depot
        if depot is None:
            adresse = os.environ.get("MONGO_URL")
            if not adresse:
                raise HTTPException(503, "Le suivi n'est pas encore activé sur le serveur.")
            nouveau = DepotMongo(adresse)
            await nouveau.preparer()
            depot = nouveau
        return depot

    async def fiche_de(id_: str, jeton: str, roles):
        """Rend la fiche et le rôle (« apprenant » ou « parent ») si le jeton est bon."""
        fiche = await (await base()).lire(id_)
        for role in roles:
            attendu = (fiche or {}).get(role + "_empreinte")
            if attendu and hmac.compare_digest(attendu, empreinte(jeton or "")):
                return fiche, role
        raise HTTPException(404, "Suivi introuvable ou arrêté.")

    @app.get("/api/sante")
    async def sante():
        return {"ok": True, "base": bool(depot or os.environ.get("MONGO_URL"))}

    @app.post("/api/suivis", status_code=201)
    async def creer(requete: Request):
        ip = (requete.headers.get("x-forwarded-for") or (requete.client.host if requete.client else "?")).split(",")[-1].strip()
        recentes = [t for t in creations.get(ip, []) if time.time() - t < 3600]
        if len(recentes) >= CREATIONS_PAR_HEURE:
            raise HTTPException(429, "Trop de demandes, réessayez plus tard.")
        creations[ip] = recentes + [time.time()]
        id_, jeton, invitation = secrets.token_urlsafe(12), secrets.token_urlsafe(24), secrets.token_urlsafe(16)
        await (await base()).creer({
            "_id": id_, "apprenant_empreinte": empreinte(jeton), "invitation_empreinte": empreinte(invitation),
            "parent": None, "points": [], "expire": datetime.now(timezone.utc) + CONSERVATION,
        })
        return {"id": id_, "jeton": jeton, "invitation": invitation}

    @app.post("/api/suivis/{id_}/accepter")
    async def accepter(id_: str, demande: Accord):
        fiche = await (await base()).lire(id_)
        if not fiche or not hmac.compare_digest(fiche["invitation_empreinte"], empreinte(demande.invitation)):
            raise HTTPException(404, "Suivi introuvable ou arrêté.")
        if not demande.accord:
            raise HTTPException(422, "Votre accord est nécessaire.")
        jeton = secrets.token_urlsafe(24)
        premiere = await (await base()).accepter(id_, {
            "parent": {"nom": demande.nom.strip(), "le": datetime.now(timezone.utc).isoformat()}, "parent_empreinte": empreinte(jeton)})
        if not premiere:
            raise HTTPException(409, "Ce lien a déjà été utilisé. Demandez un nouveau lien à l'apprenant.")
        return {"jeton": jeton}

    @app.get("/api/suivis/{id_}")
    async def etat(id_: str, x_jeton: Optional[str] = Header(None)):
        fiche, role = await fiche_de(id_, x_jeton, ("apprenant", "parent"))
        reponse = {"accepte_par": (fiche["parent"] or {}).get("nom")}
        if role == "parent":                                # seul le parent relit les positions
            reponse["points"] = fiche["points"]
        return reponse

    @app.post("/api/suivis/{id_}/positions")
    async def positions(id_: str, envoi: Envoi, x_jeton: Optional[str] = Header(None)):
        fiche, _ = await fiche_de(id_, x_jeton, ("apprenant",))
        if not fiche["parent"]:
            raise HTTPException(403, "Le parent n'a pas encore donné son accord.")
        await (await base()).ajouter(id_, [p.model_dump() for p in envoi.points], POINTS_MAX, datetime.now(timezone.utc) + CONSERVATION)
        return {"recus": len(envoi.points)}

    @app.delete("/api/suivis/{id_}")
    async def arreter(id_: str, x_jeton: Optional[str] = Header(None)):
        await fiche_de(id_, x_jeton, ("apprenant", "parent"))
        await (await base()).supprimer(id_)
        return {"arrete": True}

    @app.get("/suivre", response_class=HTMLResponse)
    async def page():
        return HTMLResponse((Path(__file__).parent / "suivre.html").read_text(encoding="utf-8"),
                            headers={"Referrer-Policy": "no-referrer", "Cache-Control": "no-store"})

    return app


app = creer_application()
