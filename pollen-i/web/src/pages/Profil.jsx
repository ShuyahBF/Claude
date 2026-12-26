// ===== Profil : identité, niveau (modifiable à tout moment), préférences du planning, rappels =====
import { useState } from 'react'
import { Champ, Coche, Liste, PLEIN, toast } from '../composants'
import { donnees, modifier, useDonnees } from '../lib/stockage'
import { biometriePossible, programmerRappels, surAndroid } from '../lib/natif'
import { NIVEAUX, PERIODES } from '../lib/planning'

export default function Profil() {
  const { profil } = useDonnees()
  const [p, setP] = useState(profil)
  const champ = (cle) => (v) => setP({ ...p, [cle]: v })
  const modifie = JSON.stringify(p) !== JSON.stringify(profil)

  function enregistrer(e) {
    e.preventDefault()
    modifier({ profil: p })
    programmerRappels(donnees())
    toast('Profil enregistré')
  }

  return (
    <form onSubmit={enregistrer} className="space-y-3">
      <h1 className="text-2xl font-bold">Mon Profil</h1>
      <Champ libelle="Nom et prénom" picto="👤" placeholder="BADINI Awa" value={p.nom} onChange={(e) => champ('nom')(e.target.value)} required />
      <Champ libelle="Classe ou filière" picto="🎓" value={p.classe} onChange={(e) => champ('classe')(e.target.value)} />
      <Champ libelle="Numéro WhatsApp" picto="📱" inputMode="tel" placeholder="70 00 00 00" value={p.whatsapp} onChange={(e) => champ('whatsapp')(e.target.value)} />
      <Liste libelle="Niveau de compréhension" valeur={p.niveau} choix={NIVEAUX} surChoix={champ('niveau')} />
      <Liste libelle="Je travaille le mieux" valeur={p.meilleure} choix={PERIODES} surChoix={champ('meilleure')} />
      <Liste libelle="Durée maximale d'une séance" valeur={p.dureeMax} choix={[[1, '1 h'], [2, '2 h'], [3, '3 h']]} surChoix={champ('dureeMax')} />
      {surAndroid() && <Coche texte="Rappel 10 minutes avant chaque séance" valeur={p.rappels} surChoix={champ('rappels')} />}
      {biometriePossible() && <Coche texte="Ouvrir avec mon empreinte ou mon visage" valeur={p.biometrie} surChoix={champ('biometrie')} />}
      {modifie && <p className="text-xs text-amber-700">Modifié, non enregistré</p>}
      <button className={`${PLEIN} w-full`} disabled={!modifie}>Enregistrer</button>
      <p className="text-xs text-slate-500">Version {__VERSION__}</p>
    </form>
  )
}
