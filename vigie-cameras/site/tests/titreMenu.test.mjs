// Tests de la règle 18 : majuscule à chaque mot des libellés de menu.
import assert from "node:assert/strict";
import { titreMenu } from "../src/lib/titreMenu.js";

assert.equal(titreMenu("journal des détections"), "Journal Des Détections");
assert.equal(titreMenu("caméras"), "Caméras");
assert.equal(titreMenu("écran d'accueil"), "Écran D'accueil");          // le mot après l'apostrophe garde sa casse
assert.equal(titreMenu("import ONVIF et RTSP"), "Import ONVIF Et RTSP");  // un sigle n'est jamais abaissé
assert.equal(titreMenu("libellé libre du propriétaire", true), "libellé libre du propriétaire");
assert.equal(titreMenu(""), "");
console.log("titreMenu : OK");
