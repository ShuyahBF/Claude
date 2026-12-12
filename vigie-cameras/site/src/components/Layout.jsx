import { NavLink } from "react-router-dom";
import Picto from "@/components/Picto";
import AlerteStockage from "@/components/AlerteStockage";
import { MODE_AUTONOME, MODE_DEMO, MODE_LOCAL } from "@/lib/api";
import { titreMenu } from "@/lib/titreMenu";
import { VERSION } from "@/version";

// Cadre commun des écrans : menu à gauche sur grand écran, barre d'onglets en bas sur téléphone.
// Les libellés du menu passent TOUS par titreMenu (règle 18 : majuscule à chaque mot).
const MENU = [
  { vers: "/", libelle: "caméras", picto: "camera", exact: true },
  { vers: "/detections", libelle: "journal des détections", court: "détections", picto: "journal" },
  { vers: "/reglages", libelle: "réglages", picto: "reglages" },
];

export default function Layout({ onDeconnexion, children }) {
  const pontAndroid = typeof window !== "undefined" ? window.VigieAndroid : null;
  const classeLien = ({ isActive }) =>
    `flex items-center gap-3 rounded-lg px-3 py-2.5 text-sm font-medium transition ${isActive ? "bg-primary text-white" : "text-white/75 hover:bg-white/10 hover:text-white"}`;
  const classeOnglet = ({ isActive }) =>
    `flex min-h-[56px] flex-1 flex-col items-center justify-center gap-0.5 text-[11px] font-medium ${isActive ? "text-ambre" : "text-white/70"}`;

  return (
    <div className="min-h-screen md:flex">
      {/* Menu latéral (tablette et ordinateur) */}
      <aside className="no-print hidden w-60 shrink-0 flex-col bg-nuit-900 p-4 text-white md:flex">
        <div className="mb-6 flex items-center gap-3 px-1">
          <img src={`${import.meta.env.BASE_URL}icone.svg`} alt="" className="h-10 w-10" />
          <div>
            <div className="text-lg font-bold leading-tight">Vigie</div>
            <div className="text-xs text-white/60">{MODE_AUTONOME ? "Mode autonome" : "Caméras et détections"}</div>
          </div>
        </div>
        <nav className="flex-1 space-y-1" aria-label="Menu principal">
          {MENU.map((m) => (
            <NavLink key={m.vers} to={m.vers} end={m.exact} className={classeLien}>
              <Picto nom={m.picto} />{titreMenu(m.libelle)}
            </NavLink>
          ))}
        </nav>
        {!MODE_LOCAL && (
          <button type="button" onClick={onDeconnexion} className="flex items-center gap-3 rounded-lg px-3 py-2.5 text-sm font-medium text-white/75 hover:bg-white/10 hover:text-white">
            <Picto nom="sortie" />{titreMenu("se déconnecter")}
          </button>
        )}
        <div className="mt-3 px-3 text-xs text-white/40">Version {VERSION}</div>
      </aside>

      <main className="min-w-0 flex-1 px-3 pb-24 pt-4 sm:px-6 md:pb-8">
        {/* Mode découverte : on le dit clairement, et l'adresse de la passerelle se définit d'ici */}
        {MODE_DEMO && (
          <div className="no-print mb-4 flex flex-wrap items-center gap-3 rounded-xl border border-ambre/60 bg-ambre-clair px-4 py-2.5 text-sm text-amber-900" role="status">
            <span className="flex-1"><b>Mode découverte</b> : les caméras et les détections sont fictives. Définissez l'adresse de la passerelle pour utiliser vos vraies caméras.</span>
            {pontAndroid && <button type="button" className="btn-primaire" onClick={() => pontAndroid.changerAdresse()}><Picto nom="lien" />Définir L'adresse De La Passerelle</button>}
          </div>
        )}
        {/* Mode autonome : alerte dès que l'espace de stockage du téléphone passe sous le seuil choisi */}
        {MODE_AUTONOME && <AlerteStockage />}
        {children}
      </main>

      {/* Barre d'onglets (téléphone) */}
      <nav className="no-print fixed inset-x-0 bottom-0 z-50 flex bg-nuit-900 pb-[env(safe-area-inset-bottom)] md:hidden" aria-label="Menu principal">
        {MENU.map((m) => (
          <NavLink key={m.vers} to={m.vers} end={m.exact} className={classeOnglet}>
            <Picto nom={m.picto} />{titreMenu(m.court || m.libelle)}
          </NavLink>
        ))}
        {!MODE_LOCAL && (
          <button type="button" onClick={onDeconnexion} className="flex min-h-[56px] flex-1 flex-col items-center justify-center gap-0.5 text-[11px] font-medium text-white/70">
            <Picto nom="sortie" />{titreMenu("quitter")}
          </button>
        )}
      </nav>
    </div>
  );
}
