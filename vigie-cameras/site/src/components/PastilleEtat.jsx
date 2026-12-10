// Pastille d'état du direct d'une caméra (rendu par la passerelle : arret | connexion | en_direct | erreur).
const ETATS = {
  en_direct: { libelle: "En direct", classe: "bg-emerald-100 text-emerald-800", point: "bg-emerald-500 animate-pulse" },
  connexion: { libelle: "Connexion…", classe: "bg-ambre-clair text-amber-800", point: "bg-ambre" },
  erreur: { libelle: "Injoignable", classe: "bg-red-100 text-red-800", point: "bg-red-500" },
  arret: { libelle: "À l'arrêt", classe: "bg-slate-100 text-slate-600", point: "bg-slate-400" },
};

export default function PastilleEtat({ etat }) {
  const e = ETATS[etat] || ETATS.arret;
  return (
    <span className={`inline-flex items-center gap-1.5 rounded-full px-2.5 py-1 text-xs font-semibold ${e.classe}`}>
      <span className={`h-2 w-2 rounded-full ${e.point}`} />{e.libelle}
    </span>
  );
}
