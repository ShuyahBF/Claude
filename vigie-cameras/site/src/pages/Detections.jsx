import { useCallback, useEffect, useState } from "react";
import Champ from "@/components/Champ";
import Confirmation from "@/components/Confirmation";
import EnTete from "@/components/EnTete";
import Picto from "@/components/Picto";
import ThTri from "@/components/ThTri";
import { useToast } from "@/components/Toast";
import { MODE_AUTONOME, adresseImage, api } from "@/lib/api";
import { useBillet } from "@/lib/billet";
import { dateLisible } from "@/lib/formulaire";

const TAILLE_PAGE = 50;

// Journal des détections : visages et plaques repérés par toutes les caméras.
// Tableau PAGINÉ : le tri de chaque colonne est donc fait par la passerelle, sur toutes les lignes filtrées, avant la
// pagination (règle 19). Au-delà de 30 lignes, le tableau défile dans son cadre (règle 24, module global).
export default function Detections() {
  const toast = useToast();
  const billet = useBillet();
  const [filtres, setFiltres] = useState({ type: "", camera_id: "", recherche: "" });
  const [tri, setTri] = useState({ colonne: "", sens: "" });      // vide = ordre d'origine (le plus récent d'abord)
  const [page, setPage] = useState(1);
  const [donnees, setDonnees] = useState(null);
  const [cameras, setCameras] = useState([]);
  const [selection, setSelection] = useState(null);
  const [agrandie, setAgrandie] = useState(null);
  const [confirmation, setConfirmation] = useState(null);         // { type: "une", ligne } | { type: "toutes" }

  const charger = useCallback(async (annonce = false) => {
    if (annonce) toast.info("Actualisation du journal en cours…");
    const p = new URLSearchParams({ page: String(page), taille: String(TAILLE_PAGE) });
    if (filtres.type) p.set("type", filtres.type);
    if (filtres.camera_id) p.set("camera_id", filtres.camera_id);
    if (filtres.recherche.trim()) p.set("recherche", filtres.recherche.trim());
    if (tri.colonne) { p.set("tri", tri.colonne); p.set("sens", tri.sens); }
    try {
      const r = await api(`/detections?${p}`);
      setDonnees(r);
      if (annonce) toast.succes(`Journal relu : ${r.total} détection(s), ${r.lignes.length} affichée(s).`);
    } catch (err) {
      toast.erreur(err.message);
      setDonnees((d) => d || { total: 0, lignes: [] });
    }
  }, [filtres, tri, page, toast]);

  // Rechargement à chaque changement de filtre, de tri ou de page (court délai : on n'interroge pas à chaque lettre tapée)
  useEffect(() => { const m = setTimeout(() => charger(), 250); return () => clearTimeout(m); }, [charger]);
  useEffect(() => { api("/cameras").then(setCameras).catch(() => {}); }, []);

  const filtrer = (champ) => (e) => { setFiltres((f) => ({ ...f, [champ]: e.target.value })); setPage(1); };
  const trier = (suivant) => { setTri(suivant); setPage(1); };
  const pages = donnees ? Math.max(1, Math.ceil(donnees.total / TAILLE_PAGE)) : 1;

  const supprimer = async () => {
    const demande = confirmation;
    setConfirmation(null);
    try {
      if (demande.type === "toutes") {
        const r = await api("/detections", { methode: "DELETE" });
        toast.succes(`Journal vidé : ${r.effacees} détection(s) et leurs images effacées.`);
        setPage(1);
      } else {
        await api(`/detections/${demande.ligne.id}`, { methode: "DELETE" });
        toast.succes("Détection et image effacées.");
      }
      charger();
    } catch (err) {
      toast.erreur(err.message);
    }
  };

  return (
    <>
      <EnTete titre="Journal Des Détections" sousTitre={donnees ? `${donnees.total} détection(s) pour ces filtres.` : "Chargement…"}>
        <button type="button" className="btn-secondaire" onClick={() => charger(true)}><Picto nom="actualiser" />Actualiser</button>
        <button type="button" className="btn-secondaire hover:!text-red-600" onClick={() => setConfirmation({ type: "toutes" })} disabled={!donnees || !donnees.total}><Picto nom="corbeille" />Vider Le Journal</button>
      </EnTete>

      {/* Filtres */}
      <div className="carte no-print mb-4 grid gap-3 p-3 sm:grid-cols-3">
        <Champ libelle="Type de détection" picto="journal">
          <select className="input pl-9" value={filtres.type} onChange={filtrer("type")}>
            <option value="">{MODE_AUTONOME ? "Captures et visages" : "Visages et plaques"}</option>
            <option value="visage">Visages seulement</option>
            {MODE_AUTONOME ? <option value="capture">Captures seulement</option> : <option value="plaque">Plaques seulement</option>}
          </select>
        </Champ>
        <Champ libelle="Caméra" picto="camera">
          <select className="input pl-9" value={filtres.camera_id} onChange={filtrer("camera_id")}>
            <option value="">Toutes les caméras</option>
            {cameras.map((c) => <option key={c.id} value={c.id}>{c.nom}</option>)}
          </select>
        </Champ>
        <Champ libelle="Rechercher une plaque ou une caméra" picto="radar">
          <input className="input pl-9" value={filtres.recherche} onChange={filtrer("recherche")} maxLength={80} placeholder="11 AB 1234" />
        </Champ>
      </div>

      <div className="carte overflow-x-auto">
        <table className="tableau">
          <thead>
            <tr>
              <th>Image</th>
              <ThTri colonne="date" tri={tri} onTri={trier}>Date et heure</ThTri>
              <ThTri colonne="camera" tri={tri} onTri={trier}>Caméra</ThTri>
              <ThTri colonne="type" tri={tri} onTri={trier}>Type</ThTri>
              <ThTri colonne="texte" tri={tri} onTri={trier}>Plaque lue / détail</ThTri>
              <ThTri colonne="region" tri={tri} onTri={trier}>Pays estimé</ThTri>
              <ThTri colonne="confiance" tri={tri} onTri={trier} droite>Fiabilité</ThTri>
              <th className="text-right">Actions</th>
            </tr>
          </thead>
          <tbody>
            {donnees && donnees.lignes.map((d) => (
              <tr key={d.id} aria-selected={selection === d.id} onClick={() => setSelection(d.id)}>
                <td>
                  {d.vignette && billet
                    ? <button type="button" onClick={(e) => { e.stopPropagation(); setAgrandie(d); }} title="Agrandir l'image"><img src={adresseImage(`/detections/${d.id}/vignette.jpg`, billet)} alt="" loading="lazy" className="h-10 w-16 rounded object-cover" /></button>
                    : <span className="text-slate-300">—</span>}
                </td>
                <td className="whitespace-nowrap tabular-nums">{dateLisible(d.date)}</td>
                <td>{d.camera_nom}</td>
                <td>
                  <span className={`inline-flex items-center gap-1 rounded-full px-2 py-0.5 text-xs font-semibold ${d.type === "plaque" ? "bg-ambre-clair text-amber-800" : d.type === "capture" ? "bg-slate-100 text-slate-700" : "bg-primary-clair text-primary-dark"}`}>
                    <Picto nom={d.type === "plaque" ? "plaque" : d.type === "capture" ? "camera" : "visage"} className="h-3.5 w-3.5" />{d.type === "plaque" ? "Plaque" : d.type === "capture" ? "Capture" : "Visage"}
                  </span>
                </td>
                <td className={d.type === "plaque" ? "font-mono font-semibold" : ""}>{d.texte}</td>
                <td>{d.region}</td>
                <td className="nombre">{d.confiance !== null && d.confiance !== undefined ? `${Math.round(d.confiance * 100)} %` : ""}</td>
                <td className="text-right">
                  <button type="button" className="btn-picto hover:!text-red-600" onClick={(e) => { e.stopPropagation(); setConfirmation({ type: "une", ligne: d }); }} aria-label="Supprimer cette détection" title="Supprimer"><Picto nom="corbeille" /></button>
                </td>
              </tr>
            ))}
            {donnees && !donnees.lignes.length && <tr><td colSpan={8} className="py-8 text-center text-slate-500">Aucune détection pour ces filtres.</td></tr>}
          </tbody>
        </table>
      </div>

      {/* Pagination */}
      {donnees && pages > 1 && (
        <div className="no-print mt-3 flex items-center justify-center gap-3 text-sm">
          <button type="button" className="btn-secondaire" onClick={() => setPage((n) => Math.max(1, n - 1))} disabled={page <= 1}>Précédent</button>
          <span className="tabular-nums">Page {page} / {pages}</span>
          <button type="button" className="btn-secondaire" onClick={() => setPage((n) => Math.min(pages, n + 1))} disabled={page >= pages}>Suivant</button>
        </div>
      )}

      {agrandie && (
        <div className="fixed inset-0 z-[120] flex flex-col items-center justify-center gap-3 bg-nuit-950/85 p-4" onClick={() => setAgrandie(null)} role="dialog" aria-modal="true" aria-label="Image de la détection">
          <img src={adresseImage(`/detections/${agrandie.id}/vignette.jpg`, billet)} alt="" className="max-h-[80vh] max-w-full rounded-xl" />
          <p className="text-sm text-white">{agrandie.camera_nom} · {dateLisible(agrandie.date)}{agrandie.texte ? ` · ${agrandie.texte}` : ""}</p>
        </div>
      )}
      {confirmation && (
        <Confirmation
          titre={confirmation.type === "toutes" ? "Vider Le Journal" : "Supprimer La Détection"}
          message={confirmation.type === "toutes" ? "Effacer TOUTES les détections et leurs images ? Cette action est définitive." : "Effacer cette détection et son image ? Cette action est définitive."}
          libelle={confirmation.type === "toutes" ? "Tout Effacer" : "Supprimer"} onConfirmer={supprimer} onFermer={() => setConfirmation(null)} />
      )}
    </>
  );
}
