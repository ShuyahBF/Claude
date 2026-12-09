// partageSms.js — PARTAGE DE SMS DE PAIEMENT PAR WHATSAPP (preuves de paiement) : parties du site, testées sans navigateur quand c'est possible.
//
// En résumé (pour un développeur WinDev) : l'utilisateur coche des SMS (après filtrage), choisit un numéro WhatsApp ; le site retrouve le TEXTE COMPLET de chaque SMS
// dans la boîte de réception du téléphone (les lignes enregistrées n'en gardent que le début), BIFFE le solde (remplacé par « •••• »), peut fabriquer une IMAGE du SMS,
// puis envoie le tout au serveur, qui numérote le partage (SMP-ANNÉE-000001), le range dans la table « SMSPartagés » et l'envoie par Liluvine (WhatsApp).

import { apiClient } from "@/lib/api";
import { lireSmsPaiements } from "@/lib/pontAndroid";
import { analyserSms } from "@/lib/smsPaiements";

import { biffer, MASQUE } from "@/lib/biffer";
export { biffer, MASQUE };

// Version 186 : l'indicatif n'est utile que hors du Burkina Faso (le pays choisi à gauche du champ l'ajoute tout seul)
// Version 187 : avertissement affiché dès qu'un SMS est coché « En image »
export const AVERTISSEMENT_IMAGES = "Chaque SMS en image part dans un message WhatsApp séparé : au-delà de quelques messages, WhatsApp peut bloquer l'envoi. Le texte (un seul message) est plus sûr.";
export const AIDE_NUMERO = "Burkina Faso : les 8 chiffres suffisent (+226 est ajouté). Autre pays : choisissez-le dans la liste à gauche.";

/**
 * Retrouve le TEXTE COMPLET des SMS choisis dans la boîte de réception du téléphone (application Android « direct »).
 * Rend { corps: { idLigne → texte }, introuvables: [idLigne…] } ; rien n'est enregistré ni envoyé ici.
 */
export async function retrouverCorps(lignes) {
  const plusAncien = Math.min(...lignes.map((l) => Number(l.quand) || Date.now()));
  const jours = Math.min(3650, Math.max(1, Math.ceil((Date.now() - plusAncien) / 86_400_000) + 2));
  const r = await lireSmsPaiements(jours);
  if (!r.sms) return { corps: {}, introuvables: lignes.map((l) => l.id), erreur: r.erreur || "Lecture des SMS impossible." };
  const parId = new Map();
  r.sms.forEach((s) => { const a = analyserSms(s); if (a) parId.set(a.id, String(s.corps || "")); });
  const corps = {}; const introuvables = [];
  lignes.forEach((l) => { if (parId.has(l.id)) corps[l.id] = parId.get(l.id); else introuvables.push(l.id); });
  return { corps, introuvables };
}

/** Coupe un texte en lignes qui tiennent dans `largeur` pixels (mesure par le canvas). */
function decouper(ctx, texte, largeur) {
  const lignes = [];
  String(texte).split(/\r?\n/).forEach((para) => {
    let courante = "";
    para.split(/\s+/).filter(Boolean).forEach((mot) => {
      const essai = courante ? `${courante} ${mot}` : mot;
      if (ctx.measureText(essai).width <= largeur || !courante) courante = essai; else { lignes.push(courante); courante = mot; }
    });
    lignes.push(courante);
  });
  return lignes;
}

/**
 * Image PNG d'un SMS (déjà biffé) : bandeau bleu avec l'expéditeur et la date, texte du SMS, pied « Partagé via auRor ». Rend une data URL.
 * Dessinée avec le canvas du navigateur : aucune bibliothèque, rien n'est envoyé pour la fabriquer.
 */
export function imageSms({ adresse, quand, texte }) {
  const L = 720, marge = 28, police = "26px sans-serif";
  const mesure = document.createElement("canvas").getContext("2d");
  mesure.font = police;
  const lignes = decouper(mesure, texte, L - 2 * marge);
  const haut = 92, bas = 64, hauteurLigne = 38;
  const H = haut + lignes.length * hauteurLigne + bas + 24;
  const c = document.createElement("canvas"); c.width = L; c.height = H;
  const ctx = c.getContext("2d");
  ctx.fillStyle = "#ffffff"; ctx.fillRect(0, 0, L, H);
  ctx.fillStyle = "#006bf7"; ctx.fillRect(0, 0, L, haut);                    // bandeau bleu auRor
  ctx.fillStyle = "#ffffff"; ctx.font = "bold 30px sans-serif"; ctx.textBaseline = "middle";
  ctx.fillText(String(adresse || "SMS").slice(0, 28), marge, 34);
  ctx.font = "22px sans-serif"; ctx.fillText(new Date(quand).toLocaleString("fr-FR", { dateStyle: "short", timeStyle: "short" }), marge, 68);
  ctx.fillStyle = "#0f1d3d"; ctx.font = police; ctx.textBaseline = "top";
  lignes.forEach((t, i) => ctx.fillText(t, marge, haut + 24 + i * hauteurLigne));
  ctx.fillStyle = "#6b7280"; ctx.font = "20px sans-serif"; ctx.textBaseline = "middle";
  ctx.fillText("Solde masqué · partagé via auRor", marge, H - bas / 2);
  ctx.strokeStyle = "#006bf7"; ctx.lineWidth = 4; ctx.strokeRect(2, 2, L - 4, H - 4);   // mince filet bleu, comme les blocs de SMS
  return c.toDataURL("image/png");
}

/** Envoie le partage au serveur : elements = [{ adresse, quand, texte (solde déjà biffé), image? }]. Rend le partage créé (statut « en_cours »). */
export async function envoyerPartage({ telephone, elements }) {
  const r = await apiClient.post("/sms-partages", { telephone, accord: true, elements });
  return r.data;
}

/** Mes partages (table « SMSPartagés »), du plus récent au plus ancien. */
export async function lirePartages() {
  const r = await apiClient.get("/sms-partages");
  return r.data;
}

/**
 * Web 185 — RÉESSAYER un partage en échec, au même numéro ou à un autre : les images des SMS « en image » sont refabriquées
 * ici à partir du texte gardé (solde déjà biffé), car le serveur ne garde jamais les images. Rend le partage (statut « en_cours »).
 */
export async function reessayerPartage(partage, telephone, garderImages = false) {
  // Version 187 : EN TEXTE par défaut (un seul message) ; les images ne sont fabriquées que si on choisit de les renvoyer
  const images = {};
  if (garderImages) partage.sms.forEach((s, i) => { if (s.en_image) images[String(i)] = imageSms({ adresse: s.adresse, quand: s.quand, texte: s.texte }); });
  const r = await apiClient.post(`/sms-partages/${partage.id}/reessayer`, { telephone, accord: true, images, garder_images: garderImages });
  return r.data;
}
