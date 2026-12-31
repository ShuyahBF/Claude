import { useMemo, useState } from "react";
import Champ from "@/components/Champ";
import ChampMotDePasse from "@/components/ChampMotDePasse";
import Fenetre from "@/components/Fenetre";
import FenetreCamera from "@/components/FenetreCamera";
import Picto from "@/components/Picto";
import ThTri from "@/components/ThTri";
import { useToast } from "@/components/Toast";
import { MODE_AUTONOME, MODE_DEMO, api } from "@/lib/api";
import { bilanRecherche, diagnosticPorts, ficheDepuisAppareil, fusionner, libelleAppareil, ligneManuelle, selectionnable, trierAppareils } from "@/lib/reseau";

// Recherche des caméras du réseau, en TROIS temps (règle des imports) : 1. chercher, 2. cocher, 3. importer.
// La recherche réunit DEUX méthodes de la passerelle :
//   - ONVIF : les caméras compatibles répondent d'elles-mêmes (import automatique de leurs flux) ;
//   - le sondage du réseau : TOUS les appareils (adresse MAC fixe ou aléatoire, fabricant, type estimé), ce qui fait
//     apparaître les caméras qui ne parlent pas ONVIF (Xiaomi, Tapo…). Pour celles-ci : bouton « Créer la fiche ».
// Jamais d'import en bloc aveugle : seules les lignes cochées sont interrogées puis ajoutées.
export default function FenetreReseau({ reference, onFermer, onImportees }) {
  const toast = useToast();
  const [trouvees, setTrouvees] = useState(null);         // null = pas encore cherché ; sinon lignes de lib/reseau.js
  const [infos, setInfos] = useState(null);               // { reseau, liste_complete } rendus par le sondage
  const [cochees, setCochees] = useState({});             // hôte → vrai
  const [tri, setTri] = useState({ colonne: "", sens: "" });
  const [camerasSeules, setCamerasSeules] = useState(false);
  const [manuel, setManuel] = useState("");
  const [utilisateur, setUtilisateur] = useState("");
  const [motDePasse, setMotDePasse] = useState("");
  const [qualite, setQualite] = useState("principal");
  const [options, setOptions] = useState({ visages: true, plaques: true });
  const [recherche, setRecherche] = useState(false);
  const [imports, setImports] = useState(false);
  const [bilan, setBilan] = useState([]);
  const [aCreer, setACreer] = useState(null);             // ligne dont on crée la fiche à la main (fenêtre « Nouvelle Caméra » pré-remplie)

  const chercher = async () => {
    setRecherche(true);
    toast.info("Recherche sur le réseau en cours… (10 à 20 secondes)");
    // Les deux recherches partent ensemble ; l'échec de l'une n'empêche pas d'afficher le résultat de l'autre
    const [onvif, sondage] = await Promise.allSettled([api("/onvif/decouvrir", { methode: "POST" }), api("/reseau/sonder", { methode: "POST" })]);
    const cameras = onvif.status === "fulfilled" ? onvif.value.cameras : [];
    const appareils = sondage.status === "fulfilled" ? sondage.value.appareils : [];
    const lignes = fusionner(cameras, appareils);
    setInfos(sondage.status === "fulfilled" ? sondage.value : null);
    // Les adresses ajoutées à la main sont gardées
    setTrouvees((avant) => [...lignes, ...(avant || []).filter((l) => l.manuelle && !lignes.some((x) => x.hote === l.hote))]);
    if (onvif.status === "rejected" && sondage.status === "rejected") toast.erreur(sondage.reason.message);
    else {
      const reserve = sondage.status === "rejected" ? ` Liste des appareils indisponible : ${sondage.reason.message}` : onvif.status === "rejected" ? " Recherche ONVIF indisponible." : "";
      toast.succes(bilanRecherche(lignes) + reserve);
    }
    setRecherche(false);
  };

  const ajouterManuelle = () => {
    const [hote, port] = manuel.trim().replace(/^https?:\/\//, "").split("/")[0].split(":");
    if (!hote) return;
    setTrouvees((avant) => ((avant || []).some((l) => l.hote === hote) ? avant : [...(avant || []), ligneManuelle(hote, port)]));
    setCochees((c) => ({ ...c, [hote]: true }));
    setManuel("");
  };

  const affichees = useMemo(() => trierAppareils((trouvees || []).filter((l) => !camerasSeules || selectionnable(l)), tri), [trouvees, camerasSeules, tri]);
  const choisies = (trouvees || []).filter((l) => cochees[l.hote] && selectionnable(l));
  const basculer = (l) => { if (selectionnable(l)) setCochees((x) => ({ ...x, [l.hote]: !x[l.hote] })); };

  const importer = async () => {
    setImports(true);
    setBilan([]);
    toast.info(`Import de ${choisies.length} caméra(s) en cours…`);
    const lignes = [];
    for (const c of choisies) {
      try {
        // 1) la caméra donne ses flux par ONVIF ; 2) on enregistre celui de la qualité choisie comme une fiche RTSP ordinaire
        const r = await api("/onvif/flux", { methode: "POST", corps: { hote: c.hote, port: c.port, utilisateur, mot_de_passe: motDePasse } });
        const profil = qualite === "secondaire" && r.profils.length > 1 ? r.profils[1] : r.profils[0];
        const nom = [r.fabricant, r.modele].filter(Boolean).join(" ") || c.nom || `Caméra ${c.hote}`;
        await api("/cameras", { methode: "POST", corps: {
          nom: nom.slice(0, 80), protocole: profil.protocole, fabricant: r.fabricant || "", hote: profil.hote, port: profil.port, chemin: profil.chemin,
          utilisateur, mot_de_passe: motDePasse, detecter_visages: options.visages, detecter_plaques: options.plaques } });
        lignes.push({ hote: c.hote, ok: true, texte: `${nom} — flux ${profil.largeur} × ${profil.hauteur}` });
      } catch (err) {
        // Appareil qui n'a pas répondu à ONVIF : l'import automatique est impossible, on dit quoi faire à la place
        lignes.push({ hote: c.hote, ok: false, texte: c.onvif ? err.message : `${err.message} Cet appareil ne répond pas à ONVIF : utilisez « Créer la fiche » sur sa ligne.` });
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
    <Fenetre titre="Chercher Les Caméras Du Réseau" picto="radar" largeur="max-w-4xl" onFermer={onFermer} pied={pied}>
      {/* Mode découverte : on le redit ICI, là où des adresses s'affichent, pour qu'aucun exemple ne soit pris pour un vrai appareil */}
      {/* Mode autonome : la recherche est faite par le téléphone, qui en sait moins qu'un PC (pas d'adresse MAC) */}
      {MODE_AUTONOME && (
        <p className="rounded-lg bg-slate-50 px-3 py-2 text-xs text-slate-600" role="note">Recherche faite par ce téléphone sur son réseau Wi-Fi. Android ne donne pas les adresses MAC : le fabricant n'est donc pas reconnu, et le type est estimé d'après les services ouverts sur chaque appareil.</p>
      )}
      {MODE_DEMO && (
        <div className="flex items-start gap-2 rounded-lg border border-ambre bg-ambre-clair px-3 py-2 text-sm text-amber-900" role="note">
          <Picto nom="alerte" className="mt-0.5 h-5 w-5 shrink-0" />
          <span><b>Mode découverte :</b> les appareils affichés ici sont des <b>exemples fictifs</b>. Aucune recherche n'est faite sur votre réseau.
            Définissez l'adresse de la passerelle (Réglages) pour chercher vos vraies caméras.</span>
        </div>
      )}

      <div className="section border-primary">
        <h3 className="mb-2 text-sm font-semibold text-primary-dark">1. Chercher</h3>
        <p className="mb-3 text-xs text-slate-600">{MODE_AUTONOME ? "Vigie sonde le réseau Wi-Fi du téléphone : elle liste tous les appareils qui répondent (adresse, type estimé)" : "La passerelle sonde son réseau local : elle liste tous les appareils qui répondent (adresse, fabricant d'après l'adresse MAC, type estimé)"}
          et interroge les caméras compatibles ONVIF. Une caméra sans ONVIF (Xiaomi, Tapo…) apparaît aussi : sa fiche se crée alors à la main.</p>
        <div className="flex flex-wrap items-end gap-2">
          <button type="button" className="btn-primaire" onClick={chercher} disabled={recherche}><Picto nom={trouvees ? "actualiser" : "radar"} />{recherche ? "Recherche En Cours…" : trouvees ? "Actualiser La Recherche" : "Chercher Sur Le Réseau"}</button>
          <Champ libelle="Ou ajouter une adresse à la main" picto="lien" className="min-w-[12rem] flex-1">
            <input className="input pl-9" value={manuel} onChange={(e) => setManuel(e.target.value)} placeholder="192.168.1.64 ou 192.168.1.64:8000" autoCapitalize="none"
              onKeyDown={(e) => { if (e.key === "Enter") { e.preventDefault(); ajouterManuelle(); } }} />
          </Champ>
          <button type="button" className="btn-secondaire" onClick={ajouterManuelle} disabled={!manuel.trim()}><Picto nom="plus" />Ajouter</button>
        </div>
      </div>

      <div className="section border-nuit-700">
        <div className="mb-2 flex flex-wrap items-center gap-x-4 gap-y-1">
          <h3 className="text-sm font-semibold text-nuit-700">2. Cocher les caméras à importer</h3>
          {trouvees && trouvees.length > 0 && (
            <label className="ml-auto flex min-h-[44px] items-center gap-2 text-xs text-slate-700">
              <input type="checkbox" className="h-4 w-4 accent-primary" checked={camerasSeules} onChange={(e) => setCamerasSeules(e.target.checked)} />Caméras seulement
            </label>
          )}
        </div>
        {!trouvees && <p className="text-sm text-slate-500">Lancez d'abord la recherche.</p>}
        {trouvees && !trouvees.length && <p className="text-sm text-slate-500">Aucun appareil pour l'instant.</p>}
        {trouvees && trouvees.length > 0 && (
          <>
            {infos && (
              <p className="mb-2 text-xs text-slate-600">Réseau sondé : <span className="font-mono">{infos.reseau}</span> · {trouvees.filter((l) => !l.manuelle).length} appareil(s)
                {!infos.liste_complete && !MODE_AUTONOME && " · fabricants : liste réduite (la passerelle n'a pas pu télécharger la liste complète)"}</p>
            )}
            {/* Le cadre défile de lui-même : le défilement automatique des grands tableaux (règle 24) n'a pas à s'en mêler */}
            <div className="max-h-72 overflow-auto rounded-lg border border-slate-200 bg-white">
              <table className="tableau" data-sans-defilement>
                <thead className="sticky top-0 z-10">
                  <tr>
                    <th aria-label="Sélection" />
                    <ThTri colonne="adresse" tri={tri} onTri={setTri}>Adresse</ThTri>
                    <ThTri colonne="appareil" tri={tri} onTri={setTri}>Appareil</ThTri>
                    <ThTri colonne="mac" tri={tri} onTri={setTri}>Adresse MAC</ThTri>
                    <ThTri colonne="type" tri={tri} onTri={setTri}>Type estimé</ThTri>
                    <th className="text-right">Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {affichees.map((l) => {
                    const peut = selectionnable(l);
                    const diag = diagnosticPorts(l);
                    return (
                      <tr key={l.hote} aria-selected={!!cochees[l.hote] && peut} onClick={() => basculer(l)} className={peut ? "" : "!cursor-default text-slate-500"}>
                        <td>
                          <input type="checkbox" className="h-4 w-4 accent-primary" checked={!!cochees[l.hote] && peut} disabled={!peut} onChange={() => basculer(l)} onClick={(e) => e.stopPropagation()}
                            aria-label={peut ? `Importer ${l.hote}` : `${l.hote} n'est pas une caméra`} />
                        </td>
                        <td className="whitespace-nowrap">
                          <span className="font-mono">{l.hote}{l.onvif || l.manuelle ? `:${l.port}` : ""}</span>
                          {/* Sous l'adresse : visible sur un téléphone sans faire défiler le tableau */}
                          {diag && (
                            <>
                              {diag.ports && <div className="text-xs text-slate-600">{diag.ports}</div>}
                              <div className={`text-xs font-semibold ${{ oui: "text-emerald-700", "peut-etre": "text-amber-700", non: "text-slate-500" }[diag.ton]}`}>{diag.texte}</div>
                            </>
                          )}
                        </td>
                        <td>
                          <div className="flex flex-wrap items-center gap-1.5">
                            <span>{libelleAppareil(l) || <span className="text-slate-400">—</span>}</span>
                            {l.onvif && <span className="rounded-full bg-primary-clair px-2 py-0.5 text-xs font-medium text-primary-dark">ONVIF</span>}
                            {l.fictif && <span className="rounded-full bg-ambre-clair px-2 py-0.5 text-xs font-semibold text-amber-900">Exemple fictif</span>}
                          </div>
                          {l.fabricant && l.fabricant !== libelleAppareil(l) && <div className="text-xs text-slate-500">{l.fabricant}</div>}
                        </td>
                        <td className="whitespace-nowrap">
                          {l.mac ? (
                            <><span className="font-mono text-xs">{l.mac}</span>{" "}
                              <span className={`rounded-full px-2 py-0.5 text-xs ${l.macAleatoire ? "bg-slate-200 text-slate-700" : "bg-emerald-50 text-emerald-800"}`}
                                title={l.macAleatoire ? "Adresse privée tirée au hasard par l'appareil (téléphone, tablette) : le fabricant ne peut pas être connu" : "Adresse d'usine : ses premiers chiffres désignent le fabricant"}>
                                {l.macAleatoire ? "Aléatoire" : "Fixe"}</span></>
                          ) : <span className="text-slate-400">—</span>}
                        </td>
                        <td>{l.type}</td>
                        <td className="text-right">
                          {peut && !l.onvif && (
                            <button type="button" className="btn-picto" onClick={(e) => { e.stopPropagation(); setACreer(l); }} aria-label={`Créer la fiche de ${l.hote}`} title="Créer la fiche à la main (caméra sans ONVIF)"><Picto nom="crayon" /></button>
                          )}
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
            <p className="mt-2 text-xs text-slate-600">Sous chaque adresse : les ports ouverts et ce qu'ils disent du flux local. « Pas de flux local détecté » = la vidéo passe
              sans doute par les serveurs du fabricant, ou le flux local est à activer dans son application. Une caméra sur batterie endormie peut ne pas apparaître.
              Le type est une estimation. Caméra <b>ONVIF</b> : cochez-la puis importez. Caméra sans ONVIF : crayon « Créer la fiche », avec l'adresse et le fabricant déjà remplis.</p>
          </>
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

      {/* Caméra sans ONVIF : la fenêtre « Nouvelle Caméra » s'ouvre par-dessus, pré-remplie ; la recherche reste affichée derrière */}
      {aCreer && reference && (
        <FenetreCamera camera={null} depuis={ficheDepuisAppareil(aCreer, reference.fabricants)} reference={reference} onFermer={() => setACreer(null)}
          onEnregistree={() => { setACreer(null); onImportees(); }} />
      )}
    </Fenetre>
  );
}
