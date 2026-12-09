// piecesNumeros.js — NUMÉROS D'ENREGISTREMENT des pièces attachées aux paiements (reçus, factures, tickets…) — parties pures, testées sans navigateur.
//
// En résumé (pour un développeur WinDev) : à l'instant où une photo (appareil ou galerie) est enregistrée sur un paiement, elle reçoit un numéro automatique
// « PRÉFIXE-ANNÉE-000001 » (ex. FCT-2026-000012 pour une facture, RCU-2026-000003 pour un reçu). L'utilisateur reporte ce numéro sur la pièce papier ;
// la Galerie permet ensuite de retrouver la pièce numérique par son numéro. Les compteurs sont gardés sur le téléphone (un par préfixe et par année).

/** Préfixe du numéro selon le type de pièce choisi. */
export const PREFIXES_PIECE = { "Ticket de caisse": "TCK", "Facture": "FCT", "Reçu": "RCU", "Liste de courses": "LST", "Autre pièce": "PCE" };
export const prefixePiece = (type) => PREFIXES_PIECE[type] || "PCE";

/** Écrit un numéro : prefixe, année sur 4 chiffres, compteur sur 6 chiffres. */
export const formaterNumero = (prefixe, annee, n) => `${prefixe}-${annee}-${String(n).padStart(6, "0")}`;

/** Numéro suivant : rend { numero, compteurs } (les compteurs reçus ne sont pas modifiés). */
export function numeroSuivant(compteurs, type, annee) {
  const p = prefixePiece(type), cle = `${p}-${annee}`;
  const n = (Number(compteurs?.[cle]) || 0) + 1;
  return { numero: formaterNumero(p, annee, n), compteurs: { ...(compteurs || {}), [cle]: n } };
}

const norm = (t) => String(t || "").toLowerCase().normalize("NFD").replace(/[̀-ͯ]/g, "");

/**
 * Pièces des lignes de SMS qui correspondent à la recherche (numéro, type, nom, motif, tiers, montant) ; tous les mots doivent se retrouver.
 * Recherche vide : rend []. Rend [{ piece, ligne }] du plus récent au plus ancien.
 */
export function piecesCorrespondant(lignes, requete) {
  const mots = norm(requete).split(/\s+/).filter(Boolean);
  if (mots.length === 0) return [];
  const trouvees = [];
  (lignes || []).forEach((l) => (l.pieces || []).forEach((p) => {
    const texte = norm([p.numero, p.nom, l.motif, l.tiers, l.montant, l.reference].join(" "));
    if (mots.every((m) => texte.includes(m))) trouvees.push({ piece: p, ligne: l });
  }));
  return trouvees.sort((a, b) => Number(b.ligne.quand || 0) - Number(a.ligne.quand || 0));
}

// ---- Numérotation par le SERVEUR (un compteur par compte auRor : le numéro est unique quel que soit le téléphone) ----

/** Lit « FCT-2026-000012 » → { prefixe, annee, n }, ou null. */
export function analyserNumero(numero) {
  const m = /^([A-Z]{3})-(\d{4})-(\d{1,6})$/.exec(String(numero || ""));
  return m ? { prefixe: m[1], annee: Number(m[2]), n: Number(m[3]) } : null;
}

/** Plus grand numéro déjà utilisé sur ce téléphone pour un préfixe et une année (0 si aucun) : sert de « plancher » au compteur du serveur. */
export function plancherLocal(lignes, prefixe, annee) {
  let max = 0;
  (lignes || []).forEach((l) => (l.pieces || []).forEach((p) => { const a = analyserNumero(p.numero); if (a && a.prefixe === prefixe && a.annee === annee) max = Math.max(max, a.n); }));
  return max;
}

/**
 * Plan de numérotation des pièces SANS numéro (anciennes pièces, ou photos prises sans réseau) : un groupe par préfixe et par année DE LA DATE DU PAIEMENT,
 * pièces classées de la plus ancienne à la plus récente (les numéros suivent donc l'ordre des paiements). Rend [{ prefixe, annee, plancher, pieces:[{ ligneId, pieceId }] }].
 */
export function planNumerotation(lignes, anneeParDefaut = new Date().getFullYear()) {
  const groupes = new Map();
  (lignes || []).forEach((l) => (l.pieces || []).forEach((p) => {
    if (analyserNumero(p.numero)) return;
    const prefixe = prefixePiece(p.nom);
    const annee = Number.isFinite(l.quand) && l.quand > 0 ? new Date(l.quand).getFullYear() : anneeParDefaut;
    const cle = `${prefixe}-${annee}`;
    if (!groupes.has(cle)) groupes.set(cle, { prefixe, annee, plancher: plancherLocal(lignes, prefixe, annee), pieces: [] });
    groupes.get(cle).pieces.push({ ligneId: l.id, pieceId: p.id, quand: Number(l.quand) || 0 });
  }));
  return [...groupes.values()].map((g) => ({ ...g, pieces: g.pieces.sort((a, b) => a.quand - b.quand).map(({ ligneId, pieceId }) => ({ ligneId, pieceId })) }));
}

/** Inscrit les numéros reçus (liste dans le même ordre que `pieces` du groupe) dans les lignes ; rend de NOUVELLES lignes (les autres sont inchangées). */
export function appliquerNumeros(lignes, groupe, numeros) {
  const parPiece = new Map(groupe.pieces.map((p, i) => [`${p.ligneId}|${p.pieceId}`, numeros[i]]));
  return lignes.map((l) => (l.pieces?.some((p) => parPiece.get(`${l.id}|${p.id}`))
    ? { ...l, pieces: l.pieces.map((p) => (parPiece.get(`${l.id}|${p.id}`) ? { ...p, numero: parPiece.get(`${l.id}|${p.id}`) } : p)) } : l));
}

/**
 * NUMÉROS EN DOUBLE (pièces numérotées par le téléphone avant le compteur unique du serveur, version 2.46) : deux téléphones ont pu donner le même numéro à deux pièces différentes.
 * Pour chaque numéro porté par plusieurs pièces, la pièce du paiement le PLUS ANCIEN le garde (à égalité : le plus petit identifiant de pièce) ; les autres perdent leur numéro,
 * ce qui les fait renuméroter par le serveur (numeroterManquantes). Le choix ne dépend que des données : deux téléphones qui fusionnent leurs lignes aboutissent au même résultat.
 * Rend { lignes (nouvelles si changement, sinon les mêmes), retirees: nombre de numéros retirés }.
 */
export function retirerNumerosEnDouble(lignes) {
  const porteurs = new Map();                       // numéro → [{ ligneId, pieceId, quand }]
  (lignes || []).forEach((l) => (l.pieces || []).forEach((p) => {
    if (!analyserNumero(p.numero)) return;
    if (!porteurs.has(p.numero)) porteurs.set(p.numero, []);
    porteurs.get(p.numero).push({ ligneId: l.id, pieceId: p.id, quand: Number(l.quand) || 0 });
  }));
  const aRetirer = new Set();                       // « ligneId|pieceId » dont le numéro est retiré
  porteurs.forEach((liste) => {
    const distinctes = new Map(liste.map((x) => [x.pieceId, x]));          // une même pièce vue deux fois (copie de ligne) n'est pas un doublon
    if (distinctes.size < 2) return;
    const [, ...autres] = [...distinctes.values()].sort((a, b) => a.quand - b.quand || String(a.pieceId).localeCompare(String(b.pieceId)));
    autres.forEach((x) => aRetirer.add(`${x.ligneId}|${x.pieceId}`));
  });
  if (aRetirer.size === 0) return { lignes, retirees: 0 };
  const nouvelles = lignes.map((l) => (l.pieces?.some((p) => aRetirer.has(`${l.id}|${p.id}`))
    ? { ...l, pieces: l.pieces.map((p) => { if (!aRetirer.has(`${l.id}|${p.id}`)) return p; const { numero, ...reste } = p; return reste; }) } : l));
  return { lignes: nouvelles, retirees: aRetirer.size };
}
