/** @type {import('tailwindcss').Config} */
// CHARTE GRAPHIQUE DE VIGIE (propre à cette plateforme ; ne pas reprendre celle d'auRor ni de GeMAO) :
//   - sarcelle #0e7c86 : boutons, liens, cadres des VISAGES ;
//   - nuit pétrole #0b1f24 : bandeaux, menu, fond de la vidéo ;
//   - ambre #f2b705 : accent rare — cadres des PLAQUES, colonne triée ;
//   - fond clair légèrement bleu-vert, texte encre sombre.
export default {
  content: ['./index.html', './src/**/*.{js,jsx}'],
  theme: {
    extend: {
      colors: {
        primary: '#0e7c86',
        'primary-dark': '#0a5f67',
        'primary-clair': '#d8eef0',
        nuit: { 950: '#071519', 900: '#0b1f24', 800: '#12323a', 700: '#1a4650' },
        ambre: '#f2b705',
        'ambre-clair': '#fdf3cf',
        encre: '#10262b',
        fond: '#f2f7f7',
      },
      fontFamily: {
        sans: ['Inter', 'Segoe UI', '-apple-system', 'BlinkMacSystemFont', 'Roboto', 'sans-serif'],
        mono: ['ui-monospace', 'SFMono-Regular', 'Consolas', 'monospace'],
      },
      keyframes: {
        'slide-up': { '0%': { transform: 'translateY(12px)', opacity: '0' }, '100%': { transform: 'translateY(0)', opacity: '1' } },
      },
      animation: { 'slide-up': 'slide-up 0.25s ease-out' },
    },
  },
  plugins: [],
}
