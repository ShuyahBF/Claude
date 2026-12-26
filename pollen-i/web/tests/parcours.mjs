// Parcours complet dans un vrai navigateur (après « npm run build ») : détecte un écran qui plante.
// Captures dans le dossier donné en argument.
import assert from 'node:assert/strict'
import { createRequire } from 'node:module'
import { preview } from 'vite'

const { chromium } = createRequire(import.meta.url)('playwright')
const dossier = process.argv[2] || 'captures'
const serveur = await preview({ preview: { port: 4199 } })
const navigateur = await chromium.launch()
const page = await navigateur.newPage({ viewport: { width: 390, height: 844 }, deviceScaleFactor: 2 })
const erreurs = []
page.on('pageerror', (e) => erreurs.push(e.message))

await page.goto('http://localhost:4199/')
await page.getByPlaceholder('BADINI Awa').fill('BADINI Awa')
await page.getByPlaceholder(/Terminale/).fill('Terminale D')
await page.locator('input[type=password]').nth(0).fill('1234')
await page.locator('input[type=password]').nth(1).fill('1234')
await page.getByText(/parent \/ tuteur/).click()
await page.getByRole('button', { name: 'Créer mon compte' }).click()

await page.getByRole('tab', { name: /Mes Horaires/ }).click()
await page.getByRole('button', { name: /Partir de 7h-10h/ }).click()
await page.getByRole('tab', { name: /Matières/ }).click()
for (const [nom, coef] of [['Mathématiques', '3'], ['Français', '2'], ['Physique-Chimie', '2'], ['Philosophie', '1'], ['SVT', '1'], ['Histoire-Géographie', '1']]) {
  await page.getByRole('button', { name: /Nouvelle/ }).click()
  await page.getByLabel(/Nom de la matière/).fill(nom)
  await page.getByLabel(/Coefficient/).fill(coef)
  await page.getByRole('button', { name: 'Enregistrer' }).click()
}
await page.getByRole('tab', { name: /Planning/ }).click()
await page.getByRole('button', { name: /Générer/ }).click()
await page.getByRole('tab', { name: 'Semaine' }).click()
await page.getByRole('columnheader', { name: 'Horaire' }).waitFor()
await page.screenshot({ path: `${dossier}/planning-semaine.png` })
await page.getByRole('tab', { name: 'Jour' }).click()
await page.getByLabel('Jour').selectOption('1')
await page.waitForTimeout(5000)
await page.screenshot({ path: `${dossier}/planning-jour.png` })
await page.getByRole('tab', { name: /Profil/ }).click()
await page.getByRole('heading', { name: 'Mon Profil' }).waitFor()
// Après rechargement, le mot de passe est redemandé
await page.reload()
await page.locator('input[type=password]').fill('1234')
await page.getByRole('button', { name: 'Ouvrir', exact: true }).click()
await page.getByRole('heading', { name: 'Mon Planning' }).waitFor()

assert.deepEqual(erreurs, [])
await navigateur.close()
serveur.httpServer.close()
console.log('parcours : aucun écran en erreur')
