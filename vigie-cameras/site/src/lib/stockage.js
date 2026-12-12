// =============================================================================
// Vigie — mode autonome : petites fonctions PURES de l'écran « Stockage » (testées dans tests/autonome.test.mjs)
// =============================================================================

/** Taille en octets → texte lisible : « 512 o », « 3,4 Mo », « 12,5 Go » (virgule française). */
export function octetsLisibles(octets) {
  const n = Number(octets) || 0;
  const unites = ["o", "Ko", "Mo", "Go", "To"];
  let rang = 0;
  let valeur = n;
  while (valeur >= 1024 && rang < unites.length - 1) { valeur /= 1024; rang += 1; }
  const texte = rang === 0 || valeur >= 100 ? String(Math.round(valeur)) : valeur.toFixed(1).replace(".", ",").replace(/,0$/, "");
  return `${texte} ${unites[rang]}`;
}

/** Espace réservé gardé en Mo → ce qu'on affiche dans le formulaire : { valeur, unite } (« Go » dès 1 Go rond au dixième). */
export function quotaPourSaisie(quotaMo) {
  const mo = Number(quotaMo) || 0;
  if (mo >= 1024 && Math.abs(mo / 1024 - Math.round((mo / 1024) * 10) / 10) < 0.001) return { valeur: String(Math.round((mo / 1024) * 10) / 10), unite: "Go" };
  return { valeur: String(mo), unite: "Mo" };
}

/** Saisie du formulaire → Mo (NaN si la saisie n'est pas un nombre). La virgule française est acceptée. */
export function quotaEnMo(valeur, unite) {
  const n = Number(String(valeur).replace(",", ".").trim());
  if (!Number.isFinite(n) || String(valeur).trim() === "") return NaN;
  return Math.round(unite === "Go" ? n * 1024 : n);
}

/** Phrase et couleurs du niveau de remplissage rendu par le téléphone (« ok », « alerte », « plein »). */
export function niveauLisible(etat) {
  const reste = `${octetsLisibles(etat.restant)} libres (${etat.restant_pct} %)`;
  if (etat.niveau === "plein") {
    return { titre: "Espace plein", barre: "bg-red-600", cadre: "border-red-300 bg-red-50 text-red-900",
      detail: etat.si_plein === "arreter" ? "L'enregistrement est arrêté : libérez de l'espace ou augmentez l'espace réservé." : "Les images les plus anciennes sont effacées pour faire de la place." };
  }
  if (etat.niveau === "alerte") {
    return { titre: `Espace presque plein : ${reste}`, barre: "bg-ambre", cadre: "border-ambre bg-ambre-clair text-amber-900",
      detail: `Le seuil d'alerte (${etat.seuil_pct} % restants) est atteint.` };
  }
  return { titre: reste, barre: "bg-primary", cadre: "border-slate-200 bg-slate-50 text-slate-700", detail: "" };
}
