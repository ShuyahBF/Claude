// piecesSms.js — photos de tickets / factures rattachées à une ligne de SMS (lot 217).
// Gardées SUR LE TÉLÉPHONE (IndexedDB « auror_pieces_sms »), réduites avant l'enregistrement ; jamais envoyées au serveur.
// Elles ne sont pas dans la sauvegarde en ligne (trop lourdes) : seul le texte (motif, détails) l'est, avec la ligne.
import { reduireImage } from "@/lib/archiveMedia";
import { apiClient } from "@/lib/api";
import { appliquerNumeros, planNumerotation, plancherLocal, prefixePiece, retirerNumerosEnDouble } from "@/lib/piecesNumeros";
import { chargerLignes, enregistrerLignes } from "@/lib/smsPaiements";

const BASE = "auror_pieces_sms", MAGASIN = "pieces";

/** Ouvre la base locale (créée au premier usage). */
const ouvrir = () => new Promise((ok, ko) => {
  const r = indexedDB.open(BASE, 1);
  r.onupgradeneeded = () => r.result.createObjectStore(MAGASIN, { keyPath: "id" });
  r.onsuccess = () => ok(r.result);
  r.onerror = () => ko(r.error);
});
const transaction = async (mode, f) => {
  const db = await ouvrir();
  return new Promise((ok, ko) => { const tx = db.transaction(MAGASIN, mode); const req = f(tx.objectStore(MAGASIN)); tx.oncomplete = () => { db.close(); ok(req?.result); }; tx.onerror = () => ko(tx.error); });
};

/**
 * Réserve des numéros auprès du SERVEUR : un compteur par compte auRor (numéro WhatsApp / e-mail), donc UNIQUE quel que soit le téléphone.
 * `plancher` = plus grand numéro déjà utilisé sur ce téléphone (le compteur ne repart jamais en dessous). Rend la liste des numéros ; lève une erreur sans réseau.
 */
export async function reserverNumeros(prefixe, annee, nombre, plancher = 0) {
  const r = await apiClient.post("/pieces/numeros", { prefixe, annee, nombre, plancher });
  return r.data.numeros;
}

/** Réduit la photo puis la garde ; rend { id, nom, numero?, type }. Le NUMÉRO D'ENREGISTREMENT (ex. FCT-2026-000012) est donné par le serveur ; sans réseau, la pièce
 *  est gardée SANS numéro et le recevra automatiquement dès que le réseau revient (voir numeroterManquantes). */
export async function ajouterPiece(fichier, nom) {
  const f = await reduireImage(fichier, 1600, 0.82);
  const id = `p${Date.now().toString(36)}${Math.random().toString(36).slice(2, 7)}`;
  let numero;
  try {
    const prefixe = prefixePiece(nom), annee = new Date().getFullYear();
    [numero] = await reserverNumeros(prefixe, annee, 1, plancherLocal(chargerLignes(), prefixe, annee));
  } catch { numero = undefined; }
  await transaction("readwrite", (m) => m.put({ id, nom, ...(numero ? { numero } : {}), type: f.type, blob: f }));
  return { id, nom, ...(numero ? { numero } : {}), type: f.type };
}

let numerotationEnCours = false;
/**
 * Numérote TOUTES les pièces des paiements qui n'ont pas encore de numéro (anciennes pièces, photos prises sans réseau), de la plus ancienne à la plus récente.
 * Rend { numerotees, lignes } (lignes relues et enregistrées) ou null si rien à faire, déjà en cours, ou serveur injoignable (on réessaiera plus tard).
 */
export async function numeroterManquantes() {
  if (numerotationEnCours) return null;
  numerotationEnCours = true;
  try {
    // 2.50 : les numéros EN DOUBLE (anciens numéros de téléphone, version 2.46) sont d'abord retirés : ces pièces sont renumérotées avec le compteur unique du serveur
    const doublons = retirerNumerosEnDouble(chargerLignes());
    if (doublons.retirees > 0 && !enregistrerLignes(doublons.lignes)) return null;
    const plan = planNumerotation(chargerLignes());
    if (plan.length === 0) return doublons.retirees > 0 ? { numerotees: 0, retirees: doublons.retirees, lignes: chargerLignes() } : null;
    const attributions = [];
    for (const g of plan) attributions.push({ g, numeros: await reserverNumeros(g.prefixe, g.annee, g.pieces.length, g.plancher) });
    // Les lignes sont RELUES juste avant l'enregistrement : l'utilisateur a pu modifier un paiement pendant l'attente du serveur
    let lignes = chargerLignes();
    attributions.forEach(({ g, numeros }) => { lignes = appliquerNumeros(lignes, g, numeros); });
    if (!enregistrerLignes(lignes)) return null;
    return { numerotees: attributions.reduce((t, x) => t + x.numeros.length, 0), retirees: doublons.retirees, lignes };
  } catch { return null; } finally { numerotationEnCours = false; }
}
/** Lit une pièce (Blob) ou null. */
export const lirePiece = async (id) => (await transaction("readonly", (m) => m.get(id)))?.blob || null;
export const supprimerPiece = (id) => transaction("readwrite", (m) => m.delete(id));
