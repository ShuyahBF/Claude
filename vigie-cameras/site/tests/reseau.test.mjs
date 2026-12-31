// Test de la logique de la recherche sur le réseau (src/lib/reseau.js) : fusion ONVIF + sondage, tri, fiche pré-remplie.
import assert from "node:assert/strict";
import { bilanRecherche, comparerAdresses, ficheDepuisAppareil, fusionner, libelleAppareil, ligneManuelle, selectionnable, trierAppareils, diagnosticPorts } from "../src/lib/reseau.js";
import REFERENCE from "../src/lib/demoReference.js";

// Le réseau de l'essai : une caméra ONVIF aussi vue par le sondage, une caméra Xiaomi sans ONVIF, un téléphone, la box
const appareils = [
  { ip: "192.168.1.254", mac: "C4-48-FA-B5-33-B8", mac_aleatoire: false, fabricant: "Taicang T&W Electronics", marque: "", nom: "", ports: [80], type: "Routeur / box", camera: "non" },
  { ip: "192.168.1.74", mac: "AA-91-98-13-FC-0F", mac_aleatoire: true, fabricant: "", marque: "", nom: "", ports: [], type: "Téléphone / tablette (adresse MAC privée)", camera: "non" },
  { ip: "192.168.1.65", mac: "78-11-DC-18-96-F5", mac_aleatoire: false, fabricant: "XIAOMI Electronics,CO.,LTD", marque: "Xiaomi", nom: "", ports: [], type: "Appareil Xiaomi (caméra possible)", camera: "possible" },
  { ip: "192.168.1.9", mac: "BC-AD-28-01-02-03", mac_aleatoire: false, fabricant: "Hangzhou Hikvision Digital Technology Co.,Ltd.", marque: "Hikvision", nom: "", ports: [80, 554], type: "Caméra Hikvision (flux RTSP ouvert)", camera: "oui" },
];
const onvif = [{ hote: "192.168.1.9", port: 8000, nom: "HIKVISION DS-2CD2043", materiel: "DS-2CD2043" }, { hote: "192.168.1.30", port: 80, nom: "", materiel: "IPC-HFW" }];

// Fusion : une ligne par adresse ; la caméra vue des deux côtés garde sa MAC ET son nom ONVIF
const lignes = fusionner(onvif, appareils);
assert.equal(lignes.length, 5);
const hik = lignes.find((l) => l.hote === "192.168.1.9");
assert.ok(hik.onvif && hik.port === 8000 && hik.mac === "BC-AD-28-01-02-03" && hik.type === "Caméra ONVIF" && hik.marque === "Hikvision");
const seuleOnvif = lignes.find((l) => l.hote === "192.168.1.30");
assert.ok(seuleOnvif.onvif && seuleOnvif.mac === "" && libelleAppareil(seuleOnvif) === "IPC-HFW");
assert.deepEqual(fusionner([], []), []);

// Seules les caméras (ONVIF, probables, possibles, ajoutées à la main) se cochent : jamais la box ni un téléphone
assert.deepEqual(lignes.filter(selectionnable).map((l) => l.hote).sort(), ["192.168.1.30", "192.168.1.65", "192.168.1.9"]);
assert.ok(selectionnable(ligneManuelle("camera.local", "8000")) && ligneManuelle("camera.local", "8000").port === 8000 && ligneManuelle("x").port === 80);

// Ordre d'origine : ONVIF, puis caméras possibles, puis le reste ; adresses comparées NUMÉRIQUEMENT (.9 avant .30)
assert.deepEqual(trierAppareils(lignes).map((l) => l.hote), ["192.168.1.9", "192.168.1.30", "192.168.1.65", "192.168.1.74", "192.168.1.254"]);
assert.deepEqual(trierAppareils(lignes, { colonne: "adresse", sens: "desc" }).map((l) => l.hote)[0], "192.168.1.254");
assert.ok(comparerAdresses("192.168.1.9", "192.168.1.64") < 0 && comparerAdresses("192.168.1.9", "camera.local") < 0);
// Tri par adresse MAC : la ligne sans MAC reste en dernier dans les deux sens
for (const sens of ["asc", "desc"]) assert.equal(trierAppareils(lignes, { colonne: "mac", sens }).at(-1).hote, "192.168.1.30");
assert.equal(trierAppareils(lignes, { colonne: "mac", sens: "asc" })[0].mac, "78-11-DC-18-96-F5");
// Tri par appareil : sans accents ni majuscules, vides en dernier
const parAppareil = trierAppareils(lignes, { colonne: "appareil", sens: "asc" }).map(libelleAppareil);
assert.deepEqual(parAppareil, ["HIKVISION DS-2CD2043", "IPC-HFW", "Taicang T&W Electronics", "Xiaomi", ""]);

// Phrase de résultat
assert.equal(bilanRecherche(lignes), "5 appareil(s) trouvé(s) : 2 caméra(s) ONVIF, 1 possible(s).");
assert.match(bilanRecherche([]), /Aucun appareil/);
assert.match(bilanRecherche(fusionner([], [appareils[0]])), /aucune caméra reconnue/);

// Fiche pré-remplie d'une caméra sans ONVIF : adresse, fabricant ; port et chemin proposés quand Vigie connaît le fabricant
const xiaomi = ficheDepuisAppareil(lignes.find((l) => l.hote === "192.168.1.65"), REFERENCE.fabricants);
assert.ok(xiaomi.hote === "192.168.1.65" && xiaomi.nom === "Caméra Xiaomi" && xiaomi.fabricant === "Xiaomi" && xiaomi.protocole === "rtsp" && xiaomi.chemin === "");
const dahua = ficheDepuisAppareil({ hote: "192.168.1.20", marque: "Dahua", ports: [8554] }, REFERENCE.fabricants);
assert.ok(dahua.fabricant === "Dahua" && dahua.chemin.startsWith("/cam/realmonitor") && dahua.port === 8554);
// « TP-Link » : deux fabricants connus commencent ainsi (Tapo, VIGI) → on ne choisit pas à la place de l'utilisateur
assert.equal(ficheDepuisAppareil({ hote: "192.168.1.21", marque: "TP-Link", ports: [] }, REFERENCE.fabricants).fabricant, "TP-Link");
assert.equal(ficheDepuisAppareil({ hote: "192.168.1.22", marque: "", ports: [] }, REFERENCE.fabricants).nom, "Caméra 192.168.1.22");
// Ports affichés sous l'adresse, et ce qu'ils disent du flux local
const ligne = (ports, plus = {}) => ({ hote: "192.0.2.10", ports, onvif: false, manuelle: false, type: "", ...plus });
assert.deepEqual(diagnosticPorts(ligne([554, 80])), { ports: "Ports : 80, 554", texte: "Flux local probable", ton: "oui" });
assert.equal(diagnosticPorts(ligne([34567])).ton, "oui");
assert.equal(diagnosticPorts(ligne([8899])).texte, "Flux local possible");
assert.equal(diagnosticPorts(ligne([80])).texte, "Flux local incertain");
assert.deepEqual(diagnosticPorts(ligne([])), { ports: "Aucun port de caméra ouvert", texte: "Pas de flux local détecté", ton: "non" });
assert.equal(diagnosticPorts(ligne([], { onvif: true })).texte, "Flux local : oui (ONVIF)");
assert.equal(diagnosticPorts(ligne([80], { type: "Routeur / box" })), null);
assert.equal(diagnosticPorts(ligne([], { manuelle: true })), null);

console.log("reseau : OK");
