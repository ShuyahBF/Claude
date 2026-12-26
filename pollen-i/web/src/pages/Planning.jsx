// ===== Le planning : vue d'un jour (par période) ou de toute la semaine (tableau) =====
import { useState } from 'react'
import { CONTOUR, Fenetre, Liste, PLEIN, toast } from '../composants'
import { donnees, modifier, relire, useDonnees } from '../lib/stockage'
import { programmerRappels } from '../lib/natif'
import { decouper, generer, heure, JOURS, PERIODES, periodeDe, semaineDe } from '../lib/planning'
import { couleur } from './Matieres'

export default function Planning() {
  const { profil, seances, matieres, creneaux } = useDonnees()
  const [semaine, setSemaine] = useState(false)
  const [jour, setJour] = useState(((new Date().getDay() + 6) % 7) + 1)
  const [choisie, setChoisie] = useState(null)
  const [confirmer, setConfirmer] = useState(false)
  const noms = new Map(matieres.map((m) => [m.id, m.nom]))
  const { conflits } = decouper(creneaux)

  function calculer() {
    setConfirmer(false)
    toast('Calcul du planning en cours…')
    const passee = semaineDe(new Date(Date.now() - 7 * 864e5))
    const r = generer(matieres, creneaux, profil.meilleure, profil.dureeMax, passee)
    if (!r.seances.length) return toast('Ajoutez au moins une matière et un horaire libre')
    modifier({ seances: r.seances })
    programmerRappels(donnees())
    const total = [...r.minutes.values()].reduce((a, b) => a + b, 0)
    const oubliees = matieres.length - r.minutes.size
    toast(`Planning prêt : ${r.seances.length} séances, ${heure(total)} d'étude${oubliees ? ` (${oubliees} matière(s) sans place : ajoutez des horaires)` : ''}`)
  }

  /** Remplace une séance (matière changée, séance faite ou manquée). */
  function changer(seance) {
    modifier({ seances: seances.map((s) => (s.id === seance.id ? seance : s)) })
    programmerRappels(donnees())
    setChoisie(null)
  }
  function noter(s, statut) {
    changer({ ...s, statut, statutSemaine: semaineDe() })
    if (statut === 'manquee') {
      modifier({ matieres: matieres.map((m) => (m.id === s.matiereId ? { ...m, manqueeSemaine: semaineDe() } : m)) })
      toast('Notée. Cette matière aura un peu plus de temps la semaine prochaine.')
    }
  }
  const etat = (s) => (s.statutSemaine === semaineDe() ? s.statut : '')
  const duJour = seances.filter((s) => s.jour === jour)
  // Lignes du tableau : les tranches horaires, coupées à chaque début ou fin de séance (sans les trous)
  const bornes = [...new Set(seances.flatMap((s) => [s.debut, s.fin]))].sort((a, b) => a - b)
  const tranches = bornes.slice(0, -1).map((d, i) => [d, bornes[i + 1]]).filter(([d, f]) => seances.some((s) => s.debut < f && s.fin > d))

  return (
    <div className="space-y-3">
      <h1 className="text-2xl font-bold">Mon Planning</h1>
      <div className="flex flex-wrap items-center gap-2">
        <button className={PLEIN} onClick={() => (seances.length ? setConfirmer(true) : calculer())}>✨ {seances.length ? 'Régénérer' : 'Générer'}</button>
        <button className={CONTOUR} onClick={() => { toast('Actualisation en cours…'); relire(); setTimeout(() => toast(`Planning relu : ${donnees().seances.length} séances`), 300) }}>🔄 Actualiser</button>
        <div role="tablist" className="ml-auto flex gap-1">
          {[[false, 'Jour'], [true, 'Semaine']].map(([v, t]) => (
            <button key={t} role="tab" aria-selected={semaine === v} className="onglet" onClick={() => setSemaine(v)}><span>{t}</span></button>
          ))}
        </div>
      </div>
      {conflits.map((c, i) => (
        <p key={i} className="text-sm text-amber-800">⚠️ {JOURS[c.jour - 1]} : « {c.activite} » chevauche l'étude de {heure(c.debut)} à {heure(c.fin)} (temps retiré).</p>
      ))}
      {!seances.length ? <p>Ajoutez vos matières et vos horaires, puis touchez « Générer ».</p>
        : semaine ? (
          <div className="overflow-x-auto rounded-xl border bg-white">
            <table className="min-w-full border-collapse text-xs">
              <thead className="bg-amber-100"><tr><th className="border p-2">Horaire</th>{JOURS.map((j) => <th key={j} className="border p-2">{j}</th>)}</tr></thead>
              <tbody>
                {tranches.map(([debut, fin]) => (
                  <tr key={debut}>
                    <th className="h-12 whitespace-nowrap border p-2">{heure(debut)}-{heure(fin)}</th>
                    {JOURS.map((j, i) => {
                      const s = seances.find((x) => x.jour === i + 1 && x.debut < fin && x.fin > debut)
                      if (!s) return <td key={j} className="min-w-24 border" />
                      // Une séance longue s'étend sur plusieurs lignes : elle n'est dessinée qu'à sa première
                      if (s.debut !== debut) return null
                      const lignes = tranches.filter(([d, f]) => d >= s.debut && f <= s.fin).length
                      return (
                        <td key={j} rowSpan={lignes} className="h-px border p-0" style={{ background: couleur(s.matiereId) }}>
                          <button className="h-full min-h-11 w-full min-w-24 p-2" onClick={() => setChoisie(s)}>{noms.get(s.matiereId)}</button>
                        </td>
                      )
                    })}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ) : (
          <>
            <Liste libelle="Jour" valeur={jour} choix={JOURS.map((j, i) => [i + 1, j])} surChoix={setJour} />
            {!duJour.length && <p>Aucune séance ce jour-là : reposez-vous.</p>}
            {PERIODES.map((p) => {
              const liste = duJour.filter((s) => periodeDe(s.debut) === p)
              return !!liste.length && (
                <section key={p} className="space-y-2">
                  <h2 className="font-bold text-feuille">{p}</h2>
                  {liste.map((s) => (
                    <button key={s.id} className="flex w-full items-center gap-3 rounded-xl p-3 text-left" style={{ background: couleur(s.matiereId) }} onClick={() => setChoisie(s)}>
                      <span className="w-24 shrink-0 text-sm font-medium">{heure(s.debut)} – {heure(s.fin)}</span>
                      <span className="flex-1">
                        <b>{noms.get(s.matiereId)}</b>
                        {s.fin - s.debut >= 120 && <span className="block text-xs">20 dernières minutes : revoir une ancienne leçon</span>}
                      </span>
                      <span>{etat(s) === 'faite' ? '✅' : etat(s) === 'manquee' ? '❌' : ''}</span>
                    </button>
                  ))}
                </section>
              )
            })}
          </>
        )}
      {confirmer && (
        <Fenetre titre="Refaire Le Planning ?" picto="✨" fermer={() => setConfirmer(false)}>
          <p>Vos changements manuels et le suivi des séances affichées seront remplacés.</p>
          <button type="button" className={`${PLEIN} w-full`} onClick={calculer}>Refaire</button>
        </Fenetre>
      )}
      {choisie && (
        <Fenetre titre={`${JOURS[choisie.jour - 1]} ${heure(choisie.debut)} – ${heure(choisie.fin)}`} picto="📖" fermer={() => setChoisie(null)}>
          <Liste libelle="Matière" valeur={choisie.matiereId} choix={matieres.map((m) => [m.id, m.nom])} surChoix={(id) => changer({ ...choisie, matiereId: id, statut: '' })} />
          <button type="button" className={`${PLEIN} w-full`} onClick={() => noter(choisie, 'faite')}>✅ Séance faite</button>
          <button type="button" className={`${CONTOUR} w-full`} onClick={() => noter(choisie, 'manquee')}>❌ Séance manquée</button>
        </Fenetre>
      )}
    </div>
  )
}
