// =============================================================================
// Menus et sous-menus : majuscule à chaque mot (règle 18 du propriétaire)
// =============================================================================
// UNE fonction, appliquée au dessin de tous les libellés de menu et d'onglet : on n'écrit pas les majuscules à la main.
//   - seule la PREMIÈRE lettre de chaque mot est mise en majuscule ; un sigle déjà en majuscules (ONVIF, RTSP) n'est jamais abaissé ;
//   - un mot qui suit une apostrophe garde sa casse (« L'adresse ») ;
//   - `casseLibre = true` : le libellé est rendu tel quel (exception demandée par le propriétaire).
export function titreMenu(libelle, casseLibre = false) {
  if (casseLibre || !libelle) return libelle || "";
  return libelle
    .split(" ")
    .map((mot) => (mot ? mot.charAt(0).toLocaleUpperCase("fr-FR") + mot.slice(1) : mot))
    .join(" ");
}
