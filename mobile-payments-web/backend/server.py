"""Point d'entrée FastAPI — auRor (version web).

Lancement local : uvicorn server:app --reload
Documentation interactive de l'API : http://localhost:8000/docs
"""
from __future__ import annotations

import asyncio
import logging
import uuid
from datetime import datetime, timezone

from fastapi import APIRouter, FastAPI, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from fastapi.middleware.cors import CORSMiddleware

from catalogue_defaut import initialiser_catalogue
from config import get_settings
from db import db, ensure_indexes
import presence_sawali
import version_plateforme
from messages_validation import erreurs_en_francais
from signal_connexion import adresse_ip
from routes import abonnement, annonceurs, presse, android, anniversaires, archives, auth, catalogue, comptes, comptes_marchands, garde, marchands, meteo, ocr, paiements, presence, publicites, push, qr_operateurs, rappels, rappels_medicaments, rappels_paiements, carnet_ussd, voix, cartes, suppression_compte, portefeuille, journal_operateur, agenda, journal_intime, sauvegarde, moderation_admin, empreinte, google, flux, pieces, sms_partages, retours_sawali
import support_sawali
from securite import hash_password
from ussd import normaliser_email

settings = get_settings()
log = logging.getLogger("paiement_mobile")

app = FastAPI(title="auRor API", version=str(version_plateforme.VERSION or "dev"))


# Web 184 : refus de validation (422) en FRANÇAIS — « 8 éléments au maximum, 18 reçus » au lieu de
# « List should have at most 8 items after validation, not 18 ». Même format de réponse qu'avant.
@app.exception_handler(RequestValidationError)
async def validation_en_francais(_request: Request, exc: RequestValidationError):
    return JSONResponse(status_code=422, content={"detail": erreurs_en_francais(exc.errors())})

app.add_middleware(
    CORSMiddleware,
    allow_origins=settings.frontend_origins,
    allow_credentials=True,  # cookie de session
    allow_methods=["*"],
    allow_headers=["*"],
)

# Toutes les routes sous « /api » : site web (auth, catalogue, marchands, paiements),
# application Android (« /api/android/… ») et visites du site (« /api/presence/visite »).
api = APIRouter(prefix="/api")
# support_sawali : discussion avec le support SAWALI (icône de la page de connexion, lot 24)
for module in (auth, catalogue, marchands, paiements, android, presence, support_sawali, publicites, anniversaires, meteo, rappels, rappels_medicaments, rappels_paiements, abonnement, qr_operateurs, ocr, push, voix, garde, comptes, archives, comptes_marchands, annonceurs, presse, carnet_ussd, cartes, suppression_compte, portefeuille, journal_operateur, agenda, journal_intime, sauvegarde, moderation_admin, empreinte, google, flux, pieces, sms_partages, retours_sawali):
    api.include_router(module.router)
# Lecture publique de la base des codes USSD (lot 110)
api.include_router(carnet_ussd.router_public)
# Vérification publique d'une preuve de SMS partagé, sans compte (version 188)
api.include_router(sms_partages.routeur_preuves)


@api.get("/health")
async def health(request: Request):
    """Santé du serveur (utilisée par Render et par l'état « Serveur actif » de la page de connexion).
    Renvoie aussi l'adresse IP du visiteur (affichée en gris au-dessus de « Serveur actif »)."""
    return {"ok": True, "ip": adresse_ip(request)}


@api.get("/version")
async def version():
    """Version, lot, commit et date de déploiement de l'API (source unique : frontend/src/version.js)."""
    return version_plateforme.infos_version()


app.include_router(api)


async def ensure_admin() -> None:
    """Crée (ou remet administrateur) le compte ADMIN_EMAIL / ADMIN_PASSWORD s'ils sont définis."""
    if not (settings.admin_email and settings.admin_password):
        return
    email = normaliser_email(settings.admin_email)
    existant = await db.users.find_one({"email": email})
    if existant:
        if existant.get("role") != "admin":
            await db.users.update_one({"email": email}, {"$set": {"role": "admin"}})
        return
    await db.users.insert_one({
        "id": str(uuid.uuid4()), "nom": "Administrateur", "prenom": "", "email": email,
        # Téléphone fictif unique (l'administrateur se connecte avec son e-mail)
        "telephone": f"+000{uuid.uuid4().int % 10**9:09d}", "role": "admin",
        "password_hash": hash_password(settings.admin_password), "version_session": 0,
        "cree_le": datetime.now(timezone.utc).isoformat(),
    })


@app.on_event("startup")
async def au_demarrage():
    await ensure_indexes()
    await ensure_admin()
    # Catalogue USSD de départ chargé automatiquement si la base est vide (aucune commande manuelle)
    n = await initialiser_catalogue()
    if n:
        log.info("Catalogue de départ inséré : %s services", n)
    # Signal de présence auprès de SAWALI (au démarrage puis toutes les 5 minutes), en tâche de fond
    _taches_fond.add(asyncio.get_running_loop().create_task(presence_sawali.boucle_presence()))
    # Annonces de la régie SAWALI lues dès le démarrage (arrière-plan) : le premier écran Payer les a déjà
    if presence_sawali.presence_active():
        publicites.lancer_actualisation()
        # Notifications push (application fermée) : passage toutes les minutes en arrière-plan (lot 41)
        _taches_fond.add(asyncio.get_running_loop().create_task(push.boucle_push()))
    # Résumés de presse : un passage par jour à l'heure choisie par l'administrateur (6 h par défaut), en arrière-plan (lot 62)
    # (pas avec la base en mémoire des essais : aucun accès réseau pendant les tests)
    if not get_settings().mongo_url.startswith("mongomock://"):
        await presse.semer()
        _taches_fond.add(asyncio.get_running_loop().create_task(presse.boucle_presse()))
        # Cartes virtuelles programmées (lot 83) : envoyées le jour choisi (ex. anniversaire), à partir de 8 h
        _taches_fond.add(asyncio.get_running_loop().create_task(cartes.boucle_cartes()))


# Référence des tâches de fond (sinon Python pourrait les effacer en cours de route)
_taches_fond: set = set()
