import { useState } from "react";
import Champ from "@/components/Champ";
import ChampMotDePasse from "@/components/ChampMotDePasse";
import Fenetre from "@/components/Fenetre";
import Picto from "@/components/Picto";
import { useToast } from "@/components/Toast";
import { api } from "@/lib/api";

// Import des caméras ONVIF du réseau, en TROIS temps (règle des imports) : 1. chercher, 2. cocher, 3. importer.
// Jamais d'import en bloc aveugle : seules les caméras cochées sont interrogées puis ajoutées.
export default function FenetreOnvif({ onFermer, onImportees }) {
  const toast = useToast();
  const [trouvees, setTrouvees] = useState(null);         // null = pas encore cherché
  const [cochees, setCochees] = useState({});             // hôte → vrai
  const [manuel, setManuel] = useState("");
  const [utilisateur, setUtilisateur] = useState("");
  const [motDePasse, setMotDePasse] = useState("");
  const [qualite, setQualite] = useState("principal");
  const [options, setOptions] = useState({ visages: true, plaques: true });
  const [recherche, setRecherche] = useState(false);
  const [imports, setImports] = useState(false);
  const [bilan, setBilan] = useState([]);

  const chercher = async () => {
    setRecherche(true);
    toast.info("Recherche des caméras ONVIF en cours… (3 secondes)");
    try {
      const r = await api("/onvif/decouvrir", { methode: "POST" });
      setTrouvees((avant) => {
        // Les adresses ajoutées à la main sont gardées
        const manuelles = (avant || []).filter((c) => c.manuelle && !r.cameras.some((x) => x.hote === c.hote));
        return [...r.cameras, ...manuelles];
      });
      toast.succes(r.cameras.length ? `${r.cameras.length} caméra(s) ONVIF trouvée(s) sur le réseau.` : "Aucune caméra ONVIF n'a répondu : ajoutez son adresse à la main.");
    } catch (err) {
      setTrouvees((avant) => avant || []);
      toast.erreur(err.message);
    } finally {
      setRecherche(false);
    }
  };

  const ajouterManuelle = () => {
    const [hote, port] = manuel.trim().replace(/^https?:\/\//, "").split("/")[0].split(":");
    if (!hote) return;
    setTrouvees((avant) => ((avant || []).some((c) => c.hote === hote) ? avant : [...(avant || []), { hote, port: Number(port) || 80, nom: "", materiel: "", manuelle: true }]));
    setCochees((c) => ({ ...c, [hote]: true }));
    setManuel("");
  };

  const choisies = (trouvees || []).filter((c) => cochees[c.hote]);

  const importer = async () => {
    setImports(true);
    setBilan([]);
    toast.info(`Import de ${choisies.length} caméra(s) en cours…`);
    const lignes = [];
    for (const c of choisies) {
      try {
        // 1) la caméra donne ses flux ; 2) on enregistre celui de la qualité choisie comme une fiche RTSP ordinaire
        const r = await api("/onvif/flux", { methode: "POST", corps: { hote: c.hote, port: c.port, utilisateur, mot_de_passe: motDePasse } });
        const profil = qualite === "secondaire" && r.profils.length > 1 ? r.profils[1] : r.profils[0];
        const nom = [r.fabricant, r.modele].filter(Boolean).join(" ") || c.nom || `Caméra ${c.hote}`;
        await api("/cameras", { methode: "POST", corps: {
          nom: nom.slice(0, 80), protocole: profil.protocole, fabricant: r.fabricant || "", hote: profil.hote, port: profil.port, chemin: profil.chemin,
          utilisateur, mot_de_passe: motDePasse, detecter_visages: options.visages, detecter_plaques: options.plaques } });
        lignes.push({ hote: c.hote, ok: true, texte: `${nom} — flux ${profil.largeur} × ${profil.hauteur}` });
      } catch (err) {
        lignes.push({ hote: c.hote, ok: false, texte: err.message });
      }
      setBilan([...lignes]);
    }
    setImports(false);
    const reussies = lignes.filter((l) => l.ok).length;
    if (reussies) { toast.succes(`${reussies} caméra(s) importée(s)${reussies < lignes.length ? `, ${lignes.length - reussies} échec(s)` : ""}.`); onImportees(); }
    else toast.erreur("Aucune caméra importée : voir le détail dans la fenêtre.");
    setCochees((avant) => Object.fromEntries(Object.entries(avant).filter(([h]) => !lignes.some((l) => l.ok && l.hote === h))));
  };

  const pied = (
    <>
      <button type="button" className="btn-secondaire" onClick={onFermer}>Fermer</button>
      <button type="button" className="btn-primaire" onClick={importer} disabled={imports || !choisies.length}>
        <Picto nom="plus" />{imports ? "Import En Cours…" : `Importer ${choisies.length || ""} Caméra${choisies.length > 1 ? "s" : ""}`}
      </button>
    </>
  );

  return (
    <Fenetre titre="Chercher Les Caméras Du Réseau (ONVIF)" picto="radar" onFermer={onFermer} pied={pied}>
      <div className="section border-primary">
        <h3 className="mb-2 text-sm font-semibold text-primary-dark">1. Chercher</h3>
        <p className="mb-3 text-xs text-slate-600">La passerelle interroge le réseau local : les caméras compatibles ONVIF répondent avec leur adresse. ONVIF doit être activé dans la caméra.</p>
        <div className="flex flex-wrap items-end gap-2">
          <button type="button" className="btn-primaire" onClick={chercher} disabled={recherche}><Picto nom="radar" />{recherche ? "Recherche En Cours…" : "Chercher Sur Le Réseau"}</button>
          <Champ libelle="Ou ajouter une adresse à la main" picto="lien" className="min-w-[12rem] flex-1">
            <input className="input pl-9" value={manuel} onChange={(e) => setManuel(e.target.value)} placeholder="192.168.1.64 ou 192.168.1.64:8000" autoCapitalize="none"
              onKeyDown={(e) => { if (e.key === "Enter") { e.preventDefault(); ajouterManuelle(); } }} />
          </Champ>
          <button type="button" className="btn-secondaire" onClick={ajouterManuelle} disabled={!manuel.trim()}><Picto nom="plus" />Ajouter</button>
        </div>
      </div>

      <div className="section border-nuit-700">
        <h3 className="mb-2 text-sm font-semibold text-nuit-700">2. Cocher les caméras à importer</h3>
        {!trouvees && <p className="text-sm text-slate-500">Lancez d'abord la recherche.</p>}
        {trouvees && !trouvees.length && <p className="text-sm text-slate-500">Aucune caméra pour l'instant.</p>}
        {trouvees && trouvees.length > 0 && (
          <ul className="max-h-52 divide-y divide-slate-200 overflow-y-auto rounded-lg border border-slate-200 bg-white">
            {trouvees.map((c) => (
              <li key={c.hote}>
                <label className="flex min-h-[44px] cursor-pointer items-center gap-3 px-3 py-2 text-sm hover:bg-primary-clair/40">
                  <input type="checkbox" className="h-4 w-4 accent-primary" checked={!!cochees[c.hote]} onChange={(e) => setCochees((x) => ({ ...x, [c.hote]: e.target.checked }))} />
                  <span className="font-mono">{c.hote}:{c.port}</span>
                  <span className="text-slate-600">{c.nom || c.materiel || (c.manuelle ? "ajoutée à la main" : "")}</span>
                </label>
              </li>
            ))}
          </ul>
        )}
      </div>

      <div className="section border-ambre">
        <h3 className="mb-3 text-sm font-semibold text-amber-800">3. Importer</h3>
        <div className="grid gap-3 sm:grid-cols-2">
          <Champ libelle="Identifiant des caméras" picto="utilisateur" aide="Le même compte est essayé sur chaque caméra cochée.">
            <input className="input pl-9" value={utilisateur} onChange={(e) => setUtilisateur(e.target.value)} placeholder="admin" autoCapitalize="none" autoComplete="off" />
          </Champ>
          <Champ libelle="Mot de passe des caméras" picto="cadenas">
            <ChampMotDePasse className="input pl-9" value={motDePasse} onChange={(e) => setMotDePasse(e.target.value)} autoComplete="new-password" />
          </Champ>
          <Champ libelle="Qualité du flux" picto="direct">
            <select className="input pl-9" value={qualite} onChange={(e) => setQualite(e.target.value)}>
              <option value="principal">Flux principal (haute définition)</option>
              <option value="secondaire">Flux secondaire (allégé)</option>
            </select>
          </Champ>
          <div className="space-y-2 text-sm">
            <label className="flex items-center gap-2"><input type="checkbox" className="h-4 w-4 accent-primary" checked={options.visages} onChange={(e) => setOptions((o) => ({ ...o, visages: e.target.checked }))} />Détecter les visages</label>
            <label className="flex items-center gap-2"><input type="checkbox" className="h-4 w-4 accent-primary" checked={options.plaques} onChange={(e) => setOptions((o) => ({ ...o, plaques: e.target.checked }))} />Détecter les plaques</label>
          </div>
        </div>
        {bilan.length > 0 && (
          <ul className="mt-3 space-y-1 text-sm">
            {bilan.map((l) => (
              <li key={l.hote} className={`flex items-start gap-2 rounded-lg px-3 py-2 ${l.ok ? "bg-emerald-50 text-emerald-900" : "bg-red-50 text-red-800"}`}>
                <Picto nom={l.ok ? "valider" : "alerte"} className="mt-0.5 h-4 w-4" /><span><span className="font-mono">{l.hote}</span> — {l.texte}</span>
              </li>
            ))}
          </ul>
        )}
      </div>
    </Fenetre>
  );
}
