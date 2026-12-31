// Pictogrammes de Vigie (tracés vectoriels, même trait partout). Utilisation : <Picto nom="camera" className="h-5 w-5" />
// Un pictogramme décoratif est masqué aux lecteurs d'écran : le libellé du bouton porte le sens.
const TRACES = {
  camera: <><path d="M3 8a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z" /><path d="m16 10 5-3v10l-5-3" /></>,
  stockage: <><path d="M7 3h8l4 4v12a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z" /><path d="M9 3v4M12 3v4M15 4v3" /></>,
  plus: <><path d="M12 5v14" /><path d="M5 12h14" /></>,
  crayon: <><path d="M12 20h9" /><path d="M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4z" /></>,
  corbeille: <><path d="M3 6h18" /><path d="M8 6V4h8v2" /><path d="M6 6l1 14h10l1-14" /><path d="M10 11v6M14 11v6" /></>,
  actualiser: <><path d="M21 12a9 9 0 1 1-3-6.7" /><path d="M21 4v5h-5" /></>,
  radar: <><circle cx="12" cy="12" r="9" /><circle cx="12" cy="12" r="4" /><path d="M12 12 19 5" /></>,
  visage: <><circle cx="12" cy="12" r="9" /><path d="M9 10h.01M15 10h.01" /><path d="M8.5 15a5 5 0 0 0 7 0" /></>,
  plaque: <><rect x="2" y="7" width="20" height="10" rx="2" /><path d="M6 12h2M11 12h2M16 12h2" /></>,
  reglages: <><circle cx="12" cy="12" r="3" /><path d="M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-2.9 1.2V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-2.9-1.2l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0-1.2-2.9H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.2-2.9l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 2.9-1.2V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 2.9 1.2l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0 1.2 2.9h.1a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z" /></>,
  sortie: <><path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4" /><path d="m16 17 5-5-5-5" /><path d="M21 12H9" /></>,
  direct: <><circle cx="12" cy="12" r="9" /><path d="m10 8 6 4-6 4z" /></>,
  eclair: <path d="M13 2 4 14h7l-1 8 9-12h-7z" />,
  fermer: <><path d="M6 6l12 12" /><path d="M18 6 6 18" /></>,
  lien: <><path d="M10 13a5 5 0 0 0 7 0l3-3a5 5 0 0 0-7-7l-1 1" /><path d="M14 11a5 5 0 0 0-7 0l-3 3a5 5 0 0 0 7 7l1-1" /></>,
  journal: <><path d="M4 6h16M4 12h16M4 18h10" /></>,
  texte: <><path d="M4 7V5h16v2" /><path d="M12 5v14" /><path d="M9 19h6" /></>,
  lieu: <><path d="M12 21s7-6.2 7-11a7 7 0 1 0-14 0c0 4.8 7 11 7 11z" /><circle cx="12" cy="10" r="2.5" /></>,
  utilisateur: <><circle cx="12" cy="8" r="4" /><path d="M4 21a8 8 0 0 1 16 0" /></>,
  cadenas: <><rect x="4" y="11" width="16" height="10" rx="2" /><path d="M8 11V7a4 4 0 0 1 8 0v4" /></>,
  horloge: <><circle cx="12" cy="12" r="9" /><path d="M12 7v5l3 2" /></>,
  retour: <><path d="M15 6l-6 6 6 6" /></>,
  valider: <path d="m5 12 5 5 9-11" />,
  alerte: <><path d="M12 3 2 20h20z" /><path d="M12 10v4M12 17h.01" /></>,
  fleche: <><path d="M12 19V5" /><path d="m6 11 6-6 6 6" /></>,
  arret: <rect x="7" y="7" width="10" height="10" rx="1.5" />,
  zoomPlus: <><circle cx="11" cy="11" r="7" /><path d="m21 21-4.3-4.3" /><path d="M11 8v6M8 11h6" /></>,
  zoomMoins: <><circle cx="11" cy="11" r="7" /><path d="m21 21-4.3-4.3" /><path d="M8 11h6" /></>,
  pilotage: <><circle cx="12" cy="12" r="2" /><path d="M12 2v5M12 17v5M2 12h5M17 12h5" /><path d="m9.5 4.5 2.5-2.5 2.5 2.5M9.5 19.5 12 22l2.5-2.5M4.5 9.5 2 12l2.5 2.5M19.5 9.5 22 12l-2.5 2.5" /></>,
  nuage: <path d="M7 18a4.5 4.5 0 0 1-.6-8.96A6 6 0 0 1 18 10.5a3.75 3.75 0 0 1 .5 7.5z" />,
  menu: <><path d="M4 6h16M4 12h16M4 18h16" /></>,
};

export default function Picto({ nom, className = "h-5 w-5" }) {
  return (
    <svg viewBox="0 0 24 24" className={`shrink-0 ${className}`} fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      {TRACES[nom] || null}
    </svg>
  );
}
