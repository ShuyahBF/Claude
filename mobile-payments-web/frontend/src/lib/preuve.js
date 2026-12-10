// ============================================================================
// Version 188 — CODES DE VÉRIFICATION des preuves partagées (partie PURE, testée par tests/preuve.test.mjs).
// Même alphabet et même longueur que le serveur (backend/routes/sms_partages.py : ALPHABET_VERIF, RE_VERIF).
// ============================================================================
export const ALPHABET_VERIF = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";   // sans 0/O ni 1/I/L : pas de confusion à la lecture

/** Tire un code de vérification au hasard (hasard cryptographique du navigateur), ex. « K7QMX2RHP9TA ». */
export function codeVerification() {
  const octets = new Uint8Array(12);
  crypto.getRandomValues(octets);
  return Array.from(octets, (o) => ALPHABET_VERIF[o % ALPHABET_VERIF.length]).join("");
}

/** « K7QMX2RHP9TA » → « K7QM-X2RH-P9TA » (plus facile à lire et à dicter). */
export function codeLisible(code) {
  return String(code || "").replace(/(.{4})(?=.)/g, "$1-");
}
