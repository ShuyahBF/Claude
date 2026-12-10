import { BrowserRouter, Navigate, Route, Routes } from "react-router-dom";
import DeconnexionAdmin from "@/components/DeconnexionAdmin";
import DeconnexionInactivite from "@/components/DeconnexionInactivite";
import Layout from "@/components/Layout";
import MiseAJourSite from "@/components/MiseAJourSite";
import ProtectionCaptures from "@/components/ProtectionCaptures";
import RouteProtegee from "@/components/RouteProtegee";
import { ToastProvider } from "@/components/Toast";
import { AuthProvider } from "@/context/AuthContext";
import Abonnement from "@/pages/Abonnement";
import Admin from "@/pages/Admin";
import Annonceur from "@/pages/Annonceur";
import AdminModeration from "@/pages/AdminModeration";
import AdminPresse from "@/pages/AdminPresse";
import Presse from "@/pages/Presse";
import Ussd from "@/pages/Ussd";
import Installer from "@/pages/Installer";
import AdminUssd from "@/pages/AdminUssd";
import Rappels, { Vers } from "@/pages/Rappels";
import Archives from "@/pages/Archives";
import Journal from "@/pages/Journal";
import Carnet from "@/pages/Carnet";
import AdminComptes from "@/pages/AdminComptes";
import AdminMarchands from "@/pages/AdminMarchands";
import MonMarchand from "@/pages/MonMarchand";
import Confidentialite from "@/pages/Confidentialite";
import Connexion from "@/pages/Connexion";
import ConnexionGoogle from "@/pages/ConnexionGoogle";   // lot 222 : retour de Google
import Garde from "@/pages/Garde";
import Historique from "@/pages/Historique";
import Marchands from "@/pages/Marchands";
import Meteo from "@/pages/Meteo";
import Ordonnances from "@/pages/Ordonnances";
import Payer from "@/pages/Payer";
import Profil from "@/pages/Profil";
import Voix from "@/pages/Voix";
import Agenda from "@/pages/Agenda";
import Cartes from "@/pages/Cartes";
import SuppressionCompte from "@/pages/SuppressionCompte";
import VerifierPreuve from "@/pages/VerifierPreuve";   // version 188 : vérification publique d'une preuve

// Routes du site. Tout est réservé aux utilisateurs connectés, sauf la
// connexion, l'inscription et la politique de confidentialité (publique, lot 16) ;
// « /admin » est réservé à l'administrateur.
export default function App() {
  return (
    <AuthProvider>
      <ToastProvider>
        <BrowserRouter>
          {/* Sécurité (lot 46) : écran flouté sans focus, fermeture après inactivité, déconnexion forcée par l'administrateur */}
          <ProtectionCaptures />
          <DeconnexionInactivite />
          <DeconnexionAdmin />
          <MiseAJourSite />
          <Routes>
            <Route path="/connexion" element={<Connexion />} />
            <Route path="/connexion-google" element={<ConnexionGoogle />} />
            <Route path="/inscription" element={<Connexion mode="inscription" />} />
            {/* Page publique déclarée dans la Play Console (lot 16) */}
            <Route path="/confidentialite" element={<Confidentialite />} />
            <Route path="/suppression-compte" element={<SuppressionCompte />} />
            {/* Page d'installation PUBLIQUE : le lien se partage par WhatsApp à des personnes qui n'ont pas encore de compte */}
            <Route path="/installer" element={<Installer />} />
            {/* Version 188 : VÉRIFICATION PUBLIQUE d'une preuve de paiement partagée (QR code / lien sous le SMS) */}
            <Route path="/v/:code" element={<VerifierPreuve />} />
            <Route element={<RouteProtegee><Layout /></RouteProtegee>}>
              <Route path="/" element={<Payer />} />
              <Route path="/historique" element={<Historique />} />
              <Route path="/marchands" element={<Marchands />} />
              <Route path="/profil" element={<Profil />} />
              <Route path="/rappels" element={<Rappels />} />
              {/* Anciennes adresses des rappels (notifications, carte « Aujourd'hui ») : redirigées vers le menu unique */}
              <Route path="/anniversaires" element={<Vers onglet="anniversaires" />} />
              <Route path="/rappels-paiements" element={<Vers onglet="paiements" />} />
              <Route path="/medicaments" element={<Vers onglet="medicaments" />} />
              <Route path="/presse" element={<Presse />} />
              <Route path="/ussd" element={<Ussd />} />
              <Route path="/meteo" element={<Meteo />} />
              <Route path="/abonnement" element={<Abonnement />} />
              <Route path="/ordonnances" element={<Ordonnances />} />
              <Route path="/transcription" element={<Voix />} />
              <Route path="/agenda" element={<Agenda />} />
              <Route path="/cartes" element={<Cartes />} />
              <Route path="/pharmacies-de-garde" element={<Garde />} />
              <Route path="/archives" element={<Archives />} />
              <Route path="/journal" element={<Journal />} />
              <Route path="/carnet" element={<Carnet />} />
              <Route path="/annonceur" element={<Annonceur />} />
              {/* Services du menu latéral (lot 33) : pages d'attente, ouvertes une à une */}
              <Route path="/breves" element={<Navigate to="/presse" replace />} />
              <Route path="/admin" element={<RouteProtegee admin><Admin /></RouteProtegee>} />
              <Route path="/admin/ussd" element={<RouteProtegee admin><AdminUssd /></RouteProtegee>} />
              <Route path="/admin/presse" element={<RouteProtegee admin><AdminPresse /></RouteProtegee>} />
              <Route path="/admin/moderation" element={<RouteProtegee admin><AdminModeration /></RouteProtegee>} />
              <Route path="/admin/comptes" element={<RouteProtegee admin><AdminComptes /></RouteProtegee>} />
              <Route path="/admin/marchands" element={<RouteProtegee admin><AdminMarchands /></RouteProtegee>} />
              <Route path="/mon-marchand" element={<MonMarchand />} />
            </Route>
            <Route path="*" element={<Navigate to="/" replace />} />
          </Routes>
        </BrowserRouter>
      </ToastProvider>
    </AuthProvider>
  );
}
