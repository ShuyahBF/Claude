// ===== Création du compte et déverrouillage =====
import { useEffect, useState } from 'react'
import { Champ, ChampMotDePasse, Coche, CONTOUR, Fenetre, Liste, PLEIN, toast } from '../composants'
import { modifier, toutEffacer } from '../lib/stockage'
import { empreinte, LONGUEUR_MIN, nouveauSel } from '../lib/securite'
import { biometriePossible, demanderBiometrie, programmerRappels } from '../lib/natif'
import { NIVEAUX } from '../lib/planning'

export function Inscription({ ouvrir }) {
  const [f, setF] = useState({ nom: '', classe: '', whatsapp: '', niveau: 'Moyen', passe: '', confirmation: '', biometrie: false, accord: false })
  const [enCours, setEnCours] = useState(false)
  const champ = (cle) => (valeur) => setF((x) => ({ ...x, [cle]: valeur }))

  async function creer(e) {
    e.preventDefault()
    const erreur = !f.nom.trim() || !f.classe.trim() ? 'Indiquez votre nom et votre classe'
      : f.passe.length < LONGUEUR_MIN ? `Mot de passe : ${LONGUEUR_MIN} caractères au moins`
        : f.passe !== f.confirmation ? 'Les deux saisies sont différentes'
          : !f.accord ? "L'accord est nécessaire" : ''
    if (erreur) return toast(erreur)
    setEnCours(true)
    const sel = nouveauSel()
    const hache = await empreinte(f.passe, sel)
    ouvrir()
    modifier({ profil: { nom: f.nom.trim(), classe: f.classe.trim(), whatsapp: f.whatsapp.trim(), niveau: f.niveau,
      sel, empreinte: hache, biometrie: f.biometrie, rappels: false, meilleure: 'Matin', dureeMax: 2 } })
  }

  return (
    <form onSubmit={creer} className="mx-auto max-w-md space-y-3 p-5">
      <h1 className="text-3xl font-bold">🌼 Pollen-i</h1>
      <p>Créez votre compte. Il reste sur cet appareil.</p>
      <Champ libelle="Nom et prénom *" picto="👤" placeholder="BADINI Awa" value={f.nom} onChange={(e) => champ('nom')(e.target.value)} />
      <Champ libelle="Classe ou filière *" picto="🎓" placeholder="Terminale D, Licence 2 Droit…" value={f.classe} onChange={(e) => champ('classe')(e.target.value)} />
      <Champ libelle="Numéro WhatsApp (facultatif)" picto="📱" inputMode="tel" placeholder="70 00 00 00" value={f.whatsapp} onChange={(e) => champ('whatsapp')(e.target.value)} />
      <Liste libelle="Niveau de compréhension" valeur={f.niveau} choix={NIVEAUX} surChoix={champ('niveau')} />
      <ChampMotDePasse libelle="Mot de passe ou PIN *" valeur={f.passe} surSaisie={champ('passe')} />
      <ChampMotDePasse libelle="Confirmer *" valeur={f.confirmation} surSaisie={champ('confirmation')} />
      {biometriePossible() && <Coche texte="Ouvrir aussi avec mon empreinte ou mon visage" valeur={f.biometrie} surChoix={champ('biometrie')} />}
      <Coche texte="Je suis majeur(e), ou mon parent / tuteur est d'accord *" valeur={f.accord} surChoix={champ('accord')} />
      <button className={`${PLEIN} w-full`} disabled={enCours}>Créer mon compte</button>
    </form>
  )
}

export function Verrou({ profil, ouvrir }) {
  const [passe, setPasse] = useState('')
  const [oubli, setOubli] = useState(false)
  const biometrie = profil.biometrie && biometriePossible()

  useEffect(() => { if (biometrie) demanderBiometrie(ouvrir) }, []) // eslint-disable-line

  async function verifier(e) {
    e.preventDefault()
    if ((await empreinte(passe, profil.sel)) === profil.empreinte) ouvrir()
    else toast('Mot de passe incorrect')
  }

  return (
    <form onSubmit={verifier} className="mx-auto flex min-h-dvh max-w-md flex-col justify-center gap-3 p-6">
      <h1 className="text-2xl font-bold">Bonjour {profil.nom}</h1>
      <ChampMotDePasse libelle="Mot de passe ou PIN" valeur={passe} surSaisie={setPasse} />
      <button className={PLEIN}>Ouvrir</button>
      {biometrie && <button type="button" className={CONTOUR} onClick={() => demanderBiometrie(ouvrir)}>👆 Empreinte ou visage</button>}
      <button type="button" className="min-h-11 text-sm underline" onClick={() => setOubli(true)}>Mot de passe oublié ?</button>
      {oubli && (
        <Fenetre titre="Tout Effacer ?" picto="⚠️" fermer={() => setOubli(false)}>
          <p>Sans compte en ligne, le mot de passe ne peut pas être retrouvé. Recommencer efface définitivement votre profil, vos matières, vos horaires et votre planning.</p>
          <button type="button" className={`${CONTOUR} w-full`} onClick={() => { toutEffacer(); programmerRappels({ profil: null, seances: [], matieres: [] }) }}>Effacer définitivement</button>
        </Fenetre>
      )}
    </form>
  )
}
