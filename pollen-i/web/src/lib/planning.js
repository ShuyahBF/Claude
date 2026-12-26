// ===== Calcul du planning de la semaine : calculs PURS (ni écran, ni stockage), donc faciles à tester =====

export const JOURS = ['Lundi', 'Mardi', 'Mercredi', 'Jeudi', 'Vendredi', 'Samedi', 'Dimanche']
export const NIVEAUX = ['Simple', 'Moyen', 'Avancé']
export const PERIODES = ['Matin', 'Après-Midi', 'Soir']
export const DIFFICULTES = { Facile: 1, Moyenne: 1.25, Difficile: 1.5 }

/** 450 → « 7h30 », 420 → « 7h ». */
export const heure = (m) => `${Math.floor(m / 60)}h${m % 60 ? String(m % 60).padStart(2, '0') : ''}`

export const periodeDe = (debut) => (debut < 720 ? 'Matin' : debut < 1080 ? 'Après-Midi' : 'Soir')

/** Date (AAAA-MM-JJ) du lundi de la semaine : elle identifie la semaine. */
export function semaineDe(date = new Date()) {
  const d = new Date(date.getFullYear(), date.getMonth(), date.getDate())
  d.setDate(d.getDate() - ((d.getDay() + 6) % 7))
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

/** Retire les activités bloquées des créneaux libres, puis découpe le reste en blocs d'une heure (30 min au moins). */
export function decouper(creneaux) {
  const bloques = creneaux.filter((c) => c.bloque)
  const conflits = []
  const libres = []
  for (const c of creneaux.filter((x) => !x.bloque)) {
    let morceaux = [[c.debut, c.fin]]
    for (const b of bloques.filter((x) => x.jour === c.jour)) {
      const debut = Math.max(b.debut, c.debut)
      const fin = Math.min(b.fin, c.fin)
      if (debut >= fin) continue // aucun chevauchement
      conflits.push({ jour: c.jour, debut, fin, activite: b.libelle || 'Activité' })
      morceaux = morceaux.flatMap(([d, f]) => [[d, Math.min(f, b.debut)], [Math.max(d, b.fin), f]]).filter(([d, f]) => d < f)
    }
    morceaux.forEach(([debut, fin]) => libres.push({ jour: c.jour, debut, fin }))
  }
  // Deux créneaux libres qui se recouvrent ne sont comptés qu'une fois
  const fusion = []
  for (const l of libres.sort((a, b) => a.jour - b.jour || a.debut - b.debut)) {
    const p = fusion.at(-1)
    if (p && p.jour === l.jour && l.debut <= p.fin) p.fin = Math.max(p.fin, l.fin)
    else fusion.push({ ...l })
  }
  const blocs = []
  for (const z of fusion) {
    for (let d = z.debut; d < z.fin; d += 60) {
      const fin = Math.min(d + 60, z.fin)
      if (fin - d >= 30) blocs.push({ jour: z.jour, debut: d, fin })
    }
  }
  return { blocs, conflits }
}

/** Poids : crédits (LMD) sinon coefficient, × difficulté, × 1,25 si une séance a été manquée la semaine passée. */
export function poids(m, semainePassee = '') {
  const base = m.credits > 0 ? m.credits : m.coefficient || 1
  const rattrapage = semainePassee && m.manqueeSemaine === semainePassee ? 1.25 : 1
  return Math.max(base, 0.5) * (DIFFICULTES[m.difficulte] || 1.25) * rattrapage
}

/** Partage un nombre de blocs selon les poids (Map id → poids) : au moins 1 chacun, puis « plus fort reste ». */
export function repartir(total, lesPoids) {
  const entrees = [...lesPoids]
  if (!entrees.length || total <= 0) return new Map()
  // Pas assez de blocs pour tout le monde : les matières les plus lourdes d'abord
  if (total <= entrees.length) return new Map(entrees.sort((a, b) => b[1] - a[1]).slice(0, total).map(([id]) => [id, 1]))
  const somme = entrees.reduce((s, [, p]) => s + p, 0)
  const parts = new Map(entrees.map(([id, p]) => [id, (total * p) / somme]))
  const n = new Map([...parts].map(([id, v]) => [id, Math.max(1, Math.floor(v))]))
  const nombre = () => [...n.values()].reduce((a, b) => a + b, 0)
  const ecart = (id) => parts.get(id) - n.get(id)
  while (nombre() < total) {
    const id = [...n.keys()].reduce((a, b) => (ecart(b) > ecart(a) ? b : a))
    n.set(id, n.get(id) + 1)
  }
  while (nombre() > total) {
    const id = [...n.keys()].filter((k) => n.get(k) > 1).reduce((a, b) => (ecart(b) < ecart(a) ? b : a))
    n.set(id, n.get(id) - 1)
  }
  return n
}

/**
 * Fabrique le planning : on prolonge la matière en cours (jusqu'à la durée maximale), sinon on prend une matière pas
 * encore vue ce jour-là, les difficiles aux meilleures heures, puis celle à qui il reste la plus grande part.
 */
export function generer(matieres, creneaux, meilleure = 'Matin', dureeMax = 2, semainePassee = '') {
  const { blocs, conflits } = decouper(creneaux)
  const quota = repartir(blocs.length, new Map(matieres.map((m) => [m.id, poids(m, semainePassee)])))
  const reste = new Map(quota)
  const difficulte = new Map(matieres.map((m) => [m.id, DIFFICULTES[m.difficulte] || 1.25]))
  const seances = []
  let longueur = 0 // blocs consécutifs de la séance en cours
  for (const b of quota.size ? blocs : []) {
    const p = seances.at(-1)
    const suite = p && p.jour === b.jour && p.fin === b.debut
    let id = suite && longueur < dureeMax && reste.get(p.matiereId) > 0 ? p.matiereId : null
    if (id === null) {
      const vues = new Set(seances.filter((s) => s.jour === b.jour).map((s) => s.matiereId))
      const signe = periodeDe(b.debut) === meilleure ? 1 : -1
      const rang = (k) => [vues.has(k) ? 0 : 1, signe * difficulte.get(k), reste.get(k) / quota.get(k), reste.get(k)]
      const candidats = [...reste.keys()].filter((k) => reste.get(k) > 0)
      if (!candidats.length) continue
      id = candidats.reduce((a, c) => {
        const x = rang(a)
        const y = rang(c)
        const i = x.findIndex((v, n) => v !== y[n])
        return i >= 0 && y[i] > x[i] ? c : a
      })
    }
    reste.set(id, reste.get(id) - 1)
    if (suite && p.matiereId === id && longueur < dureeMax) {
      p.fin = b.fin
      longueur++
    } else {
      seances.push({ id: seances.length + 1, ...b, matiereId: id, statut: '', statutSemaine: '' })
      longueur = 1
    }
  }
  const minutes = new Map()
  seances.forEach((s) => minutes.set(s.matiereId, (minutes.get(s.matiereId) || 0) + s.fin - s.debut))
  return { seances, conflits, minutes }
}

/** Texte sans accents ni majuscules, pour trier et comparer. */
export const simplifier = (t) => t.normalize('NFD').replace(/\p{Mn}/gu, '').toLowerCase()
