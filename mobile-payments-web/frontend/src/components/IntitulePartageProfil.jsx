import { useCallback, useEffect, useState } from "react";
import Pliable from "@/components/Pliable";
import { useToast } from "@/components/Toast";
import { apiClient, messageErreur } from "@/lib/api";

// Profil → « Intitulé de la source des partages de SMS » : le nom sous lequel le destinataire d'une preuve de paiement voit celui qui partage
// (ex. « Boutique Awa »). Par défaut : le numéro WhatsApp du compte. Enregistrement EXPLICITE (bouton actif seulement si modifié), jamais « deviné ».
export default function IntitulePartageProfil() {
  const toast = useToast();
  const [etat, setEtat] = useState(null);                 // { intitule, par_defaut, personnalise, maximum }
  const [saisie, setSaisie] = useState("");
  const [occupe, setOccupe] = useState(false);

  const lire = useCallback(async (annonce = false) => {
    if (annonce) toast.info("Relecture de l'intitulé en cours…");
    try { const { data } = await apiClient.get("/sms-partages/intitule"); setEtat(data); setSaisie(data.personnalise ? data.intitule : ""); if (annonce) toast.succes("Intitulé relu"); }
    catch (err) { if (annonce) toast.erreur(messageErreur(err, "Intitulé indisponible")); }
  }, [toast]);
  useEffect(() => { lire(); }, [lire]);

  const modifie = etat && saisie.trim() !== (etat.personnalise ? etat.intitule : "");
  const enregistrer = async (valeur) => {
    setOccupe(true); toast.info("Enregistrement de l'intitulé en cours…");
    try { const { data } = await apiClient.put("/sms-partages/intitule", { intitule: valeur }); setEtat(data); setSaisie(data.personnalise ? data.intitule : ""); toast.succes(data.personnalise ? `Intitulé enregistré : « ${data.intitule} »` : "Retour au numéro du compte"); }
    catch (err) { toast.erreur(messageErreur(err, "Intitulé non enregistré")); } finally { setOccupe(false); }
  };

  return (
    <Pliable titre="Intitulé de la source des partages de SMS" pictogramme="🏷️" resume={etat ? `· ${etat.intitule}` : ""} testid="intitule-partage">
      <p className="text-sm text-gray-700">Quand vous partagez des SMS de paiement par WhatsApp, le destinataire voit ce nom comme origine. Par défaut : votre numéro WhatsApp.</p>
      <label className="label" htmlFor="intitule-partage">Intitulé (facultatif)</label>
      <input id="intitule-partage" className="input" maxLength={etat?.maximum || 40} value={saisie} onChange={(e) => setSaisie(e.target.value)} placeholder={etat?.par_defaut || "Numéro du compte"} />
      <p className="text-xs text-gray-500">Laissez vide pour utiliser le numéro du compte{etat?.par_defaut ? ` (${etat.par_defaut})` : ""}.</p>
      <div className="flex flex-wrap items-center gap-2">
        <button type="button" className="btn-bleu btn-sm" disabled={!modifie || occupe} onClick={() => enregistrer(saisie)} data-testid="enregistrer-intitule">💾 Enregistrer</button>
        {etat?.personnalise && <button type="button" className="btn-outline btn-sm" disabled={occupe} onClick={() => enregistrer("")}>↩️ Revenir au numéro du compte</button>}
        <button type="button" className="btn-outline btn-sm" onClick={() => lire(true)}>🔄 Actualiser</button>
        {modifie && <span className="text-xs font-semibold text-amber-700">modifié, non enregistré</span>}
      </div>
    </Pliable>
  );
}
