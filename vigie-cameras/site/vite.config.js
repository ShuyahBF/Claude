// ============================================================================
// Configuration de Vite (outil de compilation du site Vigie)
// ============================================================================
// « npm run build » fabrique le dossier dist/, que la passerelle sert elle-même
// (un seul programme à lancer sur le PC des caméras).
// « npm run dev » : pendant le développement, les appels /api sont renvoyés à la
// passerelle lancée sur le même PC (port 8000).
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'
import path from 'node:path'

// Deux sites LOCAUX, sans passerelle, servis depuis le dossier assets d'une application (adresses relatives, base « ./ ») :
//   - mode « autonome » (npm run construire-android) : le site embarqué dans l'application Android ; le téléphone fait tout
//     lui-même (vraies caméras, vraies images), dossier dist-autonome/ ;
//   - mode « demo » (npm run construire-demo) : site de découverte aux données fictives, dossier dist-demo/.
const LOCAUX = { demo: 'dist-demo', autonome: 'dist-autonome' }
export default defineConfig(({ mode }) => ({
  plugins: [react(), {
    // Sites locaux : politique de sécurité qui interdit toute connexion réseau sortante du site embarqué
    // (en plus du blocage fait par l'application Android : double protection)
    name: 'csp-decouverte',
    transformIndexHtml: (html) => (LOCAUX[mode]
      ? html.replace('<head>', `<head>\n    <meta http-equiv="Content-Security-Policy" content="default-src 'self' data:; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; connect-src 'self'" />`)
      : html),
  }],
  base: LOCAUX[mode] ? './' : '/',
  build: { outDir: LOCAUX[mode] || 'dist' },
  resolve: {
    // Alias "@" = dossier src (imports plus lisibles : "@/lib/api")
    alias: { '@': path.resolve(import.meta.dirname, './src') },
  },
  server: {
    host: true,
    port: 5173,
    proxy: { '/api': 'http://127.0.0.1:8000' },
  },
}))
