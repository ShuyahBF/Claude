import { useEffect, useState } from "react";
import { Link, useParams } from "react-router-dom";
import { apiClient, messageErreur } from "@/lib/api";
import { codeLisible, imageSms } from "@/lib/partageSms";

// ============================================================================
// VÉRIFICATION D'UNE PREUVE DE PAIEMENT — page PUBLIQUE (aucun compte) : /v/<code>   (version 188)
// ============================================================================
// Une personne reçoit par WhatsApp un SMS de paiement partagé via auRor (en texte ou en image). Elle scanne le QR code
// de l'image, ou touche le lien « 🔐 Vérifier », et arrive ici. Le serveur lui montre le SMS ORIGINAL tel qu'il a été
// partagé (solde masqué). Si l'image reçue ne dit pas EXACTEMENT la même chose (montant, date, n° de transaction…),
// elle a été retouchée : c'est une fausse preuve.
// ============================================================================
const dateHeure = (ms) => new Date(ms).toLocaleString("fr-FR", { dateStyle: "short", timeStyle: "short" });

export default function VerifierPreuve() {
  const { code } = useParams();
  const [etat, setEtat] = useState({ charge: true, preuve: null, erreur: "" });

  useEffect(() => {
    // Lecture publique : GET /api/preuves/<code> (le serveur limite les essais par adresse IP)
    let actif = true;
    apiClient.get(`/preuves/${encodeURIComponent(code || "")}`)
      .then((r) => actif && setEtat({ charge: false, preuve: r.data, erreur: "" }))
      .catch((e) => actif && setEtat({ charge: false, preuve: null, erreur: messageErreur(e, "Vérification impossible pour le moment") }));
    return () => { actif = false; };
  }, [code]);

  const p = etat.preuve;
  return (
    <main className="mx-auto max-w-xl space-y-4 p-4">
      <h1 className="text-xl font-bold text-primary">🔐 Vérification d'une preuve auRor</h1>
      {etat.charge && <p className="text-gray-600">⏳ Vérification en cours…</p>}

      {!etat.charge && !p && (
        <div className="rounded-xl border-2 border-red-500 bg-red-50 p-4 text-red-800">
          <p className="font-bold">❌ Preuve NON reconnue</p>
          <p className="mt-1 text-sm">{etat.erreur}</p>
          <p className="mt-2 text-sm">Si quelqu'un vous présente ce document comme preuve de paiement, ne le considérez pas comme fiable : vérifiez le paiement dans votre propre historique Mobile Money.</p>
        </div>)}

      {p && (
        <>
          <div className="rounded-xl border-2 border-green-600 bg-green-50 p-4 text-green-900">
            <p className="font-bold">✅ Preuve authentique : ce SMS a bien été partagé via auRor</p>
            <p className="mt-1 text-sm">Partage <b>{p.partage}</b> du {dateHeure(Date.parse(p.partage_le))}{p.origine ? <> · par <b>{p.origine}</b></> : null}</p>
            <p className="mt-1 text-sm">Code : <span className="font-mono">{codeLisible(p.code)}</span></p>
          </div>
          <div className="rounded-xl border border-primary/70 p-3">
            <p className="text-xs text-gray-500"><b>{p.sms.adresse}</b> · {dateHeure(p.sms.quand)}</p>
            <p className="whitespace-pre-line break-words font-mono text-sm">{p.sms.texte}</p>
          </div>
          <div className="rounded-xl bg-amber-50 p-3 text-sm text-amber-900">
            ⚠️ <b>Comparez</b> le montant, la date et le numéro de transaction avec la preuve que vous avez reçue. S'ils diffèrent,
            l'image a été <b>retouchée</b> : c'est une fausse preuve. (Le solde est toujours masqué, c'est normal.)
          </div>
          {/* L'original refabriqué : même présentation que l'image partagée, pour comparer d'un coup d'œil */}
          <img className="w-full rounded-lg border" alt="SMS original tel que partagé" src={imageSms({ adresse: p.sms.adresse, quand: p.sms.quand, texte: p.sms.texte, verif: p.code })} />
          <p className="text-xs text-gray-500">auRor garantit que ce texte n'a pas été modifié depuis son partage. Il ne remplace pas une vérification du paiement dans votre propre compte Mobile Money.</p>
        </>)}

      <p className="text-sm"><Link className="underline" to="/installer">Découvrir auRor</Link></p>
    </main>
  );
}
