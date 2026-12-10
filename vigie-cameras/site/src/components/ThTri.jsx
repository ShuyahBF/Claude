import { triSuivant } from "@/lib/formulaire";

// En-tête de colonne TRIABLE (règle 19) : 1er clic = croissant ▲, 2e = décroissant ▼, 3e = ordre d'origine.
// La colonne triée est mise en évidence (ambre) ; les autres portent un ⇅ discret.
// `tri` = { colonne, sens } ; `onTri` reçoit le tri suivant. Le tri lui-même est fait par la passerelle (tableau paginé).
export default function ThTri({ colonne, tri, onTri, droite = false, children }) {
  const active = tri.colonne === colonne;
  const fleche = active ? (tri.sens === "asc" ? "▲" : "▼") : "⇅";
  return (
    <th aria-sort={active ? (tri.sens === "asc" ? "ascending" : "descending") : "none"} className={droite ? "text-right" : ""}>
      <button
        type="button"
        onClick={() => onTri(triSuivant(tri, colonne))}
        className={`inline-flex items-center gap-1 rounded px-1 py-0.5 uppercase tracking-wide ${active ? "bg-ambre-clair text-amber-800" : "hover:text-primary"}`}
        title="Trier cette colonne"
      >
        {children}<span className={active ? "" : "text-slate-400"} aria-hidden="true">{fleche}</span>
      </button>
    </th>
  );
}
