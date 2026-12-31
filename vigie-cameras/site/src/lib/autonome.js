// =============================================================================
// Vigie — « mode autonome » : la passerelle LOCALE du téléphone
// =============================================================================
// Pour un développeur WinDev : quand l'application Android n'a PAS de passerelle (cas de tout le monde à l'installation),
// le site embarqué appelle ce fichier au lieu d'un serveur. Il répond aux mêmes demandes que la passerelle
// (mêmes chemins, mêmes réponses), mais tout se passe SUR LE TÉLÉPHONE :
//   - les fiches des caméras sont gardées dans un fichier privé de l'application ;
//   - la recherche sur le réseau, le direct, le journal des images et le STOCKAGE (mémoire interne ou carte SD,
//     espace réservé, alerte) sont faits par l'application Android, appelée par la fonction `natif(nom, arguments)`.
// Ce fichier ne touche ni à l'écran ni au réseau : il est testé par tests/autonome.test.mjs avec un faux téléphone.
// =============================================================================
import REFERENCE_PASSERELLE from "./demoReference.js";
import { chercherPilotage, lireFlux } from "./onvifLocal.js";
import { VERSION } from "../version.js";

// ------------------------------------------------------------------ ce que le téléphone sait lire seul
// Protocoles lisibles SANS passerelle (les autres demandent un PC : webcam USB, fichier vidéo, RTMP, téléphone-caméra…)
export const PROTOCOLES_AUTONOMES = ["rtsp", "onvif", "hls", "mjpeg", "instantane", "url"];
const AVEC_HOTE = ["rtsp", "onvif", "hls", "mjpeg", "instantane"];
export const PILOTAGES_AUTONOMES = ["", "onvif"];

/** Listes de référence du formulaire, limitées à ce que le téléphone sait faire. */
export function referenceAutonome() {
  return {
    ...REFERENCE_PASSERELLE,
    protocoles: PROTOCOLES_AUTONOMES.map((code) => REFERENCE_PASSERELLE.protocoles.find((p) => p.code === code)).filter(Boolean)
      .map((p) => ({ ...p, aide: p.aide.replace(/[Ll]a passerelle/g, "Vigie") })),
    // Pilotage : le téléphone seul ne parle que la norme ONVIF (les interfaces propres aux marques demandent une passerelle)
    pilotages: (REFERENCE_PASSERELLE.pilotages || []).filter((p) => PILOTAGES_AUTONOMES.includes(p.code))
      .map((p) => ({ ...p })),
    detecteurs: {
      visages: { disponible: true, message: "" },
      plaques: { disponible: false, message: "La lecture des plaques demande une passerelle (PC du réseau) : indisponible en mode autonome." },
    },
  };
}

function erreur(message) { return new Error(message); }
function texte(valeur) { return String(valeur ?? "").normalize("NFD").replace(/[̀-ͯ]/g, "").toLowerCase(); }

// ------------------------------------------------------------------ fiches des caméras
/** Contrôle une fiche avant de l'enregistrer : lève une erreur en français si elle est incomplète. */
export function controler(fiche) {
  if (!fiche || !String(fiche.nom || "").trim()) throw erreur("Nom : champ obligatoire.");
  if (!PROTOCOLES_AUTONOMES.includes(fiche.protocole)) throw erreur("Ce type de caméra demande une passerelle (PC du réseau) : il n'est pas lisible par le téléphone seul.");
  if (AVEC_HOTE.includes(fiche.protocole) && !String(fiche.hote || "").trim()) throw erreur("Indiquez l'adresse de la caméra (ex. 192.168.1.64).");
  if (/[\s/@]/.test(String(fiche.hote || "").trim())) throw erreur("Adresse de la caméra incorrecte : seulement l'adresse IP ou le nom, sans « http:// » ni « / ».");
  const port = fiche.port === null || fiche.port === undefined || fiche.port === "" ? null : Number(fiche.port);
  if (port !== null && !(Number.isInteger(port) && port >= 1 && port <= 65535)) throw erreur("Le port doit être un nombre entre 1 et 65535.");
  if (fiche.protocole === "url" && !/^(rtsp|https?):\/\/[^/\s]+/i.test(String(fiche.url || "").trim())) {
    throw erreur("Adresse incorrecte : en mode autonome, elle doit commencer par rtsp://, http:// ou https://.");
  }
  if (!PILOTAGES_AUTONOMES.includes(fiche.pilotage || "")) throw erreur("Ce type de pilotage demande une passerelle (PC du réseau) : le téléphone seul ne pilote que par ONVIF.");
  if (fiche.pilotage && !AVEC_HOTE.includes(fiche.protocole)) throw erreur("Le pilotage demande une caméra jointe par son adresse sur le réseau (RTSP, ONVIF, HTTP).");
}

const portParDefaut = (protocole, securise) => ({ rtsp: 554, onvif: 80 }[protocole] || (securise ? 443 : 80));

/** Ce que l'écran du direct doit ouvrir pour cette fiche : { type, adresse, utilisateur, mot_de_passe }.
 *  `type` = "rtsp" (vidéo), "hls" (vidéo par fichiers), "mjpeg" (suite d'images) ou "image" (photo relue en boucle).
 *  L'adresse ne contient JAMAIS le mot de passe : il voyage à part. ONVIF est résolu avant (voir ouvrirDirect). */
export function sourceDirect(c) {
  let utilisateur = c.utilisateur || "";
  let motDePasse = c.mot_de_passe || "";
  if (c.protocole === "url") {
    const m = /^(rtsp|https?):\/\/(?:([^:@/]*)(?::([^@/]*))?@)?(.+)$/i.exec(String(c.url || "").trim());
    if (!m) throw erreur("Adresse incorrecte : en mode autonome, elle doit commencer par rtsp://, http:// ou https://.");
    // Identifiants collés dans l'adresse : ils en sont retirés (les champs du formulaire sont prioritaires)
    if (!utilisateur && m[2]) { utilisateur = decodeURIComponent(m[2]); motDePasse = decodeURIComponent(m[3] || ""); }
    const schema = m[1].toLowerCase();
    const type = schema === "rtsp" ? "rtsp" : (/\.m3u8(\?|$)/i.test(m[4]) ? "hls" : (/\.(jpe?g|png)(\?|$)/i.test(m[4]) ? "image" : "mjpeg"));
    return { type, adresse: `${schema}://${m[4]}`, utilisateur, mot_de_passe: motDePasse };
  }
  const hote = String(c.hote || "").trim();
  const port = c.port || portParDefaut(c.protocole, c.securise);
  const chemin = c.chemin ? (c.chemin.startsWith("/") ? c.chemin : `/${c.chemin}`) : "";
  if (c.protocole === "rtsp") return { type: "rtsp", adresse: `rtsp://${hote}:${port}${chemin}`, utilisateur, mot_de_passe: motDePasse };
  const type = { hls: "hls", mjpeg: "mjpeg", instantane: "image" }[c.protocole];
  if (!type) throw erreur("Ce type de caméra n'est pas lisible par le téléphone seul.");
  return { type, adresse: `${c.securise ? "https" : "http"}://${hote}:${port}${chemin}`, utilisateur, mot_de_passe: motDePasse };
}

/** Adresse AFFICHÉE d'une fiche (jamais de mot de passe), comme la passerelle. */
export function adresseAffichee(c) {
  if (c.protocole === "onvif") return `http://${c.utilisateur ? `${c.utilisateur}:••••@` : ""}${c.hote}:${c.port || 80}/onvif/device_service`;
  try {
    const s = sourceDirect(c);
    return s.utilisateur ? s.adresse.replace("://", `://${s.utilisateur}:••••@`) : s.adresse;
  } catch { return ""; }
}

const DIRECT_ARRETE = { etat: "arret", message: "", ips: 0, largeur: 0, hauteur: 0, visages: 0, plaques: [] };

/** Fiche rendue à l'écran : le mot de passe n'en sort jamais (seulement « a_mot_de_passe »). */
export function fichePublique(c) {
  const { mot_de_passe: _secret, ...fiche } = c;
  return { ...fiche, a_mot_de_passe: !!c.mot_de_passe, adresse: adresseAffichee(c), direct: DIRECT_ARRETE };
}

/** Garde d'une fiche reçue du formulaire les seuls champs connus (rien d'inattendu n'est enregistré). */
function nettoyer(corps, ancienne = {}) {
  const port = corps.port === null || corps.port === undefined || corps.port === "" ? null : Number(corps.port);
  return {
    nom: String(corps.nom).trim().slice(0, 80), emplacement: String(corps.emplacement || "").trim().slice(0, 120), protocole: corps.protocole,
    fabricant: String(corps.fabricant || "").trim().slice(0, 60), hote: String(corps.hote || "").trim(), port, chemin: String(corps.chemin || "").trim(),
    securise: !!corps.securise, utilisateur: String(corps.utilisateur || "").trim(),
    // null ou absent = « ne pas toucher au mot de passe enregistré »
    mot_de_passe: corps.mot_de_passe === null || corps.mot_de_passe === undefined ? (ancienne.mot_de_passe || "") : String(corps.mot_de_passe),
    url: String(corps.url || "").trim(), detecter_visages: !!corps.detecter_visages, detecter_plaques: false, surveillance: false,
    cadence: Number(corps.cadence) || 2,
    pilotage: corps.pilotage || "", pilotage_port: corps.pilotage && Number(corps.pilotage_port) ? Number(corps.pilotage_port) : null,
  };
}

// ------------------------------------------------------------------ journal des images
/** Journal filtré, trié (valeurs vides en dernier) puis paginé : mêmes paramètres et même réponse que la passerelle. */
export function filtrerJournal(toutes, parametres) {
  const type = parametres.get("type") || "";
  const camera = parametres.get("camera_id") || "";
  const recherche = texte(parametres.get("recherche") || "").trim();
  const colonne = { date: "date", camera: "camera_nom", type: "type", texte: "texte", region: "region", confiance: "confiance" }[parametres.get("tri")] || "date";
  const sens = parametres.get("sens") === "asc" ? 1 : -1;
  const taille = Math.max(1, Math.min(Number(parametres.get("taille")) || 50, 200));
  const page = Math.max(1, Number(parametres.get("page")) || 1);
  const lignes = toutes.filter((d) => (!type || d.type === type) && (!camera || String(d.camera_id) === camera)
    && (!recherche || texte(d.texte).includes(recherche) || texte(d.camera_nom).includes(recherche)));
  const vide = (d) => d[colonne] === "" || d[colonne] === null || d[colonne] === undefined;
  lignes.sort((a, b) => {
    if (vide(a) !== vide(b)) return vide(a) ? 1 : -1;                       // les valeurs vides restent toujours en dernier
    const x = typeof a[colonne] === "string" ? texte(a[colonne]) : a[colonne];
    const y = typeof b[colonne] === "string" ? texte(b[colonne]) : b[colonne];
    return (x < y ? -1 : x > y ? 1 : 0) * sens || b.id - a.id;
  });
  return { total: lignes.length, page, taille, lignes: lignes.slice((page - 1) * taille, page * taille) };
}

/** Le téléphone rend ses lignes sans les champs propres à la passerelle : on les complète (région vide, image présente). */
const ligneJournal = (d) => ({ region: "", confiance: null, texte: "", ...d, vignette: `${d.id}.jpg` });

// ------------------------------------------------------------------ recherche sur le réseau
/** Estime ce qu'est un appareil trouvé par le téléphone, d'après ses ports ouverts. Android ne donne pas les adresses MAC :
 *  le fabricant n'est donc pas reconnu ici (il l'est avec une passerelle). Rend { type, camera: "oui" | "possible" | "non" }. */
export function classerAppareil(ports = [], estRouteur = false) {
  if (estRouteur) return { type: "Routeur / box", camera: "non" };
  if (ports.includes(554) || ports.includes(8554)) return { type: "Caméra probable (flux RTSP ouvert)", camera: "oui" };
  if (ports.includes(37777)) return { type: "Caméra ou enregistreur Dahua (port 37777)", camera: "oui" };
  if (ports.includes(34567)) return { type: "Caméra ou enregistreur XMEye (port 34567)", camera: "oui" };
  if (ports.includes(8899)) return { type: "Caméra possible (port ONVIF 8899)", camera: "possible" };
  if (ports.some((p) => [80, 8000, 8080].includes(p))) return { type: "Appareil avec une page web (caméra possible)", camera: "possible" };
  return { type: "Appareil allumé (aucun service de caméra ouvert)", camera: "non" };
}

/** Réponse du téléphone → réponse « /reseau/sonder » de la passerelle (une ligne par appareil, triée par adresse). */
export function assemblerRecherche(r) {
  const dernier = (ip) => Number(String(ip).split(".").pop());
  const appareils = (r.appareils || []).filter((a) => a.ip !== r.ip_locale).map((a) => ({
    ip: a.ip, mac: "", mac_aleatoire: false, fabricant: "", marque: "", nom: "", ports: a.ports || [], ...classerAppareil(a.ports || [], a.ip === r.routeur),
  })).sort((a, b) => dernier(a.ip) - dernier(b.ip));
  return { reseau: r.reseau || "", ip_locale: r.ip_locale || "", routeur: r.routeur || "", liste_complete: false, appareils };
}

// ------------------------------------------------------------------ stockage
export const SI_PLEIN = ["effacer_anciennes", "arreter"];

/** Contrôle les réglages du stockage saisis à l'écran ; rend les valeurs prêtes pour le téléphone. Erreur en français sinon. */
export function controlerStockage(corps, etat) {
  const r = {};
  if (corps.emplacement !== undefined) {
    const e = (etat.emplacements || []).find((x) => x.code === corps.emplacement);
    if (!e) throw erreur("Emplacement inconnu : choisissez la mémoire interne ou la carte SD.");
    if (!e.disponible) throw erreur("La carte SD est absente ou illisible : insérez-la, ou choisissez la mémoire interne.");
    r.emplacement = e.code;
  }
  if (corps.quota_mo !== undefined) {
    const q = Number(corps.quota_mo);
    if (!(Number.isFinite(q) && q >= 50)) throw erreur("Espace réservé à Vigie : 50 Mo au minimum.");
    if (q > 1024 * 1024) throw erreur("Espace réservé à Vigie : 1 To au maximum.");
    r.quota_mo = Math.round(q);
  }
  if (corps.seuil_pct !== undefined) {
    const s = Number(corps.seuil_pct);
    if (!(Number.isInteger(s) && s >= 1 && s <= 50)) throw erreur("Seuil d'alerte : un nombre entier entre 1 et 50 %.");
    r.seuil_pct = s;
  }
  if (corps.si_plein !== undefined) {
    if (!SI_PLEIN.includes(corps.si_plein)) throw erreur("Choisissez ce que fait Vigie quand l'espace est plein.");
    r.si_plein = corps.si_plein;
  }
  if (corps.retention_jours !== undefined) {
    const j = Number(corps.retention_jours);
    if (!(Number.isInteger(j) && j >= 0 && j <= 3650)) throw erreur("Durée de conservation : entre 0 et 3650 jours (0 = tout garder).");
    r.retention_jours = j;
  }
  return r;
}

// ------------------------------------------------------------------ la passerelle locale
/** Fabrique la passerelle locale. `natif(nom, arguments)` appelle l'application Android et rend une promesse.
 *  Les fiches sont lues une fois dans le fichier privé de l'application, puis gardées en mémoire. */
export function creerPasserelleLocale(natif) {
  let donnees = null;                                     // { cameras: [...], prochain: n }
  let rechercheEnCours = null;                            // une seule recherche à la fois (la fenêtre en demande deux d'un coup)

  async function lire() {
    if (!donnees) {
      let lu = {};
      try { lu = JSON.parse((await natif("donnees.lire")).texte || "{}"); } catch { lu = {}; }
      donnees = { cameras: Array.isArray(lu.cameras) ? lu.cameras : [], prochain: Number(lu.prochain) || 1 };
    }
    return donnees;
  }
  const ecrire = () => natif("donnees.ecrire", { texte: JSON.stringify(donnees) });
  const http = (demande) => natif("http", demande);

  async function camera(id) {
    const c = (await lire()).cameras.find((x) => x.id === Number(id));
    if (!c) throw erreur("Cette caméra n'existe plus.");
    return c;
  }

  /** Prépare le pilotage ONVIF d'une fiche : { port, service, jeton, positions }. Le port de la fiche est essayé seul ;
   *  sans port, celui de la fiche ONVIF, sinon les ports usuels en parallèle. Le résultat est gardé pour les ouvertures suivantes. */
  const pilotagesPrets = new Map();                       // clé « hôte|port|utilisateur » → préparation
  async function preparer(c) {
    const port = c.pilotage_port || (c.protocole === "onvif" ? (c.port || 80) : null);
    const cle = `${c.hote}|${port || ""}|${c.utilisateur || ""}`;
    if (!pilotagesPrets.has(cle)) pilotagesPrets.set(cle, await chercherPilotage(http, c.hote, port, c.utilisateur, c.mot_de_passe));
    return pilotagesPrets.get(cle);
  }

  /** Ouvre le direct d'une fiche (enregistrée ou à l'essai). ONVIF : la caméra est d'abord interrogée pour connaître son flux. */
  async function ouvrirDirect(c) {
    let source;
    // Pilotage : préparé EN MÊME TEMPS que la lecture du flux ; s'il échoue, le direct s'ouvre quand même, sans les flèches
    const pilotage = c.pilotage === "onvif" ? preparer(c).catch((e) => ({ erreur: e.message })) : Promise.resolve(null);
    if (c.protocole === "onvif") {
      const flux = await lireFlux(http, c.hote, c.port || 80, c.utilisateur, c.mot_de_passe);
      const p = flux.profils[0];
      source = { type: "rtsp", adresse: `${p.protocole}://${p.hote}:${p.port}${p.chemin}`, utilisateur: c.utilisateur || "", mot_de_passe: c.mot_de_passe || "" };
    } else {
      source = sourceDirect(c);
    }
    const p = await pilotage;
    await natif("direct.ouvrir", { camera_id: c.id || 0, nom: c.nom, detecter_visages: !!c.detecter_visages, ...source,
      ...(p && !p.erreur ? { pilotage_service: p.service, pilotage_jeton: p.jeton, pilotage_positions: p.positions } : {}) });
    return { ouvert: true, adresse: adresseAffichee(c), ...(p && p.erreur ? { avertissement: `Direct ouvert sans pilotage : ${p.erreur}` } : {}) };
  }

  function chercher() {
    if (!rechercheEnCours) {
      rechercheEnCours = natif("reseau.chercher").finally(() => { setTimeout(() => { rechercheEnCours = null; }, 2000); });
    }
    return rechercheEnCours;
  }

  const journal = async () => ((await natif("journal.lister")).lignes || []).map(ligneJournal);

  function compter(lignes, depuis) {
    const compte = { visage: 0, plaque: 0, capture: 0 };
    lignes.filter((d) => !depuis || d.date >= depuis).forEach((d) => { if (d.type in compte) compte[d.type] += 1; });
    return compte;
  }

  /** Répond à une demande du site : mêmes chemins et mêmes réponses que la passerelle. */
  return async function appelAutonome(chemin, { methode = "GET", corps } = {}) {
    const [route, requete = ""] = chemin.split("?");
    const parametres = new URLSearchParams(requete);
    let r;

    // --- accès : pas de mot de passe, le téléphone est déjà protégé par son verrouillage ---
    if (route === "/etat") return { initialise: true };
    if (route === "/version") return { application: "vigie", version: VERSION };
    if (route === "/initialiser" || route === "/connexion") return { jeton: "local" };
    if (route === "/deconnexion") return { ok: true };
    if (route === "/billet") return { billet: "local" };
    if (route === "/reference") return referenceAutonome();

    // --- caméras ---
    if (route === "/cameras" && methode === "GET") return (await lire()).cameras.map(fichePublique);
    if (route === "/cameras" && methode === "POST") {
      controler(corps);
      const d = await lire();
      const c = { id: d.prochain, ...nettoyer(corps) };
      d.prochain += 1;
      d.cameras.push(c);
      await ecrire();
      return fichePublique(c);
    }
    if (route === "/cameras/tester") {
      controler({ ...corps, nom: corps.nom || "Essai" });
      // En modification, un mot de passe laissé vide = celui déjà enregistré
      const ancienne = corps.id ? await camera(corps.id).catch(() => ({})) : {};
      return ouvrirDirect({ ...nettoyer({ ...corps, nom: corps.nom || "Essai" }, ancienne), id: corps.id || 0 });
    }
    if (route === "/pilotage/essayer") {
      // « Essayer Le Pilotage » : interroge la caméra SANS la faire bouger ; rend le port trouvé et le nombre de positions
      controler({ ...corps, nom: corps.nom || "Essai" });
      if (!corps.pilotage) throw erreur("Choisissez d'abord un type de pilotage.");
      const ancienne = corps.id ? await camera(corps.id).catch(() => ({})) : {};
      const c = nettoyer({ ...corps, nom: corps.nom || "Essai" }, ancienne);
      pilotagesPrets.clear();                              // un essai repart toujours de zéro (mot de passe peut-être corrigé)
      const p = await preparer(c);
      return { port: p.port, positions: p.positions.length };
    }
    if ((r = route.match(/^\/cameras\/(\d+)\/ouvrir$/))) return ouvrirDirect(await camera(r[1]));
    if ((r = route.match(/^\/cameras\/(\d+)\/etat$/))) { await camera(r[1]); return DIRECT_ARRETE; }
    if ((r = route.match(/^\/cameras\/(\d+)$/))) {
      const c = await camera(r[1]);
      if (methode === "DELETE") {
        donnees.cameras = donnees.cameras.filter((x) => x !== c);
        await ecrire();
        return { ok: true };
      }
      controler(corps);
      pilotagesPrets.clear();                              // adresse ou identifiants peut-être changés
      Object.assign(c, nettoyer(corps, c));
      await ecrire();
      return fichePublique(c);
    }

    // --- recherche sur le réseau (faite par le téléphone : ONVIF + essai des ports de caméra) ---
    if (route === "/onvif/decouvrir") return { cameras: (await chercher()).onvif || [] };
    if (route === "/reseau/sonder") return assemblerRecherche(await chercher());
    if (route === "/onvif/flux") return lireFlux(http, corps.hote, corps.port || 80, corps.utilisateur, corps.mot_de_passe);

    // --- journal des images gardées ---
    if (route === "/detections" && methode === "GET") return filtrerJournal(await journal(), parametres);
    if (route === "/detections" && methode === "DELETE") return natif("journal.vider");
    if ((r = route.match(/^\/detections\/(\d+)$/)) && methode === "DELETE") return natif("journal.supprimer", { id: Number(r[1]) });

    // --- stockage : emplacement (mémoire interne ou carte SD), espace réservé, alerte ---
    if (route === "/stockage" && methode === "GET") return natif("stockage.etat");
    if (route === "/stockage" && methode === "PUT") return natif("stockage.regler", controlerStockage(corps, await natif("stockage.etat")));
    if (route === "/stockage/vider") return natif("journal.vider");

    // --- compteurs de l'accueil et réglages ---
    if (route === "/resume") {
      const [d, lignes, stockage] = await Promise.all([lire(), journal(), natif("stockage.etat")]);
      // (date du jour à l'heure du téléphone, au format du journal : AAAA-MM-JJ)
      const j = new Date();
      const jour = `${j.getFullYear()}-${String(j.getMonth() + 1).padStart(2, "0")}-${String(j.getDate()).padStart(2, "0")}`;
      return { cameras: d.cameras.length, en_direct: 0, aujourd_hui: compter(lignes, jour), total: compter(lignes, ""), stockage };
    }
    if (route === "/reglages") {
      let effacees = 0;
      if (methode === "PUT") effacees = (await natif("stockage.regler", controlerStockage({ retention_jours: corps.retention_jours }, {}))).effacees || 0;
      const s = await natif("stockage.etat");
      return { retention_jours: s.retention_jours, version: VERSION, detecteurs: referenceAutonome().detecteurs, effacees };
    }
    throw erreur("Cette fonction demande une passerelle (PC du réseau) : elle n'existe pas en mode autonome.");
  };
}
