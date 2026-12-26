// ===== Liaison avec l'application Android (absente sur le web : ces fonctions ne font alors rien) =====
import { heure } from './planning'

const pont = () => window.PolleniAndroid
export const surAndroid = () => !!pont()
export const biometriePossible = () => !!pont()?.biometriePossible()

/** Demande l'empreinte ou le visage : Android répond seulement « reconnu » ou non. */
export function demanderBiometrie(reussi) {
  window.__polleniBiometrie = reussi
  pont()?.demanderBiometrie()
}

/** Transmet à Android la liste des rappels de la semaine (liste vide = plus de rappel). */
export function programmerRappels({ profil, seances, matieres }) {
  const noms = new Map(matieres.map((m) => [m.id, m.nom]))
  const liste = !profil?.rappels ? [] : seances.map((s) => ({
    jour: s.jour, debut: s.debut, texte: `${noms.get(s.matiereId) || 'Étude'} à ${heure(s.debut)} (jusqu'à ${heure(s.fin)})`,
  }))
  pont()?.programmerRappels(JSON.stringify(liste))
}
