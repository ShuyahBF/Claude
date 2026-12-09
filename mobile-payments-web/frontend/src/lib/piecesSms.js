// piecesSms.js — photos de tickets / factures rattachées à une ligne de SMS (lot 217).
// Gardées SUR LE TÉLÉPHONE (IndexedDB « auror_pieces_sms »), réduites avant l'enregistrement ; jamais envoyées au serveur.
// Elles ne sont pas dans la sauvegarde en ligne (trop lourdes) : seul le texte (motif, détails) l'est, avec la ligne.
import { reduireImage } from "@/lib/archiveMedia";
import { formaterNumero, numeroSuivant, prefixePiece } from "@/lib/piecesNumeros";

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

const CLE_COMPTEURS = "auror_pieces_compteurs";

/** Attribue le numéro suivant (compteur gardé sur le téléphone, un par préfixe et par année) ; sans stockage disponible, le numéro repose sur l'heure. */
function attribuerNumero(type) {
  const annee = new Date().getFullYear();
  try {
    const compteurs = JSON.parse(localStorage.getItem(CLE_COMPTEURS) || "{}");
    const r = numeroSuivant(compteurs, type, annee);
    localStorage.setItem(CLE_COMPTEURS, JSON.stringify(r.compteurs));
    return r.numero;
  } catch { return formaterNumero(prefixePiece(type), annee, Number(String(Date.now()).slice(-6))); }   // sans stockage : numéro tiré de l'heure
}

/** Réduit la photo puis la garde avec son NUMÉRO D'ENREGISTREMENT (ex. FCT-2026-000012) ; rend { id, nom, type, numero } à inscrire dans la ligne. */
export async function ajouterPiece(fichier, nom) {
  const f = await reduireImage(fichier, 1600, 0.82);
  const id = `p${Date.now().toString(36)}${Math.random().toString(36).slice(2, 7)}`;
  const numero = attribuerNumero(nom);
  await transaction("readwrite", (m) => m.put({ id, nom, numero, type: f.type, blob: f }));
  return { id, nom, numero, type: f.type };
}
/** Lit une pièce (Blob) ou null. */
export const lirePiece = async (id) => (await transaction("readonly", (m) => m.get(id)))?.blob || null;
export const supprimerPiece = (id) => transaction("readwrite", (m) => m.delete(id));
