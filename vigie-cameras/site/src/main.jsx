import React from "react";
import { createRoot } from "react-dom/client";
import { BrowserRouter } from "react-router-dom";
import App from "@/App";
import { ToastProvider } from "@/components/Toast";
import { installerDefilementTableaux } from "@/lib/defilementTableaux";
import "@/index.css";

// Point d'entrée du site : routes (BrowserRouter), messages (ToastProvider), puis l'application.
createRoot(document.getElementById("root")).render(
  <React.StrictMode>
    <BrowserRouter>
      <ToastProvider>
        <App />
      </ToastProvider>
    </BrowserRouter>
  </React.StrictMode>,
);

// Règle globale : tout tableau de plus de 30 lignes défile dans son cadre (rien à ajouter tableau par tableau)
installerDefilementTableaux();
