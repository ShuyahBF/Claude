"""Partage de l'apprenant : BULLETIN pour ses parents, et CLASSES (groupes d'apprenants).

Bulletin : chiffré par le téléphone, la clé n'est que dans le lien donné au parent (après le « # ») : le serveur ne peut pas le lire.
Classes : réservées aux comptes en ligne ; on y entre avec le code de la classe ; seuls les membres lisent. Les autres membres ne
voient que le nom choisi par chacun : ni numéro, ni e-mail, ni identifiant de compte."""
import hashlib
import hmac
import json
import secrets
import time
from datetime import datetime, timedelta, timezone
from pathlib import Path
from typing import Literal, Optional

from fastapi import FastAPI, Header, HTTPException, Request
from fastapi.responses import HTMLResponse
from pydantic import BaseModel, Field

CONSERVATION_BULLETIN = timedelta(days=30)
MEMBRES_MAX, CLASSES_MAX, ELEMENTS_GARDES, CONTENU_MAX = 100, 20, 300, 60_000
ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"


class Bulletin(BaseModel):
    donnees: str = Field(min_length=20, max_length=300_000)


class Creation(BaseModel):
    nom: str = Field(min_length=2, max_length=60)
    pseudo: str = Field(min_length=2, max_length=60)


class Entree(BaseModel):
    code: str = Field(min_length=4, max_length=12)
    pseudo: str = Field(min_length=2, max_length=60)


class Nom(BaseModel):
    nom: str = Field(min_length=2, max_length=60)


class Membre(BaseModel):
    membre: str = Field(min_length=4, max_length=24)


class Element(BaseModel):
    type: Literal["message", "matieres", "planning", "evaluation"]
    titre: str = Field("", max_length=120)
    contenu: str = Field(min_length=1, max_length=CONTENU_MAX)        # texte du message, ou JSON de ce qui est partagé


class Score(BaseModel):
    note: float = Field(ge=0, le=10)


def empreinte(t: str) -> str:
    return hashlib.sha256(t.encode()).hexdigest()


def monter_partage(app: FastAPI, base) -> None:
    creations, essais = {}, {}

    def limiter(memo: dict, cle: str, maxi: int, message: str) -> None:
        recents = [t for t in memo.get(cle, []) if time.time() - t < 3600]
        if len(recents) >= maxi:
            raise HTTPException(429, message)
        memo[cle] = recents + [time.time()]

    # ------------------------------------------------------------------ bulletin des parents
    async def bulletin_a_moi(id_: str, x_jeton: Optional[str]) -> dict:
        f = await (await base()).lire(id_)
        if not f or f.get("type") != "bulletin" or not hmac.compare_digest(f["jeton"], empreinte(x_jeton or "")):
            raise HTTPException(404, "Partage introuvable ou arrêté.")
        return f

    @app.post("/api/bulletins", status_code=201)
    async def creer_bulletin(requete: Request):
        ip = (requete.headers.get("x-forwarded-for") or (requete.client.host if requete.client else "?")).split(",")[-1].strip()
        limiter(creations, ip, 20, "Trop de demandes, réessayez plus tard.")
        id_, jeton = "b-" + secrets.token_urlsafe(16), secrets.token_urlsafe(24)
        await (await base()).creer({"_id": id_, "type": "bulletin", "jeton": empreinte(jeton), "donnees": "", "invitation_empreinte": "",
                                    "expire": datetime.now(timezone.utc) + CONSERVATION_BULLETIN})
        return {"id": id_, "jeton": jeton}

    @app.put("/api/bulletins/{id_}")
    async def deposer(id_: str, b: Bulletin, x_jeton: Optional[str] = Header(None)):
        await bulletin_a_moi(id_, x_jeton)
        await (await base()).noter(id_, {"donnees": b.donnees, "maj": datetime.now(timezone.utc).isoformat(),
                                         "expire": datetime.now(timezone.utc) + CONSERVATION_BULLETIN})
        return {"ok": True}

    @app.delete("/api/bulletins/{id_}")
    async def effacer(id_: str, x_jeton: Optional[str] = Header(None)):
        await bulletin_a_moi(id_, x_jeton)
        await (await base()).supprimer(id_)
        return {"ok": True}

    @app.get("/api/bulletins/{id_}")
    async def lire_bulletin(id_: str):
        f = await (await base()).lire(id_)
        if not f or f.get("type") != "bulletin" or not f.get("donnees"):
            raise HTTPException(404, "Partage introuvable ou arrêté.")
        return {"donnees": f["donnees"], "maj": f.get("maj", "")}

    @app.get("/bulletin", response_class=HTMLResponse)
    async def page_bulletin():
        return HTMLResponse((Path(__file__).parent / "bulletin.html").read_text(encoding="utf-8"),
                            headers={"Referrer-Policy": "no-referrer", "Cache-Control": "no-store"})

    # ------------------------------------------------------------------ classes
    async def moi(x_jeton: Optional[str]) -> str:
        return (await app.state.compte_de(x_jeton))["_id"]

    async def classe_de(id_: str, compte: str, admin: bool = False):
        c = await (await base()).lire_classe(id_)
        m = next((m for m in (c or {}).get("membres", []) if m["compte"] == compte), None)
        if not m:
            raise HTTPException(404, "Classe introuvable.")
        if admin and not m["admin"]:
            raise HTTPException(403, "Réservé à l'administrateur de la classe.")
        return c, m

    def membre(compte: str, pseudo: str, admin: bool) -> dict:
        return {"ref": secrets.token_hex(6), "compte": compte, "nom": pseudo.strip(), "admin": admin}

    async def nouveau_code() -> str:
        depot = await base()
        while True:
            code = "".join(secrets.choice(ALPHABET) for _ in range(8))
            if not await depot.classe_par_code(code):
                return code

    async def limite_classes(compte: str) -> None:
        if len(await (await base()).classes_de(compte)) >= CLASSES_MAX:
            raise HTTPException(409, f"{CLASSES_MAX} classes au plus : quittez-en une d'abord.")

    @app.get("/api/classes")
    async def mes_classes(x_jeton: Optional[str] = Header(None)):
        compte = await moi(x_jeton)
        return {"classes": [{"id": c["_id"], "nom": c["nom"], "membres": len(c["membres"]),
                             "admin": any(m["admin"] and m["compte"] == compte for m in c["membres"])}
                            for c in await (await base()).classes_de(compte)]}

    @app.post("/api/classes", status_code=201)
    async def creer_classe(d: Creation, x_jeton: Optional[str] = Header(None)):
        compte = await moi(x_jeton)
        await limite_classes(compte)
        c = {"_id": secrets.token_hex(12), "nom": d.nom.strip(), "code": await nouveau_code(), "membres": [membre(compte, d.pseudo, True)]}
        await (await base()).ecrire_classe(c)
        return {"id": c["_id"], "code": c["code"]}

    @app.post("/api/classes/rejoindre")
    async def rejoindre(d: Entree, x_jeton: Optional[str] = Header(None)):
        compte = await moi(x_jeton)
        limiter(essais, compte, 10, "Trop d'essais de code : réessayez dans une heure.")
        c = await (await base()).classe_par_code(d.code.strip().upper())
        if not c:
            raise HTTPException(404, "Code de classe inconnu.")
        if not any(m["compte"] == compte for m in c["membres"]):
            await limite_classes(compte)
            if len(c["membres"]) >= MEMBRES_MAX:
                raise HTTPException(409, "Cette classe est complète.")
            await (await base()).ajouter_membre(c["_id"], membre(compte, d.pseudo, False))
        return {"id": c["_id"]}

    @app.get("/api/classes/{id_}")
    async def voir(id_: str, x_jeton: Optional[str] = Header(None)):
        compte = await moi(x_jeton)
        c, m = await classe_de(id_, compte)
        elements = await (await base()).elements(id_, ELEMENTS_GARDES)
        return {"id": id_, "nom": c["nom"], "code": c["code"], "admin": m["admin"],
                "membres": [{"ref": x["ref"], "nom": x["nom"], "admin": x["admin"], "moi": x["compte"] == compte} for x in c["membres"]],
                "elements": [{"id": e["_id"], "type": e["type"], "titre": e["titre"], "contenu": e["contenu"], "auteur": e["nom"], "le": e["le"],
                              "a_moi": e["auteur"] == compte, "scores": sorted(e.get("scores", {}).values(), key=lambda s: -s["note"])}
                             for e in elements]}

    @app.post("/api/classes/{id_}/renommer")
    async def renommer(id_: str, d: Nom, x_jeton: Optional[str] = Header(None)):
        c, _ = await classe_de(id_, await moi(x_jeton), admin=True)
        await (await base()).ecrire_classe({**c, "nom": d.nom.strip()})
        return {"ok": True}

    @app.post("/api/classes/{id_}/code")
    async def renouveler_code(id_: str, x_jeton: Optional[str] = Header(None)):
        c, _ = await classe_de(id_, await moi(x_jeton), admin=True)
        code = await nouveau_code()
        await (await base()).ecrire_classe({**c, "code": code})
        return {"code": code}

    async def sortir(c: dict, compte: str) -> None:
        """Retire un membre ; le plus ancien devient administrateur s'il n'en reste plus ; classe vide = effacée."""
        reste = [m for m in c["membres"] if m["compte"] != compte]
        if not reste:
            await (await base()).supprimer_classe(c["_id"])
            return
        if not any(m["admin"] for m in reste):
            reste[0] = {**reste[0], "admin": True}
        await (await base()).ecrire_classe({**c, "membres": reste})

    @app.post("/api/classes/{id_}/quitter")
    async def quitter(id_: str, x_jeton: Optional[str] = Header(None)):
        compte = await moi(x_jeton)
        c, _ = await classe_de(id_, compte)
        await sortir(c, compte)
        return {"ok": True}

    @app.post("/api/classes/{id_}/retirer")
    async def retirer(id_: str, d: Membre, x_jeton: Optional[str] = Header(None)):
        compte = await moi(x_jeton)
        c, _ = await classe_de(id_, compte, admin=True)
        cible = next((m for m in c["membres"] if m["ref"] == d.membre), None)
        if not cible or cible["compte"] == compte:
            raise HTTPException(404, "Membre introuvable.")
        await sortir(c, cible["compte"])
        return {"ok": True}

    @app.post("/api/classes/{id_}/elements", status_code=201)
    async def partager(id_: str, e: Element, x_jeton: Optional[str] = Header(None)):
        compte = await moi(x_jeton)
        _, m = await classe_de(id_, compte)
        if e.type == "message" and len(e.contenu) > 2000:
            raise HTTPException(422, "Message trop long (2 000 caractères au plus).")
        if e.type != "message":
            try:
                json.loads(e.contenu)
            except ValueError:
                raise HTTPException(422, "Contenu illisible.")
        limiter(essais, "envoi:" + compte, 120, "Trop d'envois : patientez un peu.")
        eid = secrets.token_hex(12)
        await (await base()).ecrire_element({"_id": eid, "classe": id_, "type": e.type, "titre": e.titre.strip(), "contenu": e.contenu,
                                             "auteur": compte, "nom": m["nom"], "le": datetime.now(timezone.utc).isoformat(), "scores": {}})
        await (await base()).elaguer(id_, ELEMENTS_GARDES)
        return {"id": eid}

    async def element_de(id_: str, eid: str) -> dict:
        e = await (await base()).element(eid)
        if not e or e["classe"] != id_:
            raise HTTPException(404, "Élément introuvable.")
        return e

    @app.delete("/api/classes/{id_}/elements/{eid}")
    async def retirer_element(id_: str, eid: str, x_jeton: Optional[str] = Header(None)):
        compte = await moi(x_jeton)
        _, m = await classe_de(id_, compte)
        e = await element_de(id_, eid)
        if e["auteur"] != compte and not m["admin"]:
            raise HTTPException(403, "Seuls l'auteur et l'administrateur peuvent supprimer.")
        await (await base()).supprimer_element(eid)
        return {"ok": True}

    @app.post("/api/classes/{id_}/elements/{eid}/score")
    async def noter_score(id_: str, eid: str, s: Score, x_jeton: Optional[str] = Header(None)):
        compte = await moi(x_jeton)
        _, m = await classe_de(id_, compte)
        if (await element_de(id_, eid))["type"] != "evaluation":
            raise HTTPException(422, "Seule une évaluation reçoit un score.")
        await (await base()).noter_score(eid, compte, {"nom": m["nom"], "note": s.note})
        return {"ok": True}
