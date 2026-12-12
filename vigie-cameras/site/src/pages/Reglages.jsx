import { useCallback, useEffect, useState } from "react";
import Champ from "@/components/Champ";
import ChampMotDePasse from "@/components/ChampMotDePasse";
import Confirmation from "@/components/Confirmation";
import EnTete from "@/components/EnTete";
import Picto from "@/components/Picto";
import { useToast } from "@/components/Toast";
import BlocStockage from "@/components/BlocStockage";
import { MODE_AUTONOME, MODE_DEMO, MODE_LOCAL, api } from "@/lib/api";
import { VERSION } from "@/version";

// Réglages de la passerelle : état des deux détections, durée de conservation du journal, mot de passe d'accès,
// et (dans l'application Android) changement de l'adresse de la passerelle.
// Mode autonome (téléphone seul) : le bloc « Stockage Sur Ce Téléphone » s'ajoute, et la passerelle devient une option avancée.
export default function Reglages({ onJeton }) {
  const toast = useToast();
  const [reglages, setReglages] = useState(null);
  const [jours, setJours] = useState("");
  const [mdp, setMdp] = useState({ ancien: "", nouveau: "", confirmation: "" });
  const pontAndroid = typeof window !== "undefined" ? window.VigieAndroid : null;
  const [retrait, setRetrait] = useState(false);

  const charger = useCallback(async (annonce = false) => {
    if (annonce) toast.info("Vérification des détections en cours…");
    try {
      const r = await api("/reglages");
      setReglages(r);
      setJours(String(r.retention_jours));
      if (annonce) {
        const actives = ["visages", "plaques"].filter((d) => r.detecteurs[d].disponible).length;
        toast.succes(`Réglages relus : ${actives} détection(s) disponible(s) sur 2.`);
      }
    } catch (err) {
      toast.erreur(err.message);
    }
  }, [toast]);

  useEffect(() => { charger(); }, [charger]);

  const enregistrerConservation = async () => {
    try {
      const r = await api("/reglages", { methode: "PUT", corps: { retention_jours: Number(jours) } });
      setReglages((x) => ({ ...x, retention_jours: r.retention_jours }));
      toast.succes(r.effacees ? `Enregistré : ${r.effacees} ancienne(s) détection(s) effacée(s).` : "Durée de conservation enregistrée.");
      window.dispatchEvent(new Event("vigie:stockage"));     // (mode autonome : le bandeau d'alerte du stockage se relit)
    } catch (err) {
      toast.erreur(err.message);
    }
  };

  const changerMotDePasse = async (e) => {
    e.preventDefault();
    if (mdp.nouveau.length < 8) return toast.erreur("Le nouveau mot de passe doit avoir 8 caractères au moins.");
    if (mdp.nouveau !== mdp.confirmation) return toast.erreur("Les deux saisies du nouveau mot de passe sont différentes.");
    try {
      const r = await api("/mot-de-passe", { methode: "PUT", corps: { ancien: mdp.ancien, nouveau: mdp.nouveau } });
      onJeton(r.jeton);
      setMdp({ ancien: "", nouveau: "", confirmation: "" });
      toast.succes("Mot de passe changé. Les autres appareils devront se reconnecter.");
    } catch (err) {
      toast.erreur(err.message);
    }
    return undefined;
  };

  const conservationModifiee = reglages && jours !== "" && Number(jours) !== reglages.retention_jours;
  const detections = [
    { cle: "visages", libelle: "Visages (personnes)", picto: "visage", detail: "Repère les visages dans l'image. N'identifie personne." },
    { cle: "plaques", libelle: "Plaques d'immatriculation (véhicules)", picto: "plaque", detail: "Repère la plaque, lit ses caractères et estime le pays." },
  ];

  return (
    <>
      <EnTete titre="Réglages" sousTitre={`${MODE_AUTONOME ? "Vigie en mode autonome (ce téléphone, sans passerelle)" : "Passerelle Vigie"}, version ${reglages ? reglages.version : VERSION}.`}>
        <button type="button" className="btn-secondaire" onClick={() => charger(true)}><Picto nom="actualiser" />Actualiser</button>
      </EnTete>

      <div className="grid max-w-5xl gap-4 lg:grid-cols-2">
        {/* Mode autonome : où et combien d'images garder sur le téléphone */}
        {MODE_AUTONOME && <BlocStockage />}
        <section className="carte p-4">
          <h2 className="mb-3 flex items-center gap-2 text-sm font-semibold"><Picto nom="radar" className="h-4 w-4 text-primary" />Détections Disponibles</h2>
          {!reglages && <p className="text-sm text-slate-500">Vérification en cours… (quelques secondes au premier lancement)</p>}
          <ul className="space-y-3">
            {reglages && detections.map((d) => {
              const etat = reglages.detecteurs[d.cle];
              return (
                <li key={d.cle} className="flex items-start gap-3">
                  <Picto nom={d.picto} className={`mt-0.5 h-6 w-6 ${etat.disponible ? "text-primary" : "text-slate-400"}`} />
                  <div className="flex-1 text-sm">
                    <div className="font-semibold">{d.libelle}</div>
                    <div className="text-xs text-slate-600">{etat.disponible ? d.detail : etat.message}</div>
                  </div>
                  <span className={`rounded-full px-2.5 py-1 text-xs font-semibold ${etat.disponible ? "bg-emerald-100 text-emerald-800" : "bg-red-100 text-red-800"}`}>{etat.disponible ? "Disponible" : "Indisponible"}</span>
                </li>
              );
            })}
          </ul>
          <p className="mt-3 rounded-lg bg-slate-50 px-3 py-2 text-xs text-slate-600">Les images sont analysées {MODE_AUTONOME ? "sur ce téléphone" : "sur la passerelle"} : aucune image ni aucune plaque ne part vers Internet.</p>
        </section>

        <section className="carte p-4">
          <h2 className="mb-3 flex items-center gap-2 text-sm font-semibold"><Picto nom="horloge" className="h-4 w-4 text-primary" />Conservation Du Journal</h2>
          <Champ libelle="Durée de conservation (jours)" picto="horloge" aide="Les détections plus anciennes et leurs images sont effacées automatiquement. 0 = tout garder.">
            <input className="input pl-9" type="number" min="0" max="3650" value={jours} onChange={(e) => setJours(e.target.value)} />
          </Champ>
          <div className="mt-3 flex items-center justify-end gap-3">
            {conservationModifiee && <span className="mr-auto text-xs font-medium text-amber-700">● Modifié, non enregistré</span>}
            <button type="button" className="btn-primaire" onClick={enregistrerConservation} disabled={!conservationModifiee}><Picto nom="valider" />Enregistrer</button>
          </div>
        </section>

        {/* Pas de mot de passe sans passerelle (mode autonome ou découverte) : le téléphone est protégé par son verrouillage */}
        {!MODE_LOCAL && (
          <form className="carte p-4" onSubmit={changerMotDePasse}>
          <h2 className="mb-3 flex items-center gap-2 text-sm font-semibold"><Picto nom="cadenas" className="h-4 w-4 text-primary" />Mot De Passe D'accès</h2>
          <div className="space-y-3">
            <Champ libelle="Mot de passe actuel" picto="cadenas" obligatoire>
              <ChampMotDePasse className="input pl-9" value={mdp.ancien} onChange={(e) => setMdp((m) => ({ ...m, ancien: e.target.value }))} autoComplete="current-password" />
            </Champ>
            <Champ libelle="Nouveau mot de passe" picto="cadenas" obligatoire aide="8 caractères au moins.">
              <ChampMotDePasse className="input pl-9" value={mdp.nouveau} onChange={(e) => setMdp((m) => ({ ...m, nouveau: e.target.value }))} autoComplete="new-password" />
            </Champ>
            <Champ libelle="Confirmer le nouveau mot de passe" picto="cadenas" obligatoire>
              <ChampMotDePasse className="input pl-9" value={mdp.confirmation} onChange={(e) => setMdp((m) => ({ ...m, confirmation: e.target.value }))} autoComplete="new-password" />
            </Champ>
          </div>
          <div className="mt-3 flex justify-end">
            <button type="submit" className="btn-primaire" disabled={!mdp.ancien || !mdp.nouveau || !mdp.confirmation}><Picto nom="valider" />Changer Le Mot De Passe</button>
          </div>
          </form>
        )}

        {/* Adresse de la passerelle : définissable AVANT toute connexion (mode découverte), modifiable ou retirable ensuite */}
        {(pontAndroid || MODE_LOCAL) && (
          <section className="carte p-4">
            <h2 className="mb-3 flex items-center gap-2 text-sm font-semibold"><Picto nom="lien" className="h-4 w-4 text-primary" />{MODE_AUTONOME ? "Passerelle (Option Avancée)" : "Application Android"}</h2>
            <p className="mb-3 text-sm text-slate-600">
              {pontAndroid ? `Application version ${pontAndroid.versionApplication()}. ` : ""}
              {MODE_AUTONOME
                ? "Vigie fonctionne seule sur ce téléphone : rien d'autre à installer. Une passerelle (un PC du même réseau) ajoute la lecture des plaques, la surveillance en continu et les webcams ; elle se relie ici par son adresse."
                : MODE_DEMO
                ? "Mode découverte : les données affichées sont fictives. Définissez l'adresse (IP) de la passerelle pour voir vos vraies caméras."
                : "Changez l'adresse si la passerelle a été déplacée."}
            </p>
            <div className="flex flex-wrap gap-2">
              {pontAndroid && <button type="button" className="btn-secondaire" onClick={() => pontAndroid.changerAdresse()}><Picto nom="crayon" />{MODE_AUTONOME ? "Relier Une Passerelle" : MODE_DEMO ? "Définir L'adresse De La Passerelle" : "Changer L'adresse De La Passerelle"}</button>}
              {pontAndroid && !MODE_LOCAL && typeof pontAndroid.quitterLaPasserelle === "function" && (
                <button type="button" className="btn-secondaire" onClick={() => setRetrait(true)}><Picto nom="sortie" />Revenir Au Mode Autonome</button>
              )}
            </div>
          </section>
        )}
        {retrait && (
          <Confirmation titre="Revenir Au Mode Autonome" message="Oublier l'adresse de la passerelle et utiliser Vigie seule sur ce téléphone ? Les caméras de la passerelle ne sont pas supprimées : elles restent sur la passerelle." libelle="Revenir"
            onConfirmer={() => { setRetrait(false); toast.info("Retour au mode autonome en cours…"); pontAndroid.quitterLaPasserelle(); }} onFermer={() => setRetrait(false)} />
        )}
      </div>
    </>
  );
}
