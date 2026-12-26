"""Évaluation relayée : requête signée sans l'identifiant du téléphone, quota rendu après un échec."""
import json

import httpx
from fastapi.testclient import TestClient

from depot import DepotMemoire
from serveur import creer_application


def test_questions_et_quota(monkeypatch):
    monkeypatch.setenv("LILUVINE_WA_HMAC", "cle-de-test")
    monkeypatch.setenv("EVAL_QUESTIONS_PAR_MOIS", "1")
    recus, codes = [], [500, 200]

    def sawali(r):
        recus.append((r.url.path, json.loads(r.content)))
        return httpx.Response(codes.pop(0) if codes else 200, json={"questions": [{"question": "Q ?", "attendu": "R"}]})

    c = TestClient(creer_application(DepotMemoire(), httpx.MockTransport(sawali)))
    demande = {"appareil": "a" * 32, "matiere": "SVT", "textes": "La cellule est l'unité de base de tous les êtres vivants."}
    assert c.post("/api/eval/questions", json=demande).status_code == 502          # échec : non compté
    assert c.post("/api/eval/questions", json=demande).json()["reste"] == 0
    assert c.post("/api/eval/questions", json=demande).status_code == 429
    chemin, corps = recus[-1]
    assert chemin == "/api/polleni-plateformes/eval/questions" and "appareil" not in corps and corps["nombre"] == 5
