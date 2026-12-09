// Réception d'un partage de SMS : ce que SAWALI (Liluvine) a annoncé du message WhatsApp envoyé.
// Fonction PURE (sans réseau) pour être testée : le serveur calcule `reception` ({etat, remis, lus, attendus, cause}).
//   envoye = accepté par Liluvine, aucune nouvelle du destinataire · remis = arrivé sur son téléphone · lu = ouvert · echec = non remis.
const ETATS = {
  envoye: { texte: "✅ Envoyé · en attente de réception", classe: "bg-green-100 text-green-800" },
  remis: { texte: "📬 Remis", classe: "bg-sky-100 text-sky-800" },
  lu: { texte: "👁️ Lu", classe: "bg-emerald-100 text-emerald-900" },
  echec: { texte: "❌ Non remis", classe: "bg-red-100 text-red-700" },
};
const ATTENTE = { texte: "⏳ En cours", classe: "bg-amber-100 text-amber-900" };

/** Libellé et couleur de la colonne « Statut » d'un partage (jamais la couleur seule : toujours un pictogramme et un texte). */
export function statutPartage(p) {
  if (p.statut === "en_cours") return ATTENTE;
  if (p.statut === "echec") return { texte: "❌ Échec d'envoi", classe: ETATS.echec.classe };
  return ETATS[p.reception?.etat] || ETATS.envoye;
}

/** Phrase de détail : « 2 messages sur 2 remis, 1 lu » (vide tant que rien n'est connu). */
export function detailReception(p) {
  const r = p.reception;
  if (!r || p.statut !== "envoye") return "";
  if (r.etat === "echec") return r.cause ? `Non remis : ${r.cause}` : "Un message n'a pas pu être remis (numéro sans WhatsApp ?)";
  if (!r.attendus) return "";
  const s = (n) => (n > 1 ? "s" : "");
  if (!r.remis) return "Pas encore de confirmation de réception du destinataire";
  return `${r.remis} message${s(r.remis)} sur ${r.attendus} remis${r.lus ? `, ${r.lus} lu${s(r.lus)}` : ", aucun lu pour l'instant"}`;
}
