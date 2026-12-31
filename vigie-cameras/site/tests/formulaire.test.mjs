// Tests de la logique pure du formulaire d'une caméra (saisie assistée jamais bloquée, envoi, tri).
import assert from "node:assert/strict";
import { appliquerFabricant, appliquerProtocole, conseilPour, fabricantConnu, fichePourEnvoi, ficheVide, triSuivant } from "../src/lib/formulaire.js";

const FABRICANTS = [
  { nom: "Hikvision", port: 554, principal: "/Streaming/Channels/101", secondaire: "/Streaming/Channels/102" },
  { nom: "Foscam", port: 88, principal: "/videoMain", secondaire: "/videoSub" },
];
const PROTOCOLES = [{ code: "rtsp", port: 554 }, { code: "mjpeg", port: 80 }, { code: "usb", port: null }];

// Fabricant reconnu sans accents ni majuscules ; saisie libre acceptée
assert.equal(fabricantConnu(FABRICANTS, " hikVISION ").nom, "Hikvision");
assert.equal(fabricantConnu(FABRICANTS, "Marque inconnue"), null);

// Un fabricant connu pré-remplit le port et le chemin vides
let f = appliquerFabricant(ficheVide(), FABRICANTS, "Foscam", 554);
assert.deepEqual([f.fabricant, f.port, f.chemin], ["Foscam", 88, "/videoMain"]);
// Changer de fabricant remplace les valeurs PROPOSÉES…
f = appliquerFabricant(f, FABRICANTS, "Hikvision", 554);
assert.deepEqual([f.port, f.chemin], [554, "/Streaming/Channels/101"]);
// … mais n'écrase JAMAIS ce que l'utilisateur a saisi lui-même
f = appliquerFabricant({ ...ficheVide(), port: 8554, chemin: "/mon/flux" }, FABRICANTS, "Hikvision", 554);
assert.deepEqual([f.port, f.chemin], [8554, "/mon/flux"]);
// Saisie libre : rien n'est touché
f = appliquerFabricant({ ...ficheVide(), chemin: "/x" }, FABRICANTS, "Marque Maison", 554);
assert.deepEqual([f.fabricant, f.chemin], ["Marque Maison", "/x"]);

// Changement de protocole : le port par défaut suit, sauf s'il a été saisi à la main
assert.equal(appliquerProtocole(ficheVide(), PROTOCOLES, "mjpeg").port, 80);
assert.equal(appliquerProtocole({ ...ficheVide(), port: 8080 }, PROTOCOLES, "mjpeg").port, 8080);
assert.equal(appliquerProtocole(ficheVide(), PROTOCOLES, "usb").port, "");

// Envoi : nombres convertis ; mot de passe vide = « inchangé » (null) seulement s'il y en a déjà un d'enregistré
const saisie = { ...ficheVide(), nom: "  Portail ", port: "554", cadence: "5", mot_de_passe: "" };
assert.equal(fichePourEnvoi(saisie, true).mot_de_passe, null);
assert.equal(fichePourEnvoi(saisie, false).mot_de_passe, "");
assert.equal(fichePourEnvoi({ ...saisie, mot_de_passe: "secret" }, true).mot_de_passe, "secret");
assert.deepEqual([fichePourEnvoi(saisie).nom, fichePourEnvoi(saisie).port, fichePourEnvoi(saisie).cadence], ["Portail", 554, 5]);
assert.equal(fichePourEnvoi({ ...saisie, port: "" }).port, null);

// Téléphone : rien d'une adresse n'est envoyé, et le code de liaison n'est jamais envoyé par le formulaire
const tel = fichePourEnvoi({ ...ficheVide(), protocole: "telephone", nom: "Tel", hote: "1.2.3.4", chemin: "/x", utilisateur: "admin", mot_de_passe: "secret", port: 554, fabricant: "Hikvision" }, true);
assert.deepEqual([tel.hote, tel.chemin, tel.utilisateur, tel.port, tel.mot_de_passe, tel.fabricant], ["", "", "", null, null, ""]);

// Pilotage : la marque connue propose son type SANS écraser un choix déjà fait, et seulement s'il est offert par l'écran
const AVEC_PILOTAGE = [{ ...FABRICANTS[0], pilotage: "hikvision" }];
assert.equal(appliquerFabricant(ficheVide(), AVEC_PILOTAGE, "Hikvision", 554).pilotage, "hikvision");
assert.equal(appliquerFabricant({ ...ficheVide(), pilotage: "onvif" }, AVEC_PILOTAGE, "Hikvision", 554).pilotage, "onvif");
assert.equal(appliquerFabricant(ficheVide(), AVEC_PILOTAGE, "Hikvision", 554, ["", "onvif"]).pilotage, "");     // téléphone seul : ONVIF seulement
// Envoi : port de pilotage converti, vide = « automatique » (null) ; aucun pilotage pour une webcam USB
assert.deepEqual([fichePourEnvoi({ ...saisie, pilotage: "onvif", pilotage_port: "2020" }).pilotage_port, fichePourEnvoi({ ...saisie, pilotage: "onvif" }).pilotage_port], [2020, null]);
assert.deepEqual([fichePourEnvoi({ ...saisie, protocole: "usb", pilotage: "onvif", pilotage_port: 80 }).pilotage, fichePourEnvoi({ ...saisie, pilotage: "", pilotage_port: 80 }).pilotage_port], ["", null]);
// Tuya : centre de données, identifiant de l'appareil et identifiant du projet sont bien envoyés
const tuya = fichePourEnvoi({ ...ficheVide(), protocole: "tuya", nom: "Salon", hote: "openapi.tuyaeu.com", chemin: "bf12", utilisateur: "id", mot_de_passe: "s", port: "" });
assert.deepEqual([tuya.hote, tuya.chemin, tuya.utilisateur, tuya.mot_de_passe, tuya.port], ["openapi.tuyaeu.com", "bf12", "id", "s", null]);

// Conseil par marque : reconnu au début d'un mot, jamais au milieu (« ring » n'est pas dans « Monitoring »)
const CONSEILS = [{ mots: ["ring"], texte: "partenaires" }, { mots: ["smart life", "tuya"], texte: "tuya" }];
assert.deepEqual([conseilPour(CONSEILS, "Ring"), conseilPour(CONSEILS, "caméra RING pro"), conseilPour(CONSEILS, "Smart Life"), conseilPour(CONSEILS, "Monitoring"), conseilPour(CONSEILS, ""), conseilPour(undefined, "Ring")],
  ["partenaires", "partenaires", "tuya", "", "", ""]);

// Tri : croissant, décroissant, puis ordre d'origine
let tri = triSuivant({ colonne: "", sens: "" }, "date");
assert.deepEqual(tri, { colonne: "date", sens: "asc" });
tri = triSuivant(tri, "date");
assert.deepEqual(tri, { colonne: "date", sens: "desc" });
assert.deepEqual(triSuivant(tri, "date"), { colonne: "", sens: "" });
assert.deepEqual(triSuivant(tri, "texte"), { colonne: "texte", sens: "asc" });
console.log("formulaire : OK");
