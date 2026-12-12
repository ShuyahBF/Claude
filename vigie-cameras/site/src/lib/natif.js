// =============================================================================
// Vigie — mode autonome : appeler l'application Android depuis le site embarqué
// =============================================================================
// Pour un développeur WinDev : c'est un « appel de procédure à distance » entre la page (JavaScript) et l'application (Kotlin).
//   1. la page appelle window.VigieAndroid.appeler(numéro, nom, arguments en JSON) : l'application lance le travail
//      (recherche sur le réseau, lecture du stockage…) sans bloquer l'écran ;
//   2. quand c'est fini, l'application rappelle window.__vigieNatif(numéro, réussi, résultat en JSON) ;
//   3. la promesse rendue par appelerNatif() se termine alors (résultat, ou erreur en français).
// =============================================================================
let compteur = 0;
const enAttente = new Map();                               // numéro de l'appel → { resolve, reject }

if (typeof window !== "undefined") {
  window.__vigieNatif = (numero, reussi, json) => {
    const appel = enAttente.get(numero);
    if (!appel) return;
    enAttente.delete(numero);
    let resultat = null;
    try { resultat = JSON.parse(json); } catch { /* réponse vide */ }
    if (reussi) appel.resolve(resultat || {});
    else appel.reject(new Error((resultat && resultat.message) || "L'application n'a pas pu faire cette action."));
  };
}

/** Appelle une fonction de l'application Android (ex. « stockage.etat ») ; rend une promesse de son résultat. */
export function appelerNatif(nom, args = {}) {
  const pont = typeof window !== "undefined" ? window.VigieAndroid : null;
  if (!pont || typeof pont.appeler !== "function") {
    return Promise.reject(new Error("Cette version de l'application Vigie est trop ancienne pour le mode autonome : mettez-la à jour."));
  }
  compteur += 1;
  const numero = String(compteur);
  return new Promise((resolve, reject) => {
    enAttente.set(numero, { resolve, reject });
    pont.appeler(numero, nom, JSON.stringify(args));
  });
}
