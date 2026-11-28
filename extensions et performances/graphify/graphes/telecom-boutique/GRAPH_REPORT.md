# Graph Report - telecom-boutique  (2026-11-28)

## Corpus Check
- 355 files · ~320,938 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 4 file(s) not represented in the graph (top: .example 2, (none) 1, .ico 1)

## Summary
- 4630 nodes · 13416 edges · 157 communities (132 shown, 25 thin omitted)
- Extraction: 97% EXTRACTED · 3% INFERRED · 0% AMBIGUOUS · INFERRED: 346 edges (avg confidence: 0.9)
- Token cost: 0 input · 0 output

## Community Hubs (Navigation)
- App.jsx
- messageErreur()
- useToast()
- Modal()
- react-router-dom
- maintenance_equipements.py
- backend/abonnements.py
- espace_client.py
- partage.py
- ProduitForm.jsx
- backend/sessions_actives.py
- boutique.py
- test_kyc_selfie.py
- catalogue.py
- db.py
- backend/maintenance_plateforme.py
- now_iso()
- backend/identifiants.py
- documents.py
- test_stats_du_jour.py
- utils.py
- get_settings()
- backend/inactivite.py
- asyncio
- envois_plateforme.py
- TenantDB
- test_transmission_wa.py
- sms.py
- backend/auth.py
- backend/tiktok.py
- Contexte
- paiements.py
- blocages_acces.py
- backend/sauvegarde_auto.py
- new_id()
- backend/abonnement_grace.py
- backend/transmission_wa.py
- backend/cycle_vie.py
- kyc_ia.py
- routes/parrainage.py
- confirmer_inscription()
- pispi_connecteur.py
- test_inscription_otp.py
- api.js
- chiffrement_flux.py
- support_sawali.py
- test_espace_client.py
- plateforme.py
- signal_connexion.py
- Sauvegardes.jsx
- config_email()
- test_identifiants.py
- usage_connexions.py
- routes/catalogue_public.py
- presence_sawali.py
- lire_date_heure()
- test_options_sidebar.py
- test_metier.py
- storage.py
- routes/transmission_wa.py
- test_maintenance_equipements.py
- Produit.jsx
- routes/cycle_vie.py
- export_boutique.py
- test_jauge_cluster.py
- backend/secteurs.py
- test_sauvegarde_auto.py
- test_fournisseurs_email.py
- ip_client()
- routes/secteurs.py
- test_signal_connexion.py
- test_transfert_donnees.py
- acces_boutique.py
- backend/parrainage.py
- test_cycle_vie.py
- package.json
- json
- tiers.py
- gestion/MaintenanceEquipements.jsx
- time
- test_caisse_aizenta.py
- test_tiktok.py
- DocumentEditeur()
- services
- adLyn : plateforme SaaS multi-boutiques 
- kyc.py
- pytest
- conftest.py
- TenantCollection
- test_abonnements.py
- backend/caisse_aizenta.py
- routes/caisse_aizenta.py
- carrousel.py
- MaintenancePlateforme.jsx
- dechiffrer()
- SupportSawali.jsx
- test_webhook_connexion.py
- demander_nouvelle_photo()
- creer_boutiques_internes.py
- mots()
- reversements.py
- test_parrainage.py
- recevoir_caisse()
- _enregistrer()
- test_resend.py
- post
- base64
- manifest.json
- test_relais_signe()
- EcrivainChiffre
- GoogleDrive
- envoyer_message()
- kyc_dg.py
- test_carrousel.py
- FauxR2
- test_fermer_sessions.py
- test_partage_liens.py
- ListePaiements.jsx
- telecharger()
- test_kyc_dg.py
- _demarrer()
- generer_marque.py
- dependencies
- defilementTableaux.js
- version.js
- boite()
- main.jsx
- PriseSelfie()
- lire_piece()
- StockageR2
- nombre_en_lettres()
- ImageAnnotator.jsx
- ResultatLiluvine.jsx
- initialiser()
- test_referentiel.py
- Regles permanentes du proprietaire (adLy
- index_identifiants()
- restaurer()
- test_acces.py
- caisse()
- test_reversements.py
- scripts
- _numero_deja_inscrit()
- contacts()
- changer_secteur_boutique()
- test_google_drive_envoi()
- ovh()
- DemandeExport
- adLyn en application Android (APK) avec 
- Maintenance de la plateforme : deconnexi

## God Nodes (most connected - your core abstractions)
1. `messageErreur()` - 350 edges
2. `get_settings()` - 261 edges
3. `now_iso()` - 202 edges
4. `Contexte` - 196 edges
5. `useToast()` - 159 edges
6. `new_id()` - 143 edges
7. `Chargement()` - 130 edges
8. `react` - 129 edges
9. `apiClient` - 109 edges
10. `dateHeure()` - 100 edges

## Surprising Connections (you probably didn't know these)
- `Webhook POST /api/webhooks/caisse-aizenta (jeton par boutique)` --semantically_similar_to--> `Webhook de creation des boutiques (signature HMAC)`  [INFERRED] [semantically similar]
  docs/caisse-aizenta.md → README.md
- `Webhook POST /api/webhooks/caisse-aizenta (jeton par boutique)` --references--> `TenantDB : cloisonnement multi-tenant par boutique_id`  [INFERRED]
  docs/caisse-aizenta.md → README.md
- `verifier_mot_de_passe()` --indirect_call--> `verify_password()`  [INFERRED]
  backend/transfert_donnees.py → backend/auth.py
- `Contexte` --uses--> `TenantDB`  [INFERRED]
  backend/auth.py → backend/db.py
- `mon_abonnement()` --uses--> `Contexte`  [INFERRED]
  backend/routes/abonnements.py → backend/auth.py

## Import Cycles
- None detected.

## Hyperedges (group relationships)
- **Flux Caisse Aizenta : tables source, webhook, ecran back-office** — telecom_boutique_caisse_aizenta_tables_source, telecom_boutique_caisse_aizenta_webhook, telecom_boutique_caisse_aizenta_ecran [EXTRACTED 1.00]
- **Flux Caisse Aizenta : tables source, webhook, ecran back-office** — telecom_boutique_caisse_aizenta_tables_source, telecom_boutique_caisse_aizenta_webhook, telecom_boutique_caisse_aizenta_ecran [EXTRACTED 1.00]

## Communities (157 total, 25 thin omitted)

### Community 0 - "App.jsx"
Cohesion: 0.05
Nodes (120): App(), OPTIONS_FACTURE, Badge(), Chargement(), ClientSelect(), DeconnexionInactivite(), EnTetePage(), blocPispi() (+112 more)

### Community 1 - "messageErreur()"
Cohesion: 0.03
Nodes (109): creer(), enregistrer(), SessionsCompte(), fermer(), messageErreur(), TYPES_PRODUIT, payerFactureSms(), ParamEquipe() (+101 more)

### Community 2 - "useToast()"
Cohesion: 0.05
Nodes (81): STATUTS, VISIBILITES, ADRESSES, ReglageInactivite(), ReglageKycIa(), enregistrer(), versFormulaire(), ReglageSessionsMax() (+73 more)

### Community 3 - "Modal()"
Cohesion: 0.05
Nodes (100): Modal(), aujourdhui(), MODES_ABONNEMENT, STATUTS_ABONNEMENT, Abonnements(), BadgeAbonnement(), Boutiques(), ajuster() (+92 more)

### Community 4 - "react-router-dom"
Cohesion: 0.07
Nodes (64): BoutiqueLayout(), BoutonInstaller(), ChampCode(), IconeWhatsapp(), useCompteARebours(), ConnexionWhatsapp(), demanderCode(), EtatServeur() (+56 more)

### Community 5 - "maintenance_equipements.py"
Cohesion: 0.05
Nodes (49): canal_whatsapp(), _champs(), _client(), _compteur(), _emetteur(), _enregistrer_routes(), ajouter_photo(), ajouter_type() (+41 more)

### Community 6 - "backend/abonnements.py"
Cohesion: 0.05
Nodes (42): abonnement_initial(), aujourd_hui(), boucle_rappels(), enregistrer_paiement(), envoyer_rappels(), etat(), formule(), formules() (+34 more)

### Community 7 - "espace_client.py"
Cohesion: 0.05
Nodes (42): _cookie_securise(), _chiffrer(), creer_jeton_document(), creer_jeton_session(), _dechiffrer(), _derivee(), empreinte_telephone(), empreintes_egales() (+34 more)

### Community 8 - "partage.py"
Cohesion: 0.06
Nodes (38): boutiques_consentantes(), candidats(), _maintenant(), marquer_publie(), traiter(), _absolue(), _boutique_visible(), _canal() (+30 more)

### Community 9 - "ProduitForm.jsx"
Cohesion: 0.05
Nodes (56): BandeauGrace(), useCoupureProgrammee(), BandeauAttenteValidation(), CarteAttenteValidation(), enAttenteValidation(), etapeDossier(), LIEN_KYC, peutCompleterDossier() (+48 more)

### Community 10 - "backend/sessions_actives.py"
Cohesion: 0.05
Nodes (48): _boutique(), fermer_ma_session(), fermer_session_compte(), Limite, lire_limite(), mes_sessions(), regler_limite(), sessions_boutique() (+40 more)

### Community 11 - "boutique.py"
Cohesion: 0.05
Nodes (43): permissions_de(), user_public(), lire_journal(), mot_de_passe_provisoire(), envoyer_email(), fournisseur_boutique(), modeles_de(), notifier() (+35 more)

### Community 12 - "test_kyc_selfie.py"
Cohesion: 0.06
Nodes (43): _fiche(), _produit_catalogue(), test_assistant_recherche(), test_portail_masque_les_produits_sans_prix(), test_publication_et_propagation(), boite(), envoyer(), fiche() (+35 more)

### Community 13 - "catalogue.py"
Cohesion: 0.05
Nodes (36): FicheTechnique, _nombre(), bloc_impression(), ajouter_document(), _categorie(), choix_fiche_technique(), _completer_depuis_fiche(), _controler_mise_en_vente() (+28 more)

### Community 14 - "db.py"
Cohesion: 0.06
Nodes (13): get_super_admin(), carte(), prix_affiche(), annuler_code(), creer_code(), _empreinte(), _maintenant(), verifier_code() (+5 more)

### Community 15 - "backend/maintenance_plateforme.py"
Cohesion: 0.06
Nodes (38): annoncer(), annuler(), _auteur(), calendrier(), controler_session(), _date(), etat_public(), journal() (+30 more)

### Community 16 - "now_iso()"
Cohesion: 0.06
Nodes (32): permission(), _verif(), generer_jeton(), journaliser(), lien_suivi(), notifier_client_en_fond(), avec_libelles(), ChangementStatut (+24 more)

### Community 17 - "backend/identifiants.py"
Cohesion: 0.08
Nodes (34): annuler_code(), _appliquer(), creer_code(), effacer_echecs(), _empreinte(), est_bloque(), journaliser(), limite_atteinte() (+26 more)

### Community 18 - "documents.py"
Cohesion: 0.07
Nodes (32): ajouter_reglement(), annuler(), _client(), convertir(), creer(), creer_document(), DocumentSaisie, enrichir() (+24 more)

### Community 19 - "test_stats_du_jour.py"
Cohesion: 0.05
Nodes (29): _arrondi(), _calculer(), montant(), _echeances_proches(), _entre(), _fcfa(), _lire_date(), lire_periode() (+21 more)

### Community 20 - "utils.py"
Cohesion: 0.06
Nodes (26): dernier_import(), enregistrer(), importer(), lier_fiche(), lire_liste_google(), _marque(), Categorie, creer_categorie() (+18 more)

### Community 21 - "get_settings()"
Cohesion: 0.06
Nodes (23): corps_message(), envoyer_a(), nom_modele(), get_settings(), Settings, configure(), url_qr(), historique() (+15 more)

### Community 22 - "backend/inactivite.py"
Cohesion: 0.07
Nodes (30): avertissement(), _boutique(), controler(), delai_boutique(), delai_plateforme(), delai_utilisateur(), id_session(), _maintenant() (+22 more)

### Community 23 - "asyncio"
Cohesion: 0.08
Nodes (30): exporter(), importer(), apres_telechargement(), au_demarrage(), base_brute(), _boucle(), ErreurTransfert, etat_base() (+22 more)

### Community 24 - "envois_plateforme.py"
Cohesion: 0.07
Nodes (22): envoyer_media_waba(), envoyer_par_api(), envoyer_selon(), envoyer_sms(), envoyer_sms_ovh(), envoyer_smtp(), envoyer_whatsapp_waba(), ErreurEnvoi (+14 more)

### Community 25 - "TenantDB"
Cohesion: 0.08
Nodes (28): TenantDB, lignes(), notifier_en_fond(), rechercher_public(), annuaire(), boutique(), _boutique(), _boutique_publique() (+20 more)

### Community 26 - "test_transmission_wa.py"
Cohesion: 0.07
Nodes (30): envoyer_whatsapp(), envoyer(), _poster_retour(), reglages(), sawali(), gerer(), test_409_desinscrit_sans_nouvel_essai(), test_desactivation_propre_sans_variables() (+22 more)

### Community 27 - "sms.py"
Cohesion: 0.08
Nodes (33): boutiques(), ConfigSms, configurer(), contacts(), contacts_boutique(), envoyer(), etat(), generer() (+25 more)

### Community 28 - "backend/auth.py"
Cohesion: 0.08
Nodes (22): contexte_abonnement(), create_access_token(), decode_access_token(), effacer_cookie_session(), get_contexte(), get_current_user(), poser_cookie_session(), _resoudre_contexte() (+14 more)

### Community 29 - "backend/tiktok.py"
Cohesion: 0.07
Nodes (29): actualiser_statut(), _compte(), _configure_ou_503(), createur(), deconnecter(), demarrer_connexion(), etat(), _jeton_valide() (+21 more)

### Community 30 - "Contexte"
Cohesion: 0.08
Nodes (25): Contexte, ouvrir_justificatif(), retirer_justificatif(), changer_statut(), compteur(), lire(), lister(), repondre() (+17 more)

### Community 31 - "paiements.py"
Cohesion: 0.09
Nodes (23): encaissement_possible(), services(), _appliquer_maintenance(), appliquer_statut(), _base_url(), boucle_rapprochement(), creer_page_abonnement(), creer_page_facture_sms() (+15 more)

### Community 32 - "blocages_acces.py"
Cohesion: 0.09
Nodes (23): autoriser(), blocages_actifs(), bloquer(), borne_jour(), compte_bloque(), controler_connexion(), controler_creation(), controler_requete() (+15 more)

### Community 33 - "backend/sauvegarde_auto.py"
Cohesion: 0.08
Nodes (25): alerter(), archiver(), _effacer(), reouvrir(), _temporaire(), dernieres(), etat(), appliquer_retention() (+17 more)

### Community 34 - "new_id()"
Cohesion: 0.09
Nodes (19): initialiser(), hash_password(), ajouter_a_boutique(), boucle_publication(), _categorie_boutique(), _compatibles_lisibles(), copier_catalogue_dans_boutique(), _instantane() (+11 more)

### Community 35 - "backend/abonnement_grace.py"
Cohesion: 0.09
Nodes (24): controler(), _echeance(), est_coupee(), _fuseau(), jours_grace(), _maintenant(), prolongations(), resume() (+16 more)

### Community 36 - "backend/transmission_wa.py"
Cohesion: 0.08
Nodes (19): canal_prevu(), _charger_boutique(), cle_retour(), codes_meta(), emetteur(), enregistrer_retour(), envoyer_liluvine(), _envoyer_waba() (+11 more)

### Community 37 - "backend/cycle_vie.py"
Cohesion: 0.12
Nodes (27): actions_dues(), archives_expirees(), aujourd_hui(), avertir(), bucket(), calendrier(), controler(), cycle() (+19 more)

### Community 38 - "kyc_ia.py"
Cohesion: 0.08
Nodes (19): controles(), decider(), enregistrer_reglages(), envoyer_piece_identite(), _fourni(), libelle_revue(), lire_date(), lire_fichier() (+11 more)

### Community 39 - "routes/parrainage.py"
Cohesion: 0.08
Nodes (18): envoyer_email(), DemandeOuverture, demander_ouverture(), invitation(), _ip(), _parrain(), tous_les_parrainages(), envoyer_identifiants() (+10 more)

### Community 40 - "confirmer_inscription()"
Cohesion: 0.08
Nodes (20): envoyer_code(), message_erreur_code(), noter_canal(), texte_message(), _cles_limite(), _compte_du_numero(), ConfirmationInscription, confirmer_inscription() (+12 more)

### Community 41 - "pispi_connecteur.py"
Cohesion: 0.08
Nodes (15): Connecteur, connecteur_actif(), _ConnecteurBancaireFutur, ConnecteurBSIC, ConnecteurEcobank, ConnecteurIBBank, ConnecteurIndisponible, ConnecteurManuel (+7 more)

### Community 42 - "test_inscription_otp.py"
Cohesion: 0.12
Nodes (22): _adresse_ip(), boite(), e164(), formulaire(), inscrire(), ip(), numero_unique(), test_boutique_non_validee_parametres_et_kyc_accessibles() (+14 more)

### Community 43 - "api.js"
Cohesion: 0.08
Nodes (30): seConnecter(), AuthContext, AuthProvider(), choisirBoutique(), connexion(), deconnexion(), ouvrirSession(), MOTIF_DECONNEXION_KEY (+22 more)

### Community 44 - "chiffrement_flux.py"
Cohesion: 0.08
Nodes (9): _aad(), _deriver(), ErreurChiffrement, LecteurChiffre, lire_entete(), ouvrir_cle(), PhraseIncorrecte, valider_phrase() (+1 more)

### Community 45 - "support_sawali.py"
Cohesion: 0.10
Nodes (16): appeler_sawali(), AudioEntree, cle(), configure(), emetteur(), envoyer(), etat(), fichier() (+8 more)

### Community 46 - "test_espace_client.py"
Cohesion: 0.10
Nodes (24): lire_jeton_document(), _code(), _connecter(), _facture_validee(), _jeton_qr(), _proforma(), test_code_expire_et_usage_unique(), test_code_faux_puis_cinq_essais() (+16 more)

### Community 47 - "plateforme.py"
Cohesion: 0.09
Nodes (19): BoutiqueCreation, BoutiqueMaj, _code_marchand_unique(), DecisionKyc, enregistrer_boutique(), enregistrer_options(), _etat_options(), IdentifiantsDg (+11 more)

### Community 48 - "signal_connexion.py"
Cohesion: 0.10
Nodes (16): actif(), construire_corps(), envoyer(), est_robot(), ip_reelle(), maintenant_iso(), planifier(), _purger() (+8 more)

### Community 49 - "Sauvegardes.jsx"
Cohesion: 0.11
Nodes (29): ChampMotDePasse(), Oeil(), OeilBarre(), ChangerMotDePasse(), valider(), tailleLisible(), SauvegardeGenerale(), restaurer() (+21 more)

### Community 50 - "config_email()"
Cohesion: 0.08
Nodes (17): cle_env(), config_email(), config_env(), config_prete(), config_smtp(), email_pret(), fournisseur_choisi(), hote_zeptomail() (+9 more)

### Community 51 - "test_identifiants.py"
Cohesion: 0.18
Nodes (25): lire_identifiant(), _adresse_ip(), connexion(), creer_membre(), ip(), mot_de_passe_dans(), numero_unique(), test_administrateur_modifie_et_renvoie_les_identifiants_du_dg() (+17 more)

### Community 52 - "usage_connexions.py"
Cohesion: 0.10
Nodes (17): couleur_presence(), presence_sessions(), _abonnements_boutiques(), Autorisation, autoriser(), Blocage, blocages_en_cours(), connexions() (+9 more)

### Community 53 - "routes/catalogue_public.py"
Cohesion: 0.11
Nodes (18): rechercher_fiche(), creer(), DemandeRecherche, envoyer_photo(), etat_publication(), fiche_publique(), importer_photo(), lire() (+10 more)

### Community 54 - "presence_sawali.py"
Cohesion: 0.11
Nodes (14): boucle_presence(), construire_signal(), entetes(), envoyer_signal(), format_iso_utc(), lire_date_deploiement(), lire_version(), nom_machine() (+6 more)

### Community 55 - "lire_date_heure()"
Cohesion: 0.09
Nodes (10): ArretCaisse, Cheque, EnvoiCaisse, lire_date_heure(), Operation, Periode, _sans_telephone(), _Strict (+2 more)

### Community 56 - "test_options_sidebar.py"
Cohesion: 0.10
Nodes (19): option_active(), options_effectives(), options_par_defaut(), options_requises(), verifier_requete(), _options(), _regler(), test_boutique_existante_sans_champ_tout_active() (+11 more)

### Community 57 - "test_metier.py"
Cohesion: 0.09
Nodes (12): _facture(), stock(), test_annulation_reintegre_le_stock(), test_dossier_maintenance_complet(), test_paiement_pawapay_applique(), test_prix_ttc_par_defaut(), test_reglements(), test_sortie_manuelle_limitee_au_stock() (+4 more)

### Community 58 - "storage.py"
Cohesion: 0.11
Nodes (18): image_piece(), _garder_prive(), telecharger_sauvegarde_privee(), chemin_local_prive(), _dossier_prive(), _enregistrer(), enregistrer_fichier_catalogue(), enregistrer_prive() (+10 more)

### Community 59 - "routes/transmission_wa.py"
Cohesion: 0.11
Nodes (15): enregistrer_waba(), etat(), _fiche(), lire_waba(), recevoir_retour(), retours(), supprimer_waba(), tester() (+7 more)

### Community 60 - "test_maintenance_equipements.py"
Cohesion: 0.11
Nodes (17): _activer(), atelier(), _brancher_liluvine(), _brancher_whatsapp(), _capturer(), faux_post(), _capturer_tout(), _Reponse (+9 more)

### Community 61 - "Produit.jsx"
Cohesion: 0.16
Nodes (20): BoutonAppelWa(), numeroWhatsApp(), ajouterAuPanier(), changerQuantite(), cle(), ecrire(), lirePanier(), viderPanier() (+12 more)

### Community 62 - "routes/cycle_vie.py"
Cohesion: 0.11
Nodes (17): journal(), reserver_jour(), journal(), declencher(), etat(), executer(), _executer_du_jour(), Execution (+9 more)

### Community 63 - "export_boutique.py"
Cohesion: 0.15
Nodes (15): _base(), collections_de(), compter(), _compter_lignes(), _documents(), ErreurArchive, exporter(), _filtre() (+7 more)

### Community 64 - "test_jauge_cluster.py"
Cohesion: 0.09
Nodes (11): mesurer(), niveau(), _reel(), synthese(), jauge(), _Base, _Client, test_couleurs_aux_seuils_de_sawali() (+3 more)

### Community 65 - "backend/secteurs.py"
Cohesion: 0.11
Nodes (12): _appliquer_secteur(), _champ(), code_de_boutique(), codes_catalogue_telecom(), filtre_boutiques_telecom(), infos_boutique(), lire_secteur(), normaliser() (+4 more)

### Community 66 - "test_sauvegarde_auto.py"
Cohesion: 0.08
Nodes (10): a_conserver(), auto(), FauxR2, test_alerte_au_dela_de_26_heures(), test_date_des_dernieres_sauvegardes(), test_desactivee_sans_phrase(), test_jeton_obligatoire(), test_journee_en_echec_relancable() (+2 more)

### Community 67 - "test_fournisseurs_email.py"
Cohesion: 0.11
Nodes (12): api(), _envoyer(), FausseReponse, _plateforme_brevo(), test_ancienne_boutique_smtp(), test_boutique_propre_service(), test_boutique_service_plateforme(), test_erreur_fournisseur_remontee() (+4 more)

### Community 68 - "ip_client()"
Cohesion: 0.13
Nodes (12): appareil_id(), controler(), _correspond(), ip_client(), journaliser(), poser_cookie_appareil(), verdict(), login() (+4 more)

### Community 69 - "routes/secteurs.py"
Cohesion: 0.12
Nodes (11): _avec_compteur(), ChampSecteur, creer(), lister(), modifier(), _nettoyer(), SecteurCreation, secteurs_actifs() (+3 more)

### Community 70 - "test_signal_connexion.py"
Cohesion: 0.10
Nodes (10): _executer(), reglages(), _requete(), test_connexion_signalee_au_login(), test_envoi_signe(), repondre(), test_rien_si_non_configure(), test_sawali_injoignable_sans_exception() (+2 more)

### Community 71 - "test_transfert_donnees.py"
Cohesion: 0.16
Nodes (15): _attendre(), bases(), _demarrage_neuf(), _documents(), _executer(), _exporter(), _importer(), _remplir_source() (+7 more)

### Community 72 - "acces_boutique.py"
Cohesion: 0.14
Nodes (12): description_appareil(), regles(), valider_regle(), ajouter(), DepuisJournal, _enregistrer(), journal(), lire() (+4 more)

### Community 73 - "backend/parrainage.py"
Cohesion: 0.12
Nodes (13): bonus_unitaire(), confirmer(), deduction_possible(), enregistrer_invitation(), filleuls(), liberer(), liberer_reservations_abandonnees(), mouvements() (+5 more)

### Community 74 - "test_cycle_vie.py"
Cohesion: 0.29
Nodes (20): actions_de(), _archiver(), compter(), dg_email(), executer(), fiche(), fixer_echeance(), test_archive_verifiee_puis_suppression() (+12 more)

### Community 75 - "package.json"
Cohesion: 0.11
Nodes (17): devDependencies, autoprefixer@^10.5.4, oxlint@^1.79.0, postcss@^8.5.26, tailwindcss@^3.4.19, vite@^8.2.2, @vitejs/plugin-react@^6.1.0, name (+9 more)

### Community 76 - "json"
Cohesion: 0.16
Nodes (9): restaurer(), chiffrer(), _cle(), creer_archive(), dechiffrer(), _ecrire_liste(), generer_cle(), nom_fichier() (+1 more)

### Community 77 - "tiers.py"
Cohesion: 0.17
Nodes (14): _client_doc(), ClientSaisie, creer_client(), creer_fournisseur(), _date_consentement(), FournisseurSaisie, lire_client(), lister_clients() (+6 more)

### Community 78 - "gestion/MaintenanceEquipements.jsx"
Cohesion: 0.21
Nodes (18): EnvoiWhatsApp(), Facturer(), MaintenanceActions(), Photos(), baseApi(), ETATS, lienImpression(), materiel() (+10 more)

### Community 79 - "time"
Cohesion: 0.13
Nodes (8): page_de_contacts(), signature_valide(), signer(), tous_les_contacts(), main(), _entetes(), test_personnel_des_boutiques_seulement(), test_refus_sans_cle_ou_signature()

### Community 80 - "test_caisse_aizenta.py"
Cohesion: 0.21
Nodes (13): _envoi(), _op(), _poster(), test_cloisonnement_entre_boutiques(), test_exemple_de_la_documentation(), test_idempotence_et_remplacer_periode(), test_jeton_valide_invalide_ou_autre_boutique(), test_journal_des_receptions() (+5 more)

### Community 81 - "test_tiktok.py"
Cohesion: 0.11
Nodes (8): _connecter(), _png(), test_cloisonnement_entre_boutiques(), test_connexion_publication_et_statut(), test_photo_convertie_en_jpeg_1080(), tiktok_simule(), telecharger(), photo_pour_tiktok()

### Community 82 - "DocumentEditeur()"
Cohesion: 0.19
Nodes (17): DocumentEditeur(), charger(), construirePayload(), enregistrer(), executer(), remplir(), verifier(), arrondi() (+9 more)

### Community 83 - "services"
Cohesion: 0.09
Nodes (21): fromGroup, generateValue, key, sync, value, destination, source, type (+13 more)

### Community 84 - "adLyn : plateforme SaaS multi-boutiques "
Cohesion: 0.11
Nodes (21): Caisse Aizenta : contrat d'echange Loois vers adLyn (v1), Convention des montants : entree positive, sortie negative, Ecran Caisse Aizenta du back-office, Idempotence et remplacer_periode, Tables Aizenta RèglementCaisse et TypePaiementCaisse, Webhook POST /api/webhooks/caisse-aizenta (jeton par boutique), Abonnements SaaS adLyn (essai 14 jours, formules, suspension manuelle), adLyn : plateforme SaaS multi-boutiques de telephonie (+13 more)

### Community 85 - "kyc.py"
Cohesion: 0.13
Nodes (11): ajouter_piece(), boutique_ou_404(), kyc_public(), ouvrir_piece(), retirer_piece(), revue_requise(), ajouter_justificatif(), decider_kyc() (+3 more)

### Community 86 - "pytest"
Cohesion: 0.12
Nodes (10): lignes_attributs(), _creer_boutique(), _login(), test_attributs_sur_la_vitrine_publique(), test_auth_me_contient_le_vocabulaire(), test_boutique_telecom_inchangee(), test_creation_boutique_pret_a_porter(), test_creation_boutique_telecom_par_defaut() (+2 more)

### Community 87 - "conftest.py"
Cohesion: 0.12
Nodes (11): notifier_en_fond(), _run(), boutique_equipee(), client(), connecter_membre(), _connecter_membre(), nouvelle_boutique(), _creer() (+3 more)

### Community 89 - "test_abonnements.py"
Cohesion: 0.16
Nodes (11): ajouter_mois(), etat(), fixer_echeance(), test_calcul_des_mois(), test_essai_de_14_jours(), test_formules(), test_paiement_en_ligne_applique_une_seule_fois(), test_paiement_formule_inconnue() (+3 more)

### Community 90 - "backend/caisse_aizenta.py"
Cohesion: 0.15
Nodes (12): _arrondi(), aujourd_hui(), borner_periode(), calculer_situation(), est_fond(), ventiler(), derniere_reception(), exporter_csv() (+4 more)

### Community 91 - "routes/caisse_aizenta.py"
Cohesion: 0.18
Nodes (12): filtrer(), infos_jeton(), _boutique_ou_404(), etat_boutique(), exporter(), generer_jeton(), journal(), operations() (+4 more)

### Community 92 - "carrousel.py"
Cohesion: 0.13
Nodes (8): carrousel_configure(), Campagne, campagnes(), destinataires(), envoyer(), etat(), _executer(), produits()

### Community 93 - "MaintenancePlateforme.jsx"
Cohesion: 0.25
Nodes (18): AlertePersonnel(), AvisMaintenance(), BandeauSuperAdmin(), agir(), Decompte(), EcranVerrouille(), SurveillanceMaintenance(), dureeLisible() (+10 more)

### Community 94 - "dechiffrer()"
Cohesion: 0.11
Nodes (7): chiffrer(), _cle_chiffrement(), dechiffrer(), cle_api_boutique(), test_ancien_document_smtp(), test_plateforme_brevo_puis_zeptomail(), test_reglage_smtp()

### Community 95 - "SupportSawali.jsx"
Cohesion: 0.22
Nodes (17): BarrePictos(), EMOJIS, IcoCapture(), IcoEmoji(), IcoMicro(), Icone(), IcoPhoto(), IcoStop() (+9 more)

### Community 96 - "test_webhook_connexion.py"
Cohesion: 0.23
Nodes (11): signature_attendue(), demande(), envoyer(), mot_de_passe_recu(), test_renvoi_des_identifiants(), test_webhook_anti_plaisantins(), test_webhook_creation_validation_et_connexion(), test_webhook_ferme_sans_secret() (+3 more)

### Community 97 - "demander_nouvelle_photo()"
Cohesion: 0.14
Nodes (9): demander_nouvelle_photo(), _dg_et_numero(), _message_bienvenue(), _message_nouvelle_photo(), _message_refus(), _nom_admin(), _planifier(), refuser() (+1 more)

### Community 98 - "creer_boutiques_internes.py"
Cohesion: 0.24
Nodes (7): Api, ascii_min(), creer(), main(), prix(), remplir(), telephone()

### Community 99 - "mots()"
Cohesion: 0.13
Nodes (8): _apparier(), comparer_noms(), identite_declaree(), lecture_securisee(), masquer_numero(), mots(), similarite(), test_regle_de_concordance()

### Community 100 - "reversements.py"
Cohesion: 0.18
Nodes (8): a_reverser(), annuler(), boutiques(), creer(), lister(), mes_reversements(), NouveauReversement, _situation()

### Community 101 - "test_parrainage.py"
Cohesion: 0.21
Nodes (10): _demande(), _ouvrir_filleuls(), parrain(), _solde(), test_abonnement_paye_entierement_par_les_bonus(), test_garde_fous(), test_invitation_et_bonus_a_l_ouverture(), test_limite_par_parrain() (+2 more)

### Community 102 - "recevoir_caisse()"
Cohesion: 0.13
Nodes (6): enregistrer_envoi(), erreurs_lisibles(), hacher_jeton(), journaliser_reception(), recevoir_caisse(), _refuser()

### Community 103 - "_enregistrer()"
Cohesion: 0.18
Nodes (8): journaliser_reglage(), _enregistrer(), enregistrer_email(), enregistrer_kyc_ia(), enregistrer_smtp(), ReglagesEmail, ReglagesKycIa, ReglagesSmtp

### Community 104 - "test_resend.py"
Cohesion: 0.15
Nodes (3): FausseReponse, resend(), test_echec_resend_rapporte()

### Community 105 - "post"
Cohesion: 0.18
Nodes (7): DemandePhoto, nouvelle_photo_kyc(), refuser_kyc(), RefusKyc, relancer_kyc_ia(), valider_boutique(), valider_identite_kyc()

### Community 106 - "base64"
Cohesion: 0.18
Nodes (5): test_justificatifs_prives(), test_cle_de_chiffrement(), test_historique_des_paiements(), test_nuit_sans_drive_ni_smtp(), test_sauvegarde_et_restauration()

### Community 107 - "manifest.json"
Cohesion: 0.14
Nodes (13): background_color, categories, description, display, icons, id, lang, name (+5 more)

### Community 108 - "test_relais_signe()"
Cohesion: 0.15
Nodes (6): _executer(), test_erreurs_lisibles(), test_pictos_fichier_transcription_media(), test_relais_signe(), repondre(), test_routes_gerant_identite_boutique()

### Community 111 - "envoyer_message()"
Cohesion: 0.17
Nodes (7): envoyer_identifiants_provisoires(), envoyer_message(), identifiant_principal(), _resultat(), _whatsapp(), test_modele_whatsapp_authentication(), faux_post()

### Community 112 - "kyc_dg.py"
Cohesion: 0.30
Nodes (8): composer(), _depuis(), _dernier_envoi(), _dg(), envoyer_rappels(), etat_kyc(), lister(), kyc_vide()

### Community 113 - "test_carrousel.py"
Cohesion: 0.29
Nodes (8): _brancher_whatsapp(), _capturer(), faux_post(), _Ok, _preparer(), test_boutique_de_demonstration_n_envoie_rien(), test_envoi_carrousel_aux_clients_consentants(), test_service_inactif_sans_whatsapp()

### Community 115 - "test_fermer_sessions.py"
Cohesion: 0.30
Nodes (8): _connexion(), _journal(), _membre(), test_autres_appareils_garde_la_session_courante(), test_dg_ferme_les_sessions_d_un_membre(), test_dg_ne_vise_pas_un_membre_d_une_autre_boutique_ni_lui_meme(), test_non_dg_refuse(), test_super_admin_ferme_un_compte_puis_toute_la_boutique()

### Community 116 - "test_partage_liens.py"
Cohesion: 0.29
Nodes (8): _maj_boutique(), _produit(), test_boutique_non_validee(), test_compteur_des_ouvertures(), test_echappement_html(), test_lien_et_message_du_personnel(), test_page_produit_titre_prix_image(), test_produit_inexistant_ou_masque_redirige_vers_la_vitrine()

### Community 117 - "ListePaiements.jsx"
Cohesion: 0.26
Nodes (10): ListePaiements(), montantBarre(), Objet(), StatutPaiement(), bornesPeriode(), CANAUX, COULEURS_STATUTS, isoLocal() (+2 more)

### Community 118 - "telecharger()"
Cohesion: 0.20
Nodes (5): etat(), suivre(), telecharger(), fichier_export(), lire_tache()

### Community 119 - "test_kyc_dg.py"
Cohesion: 0.27
Nodes (6): lignes(), regler_kyc(), test_echec_d_envoi_ne_bloque_pas_24h(), test_liste_des_dg_au_kyc_pas_a_jour(), test_rappel_selectif_limite_24h_et_journal(), whatsapp()

### Community 120 - "_demarrer()"
Cohesion: 0.31
Nodes (5): declencher(), _demarrer(), lancer(), noter_desactivee(), verifier_jeton()

### Community 122 - "dependencies"
Cohesion: 0.22
Nodes (9): dependencies, axios@^1.20.0, html5-qrcode@^2.3.8, qrcode@^1.5.4, react@^19.2.8, react-router-dom@^7.18.3, axios, html5-qrcode (+1 more)

### Community 123 - "defilementTableaux.js"
Cohesion: 0.39
Nodes (8): appliquer(), appliquerATous(), compterLignes(), conteneurDeDefilement(), fondEntete(), hauteurMax(), installerDefilementTableaux(), LIGNES_MAX

### Community 124 - "version.js"
Cohesion: 0.25
Nodes (8): COMMIT, DATE_COMPILATION, dateDeploiement(), libelleVersion(), LOT, TEXTE_VERSION, TEXTE_VERSION_DETAILLE, VERSION

### Community 126 - "main.jsx"
Cohesion: 0.39
Nodes (5): champEligible(), ecrireValeur(), installerValeurParDefaut(), reprendreDefaut(), TYPES_TEXTE

### Community 127 - "PriseSelfie()"
Cohesion: 0.32
Nodes (8): surFace(), surSelfie(), preparerPhoto(), PriseSelfie(), arreter(), ouvrirCamera(), prendrePhoto(), versJpeg()

### Community 128 - "lire_piece()"
Cohesion: 0.29
Nodes (3): _bloc_fichier(), IAIndisponible, lire_piece()

### Community 130 - "nombre_en_lettres()"
Cohesion: 0.33
Nodes (5): test_montant_en_lettres(), _moins_de_100(), _moins_de_1000(), montant_en_lettres(), nombre_en_lettres()

### Community 131 - "ImageAnnotator.jsx"
Cohesion: 0.33
Nodes (6): react-dom@^19.2.8, COLORS, drawShape(), ImageAnnotator(), TOOLS, react-dom

### Community 132 - "ResultatLiluvine.jsx"
Cohesion: 0.38
Nodes (6): AVIS, Avis(), CHAMPS, DECISIONS, Indicateur(), ResultatLiluvine()

### Community 133 - "initialiser()"
Cohesion: 0.33
Nodes (4): initialiser(), migrer_boutiques(), test_migration_des_boutiques_existantes_vers_telecom(), test_secteurs_initialises_au_demarrage()

### Community 135 - "Regles permanentes du proprietaire (adLy"
Cohesion: 0.33
Nodes (6): Regle : e-mail automatique apres livraison (adLyn), Regle 22 : oeil sur saisie secrete (adLyn), Regle 7 : chargement des pages et gros calculs (adLyn), Regle 9 : outils en interface graphique (adLyn), Regles permanentes du proprietaire (adLyn), Regles 1 et 2 : version et lot (adLyn)

### Community 136 - "index_identifiants()"
Cohesion: 0.50
Nodes (3): index_identifiants(), test_ancien_index_email_remplace_au_demarrage(), scenario()

### Community 138 - "test_acces.py"
Cohesion: 0.60
Nodes (3): _login(), test_journal_et_interdiction(), test_liste_blanche_et_protection_du_dg()

### Community 141 - "scripts"
Cohesion: 0.40
Nodes (5): scripts, build, dev, lint, preview

### Community 146 - "test_google_drive_envoi()"
Cohesion: 0.67
Nodes (3): test_google_drive_envoi(), repondre(), scenario()

## Knowledge Gaps
- **18 isolated node(s):** `adLyn en application Android (APK) avec PWABuilder`, `Regles 1 et 2 : version et lot (adLyn)`, `Regle 7 : chargement des pages et gros calculs (adLyn)`, `Regle 9 : outils en interface graphique (adLyn)`, `Regle : e-mail automatique apres livraison (adLyn)` (+13 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 1523 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **25 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `get_settings()` connect `get_settings()` to `lire_piece()`, `maintenance_equipements.py`, `backend/abonnements.py`, `espace_client.py`, `partage.py`, `backend/sessions_actives.py`, `boutique.py`, `test_kyc_selfie.py`, `catalogue.py`, `db.py`, `now_iso()`, `backend/identifiants.py`, `test_stats_du_jour.py`, `asyncio`, `envois_plateforme.py`, `TenantDB`, `test_transmission_wa.py`, `sms.py`, `backend/auth.py`, `backend/tiktok.py`, `paiements.py`, `backend/sauvegarde_auto.py`, `new_id()`, `backend/abonnement_grace.py`, `backend/transmission_wa.py`, `backend/cycle_vie.py`, `kyc_ia.py`, `routes/parrainage.py`, `confirmer_inscription()`, `pispi_connecteur.py`, `support_sawali.py`, `test_espace_client.py`, `plateforme.py`, `signal_connexion.py`, `config_email()`, `test_identifiants.py`, `routes/catalogue_public.py`, `storage.py`, `routes/transmission_wa.py`, `test_maintenance_equipements.py`, `export_boutique.py`, `test_jauge_cluster.py`, `test_sauvegarde_auto.py`, `test_fournisseurs_email.py`, `ip_client()`, `test_signal_connexion.py`, `backend/parrainage.py`, `test_cycle_vie.py`, `json`, `test_tiktok.py`, `routes/caisse_aizenta.py`, `carrousel.py`, `dechiffrer()`, `test_webhook_connexion.py`, `demander_nouvelle_photo()`, `test_parrainage.py`, `recevoir_caisse()`, `test_resend.py`, `GoogleDrive`, `envoyer_message()`, `kyc_dg.py`, `test_carrousel.py`, `FauxR2`, `_demarrer()`?**
  _High betweenness centrality (0.114) - this node is a cross-community bridge._
- **Are the 159 inferred relationships involving `Contexte` (e.g. with `TenantDB` and `mon_abonnement()`) actually correct?**
  _`Contexte` has 159 INFERRED edges - model-reasoned connections that need verification._
- **What connects `adLyn en application Android (APK) avec PWABuilder`, `Regles 1 et 2 : version et lot (adLyn)`, `Regle 7 : chargement des pages et gros calculs (adLyn)` to the rest of the system?**
  _18 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `App.jsx` be split into smaller, more focused modules?**
  _Cohesion score 0.04933458798225568 - nodes in this community are weakly interconnected._
- **Why does `now_iso()` connect `now_iso()` to `maintenance_equipements.py`, `backend/abonnements.py`, `espace_client.py`, `partage.py`, `initialiser()`, `boutique.py`, `catalogue.py`, `db.py`, `backend/identifiants.py`, `documents.py`, `utils.py`, `get_settings()`, `asyncio`, `envois_plateforme.py`, `TenantDB`, `sms.py`, `backend/auth.py`, `backend/tiktok.py`, `Contexte`, `paiements.py`, `backend/sauvegarde_auto.py`, `new_id()`, `backend/abonnement_grace.py`, `backend/transmission_wa.py`, `backend/cycle_vie.py`, `kyc_ia.py`, `routes/parrainage.py`, `confirmer_inscription()`, `plateforme.py`, `routes/catalogue_public.py`, `routes/transmission_wa.py`, `routes/cycle_vie.py`, `backend/secteurs.py`, `ip_client()`, `routes/secteurs.py`, `acces_boutique.py`, `backend/parrainage.py`, `json`, `tiers.py`, `kyc.py`, `backend/caisse_aizenta.py`, `carrousel.py`, `demander_nouvelle_photo()`, `reversements.py`, `recevoir_caisse()`, `_enregistrer()`, `kyc_dg.py`, `_demarrer()`?**
  _High betweenness centrality (0.070) - this node is a cross-community bridge._
- **Should `messageErreur()` be split into smaller, more focused modules?**
  _Cohesion score 0.025910364145658265 - nodes in this community are weakly interconnected._
- **Why does `new_id()` connect `new_id()` to `maintenance_equipements.py`, `backend/abonnements.py`, `espace_client.py`, `boutique.py`, `catalogue.py`, `db.py`, `backend/maintenance_plateforme.py`, `now_iso()`, `backend/identifiants.py`, `documents.py`, `test_stats_du_jour.py`, `utils.py`, `get_settings()`, `asyncio`, `envois_plateforme.py`, `TenantDB`, `sms.py`, `backend/tiktok.py`, `Contexte`, `paiements.py`, `blocages_acces.py`, `backend/sauvegarde_auto.py`, `backend/abonnement_grace.py`, `backend/transmission_wa.py`, `backend/cycle_vie.py`, `kyc_ia.py`, `routes/parrainage.py`, `plateforme.py`, `routes/catalogue_public.py`, `storage.py`, `ip_client()`, `acces_boutique.py`, `backend/parrainage.py`, `json`, `tiers.py`, `kyc.py`, `backend/caisse_aizenta.py`, `carrousel.py`, `demander_nouvelle_photo()`, `reversements.py`, `recevoir_caisse()`, `_enregistrer()`, `kyc_dg.py`?**
  _High betweenness centrality (0.030) - this node is a cross-community bridge._