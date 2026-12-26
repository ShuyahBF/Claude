// Compilation du site Pollen-i. Deux sorties : dist/ (web) et dist-android/ (embarqué dans l'application).
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'
import { readFileSync } from 'node:fs'

const { version } = JSON.parse(readFileSync(new URL('./package.json', import.meta.url)))

export default defineConfig(({ mode }) => ({
  plugins: [react(), {
    // version.json : permet au site ouvert de savoir qu'une version plus récente est en ligne
    name: 'version',
    generateBundle() { this.emitFile({ type: 'asset', fileName: 'version.json', source: JSON.stringify({ version }) }) },
  }],
  // Dans l'application Android, les adresses sont relatives (fichiers embarqués)
  base: mode === 'android' ? './' : '/',
  define: { __VERSION__: JSON.stringify(version) },
  build: { outDir: mode === 'android' ? 'dist-android' : 'dist' },
}))
