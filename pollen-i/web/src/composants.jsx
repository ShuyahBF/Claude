// ===== Éléments réutilisés par tous les écrans =====
import { useEffect, useState } from 'react'

export const BOUTON = 'min-h-11 rounded-xl px-4 font-semibold disabled:opacity-40'
export const PLEIN = `${BOUTON} bg-marine text-white`
export const CONTOUR = `${BOUTON} border border-marine bg-white text-marine`
const SAISIE = 'min-h-11 w-full rounded-xl border border-slate-300 bg-white px-3 focus:border-miel focus:outline-none focus:ring-2 focus:ring-miel/40'

/** Petit message temporaire en bas de l'écran : toast('Planning prêt'). */
export const toast = (texte) => window.dispatchEvent(new CustomEvent('toast', { detail: texte }))
export function Toasts() {
  const [texte, setTexte] = useState('')
  useEffect(() => {
    let minuteur
    const recevoir = (e) => { setTexte(e.detail); clearTimeout(minuteur); minuteur = setTimeout(() => setTexte(''), 4500) }
    window.addEventListener('toast', recevoir)
    return () => window.removeEventListener('toast', recevoir)
  }, [])
  return texte ? <div role="status" className="fixed inset-x-4 bottom-20 z-50 mx-auto max-w-md rounded-xl bg-marine p-3 text-center text-sm text-white shadow-lg">{texte}</div> : null
}

/** Champ avec libellé au-dessus et pictogramme. */
export function Champ({ libelle, picto, aide, ...props }) {
  return (
    <label className="block text-sm font-medium">
      {picto} {libelle}
      <input className={SAISIE} {...props} />
      {aide && <span className="text-xs font-normal text-slate-500">{aide}</span>}
    </label>
  )
}

/** Saisie secrète avec pictogramme œil : masquée par défaut. */
export function ChampMotDePasse({ libelle, valeur, surSaisie }) {
  const [visible, setVisible] = useState(false)
  const action = visible ? 'Masquer la saisie' : 'Afficher la saisie'
  return (
    <div className="text-sm font-medium">
      <label>🔒 {libelle}
        <span className="relative block">
          <input className={`${SAISIE} pr-12`} type={visible ? 'text' : 'password'} value={valeur} onChange={(e) => surSaisie(e.target.value)} />
          <button type="button" aria-label={action} title={action} onClick={() => setVisible(!visible)} className="absolute right-0 top-0 h-11 w-11">{visible ? '🙈' : '👁️'}</button>
        </span>
      </label>
    </div>
  )
}

/** Liste déroulante pour une liste finie : choix = [[valeur, texte], …] ou [valeur, …]. */
export function Liste({ libelle, valeur, choix, surChoix }) {
  const paires = choix.map((c) => (Array.isArray(c) ? c : [c, c]))
  return (
    <label className="block text-sm font-medium">
      {libelle}
      <select className={SAISIE} value={valeur} onChange={(e) => surChoix(paires.find(([v]) => String(v) === e.target.value)[0])}>
        {paires.map(([v, t]) => <option key={v} value={v}>{t}</option>)}
      </select>
    </label>
  )
}

export function Coche({ texte, valeur, surChoix }) {
  return (
    <label className="flex min-h-11 items-center gap-3 text-sm">
      <input type="checkbox" className="h-5 w-5 accent-marine" checked={valeur} onChange={(e) => surChoix(e.target.checked)} /> {texte}
    </label>
  )
}

/** Fenêtre de création ou de modification : bandeau, champs, pied avec les boutons. */
export function Fenetre({ titre, picto, fermer, valider, modifie, children }) {
  return (
    <div className="fixed inset-0 z-40 flex items-end justify-center bg-black/50 sm:items-center" role="dialog" aria-label={titre}>
      <form className="max-h-[90dvh] w-full max-w-md overflow-y-auto rounded-t-2xl bg-white sm:rounded-2xl"
        onSubmit={(e) => { e.preventDefault(); valider?.() }}>
        <h2 className="flex items-center gap-3 bg-marine p-4 text-lg font-bold text-white">
          <span className="rounded-lg bg-miel px-2 py-1">{picto}</span>{titre}
        </h2>
        <div className="space-y-3 p-4">{children}</div>
        <div className="flex items-center justify-end gap-2 p-4 pt-0">
          {modifie && <span className="mr-auto text-xs text-amber-700">Modifié, non enregistré</span>}
          <button type="button" className={CONTOUR} onClick={fermer}>Fermer</button>
          {valider && <button type="submit" className={PLEIN}>Enregistrer</button>}
        </div>
      </form>
    </div>
  )
}
