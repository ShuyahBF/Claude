import { useEffect, useMemo, useState } from "react";
import ChampTelephone from "@/components/ChampTelephone";
import Modal from "@/components/Modal";
import { useToast } from "@/components/Toast";
import { messageErreur } from "@/lib/api";
import { AIDE_NUMERO, AVERTISSEMENT_IMAGES, biffer, codeVerification, envoyerPartage, imageSms, retrouverCorps } from "@/lib/partageSms";
import { decouperEnLots, libelleEnvoi, nombrePartages, SMS_PAR_PARTAGE } from "@/lib/lotsPartage";   // web 184 : plus de 8 SMS → plusieurs partages

const dateHeure = (ms) => new Date(ms).toLocaleString("fr-FR", { dateStyle: "short", timeStyle: "short" });

// Fenêtre « Partager par WhatsApp » : les SMS cochés (après filtrage) sont retrouvés dans la boîte de réception du téléphone, le SOLDE est biffé (« •••• »),
// chaque SMS peut partir en TEXTE ou en IMAGE, puis l'envoi est confié à Liluvine par le serveur (qui range le partage dans la table « SMSPartagés »).
export default function PartageSms({ lignes, ouvert, onFermer, surEnvoye }) {
  const toast = useToast();
  const [etat, setEtat] = useState("lecture");            // "lecture" | "pret" | "envoi" | { erreur }
  const [corps, setCorps] = useState({});                 // idLigne → texte complet (solde biffé)
  const [introuvables, setIntrouvables] = useState([]);
  const [enImage, setEnImage] = useState({});             // idLigne → true : ce SMS part en image
  const [telephone, setTelephone] = useState("");
  const [accord, setAccord] = useState(false);

  // À l'ouverture : on retrouve le texte complet de chaque SMS (les lignes enregistrées n'en gardent que le début)
  useEffect(() => {
    if (!ouvert) return undefined;
    let actif = true;
    setEtat("lecture"); setCorps({}); setIntrouvables([]); setEnImage({}); setAccord(false);
    retrouverCorps(lignes).then((r) => {
      if (!actif) return;
      if (r.erreur) { setEtat({ erreur: r.erreur }); return; }
      setCorps(Object.fromEntries(Object.entries(r.corps).map(([id, t]) => [id, biffer(t)])));   // le solde est biffé DÈS la lecture
      setIntrouvables(r.introuvables); setEtat("pret");
    });
    return () => { actif = false; };
  }, [ouvert]);   // eslint-disable-line

  const partageables = useMemo(() => lignes.filter((l) => corps[l.id] !== undefined), [lignes, corps]);
  const nbImages = partageables.filter((l) => enImage[l.id]).length;

  const envoyer = async () => {
    if (!telephone) { toast.erreur("Saisissez le numéro WhatsApp du destinataire"); return; }
    if (!accord) { toast.erreur("Confirmez l'accord du destinataire"); return; }
    setEtat("envoi"); toast.info("Préparation du partage en cours…");
    // Web 184 : le serveur accepte 8 SMS au plus par partage. Au-delà, on envoie plusieurs partages,
    // l'un après l'autre (8 + 8 + 2 pour 18 SMS). Chaque partage a son numéro SMP-… .
    const lots = decouperEnLots(partageables);
    const numeros = []; const idsEnvoyes = [];
    for (const lot of lots) {
      try {
        // Les images sont fabriquées lot par lot : jamais 18 images en mémoire à la fois sur le téléphone.
        // Version 188 : un code de vérification par SMS, tiré ICI pour être imprimé dans l'image avant l'envoi
        const elements = lot.map((l) => {
          const verif = codeVerification();
          return {
            adresse: l.adresse, quand: l.quand, texte: corps[l.id], verif,
            ...(enImage[l.id] ? { image: imageSms({ adresse: l.adresse, quand: l.quand, texte: corps[l.id], verif }) } : {}),
          };
        });
        const p = await envoyerPartage({ telephone, elements });
        numeros.push(p.numero); idsEnvoyes.push(...lot.map((l) => l.id));
      } catch (err) {
        // Échec en cours de route (ex. 20 partages par jour atteints) : on garde ce qui est parti, on décoche
        // les SMS déjà envoyés, et les autres restent cochés pour réessayer plus tard (aucun doublon).
        const motif = messageErreur(err, "Partage impossible");
        if (numeros.length) {
          toast.erreur(`${numeros.length} partage(s) enregistré(s) (${numeros.join(", ")}), ${partageables.length - idsEnvoyes.length} SMS non envoyés : ${motif}`);
          surEnvoye?.(idsEnvoyes); onFermer();
        } else { toast.erreur(motif); setEtat("pret"); }
        return;
      }
    }
    toast.succes(numeros.length > 1
      ? `${numeros.length} partages enregistrés (${numeros.join(", ")}) : envoi par WhatsApp en cours`
      : `Partage ${numeros[0]} enregistré : envoi par WhatsApp en cours`);
    surEnvoye?.(idsEnvoyes); onFermer();
  };

  return (
    <Modal ouvert={ouvert} titre="Partager par WhatsApp" onFermer={onFermer} large>
      {etat === "lecture" && <p className="text-sm text-gray-600">Lecture du texte des SMS sur ce téléphone…</p>}
      {etat?.erreur && <p className="rounded-lg bg-red-50 p-3 text-sm text-red-900">{etat.erreur}</p>}
      {(etat === "pret" || etat === "envoi") && (
        <div className="space-y-3">
          <p className="rounded-lg bg-blue-50 p-2 text-xs text-blue-900">🔒 Le <b>solde</b> est biffé avant l'envoi : il n'apparaît ni dans le message ni dans l'image.</p>
          {nombrePartages(partageables.length) > 1 && (
            <p className="rounded-lg bg-amber-50 p-2 text-xs text-amber-900" data-testid="partage-en-plusieurs">
              📦 {partageables.length} SMS : l'envoi part automatiquement en <b>{nombrePartages(partageables.length)} partages</b> de {SMS_PAR_PARTAGE} SMS au plus
              (chacun compte dans les 20 partages par jour d'un compte ; pas de plafond pour l'administrateur).</p>)}
          {/* Version 187 : le texte est le choix par défaut ; avertissement dès qu'un SMS part en image */}
          {nbImages > 0 && <p className="rounded-lg bg-amber-50 p-2 text-xs text-amber-900" data-testid="avertissement-images">⚠️ {nbImages} SMS en image. {AVERTISSEMENT_IMAGES}</p>}
          {introuvables.length > 0 && <p className="rounded-lg bg-amber-50 p-2 text-xs text-amber-900">{introuvables.length} SMS ne sont plus dans la boîte de réception de ce téléphone : ils ne seront pas partagés.</p>}
          {partageables.length === 0 ? <p className="text-sm text-gray-600">Aucun SMS à partager.</p> : (
            <ul className="space-y-2" data-testid="apercu-partage">
              {partageables.map((l) => (
                <li key={l.id} className="rounded-xl border border-primary/70 p-2 text-sm">
                  <div className="flex flex-wrap items-center gap-2 text-xs text-gray-500"><b className="text-nuit-900">{l.adresse}</b><span>{dateHeure(l.quand)}</span>
                    <label className="ml-auto inline-flex items-center gap-1 font-semibold text-primary">
                      <input type="checkbox" checked={!!enImage[l.id]} onChange={(e) => setEnImage((x) => ({ ...x, [l.id]: e.target.checked }))} />🖼️ En image</label></div>
                  <p className="mt-1 whitespace-pre-line break-words font-mono text-xs text-gray-800">{corps[l.id]}</p>
                </li>))}
            </ul>
          )}
          <div><label className="label" htmlFor="partage-tel">Numéro WhatsApp du destinataire</label>
            <ChampTelephone id="partage-tel" valeur={telephone} onChange={setTelephone} ariaLabel="Numéro WhatsApp du destinataire" />
            <p className="mt-1 text-xs text-gray-600">{AIDE_NUMERO}</p></div>
          <label className="flex items-start gap-2 text-xs text-gray-700"><input type="checkbox" className="mt-0.5" checked={accord} onChange={(e) => setAccord(e.target.checked)} data-testid="accord-partage" />
            Je confirme que le destinataire est d'accord pour recevoir ces SMS.</label>
          <div className="flex flex-wrap gap-2">
            <button type="button" className="btn-outline" onClick={onFermer} disabled={etat === "envoi"}>✖ Fermer</button>
            <button type="button" className="btn-primary flex-1" onClick={envoyer} disabled={etat === "envoi" || partageables.length === 0} data-testid="envoyer-partage">
              {etat === "envoi" ? "Patientez…" : libelleEnvoi(partageables.length, nbImages)}</button>
          </div>
        </div>
      )}
    </Modal>
  );
}
