"""Où les suivis sont gardés : MongoDB Atlas en production, la mémoire pour les tests.
(Équivalent WinDev : un fichier « Suivi » avec sa clé unique « _id ».)"""
from datetime import datetime, timezone


class DepotMemoire:
    """Utilisé par les tests : un simple dictionnaire."""

    def __init__(self):
        self.fiches = {}

    async def preparer(self):
        pass

    async def creer(self, fiche):
        self.fiches[fiche["_id"]] = fiche

    async def lire(self, id_):
        f = self.fiches.get(id_)
        return None if f is None or f["expire"] < datetime.now(timezone.utc) else dict(f)

    async def accepter(self, id_, champs):
        """Vrai seulement pour la PREMIÈRE acceptation."""
        f = self.fiches.get(id_)
        if f is None or f.get("parent"):
            return False
        f.update(champs)
        return True

    async def ouvrir(self, id_, jeton_empreinte):
        """Vrai une seule fois, pour un suivi accepté qui n'a pas encore de jeton de parent."""
        f = self.fiches.get(id_)
        if f is None or not f.get("parent") or f.get("parent_empreinte"):
            return False
        f["parent_empreinte"] = jeton_empreinte
        return True

    async def noter(self, id_, champs):
        self.fiches[id_].update(champs)

    async def compter_invitation(self, id_, maxi):
        """Rang de la nouvelle invitation, ou 0 si le maximum est atteint."""
        f = self.fiches[id_]
        if f.get("invitations", 0) >= maxi:
            return 0
        f["invitations"] = f.get("invitations", 0) + 1
        return f["invitations"]

    async def ajouter(self, id_, points, maxi, expire):
        f = self.fiches[id_]
        f["points"] = (f["points"] + points)[-maxi:]
        f["expire"] = expire

    async def supprimer(self, id_):
        self.fiches.pop(id_, None)

    presse = None                                            # dernier passage des actualités
    compteurs = None

    async def compter(self, nom, maxi, expire):
        """Rang de la nouvelle utilisation, ou 0 si le maximum est atteint."""
        if self.compteurs is None:
            self.compteurs = {}
        if self.compteurs.get(nom, 0) >= maxi:
            return 0
        self.compteurs[nom] = self.compteurs.get(nom, 0) + 1
        return self.compteurs[nom]

    async def rendre(self, nom):
        self.compteurs[nom] -= 1

    async def lire_presse(self):
        return self.presse

    async def ecrire_presse(self, donnees):
        self.presse = donnees


class DepotMongo:
    """Collection « suivis » : MongoDB efface tout seul les fiches expirées (index TTL)."""

    def __init__(self, adresse, base="polleni"):
        from motor.motor_asyncio import AsyncIOMotorClient
        bd = AsyncIOMotorClient(adresse, tz_aware=True)[base]
        self.table = bd["suivis"]
        self.presse = bd["presse"]                           # une seule fiche : le dernier passage des actualités
        self.compteurs = bd["compteurs"]                     # quotas (lecture des pages)

    async def preparer(self):
        await self.table.create_index("expire", expireAfterSeconds=0)
        await self.compteurs.create_index("expire", expireAfterSeconds=0)

    async def creer(self, fiche):
        await self.table.insert_one(fiche)

    async def lire(self, id_):
        return await self.table.find_one({"_id": id_, "expire": {"$gt": datetime.now(timezone.utc)}})

    async def accepter(self, id_, champs):
        r = await self.table.update_one({"_id": id_, "parent": None}, {"$set": champs})
        return r.modified_count == 1

    async def ouvrir(self, id_, jeton_empreinte):
        r = await self.table.update_one({"_id": id_, "parent": {"$ne": None}, "parent_empreinte": {"$exists": False}},
                                        {"$set": {"parent_empreinte": jeton_empreinte}})
        return r.modified_count == 1

    async def noter(self, id_, champs):
        await self.table.update_one({"_id": id_}, {"$set": champs})

    async def compter_invitation(self, id_, maxi):
        from pymongo import ReturnDocument
        f = await self.table.find_one_and_update({"_id": id_, "invitations": {"$not": {"$gte": maxi}}},
                                                 {"$inc": {"invitations": 1}}, return_document=ReturnDocument.AFTER)
        return f["invitations"] if f else 0

    async def ajouter(self, id_, points, maxi, expire):
        await self.table.update_one({"_id": id_}, {"$push": {"points": {"$each": points, "$slice": -maxi}}, "$set": {"expire": expire}})

    async def supprimer(self, id_):
        await self.table.delete_one({"_id": id_})

    async def lire_presse(self):
        return await self.presse.find_one({"_id": "dernier"}, {"_id": 0})

    async def ecrire_presse(self, donnees):
        await self.presse.replace_one({"_id": "dernier"}, donnees, upsert=True)

    async def compter(self, nom, maxi, expire):
        from pymongo import ReturnDocument
        from pymongo.errors import DuplicateKeyError
        try:
            f = await self.compteurs.find_one_and_update({"_id": nom, "n": {"$lt": maxi}}, {"$inc": {"n": 1}, "$set": {"expire": expire}},
                                                         upsert=True, return_document=ReturnDocument.AFTER)
        except DuplicateKeyError:                            # la fiche existe et le maximum est atteint
            return 0
        return f["n"]

    async def rendre(self, nom):
        await self.compteurs.update_one({"_id": nom}, {"$inc": {"n": -1}})
