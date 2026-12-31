import { useCallback, useEffect, useRef, useState } from "react";
import { Link, useParams } from "react-router-dom";
import EnTete from "@/components/EnTete";
import PastilleEtat from "@/components/PastilleEtat";
import PavePilotage from "@/components/PavePilotage";
import Picto from "@/components/Picto";
import { useToast } from "@/components/Toast";
import { adresseImage, api } from "@/lib/api";
import { useBillet } from "@/lib/billet";
import { dateLisible } from "@/lib/formulaire";

// Le DIRECT d'une caméra : la vidéo (suite d'images envoyée par la passerelle, cadres déjà tracés : sarcelle = visage,
// ambre = plaque avec le texte lu), l'état du flux, et les dernières détections de cette caméra.
// Tant que cet écran est ouvert, il signale à la passerelle toutes les 2 secondes qu'on regarde : la caméra reste en marche.
export default function Direct() {
  const { id } = useParams();
  const toast = useToast();
  const billet = useBillet();
  const [camera, setCamera] = useState(null);
  const [etat, setEtat] = useState({ etat: "connexion", message: "", ips: 0, largeur: 0, hauteur: 0, visages: 0, plaques: [] });
  const [detections, setDetections] = useState([]);
  const [agrandie, setAgrandie] = useState(null);
  const image = useRef(null);
  // Le billet de la vidéo est figé à l'ouverture : le renouveler toutes les 4 minutes ne doit pas couper le direct
  const [billetVideo, setBilletVideo] = useState("");
  useEffect(() => { if (billet && !billetVideo) setBilletVideo(billet); }, [billet, billetVideo]);

  const lireDetections = useCallback(async (annonce = false) => {
    if (annonce) toast.info("Actualisation des détections en cours…");
    try {
      const r = await api(`/detections?camera_id=${id}&taille=12`);
      setDetections(r.lignes);
      if (annonce) toast.succes(`${r.lignes.length} dernière(s) détection(s) relue(s) sur ${r.total}.`);
    } catch (err) {
      if (annonce) toast.erreur(err.message);
    }
  }, [id, toast]);

  useEffect(() => {
    let actif = true;
    api("/cameras").then((liste) => { if (actif) setCamera(liste.find((c) => String(c.id) === String(id)) || false); }).catch((err) => toast.erreur(err.message));
    const battre = () => api(`/cameras/${id}/etat?regarder=true`).then((e) => { if (actif) setEtat(e); }).catch(() => {});
    battre();
    lireDetections();
    const m1 = setInterval(battre, 2000);
    const m2 = setInterval(() => lireDetections(), 5000);
    const balise = image.current;
    return () => {
      actif = false;
      clearInterval(m1);
      clearInterval(m2);
      if (balise) balise.src = "";                       // referme la connexion vidéo en quittant l'écran
    };
  }, [id, lireDetections, toast]);

  if (camera === false) {
    return <div className="carte p-6 text-center"><p className="mb-3">Cette caméra n'existe plus.</p><Link to="/" className="btn-primaire">Retour Aux Caméras</Link></div>;
  }

  return (
    <>
      <EnTete titre={camera ? camera.nom : "Direct"} sousTitre={camera ? camera.emplacement || camera.adresse : ""}>
        <PastilleEtat etat={etat.etat} />
        <Link to="/" className="btn-secondaire"><Picto nom="retour" />Caméras</Link>
      </EnTete>

      <div className="grid gap-4 lg:grid-cols-[minmax(0,1fr)_20rem]">
        <div>
          <div className="relative overflow-hidden rounded-xl bg-nuit-950">
            {billetVideo && <img ref={image} src={adresseImage(`/cameras/${id}/direct.mjpg`, billetVideo)} alt={`Direct de la caméra ${camera ? camera.nom : ""}`} className="mx-auto block max-h-[72vh] w-full object-contain" />}
            {etat.etat !== "en_direct" && (
              <div className="absolute inset-0 flex flex-col items-center justify-center gap-2 bg-nuit-950/80 p-6 text-center text-white">
                <Picto nom={etat.etat === "erreur" ? "alerte" : "horloge"} className="h-9 w-9 text-ambre" />
                <p className="font-semibold">{etat.etat === "erreur" ? "Caméra injoignable" : "Connexion à la caméra en cours…"}</p>
                {etat.message && <p className="max-w-md text-sm text-white/80">{etat.message}</p>}
              </div>
            )}
          </div>
          {/* État chiffré du flux et des détections en cours */}
          <div className="mt-3 flex flex-wrap items-center gap-2 text-sm">
            <span className="carte px-3 py-1.5 tabular-nums">{etat.largeur ? `${etat.largeur} × ${etat.hauteur}` : "—"}</span>
            <span className="carte px-3 py-1.5 tabular-nums">{etat.ips} images / s</span>
            {camera && camera.detecter_visages && (
              <span className="inline-flex items-center gap-1.5 rounded-xl border border-primary/30 bg-primary-clair px-3 py-1.5 font-medium text-primary-dark">
                <Picto nom="visage" className="h-4 w-4" />{etat.visages} visage{etat.visages > 1 ? "s" : ""} à l'image
              </span>
            )}
            {camera && camera.detecter_plaques && (
              <span className="inline-flex items-center gap-1.5 rounded-xl border border-ambre/50 bg-ambre-clair px-3 py-1.5 font-medium text-amber-900">
                <Picto nom="plaque" className="h-4 w-4" />{etat.plaques.length ? etat.plaques.join(" · ") : "aucune plaque à l'image"}
              </span>
            )}
            {camera && !camera.detecter_visages && !camera.detecter_plaques && <span className="text-slate-600">Aucune détection activée sur cette caméra (bouton crayon de la fiche).</span>}
          </div>
          {/* Caméra motorisée : flèches, zoom et positions mémorisées */}
          {camera && camera.pilotage && <PavePilotage camera={camera} />}
        </div>

        {/* Dernières détections de cette caméra */}
        <aside className="carte flex flex-col">
          <div className="flex items-center gap-2 border-b border-slate-200 px-3 py-2">
            <h2 className="flex-1 text-sm font-semibold">Dernières Détections</h2>
            <button type="button" className="btn-picto" onClick={() => lireDetections(true)} aria-label="Actualiser les détections" title="Actualiser"><Picto nom="actualiser" /></button>
          </div>
          {!detections.length && <p className="p-4 text-sm text-slate-500">Rien pour l'instant. Un visage ou une plaque vu par la caméra apparaîtra ici.</p>}
          <ul className="max-h-[70vh] divide-y divide-slate-100 overflow-y-auto">
            {detections.map((d) => (
              <li key={d.id} className="flex items-center gap-3 px-3 py-2">
                {d.vignette && billet
                  ? <button type="button" onClick={() => setAgrandie(d)} title="Agrandir l'image"><img src={adresseImage(`/detections/${d.id}/vignette.jpg`, billet)} alt="" loading="lazy" className="h-12 w-16 rounded object-cover" /></button>
                  : <span className="flex h-12 w-16 items-center justify-center rounded bg-slate-100 text-slate-400"><Picto nom={d.type === "plaque" ? "plaque" : "visage"} /></span>}
                <div className="min-w-0 flex-1">
                  <div className={`truncate text-sm font-semibold ${d.type === "plaque" ? "font-mono text-amber-800" : "text-primary-dark"}`}>{d.texte || (d.type === "plaque" ? "Plaque illisible" : "Visage")}</div>
                  <div className="text-xs text-slate-500">{dateLisible(d.date)}</div>
                </div>
              </li>
            ))}
          </ul>
          <Link to="/detections" className="border-t border-slate-200 px-3 py-2 text-center text-sm font-semibold text-primary hover:bg-slate-50">Tout Le Journal</Link>
        </aside>
      </div>

      {agrandie && (
        <div className="fixed inset-0 z-[120] flex items-center justify-center bg-nuit-950/85 p-4" onClick={() => setAgrandie(null)} role="dialog" aria-modal="true" aria-label="Image de la détection">
          <img src={adresseImage(`/detections/${agrandie.id}/vignette.jpg`, billet)} alt="" className="max-h-[85vh] max-w-full rounded-xl" />
        </div>
      )}
    </>
  );
}
