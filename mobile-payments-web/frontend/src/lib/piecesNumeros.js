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
  return trouvees.sort((a, b) => Number(b.ligne.date || 0) - Number(a.ligne.date || 0));
}
