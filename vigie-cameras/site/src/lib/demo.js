// =============================================================================
// Vigie — « mode découverte » : la passerelle SIMULÉE dans le site (données fictives)
// =============================================================================
// Pour un développeur WinDev : c'est un « jeu d'essai » en mémoire. Quand l'application Android n'a pas encore
// l'adresse de la passerelle, elle affiche cette version du site : tous les écrans fonctionnent avec de fausses
// caméras et un faux journal, pour découvrir l'interface et régler les paramètres AVANT toute connexion.
// Rien n'est envoyé sur le réseau et rien n'est gardé : tout repart de zéro à chaque ouverture.
// Les réponses ont EXACTEMENT la forme de celles de la passerelle (voir passerelle/serveur.py).
// Fichier sans dépendance au navigateur : testé par tests/demo.test.mjs.
// =============================================================================
import REFERENCE from "./demoReference.js";

const VERSION_DEMO = "découverte";

import { imageDemo } from "./demoImages.js";

// ------------------------------------------------------------------ jeu d'essai
const maintenant = Date.now();
const il_y_a = (minutes) => new Date(maintenant - minutes * 60000).toISOString().slice(0, 19);

/** Fabrique l'état initial : 3 caméras d'exemple et un journal de 28 détections réparties sur la journée. */
export function etatInitial() {
  const cameras = [
    { id: 1, nom: "Portail Principal", emplacement: "Entrée nord", protocole: "rtsp", fabricant: "Hikvision", hote: "192.0.2.64", port: 554,
      chemin: "/Streaming/Channels/101", securise: false, utilisateur: "admin", mot_de_passe: "x", url: "", detecter_visages: true, detecter_plaques: true, surveillance: true, cadence: 2, pilotage: "onvif", pilotage_port: 80 },
    { id: 2, nom: "Parking", emplacement: "Cour arrière", protocole: "onvif", fabricant: "", hote: "192.0.2.70", port: 80,
      chemin: "", securise: false, utilisateur: "admin", mot_de_passe: "x", url: "", detecter_visages: false, detecter_plaques: true, surveillance: false, cadence: 5 },
    { id: 3, nom: "Téléphone Du Salon", emplacement: "Salon", protocole: "telephone", fabricant: "", hote: "", port: null,
      chemin: "", securise: false, utilisateur: "", mot_de_passe: "exemple", url: "", detecter_visages: true, detecter_plaques: false, surveillance: false, cadence: 2 },
  ];
  const plaques = ["AB-123-CD", "7788 KB 01", "11 JK 4521", "ZX-908-QP", "5AU5341", "BF 2210 A"];
  const detections = [];
  for (let i = 0; i < 28; i += 1) {
    const plaque = i % 3 !== 0;
    const camera = plaque ? cameras[i % 2] : cameras[i % 3 === 0 && i % 2 ? 2 : 0];
    detections.push({
      id: i + 1, camera_id: camera.id, camera_nom: camera.nom, type: plaque ? "plaque" : "visage",
      texte: plaque ? plaques[i % plaques.length] : (i % 2 ? "2 visages" : "1 visage"), region: plaque ? ["Burkina Faso", "Côte d'Ivoire", "Mali"][i % 3] : "",
      confiance: Math.round((0.62 + ((i * 37) % 38) / 100) * 1000) / 1000, date: il_y_a(i * 23 + 4), vignette: `demo-${i + 1}.jpg`,
    });
  }
  return { cameras, detections, retention: 30, prochain: 4 };
}

const etat = etatInitial();

// Appareils d'EXEMPLE de la recherche sur le réseau. Tout est FICTIF et marqué comme tel (`fictif: true`) :
//   - adresses 192.0.2.x : plage réservée à la documentation, qui n'existe sur AUCUN réseau réel (192.168.1.64, utilisée
//     avant, est l'adresse d'usine des caméras Hikvision : elle pouvait tomber sur un vrai appareil de l'utilisateur) ;
//   - adresses MAC 00-00-5E-00-53-xx : plage réservée à la documentation elle aussi.
export const APPAREILS_FICTIFS = [
  { ip: "192.0.2.64", mac: "00-00-5E-00-53-64", mac_aleatoire: false, fabricant: "Hangzhou Hikvision Digital Technology Co.,Ltd.", marque: "Hikvision", nom: "", ports: [80, 554], type: "Caméra Hikvision (flux RTSP ouvert)", camera: "oui", fictif: true },
  { ip: "192.0.2.70", mac: "00-00-5E-00-53-70", mac_aleatoire: false, fabricant: "Zhejiang Dahua Technology Co., Ltd.", marque: "Dahua", nom: "", ports: [80, 554, 37777], type: "Caméra Dahua (flux RTSP ouvert)", camera: "oui", fictif: true },
  { ip: "192.0.2.65", mac: "00-00-5E-00-53-65", mac_aleatoire: false, fabricant: "XIAOMI Electronics,CO.,LTD", marque: "Xiaomi", nom: "", ports: [], type: "Appareil Xiaomi (caméra possible)", camera: "possible", fictif: true },
  { ip: "192.0.2.74", mac: "AA-00-5E-00-53-74", mac_aleatoire: true, fabricant: "", marque: "", nom: "", ports: [], type: "Téléphone / tablette (adresse MAC privée)", camera: "non", fictif: true },
  { ip: "192.0.2.254", mac: "00-00-5E-00-53-FE", mac_aleatoire: false, fabricant: "", marque: "", nom: "box.exemple", ports: [80, 443], type: "Routeur / box", camera: "non", fictif: true },
];
export const CAMERAS_ONVIF_FICTIVES = [
  { hote: "192.0.2.64", port: 80, nom: "Caméra Hikvision", materiel: "DS-2CD2143", fictif: true },
  { hote: "192.0.2.70", port: 80, nom: "Caméra Dahua", materiel: "IPC-HFW2431", fictif: true },
];

function texte(valeur) { return (valeur || "").normalize("NFD").replace(/[̀-ͯ]/g, "").toLowerCase(); }

/** Adresse affichée d'une fiche (jamais de mot de passe), comme la passerelle. */
function adresse(c) {
  if (c.protocole === "telephone") return "Téléphone (application Vigie)";
  if (c.protocole === "tuya") return `Tuya (appareil ${String(c.chemin || "").slice(0, 4)}…${String(c.chemin || "").slice(-4)})`;
  if (c.protocole === "usb") return `Webcam n° ${c.chemin || 0}`;
  if (c.protocole === "fichier") return c.chemin;
  if (c.protocole === "url") return c.url;
  const schema = c.protocole === "onvif" ? "http" : c.protocole;
  return `${schema}://${c.utilisateur ? `${c.utilisateur}:••••@` : ""}${c.hote}${c.port ? `:${c.port}` : ""}${c.protocole === "onvif" ? "/onvif/device_service" : (c.chemin || "")}`;
}

/** État du direct d'une caméra : les caméras du jeu d'essai sont « en direct » (sauf le téléphone, qui attend son application). */
function direct(c) {
  if (c.protocole === "telephone") return { etat: "erreur", message: "Mode découverte : aucun téléphone n'est relié.", ips: 0, largeur: 0, hauteur: 0, visages: 0, plaques: [] };
  return { etat: "en_direct", message: "", ips: 12.4, largeur: 1280, hauteur: 720, visages: c.detecter_visages ? 1 : 0, plaques: c.detecter_plaques ? ["AB-123-CD"] : [] };
}

function fichePublique(c) {
  const { mot_de_passe: _secret, ...fiche } = c;
  return { ...fiche, a_mot_de_passe: !!c.mot_de_passe, adresse: adresse(c), direct: direct(c) };
}

function erreur(message) { return Object.assign(new Error(message), { demo: true }); }

function cameraOuErreur(id) {
  const c = etat.cameras.find((x) => x.id === Number(id));
  if (!c) throw erreur("Cette caméra n'existe plus.");
  return c;
}

function controler(fiche) {
  if (!fiche.nom || !fiche.nom.trim()) throw erreur("Nom : champ obligatoire.");
  if (["rtsp", "rtsps", "mjpeg", "instantane", "hls", "rtmp", "onvif"].includes(fiche.protocole) && !(fiche.hote || "").trim()) throw erreur("Indiquez l'adresse de la caméra (ex. 192.168.1.64).");
}

/** Journal filtré, trié (vides en dernier) puis paginé, comme la passerelle. */
export function listerDetections(parametres) {
  const type = parametres.get("type") || "";
  const camera = parametres.get("camera_id") || "";
  const recherche = texte(parametres.get("recherche") || "").trim();
  const colonne = { date: "date", camera: "camera_nom", type: "type", texte: "texte", region: "region", confiance: "confiance" }[parametres.get("tri")] || "date";
  const sens = parametres.get("sens") === "asc" ? 1 : -1;
  const taille = Math.max(1, Math.min(Number(parametres.get("taille")) || 50, 200));
  const page = Math.max(1, Number(parametres.get("page")) || 1);
  let lignes = etat.detections.filter((d) => (!type || d.type === type) && (!camera || String(d.camera_id) === camera)
    && (!recherche || texte(d.texte).includes(recherche) || texte(d.camera_nom).includes(recherche)));
  const vide = (d) => d[colonne] === "" || d[colonne] === null || d[colonne] === undefined;
  lignes = [...lignes].sort((a, b) => {
    if (vide(a) !== vide(b)) return vide(a) ? 1 : -1;                       // les valeurs vides restent toujours en dernier
    const x = typeof a[colonne] === "string" ? texte(a[colonne]) : a[colonne];
    const y = typeof b[colonne] === "string" ? texte(b[colonne]) : b[colonne];
    return (x < y ? -1 : x > y ? 1 : 0) * sens || b.id - a.id;
  });
  return { total: lignes.length, page, taille, lignes: lignes.slice((page - 1) * taille, page * taille) };
}

function compter(depuis) {
  const compte = { visage: 0, plaque: 0 };
  etat.detections.filter((d) => !depuis || d.date >= depuis).forEach((d) => { compte[d.type] += 1; });
  return compte;
}

/** Remplace la passerelle : mêmes chemins, mêmes réponses (en mémoire). Lève une Error française comme le ferait un refus. */
export async function appelDemo(chemin, { methode = "GET", corps } = {}) {
  const [route, requete = ""] = chemin.split("?");
  const parametres = new URLSearchParams(requete);
  const m = (motif) => route.match(motif);
  let r;

  if (route === "/etat") return { initialise: true };
  if (route === "/version") return { application: "vigie", version: VERSION_DEMO };
  if (route === "/initialiser" || route === "/connexion") return { jeton: "demo" };
  if (route === "/deconnexion" || route === "/mot-de-passe") return { ok: true };
  if (route === "/billet") return { billet: "demo" };
  if (route === "/reference") return REFERENCE;
  if (route === "/resume") {
    return { cameras: etat.cameras.length, en_direct: etat.cameras.filter((c) => direct(c).etat === "en_direct").length,
      aujourd_hui: compter(new Date(maintenant).toISOString().slice(0, 10)), total: compter("") };
  }
  if (route === "/reglages") {
    if (methode === "PUT") etat.retention = Number(corps.retention_jours);
    return { retention_jours: etat.retention, version: VERSION_DEMO, detecteurs: REFERENCE.detecteurs };
  }
  if (route === "/cameras" && methode === "GET") return etat.cameras.map(fichePublique);
  if (route === "/cameras" && methode === "POST") {
    controler(corps);
    const c = { ...corps, id: etat.prochain, mot_de_passe: corps.protocole === "telephone" ? "nouveau-code-de-demonstration" : corps.mot_de_passe || "" };
    etat.prochain += 1;
    etat.cameras.push(c);
    return fichePublique(c);
  }
  if (route === "/cameras/tester") {
    controler(corps);
    return { largeur: 1280, hauteur: 720, adresse: adresse(corps), image: imageDemo("scene") };
  }
  if ((r = m(/^\/cameras\/(\d+)\/liaison(\/renouveler)?$/))) {
    const c = cameraOuErreur(r[1]);
    if (c.protocole !== "telephone") throw erreur("Cette caméra n'est pas un téléphone.");
    if (r[2]) c.mot_de_passe = `code-de-demonstration-${etat.prochain}`;
    return { code: `${c.id}.${c.mot_de_passe}` };
  }
  // Pilotage : en découverte, les ordres sont acceptés sans rien faire (aucune caméra réelle), avec deux positions d'exemple
  if ((r = m(/^\/cameras\/(\d+)\/pilotage$/))) {
    const c = cameraOuErreur(r[1]);
    if (methode === "GET") return { type: c.pilotage || "", positions: c.pilotage ? [{ jeton: "1", nom: "Portail" }, { jeton: "2", nom: "Parking" }] : [] };
    if (!["bouger", "arreter", "aller"].includes(corps.action)) throw erreur("Ordre de pilotage inconnu.");
    return { ok: true };
  }
  if (route === "/pilotage/essayer") {
    if (!corps.pilotage) throw erreur("Choisissez d'abord un type de pilotage.");
    return { port: corps.pilotage_port || (REFERENCE.pilotages.find((p) => p.code === corps.pilotage) || {}).port || 80, positions: 2 };
  }
  if ((r = m(/^\/cameras\/(\d+)\/etat$/))) return direct(cameraOuErreur(r[1]));
  if ((r = m(/^\/cameras\/(\d+)$/))) {
    const c = cameraOuErreur(r[1]);
    if (methode === "DELETE") { etat.cameras = etat.cameras.filter((x) => x !== c); return { ok: true }; }
    controler(corps);
    Object.assign(c, corps, { id: c.id, mot_de_passe: corps.mot_de_passe === null || corps.mot_de_passe === undefined ? c.mot_de_passe : corps.mot_de_passe });
    return fichePublique(c);
  }
  if (route === "/onvif/decouvrir") return { cameras: CAMERAS_ONVIF_FICTIVES };
  if (route === "/reseau/sonder") return { reseau: "192.0.2.0/24", ip_locale: "192.0.2.10", routeur: "192.0.2.254", liste_complete: true, fictif: true, appareils: APPAREILS_FICTIFS };
  if (route === "/onvif/flux") {
    return { fabricant: "Hikvision", modele: "DS-2CD2143", profils: [
      { nom: "Flux principal", largeur: 2560, hauteur: 1440, codec: "H264", protocole: "rtsp", hote: corps.hote, port: 554, chemin: "/Streaming/Channels/101" },
      { nom: "Flux secondaire", largeur: 640, hauteur: 360, codec: "H264", protocole: "rtsp", hote: corps.hote, port: 554, chemin: "/Streaming/Channels/102" }] };
  }
  if (route === "/detections" && methode === "GET") return listerDetections(parametres);
  if (route === "/detections" && methode === "DELETE") { const n = etat.detections.length; etat.detections = []; return { effacees: n }; }
  if ((r = m(/^\/detections\/(\d+)$/)) && methode === "DELETE") { etat.detections = etat.detections.filter((d) => d.id !== Number(r[1])); return { ok: true }; }
  throw erreur("Cette fonction n'existe pas en mode découverte.");
}
