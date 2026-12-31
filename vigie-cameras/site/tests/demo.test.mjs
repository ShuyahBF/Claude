// Test du « mode découverte » (src/lib/demo.js) : la passerelle simulée répond comme la vraie, sans réseau.
import assert from "node:assert/strict";
import { appelDemo, listerDetections } from "../src/lib/demo.js";

// Session et listes
assert.deepEqual(await appelDemo("/etat"), { initialise: true });
const reference = await appelDemo("/reference");
assert.ok(reference.protocoles.some((p) => p.code === "telephone") && reference.fabricants.length >= 16);

// Caméras : fiche publique SANS mot de passe, ajout / modification / suppression en mémoire
const cameras = await appelDemo("/cameras");
assert.equal(cameras.length, 3);
assert.ok(cameras.every((c) => !("mot_de_passe" in c)) && cameras[0].adresse.includes("••••"));
const nouvelle = await appelDemo("/cameras", { methode: "POST", corps: { nom: "Garage", protocole: "mjpeg", hote: "192.168.1.80", port: 80, chemin: "/video" } });
assert.equal((await appelDemo("/cameras")).length, 4);
await appelDemo(`/cameras/${nouvelle.id}`, { methode: "PUT", corps: { ...nouvelle, nom: "Garage Nord", mot_de_passe: null } });
assert.equal((await appelDemo("/cameras")).find((c) => c.id === nouvelle.id).nom, "Garage Nord");
await assert.rejects(appelDemo("/cameras", { methode: "POST", corps: { nom: "Sans hote", protocole: "rtsp" } }), /Indiquez l'adresse/);
await appelDemo(`/cameras/${nouvelle.id}`, { methode: "DELETE" });
assert.equal((await appelDemo("/cameras")).length, 3);

// Téléphone : un code de liaison de démonstration, qui change au renouvellement
const tel = cameras.find((c) => c.protocole === "telephone");
const code = (await appelDemo(`/cameras/${tel.id}/liaison`)).code;
assert.notEqual((await appelDemo(`/cameras/${tel.id}/liaison/renouveler`, { methode: "POST" })).code, code);
await assert.rejects(appelDemo("/cameras/1/liaison"), /n'est pas un téléphone/);

// Recherche sur le réseau : TOUT est fictif et marqué comme tel, avec des adresses qui n'existent sur aucun réseau réel
// (192.0.2.x, plage de documentation) : un exemple ne peut plus être pris pour un appareil de l'utilisateur.
const sondage = await appelDemo("/reseau/sonder", { methode: "POST" });
const decouverte = await appelDemo("/onvif/decouvrir", { methode: "POST" });
assert.ok(sondage.appareils.length >= 4 && decouverte.cameras.length === 2);
for (const a of [...sondage.appareils.map((x) => x.ip), ...decouverte.cameras.map((x) => x.hote), ...cameras.map((c) => c.hote).filter(Boolean)]) {
  assert.match(a, /^192\.0\.2\./, `adresse d'exemple non fictive : ${a}`);
}
assert.ok(sondage.appareils.every((a) => a.fictif === true) && decouverte.cameras.every((c) => c.fictif === true));
assert.ok(sondage.appareils.every((a) => /^(00|AA)-00-5E-00-53-/.test(a.mac)), "adresses MAC de documentation");

// Journal : tri côté « serveur », valeurs vides toujours en dernier, pagination
const tout = listerDetections(new URLSearchParams("taille=200"));
assert.equal(tout.total, 28);
const parRegion = listerDetections(new URLSearchParams("taille=200&tri=region&sens=asc")).lignes;
const premierVide = parRegion.findIndex((d) => d.region === "");
assert.ok(premierVide > 0 && parRegion.slice(premierVide).every((d) => d.region === ""), "vides en dernier");
const parRegionDesc = listerDetections(new URLSearchParams("taille=200&tri=region&sens=desc")).lignes;
assert.ok(parRegionDesc[parRegionDesc.length - 1].region === "", "vides en dernier aussi en décroissant");
assert.equal(listerDetections(new URLSearchParams("taille=10&page=3")).lignes.length, 8);
assert.ok(listerDetections(new URLSearchParams("type=plaque")).lignes.every((d) => d.type === "plaque"));
assert.equal(listerDetections(new URLSearchParams("recherche=2 VISAGES")).lignes.every((d) => d.texte === "2 visages"), true);

// Suppression d'une ligne, puis de tout
const id = tout.lignes[0].id;
await appelDemo(`/detections/${id}`, { methode: "DELETE" });
assert.equal(listerDetections(new URLSearchParams("taille=200")).total, 27);
assert.equal((await appelDemo("/detections", { methode: "DELETE" })).effacees, 27);

// Pilotage : la caméra d'exemple motorisée a deux positions ; les ordres sont acceptés, un ordre inconnu refusé en français
assert.equal((await appelDemo("/cameras/1/pilotage")).positions.length, 2);
assert.deepEqual(await appelDemo("/cameras/2/pilotage"), { type: "", positions: [] });
assert.deepEqual(await appelDemo("/cameras/1/pilotage", { methode: "POST", corps: { action: "bouger", pan: 1 } }), { ok: true });
await assert.rejects(appelDemo("/cameras/1/pilotage", { methode: "POST", corps: { action: "danser" } }), /inconnu/);
assert.equal((await appelDemo("/pilotage/essayer", { methode: "POST", corps: { pilotage: "foscam" } })).port, 88);
// La référence embarquée porte le catalogue mondial et les listes finies
const ref = await appelDemo("/reference");
assert.ok(ref.fabricants.length >= 60 && ref.pilotages.length >= 5 && ref.centres_tuya.length >= 5 && ref.conseils.length > 5);

// Une fonction inconnue répond par une phrase française, pas par une erreur technique
await assert.rejects(appelDemo("/inconnu"), /mode découverte/);
console.log("demo : OK");
