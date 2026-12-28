import base64

from fastapi.testclient import TestClient

from depot import DepotMemoire
from serveur import creer_application


def _compte(c, numero):
    return {"X-Jeton": c.post("/api/comptes", json={"identifiant": numero, "preuve": "a" * 64, "accord_parent": True}).json()["jeton"]}


def test_tele_reliee_une_fois_pour_toutes():
    depot = DepotMemoire()
    c = TestClient(creer_application(depot))
    moi, autre = _compte(c, "70000051"), _compte(c, "70000052")
    tv = c.post("/api/tv").json()
    cote_tele = {"X-Jeton": tv["jeton"]}
    assert len(tv["code"]) == 6 and c.get("/tv").status_code == 200
    assert c.get("/api/tv/mienne", headers=moi).json()["id"] == ""
    assert c.post("/api/tv/appairer", json={"code": tv["code"]}).status_code == 401                 # compte exigé
    assert c.post("/api/tv/appairer", headers=moi, json={"code": tv["code"]}).json() == {"id": tv["id"], "code": tv["code"]}
    assert c.get("/api/tv/mienne", headers=moi).json()["code"] == tv["code"]                        # gardée dans le compte
    vue = {"titre": "Planning", "cartes": [{"titre": "Lundi", "lignes": ["8h Maths"]}]}
    assert c.put(f"/api/tv/{tv['id']}/vue", headers=autre, json=vue).status_code == 404             # pas reliée à ce compte
    assert c.put(f"/api/tv/{tv['id']}/vue", headers=moi, json={"image": "aGVsbG8="}).status_code == 422
    assert c.put(f"/api/tv/{tv['id']}/vue", headers=moi, json=vue).json()["allumee"] is False       # la télé n'a pas encore regardé
    r = c.get(f"/api/tv/{tv['id']}", headers=cote_tele).json()
    assert r["appaire"] and r["code"] == tv["code"] and r["vue"]["cartes"][0]["titre"] == "Lundi"
    assert c.get(f"/api/tv/{tv['id']}?v={r['version']}", headers=cote_tele).json()["vue"] is None
    assert c.put(f"/api/tv/{tv['id']}/vue", headers=moi, json=vue).json()["allumee"] is True
    assert c.get(f"/api/tv/{tv['id']}", headers=moi).status_code == 404                             # secret propre à la télé

    # Redémarrage du serveur : la télé garde son code et reste reliée
    c2 = TestClient(creer_application(depot))
    r = c2.get(f"/api/tv/{tv['id']}", headers=cote_tele).json()
    assert r["code"] == tv["code"] and r["appaire"]
    assert c2.put(f"/api/tv/{tv['id']}/vue", headers=moi, json=vue).status_code == 200

    # Un code alloué ne l'est jamais à nouveau, même après « oublier »
    assert c2.delete(f"/api/tv/{tv['id']}", headers=moi).status_code == 200
    assert c2.put(f"/api/tv/{tv['id']}/vue", headers=moi, json=vue).status_code == 404
    assert c2.post("/api/tv").json()["code"] != tv["code"]
    assert c2.get(f"/api/tv/{tv['id']}", headers=cote_tele).json()["code"] == tv["code"]
