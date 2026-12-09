// lotsPartage.js — DÉCOUPAGE D'UN PARTAGE DE SMS EN PLUSIEURS ENVOIS (web 184, propriétaire 09/12/2026).
//
// En résumé (pour un développeur WinDev) : le serveur accepte 8 SMS au plus par partage (ELEMENTS_MAX de
// backend/routes/sms_partages.py). Quand l'utilisateur en coche davantage (18 par exemple), le site ne
// refuse plus : il envoie automatiquement 3 partages (8 + 8 + 2), l'un après l'autre. Chaque partage
// reçoit son numéro SMP-… et compte dans les 20 partages par jour (aucun plafond pour l'administrateur). Logique PURE (aucun import) : testée
// sans navigateur par tests/lotsPartage.test.mjs.

// Même valeur que ELEMENTS_MAX côté serveur (le serveur renvoie aussi « elements_max » avec la liste des partages).
export const SMS_PAR_PARTAGE = 8;

/** Coupe une liste en paquets de `taille` éléments au plus, dans l'ordre : [a..h], [i..p], [q, r]. */
export function decouperEnLots(liste, taille = SMS_PAR_PARTAGE) {
  const n = Math.max(1, Math.floor(Number(taille) || SMS_PAR_PARTAGE));   // garde-fou : jamais 0 ni négatif
  const lots = [];
  for (let i = 0; i < (liste || []).length; i += n) lots.push(liste.slice(i, i + n));
  return lots;
}

/** Nombre de partages nécessaires pour `nombre` SMS (0 SMS → 0 partage). */
export function nombrePartages(nombre, taille = SMS_PAR_PARTAGE) {
  return nombre > 0 ? Math.ceil(nombre / Math.max(1, taille)) : 0;
}

/** Libellé du bouton d'envoi : « 📤 Envoyer 18 SMS en 3 partages (dont 18 en image) ». */
export function libelleEnvoi(nombre, nbImages, taille = SMS_PAR_PARTAGE) {
  const parts = nombrePartages(nombre, taille);
  const enParts = parts > 1 ? ` en ${parts} partages` : "";
  const images = nbImages ? ` (dont ${nbImages} en image)` : "";
  return `📤 Envoyer ${nombre} SMS${enParts}${images}`;
}
