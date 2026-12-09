// biffer.js — SOLDE BIFFÉ avant le partage d'un SMS (partie pure, testée sans navigateur). Même règle que le serveur : backend/sms_partage.py.

export const MASQUE = "••••";
const NOMBRE = "(?:\\d{1,3}(?:[ \\u00a0\\u202f]\\d{3})+|\\d+)(?:[.,]\\d+)*";
// « solde », « nouveau solde », « solde actuel / disponible / est / après », « solde : »… suivi du montant, puis de sa devise éventuelle (même règle que le serveur : backend/sms_partage.py)
const RE_SOLDE = new RegExp(`((?:nouveau\\s+|ancien\\s+)?solde(?:\\s+(?:actuel|disponible|est|apr[eè]s))?(?:\\s*(?:est|:|de|=))*\\s*)(${NOMBRE})(\\s*(?:fcfa|f\\s?cfa|xof|cfa)(?![a-z]))?`, "gi");

/** Remplace le montant de chaque solde par « •••• » ; le reste du SMS (dont le montant du paiement) est inchangé. Répétable sans effet. */
export const biffer = (texte) => String(texte || "").replace(RE_SOLDE, (_, avant) => `${avant}${MASQUE}`);

