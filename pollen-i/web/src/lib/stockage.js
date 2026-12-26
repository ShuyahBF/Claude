// ===== Données de l'apprenant : gardées sur l'appareil (aucun serveur dans ce lot) =====
import { useSyncExternalStore } from 'react'

const CLE = 'pollen_i'
const VIDE = { profil: null, matieres: [], creneaux: [], seances: [] }
const abonnes = new Set()

function lire() {
  try { return { ...VIDE, ...JSON.parse(localStorage.getItem(CLE) || '{}') } } catch { return VIDE }
}
let etat = lire()

/** Enregistre une modification (ex. modifier({ matieres })) et redessine les écrans. */
export function modifier(partiel) {
  etat = { ...etat, ...partiel }
  localStorage.setItem(CLE, JSON.stringify(etat))
  abonnes.forEach((f) => f())
}

export function relire() { etat = lire(); abonnes.forEach((f) => f()) }
export function toutEffacer() { localStorage.removeItem(CLE); relire() }
export const donnees = () => etat
export const useDonnees = () => useSyncExternalStore((f) => { abonnes.add(f); return () => abonnes.delete(f) }, donnees)

/** Numéro d'une nouvelle fiche. */
export const nouvelId = (liste) => liste.reduce((max, x) => Math.max(max, x.id), 0) + 1
