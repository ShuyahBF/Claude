// =============================================================================
// Vigie — logique PURE du formulaire d'une caméra (testée dans tests/formulaire.test.mjs)
// =============================================================================

/** Protocoles de flux qui ont une adresse de caméra sur le réseau : les seuls que l'on peut piloter (comme pilotage.py). */
export const PROTOCOLES_PILOTABLES = ["rtsp", "rtsps", "onvif", "mjpeg", "instantane", "hls"];

/** Fiche vide d'une nouvelle caméra. */
export function ficheVide() {
  return {
    nom: "", emplacement: "", protocole: "rtsp", fabricant: "", hote: "", port: 554, chemin: "", securise: false,
    utilisateur: "", mot_de_passe: "", url: "", detecter_visages: true, detecter_plaques: true, surveillance: false, cadence: 2,
    pilotage: "", pilotage_port: "",
  };
}

/** Compare deux textes sans accents ni majuscules. */
export function sansAccents(texte) {
  return (texte || "").normalize("NFD").replace(/[̀-ͯ]/g, "").toLowerCase().trim();
}

/** Fabricant connu correspondant à la saisie (nom exact, sans accents ni majuscules), ou null. */
export function fabricantConnu(fabricants, saisie) {
  const cherche = sansAccents(saisie);
  return cherche ? fabricants.find((f) => sansAccents(f.nom) === cherche) || null : null;
}

/** Saisie assistée, jamais bloquée : choisir un fabricant connu pré-remplit le port et le chemin, SANS écraser ce que
 *  l'utilisateur a saisi lui-même. Un champ est « libre » s'il est vide ou s'il contient encore une valeur proposée
 *  (le port par défaut du protocole, ou le chemin d'un autre fabricant). Rend la nouvelle fiche. */
export function appliquerFabricant(fiche, fabricants, saisie, portParDefaut, pilotagesPermis = null) {
  const suivante = { ...fiche, fabricant: saisie };
  const connu = fabricantConnu(fabricants, saisie);
  if (!connu || !["rtsp", "rtsps"].includes(fiche.protocole)) return suivante;
  const cheminsProposes = fabricants.flatMap((f) => [f.principal, f.secondaire]);
  const portsProposes = [portParDefaut, ...fabricants.map((f) => f.port)];
  if (!fiche.chemin || cheminsProposes.includes(fiche.chemin)) suivante.chemin = connu.principal;
  if (!fiche.port || portsProposes.includes(Number(fiche.port))) suivante.port = connu.port;
  // Pilotage : le type conseillé pour la marque n'est proposé que si rien n'a encore été choisi (jamais écrasé).
  // `pilotagesPermis` (facultatif) : types offerts par l'écran (le téléphone seul ne connaît que ONVIF).
  if (!fiche.pilotage && connu.pilotage && (!pilotagesPermis || pilotagesPermis.includes(connu.pilotage))) suivante.pilotage = connu.pilotage;
  return suivante;
}

/** Conseil affiché sous le champ « Fabricant » pour une marque qui ne se lit pas comme une caméra ordinaire (Tuya, Ring,
 *  Nest, Xiaomi…) : même règle que la passerelle (catalogue.conseil_pour) — le mot reconnu doit COMMENCER un mot de la saisie,
 *  pour que « ring » ne soit pas vu dans « Monitoring ». Rend le texte, ou "" . */
export function conseilPour(conseils, saisie) {
  const m = (saisie || "").trim().toLowerCase();
  if (!m) return "";
  const trouve = (conseils || []).find((c) => c.mots.some((mot) => m === mot || m.startsWith(`${mot} `) || ` ${m}`.includes(` ${mot}`)));
  return trouve ? trouve.texte : "";
}

/** Changer de protocole propose son port par défaut si le port était vide ou était celui de l'ancien protocole. */
export function appliquerProtocole(fiche, protocoles, code) {
  const ancien = protocoles.find((p) => p.code === fiche.protocole);
  const nouveau = protocoles.find((p) => p.code === code);
  const suivante = { ...fiche, protocole: code };
  if (!fiche.port || (ancien && Number(fiche.port) === ancien.port)) suivante.port = nouveau && nouveau.port ? nouveau.port : "";
  return suivante;
}

/** Ce qui part à la passerelle : nombres convertis, et mot de passe « null » (= ne pas y toucher) quand, en modification,
 *  le champ est laissé vide alors qu'un mot de passe est déjà enregistré. */
export function fichePourEnvoi(fiche, motDePasseDejaEnregistre = false) {
  // Téléphone : aucune adresse, aucun chemin, aucun identifiant (le code de liaison est créé par la passerelle)
  const telephone = fiche.protocole === "telephone";
  const port = fiche.port === "" || fiche.port === null || fiche.port === undefined ? null : Number(fiche.port);
  return {
    nom: fiche.nom.trim(), emplacement: (fiche.emplacement || "").trim(), protocole: fiche.protocole,
    // Le fabricant ne sert qu'aux flux RTSP : il n'est pas gardé pour une webcam, un fichier…
    fabricant: ["rtsp", "rtsps"].includes(fiche.protocole) ? (fiche.fabricant || "").trim() : "",
    hote: telephone ? "" : (fiche.hote || "").trim(), port: telephone ? null : port, chemin: telephone ? "" : (fiche.chemin || "").trim(), securise: !!fiche.securise && !telephone,
    utilisateur: telephone ? "" : (fiche.utilisateur || "").trim(),
    mot_de_passe: telephone ? null : (fiche.mot_de_passe ? fiche.mot_de_passe : (motDePasseDejaEnregistre ? null : "")),
    url: telephone ? "" : (fiche.url || "").trim(), detecter_visages: !!fiche.detecter_visages, detecter_plaques: !!fiche.detecter_plaques,
    surveillance: !!fiche.surveillance, cadence: Number(fiche.cadence) || 2,
    // Pilotage : seulement pour une caméra jointe par son adresse ; port vide = port habituel du type (ou cherché, ONVIF)
    pilotage: PROTOCOLES_PILOTABLES.includes(fiche.protocole) ? (fiche.pilotage || "") : "",
    pilotage_port: PROTOCOLES_PILOTABLES.includes(fiche.protocole) && fiche.pilotage && fiche.pilotage_port !== "" && fiche.pilotage_port !== null && fiche.pilotage_port !== undefined
      ? Number(fiche.pilotage_port) : null,
  };
}

/** Date ISO de la passerelle → « 10/12/2026 08:15:42 » (heure du téléphone ou du PC qui affiche). */
export function dateLisible(iso) {
  const d = new Date(iso);
  return Number.isNaN(d.getTime()) ? "" : d.toLocaleString("fr-FR", { day: "2-digit", month: "2-digit", year: "numeric", hour: "2-digit", minute: "2-digit", second: "2-digit" });
}

/** Sens suivant d'une colonne triable : 1er clic croissant, 2e décroissant, 3e retour à l'ordre d'origine (règle 19). */
export function triSuivant(tri, colonne) {
  if (tri.colonne !== colonne) return { colonne, sens: "asc" };
  if (tri.sens === "asc") return { colonne, sens: "desc" };
  return { colonne: "", sens: "" };
}
