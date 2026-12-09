"""Numéros d'enregistrement des pièces : un compteur par compte, atomique, par préfixe et par année. Aucun accès réseau."""


def reserver(client, h, **kw):
    corps = {"prefixe": "FCT", "annee": 2026, "nombre": 1, **kw}
    return client.post("/api/pieces/numeros", headers=h, json=corps)


def test_connexion_obligatoire(client):
    assert client.post("/api/pieces/numeros", json={"prefixe": "FCT", "annee": 2026, "nombre": 1}).status_code == 401


def test_numeros_qui_se_suivent_quel_que_soit_le_telephone(client, utilisateur):
    _, h, _ = utilisateur
    assert reserver(client, h).json() == {"numeros": ["FCT-2026-000001"]}
    assert reserver(client, h, nombre=3).json()["numeros"] == ["FCT-2026-000002", "FCT-2026-000003", "FCT-2026-000004"]


def test_un_compteur_par_prefixe_et_par_annee(client, utilisateur):
    _, h, _ = utilisateur
    reserver(client, h)
    assert reserver(client, h, prefixe="RCU").json()["numeros"] == ["RCU-2026-000001"]
    assert reserver(client, h, annee=2027).json()["numeros"] == ["FCT-2027-000001"]


def test_le_plancher_evite_les_numeros_deja_utilises(client, utilisateur):
    _, h, _ = utilisateur
    assert reserver(client, h, plancher=7).json()["numeros"] == ["FCT-2026-000008"]
    assert reserver(client, h, plancher=3).json()["numeros"] == ["FCT-2026-000009"]      # un plancher plus bas ne fait jamais reculer le compteur


def test_compteurs_separes_entre_comptes(client, utilisateur):
    _, h1, _ = utilisateur
    reserver(client, h1, nombre=2)
    r = client.post("/api/auth/inscription", json={"nom": "Autre", "prenom": "Moussa", "telephone": "70 55 55 56", "email": "autre56@test.bf", "mot_de_passe": "motdepasse-123"})
    client.cookies.clear()
    h2 = {"Authorization": f"Bearer {r.json()['access_token']}"}
    assert reserver(client, h2).json()["numeros"] == ["FCT-2026-000001"]


def test_bornes(client, utilisateur):
    _, h, _ = utilisateur
    assert reserver(client, h, prefixe="XXX").status_code == 422
    assert reserver(client, h, nombre=-1).status_code == 422
    assert reserver(client, h, nombre=201).status_code == 422


def test_nombre_zero_releve_le_plancher_sans_consommer_de_numero(client, utilisateur):
    _, h, _ = utilisateur
    assert reserver(client, h, nombre=0, plancher=5).json() == {"numeros": []}
    assert reserver(client, h).json()["numeros"] == ["FCT-2026-000006"]
