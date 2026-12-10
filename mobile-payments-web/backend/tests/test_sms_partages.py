"""Partage de SMS de paiement par WhatsApp (Liluvine) : solde biffé, table SMSPartagés auto-numérotée, texte ou image, statuts. Aucun accès réseau."""
import asyncio
import json
from datetime import datetime, timezone

import httpx
import pytest

import support_sawali
from config import get_settings
from db import db
from routes import sms_partages
from sms_partage import biffer_solde, message_texte

IMG = "data:image/png;base64,iVBORw0KGgo="


class Recues(list):
    def __init__(self):
        super().__init__()
        self.statut = 200


@pytest.fixture
def sawali():
    """Faux serveur SAWALI : garde les requêtes reçues ; la clé HMAC est posée le temps du test."""
    recues = Recues()
    r = get_settings(); ancienne = r.liluvine_wa_hmac
    r.liluvine_wa_hmac = "cle-de-test"
    support_sawali._transport = httpx.MockTransport(lambda q: (recues.append(q), httpx.Response(recues.statut, json={"ok": True}))[1])
    yield recues
    r.liluvine_wa_hmac = ancienne
    support_sawali._transport = None


@pytest.fixture
def sans_envoi(monkeypatch):
    """L'envoi en arrière-plan est remplacé par un relevé : on teste la route seule."""
    lances = []
    monkeypatch.setattr(sms_partages, "lancer", lambda partage, images: lances.append((partage, images)))
    return lances


@pytest.fixture(autouse=True)
def vider():
    asyncio.run(db.sms_partages.delete_many({})); yield; asyncio.run(db.sms_partages.delete_many({}))


def corps(**plus):
    base = {"telephone": "70 11 22 33", "accord": True, "elements": [{"adresse": "OrangeMoney", "quand": 1763576520000, "texte": "Paiement de 15 000 FCFA reussi. Votre solde est de 432 603 FCFA. Id: OM1"}]}
    base.update(plus); return base


# --- Solde biffé (fonction pure) ---
@pytest.mark.parametrize("brut,attendu", [
    ("Votre solde est de 432 603 FCFA. Id: OM1", "Votre solde est de ••••. Id: OM1"),
    ("Nouveau solde: 5030 FCFA", "Nouveau solde: ••••"),
    ("solde 12,500.00 F CFA merci", "solde •••• merci"),
    ("Paiement de 15 000 FCFA reussi", "Paiement de 15 000 FCFA reussi"),          # le montant du paiement n'est PAS touché
    ("Ancien solde 1000 FCFA, nouveau solde 500 FCFA", "Ancien solde ••••, nouveau solde ••••"),
])
def test_solde_biffe_et_montant_du_paiement_gardé(brut, attendu):
    assert biffer_solde(brut) == attendu
    assert biffer_solde(attendu) == attendu                                          # répétable sans effet


def test_message_texte_regroupe_les_sms():
    t = message_texte("SMP-2026-000001", "+22670000000", datetime(2026, 12, 9, 8, 0, tzinfo=timezone.utc),
                      [{"adresse": "OrangeMoney", "quand": 1763576520000, "texte": "Paiement ••••"}])
    assert "SMP-2026-000001" in t and "+22670000000" in t and "1) OrangeMoney · 19/11/2025" in t and "masqués" in t


# --- Route ---
def test_connexion_requise(client):
    assert client.post("/api/sms-partages", json=corps()).status_code == 401
    assert client.get("/api/sms-partages").status_code == 401


def test_non_configure_503(client, utilisateur, monkeypatch):
    _, h, _ = utilisateur
    monkeypatch.setattr(get_settings(), "liluvine_wa_hmac", "")
    assert client.post("/api/sms-partages", headers=h, json=corps()).status_code == 503


def test_accord_et_numero_obligatoires(client, utilisateur, sawali, sans_envoi):
    _, h, _ = utilisateur
    assert client.post("/api/sms-partages", headers=h, json=corps(accord=False)).status_code == 422
    assert client.post("/api/sms-partages", headers=h, json=corps(telephone="12")).status_code in (422,)
    assert sans_envoi == []


def test_partage_numerote_solde_biffe_cote_serveur(client, utilisateur, sawali, sans_envoi):
    fiche, h, _ = utilisateur
    r = client.post("/api/sms-partages", headers=h, json=corps())
    assert r.status_code == 201, r.text
    p = r.json()
    assert p["numero"].startswith("SMP-") and p["numero"].endswith("-000001") and p["statut"] == "en_cours"
    assert p["numero_destinataire"] == "22670112233"                                  # 8 chiffres locaux → indicatif 226
    assert p["numero_origine"][-8:] == fiche["telephone"].replace("+", "")[-8:]       # le compte qui partage
    assert "432" not in p["sms"][0]["texte"] and "••••" in p["sms"][0]["texte"] and "15 000" in p["sms"][0]["texte"]   # solde biffé même si le site l'avait laissé
    assert client.post("/api/sms-partages", headers=h, json=corps()).json()["numero"].endswith("-000002")                # numérotation automatique
    assert len(sans_envoi) == 2


def test_historique_prive_et_trie(client, utilisateur, sawali, sans_envoi):
    _, h, _ = utilisateur
    client.post("/api/sms-partages", headers=h, json=corps()); client.post("/api/sms-partages", headers=h, json=corps())
    lst = client.get("/api/sms-partages", headers=h).json()["partages"]
    assert [x["numero"][-1] for x in lst] == ["2", "1"]                              # plus récent d'abord
    from conftest import _entetes  # noqa: F401
    r2 = client.post("/api/auth/inscription", json={"nom": "Autre", "prenom": "Moussa", "telephone": "71 99 88 77", "email": "partage99@test.bf", "mot_de_passe": "motdepasse-123"})
    h2 = {"Authorization": f"Bearer {r2.json()['access_token']}"}
    client.cookies.clear()
    assert client.get("/api/sms-partages", headers=h2).json()["partages"] == []     # chacun ne voit que les siens


def test_plafond_par_jour_et_images_controlees(client, utilisateur, sawali, sans_envoi, monkeypatch):
    _, h, _ = utilisateur
    monkeypatch.setattr(sms_partages, "PARTAGES_PAR_JOUR", 2)
    assert client.post("/api/sms-partages", headers=h, json=corps(elements=[{"adresse": "OM", "quand": 1, "texte": "x", "image": "data:text/html;base64,AAA"}])).status_code == 422
    assert [client.post("/api/sms-partages", headers=h, json=corps()).status_code for _ in range(3)] == [201, 201, 429]


def test_administrateur_sans_plafond_et_refus_en_francais(client, utilisateur, sawali, sans_envoi, monkeypatch):
    """Web 184 : 20 partages par jour pour un utilisateur, aucun plafond pour l'administrateur ; 422 en français."""
    _, h, _ = utilisateur
    monkeypatch.setattr(sms_partages, "PARTAGES_PAR_JOUR", 1)
    assert sms_partages.sans_plafond({"role": "admin"}) and not sms_partages.sans_plafond({"role": "utilisateur"})
    # 18 SMS dans UNE demande : refus clair, en français (plus « List should have at most 8 items… »)
    trop = corps(elements=[{"adresse": "OrangeMoney", "quand": 1 + i, "texte": f"SMS {i}"} for i in range(18)])
    r = client.post("/api/sms-partages", headers=h, json=trop)
    assert r.status_code == 422
    msg = r.json()["detail"][0]["msg"]
    assert msg == "8 éléments au maximum, 18 reçus" and "should" not in msg
    assert "SMS choisis" in r.json()["detail"][0]["loc"]
# --- Envoi (arrière-plan) ---
def _partage(images_indices=()):
    sms = [{"adresse": "OrangeMoney", "quand": 1763576520000, "texte": "Paiement ••••", "en_image": 0 in images_indices},
           {"adresse": "Moov", "quand": 1763576600000, "texte": "Recu ••••", "en_image": 1 in images_indices}]
    p = {"id": "pid-1", "user_id": "u", "numero": "SMP-2026-000007", "cree_le": datetime(2026, 12, 9, 8, 0, tzinfo=timezone.utc).isoformat(),
         "numero_destinataire": "22611223344", "numero_origine": "22670000000", "sms": sms, "statut": "en_cours", "erreur": None, "envoye_le": None}
    asyncio.run(db.sms_partages.insert_one(p.copy())); return p


def test_envoi_texte_un_seul_message_regroupe(sawali):
    p = _partage()
    asyncio.run(sms_partages.expedier(p, {}))
    assert len(sawali) == 1
    corps_envoye = json.loads(sawali[0].content)
    assert corps_envoye["to"] == "22611223344" and "SMP-2026-000007" in corps_envoye["message"] and "media" not in corps_envoye
    assert asyncio.run(db.sms_partages.find_one({"id": "pid-1"}))["statut"] == "envoye"


def test_envoi_image_un_message_par_sms_image(sawali):
    p = _partage(images_indices=(1,))
    asyncio.run(sms_partages.expedier(p, {1: IMG}))
    envois = [json.loads(q.content) for q in sawali]
    assert len(envois) == 2                                                          # le SMS 1 en texte, le SMS 2 en image
    assert envois[1]["media"]["type"] == "image" and envois[1]["media"]["contenu_base64"] == "iVBORw0KGgo=" and envois[1]["id"].endswith("img1")


def test_destinataire_desinscrit_echec_lisible(sawali):
    sawali.statut = 409
    p = _partage()
    asyncio.run(sms_partages.expedier(p, {}))
    d = asyncio.run(db.sms_partages.find_one({"id": "pid-1"}))
    assert d["statut"] == "echec" and "plus recevoir" in d["erreur"]


# --- Intitulé de la source (Profil) ---
def test_intitule_par_defaut_puis_personnalise_puis_retour(client, utilisateur, sawali, sans_envoi):
    fiche, h, _ = utilisateur
    d = client.get("/api/sms-partages/intitule", headers=h).json()
    assert d["personnalise"] is False and d["intitule"] == d["par_defaut"] and d["par_defaut"][-8:] == fiche["telephone"].replace("+", "")[-8:]
    assert client.post("/api/sms-partages", headers=h, json=corps()).json()["intitule_origine"] == d["par_defaut"]      # par défaut : le numéro du compte
    r = client.put("/api/sms-partages/intitule", headers=h, json={"intitule": "  Boutique \n Awa  "}).json()
    assert r["intitule"] == "Boutique Awa" and r["personnalise"] is True                                               # une seule ligne, espaces nettoyés
    p = client.post("/api/sms-partages", headers=h, json=corps()).json()
    assert p["intitule_origine"] == "Boutique Awa" and p["numero_origine"][-8:] == d["par_defaut"][-8:]                # le numéro reste enregistré à côté
    assert client.put("/api/sms-partages/intitule", headers=h, json={"intitule": ""}).json()["personnalise"] is False   # vide = retour au numéro
    assert client.post("/api/sms-partages", headers=h, json=corps()).json()["intitule_origine"] == d["par_defaut"]


def test_intitule_dans_le_message_whatsapp(sawali):
    p = _partage(); p["intitule_origine"] = "Boutique Awa"
    asyncio.run(sms_partages.expedier(p, {}))
    envoye = json.loads(sawali[0].content)
    assert "Partagée par Boutique Awa" in envoye["message"] and envoye["source"] == "auRor — Boutique Awa"


def test_intitule_trop_long_refuse(client, utilisateur):
    _, h, _ = utilisateur
    assert client.put("/api/sms-partages/intitule", headers=h, json={"intitule": "x" * 41}).status_code == 422


# --- Retours de SAWALI : le destinataire a-t-il reçu / lu ? ---
def _retour(client, corps_json, cle="cle-de-test", ts=None, signature=None):
    """Envoie un retour de SAWALI signé comme le fait Liluvine (X-Timestamp, X-Signature = HMAC de « <horodatage>.<corps brut> »)."""
    import signal_connexion
    import time as _t
    brut = json.dumps(corps_json)
    ts = ts or str(int(_t.time()))
    sig = signature or signal_connexion.signer(cle, ts, brut)
    return client.post("/api/webhooks/liluvine-retour", content=brut, headers={"X-Timestamp": ts, "X-Signature": sig, "Content-Type": "application/json"})


def _envoye(images=()):
    """Un partage déjà envoyé (statut « envoye ») : SMS 0 en texte ; SMS 1 en image si demandé."""
    p = _partage(images)
    asyncio.run(db.sms_partages.update_one({"id": "pid-1"}, {"$set": {"statut": "envoye"}}))
    return p


def _lire():
    return sms_partages.vue(asyncio.run(db.sms_partages.find_one({"id": "pid-1"}, {"_id": 0})))


def test_retour_signature_obligatoire(client, sawali):
    _envoye()
    assert _retour(client, {"type": "statut"}, signature="0" * 64).status_code == 401           # fausse signature
    assert _retour(client, {"type": "statut"}, ts="1000").status_code == 401                    # horodatage périmé
    assert client.post("/api/webhooks/liluvine-retour", json={"type": "statut"}).status_code == 401


def test_retour_sans_cle_503(client, monkeypatch):
    monkeypatch.setattr(get_settings(), "liluvine_wa_hmac", "")
    assert _retour(client, {"type": "statut"}).status_code == 503


def test_retour_etats_et_recul_interdit(client, sawali):
    ident = "11111111-2222-3333-4444-555555555555"
    p = _partage(); asyncio.run(db.sms_partages.update_one({"id": "pid-1"}, {"$set": {"id": ident, "statut": "envoye"}}))
    def etat():
        return sms_partages.vue(asyncio.run(db.sms_partages.find_one({"id": ident}, {"_id": 0})))["reception"]
    assert _retour(client, {"type": "statut", "id": f"smspart-{ident}-txt", "statut": "delivered"}).status_code == 200
    assert etat()["etat"] == "remis" and etat()["attendus"] == 1
    _retour(client, {"type": "statut", "id": f"smspart-{ident}-txt", "statut": "read"})
    assert etat()["etat"] == "lu" and etat()["lus"] == 1
    _retour(client, {"type": "statut", "id": f"smspart-{ident}-txt", "statut": "delivered"})      # un « remis » tardif ne fait pas reculer
    assert etat()["etat"] == "lu"
    asyncio.run(db.sms_partages.delete_many({"id": ident}))


def test_retour_partage_avec_image_attend_tous_les_messages(client, sawali):
    ident = "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee"
    _partage((1,)); asyncio.run(db.sms_partages.update_one({"id": "pid-1"}, {"$set": {"id": ident, "statut": "envoye"}}))
    def etat():
        return sms_partages.vue(asyncio.run(db.sms_partages.find_one({"id": ident}, {"_id": 0})))["reception"]
    _retour(client, {"type": "statut", "id": f"smspart-{ident}-txt", "statut": "read"})
    assert etat()["attendus"] == 2 and etat()["etat"] == "envoye"                                 # l'image n'a pas encore de nouvelle
    _retour(client, {"type": "statut", "id": f"smspart-{ident}-img1", "statut": "delivered"})
    assert etat()["etat"] == "remis" and etat()["lus"] == 1                                       # tout remis, un seul lu
    _retour(client, {"type": "statut", "id": f"smspart-{ident}-img1", "statut": "failed", "erreur": "numéro sans WhatsApp"})
    assert etat()["etat"] == "remis"                                                              # un échec ne recule pas un message déjà remis
    asyncio.run(db.sms_partages.delete_many({"id": ident}))


def test_retour_echec_et_cause(client, sawali):
    ident = "99999999-8888-7777-6666-555555555555"
    _partage(); asyncio.run(db.sms_partages.update_one({"id": "pid-1"}, {"$set": {"id": ident, "statut": "envoye"}}))
    _retour(client, {"type": "statut", "id": f"smspart-{ident}-txt", "statut": "failed", "erreur": "numéro sans WhatsApp"})
    r = sms_partages.vue(asyncio.run(db.sms_partages.find_one({"id": ident}, {"_id": 0})))["reception"]
    assert r["etat"] == "echec" and "WhatsApp" in r["cause"]
    asyncio.run(db.sms_partages.delete_many({"id": ident}))


def test_retour_autres_types_et_message_inconnu(client, sawali):
    assert _retour(client, {"type": "statut", "id": "autre-chose", "statut": "read"}).json() == {"ok": True}      # message qui n'est pas un partage : ignoré
    assert _retour(client, {"type": "reponse", "texte": "merci"}).json() == {"ok": True}
    stats = _retour(client, {"type": "stats_du_jour"}).json()
    assert {i["cle"] for i in stats["indicateurs"]} >= {"comptes", "partages_jour"} and stats["version"]


# --- Web 185 : réessayer un partage en échec, au même ou à un autre destinataire ---
def _echoue(client, h, sans_envoi, **plus):
    """Crée un partage par la route puis le marque « échec » comme l'aurait fait l'envoi en arrière-plan."""
    p = client.post("/api/sms-partages", headers=h, json=corps(**plus)).json()
    asyncio.run(db.sms_partages.update_one({"id": p["id"]}, {"$set": {"statut": "echec", "erreur": "Liluvine a refusé ce destinataire"}}))
    return p


def test_reessayer_avec_un_autre_destinataire(client, utilisateur, sawali, sans_envoi):
    _, h, _ = utilisateur
    p = _echoue(client, h, sans_envoi)
    assert client.get("/api/sms-partages", headers=h).json()["partages"][0]["reessayable"] is True
    r = client.post(f"/api/sms-partages/{p['id']}/reessayer", headers=h, json={"telephone": "76 55 44 33", "accord": True})
    assert r.status_code == 200, r.text
    v = r.json()
    assert v["numero"] == p["numero"] and v["numero_destinataire"] == "22676554433" and v["statut"] == "en_cours"    # même numéro SMP
    assert v["essais"][0]["destinataire"] == "22670112233" and "refusé" in v["essais"][0]["erreur"]                    # ancien essai noté
    partage, images = sans_envoi[-1]
    assert partage["essai"] == 1 and images == {}
    assert sms_partages.ident_message(partage, "txt") == f"smspart-{p['id']}-r1-txt"     # nouvel identifiant : pas pris pour un doublon
    # Un partage en cours (pas en échec) ne se renvoie pas
    assert client.post(f"/api/sms-partages/{p['id']}/reessayer", headers=h, json={"telephone": "76 55 44 33", "accord": True}).status_code == 409


def test_reessayer_controles(client, utilisateur, sawali, sans_envoi):
    _, h, _ = utilisateur
    p = _echoue(client, h, sans_envoi, elements=[{"adresse": "OM", "quand": 1, "texte": "Paiement", "image": IMG}])
    url = f"/api/sms-partages/{p['id']}/reessayer"
    assert client.post(url, headers=h, json={"telephone": "76 55 44 33", "accord": False}).status_code == 422          # accord obligatoire
    assert client.post(url, headers=h, json={"telephone": "12", "accord": True}).status_code == 422                    # numéro invalide
    # Images demandées (version 187 : seulement avec garder_images) mais absentes → refus
    assert client.post(url, headers=h, json={"telephone": "76 55 44 33", "accord": True, "garder_images": True}).status_code == 422
    r = client.post(url, headers=h, json={"telephone": "76 55 44 33", "accord": True, "garder_images": True, "images": {"0": IMG}})
    assert r.status_code == 200 and sans_envoi[-1][1] == {0: IMG}
    assert client.post("/api/sms-partages/inconnu/reessayer", headers=h, json={"telephone": "76 55 44 33", "accord": True}).status_code == 404


def test_reessais_limites(client, utilisateur, sawali, sans_envoi):
    _, h, _ = utilisateur
    p = _echoue(client, h, sans_envoi)
    asyncio.run(db.sms_partages.update_one({"id": p["id"]}, {"$set": {"essais": [{"destinataire": "x"}] * sms_partages.ESSAIS_MAX}}))
    assert client.post(f"/api/sms-partages/{p['id']}/reessayer", headers=h, json={"telephone": "76 55 44 33", "accord": True}).status_code == 409


def test_retour_d_un_ancien_essai_ignore(client, sawali):
    ident = "12345678-1234-1234-1234-123456789012"
    _partage(); asyncio.run(db.sms_partages.update_one({"id": "pid-1"}, {"$set": {"id": ident, "statut": "envoye", "essai": 1}}))
    def etat():
        return sms_partages.vue(asyncio.run(db.sms_partages.find_one({"id": ident}, {"_id": 0})))["reception"]
    _retour(client, {"type": "statut", "id": f"smspart-{ident}-txt", "statut": "failed", "erreur": "ancien destinataire"})
    assert etat()["etat"] == "envoye"                                                        # nouvelle de l'essai 0 : ignorée
    _retour(client, {"type": "statut", "id": f"smspart-{ident}-r1-txt", "statut": "delivered"})
    assert etat()["etat"] == "remis"                                                         # essai en cours : pris en compte
    asyncio.run(db.sms_partages.delete_many({"id": ident}))


def test_refus_422_de_liluvine_relaye_en_francais(sawali):
    sawali.statut = 422
    from routes import cartes
    import support_sawali as _s
    _s._transport = httpx.MockTransport(lambda q: httpx.Response(422, json={"detail": "Impossible d'envoyer au numéro WhatsApp de Liluvine lui-même (Liluvine Standard · +22625658165) : choisis un autre destinataire."}))
    try:
        asyncio.run(cartes.poster_a_liluvine({"id": "x", "to": "22625658165", "message": "m"}))
        assert False, "une erreur était attendue"
    except sms_partages.HTTPException as exc:
        assert exc.status_code == 422 and "Liluvine lui-même" in exc.detail


# --- Version 186 : refus de WhatsApp (Meta) traduits en français, avec le conseil à suivre ---
def test_motifs_meta_en_francais():
    f = sms_partages.motif_en_francais
    assert "écrire d'abord" in f("This message was not delivered to maintain healthy ecosystem engagement.")
    assert "24 h" in f("(#131047) Re-engagement message")
    assert "pas WhatsApp" in f("Message undeliverable")
    assert f("Destinataire injoignable") == "Destinataire injoignable"         # inconnu ou déjà en français : inchangé
    assert f(None) is None


def test_cause_traduite_dans_l_historique(client, sawali):
    ident = "abababab-1234-1234-1234-123456789012"
    _partage(); asyncio.run(db.sms_partages.update_one({"id": "pid-1"}, {"$set": {"id": ident, "statut": "envoye"}}))
    _retour(client, {"type": "statut", "id": f"smspart-{ident}-txt", "statut": "failed",
                     "erreur": "This message was not delivered to maintain healthy ecosystem engagement."})
    v = sms_partages.vue(asyncio.run(db.sms_partages.find_one({"id": ident}, {"_id": 0})))
    assert v["reception"]["etat"] == "echec" and v["reception"]["cause"].startswith("Bloqué par WhatsApp")
    asyncio.run(db.sms_partages.delete_many({"id": ident}))


def test_refus_502_de_whatsapp_relaye_et_traduit(sawali):
    from routes import cartes
    import support_sawali as _s
    _s._transport = httpx.MockTransport(lambda q: httpx.Response(502, json={"detail": "Échec envoi WhatsApp : (#131047) Re-engagement message"}))
    try:
        asyncio.run(cartes.poster_a_liluvine({"id": "x", "to": "22670000000", "message": "m"}))
        assert False, "une erreur était attendue"
    except sms_partages.HTTPException as exc:
        assert exc.status_code == 502 and "24 h" in exc.detail


# --- Version 187 : texte par défaut ; texte découpé en messages de 850 caractères au plus ---
def test_reessayer_en_texte_par_defaut(client, utilisateur, sawali, sans_envoi):
    _, h, _ = utilisateur
    p = _echoue(client, h, sans_envoi, elements=[{"adresse": "OM", "quand": 1, "texte": "Paiement", "image": IMG}])
    r = client.post(f"/api/sms-partages/{p['id']}/reessayer", headers=h, json={"telephone": "76 55 44 33", "accord": True})
    assert r.status_code == 200, r.text
    partage, images = sans_envoi[-1]
    assert images == {} and partage["sms"][0]["en_image"] is False                       # parti en texte, sans image demandée
    assert asyncio.run(db.sms_partages.find_one({"id": p["id"]}))["sms"][0]["en_image"] is False
    # garder_images=True : l'image est exigée et renvoyée
    asyncio.run(db.sms_partages.update_one({"id": p["id"]}, {"$set": {"statut": "echec", "sms.0.en_image": True}}))
    assert client.post(f"/api/sms-partages/{p['id']}/reessayer", headers=h, json={"telephone": "76 55 44 33", "accord": True, "garder_images": True}).status_code == 422
    r = client.post(f"/api/sms-partages/{p['id']}/reessayer", headers=h, json={"telephone": "76 55 44 33", "accord": True, "garder_images": True, "images": {"0": IMG}})
    assert r.status_code == 200 and sans_envoi[-1][1] == {0: IMG}


def test_texte_long_decoupe_en_plusieurs_messages(sawali):
    p = _partage()
    long = "Paiement de 15 000 FCFA reussi chez le marchand " + "x" * 1200      # version 188 : limite portée à 4 000 caractères
    p["sms"] = [{"adresse": f"OM{i}", "quand": 1763576520000 + i, "texte": long, "en_image": False} for i in range(8)]
    asyncio.run(db.sms_partages.update_one({"id": "pid-1"}, {"$set": {"sms": p["sms"]}}))
    asyncio.run(sms_partages.expedier(p, {}))
    envois = [json.loads(q.content) for q in sawali]
    assert len(envois) > 1 and all(len(e["message"]) <= sms_partages.TEXTE_MESSAGE_MAX for e in envois)
    assert envois[0]["id"].endswith("-txt") and envois[1]["id"].endswith("-txt2")
    assert f"(1/{len(envois)})" in envois[0]["message"]
    tout = "\n".join(e["message"] for e in envois)
    assert all(f"{i}) OM{i - 1}" in tout for i in range(1, 9))                            # numérotation continue, aucun SMS perdu
    d = asyncio.run(db.sms_partages.find_one({"id": "pid-1"}, {"_id": 0}))
    assert d["nb_textes"] == len(envois) and sms_partages.reception(d)["attendus"] == len(envois)


def test_retour_d_un_message_texte_suivant(client, sawali):
    ident = "cdcdcdcd-1234-1234-1234-123456789012"
    _partage(); asyncio.run(db.sms_partages.update_one({"id": "pid-1"}, {"$set": {"id": ident, "statut": "envoye", "nb_textes": 2}}))
    def etat():
        return sms_partages.vue(asyncio.run(db.sms_partages.find_one({"id": ident}, {"_id": 0})))["reception"]
    _retour(client, {"type": "statut", "id": f"smspart-{ident}-txt", "statut": "delivered"})
    assert etat()["etat"] == "envoye" and etat()["attendus"] == 2                       # le 2e message n'a pas encore de nouvelle
    _retour(client, {"type": "statut", "id": f"smspart-{ident}-txt2", "statut": "delivered"})
    assert etat()["etat"] == "remis"
    asyncio.run(db.sms_partages.delete_many({"id": ident}))


# --- Version 188 : preuve infalsifiable (code de vérification + page publique) ---
def test_code_de_verification_tire_par_le_serveur_et_verifiable_sans_compte(client, utilisateur, sawali, sans_envoi):
    """Sans code fourni par le site, le serveur en tire un ; la vérification publique rend le SMS tel que partagé (solde masqué)."""
    _, h, _ = utilisateur
    p = client.post("/api/sms-partages", headers=h, json=corps()).json()
    code = p["sms"][0]["verif"]
    assert sms_partages.RE_VERIF.match(code)
    r = client.get(f"/api/preuves/{code[:4]}-{code[4:8]}-{code[8:].lower()}")      # tirets et minuscules acceptés
    assert r.status_code == 200, r.text
    v = r.json()
    assert v["authentique"] is True and v["partage"] == p["numero"] and "••••" in v["sms"]["texte"] and "432" not in v["sms"]["texte"]
    assert "numero_destinataire" not in json.dumps(v) and "user_id" not in json.dumps(v)   # rien de privé


def test_code_fourni_par_le_site_garde_et_doublon_refuse(client, utilisateur, sawali, sans_envoi):
    _, h, _ = utilisateur
    el = {**corps()["elements"][0], "verif": "ABCDEFGHJKMN"}
    assert client.post("/api/sms-partages", headers=h, json=corps(elements=[el])).json()["sms"][0]["verif"] == "ABCDEFGHJKMN"
    assert client.post("/api/sms-partages", headers=h, json=corps(elements=[el])).status_code == 409            # déjà utilisé
    assert client.post("/api/sms-partages", headers=h, json=corps(elements=[el, el])).status_code == 422        # deux fois dans la demande
    mauvais = {**el, "verif": "ABCDEFGHJKM0"}                                                                     # « 0 » hors alphabet
    assert client.post("/api/sms-partages", headers=h, json=corps(elements=[mauvais])).status_code == 422


def test_preuve_inconnue_404(client):
    assert client.get("/api/preuves/ZZZZZZZZZZZZ").status_code == 404
    assert client.get("/api/preuves/n-importe-quoi").status_code == 404


def test_lien_de_verification_dans_le_message_texte(sawali):
    p = _partage()
    p["sms"][0]["verif"] = "ABCDEFGHJKMN"
    asyncio.run(sms_partages.expedier(p, {}))
    assert "/v/ABCDEFGHJKMN" in json.loads(sawali[0].content)["message"]
