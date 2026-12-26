// Contrôle des calculs du planning : node tests/planning.test.mjs
import assert from 'node:assert/strict'
import { decouper, generer, poids, repartir, semaineDe } from '../src/lib/planning.js'

const semaine = [1, 2, 3, 4, 5, 6].flatMap((jour) => [{ jour, debut: 420, fin: 600 }, { jour, debut: 900, fin: 1020 }])
const m = (id, coefficient = 1) => ({ id, coefficient, difficulte: 'Moyenne' })
const total = (r) => [...r.minutes.values()].reduce((a, b) => a + b, 0)

// Tout le temps libre est réparti, à parts égales quand les coefficients sont égaux
let r = generer([1, 2, 3, 4, 5, 6].map((i) => m(i)), semaine)
assert.equal(total(r), 30 * 60)
assert.deepEqual([...r.minutes.values()], Array(6).fill(300))
// Le coefficient donne plus de temps
r = generer([m(1, 4), m(2, 1)], semaine)
assert.equal(r.minutes.get(1), 24 * 60)
assert.equal(r.minutes.get(2), 6 * 60)
// Une séance ne dépasse pas la durée maximale choisie
assert.ok(generer([m(1), m(2), m(3)], semaine).seances.every((s) => s.fin - s.debut <= 120))
// Les activités sont retirées et signalées
r = generer([m(1)], [...semaine, { jour: 3, debut: 960, fin: 1080, bloque: true, libelle: 'Sport' }])
assert.equal(total(r), 29 * 60)
assert.deepEqual(r.conflits, [{ jour: 3, debut: 960, fin: 1020, activite: 'Sport' }])
// Au moins un bloc par matière, et la somme est exacte
const n = repartir(10, new Map([[1, 20], [2, 1], [3, 1]]))
assert.equal([...n.values()].reduce((a, b) => a + b, 0), 10)
assert.ok([...n.values()].every((v) => v >= 1))
// Sans matière ou sans horaire : rien
assert.equal(generer([], semaine).seances.length, 0)
assert.equal(generer([m(1)], []).seances.length, 0)
// Une séance manquée pèse davantage la semaine suivante seulement
const manquee = { ...m(1), manqueeSemaine: '2026-12-14' }
assert.equal(poids(manquee, '2026-12-14'), poids(m(1)) * 1.25)
assert.equal(poids(manquee, '2026-12-21'), poids(m(1)))
// Deux horaires qui se recouvrent ne comptent qu'une fois ; la semaine commence le lundi
assert.equal(decouper([{ jour: 1, debut: 420, fin: 600 }, { jour: 1, debut: 540, fin: 660 }]).blocs.length, 4)
assert.equal(semaineDe(new Date(2026, 11, 26)), '2026-12-21')
console.log('planning : tous les contrôles passent')
