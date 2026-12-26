"""Le suivi n'existe qu'avec l'accord du parent, et chacun peut l'arrêter."""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent.parent))

from fastapi.testclient import TestClient

from depot import DepotMemoire
from serveur import creer_application

POINT = {"quand": 1, "donnees": "A" * 40}


def test_accord_obligatoire_puis_arret():
    c = TestClient(creer_application(DepotMemoire()))
    s = c.post("/api/suivis").json()
    url, enfant = f"/api/suivis/{s['id']}", {"X-Jeton": s["jeton"]}
    # Sans accord du parent : rien n'est reçu
    assert c.post(url + "/positions", json={"points": [POINT]}, headers=enfant).status_code == 403
    assert c.post(url + "/accepter", json={"invitation": "x" * 20, "nom": "BADINI Awa", "accord": True}).status_code == 404
    assert c.post(url + "/accepter", json={"invitation": s["invitation"], "nom": "BADINI Awa", "accord": False}).status_code == 422
    parent = {"X-Jeton": c.post(url + "/accepter", json={"invitation": s["invitation"], "nom": "BADINI Awa", "accord": True}).json()["jeton"]}
    # Le lien ne sert qu'une fois
    assert c.post(url + "/accepter", json={"invitation": s["invitation"], "nom": "Autre", "accord": True}).status_code == 409
    assert c.post(url + "/positions", json={"points": [POINT]}, headers=enfant).status_code == 200
    assert c.get(url, headers=parent).json()["points"] == [POINT]
    assert "points" not in c.get(url, headers=enfant).json()
    assert c.get(url, headers={"X-Jeton": "faux"}).status_code == 404
    assert c.delete(url, headers=enfant).status_code == 200
    assert c.get(url, headers=parent).status_code == 404


def test_page_parent_et_sante(monkeypatch):
    monkeypatch.delenv("MONGO_URL", raising=False)
    c = TestClient(creer_application())
    assert "Accepter Le Suivi" in c.get("/suivre").text
    assert c.get("/api/sante").json() == {"ok": True, "base": False}
    assert c.post("/api/suivis").status_code == 503
