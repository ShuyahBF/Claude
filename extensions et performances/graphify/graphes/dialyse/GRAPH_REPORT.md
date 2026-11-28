# Graph Report - dialyse  (2026-11-28)

## Corpus Check
- 151 files · ~113,284 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 13 file(s) not represented in the graph (top: .xml 8, (none) 3, .pro 1)

## Summary
- 1920 nodes · 6148 edges · 81 communities (61 shown, 20 thin omitted)
- Extraction: 100% EXTRACTED · 0% INFERRED · 0% AMBIGUOUS · INFERRED: 23 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Community Hubs (Navigation)
- base()
- messagerie.py
- uuid
- maintenant()
- brut()
- facturation.py
- api()
- react
- Liste()
- acces.py
- whatsapp.py
- db.py
- sauvegardes.py
- _centre_b()
- entete()
- Texte()
- securite.py
- patients.py
- google.py
- conftest.py
- rapports.py
- useApp()
- WebActivity.kt
- package.json
- test_acces.py
- activite.py
- time
- Bouton()
- Alertes.kt
- CollectionCentree
- personnel.py
- nouveau_patient()
- adhesion.py
- fond_accueil.py
- stock.py
- Dialyse (gestion des actes de dialyse)
- Presence.kt
- passkeys.py
- services
- aujourdhui.py
- MiseAJourStore
- Modal()
- Alertes
- anonyme.py
- analyser()
- modifier()
- test_aujourdhui.py
- WebActivity
- Verrou.kt
- test_notifications_wa.py
- rentabilite.py
- test_facturation.py
- test_google.py
- test_sauvegardes.py
- test_admin_multicentres.py
- lister()
- test_stock.py
- BandeauMiseAJourVue.kt
- stock_prevision.py
- test_rapports.py
- fixer_centre()
- demarrage()
- Suivi.jsx
- Pont
- defilementTableaux.js
- Personnel.jsx
- etat_du_jour()
- passkeys.js
- sante()
- niveau()
- tableau()
- _compte_du_groupe()
- get
- Adresse de retour SAWALI de Dialyse (api

## God Nodes (most connected - your core abstractions)
1. `base()` - 224 edges
2. `entete()` - 174 edges
3. `journaliser()` - 142 edges
4. `api()` - 131 edges
5. `useApp()` - 90 edges
6. `Bouton()` - 84 edges
7. `nouveau_patient()` - 67 edges
8. `maintenant()` - 64 edges
9. `Texte()` - 62 edges
10. `texte()` - 54 edges

## Surprising Connections (you probably didn't know these)
- `refuser()` --calls--> `echec_acces()`  [EXTRACTED]
  backend/app/passkeys.py → backend/app/auth.py
- `tombe_en_panne()` --calls--> `base()`  [EXTRACTED]
  backend/tests/test_sauvegardes.py → backend/app/db.py
- `test_indicateurs_purs()` --calls--> `indicateurs()`  [EXTRACTED]
  backend/tests/test_rapports.py → backend/app/rapports.py
- `test_empreinte_d_appareil()` --calls--> `entete()`  [EXTRACTED]
  backend/tests/test_acces.py → backend/tests/conftest.py
- `test_verification_du_numero()` --calls--> `entete()`  [EXTRACTED]
  backend/tests/test_acces.py → backend/tests/conftest.py

## Import Cycles
- 2-file cycle: `backend/app/acces.py -> backend/app/auth.py -> backend/app/acces.py`
- 2-file cycle: `frontend/src/pages/Planning.jsx -> frontend/src/pages/SeanceModal.jsx -> frontend/src/pages/Planning.jsx`

## Hyperedges (group relationships)
- **Protection des données de santé de Dialyse** — dialyse_claude_confidentialite_par_le_serveur, dialyse_claude_suivi_anonymise_android, dialyse_claude_sauvegardes_chiffrees_restauration, dialyse_claude_connexion_google_sante [INFERRED 0.85]
- **Protection des données de santé de Dialyse** — dialyse_claude_confidentialite_par_le_serveur, dialyse_claude_suivi_anonymise_android, dialyse_claude_sauvegardes_chiffrees_restauration, dialyse_claude_connexion_google_sante [INFERRED 0.85]

## Communities (81 total, 20 thin omitted)

### Community 0 - "base()"
Cohesion: 0.04
Nodes (38): biometrie_retirer(), telephone_retirer(), creer_jeton(), retirer_jetons(), journaliser(), lister(), _public(), supprimer() (+30 more)

### Community 1 - "messagerie.py"
Cohesion: 0.06
Nodes (38): lancer(), pdf_papier_entete(), _accuser(), apercu_rappels(), appliquer_variables(), _contact(), conversation(), creer_contact() (+30 more)

### Community 2 - "uuid"
Cohesion: 0.07
Nodes (35): corriger(), creer(), _resultats(), enregistrer(), annuler(), creer_organisme(), creer_tarif(), generer() (+27 more)

### Community 3 - "maintenant()"
Cohesion: 0.07
Nodes (27): biometrie_activer(), alerte_isolement(), maintenant(), champs_modifies(), noter(), modifier(), annuler(), _constantes() (+19 more)

### Community 4 - "brut()"
Cohesion: 0.07
Nodes (30): centre_courant_fiche(), _champs_presentation(), creer(), lire(), lister(), _logo_depuis_corps(), modifier(), modifier_mon_centre() (+22 more)

### Community 5 - "facturation.py"
Cohesion: 0.07
Nodes (31): element_logo(), entete_courant(), _facture(), fcfa(), lire(), lire_clinique(), lister(), lister_organismes() (+23 more)

### Community 6 - "api()"
Cohesion: 0.07
Nodes (50): api(), chargerPdf(), enregistrerFichier(), entetesAuth(), envoyerBinaire(), surSessionExpiree(), dateHeureFr(), Compte() (+42 more)

### Community 7 - "react"
Cohesion: 0.13
Nodes (31): BandeauVersion(), STYLES, ChampMotDePasse(), Champ(), FondAccueil(), useFondAccueil(), ForceMotDePasse(), GoogleCompte() (+23 more)

### Community 8 - "Liste()"
Cohesion: 0.12
Nodes (43): Bilans(), Courbe(), STYLE, Valeur(), Liste(), Pastille(), dateFr(), nb() (+35 more)

### Community 9 - "acces.py"
Cohesion: 0.08
Nodes (23): biometrie_connexion(), controler_code(), creer_code(), _dans(), _empreinte(), _expire(), noter_demande(), otp_demande() (+15 more)

### Community 10 - "whatsapp.py"
Cohesion: 0.06
Nodes (23): etat_acces(), options(), otp_wa(), canal_du_centre(), _champ_media(), cles_de_retour(), configure(), envoyer() (+15 more)

### Community 11 - "db.py"
Cohesion: 0.12
Nodes (4): exiger_roles(), _lire_utilisateur(), utilisateur_courant(), listes()

### Community 12 - "sauvegardes.py"
Cohesion: 0.08
Nodes (24): amorcer_centre_initial(), apercu(), _appliquer(), cle_configuree(), compteurs_base(), creer(), dechiffrer(), empreinte_cle() (+16 more)

### Community 13 - "_centre_b()"
Cohesion: 0.08
Nodes (31): signer(), test_eau_par_centre(), _dg_groupe(), test_synthese_de_tous_les_centres(), test_synthese_reservee_au_groupe(), test_transfert_d_un_patient(), _activer_ligne_b(), _retour_avec() (+23 more)

### Community 14 - "entete()"
Cohesion: 0.11
Nodes (33): entete(), nouveau_poste(), _article_et_lot(), _equipe(), test_couverture_et_pastille(), test_cycle_de_maintenance(), test_dupliquer_la_semaine(), test_equipe_affectations_et_conflits() (+25 more)

### Community 15 - "Texte()"
Cohesion: 0.18
Nodes (34): BoutonIcone(), Case(), Texte(), ThTri(), aujourdhui(), fcfa(), comparer(), sansAccent() (+26 more)

### Community 16 - "securite.py"
Cohesion: 0.08
Nodes (13): activer(), code_a(), desactiver(), preparer(), uri_otp(), verifier_code(), creer_jeton(), hacher_mot_de_passe() (+5 more)

### Community 17 - "patients.py"
Cohesion: 0.09
Nodes (16): modele_de(), ajouter_acces(), changer_modele(), creer(), lire(), lister(), listes(), maj_pieces() (+8 more)

### Community 18 - "google.py"
Cohesion: 0.11
Nodes (18): env(), origines_site(), url_demarrage(), config(), _configure(), Deliaison, delier(), DemandeLiaison (+10 more)

### Community 19 - "conftest.py"
Cohesion: 0.10
Nodes (20): _prep(), test_calendrier_borne_et_maintenance(), test_controles_de_la_reservation(), test_demande_whatsapp_convertie_en_reservation(), test_liste_d_attente(), test_pastilles_de_notifications(), test_reservation_confirmee_cree_la_seance_au_calendrier(), _contact() (+12 more)

### Community 20 - "rapports.py"
Cohesion: 0.11
Nodes (16): synthese(), _synthese_centre(), activite(), age_a(), cle_periode(), construire(), demographie(), _donnees() (+8 more)

### Community 21 - "useApp()"
Cohesion: 0.16
Nodes (23): App(), Toasts(), centre, definirSurSessionExpiree(), jeton, Ctx, Fournisseur(), useApp() (+15 more)

### Community 22 - "WebActivity.kt"
Cohesion: 0.10
Nodes (3): OnBackPressedCallback, WebChromeClient, WebViewClient

### Community 23 - "package.json"
Cohesion: 0.08
Nodes (27): dependencies, lucide-react@0.468.0, qrcode@1.5.4, react@18.3.1, react-dom@18.3.1, react-router-dom@6.28.0, devDependencies, autoprefixer@10.4.20 (+19 more)

### Community 24 - "test_acces.py"
Cohesion: 0.13
Nodes (21): Telephone, _ajouter_cle(), _connexion_cle(), test_changement_de_mot_de_passe_revoque_les_empreintes_apres_reinitialisation(), test_cle_d_acces_compte_desactive_et_suppression(), test_cle_d_acces_vaut_authentification_forte(), test_cles_d_acces_enregistrement_et_connexion(), test_cles_revoquees_apres_reinitialisation_du_mot_de_passe() (+13 more)

### Community 25 - "activite.py"
Cohesion: 0.13
Nodes (15): ajouter_attente(), annuler_reservation(), _bornes(), calendrier(), calendrier_jour(), _confirmer(), confirmer_reservation(), creer_reservation() (+7 more)

### Community 26 - "time"
Cohesion: 0.12
Nodes (13): nouveau_secret(), _b64(), _b64_inverse(), empreinte_code(), identite_depuis_jeton(), lire_etat(), nouveau_code(), signer_etat() (+5 more)

### Community 27 - "Bouton()"
Cohesion: 0.15
Nodes (21): Bouton(), classeChamp, corpsFiche(), FicheCentre(), choisirLogo(), lireImage(), PdfInterne(), Centres() (+13 more)

### Community 29 - "CollectionCentree"
Cohesion: 0.11
Nodes (4): BaseCentree, _centre_ou_erreur(), CollectionCentree, _filtre()

### Community 30 - "personnel.py"
Cohesion: 0.13
Nodes (15): _conflit(), couverture(), creer(), _creneaux_couverts(), creneaux_sous_dotes(), dupliquer(), lister(), listes() (+7 more)

### Community 31 - "nouveau_patient()"
Cohesion: 0.14
Nodes (19): nouveau_patient(), _bilan(), test_catalogue(), test_correction_medecin_seulement_et_historique(), test_creation_droits_et_validation(), test_evolution_et_urr(), test_suivi_en_retard_et_critiques(), test_acces_vasculaire() (+11 more)

### Community 32 - "adhesion.py"
Cohesion: 0.11
Nodes (11): creer(), _defaut(), definir_defaut(), dictionnaire(), etat_dossier(), lister(), modifier(), supprimer() (+3 more)

### Community 33 - "fond_accueil.py"
Cohesion: 0.12
Nodes (9): _collection(), envoyer_media(), travail(), _image_vers_jpeg(), lire_fond(), lire_media(), _public(), retirer_fond() (+1 more)

### Community 34 - "stock.py"
Cohesion: 0.13
Nodes (12): alertes(), consommer_seance(), lister(), listes(), lots(), _masquer_prix(), mouvements(), _prelever() (+4 more)

### Community 35 - "Dialyse (gestion des actes de dialyse)"
Cohesion: 0.10
Nodes (25): Accès biométrique WebAuthn et code WhatsApp, Administrateur multi-centres, Alertes cliniques (fonctions pures, seuils à valider par le médecin), Charte graphique reprise de ZandGo, Confidentialité par le serveur (le secrétariat ne reçoit jamais le médical), Connexion Google pour données de santé, Contrôle de l'eau, Dialyse (gestion des actes de dialyse) (+17 more)

### Community 37 - "passkeys.py"
Cohesion: 0.15
Nodes (11): rp_id(), connexion(), refuser(), enregistrer(), _exiger_mot_de_passe(), liste(), options_connexion(), options_enregistrement() (+3 more)

### Community 38 - "services"
Cohesion: 0.10
Nodes (19): generateValue, key, sync, value, destination, source, type, services (+11 more)

### Community 39 - "aujourdhui.py"
Cohesion: 0.16
Nodes (9): aujourdhui(), calculer(), carte(), duree(), _debut_prevu(), _heure(), nombre_en_retard(), compteurs() (+1 more)

### Community 40 - "MiseAJourStore"
Cohesion: 0.24
Nodes (3): MiseAJourStore, Nouvelle, MiseAJourStoreTest

### Community 41 - "Modal()"
Cohesion: 0.20
Nodes (14): FormulaireReservation(), enregistrer(), MOTIFS, Modal(), COULEUR_STATUT, iso(), JourDetail(), JOURS_COURTS (+6 more)

### Community 43 - "anonyme.py"
Cohesion: 0.15
Nodes (6): alertes_seance(), construire(), _empreinte(), flux(), suivi(), age()

### Community 44 - "analyser()"
Cohesion: 0.15
Nodes (8): evolution(), parametres(), analyser(), interpreter(), urr(), suivi(), test_analyse_alertes(), test_interpretation_pure()

### Community 45 - "modifier()"
Cohesion: 0.14
Nodes (7): mot_de_passe_assez_fort(), changer_mot_de_passe(), _cible(), modifier(), _public(), reinitialiser(), _roles_autorises()

### Community 46 - "test_aujourdhui.py"
Cohesion: 0.23
Nodes (12): _dg(), _preparer(), test_aucune_identite_et_alertes(), test_droits(), test_jeton_notifications(), _prep(), _seance(), _t() (+4 more)

### Community 49 - "test_notifications_wa.py"
Cohesion: 0.31
Nodes (11): rappels_automatiques(), _activer(), _prep(), test_controle_a_renouveler(), test_modeles_automatiques_ajoutes_une_fois(), test_pas_de_message_sans_numero_ou_desinscrit(), test_rappel_heure_parametrable_et_par_centre(), test_rappel_x_heures_avant_une_seule_fois() (+3 more)

### Community 50 - "rentabilite.py"
Cohesion: 0.22
Nodes (8): calculer(), charges(), indicateurs(), _liste_mois(), listes(), _mois(), rentabilite(), test_indicateurs_purs()

### Community 51 - "test_facturation.py"
Cohesion: 0.31
Nodes (11): _decor(), _terminer(), test_annulation_et_refacturation(), test_droits_parametrage(), test_facturer_une_seance(), test_generation_en_bloc(), test_paiements_partiels_et_plafonds(), test_pdf_et_clinique() (+3 more)

### Community 52 - "test_google.py"
Cohesion: 0.31
Nodes (9): _etat(), google_actif(), _identite(), _simuler(), test_cible_application_renvoie_la_page_avec_le_lien_dialyse(), test_delier_exige_le_mot_de_passe(), test_double_authentification_exigee_et_code_google_non_consomme(), test_identite_inconnue_ne_cree_aucun_compte() (+1 more)

### Community 53 - "test_sauvegardes.py"
Cohesion: 0.25
Nodes (12): _creer(), test_apercu(), test_corruption_detectee(), test_creation_verifiee_et_chiffree(), test_droits(), test_export_et_import_de_fichier(), test_journal_conserve_apres_restauration(), test_mauvaise_cle() (+4 more)

### Community 54 - "test_admin_multicentres.py"
Cohesion: 0.35
Nodes (10): _deux_centres(), _donner(), test_controles_des_centres_attribues(), test_il_travaille_dans_le_centre_choisi_et_sans_choix_dans_le_sien(), test_le_super_administrateur_donne_un_centre_de_plus(), test_les_comptes_geres_sont_ceux_du_centre_de_travail(), test_retirer_les_centres_ou_changer_de_role_remet_le_compte_dans_son_centre(), test_seul_le_super_administrateur_attribue_des_centres() (+2 more)

### Community 55 - "lister()"
Cohesion: 0.18
Nodes (6): _filtre_centre(), journal(), liste_roles(), lister(), moi(), _noms_centres()

### Community 56 - "test_stock.py"
Cohesion: 0.39
Nodes (10): _article(), _entree(), test_ajustement_inventaire(), test_alertes(), test_consommation_par_seance_et_tracabilite(), test_droits(), test_entrees_lots_et_validations(), test_lots_perimes_ignores_par_le_fefo_mais_sortables() (+2 more)

### Community 58 - "stock_prevision.py"
Cohesion: 0.29
Nodes (5): bon_de_commande(), _couverture(), previsions(), _sans_prix(), _voit_les_prix()

### Community 59 - "test_rapports.py"
Cohesion: 0.27
Nodes (8): _jeu(), _seance_terminee(), test_droits_direction_anonymat_et_journal(), test_indicateurs_purs(), test_pdf(), test_rapport_genre_et_tranches(), test_rapport_par_jour_semaine_mois(), test_validations()

### Community 60 - "fixer_centre()"
Cohesion: 0.20
Nodes (5): creer_index(), definir_base(), fixer_centre(), client(), test_acces_sans_centre_refuse()

### Community 61 - "demarrage()"
Cohesion: 0.20
Nodes (5): cycle_de_vie(), demarrage(), presence_sawali(), rappels_en_boucle(), taches_de_fond()

### Community 62 - "Suivi.jsx"
Cohesion: 0.40
Nodes (8): activerNotifications(), desactiverNotifications(), notificationsActives(), notificationsPossibles(), FILTRE_GRAVITE, FILTRE_TYPE, Suivi(), TYPES

### Community 64 - "defilementTableaux.js"
Cohesion: 0.39
Nodes (8): appliquer(), appliquerATous(), compterLignes(), conteneurDeDefilement(), fondEntete(), hauteurMax(), installerDefilementTableaux(), LIGNES_MAX

### Community 65 - "Personnel.jsx"
Cohesion: 0.36
Nodes (8): ajouterJours(), court(), CRENEAUX, JOURS, lundiDe(), Onglets(), Personnel(), TYPES

### Community 66 - "etat_du_jour()"
Cohesion: 0.25
Nodes (4): a_traiter(), etat(), etat_du_jour(), listes()

### Community 67 - "passkeys.js"
Cohesion: 0.57
Nodes (6): creerCleAcces(), optionsConnexion(), optionsCreation(), signerAvecCleAcces(), versBase64url(), versOctets()

## Knowledge Gaps
- **14 isolated node(s):** `Alertes cliniques (fonctions pures, seuils à valider par le médecin)`, `Sauvegardes gzip + Fernet et restauration sûre`, `Accès biométrique WebAuthn et code WhatsApp`, `Dossier d'adhésion par modèle de pièces`, `Facturation (prix copiés à l'émission, annulation sans suppression)` (+9 more)
  These have ≤1 connection - possible missing edges. (Counts symbols only; 627 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **20 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `base()` connect `base()` to `messagerie.py`, `uuid`, `maintenant()`, `brut()`, `facturation.py`, `acces.py`, `whatsapp.py`, `db.py`, `sauvegardes.py`, `entete()`, `securite.py`, `patients.py`, `google.py`, `conftest.py`, `rapports.py`, `activite.py`, `CollectionCentree`, `personnel.py`, `adhesion.py`, `stock.py`, `passkeys.py`, `aujourdhui.py`, `anonyme.py`, `analyser()`, `modifier()`, `test_aujourdhui.py`, `test_notifications_wa.py`, `rentabilite.py`, `test_google.py`, `test_sauvegardes.py`, `lister()`, `fixer_centre()`, `etat_du_jour()`, `sante()`, `tableau()`?**
  _High betweenness centrality (0.156) - this node is a cross-community bridge._
- **What connects `Alertes cliniques (fonctions pures, seuils à valider par le médecin)`, `Sauvegardes gzip + Fernet et restauration sûre`, `Accès biométrique WebAuthn et code WhatsApp` to the rest of the system?**
  _14 weakly-connected nodes found - possible missing edges._
- **Should `base()` be split into smaller, more focused modules?**
  _Cohesion score 0.0393028024606972 - nodes in this community are weakly interconnected._
- **Why does `entete()` connect `entete()` to `brut()`, `facturation.py`, `_centre_b()`, `test_aujourdhui.py`, `securite.py`, `test_notifications_wa.py`, `conftest.py`, `test_facturation.py`, `test_google.py`, `test_admin_multicentres.py`, `test_sauvegardes.py`, `test_acces.py`, `test_stock.py`, `test_rapports.py`, `nouveau_patient()`?**
  _High betweenness centrality (0.093) - this node is a cross-community bridge._
- **Should `messagerie.py` be split into smaller, more focused modules?**
  _Cohesion score 0.05995975855130785 - nodes in this community are weakly interconnected._
- **Why does `journaliser()` connect `base()` to `messagerie.py`, `uuid`, `maintenant()`, `brut()`, `facturation.py`, `acces.py`, `whatsapp.py`, `db.py`, `sauvegardes.py`, `securite.py`, `patients.py`, `google.py`, `rapports.py`, `activite.py`, `personnel.py`, `adhesion.py`, `fond_accueil.py`, `stock.py`, `passkeys.py`, `anonyme.py`, `modifier()`, `rentabilite.py`, `stock_prevision.py`?**
  _High betweenness centrality (0.074) - this node is a cross-community bridge._
- **Should `uuid` be split into smaller, more focused modules?**
  _Cohesion score 0.06603346901854365 - nodes in this community are weakly interconnected._