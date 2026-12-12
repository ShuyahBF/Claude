import { useCallback, useEffect, useState } from "react";
import Champ from "@/components/Champ";
import Confirmation from "@/components/Confirmation";
import Picto from "@/components/Picto";
import { useToast } from "@/components/Toast";
import { api } from "@/lib/api";
import { niveauLisible, octetsLisibles, quotaEnMo, quotaPourSaisie } from "@/lib/stockage";

// Mode autonome — STOCKAGE des images sur le téléphone (Réglages) :
//   - où : mémoire interne ou carte SD (liste déroulante ; une carte absente est indiquée et ne peut pas être choisie) ;
//   - combien : l'espace RÉSERVÉ à Vigie (Mo ou Go), que les images ne dépassent jamais ;
//   - l'alerte : prévenue quand il reste moins de X % de cet espace (10 % par défaut) ;
//   - que faire quand c'est plein : effacer les plus anciennes, ou arrêter d'enregistrer.
// La jauge montre l'espace utilisé. Rien n'est supposé : « Actualiser » relit le téléphone (toasts « en cours » puis résultat).
export default function BlocStockage() {
  const toast = useToast();
  const [etat, setEtat] = useState(null);                 // état rendu par le téléphone
  const [saisie, setSaisie] = useState(null);             // { emplacement, valeur, unite, seuil, si_plein }
  const [envoi, setEnvoi] = useState(false);
  const [vidage, setVidage] = useState(false);

  // Remet le formulaire sur les valeurs enregistrées
  const reprendre = (e) => setSaisie({ emplacement: e.emplacement, ...quotaPourSaisie(e.quota_mo), seuil: String(e.seuil_pct), si_plein: e.si_plein });

  const charger = useCallback(async (annonce = false) => {
    if (annonce) toast.info("Lecture du stockage en cours…");
    try {
      const e = await api("/stockage");
      setEtat(e);
      reprendre(e);
      if (annonce) toast.succes(`Stockage relu : ${e.fichiers} image(s), ${octetsLisibles(e.utilise)} utilisés, ${octetsLisibles(e.restant)} libres (${e.restant_pct} %).`);
    } catch (err) {
      toast.erreur(err.message);
    }
  }, [toast]);

  useEffect(() => { charger(); }, [charger]);

  if (!etat || !saisie) return <section className="carte p-4 lg:col-span-2"><p className="text-sm text-slate-500">Lecture du stockage du téléphone…</p></section>;

  const depart = { emplacement: etat.emplacement, ...quotaPourSaisie(etat.quota_mo), seuil: String(etat.seuil_pct), si_plein: etat.si_plein };
  const modifie = JSON.stringify(saisie) !== JSON.stringify(depart);
  const changer = (champ) => (e) => setSaisie((s) => ({ ...s, [champ]: e.target.value }));
  const choisi = etat.emplacements.find((e) => e.code === saisie.emplacement) || etat.emplacements[0];
  const niveau = niveauLisible(etat);
  const remplissage = etat.capacite > 0 ? Math.min(100, Math.round((etat.utilise / etat.capacite) * 100)) : 0;

  const enregistrer = async () => {
    const quota = quotaEnMo(saisie.valeur, saisie.unite);
    if (Number.isNaN(quota)) return toast.erreur("Espace réservé à Vigie : saisissez un nombre (ex. 500 Mo ou 2 Go).");
    setEnvoi(true);
    toast.info(saisie.emplacement !== etat.emplacement ? "Déplacement des images en cours… (ne fermez pas l'application)" : "Enregistrement du stockage en cours…");
    try {
      const e = await api("/stockage", { methode: "PUT", corps: { emplacement: saisie.emplacement, quota_mo: quota, seuil_pct: Number(saisie.seuil), si_plein: saisie.si_plein } });
      setEtat(e);
      reprendre(e);
      window.dispatchEvent(new Event("vigie:stockage"));     // le bandeau d'alerte se relit tout de suite
      toast.succes(`Stockage enregistré${e.deplacees ? ` : ${e.deplacees} image(s) déplacée(s)` : ""}${e.effacees ? `, ${e.effacees} ancienne(s) image(s) effacée(s)` : ""}. ${octetsLisibles(e.restant)} libres (${e.restant_pct} %).`);
    } catch (err) {
      toast.erreur(err.message);
    } finally {
      setEnvoi(false);
    }
    return undefined;
  };

  const vider = async () => {
    setVidage(false);
    toast.info("Effacement des images en cours…");
    try {
      const r = await api("/stockage/vider", { methode: "POST" });
      toast.succes(`${r.effacees} image(s) effacée(s) : l'espace est libéré.`);
      window.dispatchEvent(new Event("vigie:stockage"));
      charger();
    } catch (err) {
      toast.erreur(err.message);
    }
  };

  return (
    <section className="carte p-4 lg:col-span-2">
      <div className="mb-3 flex flex-wrap items-center gap-2">
        <h2 className="flex flex-1 items-center gap-2 text-sm font-semibold"><Picto nom="stockage" className="h-4 w-4 text-primary" />Stockage Sur Ce Téléphone</h2>
        <button type="button" className="btn-secondaire" onClick={() => charger(true)}><Picto nom="actualiser" />Actualiser</button>
      </div>

      {/* Jauge : espace utilisé sur l'espace réservé */}
      <div className={`mb-4 rounded-lg border px-3 py-2.5 text-sm ${niveau.cadre}`} role="status">
        <div className="mb-1.5 flex flex-wrap items-baseline justify-between gap-x-3">
          <span className="font-semibold">{niveau.titre}</span>
          <span className="tabular-nums">{etat.fichiers} image(s) · {octetsLisibles(etat.utilise)} utilisés sur {octetsLisibles(etat.capacite)}</span>
        </div>
        <div className="h-2.5 overflow-hidden rounded-full bg-white/70" aria-hidden="true"><div className={`h-full rounded-full ${niveau.barre}`} style={{ width: `${Math.max(remplissage, etat.utilise ? 2 : 0)}%` }} /></div>
        {niveau.detail && <p className="mt-1.5 text-xs">{niveau.detail}</p>}
        {etat.capacite < etat.quota_mo * 1048576 && <p className="mt-1.5 text-xs">Le téléphone n'a plus assez de place libre pour les {octetsLisibles(etat.quota_mo * 1048576)} réservés : Vigie se limite à ce qui reste réellement.</p>}
      </div>

      <div className="grid gap-3 sm:grid-cols-2">
        <Champ libelle="Emplacement des images" picto="stockage" obligatoire
          aide={choisi.disponible ? `${choisi.nom} : ${octetsLisibles(choisi.libre)} libres sur ${octetsLisibles(choisi.total)}.` : "Aucune carte SD n'est insérée dans ce téléphone."}>
          <select className="input pl-9" value={saisie.emplacement} onChange={changer("emplacement")}>
            {etat.emplacements.map((e) => <option key={e.code} value={e.code} disabled={!e.disponible}>{e.nom}{e.disponible ? "" : " (absente)"}</option>)}
          </select>
        </Champ>
        <Champ libelle="Espace réservé à Vigie" picto="texte" obligatoire aide="Les images gardées ne dépasseront jamais cette taille. 50 Mo au minimum.">
          <div className="flex gap-2">
            <input className="input flex-1 pl-9" inputMode="decimal" value={saisie.valeur} onChange={changer("valeur")} maxLength={8} placeholder="500" />
            <select className="input w-24" value={saisie.unite} onChange={changer("unite")} aria-label="Unité">
              <option value="Mo">Mo</option>
              <option value="Go">Go</option>
            </select>
          </div>
        </Champ>
        <Champ libelle="Alerte quand il reste moins de (%)" picto="alerte" obligatoire aide="Vigie vous prévient (bandeau et notification) dès que l'espace libre passe sous ce seuil. Conseillé : 10 %.">
          <input className="input pl-9" type="number" min="1" max="50" value={saisie.seuil} onChange={changer("seuil")} placeholder="10" />
        </Champ>
        <Champ libelle="Quand l'espace est plein" picto="horloge" obligatoire aide="Dans les deux cas, Vigie vous prévient.">
          <select className="input pl-9" value={saisie.si_plein} onChange={changer("si_plein")}>
            <option value="effacer_anciennes">Effacer les images les plus anciennes</option>
            <option value="arreter">Arrêter d'enregistrer</option>
          </select>
        </Champ>
      </div>
      {saisie.emplacement !== etat.emplacement && (
        <p className="mt-3 rounded-lg bg-primary-clair/60 px-3 py-2 text-xs text-slate-700">À l'enregistrement, les images déjà gardées seront déplacées vers « {choisi.nom} ».</p>
      )}
      <p className="mt-3 text-xs text-slate-500">Les images restent dans le dossier privé de Vigie (aucune autorisation demandée) ; elles sont effacées si l'application est désinstallée. Les fiches des caméras et leurs mots de passe restent toujours dans la mémoire interne, jamais sur la carte SD.</p>

      <div className="mt-3 flex flex-wrap items-center justify-end gap-3">
        {modifie && <span className="mr-auto text-xs font-medium text-amber-700">● Modifié, non enregistré</span>}
        <button type="button" className="btn-secondaire hover:!text-red-600" onClick={() => setVidage(true)} disabled={!etat.fichiers}><Picto nom="corbeille" />Vider Le Stockage</button>
        <button type="button" className="btn-primaire" onClick={enregistrer} disabled={!modifie || envoi}><Picto nom="valider" />{envoi ? "Enregistrement…" : "Enregistrer"}</button>
      </div>
      {vidage && (
        <Confirmation titre="Vider Le Stockage" message={`Effacer les ${etat.fichiers} image(s) gardées sur ce téléphone (${octetsLisibles(etat.utilise)}) ? Cette action est définitive.`}
          libelle="Tout Effacer" onConfirmer={vider} onFermer={() => setVidage(false)} />
      )}
    </section>
  );
}
