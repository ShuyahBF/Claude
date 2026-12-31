# =============================================================================
# Vigie — stockage local de la passerelle (SQLite)
# =============================================================================
# Pour un développeur WinDev : l'équivalent d'une petite base HFSQL Classic,
# dans UN fichier (donnees/vigie.db) posé à côté de la passerelle. Aucun
# serveur de base de données à installer : la passerelle tourne sur le PC du
# réseau des caméras, souvent sans Internet.
# Trois « fichiers de données » :
#   cameras     : les fiches des caméras (le mot de passe ne sort JAMAIS par l'API)
#   detections  : le journal des visages et des plaques repérés
#   reglages    : mot de passe d'accès (empreinte), durée de conservation…
# Toutes les requêtes sont paramétrées (« ? ») : aucune saisie n'est collée
# dans le texte SQL.
# =============================================================================
import os
import sqlite3
import threading
import unicodedata
from datetime import datetime, timedelta, timezone

# Colonnes d'une fiche de caméra qu'on a le droit d'écrire depuis le formulaire
CHAMPS_CAMERA = [
    "nom", "emplacement", "protocole", "fabricant", "hote", "port", "chemin", "securise",
    "utilisateur", "mot_de_passe", "url", "detecter_visages", "detecter_plaques", "surveillance", "cadence",
    "pilotage", "pilotage_port",
]

# Colonnes triables du journal des détections (règle 19 : tri côté serveur, avant la pagination).
# Clé = nom reçu de l'écran ; valeur = (colonne SQL, comparaison de texte ?)
TRIS_DETECTIONS = {
    "date": ("date", False),
    "camera": ("camera_nom", True),
    "type": ("type", True),
    "texte": ("texte", True),
    "region": ("region", True),
    "confiance": ("confiance", False),
}


def maintenant() -> str:
    """Date et heure UTC au format ISO (2026-12-10T08:15:42+00:00) : se trie et se compare comme un texte."""
    return datetime.now(timezone.utc).isoformat(timespec="seconds")


def sans_accents(texte: str) -> str:
    """« Entrée Nord » → « entree nord » : sert à comparer et à chercher sans accents ni majuscules."""
    decompose = unicodedata.normalize("NFD", texte or "")
    return "".join(c for c in decompose if unicodedata.category(c) != "Mn").lower()


def _comparer_sans_accents(a: str, b: str) -> int:
    """Règle de comparaison donnée à SQLite pour trier les textes sans accents ni majuscules."""
    x, y = sans_accents(a), sans_accents(b)
    return (x > y) - (x < y)


class Stockage:
    """Accès à la base. Une seule connexion, protégée par un verrou : plusieurs fils (les lecteurs de caméras,
    le serveur web) écrivent dedans en même temps."""

    def __init__(self, dossier: str):
        os.makedirs(dossier, exist_ok=True)
        self.dossier = dossier
        self.dossier_vignettes = os.path.join(dossier, "vignettes")
        self.dossier_videos = os.path.join(dossier, "videos")
        os.makedirs(self.dossier_vignettes, exist_ok=True)
        os.makedirs(self.dossier_videos, exist_ok=True)
        self._verrou = threading.RLock()
        self._base = sqlite3.connect(os.path.join(dossier, "vigie.db"), check_same_thread=False)
        self._base.row_factory = sqlite3.Row                       # les lignes se lisent par nom de colonne
        self._base.create_collation("SANS_ACCENT", _comparer_sans_accents)
        self._base.create_function("sans_accents", 1, sans_accents, deterministic=True)
        self._creer_tables()

    def _creer_tables(self):
        with self._verrou, self._base:
            self._base.executescript("""
                CREATE TABLE IF NOT EXISTS cameras (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    nom TEXT NOT NULL,
                    emplacement TEXT DEFAULT '',
                    protocole TEXT NOT NULL,
                    fabricant TEXT DEFAULT '',
                    hote TEXT DEFAULT '',
                    port INTEGER,
                    chemin TEXT DEFAULT '',
                    securise INTEGER DEFAULT 0,
                    utilisateur TEXT DEFAULT '',
                    mot_de_passe TEXT DEFAULT '',
                    url TEXT DEFAULT '',
                    detecter_visages INTEGER DEFAULT 1,
                    detecter_plaques INTEGER DEFAULT 1,
                    surveillance INTEGER DEFAULT 0,
                    cadence REAL DEFAULT 2,
                    pilotage TEXT DEFAULT '',        -- '' (caméra fixe), 'onvif', 'hikvision', 'dahua', 'axis', 'foscam'
                    pilotage_port INTEGER,           -- vide = port habituel du type, ou cherché (ONVIF)
                    cree_le TEXT,
                    modifie_le TEXT
                );
                CREATE TABLE IF NOT EXISTS detections (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    camera_id INTEGER,
                    camera_nom TEXT,
                    type TEXT NOT NULL,              -- 'visage' ou 'plaque'
                    texte TEXT DEFAULT '',           -- plaque lue, ou « 2 visages »
                    region TEXT DEFAULT '',          -- pays estimé de la plaque
                    confiance REAL,
                    date TEXT NOT NULL,
                    vignette TEXT DEFAULT ''         -- nom du fichier image dans donnees/vignettes
                );
                CREATE INDEX IF NOT EXISTS detections_date ON detections(date);
                CREATE TABLE IF NOT EXISTS reglages (cle TEXT PRIMARY KEY, valeur TEXT);
                CREATE TABLE IF NOT EXISTS sessions (jeton TEXT PRIMARY KEY, expire TEXT NOT NULL);
            """)
            # Base créée par une version d'avant la 2.2 : on AJOUTE les colonnes de pilotage (aucune donnée n'est perdue)
            presentes = {ligne["name"] for ligne in self._base.execute("PRAGMA table_info(cameras)")}
            if "pilotage" not in presentes:
                self._base.execute("ALTER TABLE cameras ADD COLUMN pilotage TEXT DEFAULT ''")
            if "pilotage_port" not in presentes:
                self._base.execute("ALTER TABLE cameras ADD COLUMN pilotage_port INTEGER")

    def fermer(self):
        with self._verrou:
            self._base.close()

    # ------------------------------------------------------------------ réglages
    def lire_reglage(self, cle: str, defaut: str = "") -> str:
        with self._verrou:
            ligne = self._base.execute("SELECT valeur FROM reglages WHERE cle = ?", (cle,)).fetchone()
        return ligne["valeur"] if ligne else defaut

    def ecrire_reglage(self, cle: str, valeur: str):
        with self._verrou, self._base:
            self._base.execute("INSERT INTO reglages(cle, valeur) VALUES(?, ?) ON CONFLICT(cle) DO UPDATE SET valeur = excluded.valeur", (cle, valeur))

    # ------------------------------------------------------------------ sessions
    def ouvrir_session(self, jeton: str, heures: int = 12):
        expire = (datetime.now(timezone.utc) + timedelta(hours=heures)).isoformat(timespec="seconds")
        with self._verrou, self._base:
            self._base.execute("DELETE FROM sessions WHERE expire < ?", (maintenant(),))      # ménage des sessions finies
            self._base.execute("INSERT INTO sessions(jeton, expire) VALUES(?, ?)", (jeton, expire))

    def session_valide(self, jeton: str) -> bool:
        with self._verrou:
            ligne = self._base.execute("SELECT expire FROM sessions WHERE jeton = ?", (jeton,)).fetchone()
        return bool(ligne) and ligne["expire"] > maintenant()

    def fermer_session(self, jeton: str):
        with self._verrou, self._base:
            self._base.execute("DELETE FROM sessions WHERE jeton = ?", (jeton,))

    def fermer_toutes_les_sessions(self):
        """Après un changement de mot de passe : tous les appareils doivent se reconnecter."""
        with self._verrou, self._base:
            self._base.execute("DELETE FROM sessions")

    # ------------------------------------------------------------------ caméras
    def cameras(self) -> list:
        with self._verrou:
            lignes = self._base.execute("SELECT * FROM cameras ORDER BY nom COLLATE SANS_ACCENT").fetchall()
        return [dict(l) for l in lignes]

    def camera(self, identifiant: int):
        with self._verrou:
            ligne = self._base.execute("SELECT * FROM cameras WHERE id = ?", (identifiant,)).fetchone()
        return dict(ligne) if ligne else None

    def ajouter_camera(self, fiche: dict) -> int:
        valeurs = {c: fiche.get(c) for c in CHAMPS_CAMERA}
        colonnes = ", ".join(valeurs) + ", cree_le, modifie_le"
        marques = ", ".join("?" for _ in valeurs) + ", ?, ?"
        with self._verrou, self._base:
            curseur = self._base.execute(f"INSERT INTO cameras({colonnes}) VALUES({marques})", (*valeurs.values(), maintenant(), maintenant()))
            return curseur.lastrowid

    def modifier_camera(self, identifiant: int, fiche: dict):
        """Ne modifie que les champs présents dans `fiche` (un mot de passe absent est donc conservé)."""
        valeurs = {c: fiche[c] for c in CHAMPS_CAMERA if c in fiche}
        if not valeurs:
            return
        affectations = ", ".join(f"{c} = ?" for c in valeurs) + ", modifie_le = ?"
        with self._verrou, self._base:
            self._base.execute(f"UPDATE cameras SET {affectations} WHERE id = ?", (*valeurs.values(), maintenant(), identifiant))

    def supprimer_camera(self, identifiant: int):
        """Supprime la fiche. Les détections déjà enregistrées restent au journal (elles gardent le nom de la caméra)."""
        with self._verrou, self._base:
            self._base.execute("DELETE FROM cameras WHERE id = ?", (identifiant,))

    # ------------------------------------------------------------------ détections
    def ajouter_detection(self, camera_id: int, camera_nom: str, type_: str, texte: str, confiance: float, region: str = "") -> int:
        with self._verrou, self._base:
            curseur = self._base.execute(
                "INSERT INTO detections(camera_id, camera_nom, type, texte, region, confiance, date) VALUES(?, ?, ?, ?, ?, ?, ?)",
                (camera_id, camera_nom, type_, texte, region, confiance, maintenant()))
            return curseur.lastrowid

    def noter_vignette(self, identifiant: int, nom_fichier: str):
        with self._verrou, self._base:
            self._base.execute("UPDATE detections SET vignette = ? WHERE id = ?", (nom_fichier, identifiant))

    def detection(self, identifiant: int):
        with self._verrou:
            ligne = self._base.execute("SELECT * FROM detections WHERE id = ?", (identifiant,)).fetchone()
        return dict(ligne) if ligne else None

    def detections(self, type_: str = "", camera_id: int = None, recherche: str = "", tri: str = "date",
                   sens: str = "desc", page: int = 1, taille: int = 50) -> dict:
        """Journal filtré, TRIÉ CÔTÉ SERVEUR sur toutes les lignes filtrées, puis découpé en pages.
        Les valeurs vides restent toujours en dernier, quel que soit le sens du tri."""
        conditions, parametres = [], []
        if type_ in ("visage", "plaque"):
            conditions.append("type = ?")
            parametres.append(type_)
        if camera_id:
            conditions.append("camera_id = ?")
            parametres.append(camera_id)
        if recherche.strip():
            # Recherche sans accents ni majuscules dans la plaque lue et le nom de la caméra
            conditions.append("(sans_accents(texte) LIKE ? OR sans_accents(camera_nom) LIKE ?)")
            motif = f"%{sans_accents(recherche.strip())}%"
            parametres += [motif, motif]
        ou = f"WHERE {' AND '.join(conditions)}" if conditions else ""
        colonne, est_texte = TRIS_DETECTIONS.get(tri, TRIS_DETECTIONS["date"])
        ordre = "ASC" if sens == "asc" else "DESC"
        comparaison = " COLLATE SANS_ACCENT" if est_texte else ""
        # 1er critère : les vides à la fin ; 2e : la colonne demandée ; 3e : le plus récent d'abord (ordre stable)
        tri_sql = f"ORDER BY ({colonne} IS NULL OR {colonne} = '') ASC, {colonne}{comparaison} {ordre}, id DESC"
        taille = max(1, min(int(taille), 200))
        page = max(1, int(page))
        with self._verrou:
            total = self._base.execute(f"SELECT COUNT(*) AS n FROM detections {ou}", parametres).fetchone()["n"]
            lignes = self._base.execute(
                f"SELECT * FROM detections {ou} {tri_sql} LIMIT ? OFFSET ?", (*parametres, taille, (page - 1) * taille)).fetchall()
        return {"total": total, "page": page, "taille": taille, "lignes": [dict(l) for l in lignes]}

    def compter_detections(self, depuis: str = "") -> dict:
        """Nombre de visages et de plaques depuis une date (toutes si vide) : pour les compteurs de l'accueil."""
        with self._verrou:
            lignes = self._base.execute("SELECT type, COUNT(*) AS n FROM detections WHERE date >= ? GROUP BY type", (depuis,)).fetchall()
        compte = {"visage": 0, "plaque": 0}
        compte.update({l["type"]: l["n"] for l in lignes})
        return compte

    def _effacer_vignettes(self, noms: list):
        for nom in noms:
            if nom:
                try:
                    os.remove(os.path.join(self.dossier_vignettes, os.path.basename(nom)))
                except OSError:
                    pass                                           # déjà effacée : sans importance

    def supprimer_detection(self, identifiant: int) -> bool:
        with self._verrou, self._base:
            ligne = self._base.execute("SELECT vignette FROM detections WHERE id = ?", (identifiant,)).fetchone()
            if not ligne:
                return False
            self._base.execute("DELETE FROM detections WHERE id = ?", (identifiant,))
        self._effacer_vignettes([ligne["vignette"]])
        return True

    def purger_detections(self, avant: str = None) -> int:
        """Efface les détections antérieures à `avant` (toutes si None), images comprises. Rend le nombre effacé."""
        with self._verrou, self._base:
            if avant is None:
                lignes = self._base.execute("SELECT vignette FROM detections").fetchall()
                self._base.execute("DELETE FROM detections")
            else:
                lignes = self._base.execute("SELECT vignette FROM detections WHERE date < ?", (avant,)).fetchall()
                self._base.execute("DELETE FROM detections WHERE date < ?", (avant,))
        self._effacer_vignettes([l["vignette"] for l in lignes])
        return len(lignes)
