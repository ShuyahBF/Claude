import { createContext, useCallback, useContext, useMemo, useState } from "react";

// Petits messages en bas de l'écran (règle 17 : toute actualisation affiche « … en cours » puis son résultat).
// Utilisation : const toast = useToast(); toast.info("Actualisation en cours…"); toast.succes("12 lignes relues"); toast.erreur("…")
const ContexteToast = createContext(null);

export function ToastProvider({ children }) {
  const [messages, setMessages] = useState([]);

  const afficher = useCallback((texte, type) => {
    const id = Math.random().toString(36).slice(2);
    setMessages((m) => [...m.slice(-3), { id, texte, type }]);         // 4 messages au plus à l'écran
    // Une erreur reste plus longtemps : elle doit pouvoir être lue en entier
    setTimeout(() => setMessages((m) => m.filter((x) => x.id !== id)), type === "erreur" ? 7000 : 3500);
  }, []);

  // useMemo : le même objet à chaque affichage, utilisable sans risque dans les dépendances des useEffect
  const interface_ = useMemo(() => ({
    succes: (t) => afficher(t, "succes"),
    erreur: (t) => afficher(t, "erreur"),
    info: (t) => afficher(t, "info"),
  }), [afficher]);

  const couleurs = { succes: "bg-emerald-700", erreur: "bg-red-700", info: "bg-nuit-800" };
  return (
    <ContexteToast.Provider value={interface_}>
      {children}
      <div className="no-print pointer-events-none fixed inset-x-0 bottom-4 z-[200] flex flex-col items-center gap-2 px-4" role="status" aria-live="polite">
        {messages.map((m) => (
          <div key={m.id} className={`pointer-events-auto max-w-md animate-slide-up rounded-xl px-4 py-3 text-sm font-medium text-white shadow-lg ${couleurs[m.type]}`}>
            {m.texte}
          </div>
        ))}
      </div>
    </ContexteToast.Provider>
  );
}

export function useToast() {
  return useContext(ContexteToast);
}
