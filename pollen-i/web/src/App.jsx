// ===== Aiguillage : inscription, verrou, puis les quatre onglets =====
import { useEffect, useState } from 'react'
import { useDonnees } from './lib/stockage'
import { surAndroid } from './lib/natif'
import { PLEIN, Toasts } from './composants'
import { Inscription, Verrou } from './pages/Acces'
import Planning from './pages/Planning'
import Matieres from './pages/Matieres'
import Horaires from './pages/Horaires'
import Profil from './pages/Profil'

const ONGLETS = [['Planning', '🗓️', Planning], ['Matières', '📚', Matieres], ['Mes Horaires', '🕒', Horaires], ['Profil', '👤', Profil]]

/** Web : prévient quand une version plus récente est en ligne (toutes les 5 minutes et au retour sur l'onglet). */
function NouvelleVersion() {
  const [dispo, setDispo] = useState(false)
  useEffect(() => {
    if (surAndroid()) return undefined
    const voir = () => fetch('version.json', { cache: 'no-store' }).then((r) => r.json()).then((v) => setDispo(v.version !== __VERSION__)).catch(() => {})
    const minuteur = setInterval(voir, 5 * 60000)
    document.addEventListener('visibilitychange', voir)
    return () => { clearInterval(minuteur); document.removeEventListener('visibilitychange', voir) }
  }, [])
  return dispo && (
    <div className="flex items-center gap-2 bg-miel p-2 text-sm">
      <span className="flex-1">Une nouvelle version est disponible.</span>
      <button className={PLEIN} onClick={() => location.reload()}>Actualiser maintenant</button>
      <button className="min-h-11 underline" onClick={() => setDispo(false)}>Plus tard</button>
    </div>
  )
}

export default function App() {
  const { profil } = useDonnees()
  const [ouvert, setOuvert] = useState(false)
  const [onglet, setOnglet] = useState(0)

  // Verrouillage après 5 minutes passées en arrière-plan
  useEffect(() => {
    let quittee = 0
    const voir = () => {
      if (document.hidden) quittee = Date.now()
      else if (quittee && Date.now() - quittee > 5 * 60000) setOuvert(false)
    }
    document.addEventListener('visibilitychange', voir)
    return () => document.removeEventListener('visibilitychange', voir)
  }, [])

  const Page = ONGLETS[onglet][2]
  return (
    <>
      <NouvelleVersion />
      {!profil ? <Inscription ouvrir={() => setOuvert(true)} />
        : !ouvert ? <Verrou profil={profil} ouvrir={() => setOuvert(true)} />
          : (
            <>
              <main className="mx-auto max-w-3xl p-3 pb-24"><Page /></main>
              <nav role="tablist" className="fixed inset-x-0 bottom-0 flex justify-center gap-1 border-t bg-white p-1">
                {ONGLETS.map(([nom, picto], i) => (
                  <button key={nom} role="tab" aria-selected={onglet === i} className="onglet max-w-40 flex-1 whitespace-nowrap" onClick={() => setOnglet(i)}>
                    <span className="block">{picto}</span><span>{nom}</span>
                  </button>
                ))}
              </nav>
            </>
          )}
      <Toasts />
    </>
  )
}
