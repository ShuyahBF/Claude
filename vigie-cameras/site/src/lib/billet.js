import { useEffect, useState } from "react";
import { api } from "@/lib/api";

// Une balise <img> ne peut pas envoyer le jeton de session : pour la vidéo en direct et les vignettes, l'écran demande à la
// passerelle un BILLET de 5 minutes et le met dans l'adresse de l'image. Ce « hook » rend le billet en cours et le renouvelle
// toutes les 4 minutes (une vidéo déjà ouverte continue : le billet n'est contrôlé qu'à l'ouverture).
export function useBillet() {
  const [billet, setBillet] = useState("");
  useEffect(() => {
    let actif = true;
    const demander = () => api("/billet", { methode: "POST" }).then((r) => { if (actif) setBillet(r.billet); }).catch(() => {});
    demander();
    const minuteur = setInterval(demander, 4 * 60 * 1000);
    return () => { actif = false; clearInterval(minuteur); };
  }, []);
  return billet;
}
