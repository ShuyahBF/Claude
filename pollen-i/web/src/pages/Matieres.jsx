// ===== Liste des matières : colonnes triables (croissant, décroissant, ordre d'origine) =====
import { useState } from 'react'
import { Champ, Coche, CONTOUR, Fenetre, Liste, PLEIN } from '../composants'
import { donnees, modifier, nouvelId, useDonnees } from '../lib/stockage'
import { programmerRappels } from '../lib/natif'
import { DIFFICULTES, heure, simplifier } from '../lib/planning'

/** Couleur de repère d'une matière. */
export const couleur = (id) => ['#FFE3A3', '#CDE9D6', '#D3E4FF', '#F9D2D8', '#E6D8F5', '#D2EFEF'][id % 6]

// Matières courantes proposées (la saisie reste libre)
const SUGGESTIONS = ['Mathématiques', 'Français', 'Physique-Chimie', 'SVT', 'Philosophie', 'Histoire-Géographie', 'Anglais',
  'Culture Générale', 'Psychotechnique', 'Économie', 'Droit', 'Informatique', 'Comptabilité', 'Allemand']

const nombre = (v) => String(v).replace('.', ',')

export default function Matieres() {
  const { matieres, seances } = useDonnees()
  const [edition, setEdition] = useState(null)
  const [tri, setTri] = useState({ colonne: '', sens: 0 }) // sens : 0 = origine, 1 = croissant, -1 = décroissant
  const minutes = (m) => seances.filter((s) => s.matiereId === m.id).reduce((t, s) => t + s.fin - s.debut, 0)
  const valeur = { nom: (m) => simplifier(m.nom), coef: (m) => m.coefficient, temps: minutes }
  const triees = !tri.sens ? matieres : [...matieres].sort((a, b) => {
    const x = valeur[tri.colonne](a)
    const y = valeur[tri.colonne](b)
    return (x < y ? -1 : x > y ? 1 : 0) * tri.sens
  })
  const trier = (colonne) => setTri((t) => (t.colonne !== colonne ? { colonne, sens: 1 } : { colonne, sens: t.sens === 1 ? -1 : t.sens === -1 ? 0 : 1 }))
  const entete = (titre, colonne, droite) => (
    <th className={`p-0 ${droite ? 'text-right' : 'text-left'}`}>
      <button className={`min-h-11 px-2 font-bold ${tri.colonne === colonne && tri.sens ? 'text-orange-600' : ''}`} onClick={() => trier(colonne)}>
        {titre} {tri.colonne !== colonne || !tri.sens ? '⇅' : tri.sens === 1 ? '▲' : '▼'}
      </button>
    </th>
  )

  return (
    <div className="space-y-3">
      <div className="flex items-center">
        <h1 className="flex-1 text-2xl font-bold">Mes Matières</h1>
        <button className={PLEIN} onClick={() => setEdition({ nom: '', coefficient: 1, difficulte: 'Moyenne', semestre: '', ue: '', credits: 0 })}>➕ Nouvelle</button>
      </div>
      {!matieres.length ? <p>Aucune matière pour le moment.</p> : (
        <table className="w-full overflow-hidden rounded-xl bg-white">
          <thead className="bg-amber-100 text-sm"><tr>{entete('Matière', 'nom')}{entete('Coef.', 'coef', true)}{entete('Par semaine', 'temps', true)}</tr></thead>
          <tbody>
            {triees.map((m) => (
              <tr key={m.id} className="cursor-pointer border-t hover:bg-amber-50" onClick={() => setEdition(m)}>
                <td className="p-3"><span className="mr-2 inline-block h-3 w-3 rounded" style={{ background: couleur(m.id) }} />{m.nom}</td>
                <td className="p-3 text-right">{nombre(m.coefficient)}</td>
                <td className="p-3 text-right">{minutes(m) ? heure(minutes(m)) : '—'} ✏️</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
      {edition && <FenetreMatiere origine={edition} fermer={() => setEdition(null)} />}
    </div>
  )
}

/** La même fenêtre sert à créer et à modifier. */
function FenetreMatiere({ origine, fermer }) {
  const [f, setF] = useState({ ...origine, coefficient: nombre(origine.coefficient) })
  const [lmd, setLmd] = useState(!!(origine.semestre || origine.ue || origine.credits))
  const champ = (cle) => (e) => setF({ ...f, [cle]: e.target.value })
  const coef = Number(String(f.coefficient).replace(',', '.'))
  const nouvelle = {
    ...f, nom: f.nom.trim(), coefficient: coef > 0 && coef <= 50 ? coef : 1,
    semestre: lmd ? f.semestre.trim() : '', ue: lmd ? f.ue.trim() : '', credits: lmd ? Math.min(Math.max(parseInt(f.credits, 10) || 0, 0), 60) : 0,
  }

  function enregistrer() {
    if (!nouvelle.nom) return
    const { matieres } = donnees()
    modifier({ matieres: origine.id ? matieres.map((m) => (m.id === origine.id ? nouvelle : m)) : [...matieres, { ...nouvelle, id: nouvelId(matieres) }] })
    fermer()
  }
  function supprimer() {
    const { matieres, seances } = donnees()
    modifier({ matieres: matieres.filter((m) => m.id !== origine.id), seances: seances.filter((s) => s.matiereId !== origine.id) })
    programmerRappels(donnees())
    fermer()
  }
  const propositions = f.nom.trim() ? SUGGESTIONS.filter((s) => s !== f.nom && simplifier(s).includes(simplifier(f.nom))).slice(0, 3) : []

  return (
    <Fenetre titre={origine.id ? 'Modifier La Matière' : 'Nouvelle Matière'} picto="📚" fermer={fermer} valider={enregistrer}
      modifie={JSON.stringify(nouvelle) !== JSON.stringify(origine)}>
      <Champ libelle="Nom de la matière *" picto="📖" value={f.nom} onChange={champ('nom')} required />
      {propositions.map((s) => <button key={s} type="button" className="mr-2 rounded-full bg-amber-100 px-3 py-2 text-sm" onClick={() => setF({ ...f, nom: s })}>{s}</button>)}
      <Champ libelle="Coefficient" picto="⚖️" inputMode="decimal" value={f.coefficient} onChange={champ('coefficient')} aide="1 par défaut" />
      <Liste libelle="Difficulté pour moi" valeur={f.difficulte} choix={Object.keys(DIFFICULTES)} surChoix={(v) => setF({ ...f, difficulte: v })} />
      <Coche texte="Régime LMD (semestre, UE, crédits)" valeur={lmd} surChoix={setLmd} />
      {lmd && (
        <>
          <Champ libelle="Semestre" picto="🗓️" placeholder="S3" value={f.semestre} onChange={champ('semestre')} />
          <Champ libelle="Unité d'enseignement (UE)" picto="🧩" value={f.ue} onChange={champ('ue')} />
          <Champ libelle="Crédits" picto="🏅" inputMode="numeric" value={f.credits || ''} onChange={champ('credits')} aide="Ils remplacent le coefficient" />
        </>
      )}
      {!!origine.id && <button type="button" className={`${CONTOUR} w-full`} onClick={supprimer}>🗑️ Supprimer la matière et ses séances</button>}
    </Fenetre>
  )
}
