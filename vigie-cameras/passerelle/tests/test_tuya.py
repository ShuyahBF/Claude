# Tests du module Tuya / Smart Life : la signature est vérifiée avec les EXEMPLES OFFICIELS de la documentation Tuya
# (« Sign Requests »), et la demande de flux avec un faux service Tuya (aucun accès réseau).
import json

import httpx
import pytest

import tuya

# --- Valeurs de l'exemple officiel de Tuya ---
IDENTIFIANT = "1KAD46OrT9HafiKdsXeg"
SECRET = "4OHBOnWOqaEC1mWXOpVL3yV50s0qGSRC"
T = "1588925778000"
NONCE = "5138cc3a9033d69856923fd07b491173"
ENTETES = {"area_id": "29a33e8796834b1efa6", "call_id": "8afdb70ab2ed11eb85290242ac130003"}


def test_signature_de_la_demande_de_jeton_exemple_officiel():
    assert tuya.signer(IDENTIFIANT, SECRET, T, "GET", "/v1.0/token?grant_type=1", nonce=NONCE, entetes_signes=ENTETES) == \
        "9E48A3E93B302EEECC803C7241985D0A34EB944F40FB573C7B5C2A82158AF13E"


def test_signature_d_une_demande_ordinaire_exemple_officiel():
    # Les paramètres sont volontairement donnés dans le désordre : ils doivent être triés avant la signature
    assert tuya.signer(IDENTIFIANT, SECRET, T, "GET", "/v2.0/apps/schema/users?page_size=50&page_no=1",
                       jeton="3f4eda2bdec17232f67c0b188af3eec1", nonce=NONCE, entetes_signes=ENTETES) == \
        "AE4481C692AA80B25F3A7E12C3A5FD9BBF6251539DD78E565A1A72A508A88784"


def faux_service(appels, flux="rtsps://exemple.invalid:443/v1/abc?signInfo=xyz", refus=None):
    """Faux service Tuya : contrôle la signature de chaque demande comme le ferait le vrai, et note les appels reçus."""
    def repondre(demande: httpx.Request) -> httpx.Response:
        chemin = demande.url.raw_path.decode()
        jeton = demande.headers.get("access_token", "")
        attendu = tuya.signer("monid", "monsecret", demande.headers["t"], demande.method, chemin, demande.content, jeton)
        assert demande.headers["sign"] == attendu and demande.headers["sign_method"] == "HMAC-SHA256"
        appels.append((demande.method, chemin, demande.content.decode()))
        if chemin.startswith("/v1.0/token"):
            return httpx.Response(200, json={"success": True, "result": {"access_token": "jeton1", "expire_time": 7200, "uid": "uid9"}})
        if refus:
            return httpx.Response(200, json={"success": False, "code": refus, "msg": "texte anglais brut"})
        return httpx.Response(200, json={"success": True, "result": {"url": flux}})
    return httpx.MockTransport(repondre)


FICHE = {"protocole": "tuya", "hote": "openapi.tuyaeu.com", "chemin": "bf1234567890abcdef", "utilisateur": "monid", "mot_de_passe": "monsecret"}


def test_demande_de_flux_jeton_puis_adresse():
    appels = []
    assert tuya.adresse_flux(FICHE, faux_service(appels)).startswith("rtsps://exemple.invalid")
    assert appels[0][:2] == ("GET", "/v1.0/token?grant_type=1")
    # Chemin de la documentation officielle (avec l'utilisateur du projet), flux RTSP demandé en premier
    assert appels[1] == ("POST", "/v1.0/users/uid9/devices/bf1234567890abcdef/stream/actions/allocate", json.dumps({"type": "rtsp"}, separators=(",", ":")))


def test_refus_traduit_sans_message_brut_ni_secret():
    with pytest.raises(tuya.ErreurTuya) as e:
        tuya.adresse_flux(FICHE, faux_service([], refus=28841105))
    assert "IoT Video Live Stream" in str(e.value) and "28841105" in str(e.value)
    assert "anglais" not in str(e.value) and "monsecret" not in str(e.value)


def test_centre_de_donnees_hors_liste_refuse():
    # La passerelle n'appelle JAMAIS une adresse qui n'est pas un centre de données officiel de Tuya
    with pytest.raises(tuya.ErreurTuya):
        tuya.adresse_flux({**FICHE, "hote": "192.168.1.1"})
    with pytest.raises(tuya.ErreurTuya):
        tuya.adresse_flux({**FICHE, "chemin": "../../etc"}, faux_service([]))
