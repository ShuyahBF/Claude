import { useEffect, useState } from "react";
import { MODE_LOCAL } from "@/lib/api";
import { VERSION } from "@/version";

// Nouvelle version : une page restée ouverte garde l'ancien code après une mise à jour de la passerelle. Toutes les 5 minutes
// et au retour sur l'onglet, le site compare sa version à celle de la passerelle ; différente → bandeau
// « Actualiser maintenant » / « Plus tard » (personne ne reste sur une page périmée sans le savoir).
const INTERVALLE_MS = 5 * 60 * 1000;

export default function MiseAJourSite() {
  const [nouvelle, setNouvelle] = useState("");
  const [reportee, setReportee] = useState("");

  useEffect(() => {
    if (MODE_LOCAL) return undefined;                      // site embarqué dans l'application : pas de passerelle à interroger
    let actif = true;
    const verifier = () => fetch("/api/version", { cache: "no-store" }).then((r) => r.json())
      .then((d) => { if (actif && d.version && d.version !== VERSION) setNouvelle(d.version); })
      .catch(() => { /* passerelle injoignable : on réessaiera */ });
    verifier();
    const minuteur = setInterval(verifier, INTERVALLE_MS);
    const surRetour = () => { if (document.visibilityState === "visible") verifier(); };
    document.addEventListener("visibilitychange", surRetour);
    return () => { actif = false; clearInterval(minuteur); document.removeEventListener("visibilitychange", surRetour); };
  }, []);

  if (!nouvelle || nouvelle === reportee) return null;
  return (
    <div className="no-print fixed inset-x-0 top-0 z-[150] flex flex-wrap items-center justify-center gap-3 bg-ambre px-4 py-2 text-sm font-medium text-encre shadow-lg" role="status">
      <span>Une nouvelle version de Vigie est installée ({nouvelle}).</span>
      <button type="button" className="rounded-full bg-nuit-900 px-3 py-1 font-semibold text-white" onClick={() => window.location.reload()}>Actualiser maintenant</button>
      <button type="button" className="rounded-full px-3 py-1 underline" onClick={() => setReportee(nouvelle)}>Plus tard</button>
    </div>
  );
}
