// Images de démonstration du mode découverte (SVG intégrés, aucun fichier ni réseau).
/** Image de démonstration (SVG intégré) : une « scène » sombre avec un visage et une plaque encadrés comme dans le direct réel. */
export function imageDemo(type = "scene") {
  const visage = type !== "plaque";
  const plaque = type !== "visage";
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 640 360"><rect width="640" height="360" fill="#0b1f24"/>`
    + `<rect y="250" width="640" height="110" fill="#12323a"/>`
    + (visage ? `<circle cx="210" cy="150" r="38" fill="#2d5560"/><rect x="164" y="104" width="92" height="92" fill="none" stroke="#0e7c86" stroke-width="4"/>` : "")
    + (plaque ? `<rect x="360" y="230" width="150" height="46" rx="4" fill="#d8dde0"/><text x="435" y="262" font-family="monospace" font-size="26" text-anchor="middle" fill="#0b1f24">AB-123-CD</text><rect x="352" y="222" width="166" height="62" fill="none" stroke="#f2b705" stroke-width="4"/>` : "")
    + `<text x="320" y="338" font-family="sans-serif" font-size="16" text-anchor="middle" fill="#8fb3ba">Image de démonstration</text></svg>`;
  return `data:image/svg+xml;charset=utf-8,${encodeURIComponent(svg)}`;
}
