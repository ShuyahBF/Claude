// Point de départ du site.
import { createRoot } from 'react-dom/client'
import App from './App'
import './index.css'
import { surAndroid } from './lib/natif'

createRoot(document.getElementById('racine')).render(<App />)
// Hors connexion (web seulement : dans l'application, les fichiers sont déjà sur le téléphone)
if ('serviceWorker' in navigator && import.meta.env.PROD && !surAndroid()) navigator.serviceWorker.register('sw.js')
