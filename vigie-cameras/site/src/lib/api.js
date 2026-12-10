// =============================================================================
// Vigie — appels à la passerelle (API)
// =============================================================================
// Pour un développeur WinDev : l'équivalent d'une procédure globale « AppelleAPI »
// (comme RESTEnvoie). Elle ajoute le jeton de session à chaque demande, lit la
// réponse JSON, et transforme tout refus en une erreur dont le message est la
// phrase française rendue par la passerelle (affichable telle quelle).
// Le site est servi PAR la passerelle : les adresses sont donc relatives (/api/…).
// =============================================================================
const CLE_JETON = "vigie_jeton";

export const lireJeton = () => localStorage.getItem(CLE_JETON) || "";
export const garderJeton = (jeton) => localStorage.setItem(CLE_JETON, jeton);
export const oublierJeton = () => localStorage.removeItem(CLE_JETON);

/** Appelle la passerelle. `corps` (objet) est envoyé en JSON. Rend l'objet de la réponse, ou lève une Error en français. */
export async function api(chemin, { methode = "GET", corps } = {}) {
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
