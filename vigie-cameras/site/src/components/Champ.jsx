import Picto from "@/components/Picto";

// Un champ de fenêtre de saisie (règle 16) : libellé AU-DESSUS, astérisque si obligatoire, pictogramme DANS le champ, aide dessous.
// `children` est le champ lui-même (<input className="input pl-9" …>, <select>, <ChampMotDePasse>…).
export default function Champ({ libelle, picto, obligatoire = false, aide = "", children, className = "" }) {
  return (
    <label className={`block ${className}`}>
      <span className="mb-1 block text-xs font-semibold text-slate-700">
        {libelle}{obligatoire && <span className="ml-0.5 text-red-600" title="Champ obligatoire">*</span>}
      </span>
      <span className="relative block">
        {picto && <span className="pointer-events-none absolute inset-y-0 left-0 z-10 flex w-9 items-center justify-center text-slate-400"><Picto nom={picto} className="h-4 w-4" /></span>}
        {children}
      </span>
      {aide && <span className="mt-1 block text-xs text-slate-500">{aide}</span>}
    </label>
  );
}
