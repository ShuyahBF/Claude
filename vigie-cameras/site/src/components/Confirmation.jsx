import Fenetre from "@/components/Fenetre";
import Picto from "@/components/Picto";

// Demande de confirmation avant une suppression (jamais de suppression sur un simple clic).
export default function Confirmation({ titre, message, libelle = "Supprimer", onConfirmer, onFermer }) {
  return (
    <Fenetre titre={titre} picto="alerte" largeur="max-w-md" onFermer={onFermer} pied={(
      <>
        <button type="button" className="btn-secondaire" onClick={onFermer}>Annuler</button>
        <button type="button" className="btn-danger" onClick={onConfirmer}><Picto nom="corbeille" />{libelle}</button>
      </>
    )}>
      <p className="text-sm text-encre">{message}</p>
    </Fenetre>
  );
}
