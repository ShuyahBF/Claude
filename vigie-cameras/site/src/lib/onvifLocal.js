// =============================================================================
// Vigie — mode autonome : lecture d'une caméra ONVIF depuis le téléphone
// =============================================================================
// Pour un développeur WinDev : la même chose que passerelle/onvif.py (lire_flux), mais écrite en JavaScript.
// On pose à la caméra quatre questions (messages SOAP = du XML envoyé par HTTP) :
//   1. qui es-tu ? (fabricant, modèle)      2. où est ton service « Media » ?
//   3. quels sont tes profils vidéo ?        4. quelle est l'adresse RTSP de chaque profil ?
// Le site embarqué n'a pas le droit de joindre le réseau lui-même : chaque question passe par l'application Android
// (fonction `http` reçue en paramètre), qui n'accepte que les adresses du réseau local.
// Fichier sans dépendance au navigateur : testé par tests/autonome.test.mjs.
// =============================================================================

/** Erreur ONVIF : son message est une phrase française affichable telle quelle. */
function erreur(message) { return new Error(message); }

const base64 = (octets) => btoa(String.fromCharCode(...octets));
const echapper = (texte) => String(texte).replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;");

/** En-tête d'identification ONVIF (« WS-UsernameToken ») : le mot de passe ne voyage PAS en clair, on envoie
 *  base64( SHA-1( nonce + date + mot de passe ) ). `nonce` et `creeLe` ne sont fournis que par les tests. */
export async function enteteSecurite(utilisateur, motDePasse, nonce = null, creeLe = null) {
  if (!utilisateur) return "";
  const alea = nonce || crypto.getRandomValues(new Uint8Array(16));
  const date = creeLe || new Date().toISOString().replace(/\.\d+Z$/, ".000Z");
  const suite = new TextEncoder().encode(date + (motDePasse || ""));
  const tout = new Uint8Array(alea.length + suite.length);
  tout.set(alea);
  tout.set(suite, alea.length);
  const empreinte = base64(new Uint8Array(await crypto.subtle.digest("SHA-1", tout)));
  return '<s:Header><wsse:Security s:mustUnderstand="1" '
    + 'xmlns:wsse="http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-secext-1.0.xsd" '
    + 'xmlns:wsu="http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-utility-1.0.xsd">'
    + `<wsse:UsernameToken><wsse:Username>${echapper(utilisateur)}</wsse:Username>`
    + '<wsse:Password Type="http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-username-token-profile-1.0#PasswordDigest">'
    + `${empreinte}</wsse:Password>`
    + '<wsse:Nonce EncodingType="http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-soap-message-security-1.0#Base64Binary">'
    + `${base64(alea)}</wsse:Nonce><wsu:Created>${date}</wsu:Created></wsse:UsernameToken></wsse:Security></s:Header>`;
}

/** Message SOAP complet : en-tête d'identification (si un utilisateur est donné) + la question posée. */
async function enveloppe(corps, utilisateur, motDePasse) {
  return '<?xml version="1.0" encoding="UTF-8"?>'
    + '<s:Envelope xmlns:s="http://www.w3.org/2003/05/soap-envelope" xmlns:tds="http://www.onvif.org/ver10/device/wsdl" '
    + 'xmlns:trt="http://www.onvif.org/ver10/media/wsdl" xmlns:tt="http://www.onvif.org/ver10/schema">'
    + `${await enteteSecurite(utilisateur, motDePasse)}<s:Body>${corps}</s:Body></s:Envelope>`;
}

// ---------------------------------------------------------------- lecture du XML
// Les caméras n'utilisent pas toutes les mêmes préfixes (tt:Name, ns2:Name…) : on cherche la balise quel que soit son préfixe.
const decoder = (t) => t.replace(/&lt;/g, "<").replace(/&gt;/g, ">").replace(/&quot;/g, '"').replace(/&apos;/g, "'").replace(/&amp;/g, "&").trim();

/** Texte de la première balise de ce nom (vide si absente). */
export function premier(xml, nom) {
  const m = new RegExp(`<(?:[\\w.-]+:)?${nom}(?:\\s[^>]*)?>([^<]*)</(?:[\\w.-]+:)?${nom}>`).exec(xml || "");
  return m ? decoder(m[1]) : "";
}

/** Réponse « GetProfiles » → liste de { jeton, nom, largeur, hauteur, codec }. */
export function lireProfils(xml) {
  const profils = [];
  const motif = /<(?:[\w.-]+:)?Profiles\b([^>]*)>([\s\S]*?)<\/(?:[\w.-]+:)?Profiles>/g;
  let m;
  while ((m = motif.exec(xml || ""))) {
    const jeton = (/\btoken="([^"]*)"/.exec(m[1]) || [])[1] || "";
    if (!jeton) continue;
    profils.push({ jeton: decoder(jeton), nom: premier(m[2], "Name") || decoder(jeton), largeur: Number(premier(m[2], "Width")) || 0,
      hauteur: Number(premier(m[2], "Height")) || 0, codec: premier(m[2], "Encoding") });
  }
  return profils;
}

/** Réponse « GetCapabilities » → adresse du service « Media » (vide si absente). */
export function lireAdresseMedia(xml) {
  const m = /<(?:[\w.-]+:)?Media\b[^>]*>([\s\S]*?)<\/(?:[\w.-]+:)?Media>/.exec(xml || "");
  return m ? premier(m[1], "XAddr") : "";
}

/** Motif d'un refus SOAP (« Fault »), vide si le message n'en est pas un. */
export function lireErreur(xml) {
  if (!/<(?:[\w.-]+:)?Fault\b/.test(xml || "")) return "";
  return premier(xml, "Text") || "refus de la caméra";
}

/** Adresse RTSP → { protocole, hote, port, chemin } (les identifiants éventuels sont retirés). */
export function decomposerFlux(flux) {
  const m = /^(rtsps?):\/\/(?:[^@/]*@)?(\[[^\]]+\]|[^:/?#]+)(?::(\d+))?([^\s]*)$/i.exec((flux || "").trim());
  if (!m) return null;
  const protocole = m[1].toLowerCase();
  return { protocole, hote: m[2], port: Number(m[3]) || (protocole === "rtsps" ? 322 : 554), chemin: m[4] || "" };
}

/** Pose une question à la caméra et rend sa réponse (XML). Traduit les échecs en français. */
async function appeler(http, adresse, corps, utilisateur, motDePasse) {
  let reponse;
  try {
    reponse = await http({ url: adresse, methode: "POST", entetes: { "Content-Type": "application/soap+xml; charset=utf-8" },
      corps: await enveloppe(corps, utilisateur, motDePasse), delai: 6000 });
  } catch (e) {
    throw erreur(/délai/i.test(e.message) ? "La caméra ne répond pas (délai dépassé) : vérifiez l'adresse et le port ONVIF."
      : (/réseau local/i.test(e.message) ? e.message : "Caméra injoignable : vérifiez l'adresse, le port ONVIF et le réseau."));
  }
  const texte = reponse.corps || "";
  const motif = lireErreur(texte);
  if ([401, 403].includes(reponse.statut) || texte.includes("NotAuthorized") || motif.toLowerCase().includes("not authorized")) {
    throw erreur("La caméra refuse l'identifiant ou le mot de passe ONVIF.");
  }
  if (motif) throw erreur(`La caméra a refusé la demande ONVIF (${motif.slice(0, 120)}).`);
  if (reponse.statut >= 400) throw erreur(`La caméra a répondu par une erreur (${reponse.statut}) : ONVIF est-il activé sur cette caméra ?`);
  return texte;
}

/** Interroge une caméra ONVIF. Rend { fabricant, modele, profils: [{ nom, largeur, hauteur, codec, protocole, hote, port, chemin }] }
 *  (même forme que la passerelle). `http` = fonction de l'application : ({ url, methode, entetes, corps, delai }) → { statut, corps }. */
export async function lireFlux(http, hote, port, utilisateur = "", motDePasse = "") {
  const service = `http://${hote}:${port}/onvif/device_service`;
  let fabricant = "";
  let modele = "";
  try {
    const fiche = await appeler(http, service, "<tds:GetDeviceInformation/>", utilisateur, motDePasse);
    fabricant = premier(fiche, "Manufacturer");
    modele = premier(fiche, "Model");
  } catch (e) {
    // Mauvais identifiants ou caméra injoignable : inutile d'aller plus loin
    if (/identifiant|injoignable|ne répond pas|réseau local/.test(e.message)) throw e;
  }
  // Certaines caméras annoncent leur service « Media » avec une adresse interne fausse : on garde le CHEMIN annoncé,
  // mais l'hôte et le port saisis par l'utilisateur, qui, eux, répondent.
  let media = service;
  try {
    const annonce = lireAdresseMedia(await appeler(http, service, "<tds:GetCapabilities><tds:Category>Media</tds:Category></tds:GetCapabilities>", utilisateur, motDePasse));
    const chemin = (/^https?:\/\/[^/]+(\/[^?#]*)/.exec(annonce) || [])[1];
    if (annonce) media = `http://${hote}:${port}${chemin || "/onvif/Media"}`;
  } catch { /* on essaiera le service principal */ }

  const profils = lireProfils(await appeler(http, media, "<trt:GetProfiles/>", utilisateur, motDePasse));
  if (!profils.length) throw erreur("La caméra n'annonce aucun flux vidéo ONVIF.");
  const resultat = [];
  for (const p of profils) {
    const corps = "<trt:GetStreamUri><trt:StreamSetup><tt:Stream>RTP-Unicast</tt:Stream><tt:Transport><tt:Protocol>RTSP</tt:Protocol></tt:Transport></trt:StreamSetup>"
      + `<trt:ProfileToken>${echapper(p.jeton)}</trt:ProfileToken></trt:GetStreamUri>`;
    try {
      const flux = decomposerFlux(premier(await appeler(http, media, corps, utilisateur, motDePasse), "Uri"));
      // Même précaution que pour « Media » : l'hôte saisi par l'utilisateur remplace celui annoncé par la caméra
      if (flux) resultat.push({ nom: p.nom, largeur: p.largeur, hauteur: p.hauteur, codec: p.codec, ...flux, hote });
    } catch { /* profil sans flux : on passe au suivant */ }
  }
  if (!resultat.length) throw erreur("La caméra n'a donné l'adresse d'aucun flux vidéo.");
  return { fabricant, modele, profils: resultat };
}
