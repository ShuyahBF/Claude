import asyncio
import base64

from fastapi.testclient import TestClient

from depot import DepotMemoire
from serveur import creer_application


def test_tele_code_appairage_envoi_et_arret():
    c = TestClient(creer_application(DepotMemoire()))
    compte = {"X-Jeton": c.post("/api/comptes", json={"identifiant": "70000051", "preuve": "a" * 64, "accord_parent": True}).json()["jeton"]}
    autre = {"X-Jeton": c.post("/api/comptes", json={"identifiant": "70000052", "preuve": "a" * 64, "accord_parent": True}).json()["jeton"]}
    tv = c.post("/api/tv").json()
    cote_tele = {"X-Jeton": tv["jeton"]}
    assert len(tv["code"]) == 6 and c.get("/tv").status_code == 200
    assert c.post("/api/tv/appairer", json={"code": tv["code"]}).status_code == 401              # compte exigé
    assert c.post("/api/tv/appairer", headers=compte, json={"code": tv["code"]}).json() == {"id": tv["id"]}
    assert c.post("/api/tv/appairer", headers=autre, json={"code": tv["code"]}).status_code == 404   # code à usage unique
    vue = {"titre": "Cours", "texte": "Bonjour", "surlignes": [[0, 3, 1]], "image": base64.b64encode(b"\xff\xd8abc").decode()}
    assert c.put(f"/api/tv/{tv['id']}/vue", headers=autre, json=vue).status_code == 404          # la télé d'un autre
    assert c.put(f"/api/tv/{tv['id']}/vue", headers=compte, json={**vue, "image": "aGVsbG8="}).status_code == 422
    assert c.put(f"/api/tv/{tv['id']}/vue", headers=compte, json=vue).json() == {"version": 1}
    r = c.get(f"/api/tv/{tv['id']}?v=0", headers=cote_tele).json()
    assert r["appaire"] and r["vue"]["texte"] == "Bonjour"
    assert c.get(f"/api/tv/{tv['id']}?v=1", headers=cote_tele).json()["vue"] is None             # rien de neuf
    assert c.get(f"/api/tv/{tv['id']}", headers=compte).status_code == 404                       # secret propre à la télé
    assert c.delete(f"/api/tv/{tv['id']}", headers=compte).status_code == 200
    assert c.get(f"/api/tv/{tv['id']}", headers=cote_tele).status_code == 404
