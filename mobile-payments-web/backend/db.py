"""Connexion MongoDB (Motor) avec préfixage automatique des collections.

`db.<nom>` -> collection `mpw_<nom>` (le cluster Atlas peut être partagé avec
adLyn / beAuthentik, chaque projet a son préfixe).
"""
from __future__ import annotations

from motor.motor_asyncio import AsyncIOMotorCollection, AsyncIOMotorDatabase

from config import get_settings

# Projection par défaut : le champ interne "_id" de MongoDB n'est jamais renvoyé
SANS_ID = {"_id": 0}


class PrefixedDatabase:
    """Accès aux collections avec le préfixe du projet (db.users -> mpw_users)."""

    def __init__(self, database: AsyncIOMotorDatabase, prefix: str):
        self._database = database
        self._prefix = prefix

    def __getattr__(self, name: str) -> AsyncIOMotorCollection:
        return self._database[f"{self._prefix}{name}"]


def _make_client(mongo_url: str):
    # MONGO_URL=mongomock:// -> base EN MÉMOIRE (tests, essais sans réseau).
    # Jamais en production : rien n'est conservé à l'arrêt.
    if mongo_url.startswith("mongomock://"):
        from mongomock_motor import AsyncMongoMockClient

        return AsyncMongoMockClient()
    from motor.motor_asyncio import AsyncIOMotorClient

    return AsyncIOMotorClient(mongo_url)


_settings = get_settings()
_client = _make_client(_settings.mongo_url)
db = PrefixedDatabase(_client[_settings.mongo_db_name], _settings.mongo_collection_prefix)


async def ensure_indexes() -> None:
    """Index uniques et index de recherche (idempotent : relancé à chaque démarrage)."""
    # Utilisateurs : téléphone obligatoire et unique ; e-mail unique quand il est renseigné
    await db.users.create_index("id", unique=True)
    await db.users.create_index("telephone", unique=True)
    await db.users.create_index("email", unique=True, partialFilterExpression={"email": {"$type": "string"}})
    # Synchronisation en temps réel (lot 223) : un changement chiffré par compte et par numéro de séquence
    await db.flux.create_index([("user_id", 1), ("seq", 1)], unique=True)
    # Numéros d'enregistrement des pièces : un compteur par compte, préfixe et année
    await db.compteurs_pieces.create_index([("user_id", 1), ("cle", 1)], unique=True)
    await db.sms_partages.create_index([("user_id", 1), ("cree_le", -1)])       # table « SMSPartagés » : mes partages, du plus récent au plus ancien
    await db.sms_partages.create_index("sms.verif", sparse=True)                 # version 188 : vérification publique d'une preuve par son code
    # Connexion par Google (lot 222) : une identité Google ne peut être liée qu'à UN compte
    await db.users.create_index("google.sub", unique=True, partialFilterExpression={"google.sub": {"$type": "string"}})
    # Catalogue : un service par opérateur, pays et nom
    await db.services.create_index("id", unique=True)
    await db.services.create_index([("operateur", 1), ("pays", 1), ("nom", 1)], unique=True)
    # Annuaire des marchands : un code est unique par opérateur
    await db.marchands.create_index([("operateur", 1), ("code", 1)], unique=True)
    # Historique des paiements préparés, par utilisateur
    await db.paiements.create_index("id", unique=True)
    await db.paiements.create_index([("user_id", 1), ("cree_le", -1)])
    # Anniversaires à souhaiter : fiches d'un utilisateur (lot 34)
    await db.anniversaires.create_index("id", unique=True)
    await db.anniversaires.create_index("user_id")
    # Cartes virtuelles (lot 79) : cartes d'un utilisateur
    await db.cartes.create_index("id", unique=True)
    await db.cartes.create_index([("user_id", 1), ("cree_le", -1)])
    # Prévention MongoDB (lot 90) : le passage planifié des cartes d'anniversaire cherche « statut = programmee et
    # date_envoi <= aujourd'hui » à chaque tour ; sans index il parcourait toutes les cartes de tous les utilisateurs
    # (type d'alerte « Query Targeting » vue sur SAWALI). Aucune nouvelle collection.
    await db.cartes.create_index([("statut", 1), ("date_envoi", 1)])
    # Liens « identifiant du QR d'un opérateur → code marchand », une ligne par utilisateur (lot 38)
    await db.qr_operateurs.create_index([("operateur", 1), ("identifiant", 1), ("user_id", 1)], unique=True)
    # Rappels de paiements récurrents et de médicaments (lot 36)
    await db.rappels_paiements.create_index("id", unique=True)
    await db.rappels_paiements.create_index("user_id")
    await db.rappels_medicaments.create_index("id", unique=True)
    await db.rappels_medicaments.create_index("user_id")
    await db.prises_medicaments.create_index([("user_id", 1), ("rappel_id", 1), ("jour", 1), ("heure", 1)], unique=True)
    # Notifications push (lot 41) : un appareil = une adresse ; une alerte envoyée = une ligne par utilisateur, clé et jour
    await db.push_abonnements.create_index("endpoint", unique=True)
    await db.push_abonnements.create_index("user_id")
    await db.push_envoyes.create_index([("user_id", 1), ("cle", 1), ("jour", 1)], unique=True)
    # Recherches de pharmacies de garde : un compteur par utilisateur et par jour (lot 43)
    await db.garde_recherches.create_index([("user_id", 1), ("jour", 1)], unique=True)
    # Journal des sessions (lot 45) : par compte, et effacement automatique après 180 jours
    await db.journal_connexions.create_index([("user_id", 1), ("ouverte_le", -1)])
    await db.journal_connexions.create_index("ouverte_le", expireAfterSeconds=180 * 24 * 3600)
    await db.users.create_index([("derniere_connexion", -1)])
    # Lieux des marchands (lot 49) : un lieu par opérateur et code ; recherche des proches par rectangle de coordonnées
    await db.marchands_lieux.create_index([("operateur", 1), ("code", 1)], unique=True)
    await db.marchands_lieux.create_index([("lat", 1), ("lon", 1)])
    # Comptes marchands (lot 58) : un compte par utilisateur ; recherche par code marchand
    await db.comptes_marchands.create_index("id", unique=True)
    await db.comptes_marchands.create_index("user_id", unique=True)
    await db.comptes_marchands.create_index([("codes.operateur", 1), ("codes.code", 1)])
    await db.paiements.create_index([("compte_marchand_id", 1), ("statut", 1)], sparse=True)
    # Lot 96 : import du journal de l'opérateur — retrouver une transaction par son Transfer ID
    await db.paiements.create_index([("user_id", 1), ("reference_operateur", 1)], sparse=True)
    # Profils saisis à l'accueil de l'app Android : un profil par téléphone (lot 13)
    await db.profils_android.create_index("telephone", unique=True)
    # Échecs de connexion (anti force brute)
    await db.echecs_connexion.create_index([("cle", 1), ("date", 1)])
