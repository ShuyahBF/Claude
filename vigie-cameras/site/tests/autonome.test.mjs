// Tests du MODE AUTONOME (passerelle locale du téléphone) : un FAUX téléphone remplace l'application Android.
// Lancement : node tests/autonome.test.mjs
import assert from "node:assert/strict";
import { PROTOCOLES_AUTONOMES, adresseAffichee, assemblerRecherche, classerAppareil, controlerStockage, creerPasserelleLocale, filtrerJournal, referenceAutonome, sourceDirect } from "../src/lib/autonome.js";
import { decomposerFlux, enteteSecurite, lireAdresseMedia, lireAdressePilotage, lireErreur, lireJetonPilotable, lirePositions, lireProfils } from "../src/lib/onvifLocal.js";
import { niveauLisible, octetsLisibles, quotaEnMo, quotaPourSaisie } from "../src/lib/stockage.js";

// ------------------------------------------------------------------ faux téléphone
function fauxTelephone() {
  const t = { fichier: "", appels: [], journal: [], reglages: { emplacement: "interne", quota_mo: 500, seuil_pct: 10, si_plein: "effacer_anciennes", retention_jours: 30 }, http: null };
  const etat = () => ({ ...t.reglages, emplacements: [{ code: "interne", nom: "Mémoire interne", disponible: true, total: 64e9, libre: 20e9 }, { code: "sd", nom: "Carte SD", disponible: false, total: 0, libre: 0 }],
    utilise: 1000, fichiers: t.journal.length, capacite: 500 * 1048576, restant: 500 * 1048576 - 1000, restant_pct: 99, niveau: "ok" });
  t.natif = async (nom, args = {}) => {
    t.appels.push([nom, args]);
    if (nom === "donnees.lire") return { texte: t.fichier };
    if (nom === "donnees.ecrire") { t.fichier = args.texte; return { ok: true }; }
    if (nom === "direct.ouvrir") return { ouvert: true };
    if (nom === "journal.lister") return { lignes: t.journal };
    if (nom === "journal.vider") { const n = t.journal.length; t.journal = []; return { effacees: n }; }
    if (nom === "journal.supprimer") { t.journal = t.journal.filter((d) => d.id !== args.id); return { ok: true }; }
    if (nom === "stockage.etat") return etat();
    if (nom === "stockage.regler") { Object.assign(t.reglages, args); return { ...etat(), effacees: 0 }; }
    if (nom === "reseau.chercher") return { reseau: "192.168.1.0/24", ip_locale: "192.168.1.74", routeur: "192.168.1.254",
      appareils: [{ ip: "192.168.1.254", ports: [80] }, { ip: "192.168.1.74", ports: [] }, { ip: "192.168.1.90", ports: [554, 80] }, { ip: "192.168.1.65", ports: [] }],
      onvif: [{ hote: "192.168.1.90", port: 80, nom: "Cam", materiel: "X1" }] };
    if (nom === "http") return t.http(args);
    throw new Error(`appel inattendu : ${nom}`);
  };
  return t;
}
const FICHE = { nom: "Portail", emplacement: "Entrée", protocole: "rtsp", fabricant: "Hikvision", hote: "192.168.1.90", port: 554, chemin: "/Streaming/Channels/101",
  securise: false, utilisateur: "admin", mot_de_passe: "s3cr&t", url: "", detecter_visages: true, detecter_plaques: true, surveillance: true, cadence: 2 };

// ------------------------------------------------------------------ référence : seulement ce que le téléphone sait lire
{
  const ref = referenceAutonome();
  assert.deepEqual(ref.protocoles.map((p) => p.code), PROTOCOLES_AUTONOMES);
  assert.ok(ref.fabricants.length > 5);
  assert.equal(ref.detecteurs.visages.disponible, true);
  assert.equal(ref.detecteurs.plaques.disponible, false);
  assert.ok(!ref.protocoles.some((p) => /passerelle/i.test(p.aide)), "aucune aide ne parle de passerelle");
}

// ------------------------------------------------------------------ fiches : création, secret jamais rendu, modification, suppression
{
  const t = fauxTelephone();
  const api = creerPasserelleLocale(t.natif);
  assert.deepEqual(await api("/cameras"), []);
  const c = await api("/cameras", { methode: "POST", corps: FICHE });
  assert.equal(c.id, 1);
  assert.equal(c.a_mot_de_passe, true);
  assert.ok(!("mot_de_passe" in c), "le mot de passe ne sort jamais de la passerelle locale");
  assert.equal(c.adresse, "rtsp://admin:••••@192.168.1.90:554/Streaming/Channels/101");
  assert.ok(!JSON.stringify(c).includes("s3cr&t"));
  assert.equal(c.detecter_plaques, false, "les plaques ne sont pas lues en mode autonome");
  assert.equal(c.direct.etat, "arret");
  // Le fichier privé du téléphone garde la fiche (avec le mot de passe, indispensable pour ouvrir le flux)
  assert.equal(JSON.parse(t.fichier).cameras[0].mot_de_passe, "s3cr&t");

  // Modification sans retaper le mot de passe (null = le garder)
  const m = await api("/cameras/1", { methode: "PUT", corps: { ...FICHE, nom: "Portail Nord", mot_de_passe: null } });
  assert.equal(m.nom, "Portail Nord");
  assert.equal(JSON.parse(t.fichier).cameras[0].mot_de_passe, "s3cr&t");

  // Une nouvelle passerelle locale (application relancée) relit le fichier
  const relue = await creerPasserelleLocale(t.natif)("/cameras");
  assert.equal(relue.length, 1);
  assert.equal(relue[0].nom, "Portail Nord");

  // Ouverture du direct : l'adresse part SANS le mot de passe, qui voyage à part
  const o = await api("/cameras/1/ouvrir", { methode: "POST" });
  assert.equal(o.ouvert, true);
  const [, envoi] = t.appels.findLast(([nom]) => nom === "direct.ouvrir");
  assert.deepEqual(envoi, { camera_id: 1, nom: "Portail Nord", detecter_visages: true, type: "rtsp", adresse: "rtsp://192.168.1.90:554/Streaming/Channels/101", utilisateur: "admin", mot_de_passe: "s3cr&t" });

  // Essai d'une fiche modifiée, mot de passe laissé vide : celui enregistré est repris
  await api("/cameras/tester", { methode: "POST", corps: { ...FICHE, id: 1, mot_de_passe: null, chemin: "/Streaming/Channels/102" } });
  const [, essai] = t.appels.findLast(([nom]) => nom === "direct.ouvrir");
  assert.equal(essai.adresse, "rtsp://192.168.1.90:554/Streaming/Channels/102");
  assert.equal(essai.mot_de_passe, "s3cr&t");

  // Refus en français
  await assert.rejects(api("/cameras", { methode: "POST", corps: { ...FICHE, nom: " " } }), /Nom : champ obligatoire/);
  await assert.rejects(api("/cameras", { methode: "POST", corps: { ...FICHE, hote: "" } }), /adresse de la caméra/);
  await assert.rejects(api("/cameras", { methode: "POST", corps: { ...FICHE, hote: "http://192.168.1.9" } }), /incorrecte/);
  await assert.rejects(api("/cameras", { methode: "POST", corps: { ...FICHE, protocole: "usb" } }), /demande une passerelle/);
  await assert.rejects(api("/cameras", { methode: "POST", corps: { ...FICHE, port: 70000 } }), /port/);
  await assert.rejects(api("/cameras/9", { methode: "DELETE" }), /n'existe plus/);
  await assert.rejects(api("/mot-de-passe", { methode: "PUT", corps: {} }), /demande une passerelle/);

  await api("/cameras/1", { methode: "DELETE" });
  assert.deepEqual(await api("/cameras"), []);
  // Le numéro d'une caméra supprimée n'est jamais redonné (le journal garde son nom)
  assert.equal((await api("/cameras", { methode: "POST", corps: FICHE })).id, 2);
}

// ------------------------------------------------------------------ ce que le direct ouvre selon le protocole
{
  const b = { hote: "10.0.0.5", port: null, chemin: "", securise: false, utilisateur: "", mot_de_passe: "", url: "" };
  assert.deepEqual(sourceDirect({ ...b, protocole: "rtsp", chemin: "live" }), { type: "rtsp", adresse: "rtsp://10.0.0.5:554/live", utilisateur: "", mot_de_passe: "" });
  assert.equal(sourceDirect({ ...b, protocole: "mjpeg", chemin: "/video.cgi" }).adresse, "http://10.0.0.5:80/video.cgi");
  assert.equal(sourceDirect({ ...b, protocole: "instantane", securise: true, chemin: "/snap.jpg" }).adresse, "https://10.0.0.5:443/snap.jpg");
  assert.equal(sourceDirect({ ...b, protocole: "instantane" }).type, "image");
  assert.equal(sourceDirect({ ...b, protocole: "hls", port: 8080, chemin: "/a.m3u8" }).type, "hls");
  // Adresse complète : les identifiants collés en sont retirés
  assert.deepEqual(sourceDirect({ ...b, protocole: "url", url: "rtsp://bob:p%40ss@10.0.0.9:8554/x" }), { type: "rtsp", adresse: "rtsp://10.0.0.9:8554/x", utilisateur: "bob", mot_de_passe: "p@ss" });
  assert.equal(sourceDirect({ ...b, protocole: "url", url: "https://exemple.test/flux/a.m3u8?x=1" }).type, "hls");
  assert.equal(sourceDirect({ ...b, protocole: "url", url: "http://10.0.0.9/photo.jpg" }).type, "image");
  assert.equal(sourceDirect({ ...b, protocole: "url", url: "http://10.0.0.9/video" }).type, "mjpeg");
  assert.throws(() => sourceDirect({ ...b, protocole: "url", url: "srt://10.0.0.9:9000" }), /rtsp:\/\//);
  assert.equal(adresseAffichee({ ...b, protocole: "onvif", utilisateur: "admin", mot_de_passe: "x" }), "http://admin:••••@10.0.0.5:80/onvif/device_service");
}

// ------------------------------------------------------------------ recherche sur le réseau
{
  assert.deepEqual(classerAppareil([80], true), { type: "Routeur / box", camera: "non" });
  assert.equal(classerAppareil([554]).camera, "oui");
  assert.equal(classerAppareil([37777]).camera, "oui");
  assert.equal(classerAppareil([8899]).camera, "possible");
  assert.equal(classerAppareil([80]).camera, "possible");
  assert.equal(classerAppareil([]).camera, "non");

  const t = fauxTelephone();
  const api = creerPasserelleLocale(t.natif);
  // La fenêtre lance les deux demandes ensemble : le téléphone ne cherche qu'UNE fois
  const [onvif, sondage] = await Promise.all([api("/onvif/decouvrir", { methode: "POST" }), api("/reseau/sonder", { methode: "POST" })]);
  assert.equal(t.appels.filter(([nom]) => nom === "reseau.chercher").length, 1);
  assert.equal(onvif.cameras[0].hote, "192.168.1.90");
  assert.deepEqual(sondage.appareils.map((a) => a.ip), ["192.168.1.65", "192.168.1.90", "192.168.1.254"], "le téléphone lui-même n'est pas listé ; tri par adresse");
  assert.equal(sondage.appareils[1].camera, "oui");
  assert.equal(sondage.appareils[2].type, "Routeur / box");
  assert.equal(sondage.liste_complete, false);
  assert.equal(assemblerRecherche({}).appareils.length, 0);
}

// ------------------------------------------------------------------ ONVIF depuis le téléphone
{
  // Empreinte du mot de passe : exemple de la norme (WS-UsernameToken), vérifiable à la main
  const entete = await enteteSecurite("admin", "userpassword", Uint8Array.from(atob("LKqI6G/AikKCQrN0zqZFlg=="), (c) => c.charCodeAt(0)), "2010-09-16T07:50:45Z");
  assert.ok(entete.includes("tuOSpGlFlIXsozq4HFNeeGeFLEI="), "empreinte ONVIF conforme à l'exemple de la norme");
  assert.equal(await enteteSecurite("", "x"), "");

  const profils = `<e:Envelope><e:Body><trt:GetProfilesResponse>
    <trt:Profiles token="p1" fixed="true"><tt:Name>Flux &amp; principal</tt:Name><tt:VideoEncoderConfiguration><tt:Encoding>H264</tt:Encoding><tt:Resolution><tt:Width>1920</tt:Width><tt:Height>1080</tt:Height></tt:Resolution></tt:VideoEncoderConfiguration></trt:Profiles>
    <trt:Profiles fixed="true" token="p2"><tt:Name>Secondaire</tt:Name></trt:Profiles></trt:GetProfilesResponse></e:Body></e:Envelope>`;
  assert.deepEqual(lireProfils(profils), [{ jeton: "p1", nom: "Flux & principal", largeur: 1920, hauteur: 1080, codec: "H264" }, { jeton: "p2", nom: "Secondaire", largeur: 0, hauteur: 0, codec: "" }]);
  assert.equal(lireAdresseMedia("<tt:Capabilities><tt:Media><tt:XAddr>http://10.9.9.9/onvif/media_service</tt:XAddr></tt:Media></tt:Capabilities>"), "http://10.9.9.9/onvif/media_service");
  assert.equal(lireErreur("<s:Fault><s:Reason><s:Text xml:lang=\"en\">Sender not Authorized</s:Text></s:Reason></s:Fault>"), "Sender not Authorized");
  assert.equal(lireErreur("<a/>"), "");
  assert.deepEqual(decomposerFlux("rtsp://u:p@192.168.1.90/Streaming/Channels/101?transportmode=unicast"), { protocole: "rtsp", hote: "192.168.1.90", port: 554, chemin: "/Streaming/Channels/101?transportmode=unicast" });
  assert.equal(decomposerFlux("http://x/y"), null);

  // Échange complet avec une fausse caméra : la caméra annonce une adresse interne FAUSSE (10.9.9.9), l'hôte saisi est gardé
  const t = fauxTelephone();
  const demandes = [];
  t.http = async (d) => {
    demandes.push(d);
    if (d.corps.includes("GetDeviceInformation")) return { statut: 200, corps: "<r><tds:Manufacturer>ACME</tds:Manufacturer><tds:Model>Z9</tds:Model></r>" };
    if (d.corps.includes("GetCapabilities")) return { statut: 200, corps: "<tt:Media><tt:XAddr>http://10.9.9.9/onvif/media_service</tt:XAddr></tt:Media>" };
    if (d.corps.includes("GetProfiles")) return { statut: 200, corps: profils };
    if (d.corps.includes("<trt:ProfileToken>p1<")) return { statut: 200, corps: "<trt:MediaUri><tt:Uri>rtsp://10.9.9.9:554/ch1</tt:Uri></trt:MediaUri>" };
    return { statut: 500, corps: "<s:Fault><s:Text>no stream</s:Text></s:Fault>" };
  };
  const api = creerPasserelleLocale(t.natif);
  const flux = await api("/onvif/flux", { methode: "POST", corps: { hote: "192.168.1.90", port: 80, utilisateur: "admin", mot_de_passe: "secret" } });
  assert.deepEqual(flux, { fabricant: "ACME", modele: "Z9", profils: [{ nom: "Flux & principal", largeur: 1920, hauteur: 1080, codec: "H264", protocole: "rtsp", hote: "192.168.1.90", port: 554, chemin: "/ch1" }] });
  assert.equal(demandes[2].url, "http://192.168.1.90:80/onvif/media_service");
  assert.ok(demandes.every((d) => !d.corps.includes("secret")), "le mot de passe ONVIF ne voyage jamais en clair");

  // Caméra de type ONVIF : le direct s'ouvre sur le flux RTSP qu'elle annonce
  const c = await api("/cameras", { methode: "POST", corps: { ...FICHE, protocole: "onvif", port: 80, chemin: "", mot_de_passe: "secret" } });
  await api(`/cameras/${c.id}/ouvrir`, { methode: "POST" });
  assert.equal(t.appels.findLast(([nom]) => nom === "direct.ouvrir")[1].adresse, "rtsp://192.168.1.90:554/ch1");

  // Refus d'identifiants et caméra injoignable : phrases françaises
  t.http = async () => ({ statut: 401, corps: "" });
  await assert.rejects(api("/onvif/flux", { methode: "POST", corps: { hote: "192.168.1.90", port: 80 } }), /refuse l'identifiant/);
  t.http = async () => { throw new Error("connexion refusée"); };
  await assert.rejects(api("/onvif/flux", { methode: "POST", corps: { hote: "192.168.1.90", port: 80 } }), /injoignable/);
}

// ------------------------------------------------------------------ pilotage ONVIF préparé par le site, ordres laissés à l'écran vidéo
{
  assert.equal(lireAdressePilotage("<tt:PTZ><tt:XAddr>http://10.9.9.9/onvif/ptz</tt:XAddr></tt:PTZ>"), "http://10.9.9.9/onvif/ptz");
  assert.equal(lireAdressePilotage("<tt:Media><tt:XAddr>http://x/m</tt:XAddr></tt:Media>"), "");
  assert.equal(lireJetonPilotable('<trt:Profiles token="a"><tt:Name>1</tt:Name></trt:Profiles><trt:Profiles token="b"><tt:PTZConfiguration token="z"/></trt:Profiles>'), "b");
  assert.deepEqual(lirePositions('<tptz:Preset token="1"><tt:Name>Portail</tt:Name></tptz:Preset><tptz:Preset token="2"/>'), [{ jeton: "1", nom: "Portail" }, { jeton: "2", nom: "Position 2" }]);

  const t = fauxTelephone();
  const demandes = [];
  // Fausse caméra motorisée : elle ne répond que sur le port 2020 (comme une TP-Link Tapo)
  t.http = async (d) => {
    demandes.push(d);
    if (!d.url.includes(":2020/")) throw new Error("connexion refusée");
    if (d.corps.includes("GetCapabilities")) return { statut: 200, corps: "<tt:Media><tt:XAddr>http://10.9.9.9/onvif/media</tt:XAddr></tt:Media><tt:PTZ><tt:XAddr>http://10.9.9.9/onvif/ptz</tt:XAddr></tt:PTZ>" };
    if (d.corps.includes("GetProfiles")) return { statut: 200, corps: '<trt:Profiles token="mobile"><tt:PTZConfiguration token="z"/></trt:Profiles>' };
    if (d.corps.includes("GetPresets")) return { statut: 200, corps: '<tptz:Preset token="1"><tt:Name>Portail</tt:Name></tptz:Preset>' };
    return { statut: 500, corps: "" };
  };
  const api = creerPasserelleLocale(t.natif);
  const fiche = { ...FICHE, pilotage: "onvif", mot_de_passe: "secret" };
  // Essai du formulaire : le port est trouvé parmi les ports usuels, sans faire bouger la caméra
  assert.deepEqual(await api("/pilotage/essayer", { methode: "POST", corps: fiche }), { port: 2020, positions: 1 });
  assert.ok(demandes.every((d) => !d.corps.includes("ContinuousMove") && !d.corps.includes("secret")));
  // Le direct reçoit de quoi piloter : adresse du service (hôte saisi + chemin annoncé), profil et positions
  const c = await api("/cameras", { methode: "POST", corps: fiche });
  assert.deepEqual([c.pilotage, c.pilotage_port], ["onvif", null]);
  await api(`/cameras/${c.id}/ouvrir`, { methode: "POST" });
  const ouverture = t.appels.findLast(([nom]) => nom === "direct.ouvrir")[1];
  assert.deepEqual([ouverture.pilotage_service, ouverture.pilotage_jeton, ouverture.pilotage_positions], ["http://192.168.1.90:2020/onvif/ptz", "mobile", [{ jeton: "1", nom: "Portail" }]]);
  // Caméra qui ne répond plus au pilotage : le direct s'ouvre quand même, avec un avertissement et sans flèches
  t.http = async () => { throw new Error("connexion refusée"); };
  await api(`/cameras/${c.id}`, { methode: "PUT", corps: { ...fiche, mot_de_passe: null } });
  const r = await api(`/cameras/${c.id}/ouvrir`, { methode: "POST" });
  assert.match(r.avertissement, /sans pilotage/);
  assert.equal(t.appels.findLast(([nom]) => nom === "direct.ouvrir")[1].pilotage_service, undefined);
  // Le téléphone seul ne pilote que par ONVIF ; les autres types demandent une passerelle
  await assert.rejects(api("/cameras", { methode: "POST", corps: { ...fiche, pilotage: "hikvision" } }), /passerelle/);
  assert.deepEqual(referenceAutonome().pilotages.map((p) => p.code), ["", "onvif"]);
}

// ------------------------------------------------------------------ journal : filtres, tri (vides en dernier), pagination, compteurs
{
  const jour = new Date();
  const iso = (d) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}T08:00:0${0}`;
  const t = fauxTelephone();
  t.journal = [
    { id: 1, camera_id: 1, camera_nom: "Portail", type: "capture", texte: "Capture", date: "2026-01-02T10:00:00", taille: 100 },
    { id: 2, camera_id: 1, camera_nom: "Portail", type: "visage", texte: "2 visages", confiance: 0.9, date: iso(jour), taille: 100 },
    { id: 3, camera_id: 2, camera_nom: "Écurie", type: "visage", texte: "1 visage", confiance: 0.5, date: "2026-01-03T10:00:00", taille: 100 },
  ];
  const api = creerPasserelleLocale(t.natif);
  const tout = await api("/detections?taille=50");
  assert.deepEqual(tout.lignes.map((d) => d.id), [2, 3, 1], "le plus récent d'abord");
  assert.equal(tout.lignes[0].vignette, "2.jpg");
  assert.equal(tout.lignes[0].region, "");
  assert.deepEqual((await api("/detections?type=visage&tri=confiance&sens=asc")).lignes.map((d) => d.id), [3, 2]);
  assert.deepEqual((await api("/detections?tri=confiance&sens=desc")).lignes.map((d) => d.id), [2, 3, 1], "valeur vide en dernier (décroissant)");
  assert.deepEqual((await api("/detections?tri=confiance&sens=asc")).lignes.map((d) => d.id), [3, 2, 1], "valeur vide en dernier (croissant)");
  assert.deepEqual((await api("/detections?recherche=ecurie")).lignes.map((d) => d.id), [3], "recherche sans accents ni majuscules");
  assert.deepEqual((await api("/detections?camera_id=1&taille=1&page=2")).lignes.map((d) => d.id), [1]);
  assert.equal(filtrerJournal([], new URLSearchParams("")).total, 0);

  const resume = await api("/resume");
  assert.deepEqual(resume.aujourd_hui, { visage: 1, plaque: 0, capture: 0 });
  assert.deepEqual(resume.total, { visage: 2, plaque: 0, capture: 1 });
  assert.equal(resume.stockage.niveau, "ok");

  await api("/detections/3", { methode: "DELETE" });
  assert.equal((await api("/detections")).total, 2);
  assert.deepEqual(await api("/detections", { methode: "DELETE" }), { effacees: 2 });
}

// ------------------------------------------------------------------ stockage : contrôles et réglages
{
  const t = fauxTelephone();
  const api = creerPasserelleLocale(t.natif);
  const etat = await api("/stockage");
  assert.equal(etat.emplacement, "interne");
  const apres = await api("/stockage", { methode: "PUT", corps: { emplacement: "interne", quota_mo: 2048, seuil_pct: 15, si_plein: "arreter" } });
  assert.equal(apres.quota_mo, 2048);
  assert.deepEqual(t.reglages, { emplacement: "interne", quota_mo: 2048, seuil_pct: 15, si_plein: "arreter", retention_jours: 30 });
  await assert.rejects(api("/stockage", { methode: "PUT", corps: { emplacement: "sd" } }), /carte SD est absente/);
  await assert.rejects(api("/stockage", { methode: "PUT", corps: { emplacement: "nuage" } }), /Emplacement inconnu/);
  await assert.rejects(api("/stockage", { methode: "PUT", corps: { quota_mo: 10 } }), /50 Mo au minimum/);
  await assert.rejects(api("/stockage", { methode: "PUT", corps: { seuil_pct: 0 } }), /entre 1 et 50/);
  await assert.rejects(api("/stockage", { methode: "PUT", corps: { seuil_pct: 10.5 } }), /entier/);
  await assert.rejects(api("/stockage", { methode: "PUT", corps: { si_plein: "rien" } }), /plein/);
  assert.deepEqual(controlerStockage({}, etat), {}, "rien d'envoyé = rien de changé");
  // Durée de conservation : passe par l'écran Réglages existant
  const r = await api("/reglages", { methode: "PUT", corps: { retention_jours: 7 } });
  assert.equal(r.retention_jours, 7);
  assert.equal(r.detecteurs.plaques.disponible, false);
  await assert.rejects(api("/reglages", { methode: "PUT", corps: { retention_jours: -1 } }), /conservation/);

  assert.equal(octetsLisibles(0), "0 o");
  assert.equal(octetsLisibles(1536), "1,5 Ko");
  assert.equal(octetsLisibles(5 * 1024 ** 3), "5 Go");
  assert.equal(octetsLisibles(250 * 1024 ** 2), "250 Mo");
  assert.deepEqual(quotaPourSaisie(500), { valeur: "500", unite: "Mo" });
  assert.deepEqual(quotaPourSaisie(2048), { valeur: "2", unite: "Go" });
  assert.deepEqual(quotaPourSaisie(1536), { valeur: "1.5", unite: "Go" });
  assert.deepEqual(quotaPourSaisie(1100), { valeur: "1100", unite: "Mo" });
  assert.equal(quotaEnMo("1,5", "Go"), 1536);
  assert.equal(quotaEnMo("800", "Mo"), 800);
  assert.ok(Number.isNaN(quotaEnMo("", "Mo")));
  assert.ok(Number.isNaN(quotaEnMo("abc", "Go")));
  assert.match(niveauLisible({ niveau: "alerte", restant: 40 * 1048576, restant_pct: 8, seuil_pct: 10 }).titre, /presque plein : 40 Mo libres \(8 %\)/);
  assert.match(niveauLisible({ niveau: "plein", restant: 0, restant_pct: 0, si_plein: "arreter" }).detail, /arrêté/);
  assert.equal(niveauLisible({ niveau: "ok", restant: 1048576, restant_pct: 50 }).detail, "");
}

console.log("autonome : OK (fiches, direct, recherche, ONVIF, journal, stockage)");
