// En-tête d'un écran : titre, sous-titre et, à droite, les actions (« Nouveau … », « Actualiser »…).
export default function EnTete({ titre, sousTitre = "", children }) {
  return (
    <div className="mb-4 flex flex-wrap items-center gap-3">
      <div className="min-w-0 flex-1">
        <h1 className="text-xl font-bold text-encre">{titre}</h1>
        {sousTitre && <p className="text-sm text-slate-600">{sousTitre}</p>}
      </div>
      <div className="no-print flex flex-wrap items-center gap-2">{children}</div>
    </div>
  );
}
