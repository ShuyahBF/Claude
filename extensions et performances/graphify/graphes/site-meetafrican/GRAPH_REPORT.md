# Graph Report - site-meetafrican  (2026-11-28)

## Corpus Check
- 304 files · ~229,674 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 6 file(s) not represented in the graph (top: (none) 2, .example 2, .ttf 1)

## Summary
- 2890 nodes · 7416 edges · 126 communities (105 shown, 21 thin omitted)
- Extraction: 98% EXTRACTED · 2% INFERRED · 0% AMBIGUOUS · INFERRED: 160 edges (avg confidence: 0.88)
- Token cost: 0 input · 0 output

## Community Hubs (Navigation)
- App.jsx
- UserProfile.jsx
- db.py
- backend/maintenance_plateforme.py
- test_sessions_inactivite.py
- backend/transfert_donnees.py
- backend/cycle_vie.py
- chiffrement_flux.py
- asyncio
- videos.py
- profiles.py
- chat.py
- test_transmission_wa.py
- backend/transmission_wa.py
- media_migration.py
- activity.py
- api.js
- models.py
- payments_pawapay.py
- extractErrorMessage()
- admin.py
- suivi.js
- photos.py
- inactivite.py
- react
- phone_verification.py
- TransfertDonnees.jsx
- get_settings()
- useAuth()
- support_sawali.py
- current_ip()
- BaseModel
- Regles permanentes du proprietaire (Shuy
- mode_invisible.py
- test_data.py
- test_lot_77_jauge_cluster.py
- httpx
- stats_sawali.py
- test_transfert_donnees.py
- AccountSettings.jsx
- test_features.py
- backend/abonnement_grace.py
- community.py
- uuid
- time
- vidal.py
- test_usage_connexions.py
- MaintenancePlateforme.jsx
- services
- test_photo_bande.py
- liluvine_retour()
- video_processing.py
- SupportSawali.jsx
- image_processing.py
- routes/transfert_donnees.py
- test_signal_connexions_sawali.py
- devDependencies
- vidal_client.py
- server.py
- envoi_email.py
- test_support_sawali.py
- version_plateforme.py
- connexions()
- face_blur.py
- json
- ChannelHub
- _now_dt()
- test_envoi_email.py
- Installer.jsx
- ndarray
- account_extras.py
- envoyer_journalise()
- partage_facebook.py
- ratings.py
- vidal_sync.py
- ai_moderation.py
- finaliser()
- tracking.py
- submit_verification()
- log_activity()
- test_tiktok_login.py
- stats.py
- manifest.json
- usage_connexions.py
- test_avertissement_cycle_vie_par_email_u
- test_admin_password_reset_switch()
- AdminSettings.jsx
- beAuthentik / MeetAfrican (site de renco
- nettoyer_nom()
- subscriptions.py
- _publish_ready()
- package.json
- envoyer()
- test_me_suivre_securite.py
- render_face_blurred_video()
- DepotLocal
- test_webhook_is_verified_with_pawapay_be
- defilementTableaux.js
- envois_simules()
- DepotR2
- conftest.py
- test_support_sawali_pictos.py
- version.js
- PrefixedDatabase
- rouvrir()
- test()
- .oxlintrc.json
- valeurParDefaut.js
- Abonnements, sessions et sauvegardes (sp
- Settings
- SessionStart
- etat()
- scripts
- PWABuilder
- regler_grace()
- test_group_photo_rejected_but_sent_to_hu
- delete_comment()
- test_payment_page_shows_beauthentik_bran
- test_phone_and_whatsapp_otp_verification
- test_payment_return_url_always_on_public
- Credits photo hero-couple.jpg (NCI, doma
- Gabarit React + Vite (Oxlint)

## God Nodes (most connected - your core abstractions)
1. `get_settings()` - 121 edges
2. `react` - 92 edges
3. `extractErrorMessage()` - 81 edges
4. `apiClient` - 72 edges
5. `useAuth()` - 64 edges
6. `App()` - 62 edges
7. `current_ip()` - 59 edges
8. `react-router-dom` - 54 edges
9. `formatDateTime()` - 41 edges
10. `log_activity()` - 33 edges

## Surprising Connections (you probably didn't know these)
- `beAuthentik / MeetAfrican (site de rencontre africain)` --references--> `Charte graphique MeetAfrican (Stitch AI)`  [EXTRACTED]
  README.md → design/DESIGN_SYSTEM.md
- `remplir()` --calls--> `hash_password()`  [EXTRACTED]
  backend/tests/test_transfert_donnees.py → backend/auth.py
- `test_ancien_jeton_sans_sid_reste_valable_et_apparait()` --calls--> `create_access_token()`  [EXTRACTED]
  backend/tests/test_sessions_inactivite.py → backend/auth.py
- `_require_proxy_secret()` --calls--> `get_settings()`  [EXTRACTED]
  backend/routes/vidal.py → backend/config.py
- `test_jeton_porte_un_identifiant_de_session()` --calls--> `get_settings()`  [EXTRACTED]
  backend/tests/test_sessions_inactivite.py → backend/config.py

## Import Cycles
- None detected.

## Hyperedges (group relationships)
- **Chaine VIDAL : client avec cache/quota, secret proxy, fiche produit** — site_meetafrican_portage_vidal_client_cache_quota, site_meetafrican_portage_vidal_proxy_secret, site_meetafrican_portage_fiche_produit_vidal [EXTRACTED 0.95]
- **Chaine VIDAL : client avec cache/quota, secret proxy, fiche produit** — site_meetafrican_portage_vidal_client_cache_quota, site_meetafrican_portage_vidal_proxy_secret, site_meetafrican_portage_fiche_produit_vidal [EXTRACTED 0.95]

## Communities (126 total, 21 thin omitted)

### Community 0 - "App.jsx"
Cohesion: 0.05
Nodes (66): App(), Protected(), AdminRoute(), BandeauAbonnement(), PAYMENT_METHODS, PaymentMethods(), PaymentReturnBanner(), ProtectedRoute() (+58 more)

### Community 1 - "UserProfile.jsx"
Cohesion: 0.06
Nodes (65): BottomNav(), LEFT, RIGHT, BottomSheet(), CommentsSheet(), QUICK_REACTIONS, CREATE_ACTIONS, CreateSheet() (+57 more)

### Community 2 - "db.py"
Cohesion: 0.05
Nodes (19): create_access_token(), get_current_admin(), get_current_super_admin(), get_current_user(), _touch_last_seen(), journal(), IdentityVerification, _matching_user_ids() (+11 more)

### Community 3 - "backend/maintenance_plateforme.py"
Cohesion: 0.05
Nodes (47): annoncer(), annuler(), _auteur(), calendrier(), controler_session(), _date(), est_exempte(), etat_public() (+39 more)

### Community 4 - "test_sessions_inactivite.py"
Cohesion: 0.05
Nodes (48): marquer(), modifier(), _valider(), vider_cache(), has_active_subscription(), list_pending_proofs(), list_plans(), my_subscription() (+40 more)

### Community 5 - "backend/transfert_donnees.py"
Cohesion: 0.07
Nodes (39): verify_password(), test_index_texte_reconstruit_depuis_weights(), apres_telechargement(), au_demarrage(), base_brute(), _boucle(), collections_du_projet(), definition_vers_index() (+31 more)

### Community 6 - "backend/cycle_vie.py"
Cohesion: 0.08
Nodes (34): archiver_et_supprimer(), _avertir(), controler_suspendu(), _date(), _debut_cycle(), est_suspendu(), _etape(), etat_admin() (+26 more)

### Community 7 - "chiffrement_flux.py"
Cohesion: 0.06
Nodes (16): _aad(), cle_signature_serveur(), _deriver(), EcrivainChiffre, ErreurChiffrement, LecteurChiffre, lire_entete(), ouvrir_cle() (+8 more)

### Community 8 - "asyncio"
Cohesion: 0.07
Nodes (29): rouvrir(), declencher(), derniere(), etat(), lancer(), Restauration, restaurer(), a_conserver() (+21 more)

### Community 9 - "videos.py"
Cohesion: 0.08
Nodes (32): _is_online(), VerificationStatus, VideoAccessStatus, VideoComment, VideoStatus, AccessDecision, add_comment(), admin_list_videos() (+24 more)

### Community 10 - "profiles.py"
Cohesion: 0.07
Nodes (26): Conversation, Match, Swipe, to_user_public(), UserPublic, me(), discover(), list_matches() (+18 more)

### Community 11 - "chat.py"
Cohesion: 0.07
Nodes (24): decode_access_payload(), Message, conversation_channel(), RateLimiter, user_settings(), _broadcast_presence(), conversation_ws(), _get_conversation_or_403() (+16 more)

### Community 12 - "test_transmission_wa.py"
Cohesion: 0.06
Nodes (37): send_whatsapp_code(), avec_waba(), _envoyer(), _erreur_meta(), liluvine(), _poster_retour(), sans_waba(), simulateur() (+29 more)

### Community 13 - "backend/transmission_wa.py"
Cohesion: 0.07
Nodes (21): _chiffres(), _client(), emetteur(), envoyer_code_liluvine(), _envoyer_liluvine(), _envoyer_waba(), envoyer_whatsapp(), _erreur_meta() (+13 more)

### Community 14 - "media_migration.py"
Cohesion: 0.08
Nodes (24): _boucle(), _download(), migrate_all(), migrate_one_photo(), migrate_one_video(), migration_loop(), _remember_if_test(), _style_masque() (+16 more)

### Community 15 - "activity.py"
Cohesion: 0.07
Nodes (17): action_label(), ActivityLogMiddleware, ip_from_headers(), _now_dt(), decode_access_token(), corps_signal(), est_robot(), _lancer() (+9 more)

### Community 16 - "api.js"
Cohesion: 0.10
Nodes (33): AbonnementSessionsMembre(), STATUTS, DeconnexionInactivite(), API_BASE_URL, GENERIC_FRAMEWORK_MESSAGES, MOTIF_DECONNEXION_KEY, PAGE_ACCES_SUSPENDU, PREFIXES_SESSION_FERMEE (+25 more)

### Community 17 - "models.py"
Cohesion: 0.12
Nodes (20): hash_password(), AiDecision, ChildrenStatus, Gender, RelationshipGoal, Role, SubscriptionPlan, SwipeAction (+12 more)

### Community 18 - "payments_pawapay.py"
Cohesion: 0.12
Nodes (20): _active_token(), _apply_verified_status(), _base_url(), _branding(), create_payment_page(), create_wallet_recharge(), _currency_for_country(), _deposit_amount() (+12 more)

### Community 19 - "extractErrorMessage()"
Cohesion: 0.11
Nodes (30): GiftModal(), ModalShell(), PointsModal(), ActionButton(), ProfileCard(), TONE_CLASSES, Toast(), useToast() (+22 more)

### Community 20 - "admin.py"
Cohesion: 0.08
Nodes (21): ReferralPointsSettings, ReferralShare, SiteAppearance, add_moderator(), create_plan(), get_appearance_settings(), get_referral_points_settings(), list_all_plans() (+13 more)

### Community 21 - "suivi.js"
Cohesion: 0.12
Nodes (28): PageShell(), TrackingBeacon(), FOND, bipAlerte(), cleFile(), ecrireFile(), etatSignal(), exempterInactivite() (+20 more)

### Community 22 - "photos.py"
Cohesion: 0.10
Nodes (18): mask_version(), ModerationSettings, Photo, PhotoStatus, add_photo(), _count_faces(), decisions_ia_photos(), delete_photo() (+10 more)

### Community 23 - "inactivite.py"
Cohesion: 0.09
Nodes (24): avertissement(), delai_membre(), delai_plateforme(), delai_utilisateur(), plafond_membre(), reglage_membre(), resume(), valider() (+16 more)

### Community 24 - "react"
Cohesion: 0.13
Nodes (23): BoutonTikTok(), AFFICHAGE, EtatServeur(), InstallerApplication(), MentionVersion(), ERREURS_TIKTOK, Login(), DEFAULT_TAGS (+15 more)

### Community 25 - "phone_verification.py"
Cohesion: 0.12
Nodes (20): _sms(), orange_configured(), ovh_configured(), send_sms_code(), _send_sms_orange(), sms_configured(), whatsapp_configured(), get_sms_settings() (+12 more)

### Community 26 - "TransfertDonnees.jsx"
Cohesion: 0.16
Nodes (25): ChampMotDePasse(), AvertissementPhrase(), BarreProgression(), Champ(), dateHeure(), EXTENSION, Fenetre(), PHRASE_MIN (+17 more)

### Community 27 - "get_settings()"
Cohesion: 0.12
Nodes (18): get_settings(), config_tiktok(), configure(), demarrer(), echanger_code(), _etat(), _etat_valide(), lire_profil() (+10 more)

### Community 28 - "useAuth()"
Cohesion: 0.13
Nodes (23): dateHeure(), DerniereSauvegarde(), Barre(), Base(), JaugeCluster(), STYLES, useMesure(), CONFETTI (+15 more)

### Community 29 - "support_sawali.py"
Cohesion: 0.10
Nodes (17): appeler_sawali(), AudioEntree, cle(), configure(), creer_router(), envoyer(), etat(), fichier() (+9 more)

### Community 30 - "current_ip()"
Cohesion: 0.10
Nodes (18): current_ip(), _maintenant(), deconnexion(), fermer_ma_session(), fermer_mes_autres_sessions(), fermer_session_membre(), fermer_sessions_membre(), signaler_activite() (+10 more)

### Community 31 - "BaseModel"
Cohesion: 0.11
Nodes (18): Gift, GiftSent, HeartSent, PointsTransfer, Video, VideoAccessRequest, WalletTransaction, create_gift() (+10 more)

### Community 32 - "Regles permanentes du proprietaire (Shuy"
Cohesion: 0.08
Nodes (30): adLyn (ShuyahBF/telecom-boutique), ALBARKA (ShuyahBF/albarka-portal), beAuthentik (ShuyahBF/site-meetafrican), Regle : e-mail de compte rendu automatique apres toute livraison, Regle Livraison et deploiement (compte rendu e-mail), Regle 10 : listes finies = listes deroulantes, Regle 11 : fenetres modales dimensionnees, Regle 12 : outils differes et compte rendu e-mail (+22 more)

### Community 33 - "mode_invisible.py"
Cohesion: 0.12
Nodes (13): bonus_actif(), couper_si_expire(), _date(), date_fin_activation(), est_actif(), etat_membre(), formule_autorise(), maintenant() (+5 more)

### Community 34 - "test_data.py"
Cohesion: 0.14
Nodes (15): _generate(), generate_test_data(), GenerateRequest, _iso(), _job(), _launch(), _now_dt(), _purge() (+7 more)

### Community 35 - "test_lot_77_jauge_cluster.py"
Cohesion: 0.09
Nodes (11): mesurer(), niveau(), _reel(), synthese(), jauge(), _Base, _Client, test_couleurs_aux_seuils() (+3 more)

### Community 36 - "httpx"
Cohesion: 0.12
Nodes (11): boucle_presence(), corps_signal(), entetes(), envoyer_signal(), nom_machine(), presence_active(), version_deployee(), test_corps_signal_complet() (+3 more)

### Community 37 - "stats_sawali.py"
Cohesion: 0.13
Nodes (11): _calculer_valeurs(), _compter(), _faits_marquants(), _lire_date(), lire_periode(), PeriodeInvalide, _plage(), _pluriel() (+3 more)

### Community 38 - "test_transfert_donnees.py"
Cohesion: 0.15
Nodes (17): admin(), _attendre(), _aucune_tache(), bases(), _documents(), _exporter(), _importer(), _nouvelle_base() (+9 more)

### Community 39 - "AccountSettings.jsx"
Cohesion: 0.17
Nodes (22): BipNouveauMessage(), abonnerNonLus(), abonnes, charger(), surVisibilite(), useUnreadCount(), bipNouveauMessage(), consommerCreditConversation() (+14 more)

### Community 40 - "test_features.py"
Cohesion: 0.11
Nodes (14): _admin_headers(), _matched_pair(), _swipe_like(), test_admin_timeline_and_member_file(), test_chat_typing_read_receipts_and_unread(), test_every_action_records_client_ip(), test_me_suivre_live_tracking(), test_moderators_team_and_staff_hidden() (+6 more)

### Community 41 - "backend/abonnement_grace.py"
Cohesion: 0.14
Nodes (13): _date(), etat(), historique(), journaliser(), maintenant(), premium_actif(), regler_grace(), renouveler_grace() (+5 more)

### Community 42 - "community.py"
Cohesion: 0.17
Nodes (18): admin_testimonials(), admin_tickets(), close_ticket(), create_testimonial(), create_ticket(), _msg(), my_testimonials(), my_tickets() (+10 more)

### Community 43 - "uuid"
Cohesion: 0.15
Nodes (11): autoriser(), bloquer(), couleur_presence(), _fermer_sessions(), journaliser_action(), journaliser_connexion(), lever(), lire_contact() (+3 more)

### Community 44 - "time"
Cohesion: 0.13
Nodes (9): page_de_contacts(), prenom(), signature_valide(), signer(), tous_les_contacts(), _entetes(), test_consentement_whatsapp_a_l_inscription(), test_membres_au_telephone_verifie_seulement_et_donnees_minimales() (+1 more)

### Community 45 - "vidal.py"
Cohesion: 0.12
Nodes (11): _cache_doc_to_result(), get_sync_config_route(), get_sync_log(), proxy_document(), _require_proxy_secret(), search_products(), SyncConfigUpdate, update_sync_config_route() (+3 more)

### Community 46 - "test_usage_connexions.py"
Cohesion: 0.21
Nodes (17): vider_cache(), _admin(), _connexion(), _email(), _est_suspendu(), _ip(), _jeton(), _nettoyer() (+9 more)

### Community 47 - "MaintenancePlateforme.jsx"
Cohesion: 0.23
Nodes (20): DeconnexionGenerale(), agir(), annoncer(), LIBELLES_ACTION, LIBELLES_PHASE, AlerteMembre(), AvisMaintenance(), BandeauAdministrateur() (+12 more)

### Community 48 - "services"
Cohesion: 0.09
Nodes (22): fromGroup, generateValue, key, sync, value, destination, source, type (+14 more)

### Community 49 - "test_photo_bande.py"
Cohesion: 0.10
Nodes (8): band_faces_in_photo(), _admin(), test_bande_aucun_visage(), test_l_ia_decide_l_admin_force_s_il_le_veut(), test_partage_facebook_candidats_et_publication(), test_piece_d_identite_super_admin_seulement(), test_polygone_bande_des_sourcils_au_dessus_du_menton(), test_version_du_masque_suit_le_style()

### Community 50 - "liluvine_retour()"
Cohesion: 0.10
Nodes (10): _cle_idempotence(), liluvine_retour(), _signaler_reponse(), actif(), envoyer(), _executer(), test_desactivable(), test_rien_si_non_configure() (+2 more)

### Community 51 - "video_processing.py"
Cohesion: 0.18
Nodes (9): _check(), ffmpeg_exe(), make_poster(), make_public_version(), probe_duration(), process_video(), ProcessedVideo, _run() (+1 more)

### Community 52 - "SupportSawali.jsx"
Cohesion: 0.19
Nodes (19): Patientez(), BarrePictos(), EMOJIS, IcoCapture(), IcoEmoji(), IcoMicro(), Icone(), IcoPhoto() (+11 more)

### Community 53 - "image_processing.py"
Cohesion: 0.18
Nodes (9): apply_face_mask(), apply_watermark(), _face_only_mask(), _font(), _full_mask(), _load_rgb(), _to_jpeg_bytes(), _photo_variants() (+1 more)

### Community 54 - "routes/transfert_donnees.py"
Cohesion: 0.15
Nodes (10): DemandeExport, etat(), exporter(), importer(), _phrase_valide(), restauration_disponible(), restaurer(), suivre() (+2 more)

### Community 55 - "test_signal_connexions_sawali.py"
Cohesion: 0.11
Nodes (9): _attendre(), sawali(), _signature_valide(), panne(), test_connexion_reussie_meme_si_sawali_en_panne(), test_connexion_signal_signe(), test_limite_expire_apres_30_minutes(), test_mauvais_mot_de_passe_aucun_signal() (+1 more)

### Community 56 - "devDependencies"
Cohesion: 0.10
Nodes (17): devDependencies, autoprefixer@^10.5.4, oxlint@^1.79.0, postcss@^8.5.26, tailwindcss@^3.4.19, @types/react@^19.2.18, @types/react-dom@^19.2.4, vite@^8.2.2 (+9 more)

### Community 57 - "vidal_client.py"
Cohesion: 0.16
Nodes (9): product_detail(), _cache_key(), _check_and_increment_quota(), _get_cached(), _now(), parse_product_detail(), parse_products_search_page(), _set_cache() (+1 more)

### Community 58 - "server.py"
Cohesion: 0.14
Nodes (9): ensure_indexes(), boucle_alertes_suivi(), seed_default_gifts(), seed_default_plans(), health(), on_startup(), public_appearance(), version() (+1 more)

### Community 59 - "envoi_email.py"
Cohesion: 0.17
Nodes (10): chiffrer(), _cle_chiffrement(), _config_document(), config_effective(), _config_environnement(), dechiffrer(), _fournisseur_document(), lire_document() (+2 more)

### Community 60 - "test_support_sawali.py"
Cohesion: 0.12
Nodes (8): url_signal(), url_sawali(), _executer(), test_adresse_directe_prioritaire(), test_erreurs_lisibles(), test_identite_reduite(), test_relais_signe(), test_routes_reservees_aux_membres()

### Community 61 - "version_plateforme.py"
Cohesion: 0.14
Nodes (8): test_api_version_reprend_le_fichier_source_unique(), test_format_du_libelle(), test_hash_commit_prend_render_git_commit(), test_lecture_robuste_si_fichier_absent_ou_invalide(), hash_commit_court(), infos_version(), libelle(), lire_version_lot()

### Community 62 - "connexions()"
Cohesion: 0.12
Nodes (11): compte_bloque(), debut_periode(), etat_ip(), presence_sessions(), _abonnement(), blocages_en_cours(), connexions(), contact_public() (+3 more)

### Community 63 - "face_blur.py"
Cohesion: 0.22
Nodes (7): _cadre_vers_repere(), _coller_logo(), detect_faces_landmarks(), _formes_masque(), masquer_visages(), polygone_bande(), _repere()

### Community 64 - "json"
Cohesion: 0.17
Nodes (8): _send_sms_ovh(), cle(), _periode_du_jour(), _poster(), test_stats_periode_invalide_422(), test_stats_sans_cle_503(), test_stats_signature_invalide_401(), test_stats_signature_valide_renvoie_les_indicateurs()

### Community 66 - "_now_dt()"
Cohesion: 0.17
Nodes (9): add_points_lot(), arrive(), _heure(), _lancer(), _notifier(), _now_dt(), _signal_retabli(), start_session() (+1 more)

### Community 67 - "test_envoi_email.py"
Cohesion: 0.24
Nodes (14): _admin(), _envoyer(), _regler(), test_alerte_administrateurs_whatsapp_et_email(), test_ancien_document_smtp_sans_fournisseur(), test_brevo_url_entetes_et_json(), test_erreur_du_fournisseur_remontee(), test_essai_avec_reglages_enregistres_et_erreur_affichee() (+6 more)

### Community 68 - "Installer.jsx"
Cohesion: 0.20
Nodes (13): DESSINS, PictoInstallation(), TRAIT, detecterEnvironnement(), estInstallee(), ETAPES, guideInstallation(), NAVIGATEURS_INSTALLATION_DIRECTE (+5 more)

### Community 69 - "ndarray"
Cohesion: 0.18
Nodes (6): blur_boxes(), blur_faces_in_photo(), detect_faces(), _obliterate(), _RepereVisage, test_face_blur_falls_back_to_full_blur_without_face()

### Community 70 - "account_extras.py"
Cohesion: 0.18
Nodes (10): _cards(), get_settings_(), lire_prix_bonus(), my_visitors(), _now(), PrixBonus, record_profile_visit(), _reponse_reglages() (+2 more)

### Community 71 - "envoyer_journalise()"
Cohesion: 0.17
Nodes (10): email_valide(), emails_administrateurs(), envoyer_aux_administrateurs(), envoyer_journalise(), _erreur(), essai(), maintenant(), modifier() (+2 more)

### Community 72 - "partage_facebook.py"
Cohesion: 0.21
Nodes (7): _age_from_birthdate(), candidats(), _maintenant(), marquer_publie(), _photo_masquee(), _prenom(), traiter()

### Community 73 - "ratings.py"
Cohesion: 0.22
Nodes (11): Rating, Report, list_reports(), _now(), rate_user(), rating_summary(), RatingCreate, report_user() (+3 more)

### Community 74 - "vidal_sync.py"
Cohesion: 0.25
Nodes (7): trigger_sync_now(), get_sync_config(), _maybe_run_scheduled_sync(), _now(), run_referentiel_sync(), _to_cache_doc(), update_sync_config()

### Community 75 - "ai_moderation.py"
Cohesion: 0.19
Nodes (6): analyze_image(), _load_image_base64(), ModerationResult, _parse_decision(), _orange_access_token(), ia_conforme()

### Community 76 - "finaliser()"
Cohesion: 0.15
Nodes (7): blocages_actifs(), controler_connexion(), controler_requete(), exception_suspendu(), motif_blocage(), Finalisation, finaliser()

### Community 77 - "tracking.py"
Cohesion: 0.23
Nodes (10): add_point(), admin_tracking(), admin_tracking_alertes(), _is_live(), my_tracking(), Point, PointDate, _refresh_status() (+2 more)

### Community 78 - "submit_verification()"
Cohesion: 0.14
Nodes (9): decisions_ia_verifications(), get_moderation_settings(), _moderation_settings(), my_verifications(), _now(), pending_verifications(), review_verification(), submit_verification() (+1 more)

### Community 79 - "log_activity()"
Cohesion: 0.19
Nodes (9): log_activity(), modifier_prix_bonus(), _auteur(), essai_email(), EssaiEmail, modifier(), modifier_email(), Reglages (+1 more)

### Community 80 - "test_tiktok_login.py"
Cohesion: 0.16
Nodes (4): _code_tiktok(), test_inscription_puis_connexion_par_tiktok(), test_liaison_a_un_compte_existant(), tiktok_simule()

### Community 81 - "stats.py"
Cohesion: 0.22
Nodes (7): activity_log(), _public_counters(), public_stats(), record_visit(), _user_cards(), user_ip_summary(), verification_events()

### Community 82 - "manifest.json"
Cohesion: 0.14
Nodes (13): background_color, categories, description, display, icons, id, lang, name (+5 more)

### Community 83 - "usage_connexions.py"
Cohesion: 0.24
Nodes (7): Autorisation, autoriser(), Blocage, Contact, creer_blocage(), lever_blocage(), regler_contact()

### Community 84 - "test_avertissement_cycle_vie_par_email_u"
Cohesion: 0.15
Nodes (6): requetes(), nettoyer(), _n(), envoyer(), test_avertissement_cycle_vie_par_email_une_seule_fois(), installer()

### Community 85 - "test_admin_password_reset_switch()"
Cohesion: 0.17
Nodes (9): test_admin_password_reset_switch(), test_payment_amount_mismatch_and_refresh_activation(), ok(), test_sms_primary_provider_setting(), fake(), _send(), test_sms_provider_order_and_fallback(), fake() (+1 more)

### Community 86 - "AdminSettings.jsx"
Cohesion: 0.32
Nodes (11): uploadFile(), AdminSettings(), AppearanceSection(), Field(), HOME_VIDEO_TYPES, ModerationSection(), MomentsVideoSettings(), ReferralPointsSection() (+3 more)

### Community 87 - "beAuthentik / MeetAfrican (site de renco"
Cohesion: 0.19
Nodes (13): Couleur primaire #f4256a et bleu admin #135bec, Charte graphique MeetAfrican (Stitch AI), Deconnexion generale en 3 phases (annonce, verrouillage, maintenance), Export / import complets pour changement de cluster MongoDB, Maintenance de la plateforme et transfert des donnees, beAuthentik / MeetAfrican (site de rencontre africain), Donnees de test (is_test_data), Verification d'identite et moderation par IA (Claude vision) (+5 more)

### Community 88 - "nettoyer_nom()"
Cohesion: 0.23
Nodes (7): _client(), entete_zeptomail(), envoyer_brevo(), envoyer_resend(), envoyer_zeptomail(), _erreur_http(), nettoyer_nom()

### Community 89 - "subscriptions.py"
Cohesion: 0.27
Nodes (7): PaymentProof, Subscription, PaymentProofCreate, review_payment_proof(), submit_payment_proof(), subscribe(), SubscribeRequest

### Community 90 - "_publish_ready()"
Cohesion: 0.21
Nodes (8): make_mp4(), _publish(), _publish_ready(), test_feed_like_comment_view_report(), test_near_me_by_city_and_by_gps(), test_only_verified_members_can_publish(), test_settings_invisible_mode_and_visitors(), wait_processed()

### Community 91 - "package.json"
Cohesion: 0.20
Nodes (11): dependencies, axios@^1.20.0, react@^19.2.8, react-dom@^19.2.8, react-router-dom@^7.18.3, name, private, type (+3 more)

### Community 92 - "envoyer()"
Cohesion: 0.18
Nodes (5): envoyer(), envoyer_smtp(), ErreurEnvoi, _smtp_synchrone(), _tronquer()

### Community 93 - "test_me_suivre_securite.py"
Cohesion: 0.33
Nodes (6): _attendre(), _suivi(), test_alerte_signal_perdu_puis_retabli(), test_je_suis_arrive_previent_gardien_et_administrateurs(), test_pas_de_deconnexion_pour_inactivite_pendant_un_suivi(), test_positions_hors_connexion_renvoyees_avec_leur_heure()

### Community 94 - "render_face_blurred_video()"
Cohesion: 0.33
Nodes (4): blur_everything(), _decode(), _probe(), render_face_blurred_video()

### Community 96 - "test_webhook_is_verified_with_pawapay_be"
Cohesion: 0.25
Nodes (4): _pending_subscription_payment(), test_reconcile_activates_pending_payment_without_callback(), test_webhook_is_verified_with_pawapay_before_activation(), completed()

### Community 97 - "defilementTableaux.js"
Cohesion: 0.39
Nodes (8): appliquer(), appliquerATous(), compterLignes(), conteneurDeDefilement(), fondEntete(), hauteurMax(), installerDefilementTableaux(), LIGNES_MAX

### Community 98 - "envois_simules()"
Cohesion: 0.25
Nodes (3): stop_session(), _vider_cache_suivi(), envois_simules()

### Community 101 - "test_support_sawali_pictos.py"
Cohesion: 0.32
Nodes (3): application(), test_fichier_transcription_media(), test_refus_lisible()

### Community 102 - "version.js"
Cohesion: 0.25
Nodes (6): COMMIT, DATE_BUILD, DATE_BUILD_FR, LIBELLE_VERSION, LOT, VERSION

### Community 104 - "rouvrir()"
Cohesion: 0.40
Nodes (4): executer(), Execution, Reouverture, rouvrir()

### Community 106 - ".oxlintrc.json"
Cohesion: 0.33
Nodes (5): plugins, rules, react/only-export-components, react/rules-of-hooks, $schema

### Community 107 - "valeurParDefaut.js"
Cohesion: 0.53
Nodes (5): champEligible(), ecrireValeur(), installerValeurParDefaut(), reprendreDefaut(), TYPES_TEXTE

### Community 108 - "Abonnements, sessions et sauvegardes (sp"
Cohesion: 0.47
Nodes (6): Cycle de vie du non-renouvellement (J+103 a J+113), Envoi des e-mails de la plateforme (Resend, ZeptoMail, Brevo, SMTP), Grace apres echeance impayee, Sauvegarde generale automatique chiffree (.baexport sur R2), Abonnements, sessions et sauvegardes (specification commune), Sessions simultanees et deconnexion apres inactivite

### Community 113 - "scripts"
Cohesion: 0.40
Nodes (5): scripts, build, dev, lint, preview

### Community 114 - "PWABuilder"
Cohesion: 0.40
Nodes (4): assetlinks.json et empreinte SHA-256, beAuthentik application installable (PWA Android), PWABuilder, Service worker et page offline

## Knowledge Gaps
- **23 isolated node(s):** `assetlinks.json et empreinte SHA-256`, `Service worker et page offline`, `Regles 1 et 2 : version et lot affiches`, `Regle 3 : tableaux (survol, selection, nombres a droite)`, `Regle 10 : listes finies = listes deroulantes` (+18 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 977 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **21 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `get_settings()` connect `get_settings()` to `db.py`, `test_sessions_inactivite.py`, `backend/transfert_donnees.py`, `backend/cycle_vie.py`, `chiffrement_flux.py`, `asyncio`, `videos.py`, `chat.py`, `test_transmission_wa.py`, `backend/transmission_wa.py`, `media_migration.py`, `activity.py`, `models.py`, `payments_pawapay.py`, `admin.py`, `phone_verification.py`, `current_ip()`, `test_lot_77_jauge_cluster.py`, `test_transfert_donnees.py`, `test_features.py`, `vidal.py`, `vidal_client.py`, `server.py`, `envoi_email.py`, `json`, `test_envoi_email.py`, `vidal_sync.py`, `ai_moderation.py`, `test_tiktok_login.py`, `test_avertissement_cycle_vie_par_email_u`, `test_admin_password_reset_switch()`, `test_webhook_is_verified_with_pawapay_be`, `Settings`, `test_payment_page_shows_beauthentik_bran`, `test_payment_return_url_always_on_public`?**
  _High betweenness centrality (0.069) - this node is a cross-community bridge._
- **What connects `assetlinks.json et empreinte SHA-256`, `Service worker et page offline`, `Regles 1 et 2 : version et lot affiches` to the rest of the system?**
  _23 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `App.jsx` be split into smaller, more focused modules?**
  _Cohesion score 0.04712880347746511 - nodes in this community are weakly interconnected._
- **Why does `ProfileUpdate` connect `profiles.py` to `models.py`?**
  _High betweenness centrality (0.017) - this node is a cross-community bridge._
- **Should `UserProfile.jsx` be split into smaller, more focused modules?**
  _Cohesion score 0.06256384065372829 - nodes in this community are weakly interconnected._
- **Why does `current_ip()` connect `current_ip()` to `db.py`, `asyncio`, `videos.py`, `activity.py`, `models.py`, `payments_pawapay.py`, `photos.py`, `get_settings()`, `mode_invisible.py`, `backend/abonnement_grace.py`, `uuid`, `routes/transfert_donnees.py`, `account_extras.py`, `finaliser()`, `log_activity()`, `stats.py`, `subscriptions.py`, `rouvrir()`, `test()`?**
  _High betweenness centrality (0.016) - this node is a cross-community bridge._
- **Should `db.py` be split into smaller, more focused modules?**
  _Cohesion score 0.04841772151898734 - nodes in this community are weakly interconnected._