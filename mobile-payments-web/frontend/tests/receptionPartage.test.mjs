// Test : libellés de réception d'un partage de SMS (fonction pure).
import assert from "node:assert/strict";
import { statutPartage, detailReception } from "../src/lib/receptionPartage.js";

const p = (statut, reception) => ({ statut, reception });
assert.match(statutPartage(p("en_cours")).texte, /En cours/);
assert.match(statutPartage(p("echec")).texte, /Échec d'envoi/);
assert.match(statutPartage(p("envoye", { etat: "envoye" })).texte, /en attente de réception/);
assert.match(statutPartage(p("envoye", { etat: "remis" })).texte, /Remis/);
assert.match(statutPartage(p("envoye", { etat: "lu" })).texte, /Lu/);
assert.match(statutPartage(p("envoye", { etat: "echec" })).texte, /Non remis/);
assert.match(statutPartage(p("envoye")).texte, /Envoyé/);                                  // ancien partage sans suivi
assert.equal(detailReception(p("en_cours", { attendus: 1 })), "");
assert.match(detailReception(p("envoye", { etat: "envoye", remis: 0, lus: 0, attendus: 2 })), /Pas encore de confirmation/);
assert.equal(detailReception(p("envoye", { etat: "remis", remis: 2, lus: 0, attendus: 2 })), "2 messages sur 2 remis, aucun lu pour l'instant");
assert.equal(detailReception(p("envoye", { etat: "envoye", remis: 1, lus: 1, attendus: 2 })), "1 message sur 2 remis, 1 lu");
assert.match(detailReception(p("envoye", { etat: "echec", cause: "numéro sans WhatsApp" })), /numéro sans WhatsApp/);
console.log("receptionPartage : OK");
