import { useEffect } from "react";
import Picto from "@/components/Picto";

// Fenêtre modale de Vigie (règles 11 et 16) : bandeau d'en-tête avec pastille de pictogramme et titre, corps qui défile,
// pied fixe (boutons). `largeur` : classe Tailwind de largeur maximale. Échap ou la croix ferment la fenêtre.
export default function Fenetre({ titre, picto = "camera", largeur = "max-w-2xl", onFermer, pied = null, children }) {
  useEffect(() => {
    const surTouche = (e) => { if (e.key === "Escape") onFermer(); };
    window.addEventListener("keydown", surTouche);
    return () => window.removeEventListener("keydown", surTouche);
  }, [onFermer]);

  return (
    <div className="fixed inset-0 z-[100] flex items-end justify-center bg-nuit-950/60 p-0 sm:items-center sm:p-4" role="dialog" aria-modal="true" aria-label={titre}>
      <div className={`flex max-h-[94vh] w-full ${largeur} flex-col overflow-hidden rounded-t-2xl bg-white shadow-2xl sm:rounded-2xl`}>
        <div className="flex items-center gap-3 bg-nuit-900 px-4 py-3 text-white">
          <span className="flex h-9 w-9 items-center justify-center rounded-full bg-primary"><Picto nom={picto} /></span>
          <h2 className="flex-1 text-base font-semibold">{titre}</h2>
          <button type="button" className="flex h-11 w-11 items-center justify-center rounded-lg text-white/70 hover:bg-white/10 hover:text-white" onClick={onFermer} aria-label="Fermer la fenêtre" title="Fermer">
            <Picto nom="fermer" />
          </button>
        </div>
        <div className="flex-1 space-y-4 overflow-y-auto p-4">{children}</div>
        {pied && <div className="flex flex-wrap items-center justify-end gap-2 border-t border-slate-200 bg-slate-50 px-4 py-3">{pied}</div>}
      </div>
    </div>
  );
}
