// ===== Horaires de la semaine : temps libre pour étudier et activités (sport, cours, repos) =====
import { useState } from 'react'
import { Champ, Coche, CONTOUR, Fenetre, Liste, PLEIN, toast } from '../composants'
import { donnees, modifier, nouvelId, useDonnees } from '../lib/stockage'
import { heure, JOURS } from '../lib/planning'

// Heures proposées : de 4h à 23h30, par demi-heure
const HEURES = Array.from({ length: 40 }, (_, i) => [240 + i * 30, heure(240 + i * 30)])

export default function Horaires() {
  const { creneaux } = useDonnees()
  const [edition, setEdition] = useState(null)

  /** Ajoute les horaires courants, du lundi au samedi. */
  const habituels = () => modifier({ creneaux: [1, 2, 3, 4, 5, 6].flatMap((jour) => [[420, 600], [900, 1020]].map(([debut, fin], i) => (
    { id: jour * 10 + i, jour, debut, fin, bloque: false, libelle: '' }))) })

  return (
    <div className="space-y-2">
      <div className="flex items-center">
        <h1 className="flex-1 text-2xl font-bold">Mes Horaires</h1>
        <button className={PLEIN} onClick={() => setEdition({ jour: 1, debut: 420, fin: 600, bloque: false, libelle: '' })}>➕ Nouveau</button>
      </div>
      {!creneaux.length && <button className={CONTOUR} onClick={habituels}>Partir de 7h-10h et 15h-17h, du lundi au samedi</button>}
      {JOURS.map((nom, i) => {
        const liste = creneaux.filter((c) => c.jour === i + 1).sort((a, b) => a.debut - b.debut)
        return !!liste.length && (
          <section key={nom} className="space-y-1">
            <h2 className="font-bold text-feuille">{nom}</h2>
            {liste.map((c) => (
              <button key={c.id} className={`flex w-full gap-3 rounded-xl p-3 text-left ${c.bloque ? 'bg-slate-200' : 'bg-amber-100'}`} onClick={() => setEdition(c)}>
                <span>{c.bloque ? '⛔' : '📖'}</span><span className="flex-1">{heure(c.debut)} – {heure(c.fin)}</span>
                <span>{c.bloque ? c.libelle || 'Activité' : 'Étude'} ✏️</span>
              </button>
            ))}
          </section>
        )
      })}
      {edition && <FenetreHoraire origine={edition} fermer={() => setEdition(null)} />}
    </div>
  )
}

function FenetreHoraire({ origine, fermer }) {
  const [f, setF] = useState(origine)
  const champ = (cle) => (v) => setF({ ...f, [cle]: v })

  function enregistrer() {
    if (f.fin - f.debut < 30) return toast('La fin doit venir au moins 30 minutes après le début')
    const { creneaux } = donnees()
    const fiche = { ...f, libelle: f.bloque ? f.libelle.trim() : '' }
    modifier({ creneaux: origine.id ? creneaux.map((c) => (c.id === origine.id ? fiche : c)) : [...creneaux, { ...fiche, id: nouvelId(creneaux) }] })
    fermer()
  }

  return (
    <Fenetre titre={origine.id ? "Modifier L'horaire" : 'Nouvel Horaire'} picto="🕒" fermer={fermer} valider={enregistrer}
      modifie={JSON.stringify(f) !== JSON.stringify(origine)}>
      <Liste libelle="Jour" valeur={f.jour} choix={JOURS.map((j, i) => [i + 1, j])} surChoix={champ('jour')} />
      <div className="grid grid-cols-2 gap-3">
        <Liste libelle="De" valeur={f.debut} choix={HEURES} surChoix={champ('debut')} />
        <Liste libelle="À" valeur={f.fin} choix={HEURES} surChoix={champ('fin')} />
      </div>
      <Coche texte="Activité (ce n'est pas du temps d'étude)" valeur={f.bloque} surChoix={champ('bloque')} />
      {f.bloque && <Champ libelle="Activité" picto="⚽" placeholder="Sport, cours, repos…" value={f.libelle} onChange={(e) => champ('libelle')(e.target.value)} />}
      {!!origine.id && <button type="button" className={`${CONTOUR} w-full`}
        onClick={() => { modifier({ creneaux: donnees().creneaux.filter((c) => c.id !== origine.id) }); fermer() }}>🗑️ Supprimer</button>}
    </Fenetre>
  )
}
