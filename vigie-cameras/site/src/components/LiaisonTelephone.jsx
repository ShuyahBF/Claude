import { useCallback, useEffect, useState } from "react";
import ChampMotDePasse from "@/components/ChampMotDePasse";
import Confirmation from "@/components/Confirmation";
import Picto from "@/components/Picto";
import { useToast } from "@/components/Toast";
import { api } from "@/lib/api";

// Bloc « Liaison du téléphone » de la fenêtre d'une caméra de type Téléphone.
// Montre le CODE DE LIAISON (secret : masqué par défaut avec l'œil, règle 22) à coller dans l'application Vigie du
// téléphone, permet de le copier et d'en créer un nouveau (l'ancien cesse alors de marcher tout de suite).
export default function LiaisonTelephone({ camera }) {
  const toast = useToast();
  const [code, setCode] = useState("");
  const [confirmation, setConfirmation] = useState(false);
  const [enCours, setEnCours] = useState(false);

  const charger = useCallback(async () => {
    try {
      setCode((await api(`/cameras/${camera.id}/liaison`)).code);
    } catch (err) {
      toast.erreur(err.message);
    }
  }, [camera.id, toast]);

  useEffect(() => { charger(); }, [charger]);

  const copier = async () => {
    try {
      await navigator.clipboard.writeText(code);
      toast.succes("Code de liaison copié : collez-le dans l'application Vigie du téléphone.");
    } catch {
      toast.erreur("Copie impossible ici : affichez le code (œil) puis recopiez-le à la main.");
    }
  };

  const renouveler = async () => {
    setConfirmation(false);
    setEnCours(true);
    toast.info("Création d'un nouveau code en cours…");
    try {
      setCode((await api(`/cameras/${camera.id}/liaison/renouveler`, { methode: "POST" })).code);
      toast.succes("Nouveau code créé. L'ancien est refusé : liez de nouveau le téléphone avec ce code.");
    } catch (err) {
      toast.erreur(err.message);
    } finally {
      setEnCours(false);
    }
  };

  return (
    <div className="sm:col-span-2 rounded-lg bg-primary-clair/60 p-3 text-sm">
      <div className="mb-2 flex items-center gap-2 font-semibold text-primary-dark"><Picto nom="cadenas" className="h-4 w-4" />Liaison du téléphone</div>
      <ol className="mb-3 list-decimal space-y-0.5 pl-5 text-xs text-slate-700">
        <li>Installez l'application Vigie sur le téléphone (même réseau Wi-Fi que la passerelle) et enregistrez l'adresse de la passerelle.</li>
        <li>Dans l'application, ouvrez « Ce Téléphone Comme Caméra » et collez le code ci-dessous.</li>
        <li>Touchez « Démarrer L'envoi » : l'image arrive ici, puis dans le direct.</li>
      </ol>
      <div className="flex items-start gap-2">
        <div className="flex-1">
          <ChampMotDePasse className="input pl-3 font-mono" value={code} readOnly aria-label="Code de liaison" placeholder="Lecture du code…" />
        </div>
        <button type="button" className="btn-secondaire" onClick={copier} disabled={!code}>Copier</button>
        <button type="button" className="btn-secondaire" onClick={() => setConfirmation(true)} disabled={enCours || !code}><Picto nom="actualiser" />Nouveau Code</button>
      </div>
      <p className="mt-1 text-xs text-slate-500">Ne partagez pas ce code : il autorise l'envoi d'images à cette caméra.</p>
      {confirmation && (
        <Confirmation titre="Nouveau Code De Liaison" message="Créer un nouveau code ? Le téléphone déjà lié sera refusé tant qu'il n'aura pas le nouveau code."
          onConfirmer={renouveler} onFermer={() => setConfirmation(false)} />
      )}
    </div>
  );
}
