import { useCallback, useEffect, useState } from "react";
import { Navigate, Route, Routes } from "react-router-dom";
import Layout from "@/components/Layout";
import MiseAJourSite from "@/components/MiseAJourSite";
import { api, garderJeton, lireJeton, oublierJeton } from "@/lib/api";
import Acces from "@/pages/Acces";
import Cameras from "@/pages/Cameras";
import Detections from "@/pages/Detections";
import Direct from "@/pages/Direct";
import Reglages from "@/pages/Reglages";

// Application Vigie : tant qu'on n'est pas connecté, seul l'écran d'accès existe (création du mot de passe au premier
// lancement, sinon connexion). Une fois connecté : le menu et les quatre écrans.
export default function App() {
  const [etat, setEtat] = useState(null);                  // null = en cours de lecture ; { initialise }
  const [connecte, setConnecte] = useState(!!lireJeton());
  const [erreur, setErreur] = useState("");

  const lireEtat = useCallback(() => {
    setErreur("");
    api("/etat").then(setEtat).catch((e) => setErreur(e.message));
  }, []);

  useEffect(() => {
    lireEtat();
    // Session expirée détectée par un appel : retour à l'écran de connexion
    const surDeconnexion = () => setConnecte(false);
    window.addEventListener("vigie:deconnecte", surDeconnexion);
    return () => window.removeEventListener("vigie:deconnecte", surDeconnexion);
  }, [lireEtat]);

  const ouvrirSession = (jeton) => { garderJeton(jeton); setConnecte(true); setEtat((e) => ({ ...e, initialise: true })); };
  const fermerSession = () => {
    api("/deconnexion", { methode: "POST" }).catch(() => {});
    oublierJeton();
    setConnecte(false);
  };

  if (erreur) {
    return (
      <div className="flex min-h-screen flex-col items-center justify-center gap-4 bg-nuit-900 p-6 text-center text-white">
        <p className="max-w-sm">{erreur}</p>
        <button type="button" className="btn-primaire" onClick={lireEtat}>Réessayer</button>
      </div>
    );
  }
  if (!etat) return <div className="flex min-h-screen items-center justify-center bg-nuit-900 text-white">Chargement…</div>;
  if (!connecte || !etat.initialise) return <><MiseAJourSite /><Acces premierLancement={!etat.initialise} onConnecte={ouvrirSession} /></>;

  return (
    <>
      <MiseAJourSite />
      <Layout onDeconnexion={fermerSession}>
        <Routes>
          <Route path="/" element={<Cameras />} />
          <Route path="/cameras/:id" element={<Direct />} />
          <Route path="/detections" element={<Detections />} />
          <Route path="/reglages" element={<Reglages onJeton={garderJeton} />} />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </Layout>
    </>
  );
}
