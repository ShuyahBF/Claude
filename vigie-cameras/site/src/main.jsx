import React from "react";
import { createRoot } from "react-dom/client";
import { BrowserRouter, HashRouter } from "react-router-dom";
import App from "@/App";
import { ToastProvider } from "@/components/Toast";
import { MODE_LOCAL } from "@/lib/api";
import { installerDefilementTableaux } from "@/lib/defilementTableaux";
import "@/index.css";

// Point d'entrée du site : routes, messages (ToastProvider), puis l'application.
// Site embarqué dans l'application Android (mode autonome ou découverte) : routes par « # », car le site n'est pas servi à la racine d'un serveur.
const Routeur = MODE_LOCAL ? HashRouter : BrowserRouter;
createRoot(document.getElementById("root")).render(
  <React.StrictMode>
    <Routeur>
      <ToastProvider>
        <App />
      </ToastProvider>
    </Routeur>
  </React.StrictMode>,
);

// Règle globale : tout tableau de plus de 30 lignes défile dans son cadre (rien à ajouter tableau par tableau)
installerDefilementTableaux();
