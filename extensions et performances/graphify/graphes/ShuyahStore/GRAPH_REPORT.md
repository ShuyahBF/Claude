# Graph Report - ShuyahStore  (2026-11-28)

## Corpus Check
- 171 files · ~114,002 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 22 file(s) not represented in the graph (top: .xml 15, (none) 3, .properties 2)

## Summary
- 2080 nodes · 5441 edges · 83 communities (59 shown, 24 thin omitted)
- Extraction: 100% EXTRACTED · 0% INFERRED · 0% AMBIGUOUS · INFERRED: 27 edges (avg confidence: 0.82)
- Token cost: 0 input · 0 output

## Community Hubs (Navigation)
- useToast()
- assertequals
- Calculs
- EnregistreurEcran.kt
- test_cnib.py
- auth.py
- test_icone_ia.py
- package.json
- WebActivity.kt
- developpeur.py
- test_magasin.py
- catalogue.py
- AccesActivity
- admin.py
- routes/cnib.py
- MainActivity
- store/Presence.kt
- google.py
- ShuyahStore, magasin d'applications Andr
- time
- .actuelle()
- get_settings()
- version_plateforme.py
- struct
- Context
- server.py
- IconeIA.jsx
- MajNotifications.kt
- apk.py
- test_liluvine_otp.py
- sonde/Verrou.kt
- Pont
- services
- ranger()
- passkeys.py
- totp.py
- backend/cnib.py
- Mesure
- Installeur.kt
- sauvegardes.py
- test_passkeys.py
- Localisation.kt
- fabrique_apk.py
- Graphiques
- fabriquer()
- retour()
- hashlib
- Surveillance
- configure()
- SurveillanceService.kt
- version_ecran()
- analyser_app()
- backend/statistiques.py
- statistiques_pdf.py
- test_email.py
- test_retours_sawali.py
- test_icone_apk.py
- recalculer_note()
- test_jetons.py
- AdapterView
- email_envoi.py
- SondeWorker.kt
- defilementTableaux.js
- NouvelleVersionBandeau.jsx
- libelle_semaine()
- PrefixedDatabase
- BootReceiver.kt
- normaliser_numero()
- simuler_rapport()
- Etat

## God Nodes (most connected - your core abstractions)
1. `get_settings()` - 96 edges
2. `MainActivity` - 53 edges
3. `useToast()` - 49 edges
4. `fabriquer()` - 44 edges
5. `iso()` - 41 edges
6. `messageErreur()` - 39 edges
7. `post()` - 37 edges
8. `react` - 35 edges
9. `lucide-react` - 34 edges
10. `WebActivity` - 31 edges

## Surprising Connections (you probably didn't know these)
- `Compte Google obligatoire et consentement versionné` --semantically_similar_to--> `Connexion par compte Google (OpenID Connect à code)`  [INFERRED] [semantically similar]
  sonde-android/README.md → CLAUDE.md
- `_nombre()` --indirect_call--> `texte()`  [INFERRED]
  backend/version_plateforme.py → backend/routes/commun.py
- `Sonde Réseau (dossier sonde-android)` --references--> `Sonde Réseau (application Android)`  [EXTRACTED]
  CLAUDE.md → sonde-android/README.md
- `test_identifiant_du_site_derive_de_l_adresse()` --calls--> `get_settings()`  [EXTRACTED]
  backend/tests/test_passkeys.py → backend/config.py
- `repondre()` --calls--> `signer()`  [EXTRACTED]
  backend/tests/test_liluvine_otp.py → backend/liluvine_wa.py

## Import Cycles
- None detected.

## Hyperedges (group relationships)
- **Chaîne de contrôle d'un APK déposé** — shuyahstore_claude_verification_signature_apk, shuyahstore_claude_regles_qualite_apk, shuyahstore_claude_jetons_depot, shuyahstore_claude_stockage_apk_mongodb [INFERRED 0.85]
- **Chaîne de contrôle d'un APK déposé** — shuyahstore_claude_verification_signature_apk, shuyahstore_claude_regles_qualite_apk, shuyahstore_claude_jetons_depot, shuyahstore_claude_stockage_apk_mongodb [INFERRED 0.85]

## Communities (83 total, 24 thin omitted)

### Community 0 - "useToast()"
Cohesion: 0.06
Nodes (121): App(), Alertes(), Autorisations(), BlocSignature(), BoutonInstaller(), BoutonMisesAJour(), CarteCnib(), ETATS (+113 more)

### Community 1 - "assertequals"
Cohesion: 0.06
Nodes (8): CompteurTelechargements, SansVeille, SansVeilleTest, Zone, ActiviteTest, EspaceCommunTest, GraphiquesTest, RapportTest

### Community 2 - "Calculs"
Cohesion: 0.05
Nodes (20): Calculs, Latence, Niveau, ATTENTION, CRITIQUE, INCONNU, OK, SortiePing (+12 more)

### Community 3 - "EnregistreurEcran.kt"
Cohesion: 0.05
Nodes (7): EnregistreurEcran, ServiceEnregistrementEcran, Callback, EnregistreurEcranLogique, LecteurSignature, EnregistreurEcranLogiqueTest, LecteurSignatureTest

### Community 4 - "test_cnib.py"
Cohesion: 0.07
Nodes (36): age_en_annees(), decider(), examiner_image(), ImageRefusee, _jour(), purger_revues_anciennes(), cnib_active(), _essais_vides() (+28 more)

### Community 5 - "auth.py"
Cohesion: 0.07
Nodes (37): masquer_numero(), a2f_activer(), a2f_desactiver(), a2f_preparer(), chiffrer_secret(), _chiffreur(), Code, CodeEmail (+29 more)

### Community 6 - "test_icone_ia.py"
Cohesion: 0.06
Nodes (26): assainir_svg(), nettoyer(), construire_demande(), generer(), lire_propositions(), boucle_presence(), corps_signal(), entetes() (+18 more)

### Community 7 - "package.json"
Cohesion: 0.05
Nodes (38): dependencies, axios@^1.20.0, lucide-react@^0.468.0, node-forge@^1.3.1, qrcode@^1.5.4, react@^19.2.8, react-dom@^19.2.8, react-router-dom@^7.18.3 (+30 more)

### Community 8 - "WebActivity.kt"
Cohesion: 0.08
Nodes (4): WebActivity, OnBackPressedCallback, WebChromeClient, WebViewClient

### Community 9 - "developpeur.py"
Cohesion: 0.07
Nodes (22): Limiteur, sans_accents(), bloquants(), evaluer(), _sans_accents(), app_ecran(), champ_recherche(), changer_icone() (+14 more)

### Community 10 - "test_magasin.py"
Cohesion: 0.08
Nodes (30): application_publiee(), deposer(), paquet(), publier(), test_administrateur_retire_une_version_publiee(), test_anciennes_versions_archivees_pour_liberer_la_place(), test_avis_un_par_compte_note_moyenne_et_mention_a_telecharge(), test_catalogue_recherche_sans_accents_et_recommandation() (+22 more)

### Community 11 - "catalogue.py"
Cohesion: 0.07
Nodes (21): origine_anonyme(), _agent_robot(), _app(), appareil_valide(), _clore_telechargement(), detail(), evenement(), Evenement (+13 more)

### Community 12 - "AccesActivity"
Cohesion: 0.10
Nodes (4): AccesActivity, ApiCompte, Resultat, Compte

### Community 13 - "admin.py"
Cohesion: 0.07
Nodes (22): appels_lents(), iso(), appels_lents(), archiver_anciennes(), decider(), Decision, lire_parametres(), modifier_parametres() (+14 more)

### Community 14 - "routes/cnib.py"
Cohesion: 0.08
Nodes (13): cle_dediee_active(), maintenant(), admin_cnib(), etat_securite(), Preferences, preferences(), decode_access_token(), get_current_user() (+5 more)

### Community 16 - "store/Presence.kt"
Cohesion: 0.09
Nodes (4): Presence, Callback, Presence, Callback

### Community 17 - "google.py"
Cohesion: 0.11
Nodes (25): adresse_ip(), _code_wa_valide(), connexion(), connexion_whatsapp(), connexion_whatsapp_demande(), creer_compte(), DemandeCodeWa, _exiger_mot_de_passe() (+17 more)

### Community 18 - "ShuyahStore, magasin d'applications Andr"
Cohesion: 0.06
Nodes (36): Bouton Actualiser du catalogue (lot 52), Clé de signature permanente créée dans le navigateur, Clés d'accès WebAuthn (passkeys), CNIB à l'inscription (analyse par l'IA, revue humaine), Connexion par compte Google (OpenID Connect à code), Connexion par numéro WhatsApp, CORS de transition (ancienne adresse onrender.com), Double authentification TOTP et codes de secours (+28 more)

### Community 19 - "time"
Cohesion: 0.10
Nodes (17): lire_par_ia(), _b64(), _b64_inverse(), empreinte_code(), identite_depuis_jeton(), lire_etat(), nouveau_code(), signer_etat() (+9 more)

### Community 20 - ".actuelle()"
Cohesion: 0.11
Nodes (3): Reseau, Connexion, ReseauTest

### Community 21 - "get_settings()"
Cohesion: 0.10
Nodes (17): get_settings(), Settings, _cookie_securise(), create_access_token(), effacer_cookie_session(), poser_cookie_session(), test_admin_sans_a2f_refuse(), google_actif() (+9 more)

### Community 22 - "version_plateforme.py"
Cohesion: 0.07
Nodes (13): health(), version(), admin(), client(), compte(), creer(), _entetes(), _limiteurs_vides() (+5 more)

### Community 23 - "struct"
Cohesion: 0.12
Nodes (14): _lire_chaines(), _arbre_xml(), _calque(), _couleur(), _couleur_attr(), _entrees(), _f(), lire_icone() (+6 more)

### Community 25 - "server.py"
Cohesion: 0.09
Nodes (9): ensure_indexes(), remplir_dates_publication(), boucle_purge(), _court(), retour_sawali(), stats_du_jour(), hash_password(), au_demarrage() (+1 more)

### Community 26 - "IconeIA.jsx"
Cohesion: 0.14
Nodes (25): Apercu(), IconeIA(), STYLES, chargerSvg(), composer(), couche(), DENSITES, dessiner() (+17 more)

### Community 27 - "MajNotifications.kt"
Cohesion: 0.15
Nodes (3): MajNotifications, JobMaj, Maj

### Community 28 - "apk.py"
Cohesion: 0.12
Nodes (13): Analyse, ApkInvalide, Certificat, _decouper(), _decrire_certificat(), _empreinte_contenu(), morceaux_zone(), lire_manifeste() (+5 more)

### Community 29 - "test_liluvine_otp.py"
Cohesion: 0.13
Nodes (18): base_compte(), code_recu(), compte_verifie(), en_tetes(), liluvine(), repondre(), nettoyer_cookies(), test_changer_de_numero_exige_le_mot_de_passe_et_une_nouvelle_verification() (+10 more)

### Community 30 - "sonde/Verrou.kt"
Cohesion: 0.11
Nodes (4): Verrou, AuthenticationCallback, Verrou, AuthenticationCallback

### Community 33 - "services"
Cohesion: 0.08
Nodes (25): generateValue, key, sync, value, name, path, value, destination (+17 more)

### Community 34 - "ranger()"
Cohesion: 0.10
Nodes (11): a_verifier(), charger_depuis_fichier(), decider(), Decision, exigences(), image(), journal_acces(), journaliser() (+3 more)

### Community 35 - "passkeys.py"
Cohesion: 0.12
Nodes (11): limiter_appels_publics(), Connexion, Enregistrement, enregistrer(), liste(), MotDePasse, options_connexion(), options_enregistrement() (+3 more)

### Community 36 - "totp.py"
Cohesion: 0.16
Nodes (14): activer(), code(), connexion(), test_activation_exige_mot_de_passe_et_un_bon_code(), test_code_de_secours_a_usage_unique(), test_connexion_en_deux_etapes_et_code_non_rejouable(), test_desactivation_exige_mot_de_passe_et_code(), test_le_secret_n_est_pas_en_clair_dans_la_base() (+6 more)

### Community 37 - "backend/cnib.py"
Cohesion: 0.14
Nodes (13): chiffrer(), _cles(), dechiffrer(), empreinte_numero(), empreintes_numero(), _fernet(), masquer_numero(), _mots() (+5 more)

### Community 38 - "Mesure"
Cohesion: 0.17
Nodes (3): EnvoiSawali, Bilan, Mesure

### Community 40 - "sauvegardes.py"
Cohesion: 0.18
Nodes (9): _appareil(), _empreinte(), envoyer(), _fiche_autorisee(), info(), _jeton(), lire(), supprimer() (+1 more)

### Community 41 - "test_passkeys.py"
Cohesion: 0.18
Nodes (12): Telephone, ajouter(), connexion(), tel(), test_cle_clonee_detectee_par_le_compteur(), test_connexion_par_cle_d_acces_vaut_authentification_forte_sans_second_code(), test_defi_a_usage_unique_et_lie_a_son_usage(), test_enregistrement_liste_et_connexion_sans_mot_de_passe() (+4 more)

### Community 43 - "fabrique_apk.py"
Cohesion: 0.13
Nodes (8): cle(), _empreinte(), _manifeste(), attribut(), balise(), fin(), s(), _prefixe()

### Community 44 - "Graphiques"
Cohesion: 0.19
Nodes (5): Graphiques, Courbe, Periode, Point, GraphiqueView

### Community 45 - "fabriquer()"
Cohesion: 0.30
Nodes (10): analyser(), fabriquer(), test_apk_sans_signature_v2_est_refuse(), test_apk_signe_est_lu_et_verifie(), test_fichier_quelconque_est_refuse(), test_meme_cle_meme_empreinte_autre_cle_autre_empreinte(), test_signature_falsifiee_est_refusee(), test_un_octet_modifie_apres_signature_est_refuse() (+2 more)

### Community 46 - "retour()"
Cohesion: 0.18
Nodes (9): url_demarrage(), config(), _configure(), demarrer(), etat(), lier_url(), _redirect_uri(), retour() (+1 more)

### Community 47 - "hashlib"
Cohesion: 0.25
Nodes (9): H(), _limiteur_vide(), test_aller_retour_et_remplacement(), test_appareil_absent_ou_mal_forme_ignore(), test_info_indique_l_appareil_de_la_derniere_sauvegarde(), test_limite_par_casier_et_large_par_adresse(), test_sans_le_bon_jeton_rien_n_est_possible(), test_valeurs_invalides() (+1 more)

### Community 48 - "Surveillance"
Cohesion: 0.21
Nodes (3): Surveillance, Duree, SurveillanceTest

### Community 49 - "configure()"
Cohesion: 0.19
Nodes (8): configure(), configure(), envoyer_moi(), mes_statistiques(), boucle_rapports(), envoyer_rapport(), envoyer_rapports_de_la_semaine(), numero_whatsapp_verifie()

### Community 51 - "version_ecran()"
Cohesion: 0.20
Nodes (6): android_minimum(), decrire_autorisations(), certificat_debug(), version_ecran(), test_les_services_d_arriere_plan_et_le_bluetooth_sont_traduits(), test_une_autorisation_inconnue_garde_son_nom_technique()

### Community 52 - "analyser_app()"
Cohesion: 0.18
Nodes (7): analyses(), statistiques_pdf_app(), analyser_app(), bilans_du_developpeur(), points_attention(), serie_quotidienne(), tendance()

### Community 53 - "backend/statistiques.py"
Cohesion: 0.20
Nodes (5): _barres(), _date(), _fleche(), _jours_recents(), rapport_html()

### Community 54 - "statistiques_pdf.py"
Cohesion: 0.19
Nodes (4): _barres(), _page_application(), rapport_pdf(), _tendance_texte()

### Community 55 - "test_email.py"
Cohesion: 0.22
Nodes (8): boite(), code_de(), test_code_a_usage_unique_essais_limites_et_renvoi_espace(), test_code_expire(), test_depot_exige_une_adresse_verifiee_quand_l_envoi_est_configure(), test_le_code_d_un_compte_ne_valide_pas_un_autre(), test_parcours_complet_envoi_saisie_et_verification(), test_sans_smtp_la_verification_n_est_pas_proposee_et_ne_bloque_rien()

### Community 56 - "test_retours_sawali.py"
Cohesion: 0.23
Nodes (8): cle(), envoyer(), test_desinscription_marque_le_compte(), test_journal_de_diagnostic_sans_contenu(), test_sans_cle_configuree(), test_signature_obligatoire(), test_stats_du_jour_sans_donnee_personnelle(), test_statut_et_reponse_gardent_une_trace_sans_texte()

### Community 57 - "test_icone_apk.py"
Cohesion: 0.32
Nodes (10): _adaptative(), _chemin(), _couleur(), _flottant(), test_degrade_ou_decoupe_non_geres_rendent_none(), test_icone_adaptative_fond_couleur_et_premier_plan_en_calque_direct(), test_reprise_de_l_icone_refusee_proprement_si_illisible(), test_trace_dangereux_refuse() (+2 more)

### Community 58 - "recalculer_note()"
Cohesion: 0.18
Nodes (5): moderer_avis(), Avis, donner_avis(), recalculer_note(), retirer_avis()

### Community 59 - "test_jetons.py"
Cohesion: 0.42
Nodes (9): avec(), creer(), depot(), test_creation_liste_et_empreinte_seule_en_base(), test_jeton_depose_un_apk_et_lit_ses_applications(), test_jeton_expire(), test_jeton_invalide_expire_ou_revoque_refuse_et_ne_sert_a_rien_d_autre(), test_nombre_de_jetons_limite_et_publication_directe_reservee_a_l_administrateur() (+1 more)

### Community 61 - "email_envoi.py"
Cohesion: 0.29
Nodes (3): envoyer(), _envoyer_sync(), _expediteur()

### Community 63 - "defilementTableaux.js"
Cohesion: 0.39
Nodes (8): appliquer(), appliquerATous(), compterLignes(), conteneurDeDefilement(), fondEntete(), hauteurMax(), installerDefilementTableaux(), LIGNES_MAX

### Community 64 - "NouvelleVersionBandeau.jsx"
Cohesion: 0.57
Nodes (4): NouvelleVersionBandeau(), empreinteChargee(), empreinteHtml(), nouvelleVersionDisponible()

### Community 65 - "libelle_semaine()"
Cohesion: 0.29
Nodes (3): mon_rapport_pdf(), libelle_semaine(), pdf_du_developpeur()

### Community 69 - "normaliser_numero()"
Cohesion: 0.40
Nodes (3): normaliser_numero(), _compte_par_numero(), test_normalisation_des_numeros()

### Community 70 - "simuler_rapport()"
Cohesion: 0.40
Nodes (3): simuler_statistiques(), message_whatsapp(), simuler_rapport()

## Knowledge Gaps
- **28 isolated node(s):** `OK`, `ATTENTION`, `CRITIQUE`, `INCONNU`, `ENVOYEE` (+23 more)
  These have ≤1 connection - possible missing edges. (Counts symbols only; 551 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **24 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `get_settings()` connect `get_settings()` to `test_cnib.py`, `auth.py`, `test_icone_ia.py`, `developpeur.py`, `catalogue.py`, `routes/cnib.py`, `google.py`, `time`, `server.py`, `test_liluvine_otp.py`, `ranger()`, `passkeys.py`, `backend/cnib.py`, `test_passkeys.py`, `retour()`, `configure()`, `backend/statistiques.py`, `test_email.py`, `test_retours_sawali.py`, `email_envoi.py`, `normaliser_numero()`, `simuler_rapport()`?**
  _High betweenness centrality (0.086) - this node is a cross-community bridge._
- **What connects `OK`, `ATTENTION`, `CRITIQUE` to the rest of the system?**
  _28 weakly-connected nodes found - possible missing edges._
- **Should `useToast()` be split into smaller, more focused modules?**
  _Cohesion score 0.06188652975983293 - nodes in this community are weakly interconnected._
- **Why does `decider()` connect `test_cnib.py` to `catalogue.py`, `backend/cnib.py`?**
  _High betweenness centrality (0.079) - this node is a cross-community bridge._
- **Should `assertequals` be split into smaller, more focused modules?**
  _Cohesion score 0.05924978687127025 - nodes in this community are weakly interconnected._
- **Why does `MainActivity` connect `MainActivity` to `Mesure`, `Graphiques`, `.actuelle()`, `AdapterView`, `MainActivity.kt`?**
  _High betweenness centrality (0.065) - this node is a cross-community bridge._
- **Should `Calculs` be split into smaller, more focused modules?**
  _Cohesion score 0.05413469735720375 - nodes in this community are weakly interconnected._