# Tests des messages ONVIF : fabrication et lecture, sur des réponses types de caméras (aucun accès réseau).
import base64
import hashlib

import onvif

REPONSE_DECOUVERTE = """<?xml version="1.0" encoding="UTF-8"?>
<SOAP-ENV:Envelope xmlns:SOAP-ENV="http://www.w3.org/2003/05/soap-envelope"
  xmlns:wsa="http://schemas.xmlsoap.org/ws/2004/08/addressing" xmlns:d="http://schemas.xmlsoap.org/ws/2005/04/discovery">
 <SOAP-ENV:Body><d:ProbeMatches><d:ProbeMatch>
  <wsa:EndpointReference><wsa:Address>urn:uuid:1419d68a-1dd2-11b2-a105-000000000001</wsa:Address></wsa:EndpointReference>
  <d:Types>dn:NetworkVideoTransmitter</d:Types>
  <d:Scopes>onvif://www.onvif.org/type/video_encoder onvif://www.onvif.org/hardware/DS-2CD2043G0-I onvif://www.onvif.org/name/HIKVISION%20DS-2CD2043G0-I</d:Scopes>
  <d:XAddrs>http://[fe80::1]/onvif/device_service http://192.168.1.64/onvif/device_service</d:XAddrs>
 </d:ProbeMatch></d:ProbeMatches></SOAP-ENV:Body></SOAP-ENV:Envelope>"""

REPONSE_PROFILS = """<env:Envelope xmlns:env="http://www.w3.org/2003/05/soap-envelope" xmlns:trt="http://www.onvif.org/ver10/media/wsdl" xmlns:tt="http://www.onvif.org/ver10/schema">
 <env:Body><trt:GetProfilesResponse>
  <trt:Profiles token="Profile_1" fixed="true"><tt:Name>mainStream</tt:Name>
   <tt:VideoEncoderConfiguration token="v1"><tt:Name>enc1</tt:Name><tt:Encoding>H264</tt:Encoding>
    <tt:Resolution><tt:Width>2560</tt:Width><tt:Height>1440</tt:Height></tt:Resolution></tt:VideoEncoderConfiguration></trt:Profiles>
  <trt:Profiles token="Profile_2" fixed="true"><tt:Name>subStream</tt:Name>
   <tt:VideoEncoderConfiguration token="v2"><tt:Encoding>H264</tt:Encoding>
    <tt:Resolution><tt:Width>640</tt:Width><tt:Height>360</tt:Height></tt:Resolution></tt:VideoEncoderConfiguration></trt:Profiles>
 </trt:GetProfilesResponse></env:Body></env:Envelope>"""

REPONSE_FLUX = """<env:Envelope xmlns:env="http://www.w3.org/2003/05/soap-envelope" xmlns:trt="http://www.onvif.org/ver10/media/wsdl" xmlns:tt="http://www.onvif.org/ver10/schema">
 <env:Body><trt:GetStreamUriResponse><trt:MediaUri><tt:Uri>rtsp://192.168.1.64:554/Streaming/Channels/101?transportmode=unicast&amp;profile=Profile_1</tt:Uri>
 <tt:InvalidAfterConnect>false</tt:InvalidAfterConnect></trt:MediaUri></trt:GetStreamUriResponse></env:Body></env:Envelope>"""

REPONSE_REFUS = """<env:Envelope xmlns:env="http://www.w3.org/2003/05/soap-envelope" xmlns:ter="http://www.onvif.org/ver10/error">
 <env:Body><env:Fault><env:Code><env:Value>env:Sender</env:Value><env:Subcode><env:Value>ter:NotAuthorized</env:Value></env:Subcode></env:Code>
 <env:Reason><env:Text xml:lang="en">Sender not Authorized</env:Text></env:Reason></env:Fault></env:Body></env:Envelope>"""

REPONSE_CAPACITES = """<env:Envelope xmlns:env="http://www.w3.org/2003/05/soap-envelope" xmlns:tds="http://www.onvif.org/ver10/device/wsdl" xmlns:tt="http://www.onvif.org/ver10/schema">
 <env:Body><tds:GetCapabilitiesResponse><tds:Capabilities><tt:Media><tt:XAddr>http://10.0.0.2:8899/onvif/Media</tt:XAddr></tt:Media>
 </tds:Capabilities></tds:GetCapabilitiesResponse></env:Body></env:Envelope>"""


def test_message_de_decouverte_unique_et_bien_forme():
    a, b = onvif.message_decouverte(), onvif.message_decouverte()
    assert "NetworkVideoTransmitter" in a and "Probe" in a
    assert a != b                                   # identifiant de message différent à chaque envoi
    onvif.ET.fromstring(a)                          # XML valide


def test_lire_la_reponse_de_decouverte():
    cameras = onvif.lire_reponse_decouverte(REPONSE_DECOUVERTE)
    assert cameras == [{"adresse": "http://192.168.1.64/onvif/device_service", "hote": "192.168.1.64", "port": 80,
                        "nom": "HIKVISION DS-2CD2043G0-I", "materiel": "DS-2CD2043G0-I"}]
    assert onvif.lire_reponse_decouverte("pas du xml") == []
    assert onvif.lire_reponse_decouverte("<a/>") == []


def test_empreinte_du_mot_de_passe_onvif():
    # Valeurs fixes : l'empreinte doit être base64( SHA-1( nonce + date + mot de passe ) ), jamais le mot de passe en clair
    nonce, date = b"0123456789abcdef", "2026-12-10T08:00:00.000Z"
    entete = onvif.entete_securite("admin", "secret&<", nonce, date)
    attendue = base64.b64encode(hashlib.sha1(nonce + date.encode() + "secret&<".encode()).digest()).decode()
    assert attendue in entete and "secret" not in entete
    assert base64.b64encode(nonce).decode() in entete and date in entete
    assert onvif.entete_securite("", "x") == ""
    # Un identifiant avec des caractères XML ne casse pas le message
    onvif.ET.fromstring(onvif.enveloppe("<tds:GetDeviceInformation/>", "a<b&c", "x"))


def test_lire_les_profils_et_le_flux():
    profils = onvif.lire_profils(REPONSE_PROFILS)
    assert profils == [
        {"jeton": "Profile_1", "nom": "mainStream", "largeur": 2560, "hauteur": 1440, "codec": "H264"},
        {"jeton": "Profile_2", "nom": "subStream", "largeur": 640, "hauteur": 360, "codec": "H264"},
    ]
    assert onvif.lire_adresse_flux(REPONSE_FLUX) == "rtsp://192.168.1.64:554/Streaming/Channels/101?transportmode=unicast&profile=Profile_1"


def test_lire_un_refus_et_les_capacites():
    assert onvif.lire_erreur(REPONSE_REFUS) == "Sender not Authorized"
    assert onvif.lire_erreur(REPONSE_PROFILS) == ""
    assert onvif.lire_adresse_media(REPONSE_CAPACITES) == "http://10.0.0.2:8899/onvif/Media"
    # L'adresse interne annoncée par la caméra est remplacée par l'hôte qui répond vraiment
    assert onvif._meme_hote("http://10.0.0.2:8899/onvif/Media", "192.168.1.64", 80) == "http://192.168.1.64:80/onvif/Media"
