import { useCallback, useEffect, useState } from "react";
import { Link } from "react-router-dom";
import Confirmation from "@/components/Confirmation";
import EnTete from "@/components/EnTete";
import FenetreCamera from "@/components/FenetreCamera";
import FenetreReseau from "@/components/FenetreReseau";
import PastilleEtat from "@/components/PastilleEtat";
import Picto from "@/components/Picto";
import { useToast } from "@/components/Toast";
import { MODE_AUTONOME, api } from "@/lib/api";
import { octetsLisibles } from "@/lib/stockage";

// Écran d'accueil : les caméras paramétrées (une carte par caméra), les compteurs du jour, et les deux façons d'en ajouter :
// « Nouvelle Caméra » (formulaire) ou « Chercher Sur Le Réseau » (tous les appareils du réseau, dont les caméras ONVIF).
export default function Cameras() {
  const toast = useToast();
  const [cameras, setCameras] = useState(null);
  const [resume, setResume] = useState(null);
  const [reference, setReference] = useState(null);
  const [fenetre, setFenetre] = useState(null);           // { type: "camera", camera } | { type: "reseau" } | { type: "supprimer", camera }

  // `annonce` = vrai quand l'utilisateur a appuyé sur « Actualiser » : toast « en cours » puis toast de résultat (règle 17)
  const charger = useCallback(async (annonce = false) => {
    if (annonce) toast.info("Actualisation des caméras en cours…");
    try {
      const [liste, compteurs] = await Promise.all([api("/cameras"), api("/resume")]);
      setCameras(liste);
      setResume(compteurs);
      if (annonce) toast.succes(`${liste.length} caméra(s) relue(s), ${compteurs.en_direct} en direct.`);
    } catch (err) {
      toast.erreur(err.message);
      setCameras((c) => c || []);
    }
  }, [toast]);

  // Mode autonome : le direct est un écran de l'application ; à son retour, les compteurs (images gardées, espace) sont relus
  useEffect(() => {
    if (!MODE_AUTONOME) return undefined;
    const surRetour = () => { if (document.visibilityState === "visible") charger(); };
    document.addEventListener("visibilitychange", surRetour);
    return () => document.removeEventListener("visibilitychange", surRetour);
  }, [charger]);

  // Mode autonome : ouvre le direct de la caméra dans l'écran vidéo de l'application
  const ouvrirDirect = async (camera) => {
    toast.info(`Ouverture du direct de « ${camera.nom} » en cours…`);
    try {
      const r = await api(`/cameras/${camera.id}/ouvrir`, { methode: "POST" });
      // (caméra réglée « pilotable » mais qui n'a pas répondu : le direct est ouvert quand même, on dit pourquoi les flèches manquent)
      if (r && r.avertissement) toast.erreur(r.avertissement);
    } catch (err) {
      toast.erreur(err.message);
    }
  };

  useEffect(() => {
    charger();
    api("/reference").then(setReference).catch((err) => toast.erreur(err.message));
  }, [charger, toast]);

  const supprimer = async (camera) => {
    setFenetre(null);
    try {
      await api(`/cameras/${camera.id}`, { methode: "DELETE" });
      toast.succes(`Caméra « ${camera.nom} » supprimée. Ses détections restent au journal.`);
      charger();
    } catch (err) {
      toast.erreur(err.message);
    }
  };

  // Dans l'application Android seulement : le pont ouvre l'écran « Ce téléphone comme caméra » (envoi des images à la passerelle)
  const pontAndroid = typeof window !== "undefined" ? window.VigieAndroid : null;
  const peutFilmer = !MODE_AUTONOME && !!(pontAndroid && typeof pontAndroid.ouvrirModeCamera === "function");

  const nomProtocole = (code) => (reference ? (reference.protocoles.find((p) => p.code === code) || {}).nom || code : code).split(" — ")[0];

  return (
    <>
      <EnTete titre="Caméras" sousTitre="Paramétrez vos caméras, puis ouvrez le direct pour voir les détections.">
        <button type="button" className="btn-secondaire" onClick={() => charger(true)}><Picto nom="actualiser" />Actualiser</button>
        {peutFilmer && <button type="button" className="btn-secondaire" onClick={() => pontAndroid.ouvrirModeCamera()}><Picto nom="camera" />Ce Téléphone Comme Caméra</button>}
        <button type="button" className="btn-secondaire" onClick={() => setFenetre({ type: "reseau" })} disabled={!reference}><Picto nom="radar" />Chercher Sur Le Réseau</button>
        <button type="button" className="btn-primaire" onClick={() => setFenetre({ type: "camera", camera: null })} disabled={!reference}><Picto nom="plus" />Nouvelle Caméra</button>
      </EnTete>

      {/* Compteurs */}
      {resume && (
        <div className="mb-4 grid grid-cols-2 gap-3 lg:grid-cols-4">
          {(MODE_AUTONOME ? [
            { libelle: "Caméras", valeur: resume.cameras, picto: "camera", couleur: "text-primary" },
            { libelle: "Captures aujourd'hui", valeur: resume.aujourd_hui.capture, picto: "journal", couleur: "text-emerald-600" },
            { libelle: "Visages aujourd'hui", valeur: resume.aujourd_hui.visage, picto: "visage", couleur: "text-primary" },
            { libelle: `Espace libre (${resume.stockage.restant_pct} %)`, valeur: octetsLisibles(resume.stockage.restant), picto: "stockage", couleur: resume.stockage.niveau === "ok" ? "text-primary" : "text-amber-600" },
          ] : [
            { libelle: "Caméras", valeur: resume.cameras, picto: "camera", couleur: "text-primary" },
            { libelle: "En direct", valeur: resume.en_direct, picto: "direct", couleur: "text-emerald-600" },
            { libelle: "Visages aujourd'hui", valeur: resume.aujourd_hui.visage, picto: "visage", couleur: "text-primary" },
            { libelle: "Plaques aujourd'hui", valeur: resume.aujourd_hui.plaque, picto: "plaque", couleur: "text-amber-600" },
          ]).map((c) => (
            <div key={c.libelle} className="carte flex items-center gap-3 p-3">
              <Picto nom={c.picto} className={`h-8 w-8 ${c.couleur}`} />
              <div><div className="text-2xl font-bold tabular-nums leading-none">{c.valeur}</div><div className="text-xs text-slate-600">{c.libelle}</div></div>
            </div>
          ))}
        </div>
      )}

      {cameras === null && <p className="text-sm text-slate-500">Chargement des caméras…</p>}
      {cameras && !cameras.length && (
        <div className="carte flex flex-col items-center gap-3 p-8 text-center">
          <Picto nom="camera" className="h-12 w-12 text-slate-300" />
          <p className="font-semibold">Aucune caméra pour l'instant</p>
          <p className="max-w-md text-sm text-slate-600">Ajoutez une caméra par son adresse (« Nouvelle Caméra ») ou laissez {MODE_AUTONOME ? "Vigie" : "la passerelle"} trouver celles du réseau (« Chercher Sur Le Réseau »).</p>
        </div>
      )}

      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
        {(cameras || []).map((c) => (
          <div key={c.id} className="carte flex flex-col overflow-hidden">
            <div className="flex items-start gap-3 p-4">
              <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-primary-clair text-primary"><Picto nom="camera" /></span>
              <div className="min-w-0 flex-1">
                <div className="truncate font-semibold">{c.nom}</div>
                <div className="truncate text-xs text-slate-600">{c.emplacement || "Emplacement non précisé"}</div>
              </div>
              {!MODE_AUTONOME && <PastilleEtat etat={c.direct.etat} />}
            </div>
            <div className="space-y-1 px-4 pb-3 text-xs text-slate-600">
              <div><span className="font-semibold text-encre">{nomProtocole(c.protocole)}</span>{c.fabricant ? ` · ${c.fabricant}` : ""}</div>
              <div className="truncate font-mono" title={c.adresse}>{c.adresse}</div>
              {c.direct.etat === "erreur" && <div className="text-red-700">{c.direct.message}</div>}
              <div className="flex flex-wrap gap-1.5 pt-1">
                {c.detecter_visages && <span className="inline-flex items-center gap-1 rounded-full bg-primary-clair px-2 py-0.5 font-medium text-primary-dark"><Picto nom="visage" className="h-3.5 w-3.5" />Visages</span>}
                {c.detecter_plaques && <span className="inline-flex items-center gap-1 rounded-full bg-ambre-clair px-2 py-0.5 font-medium text-amber-800"><Picto nom="plaque" className="h-3.5 w-3.5" />Plaques</span>}
                {c.surveillance && <span className="rounded-full bg-slate-100 px-2 py-0.5 font-medium text-slate-700">Surveillance continue</span>}
              </div>
            </div>
            <div className="mt-auto flex items-center gap-1 border-t border-slate-100 px-2 py-1">
              {MODE_AUTONOME
                ? <button type="button" className="btn-primaire mr-auto" onClick={() => ouvrirDirect(c)}><Picto nom="direct" />Voir Le Direct</button>
                : <Link to={`/cameras/${c.id}`} className="btn-primaire mr-auto"><Picto nom="direct" />Voir Le Direct</Link>}
              <button type="button" className="btn-picto" onClick={() => setFenetre({ type: "camera", camera: c })} aria-label={`Modifier ${c.nom}`} title="Modifier" disabled={!reference}><Picto nom="crayon" /></button>
              <button type="button" className="btn-picto hover:!text-red-600" onClick={() => setFenetre({ type: "supprimer", camera: c })} aria-label={`Supprimer ${c.nom}`} title="Supprimer"><Picto nom="corbeille" /></button>
            </div>
          </div>
        ))}
      </div>

      {fenetre && fenetre.type === "camera" && (
        <FenetreCamera camera={fenetre.camera} reference={reference} onFermer={() => setFenetre(null)} onEnregistree={() => { setFenetre(null); charger(); }} />
      )}
      {fenetre && fenetre.type === "reseau" && <FenetreReseau reference={reference} onFermer={() => setFenetre(null)} onImportees={() => charger()} />}
      {fenetre && fenetre.type === "supprimer" && (
        <Confirmation titre="Supprimer La Caméra" message={`Supprimer la caméra « ${fenetre.camera.nom} » ? Les détections déjà enregistrées restent au journal.`}
          onConfirmer={() => supprimer(fenetre.camera)} onFermer={() => setFenetre(null)} />
      )}
    </>
  );
}
