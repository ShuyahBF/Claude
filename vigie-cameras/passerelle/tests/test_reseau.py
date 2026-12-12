# Tests du sondage du réseau : lecture des tables du système, fabricants, type estimé (aucun accès réseau).
import reseau

ARP_WINDOWS = """
Interface : 192.168.1.69 --- 0x5
  Adresse Internet      Adresse physique      Type
  192.168.1.64          6e-72-20-ac-78-0b     dynamique
  192.168.1.65          78-11-dc-18-96-f5     dynamique
  192.168.1.254         c4-48-fa-b5-33-b8     dynamique
  192.168.1.255         ff-ff-ff-ff-ff-ff     statique
  224.0.0.22            01-00-5e-00-00-16     statique
"""

ARP_LINUX = """IP address       HW type     Flags       HW address            Mask     Device
192.168.1.65     0x1         0x2         78:11:dc:18:96:f5     *        wlan0
192.168.1.90     0x1         0x0         00:00:00:00:00:00     *        wlan0
"""

LISTE_WIRESHARK = """# commentaire
78:11:DC         \tXIAOMIElectr\tXIAOMI Electronics,CO.,LTD
18:CC:18         \tIntel       \tIntel Corporate
5C:87:D8:60/28   \tJianyiTechno\tShanghai Jianyi Technology Co., Ltd
BCAD28\tHangzhou Hikvision Digital Technology Co.,Ltd.
"""


def test_adresses_mac():
    assert reseau.normaliser_mac("a:1b:2c:3d:4e:5f") == "0A-1B-2C-3D-4E-5F"
    assert reseau.normaliser_mac("pas une mac") == "" and reseau.normaliser_mac("aa-bb-cc") == ""
    # Aléatoire = 2e chiffre 2, 6, A ou E (téléphones) ; fixe sinon
    assert reseau.mac_aleatoire("6E-72-20-AC-78-0B") and reseau.mac_aleatoire("aa:91:98:13:fc:0f")
    assert not reseau.mac_aleatoire("78-11-DC-18-96-F5")
    # Diffusion, multidiffusion et adresse nulle ne sont pas des appareils
    assert not reseau.mac_d_appareil("ff-ff-ff-ff-ff-ff") and not reseau.mac_d_appareil("01-00-5e-00-00-16")
    assert not reseau.mac_d_appareil("00:00:00:00:00:00") and reseau.mac_d_appareil("c4-48-fa-b5-33-b8")


def test_lecture_des_tables_arp_de_chaque_systeme():
    assert reseau.lire_table_arp(ARP_WINDOWS) == {
        "192.168.1.64": "6E-72-20-AC-78-0B", "192.168.1.65": "78-11-DC-18-96-F5", "192.168.1.254": "C4-48-FA-B5-33-B8"}
    # Linux : la ligne « incomplète » (adresse MAC à zéro) est écartée
    assert reseau.lire_table_arp(ARP_LINUX) == {"192.168.1.65": "78-11-DC-18-96-F5"}
    assert reseau.lire_table_arp("192.168.1.7 dev eth0 lladdr bc:ad:28:01:02:03 REACHABLE") == {"192.168.1.7": "BC-AD-28-01-02-03"}
    assert reseau.lire_table_arp("? (192.168.1.8) at 0:1c:b3:9:85:15 on en0 ifscope [ethernet]") == {"192.168.1.8": "00-1C-B3-09-85-15"}
    assert reseau.lire_table_arp("") == {}


def test_fabricants():
    table = reseau.lire_liste_fabricants(LISTE_WIRESHARK)
    # Les deux formats sont lus ; le préfixe long (/28) et le commentaire sont ignorés
    assert table == {"7811DC": "XIAOMI Electronics,CO.,LTD", "18CC18": "Intel Corporate", "BCAD28": "Hangzhou Hikvision Digital Technology Co.,Ltd."}
    assert reseau.fabricant_de("78-11-DC-18-96-F5", table) == "XIAOMI Electronics,CO.,LTD"
    assert reseau.fabricant_de("00-11-22-33-44-55", table) == ""
    # Une adresse aléatoire n'a jamais de fabricant, même si ses 3 premiers octets tombent sur un préfixe connu
    assert reseau.fabricant_de("6E-72-20-AC-78-0B", {"6E7220": "Faux"}) == ""
    assert reseau.marque_de("Hangzhou Hikvision Digital Technology Co.,Ltd.") == ("Hikvision", "oui")
    assert reseau.marque_de("XIAOMI Electronics,CO.,LTD") == ("Xiaomi", "possible")
    assert reseau.marque_de("Intel Corporate") == ("", "non")


def test_liste_reduite_livree_avec_la_passerelle():
    # Sans Internet, la passerelle reconnaît quand même les fabricants de caméras
    with open(reseau.LISTE_EMBARQUEE, encoding="utf-8") as f:
        table = reseau.lire_liste_fabricants(f.read())
    assert len(table) > 500
    assert "Xiaomi" in reseau.marque_de(reseau.fabricant_de("78-11-DC-18-96-F5", table))
    assert any("hikvision" in nom.lower() for nom in table.values()) and any("dahua" in nom.lower() for nom in table.values())


def test_routeur_selon_le_systeme():
    assert reseau.lire_routeur("          0.0.0.0          0.0.0.0    192.168.1.254     192.168.1.69     35") == "192.168.1.254"
    assert reseau.lire_routeur("default via 192.168.1.1 dev wlan0 proto dhcp") == "192.168.1.1"
    assert reseau.lire_routeur("Iface\tDestination\tGateway\tFlags\nwlan0\t00000000\tFE01A8C0\t0003\t0\t0\t600") == "192.168.1.254"
    assert reseau.lire_routeur("   gateway: 10.0.0.1\n  interface: en0") == "10.0.0.1"
    assert reseau.lire_routeur("rien") == ""


def test_adresses_a_sonder():
    adresses = reseau.adresses_du_reseau("192.168.1.69")
    assert len(adresses) == 253 and "192.168.1.69" not in adresses and adresses[0] == "192.168.1.1" and adresses[-1] == "192.168.1.254"


def test_type_estime():
    c = reseau.classer
    assert c("192.168.1.254", "C4-48-FA-B5-33-B8", "Taicang T&W Electronics", [80], routeur="192.168.1.254")["type"] == "Routeur / box"
    # Un flux RTSP ouvert suffit, même sans fabricant connu
    assert c("192.168.1.10", "00-11-22-33-44-55", "", [554]) == {"type": "Caméra IP (flux RTSP ouvert)", "camera": "oui", "marque": ""}
    assert c("192.168.1.11", "BC-AD-28-01-02-03", "Hangzhou Hikvision Digital Technology Co.,Ltd.", []) == {
        "type": "Caméra Hikvision probable", "camera": "oui", "marque": "Hikvision"}
    # Caméra Xiaomi : aucun port ouvert, reconnue par son fabricant, mais « possible » seulement (Xiaomi fait aussi autre chose)
    assert c("192.168.1.65", "78-11-DC-18-96-F5", "XIAOMI Electronics,CO.,LTD", []) == {
        "type": "Appareil Xiaomi (caméra possible)", "camera": "possible", "marque": "Xiaomi"}
    # Téléphone : adresse aléatoire, jamais proposé comme caméra
    assert c("192.168.1.74", "AA-91-98-13-FC-0F", "", [])["camera"] == "non"
    assert c("192.168.1.20", "00-11-22-33-44-55", "", [37777])["camera"] == "possible"
    assert c("192.168.1.21", "00-11-22-33-44-55", "Intel Corporate", [80])["type"] == "Équipement avec page web"
    assert c("192.168.1.22", "00-11-22-33-44-55", "", [])["type"] == "Appareil non identifié"


def test_assemblage_cameras_en_tete_puis_par_adresse():
    table = reseau.lire_table_arp(ARP_WINDOWS)
    fabricants = reseau.lire_liste_fabricants(LISTE_WIRESHARK)
    appareils = reseau.assembler(table, fabricants, {"192.168.1.254": [443, 80]}, {"192.168.1.69": "jSHUYAH"},
                                 routeur="192.168.1.254", ip_locale="192.168.1.69", mac_locale="18-CC-18-DF-88-E7")
    assert [a["ip"] for a in appareils] == ["192.168.1.65", "192.168.1.64", "192.168.1.69", "192.168.1.254"]
    xiaomi, telephone, pc, box = appareils
    assert xiaomi["camera"] == "possible" and xiaomi["fabricant"].startswith("XIAOMI") and xiaomi["mac_aleatoire"] is False
    assert telephone["mac_aleatoire"] is True and telephone["fabricant"] == ""
    assert pc["type"] == "Passerelle Vigie (ce PC)" and pc["nom"] == "jSHUYAH" and pc["fabricant"] == "Intel Corporate"
    assert box["type"] == "Routeur / box" and box["ports"] == [80, 443]
