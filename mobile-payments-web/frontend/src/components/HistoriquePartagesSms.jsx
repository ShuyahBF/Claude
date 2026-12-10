import { useCallback, useMemo, useState } from "react";
import ChampTelephone from "@/components/ChampTelephone";
import Modal from "@/components/Modal";
import { useToast } from "@/components/Toast";
import { messageErreur } from "@/lib/api";
import { AIDE_NUMERO, AVERTISSEMENT_IMAGES, codeLisible, imageSms, lirePartages, reessayerPartage } from "@/lib/partageSms";
import { detailReception, statutPartage } from "@/lib/receptionPartage";

const dateHeure = (iso) => new Date(iso).toLocaleString("fr-FR", { dateStyle: "short", timeStyle: "short" });
const COLONNES = [["numero", "N°"], ["cree_le", "Date / heure"], ["numero_destinataire", "Destinataire"], ["origine", "Origine"], ["nb", "SMS"], ["statut", "Statut"]];
const valeur = (p, cle) => (cle === "nb" ? p.sms.length : cle === "origine" ? (p.intitule_origine || p.numero_origine || "") : cle === "statut" ? statutPartage(p).texte : p[cle] ?? "");

// Table « SMSPartagés » : mes partages (numéro automatique, date et heure, numéro destinataire, origine, SMS partagés), colonnes triables, détail en fenêtre.
export default function HistoriquePartagesSms({ ouvert, onFermer }) {
  const toast = useToast();
  const [partages, setPartages] = useState(null);
  const [tri, setTri] = useState({ cle: "cree_le", sens: -1 });
  const [detail, setDetail] = useState(null);
  const [image, setImage] = useState(null);       // image d'un SMS partagé, refabriquée à la demande (les images ne sont jamais gardées)
  // Web 185 — « Réessayer » un partage en échec : numéro du destinataire (modifiable), accord, envoi en cours
  const [nouveauNumero, setNouveauNumero] = useState("");
  const [accord, setAccord] = useState(false);
  const [envoiEssai, setEnvoiEssai] = useState(false);
  const [garderImages, setGarderImages] = useState(false);      // version 187 : nouvel essai EN TEXTE par défaut
  const ouvrirDetail = (p) => { setDetail(p); setNouveauNumero(`+${p.numero_destinataire}`); setAccord(false); setGarderImages(false); };

  // Renvoie le partage au numéro saisi ; met à jour la ligne de la table et le détail ; relit l'état quelques secondes plus tard
  const reessayer = async () => {
    if (!detail || envoiEssai) return;
    setEnvoiEssai(true);
    try {
      const p = await reessayerPartage(detail, nouveauNumero, garderImages);
      setPartages((liste) => (liste || []).map((x) => (x.id === p.id ? p : x)));
      setDetail(p);
      toast.succes(`${p.numero} : nouvel envoi vers +${p.numero_destinataire} en cours`);
      setTimeout(() => charger(), 6000);
    } catch (err) {
      toast.erreur(messageErreur(err, "Nouvel envoi impossible"));
    } finally {
      setEnvoiEssai(false);
    }
  };

  // Refabrique l'image du SMS à partir du texte gardé (solde déjà biffé) : c'est le même dessin que celui envoyé au destinataire.
  const voirImage = (s) => {
    try { setImage({ src: imageSms({ adresse: s.adresse, quand: s.quand, texte: s.texte, verif: s.verif }), titre: `${s.adresse} · ${dateHeure(s.quand)}`, nom: `sms-${detail?.numero || "partage"}.png` }); }
    catch { toast.erreur("Image impossible à fabriquer sur cet appareil"); }
  };

  const charger = useCallback(async (annonce = false) => {
    if (annonce) toast.info("Relecture des partages en cours…");
    try { const r = await lirePartages(); setPartages(r.partages); if (annonce) toast.succes(`${r.partages.length} partage(s) relu(s)`); }
    catch (err) { toast.erreur(messageErreur(err, "Partages indisponibles")); setPartages((p) => p || []); }
  }, [toast]);
  // Chargé à chaque ouverture
  const [vu, setVu] = useState(false);
  if (ouvert && !vu) { setVu(true); charger(); }
  if (!ouvert && vu) setVu(false);

  const triees = useMemo(() => [...(partages || [])].sort((a, b) => {
    const va = valeur(a, tri.cle), vb = valeur(b, tri.cle);
    return (typeof va === "number" ? va - vb : String(va).localeCompare(String(vb), "fr", { sensitivity: "base" })) * tri.sens;
  }), [partages, tri]);
  const changerTri = (cle) => setTri((t) => (t.cle === cle ? { cle, sens: -t.sens } : { cle, sens: 1 }));
  const totalSms = triees.reduce((t, p) => t + p.sms.length, 0);

  return (
    <>
      <Modal ouvert={ouvert} titre="SMS partagés" onFermer={onFermer} large>
        <div className="mb-2 flex gap-2"><button type="button" className="btn-outline btn-sm" onClick={() => charger(true)}>🔄 Actualiser</button></div>
        {!partages ? <p className="text-sm text-gray-600">Chargement…</p> : partages.length === 0 ? <p className="text-sm text-gray-600">Aucun partage pour l'instant.</p> : (
          <div className="overflow-x-auto"><table className="w-full text-left text-xs" data-testid="table-partages">
            <thead><tr>{COLONNES.map(([cle, lib]) => (
              <th key={cle} className={`py-1 pr-2 ${cle === "nb" ? "text-right" : ""}`}><button type="button" onClick={() => changerTri(cle)} className={`font-semibold ${tri.cle === cle ? "text-orange-600" : ""}`} aria-label={`Trier par ${lib}`}>
                {lib} {tri.cle === cle ? (tri.sens === 1 ? "▲" : "▼") : <span className="text-gray-400">⇅</span>}</button></th>))}</tr></thead>
            <tbody>{triees.map((p) => (
              <tr key={p.id} className="cursor-pointer border-t hover:bg-sky-50" onClick={() => ouvrirDetail(p)}>
                <td className="py-1 pr-2 font-mono text-primary">{p.numero}</td><td className="pr-2">{dateHeure(p.cree_le)}</td><td className="pr-2">+{p.numero_destinataire}</td>
                <td className="pr-2">{p.intitule_origine || p.numero_origine}</td><td className="pr-2 text-right tabular-nums">{p.sms.length}</td>
                <td><span className={`rounded-full px-2 py-0.5 font-semibold ${statutPartage(p).classe}`}>{statutPartage(p).texte}</span></td></tr>))}</tbody>
            <tfoot><tr className="border-t-2 font-semibold"><td colSpan={4} className="py-1">{triees.length} partage(s)</td><td className="pr-2 text-right tabular-nums">{totalSms}</td><td /></tr></tfoot>
          </table></div>
        )}
      </Modal>
      <Modal ouvert={!!detail} titre={detail ? `Partage ${detail.numero}` : ""} onFermer={() => setDetail(null)}>
        {detail && (
          <div className="space-y-2 text-sm">
            <p>Le {dateHeure(detail.cree_le)} · de <b>{detail.intitule_origine || detail.numero_origine}</b>{detail.intitule_origine && detail.intitule_origine !== detail.numero_origine ? ` (${detail.numero_origine})` : ""} vers <b>+{detail.numero_destinataire}</b></p>
            <p><span className={`rounded-full px-2 py-0.5 text-xs font-semibold ${statutPartage(detail).classe}`}>{statutPartage(detail).texte}</span>{detail.erreur && <span className="ml-2 text-xs text-red-700">{detail.erreur}</span>}</p>
            {detailReception(detail) && <p className="text-xs text-gray-600" data-testid="detail-reception">{detailReception(detail)}</p>}
            {detail.essais?.length > 0 && (
              <ul className="text-xs text-gray-600" data-testid="essais-precedents">{detail.essais.map((e, i) => (
                <li key={i}>↩️ Essai {i + 1} vers +{e.destinataire} : {e.erreur}</li>))}</ul>)}
            {detail.reessayable && (
              <div className="space-y-2 rounded-lg border border-amber-400 bg-amber-50 p-2" data-testid="bloc-reessayer">
                <p className="text-xs font-semibold">🔁 Réessayer l'envoi (vous pouvez changer le destinataire)</p>
                <div className="text-xs"><label htmlFor="reessai-tel">Numéro WhatsApp du destinataire</label>
                  {/* Version 186 : même champ que pour un partage (pays et indicatif visibles, +226 par défaut) */}
                  <ChampTelephone key={detail.id} id="reessai-tel" valeur={nouveauNumero} onChange={setNouveauNumero} ariaLabel="Numéro WhatsApp du destinataire" />
                  <p className="mt-1 text-gray-600">{AIDE_NUMERO}</p></div>
                <p className="text-xs text-gray-700">📝 Les SMS repartent <b>en texte</b>, regroupés dans un seul message (ou quelques-uns s'ils sont longs).</p>
                {detail.sms.some((s) => s.en_image) && (
                  <label className="flex items-start gap-2 text-xs"><input type="checkbox" checked={garderImages} onChange={(e) => setGarderImages(e.target.checked)} />
                    <span>🖼️ Renvoyer plutôt les images ({detail.sms.filter((s) => s.en_image).length}){garderImages && <span className="block text-amber-800">⚠️ {AVERTISSEMENT_IMAGES}</span>}</span></label>)}
                <label className="flex items-start gap-2 text-xs"><input type="checkbox" checked={accord} onChange={(e) => setAccord(e.target.checked)} />
                  <span>Le destinataire est d'accord pour recevoir ces SMS</span></label>
                <button type="button" className="btn-primary btn-sm" disabled={!accord || !nouveauNumero.trim() || envoiEssai} onClick={reessayer}>
                  {envoiEssai ? "⏳ Envoi…" : "🔁 Réessayer"}</button>
              </div>)}
            <ul className="space-y-1.5">{detail.sms.map((s, i) => (
              <li key={i} className="rounded-lg border border-primary/70 p-2"><div className="text-xs text-gray-500"><b>{s.adresse}</b> · {dateHeure(s.quand)}{s.en_image ? " · 🖼️ image" : ""}</div>
                <p className="whitespace-pre-line break-words font-mono text-xs">{s.texte}</p>
                {/* Version 188 : code de vérification de ce SMS (page publique /v/<code>) */}
                {s.verif && (<p className="text-xs text-gray-500">🔐 Code de vérification : <a className="font-mono underline" href={`/v/${s.verif}`} target="_blank" rel="noreferrer">{codeLisible(s.verif)}</a></p>)}
                <button type="button" className="btn-outline btn-sm mt-1" onClick={() => voirImage(s)} title="Voir l'image de ce SMS" aria-label="Voir l'image de ce SMS">🖼️ Voir l'image</button></li>))}</ul>
            <button type="button" className="btn-outline" onClick={() => setDetail(null)}>✖ Fermer</button>
          </div>)}
      </Modal>
      <Modal ouvert={!!image} titre="Image du SMS" onFermer={() => setImage(null)}>
        {image && (
          <div className="space-y-2 text-sm">
            <p className="text-xs text-gray-600">{image.titre} · solde masqué</p>
            <img src={image.src} alt="Image du SMS partagé" className="w-full rounded-lg border" data-testid="image-sms" />
            <div className="flex flex-wrap gap-2">
              <a className="btn-primary" href={image.src} download={image.nom} aria-label="Enregistrer l'image">💾 Enregistrer l'image</a>
              <button type="button" className="btn-outline" onClick={() => setImage(null)}>✖ Fermer</button>
            </div>
          </div>)}
      </Modal>
    </>
  );
}
