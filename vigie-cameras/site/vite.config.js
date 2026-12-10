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

export default defineConfig({
  plugins: [react()],
  resolve: {
    // Alias "@" = dossier src (imports plus lisibles : "@/lib/api")
    alias: { '@': path.resolve(import.meta.dirname, './src') },
  },
  server: {
    host: true,
    port: 5173,
    proxy: { '/api': 'http://127.0.0.1:8000' },
  },
})
