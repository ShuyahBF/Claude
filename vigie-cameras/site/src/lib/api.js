// =============================================================================
// Vigie — appels à la passerelle (API)
// =============================================================================
// Pour un développeur WinDev : l'équivalent d'une procédure globale « AppelleAPI »
// (comme RESTEnvoie). Elle ajoute le jeton de session à chaque demande, lit la
// réponse JSON, et transforme tout refus en une erreur dont le message est la
// phrase française rendue par la passerelle (affichable telle quelle).
// Le site est servi PAR la passerelle : les adresses sont donc relatives (/api/…).
// =============================================================================
import { imageDemo } from "./demoImages.js";

const CLE_JETON = "vigie_jeton";

// Mode découverte : site construit avec VITE_DEMO=1 (npm run construire-android), servi DANS l'application Android quand
// l'adresse de la passerelle n'est pas encore connue. Aucune passerelle : les appels vont au jeu d'essai de lib/demo.js.
export const MODE_DEMO = import.meta.env.VITE_DEMO === "1";

// Mode AUTONOME : site construit avec VITE_AUTONOME=1 (npm run construire-android), embarqué dans l'application Android et
// affiché tant qu'aucune passerelle n'est reliée. Les appels vont à la passerelle LOCALE du téléphone (lib/autonome.js),
// qui garde de VRAIES caméras et de vraies images : rien de fictif.
export const MODE_AUTONOME = import.meta.env.VITE_AUTONOME === "1";

// Site LOCAL (découverte ou autonome) : pas de serveur, donc pas de connexion par mot de passe ni de routes de serveur.
export const MODE_LOCAL = MODE_DEMO || MODE_AUTONOME;

// (créée au premier appel : la passerelle locale garde les fiches des caméras en mémoire)
let passerelleLocale = null;

export const lireJeton = () => (MODE_LOCAL ? "local" : localStorage.getItem(CLE_JETON) || "");
export const garderJeton = (jeton) => localStorage.setItem(CLE_JETON, jeton);
export const oublierJeton = () => localStorage.removeItem(CLE_JETON);

/** Appelle la passerelle. `corps` (objet) est envoyé en JSON. Rend l'objet de la réponse, ou lève une Error en français. */
export async function api(chemin, { methode = "GET", corps } = {}) {
  if (MODE_DEMO) {
    // (import dynamique : le jeu d'essai n'est pas embarqué dans le site réel de la passerelle)
    const { appelDemo } = await import("./demo.js");
    return appelDemo(chemin, { methode, corps });
  }
  if (MODE_AUTONOME) {
    if (!passerelleLocale) {
      const [{ creerPasserelleLocale }, { appelerNatif }] = await Promise.all([import("./autonome.js"), import("./natif.js")]);
      passerelleLocale = passerelleLocale || creerPasserelleLocale(appelerNatif);
    }
    return passerelleLocale(chemin, { methode, corps });
  }
  const enTetes = {};
  const jeton = lireJeton();
  if (jeton) enTetes.Authorization = `Bearer ${jeton}`;
  if (corps !== undefined) enTetes["Content-Type"] = "application/json";
  let reponse;
  try {
    reponse = await fetch(`/api${chemin}`, { method: methode, headers: enTetes, body: corps !== undefined ? JSON.stringify(corps) : undefined });
  } catch {
    throw new Error("Passerelle injoignable : vérifiez qu'elle est allumée et que vous êtes sur le même réseau.");
  }
  let donnees = null;
  try { donnees = await reponse.json(); } catch { /* réponse sans JSON */ }
  if (!reponse.ok) {
    // Session finie : on oublie le jeton et on prévient l'application, qui revient à l'écran de connexion
    if (reponse.status === 401 && jeton) {
      oublierJeton();
      window.dispatchEvent(new Event("vigie:deconnecte"));
    }
    const detail = donnees && typeof donnees.detail === "string" ? donnees.detail : `La passerelle a répondu par une erreur (${reponse.status}).`;
    throw new Error(detail);
  }
  return donnees;
}

/** Adresse d'une image servie par la passerelle (vidéo en direct, vignette). `chemin` = « /cameras/1/direct.mjpg », « /detections/5/vignette.jpg »…
 *  En mode découverte : une image de démonstration intégrée au lieu d'une adresse réseau. */
export function adresseImage(chemin, billet) {
  if (MODE_DEMO) {
    return imageDemo(chemin.includes("vignette") ? (chemin.length % 2 ? "visage" : "plaque") : "scene");
  }
  if (MODE_AUTONOME) {
    // Mode autonome : l'application sert elle-même les images gardées sur le téléphone (/captures/<numéro>.jpg)
    const m = chemin.match(/^\/detections\/(\d+)\/vignette\.jpg$/);
    return m ? `${window.location.origin}/captures/${m[1]}.jpg` : "";
  }
  return `/api${chemin}?billet=${billet}`;
}
