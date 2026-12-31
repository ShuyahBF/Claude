import { useCallback, useEffect, useRef, useState } from "react";
import Picto from "@/components/Picto";
import { useToast } from "@/components/Toast";
import { api } from "@/lib/api";

// PAVÉ DE PILOTAGE du direct : orienter la caméra (flèches) et zoomer, pour une caméra motorisée.
// Pour un développeur WinDev : un groupe de boutons « à maintenir ». Tant que le doigt (ou la souris) reste sur une flèche,
// la caméra tourne ; dès qu'on relâche, un ordre d'arrêt part. La passerelle arrête de toute façon le mouvement au bout
// de 4 secondes si l'ordre d'arrêt se perdait. Les positions mémorisées dans la caméra sont proposées dans une liste déroulante.
// Rien ne s'affiche pour une caméra sans pilotage réglé.

// Les 8 directions + le centre (arrêt). pan : -1 gauche … +1 droite ; tilt : -1 bas … +1 haut.
const FLECHES = [
  { nom: "en haut à gauche", pan: -1, tilt: 1, angle: -45 }, { nom: "en haut", pan: 0, tilt: 1, angle: 0 }, { nom: "en haut à droite", pan: 1, tilt: 1, angle: 45 },
  { nom: "à gauche", pan: -1, tilt: 0, angle: -90 }, null, { nom: "à droite", pan: 1, tilt: 0, angle: 90 },
  { nom: "en bas à gauche", pan: -1, tilt: -1, angle: -135 }, { nom: "en bas", pan: 0, tilt: -1, angle: 180 }, { nom: "en bas à droite", pan: 1, tilt: -1, angle: 135 },
];

export default function PavePilotage({ camera }) {
  const toast = useToast();
  const [etat, setEtat] = useState({ chargement: true, positions: [], erreur: "" });
  const [position, setPosition] = useState("");
  const enMouvement = useRef(false);

  // À l'ouverture : la caméra répond-elle au pilotage, et quelles positions a-t-elle en mémoire ?
  const lire = useCallback(async (annonce = false) => {
    if (annonce) toast.info("Lecture du pilotage de la caméra en cours…");
    try {
      const r = await api(`/cameras/${camera.id}/pilotage`);
      setEtat({ chargement: false, positions: r.positions || [], erreur: "" });
      if (annonce) toast.succes(`Pilotage prêt : ${(r.positions || []).length} position(s) mémorisée(s) relue(s).`);
    } catch (err) {
      setEtat({ chargement: false, positions: [], erreur: err.message });
      if (annonce) toast.erreur(err.message);
    }
  }, [camera.id, toast]);
  useEffect(() => { lire(); }, [lire]);

  const envoyer = useCallback((corps) => api(`/cameras/${camera.id}/pilotage`, { methode: "POST", corps }), [camera.id]);

  const bouger = (pan, tilt, zoom) => (e) => {
    e.preventDefault();
    // Le bouton garde le « doigt » même s'il glisse en dehors : le relâchement est toujours reçu
    if (e.currentTarget.setPointerCapture && e.pointerId !== undefined) { try { e.currentTarget.setPointerCapture(e.pointerId); } catch { /* sans gravité */ } }
    enMouvement.current = true;
    envoyer({ action: "bouger", pan, tilt, zoom }).catch((err) => { enMouvement.current = false; toast.erreur(err.message); });
  };
  const arreter = useCallback(() => {
    if (!enMouvement.current) return;
    enMouvement.current = false;
    envoyer({ action: "arreter" }).catch(() => {});       // (la passerelle arrête d'office après 4 secondes)
  }, [envoyer]);
  // En quittant l'écran pendant un mouvement : arrêt
  useEffect(() => arreter, [arreter]);

  const aller = async () => {
    const choisie = etat.positions.find((p) => p.jeton === position);
    if (!choisie) return;
    toast.info(`Déplacement vers « ${choisie.nom} » en cours…`);
    try {
      await envoyer({ action: "aller", position });
      toast.succes(`Ordre reçu par la caméra : elle se place sur « ${choisie.nom} ».`);
    } catch (err) {
      toast.erreur(err.message);
    }
  };

  // Mêmes gestes à la souris, au doigt et au clavier (Espace / Entrée maintenus)
  const gestes = (pan, tilt, zoom) => ({
    onPointerDown: bouger(pan, tilt, zoom), onPointerUp: arreter, onPointerCancel: arreter, onLostPointerCapture: arreter,
    onKeyDown: (e) => { if ((e.key === " " || e.key === "Enter") && !e.repeat) bouger(pan, tilt, zoom)(e); },
    onKeyUp: (e) => { if (e.key === " " || e.key === "Enter") arreter(); },
    onBlur: arreter, onContextMenu: (e) => e.preventDefault(),
  });
  const bouton = "flex h-12 w-12 touch-none select-none items-center justify-center rounded-xl border border-slate-300 bg-white text-nuit-700 shadow-sm hover:border-primary hover:text-primary active:bg-primary active:text-white disabled:opacity-40";

  return (
    <section className="carte mt-3 p-3" aria-label="Pilotage de la caméra">
      <div className="mb-2 flex items-center gap-2">
        <Picto nom="pilotage" className="h-5 w-5 text-primary" />
        <h2 className="flex-1 text-sm font-semibold">Pilotage De La Caméra</h2>
        <button type="button" className="btn-picto" onClick={() => lire(true)} aria-label="Actualiser le pilotage" title="Actualiser"><Picto nom="actualiser" /></button>
      </div>
      {etat.chargement && <p className="text-sm text-slate-500">Interrogation de la caméra…</p>}
      {etat.erreur && <p className="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-800">{etat.erreur}</p>}
      {!etat.chargement && !etat.erreur && (
        <div className="flex flex-wrap items-center gap-x-6 gap-y-3">
          {/* Orientation : maintenir une flèche, relâcher pour arrêter */}
          <div className="grid grid-cols-3 gap-1.5">
            {FLECHES.map((f, i) => (f
              ? <button key={f.nom} type="button" className={bouton} aria-label={`Tourner ${f.nom} (maintenir)`} title={`Tourner ${f.nom}`} {...gestes(f.pan, f.tilt, 0)}>
                  <span style={{ transform: `rotate(${f.angle}deg)` }}><Picto nom="fleche" /></span>
                </button>
              : <button key="arret" type="button" className={`${bouton} border-red-300 text-red-700 hover:border-red-500 hover:text-red-700 active:bg-red-600`} aria-label="Arrêter le mouvement" title="Arrêter"
                  onClick={() => envoyer({ action: "arreter" }).catch((err) => toast.erreur(err.message))}><Picto nom="arret" /></button>))}
          </div>
          {/* Zoom */}
          <div className="flex flex-col gap-1.5">
            <button type="button" className={bouton} aria-label="Rapprocher (zoom avant, maintenir)" title="Rapprocher" {...gestes(0, 0, 1)}><Picto nom="zoomPlus" /></button>
            <button type="button" className={bouton} aria-label="Élargir (zoom arrière, maintenir)" title="Élargir" {...gestes(0, 0, -1)}><Picto nom="zoomMoins" /></button>
          </div>
          {/* Positions mémorisées dans la caméra */}
          {etat.positions.length > 0 && (
            <div className="min-w-[12rem] flex-1">
              <label htmlFor="vigie-position" className="mb-1 block text-xs font-bold text-[#0A1E3D]">Position mémorisée</label>
              <div className="flex gap-2">
                <select id="vigie-position" className="input" value={position} onChange={(e) => setPosition(e.target.value)}>
                  <option value="">Choisir…</option>
                  {etat.positions.map((p) => <option key={p.jeton} value={p.jeton}>{p.nom}</option>)}
                </select>
                <button type="button" className="btn-secondaire" onClick={aller} disabled={!position}><Picto nom="lieu" />Aller</button>
              </div>
            </div>
          )}
          <p className="basis-full text-xs text-slate-500">Maintenez une flèche pour tourner, relâchez pour arrêter. Le mouvement s'arrête seul après 4 secondes.</p>
        </div>
      )}
    </section>
  );
}
