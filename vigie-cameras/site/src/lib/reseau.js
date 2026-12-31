// =============================================================================
// Vigie — logique PURE de la recherche sur le réseau (testée dans tests/reseau.test.mjs)
// =============================================================================
// La fenêtre « Chercher Les Caméras Du Réseau » lance DEUX recherches sur la passerelle :
//   - ONVIF (/onvif/decouvrir) : les caméras qui parlent la norme ONVIF répondent d'elles-mêmes ;
//   - le sondage du réseau (/reseau/sonder) : TOUS les appareils, avec adresse MAC, fabricant et type estimé.
// Ce fichier réunit les deux résultats en une seule liste, la trie et prépare la fiche d'une caméra à créer à la main.
// Pour un développeur WinDev : des procédures globales sans accès à l'écran ni au réseau.
// =============================================================================
import { appliquerFabricant, ficheVide, sansAccents } from "./formulaire.js";

/** Réunit les caméras ONVIF et les appareils sondés : UNE ligne par adresse. Une caméra vue des deux côtés garde
 *  ses renseignements du sondage (MAC, fabricant) ET ceux d'ONVIF (nom, modèle, port). */
export function fusionner(camerasOnvif = [], appareils = []) {
  const lignes = new Map();
  for (const a of appareils) {
    const ports = a.ports || [];
    lignes.set(a.ip, {
      hote: a.ip, port: ports.includes(8899) && !ports.includes(80) ? 8899 : 80, nom: "", materiel: "", onvif: false, manuelle: false,
      mac: a.mac || "", macAleatoire: !!a.mac_aleatoire, fabricant: a.fabricant || "", marque: a.marque || "", nomDns: a.nom || "",
      ports, type: a.type || "", camera: a.camera || "non", fictif: !!a.fictif,
    });
  }
  for (const c of camerasOnvif) {
    const sondee = lignes.get(c.hote);
    lignes.set(c.hote, {
      mac: "", macAleatoire: false, fabricant: "", marque: "", nomDns: "", ports: [], manuelle: false, ...sondee,
      hote: c.hote, port: c.port || 80, nom: c.nom || "", materiel: c.materiel || "", onvif: true, camera: "oui",
      type: "Caméra ONVIF", fictif: !!(c.fictif || (sondee && sondee.fictif)),
    });
  }
  return [...lignes.values()];
}

/** Ce que les ports ouverts disent du FLUX LOCAL (celui que Vigie sait lire), affiché sous l'adresse.
 *  Rend { ports, texte, ton } avec ton = « oui » (vert), « peut-etre » (ambre) ou « non » (gris), ou null quand il n'y a
 *  rien à dire : adresse ajoutée à la main (jamais sondée), routeur, ou appareil connu seulement par ONVIF. */
export function diagnosticPorts(l) {
  if (l.manuelle || String(l.type || "").startsWith("Routeur")) return null;
  const ports = l.ports || [];
  const liste = ports.length ? `Ports : ${[...ports].sort((a, b) => a - b).join(", ")}` : "";
  const ouvert = (...p) => p.some((x) => ports.includes(x));
  if (l.onvif) return { ports: liste, texte: "Flux local : oui (ONVIF)", ton: "oui" };
  if (ouvert(554, 8554, 37777, 34567)) return { ports: liste, texte: "Flux local probable", ton: "oui" };
  if (ouvert(8899)) return { ports: liste, texte: "Flux local possible", ton: "peut-etre" };
  if (ports.length) return { ports: liste, texte: "Flux local incertain", ton: "peut-etre" };
  return { ports: "Aucun port de caméra ouvert", texte: "Pas de flux local détecté", ton: "non" };
}

/** Ligne d'une adresse ajoutée à la main (on ne sait rien d'elle : ONVIF sera essayé à l'import). */
export function ligneManuelle(hote, port) {
  return { hote, port: Number(port) || 80, nom: "", materiel: "", onvif: false, manuelle: true, mac: "", macAleatoire: false, fabricant: "", marque: "",
    nomDns: "", ports: [], type: "Ajoutée à la main", camera: "possible", fictif: false };
}

/** Ce qu'on affiche dans la colonne « Appareil » : le nom ONVIF, sinon le modèle, la marque, le fabricant, le nom DNS. */
export function libelleAppareil(l) {
  return l.nom || l.materiel || l.marque || l.fabricant || l.nomDns || "";
}

/** Une ligne peut-elle être cochée ou servir à créer une fiche ? Jamais un routeur, un téléphone ou un PC. */
export function selectionnable(l) {
  return l.onvif || l.manuelle || l.camera !== "non";
}

// Ordre d'origine : ONVIF et ajouts à la main d'abord, puis caméras probables, possibles, et enfin le reste
const rang = (l) => (l.onvif || l.manuelle ? 0 : { oui: 1, possible: 2 }[l.camera] || 3);
const octets = (hote) => (/^\d+(\.\d+){3}$/.test(hote) ? hote.split(".").map(Number) : null);

/** Compare deux adresses : les adresses IP numériquement (192.168.1.9 avant 192.168.1.64), les noms comme du texte. */
export function comparerAdresses(a, b) {
  const x = octets(a), y = octets(b);
  if (x && y) { for (let i = 0; i < 4; i += 1) { if (x[i] !== y[i]) return x[i] - y[i]; } return 0; }
  if (x || y) return x ? -1 : 1;
  return sansAccents(a) < sansAccents(b) ? -1 : sansAccents(a) > sansAccents(b) ? 1 : 0;
}

/** Trie les lignes (règle 19) : `tri` = { colonne, sens } avec colonne « adresse », « appareil », « mac » ou « type » ;
 *  sans colonne = ordre d'origine (caméras en tête, puis par adresse). Les valeurs VIDES restent toujours en dernier. */
export function trierAppareils(lignes, tri = { colonne: "", sens: "" }) {
  const origine = (a, b) => rang(a) - rang(b) || comparerAdresses(a.hote, b.hote);
  const valeur = { appareil: libelleAppareil, mac: (l) => l.mac, type: (l) => l.type }[tri.colonne];
  const sens = tri.sens === "desc" ? -1 : 1;
  return [...lignes].sort((a, b) => {
    if (tri.colonne === "adresse") return comparerAdresses(a.hote, b.hote) * sens;
    if (!valeur) return origine(a, b);
    const x = sansAccents(valeur(a)), y = sansAccents(valeur(b));
    if (!x !== !y) return x ? -1 : 1;                                   // vide en dernier, quel que soit le sens
    return (x < y ? -1 : x > y ? 1 : 0) * sens || origine(a, b);
  });
}

/** Phrase du toast de résultat : « 5 appareils trouvés : 1 caméra ONVIF, 1 probable, 1 possible. » */
export function bilanRecherche(lignes) {
  const trouvees = lignes.filter((l) => !l.manuelle);
  if (!trouvees.length) return "Aucun appareil n'a répondu : ajoutez l'adresse de la caméra à la main.";
  const onvif = trouvees.filter((l) => l.onvif).length;
  const probables = trouvees.filter((l) => !l.onvif && l.camera === "oui").length;
  const possibles = trouvees.filter((l) => !l.onvif && l.camera === "possible").length;
  const detail = [onvif && `${onvif} caméra(s) ONVIF`, probables && `${probables} caméra(s) probable(s)`, possibles && `${possibles} possible(s)`].filter(Boolean);
  return `${trouvees.length} appareil(s) trouvé(s)${detail.length ? ` : ${detail.join(", ")}` : ", aucune caméra reconnue"}.`;
}

/** Fiche pré-remplie pour créer à la main la caméra d'une ligne non ONVIF : adresse, fabricant reconnu, et, si le fabricant
 *  est connu de Vigie, son port et son chemin RTSP habituels (saisie assistée, tout reste modifiable). */
export function ficheDepuisAppareil(l, fabricants = []) {
  const base = { ...ficheVide(), nom: l.marque ? `Caméra ${l.marque}` : `Caméra ${l.hote}`, hote: l.hote };
  // Le fabricant est repris tel que Vigie le connaît (« TP-Link » → « TP-Link Tapo ») quand un seul nom commence ainsi
  const proches = l.marque ? fabricants.filter((f) => sansAccents(f.nom).startsWith(sansAccents(l.marque))) : [];
  const fiche = appliquerFabricant(base, fabricants, proches.length === 1 ? proches[0].nom : l.marque || "", 554);
  if ((l.ports || []).includes(8554) && !(l.ports || []).includes(554)) fiche.port = 8554;
  return fiche;
}
