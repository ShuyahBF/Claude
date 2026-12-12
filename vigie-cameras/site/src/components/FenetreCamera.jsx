import { useMemo, useState } from "react";
import Champ from "@/components/Champ";
import ChampMotDePasse from "@/components/ChampMotDePasse";
import Fenetre from "@/components/Fenetre";
import LiaisonTelephone from "@/components/LiaisonTelephone";
import Picto from "@/components/Picto";
import { useToast } from "@/components/Toast";
import { MODE_AUTONOME, api } from "@/lib/api";
import { appliquerFabricant, appliquerProtocole, fabricantConnu, fichePourEnvoi, ficheVide } from "@/lib/formulaire";

// UNE fenêtre pour CRÉER et MODIFIER une caméra (règle « une fenêtre, un geste »).
// Trois sections à liseré de couleur : identification, connexion (selon le protocole choisi), détections.
// « Tester La Connexion » essaie le flux avec les valeurs du formulaire, même non enregistrées, et montre une image.
// `depuis` (facultatif, création seulement) : valeurs proposées au départ, par exemple l'adresse et le fabricant d'un appareil
// trouvé par la recherche sur le réseau.
export default function FenetreCamera({ camera, reference, onFermer, onEnregistree, depuis = null }) {
  const toast = useToast();
  const creation = !camera;
  const depart = useMemo(() => (camera ? { ...ficheVide(), ...camera, port: camera.port ?? "", mot_de_passe: "" } : { ...ficheVide(), ...(depuis || {}) }), [camera, depuis]);
  const [fiche, setFiche] = useState(depart);
  const [essai, setEssai] = useState(null);               // { image, largeur, hauteur, adresse } ou { erreur }
  const [essaiEnCours, setEssaiEnCours] = useState(false);
  const [enregistrement, setEnregistrement] = useState(false);

  const protocole = reference.protocoles.find((p) => p.code === fiche.protocole) || reference.protocoles[0];
  const champs = protocole.champs;
  const connu = fabricantConnu(reference.fabricants, fiche.fabricant);
  const modifie = JSON.stringify(fiche) !== JSON.stringify(depart);
  const changer = (champ) => (e) => setFiche((f) => ({ ...f, [champ]: e.target.type === "checkbox" ? e.target.checked : e.target.value }));
  const envoi = () => fichePourEnvoi(fiche, !creation && camera.a_mot_de_passe);

  const tester = async () => {
    setEssaiEnCours(true);
    setEssai(null);
    toast.info(MODE_AUTONOME ? "Ouverture du direct d'essai en cours…" : "Essai de connexion en cours… (20 secondes au plus)");
    try {
      const r = await api("/cameras/tester", { methode: "POST", corps: { ...envoi(), nom: fiche.nom.trim() || "Essai", id: camera ? camera.id : null } });
      // Mode autonome : l'essai OUVRE le direct dans l'écran vidéo de l'application (on y voit tout de suite si la caméra répond)
      if (r.ouvert) return;
      setEssai(r);
      toast.succes(`Connexion réussie : image de ${r.largeur} × ${r.hauteur} points.`);
    } catch (err) {
      setEssai({ erreur: err.message });
      toast.erreur(err.message);
    } finally {
      setEssaiEnCours(false);
    }
  };

  // « Trouver Le Réglage Tout Seul » : la passerelle essaie les réglages usuels (marque, chemins répandus, ONVIF) ;
  // l'utilisateur n'a que l'adresse et le mot de passe à donner. Le résultat remplit protocole, port et chemin.
  const [recherche, setRecherche] = useState(false);
  const trouver = async () => {
    setRecherche(true);
    setEssai(null);
    toast.info("Recherche du réglage de la caméra en cours… (1 minute au plus)");
    try {
      const r = await api("/cameras/trouver", { methode: "POST", corps: { hote: fiche.hote, utilisateur: fiche.utilisateur || "admin", mot_de_passe: fiche.mot_de_passe, marque: fiche.fabricant } });
      setFiche((f) => ({ ...f, protocole: r.protocole, port: r.port, chemin: r.chemin || "" }));
      setEssai({ image: r.image, largeur: r.largeur, hauteur: r.hauteur, adresse: `${r.protocole}:${r.port}${r.chemin || ""}` });
      toast.succes(`Réglage trouvé après ${r.essais} essais au plus : protocole ${r.protocole}, port ${r.port}. Vérifiez l'image puis enregistrez.`);
    } catch (err) {
      setEssai({ erreur: err.message });
      toast.erreur(err.message);
    } finally {
      setRecherche(false);
    }
  };

  const enregistrer = async () => {
    setEnregistrement(true);
    try {
      const r = await api(creation ? "/cameras" : `/cameras/${camera.id}`, { methode: creation ? "POST" : "PUT", corps: envoi() });
      toast.succes(creation ? `Caméra « ${r.nom} » ajoutée.` : `Caméra « ${r.nom} » enregistrée.`);
      onEnregistree(r);
    } catch (err) {
      toast.erreur(err.message);
    } finally {
      setEnregistrement(false);
    }
  };

  const pied = (
    <>
      {modifie && <span className="mr-auto text-xs font-medium text-amber-700">● Modifié, non enregistré</span>}
      <button type="button" className="btn-secondaire" onClick={onFermer}>Annuler</button>
      <button type="button" className="btn-primaire" onClick={enregistrer} disabled={enregistrement || !fiche.nom.trim() || (!creation && !modifie)}>
        <Picto nom="valider" />{enregistrement ? "Enregistrement…" : "Enregistrer"}
      </button>
    </>
  );

  return (
    <Fenetre titre={creation ? "Nouvelle Caméra" : `Modifier « ${camera.nom} »`} picto="camera" onFermer={onFermer} pied={pied}>
      {/* ---------------- Identification ---------------- */}
      <div className="section border-primary">
        <h3 className="mb-3 text-sm font-semibold text-primary-dark">Identification</h3>
        <div className="grid gap-3 sm:grid-cols-2">
          <Champ libelle="Nom de la caméra" picto="texte" obligatoire>
            <input className="input pl-9" value={fiche.nom} onChange={changer("nom")} maxLength={80} placeholder="Portail principal" autoFocus={creation} />
          </Champ>
          <Champ libelle="Emplacement" picto="lieu">
            <input className="input pl-9" value={fiche.emplacement} onChange={changer("emplacement")} maxLength={120} placeholder="Entrée nord" />
          </Champ>
        </div>
      </div>

      {/* ---------------- Connexion ---------------- */}
      <div className="section border-nuit-700">
        <h3 className="mb-3 text-sm font-semibold text-nuit-700">Connexion à la caméra</h3>
        <div className="grid gap-3 sm:grid-cols-2">
          <Champ libelle="Protocole" picto="lien" obligatoire aide={protocole.aide} className="sm:col-span-2">
            <select className="input pl-9" value={fiche.protocole} onChange={(e) => setFiche((f) => appliquerProtocole(f, reference.protocoles, e.target.value))}>
              {reference.protocoles.map((p) => <option key={p.code} value={p.code}>{p.nom}</option>)}
            </select>
          </Champ>

          {champs.includes("chemin") && ["rtsp", "rtsps"].includes(fiche.protocole) && (
            <Champ libelle="Fabricant" picto="camera" aide="Suggestions : un fabricant connu pré-remplit le port et le chemin. Saisie libre possible.">
              <input className="input pl-9" list="vigie-fabricants" value={fiche.fabricant} maxLength={60} placeholder="Hikvision, Dahua, Reolink…"
                onChange={(e) => setFiche((f) => appliquerFabricant(f, reference.fabricants, e.target.value, protocole.port))} />
              <datalist id="vigie-fabricants">{reference.fabricants.map((f) => <option key={f.nom} value={f.nom} />)}</datalist>
            </Champ>
          )}
          {connu && champs.includes("chemin") && ["rtsp", "rtsps"].includes(fiche.protocole) && (
            <Champ libelle="Qualité du flux" picto="direct" aide="Le flux allégé est plus fluide sur un petit PC ; le principal lit mieux les plaques éloignées.">
              <select className="input pl-9" value={fiche.chemin === connu.secondaire ? "secondaire" : fiche.chemin === connu.principal ? "principal" : "autre"}
                onChange={(e) => e.target.value !== "autre" && setFiche((f) => ({ ...f, chemin: connu[e.target.value] }))}>
                <option value="principal">Flux principal (haute définition)</option>
                <option value="secondaire">Flux secondaire (allégé)</option>
                <option value="autre">Chemin saisi à la main</option>
              </select>
            </Champ>
          )}

          {fiche.protocole === "telephone" && (creation
            ? <p className="rounded-lg bg-primary-clair/60 px-3 py-2 text-sm text-slate-700 sm:col-span-2">Enregistrez la caméra : son <b>code de liaison</b> apparaîtra ici, à coller dans l'application Vigie du téléphone.</p>
            : <LiaisonTelephone camera={camera} />)}

          {champs.includes("hote") && (
            <Champ libelle="Adresse de la caméra" picto="lien" obligatoire aide="Adresse IP ou nom de la caméra sur le réseau.">
              <input className="input pl-9" value={fiche.hote} onChange={changer("hote")} maxLength={255} placeholder="192.168.1.64" inputMode="url" autoCapitalize="none" />
            </Champ>
          )}
          {champs.includes("port") && (
            <Champ libelle="Port" picto="texte" aide={protocole.port ? `Par défaut : ${protocole.port}.` : ""}>
              <input className="input pl-9" type="number" min="1" max="65535" value={fiche.port} onChange={changer("port")} placeholder={protocole.port || ""} />
            </Champ>
          )}
          {champs.includes("chemin") && (
            <Champ libelle="Chemin du flux" picto="texte" className="sm:col-span-2" aide="La partie de l'adresse après le port (donnée par la notice de la caméra).">
              <input className="input pl-9 font-mono" value={fiche.chemin} onChange={changer("chemin")} maxLength={500} placeholder="/Streaming/Channels/101" autoCapitalize="none" />
            </Champ>
          )}
          {champs.includes("numero") && (
            <Champ libelle="Numéro de la webcam" picto="texte" obligatoire aide="0 = première caméra du PC de la passerelle, 1 = deuxième…">
              <input className="input pl-9" type="number" min="0" max="63" value={fiche.chemin} onChange={changer("chemin")} placeholder="0" />
            </Champ>
          )}
          {champs.includes("fichier") && (
            <Champ libelle="Nom du fichier vidéo" picto="texte" obligatoire className="sm:col-span-2" aide="Fichier déposé dans le dossier « videos » des données de la passerelle.">
              <input className="input pl-9 font-mono" value={fiche.chemin} onChange={changer("chemin")} maxLength={200} placeholder="essai.mp4" autoCapitalize="none" />
            </Champ>
          )}
          {champs.includes("url") && (
            <Champ libelle="Adresse complète du flux" picto="lien" obligatoire className="sm:col-span-2" aide="Sans identifiant ni mot de passe : saisissez-les dans les champs ci-dessous.">
              <input className="input pl-9 font-mono" value={fiche.url} onChange={changer("url")} maxLength={1000} placeholder="srt://192.168.1.80:9000" autoCapitalize="none" />
            </Champ>
          )}
          {champs.includes("securise") && (
            <label className="flex items-center gap-2 text-sm sm:col-span-2">
              <input type="checkbox" className="h-4 w-4 accent-primary" checked={fiche.securise} onChange={changer("securise")} />
              Connexion chiffrée (https)
            </label>
          )}
          {champs.includes("identifiants") && (
            <>
              <Champ libelle="Identifiant" picto="utilisateur" aide="Compte créé dans la caméra (souvent « admin »).">
                <input className="input pl-9" value={fiche.utilisateur} onChange={changer("utilisateur")} maxLength={120} placeholder="admin" autoCapitalize="none" autoComplete="off" />
              </Champ>
              <Champ libelle="Mot de passe de la caméra" picto="cadenas"
                aide={!creation && camera.a_mot_de_passe ? "Laissez vide pour garder le mot de passe enregistré." : (MODE_AUTONOME ? "Gardé sur ce téléphone (mémoire privée de Vigie), jamais réaffiché." : "Gardé sur la passerelle, jamais réaffiché.")}>
                <ChampMotDePasse className="input pl-9" value={fiche.mot_de_passe} onChange={changer("mot_de_passe")} maxLength={200} autoComplete="new-password"
                  placeholder={!creation && camera.a_mot_de_passe ? "•••••••• (inchangé)" : ""} />
              </Champ>
            </>
          )}
        </div>

        {/* Essai de connexion : jamais supposé, toujours vérifiable */}
        <div className="mt-4 flex flex-wrap items-start gap-3">
          <button type="button" className="btn-secondaire" onClick={tester} disabled={essaiEnCours || (creation && fiche.protocole === "telephone")}>
            <Picto nom="eclair" />{essaiEnCours ? "Essai En Cours…" : MODE_AUTONOME ? "Tester (Ouvre Le Direct)" : "Tester La Connexion"}
          </button>
          {!MODE_AUTONOME && fiche.hote.trim() && !["usb", "telephone", "fichier", "url"].includes(fiche.protocole) && (
            <button type="button" className="btn-secondaire" onClick={trouver} disabled={recherche || essaiEnCours} title="Essaie les réglages usuels jusqu'à obtenir une image : il suffit de donner l'adresse et le mot de passe">
              <Picto nom="eclair" />{recherche ? "Recherche En Cours…" : "Trouver Le Réglage Tout Seul"}
            </button>
          )}
          {essai && essai.erreur && <p className="flex-1 rounded-lg bg-red-50 px-3 py-2 text-sm text-red-800">{essai.erreur}</p>}
          {essai && essai.image && (
            <div className="flex-1">
              <img src={essai.image} alt="Image reçue de la caméra" className="max-h-48 rounded-lg border border-slate-300" />
              <p className="mt-1 text-xs text-slate-600">Image reçue : {essai.largeur} × {essai.hauteur} points · <span className="font-mono">{essai.adresse}</span></p>
            </div>
          )}
        </div>
      </div>

      {/* ---------------- Détections ---------------- */}
      <div className="section border-ambre">
        <h3 className="mb-3 text-sm font-semibold text-amber-800">Détections branchées sur le flux</h3>
        <div className="grid gap-3 sm:grid-cols-2">
          <label className="flex items-start gap-2 text-sm">
            <input type="checkbox" className="mt-0.5 h-4 w-4 accent-primary" checked={fiche.detecter_visages} onChange={changer("detecter_visages")} />
            <span><span className="flex items-center gap-1 font-semibold"><Picto nom="visage" className="h-4 w-4 text-primary" />Visages (personnes)</span>
              <span className="block text-xs text-slate-500">Repère les visages ; n'identifie personne.{!reference.detecteurs.visages.disponible && ` ${reference.detecteurs.visages.message}`}</span></span>
          </label>
          <label className="flex items-start gap-2 text-sm">
            <input type="checkbox" className="mt-0.5 h-4 w-4 accent-primary" checked={fiche.detecter_plaques && reference.detecteurs.plaques.disponible} onChange={changer("detecter_plaques")} disabled={!reference.detecteurs.plaques.disponible} />
            <span><span className="flex items-center gap-1 font-semibold"><Picto nom="plaque" className="h-4 w-4 text-amber-600" />Plaques d'immatriculation (véhicules)</span>
              <span className="block text-xs text-slate-500">Repère la plaque et lit ses caractères.{!reference.detecteurs.plaques.disponible && ` ${reference.detecteurs.plaques.message}`}</span></span>
          </label>
          {!MODE_AUTONOME && <Champ libelle="Analyses par seconde" picto="horloge" aide="Plus d'analyses = détection plus réactive, mais PC plus sollicité.">
            <select className="input pl-9" value={String(fiche.cadence)} onChange={changer("cadence")}>
              <option value="1">1 par seconde (économe)</option>
              <option value="2">2 par seconde (conseillé)</option>
              <option value="5">5 par seconde (véhicules rapides)</option>
              <option value="10">10 par seconde (PC puissant)</option>
            </select>
          </Champ>}
          {!MODE_AUTONOME && <label className="flex items-start gap-2 text-sm">
            <input type="checkbox" className="mt-0.5 h-4 w-4 accent-primary" checked={fiche.surveillance} onChange={changer("surveillance")} />
            <span><span className="font-semibold">Surveillance continue</span>
              <span className="block text-xs text-slate-500">La passerelle analyse cette caméra en permanence, même quand personne ne la regarde. Sinon, seulement pendant le direct.</span></span>
          </label>}
          {MODE_AUTONOME && <p className="rounded-lg bg-slate-50 px-3 py-2 text-xs text-slate-600 sm:col-span-2">En mode autonome, les visages sont repérés pendant que le direct est ouvert ; une image est alors gardée dans le stockage du téléphone.</p>}
        </div>
      </div>
    </Fenetre>
  );
}
