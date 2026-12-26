// Hors connexion (version web) : on essaie le réseau, sinon on rend la dernière copie gardée.
const CACHE = 'pollen-i'
self.addEventListener('fetch', (e) => {
  const url = new URL(e.request.url)
  if (e.request.method !== 'GET' || url.origin !== location.origin || url.pathname.endsWith('version.json')) return
  e.respondWith(
    fetch(e.request)
      .then((reponse) => {
        const copie = reponse.clone()
        if (reponse.ok) caches.open(CACHE).then((c) => c.put(e.request, copie))
        return reponse
      })
      .catch(() => caches.match(e.request).then((r) => r || caches.match('./'))),
  )
})
