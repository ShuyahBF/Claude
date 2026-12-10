import { useState } from "react";
import Champ from "@/components/Champ";
import ChampMotDePasse from "@/components/ChampMotDePasse";
import Picto from "@/components/Picto";
import { useToast } from "@/components/Toast";
import { api } from "@/lib/api";

// Écran d'accès. Premier lancement : on CHOISIT le mot de passe de la passerelle (saisi deux fois). Ensuite : connexion.
// Les images de surveillance ne sont jamais accessibles sans ce mot de passe.
export default function Acces({ premierLancement, onConnecte }) {
  const toast = useToast();
  const [motDePasse, setMotDePasse] = useState("");
  const [confirmation, setConfirmation] = useState("");
  const [enCours, setEnCours] = useState(false);

  const valider = async (e) => {
    e.preventDefault();
    if (premierLancement && motDePasse.length < 8) return toast.erreur("Le mot de passe doit avoir 8 caractères au moins.");
    if (premierLancement && motDePasse !== confirmation) return toast.erreur("Les deux saisies du mot de passe sont différentes.");
    setEnCours(true);
    try {
      const r = await api(premierLancement ? "/initialiser" : "/connexion", { methode: "POST", corps: { mot_de_passe: motDePasse } });
      onConnecte(r.jeton);
    } catch (err) {
      toast.erreur(err.message);
    } finally {
      setEnCours(false);
    }
    return undefined;
  };

  return (
    <div className="flex min-h-screen items-center justify-center bg-nuit-900 p-4">
      <form onSubmit={valider} className="w-full max-w-sm overflow-hidden rounded-2xl bg-white shadow-2xl">
        <div className="flex items-center gap-3 bg-nuit-800 px-5 py-4 text-white">
          <img src={`${import.meta.env.BASE_URL}icone.svg`} alt="" className="h-11 w-11" />
          <div>
            <div className="text-lg font-bold leading-tight">Vigie</div>
            <div className="text-xs text-white/70">{premierLancement ? "Premier lancement de la passerelle" : "Caméras et détections"}</div>
          </div>
        </div>
        <div className="space-y-4 p-5">
          {premierLancement && (
            <p className="rounded-lg border-l-4 border-ambre bg-ambre-clair px-3 py-2 text-sm text-encre">
              Choisissez le mot de passe qui protégera l'accès aux caméras. Il sera demandé sur chaque appareil.
            </p>
          )}
          <Champ libelle={premierLancement ? "Nouveau mot de passe" : "Mot de passe"} picto="cadenas" obligatoire aide={premierLancement ? "8 caractères au moins." : ""}>
            <ChampMotDePasse className="input pl-9" value={motDePasse} onChange={(e) => setMotDePasse(e.target.value)} autoFocus
              autoComplete={premierLancement ? "new-password" : "current-password"} required />
          </Champ>
          {premierLancement && (
            <Champ libelle="Confirmer le mot de passe" picto="cadenas" obligatoire>
              <ChampMotDePasse className="input pl-9" value={confirmation} onChange={(e) => setConfirmation(e.target.value)} autoComplete="new-password" required />
            </Champ>
          )}
          <button type="submit" className="btn-primaire w-full" disabled={enCours || !motDePasse}>
            <Picto nom={premierLancement ? "valider" : "cadenas"} />
            {enCours ? "Vérification en cours…" : premierLancement ? "Créer Le Mot De Passe" : "Se Connecter"}
          </button>
        </div>
      </form>
    </div>
  );
}
