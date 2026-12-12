import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import Picto from "@/components/Picto";
import { api } from "@/lib/api";
import { niveauLisible } from "@/lib/stockage";

// Mode autonome — bandeau d'ALERTE du stockage, en haut de chaque écran : il apparaît dès que l'espace libre passe sous le
// seuil choisi (10 % par défaut) ou que l'espace est plein. Relu toutes les minutes et à chaque retour dans l'application.
export default function AlerteStockage() {
  const [etat, setEtat] = useState(null);

  useEffect(() => {
    let actif = true;
    const lire = () => api("/stockage").then((e) => { if (actif) setEtat(e); }).catch(() => {});
    lire();
    const minuteur = setInterval(lire, 60000);
    const surRetour = () => { if (document.visibilityState === "visible") lire(); };
    document.addEventListener("visibilitychange", surRetour);
    // L'écran Réglages prévient quand le stockage vient d'être modifié
    window.addEventListener("vigie:stockage", lire);
    return () => { actif = false; clearInterval(minuteur); document.removeEventListener("visibilitychange", surRetour); window.removeEventListener("vigie:stockage", lire); };
  }, []);

  if (!etat || etat.niveau === "ok") return null;
  const niveau = niveauLisible(etat);
  return (
    <div className={`no-print mb-4 flex flex-wrap items-center gap-3 rounded-xl border px-4 py-2.5 text-sm ${niveau.cadre}`} role="alert">
      <Picto nom="alerte" className="h-5 w-5 shrink-0" />
      <span className="flex-1"><b>{niveau.titre}.</b> {niveau.detail}</span>
      <Link to="/reglages" className="btn-secondaire"><Picto nom="stockage" />Gérer Le Stockage</Link>
    </div>
  );
}
