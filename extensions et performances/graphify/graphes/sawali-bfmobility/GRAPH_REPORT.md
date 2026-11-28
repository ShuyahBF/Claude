# Graph Report - sawali-bfmobility  (2026-11-28)

## Corpus Check
- 141 files · ~96,414 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 3 file(s) not represented in the graph (top: (none) 2, .example 1)

## Summary
- 1158 nodes · 3214 edges · 62 communities (49 shown, 13 thin omitted)
- Extraction: 99% EXTRACTED · 1% INFERRED · 0% AMBIGUOUS · INFERRED: 33 edges (avg confidence: 0.8)
- Token cost: 0 input · 0 output

## Community Hubs (Navigation)
- metier.py
- courses.py
- photos_vehicules.py
- admin.py
- package.json
- get_settings()
- auth.py
- transmission_wa.py
- server.py
- test_partage_facebook.py
- App.jsx
- SuiviCourse.jsx
- TableauCrud.jsx
- Chauffeur.jsx
- BF Mobility (sawali-bfmobility)
- signal_connexion.py
- Jauge()
- config.py
- index.jsx
- services
- httpx
- Commander.jsx
- appeler_sawali()
- react
- presence_sawali.py
- iso()
- SupportPictos.jsx
- test_lot2.py
- retours_sawali.py
- support_sawali.py
- version_plateforme.py
- test_lot26_signal_connexion.py
- Parametres.jsx
- asyncio
- manifest.json
- useLangue()
- backend/jauge_cluster.py
- _envoyer_waba()
- test_lot16_page_vehicule.py
- test_documents_vehicules.py
- test_lot24_retours_sawali.py
- test_parcours.py
- test_photos_vehicules.py
- defilementTableaux.js
- version.js
- test_support_sawali_lot93.py
- JaugeCluster.jsx
- valeurParDefaut.js
- BasePrefixee
- version()
- SignalVisite.jsx
- jauge()
- lire_version_lot()
- demarrage()

## God Nodes (most connected - your core abstractions)
1. `useLangue()` - 100 edges
2. `iso()` - 49 edges
3. `get_settings()` - 46 edges
4. `react` - 45 edges
5. `messageErreur()` - 44 edges
6. `useToasts()` - 42 edges
7. `Jauge()` - 40 edges
8. `useConfig()` - 37 edges
9. `api` - 31 edges
10. `useAuth()` - 29 edges

## Surprising Connections (you probably didn't know these)
- `Connexion par code WhatsApp (OTP)` --references--> `SAWALI (plateforme centrale)`  [INFERRED]
  docs/API.md → CLAUDE.md
- `test_tvm_sur_la_fiche_et_alerte()` --calls--> `alertes_document()`  [EXTRACTED]
  backend/tests/test_documents_vehicules.py → backend/metier.py
- `NouvelleCourse` --uses--> `Point`  [INFERRED]
  backend/routes/courses.py → backend/routes/public.py
- `scenario()` --calls--> `appliquer()`  [EXTRACTED]
  backend/tests/test_lot2.py → backend/routes/paiements.py
- `Application Android PWA (PWABuilder)` --references--> `Bascule vers le domaine bfmobility.cloud`  [EXTRACTED]
  ANDROID.md → docs/BASCULE_DOMAINE.md

## Import Cycles
- None detected.

## Hyperedges (group relationships)
- **Règles permanentes du propriétaire communes à toutes les plateformes** — sawali_bfmobility_claude_regle_version_lot, sawali_bfmobility_claude_regle_tableaux, sawali_bfmobility_claude_regle_presence, sawali_bfmobility_claude_regle_perf, sawali_bfmobility_claude_regle_email_auto, sawali_bfmobility_claude_regle_oeil, sawali_bfmobility_claude_regle_defilement [INFERRED 0.85]
- **Règles permanentes du propriétaire communes à toutes les plateformes** — sawali_bfmobility_claude_regle_version_lot, sawali_bfmobility_claude_regle_tableaux, sawali_bfmobility_claude_regle_presence, sawali_bfmobility_claude_regle_perf, sawali_bfmobility_claude_regle_email_auto, sawali_bfmobility_claude_regle_oeil, sawali_bfmobility_claude_regle_defilement [INFERRED 0.85]

## Communities (62 total, 13 thin omitted)

### Community 0 - "metier.py"
Cohesion: 0.08
Nodes (28): alerte_stock(), alertes_document(), arrondir_montant(), calculer_prix(), chauffeurs_proches(), consommation(), decalage_fuseau(), distance_route_km() (+20 more)

### Community 1 - "courses.py"
Cohesion: 0.09
Nodes (30): co2_evite_kg(), notifier_client(), parametres(), prochain_numero(), affecter(), accepter(), Annulation, annuler() (+22 more)

### Community 2 - "photos_vehicules.py"
Cohesion: 0.06
Nodes (24): document_ou_422(), envoyer_document(), fichier_document(), lire_documents(), supprimer_document(), type_fichier(), apercu_categorie(), decoder() (+16 more)

### Community 3 - "admin.py"
Cohesion: 0.08
Nodes (25): alertes(), apres_energie(), apres_intervention(), avant_commande(), avant_intervention(), avant_utilisateur(), calculer_alertes(), courses() (+17 more)

### Community 4 - "package.json"
Cohesion: 0.05
Nodes (40): dependencies, axios@^1.20.0, leaflet@^1.9.4, react@^19.2.8, react-dom@^19.2.8, react-leaflet@^5.0.0, react-router-dom@^7.18.3, devDependencies (+32 more)

### Community 5 - "get_settings()"
Cohesion: 0.10
Nodes (19): get_settings(), appliquer(), boucle_rapprochement(), course_payable(), DemandePaiement, depot_pawapay(), etat_paiement(), jeton_pawapay() (+11 more)

### Community 6 - "auth.py"
Cohesion: 0.10
Nodes (19): connexion(), Connexion, DemandeCode, demander_code(), empreinte_code(), envoyer_code(), indicatif_pays(), inscription() (+11 more)

### Community 7 - "transmission_wa.py"
Cohesion: 0.09
Nodes (18): whatsapp_configured(), _chiffres(), cle_hmac(), emetteur(), envoyer_code_liluvine(), _envoyer_liluvine(), envoyer_whatsapp(), etat() (+10 more)

### Community 8 - "server.py"
Cohesion: 0.10
Nodes (8): creer_index(), nouvel_id(), sans_id_mongo(), exiger(), hacher(), creer_admin(), creer_demo(), initialiser()

### Community 9 - "test_partage_facebook.py"
Cohesion: 0.10
Nodes (18): candidats(), _maintenant(), marquer_publie(), _montant(), _resume(), tarif_texte(), traiter(), url_api() (+10 more)

### Community 10 - "App.jsx"
Cohesion: 0.11
Nodes (29): AccueilAdmin(), AdminLayout, Alertes, App(), Chauffeur, Commander, Comparer, CoursesAdmin (+21 more)

### Community 11 - "SuiviCourse.jsx"
Cohesion: 0.15
Nodes (26): BadgeDistance(), Carte(), Etoiles(), Messagerie(), BoutonsPaiement(), CHEMINS, EN_COURS, SuiviPaiement() (+18 more)

### Community 12 - "TableauCrud.jsx"
Cohesion: 0.14
Nodes (24): CoursesDeLaFiche(), DocumentsVehicule(), lireEnDataUrl(), affichageSimple(), Champ(), ecrire(), groupesDeChamps(), lire() (+16 more)

### Community 13 - "Chauffeur.jsx"
Cohesion: 0.18
Nodes (22): Goutte(), Logo(), BarreOnglets(), drapeau(), EnTete(), PageSite(), PiedDePage(), SelecteurLangue() (+14 more)

### Community 14 - "BF Mobility (sawali-bfmobility)"
Cohesion: 0.08
Nodes (13): Application Android PWA (PWABuilder), assetlinks.json et empreinte SHA-256, Limite de la localisation dans une PWA, SAWALI (plateforme centrale), Connexion par code WhatsApp (OTP), Contrat d'API BF Mobility, Statuts d'une course (recherche à terminée), Estimation de prix (distance, majoration nuit, promo) (+5 more)

### Community 15 - "signal_connexion.py"
Cohesion: 0.13
Nodes (11): configure(), corps_signal(), envoyer(), est_robot(), ip_reelle(), signaler(), signaler_connexion(), url_site() (+3 more)

### Community 16 - "Jauge()"
Cohesion: 0.25
Nodes (18): BadgeEnergie(), STYLES, Chiffre(), FicheTechnique(), Ligne(), Liste(), Vide(), GalerieVehicules() (+10 more)

### Community 17 - "config.py"
Cohesion: 0.09
Nodes (7): Settings, _cle(), itineraire(), simplifier(), _envoyer(), texte_notification(), test_fonctions_pures()

### Community 18 - "index.jsx"
Cohesion: 0.12
Nodes (11): CONFIG_DEFAUT, ConfigProvider(), ContexteConfig, ContexteLangue, DICTIONNAIRES, langueInitiale(), langueMemorisee(), LangueProvider() (+3 more)

### Community 19 - "services"
Cohesion: 0.09
Nodes (22): fromGroup, generateValue, key, sync, value, destination, source, type (+14 more)

### Community 20 - "httpx"
Cohesion: 0.15
Nodes (8): _orange_access_token(), orange_configured(), ovh_configured(), send_sms_code(), _send_sms_orange(), _send_sms_ovh(), send_whatsapp_code(), sms_configured()

### Community 21 - "Commander.jsx"
Cohesion: 0.23
Nodes (16): Co2(), payerEnLigne(), RechercheAdresse(), Simulateur(), useConfig(), co2Evite(), adresseDuPoint(), chercherAdresse() (+8 more)

### Community 22 - "appeler_sawali()"
Cohesion: 0.13
Nodes (12): appeler_sawali(), cle(), configure(), creer_router(), envoyer(), etat(), fichier(), fil() (+4 more)

### Community 23 - "react"
Cohesion: 0.24
Nodes (14): EtatServeur(), MotDePasse(), accueilDuRole(), AuthProvider(), ContexteAuth, BASE, ecrireJeton(), lireJeton() (+6 more)

### Community 24 - "presence_sawali.py"
Cohesion: 0.16
Nodes (7): boucle_presence(), corps_signal(), entetes(), envoyer_signal(), nom_machine(), presence_active(), version_deployee()

### Community 25 - "iso()"
Cohesion: 0.18
Nodes (9): iso(), Disponibilite, disponibilite(), energie(), mes_courses(), position(), Position, SaisieEnergie (+1 more)

### Community 26 - "SupportPictos.jsx"
Cohesion: 0.24
Nodes (16): BarrePictos(), EMOJIS, IcoCapture(), IcoEmoji(), IcoMicro(), Icone(), IcoPhoto(), IcoStop() (+8 more)

### Community 27 - "test_lot2.py"
Cohesion: 0.16
Nodes (8): c(), entete(), test_application_unique_du_paiement(), scenario(), test_candidatures(), test_connexion_par_code(), test_paiement_en_ligne(), test_relance_refus_liberation()

### Community 28 - "retours_sawali.py"
Cohesion: 0.21
Nodes (5): _chiffres(), _corps_signe(), retour(), _statistiques(), signer()

### Community 29 - "support_sawali.py"
Cohesion: 0.16
Nodes (7): AudioEntree, emetteur(), FichierEntree, FilEntree, MessageEntree, signer(), url_sawali()

### Community 30 - "version_plateforme.py"
Cohesion: 0.17
Nodes (3): hash_commit_court(), infos_version(), libelle()

### Community 31 - "test_lot26_signal_connexion.py"
Cohesion: 0.19
Nodes (8): attendre(), c(), recus(), test_connexion_signal_signe(), test_echec_de_connexion_sans_signal(), test_rien_si_non_configure(), test_sawali_injoignable_sans_erreur(), test_visite_limitee()

### Community 32 - "Parametres.jsx"
Cohesion: 0.22
Nodes (11): dejaInstallee(), InstallerApplication(), Modale(), pile, LANGUES, NOUVEAUTES, ancre(), EtatService() (+3 more)

### Community 33 - "asyncio"
Cohesion: 0.16
Nodes (4): attendre_envois(), _Base, _Client, test_mesure_cumule_les_bases_et_ignore_les_internes()

### Community 34 - "manifest.json"
Cohesion: 0.14
Nodes (13): background_color, categories, description, display, icons, id, lang, name (+5 more)

### Community 35 - "useLangue()"
Cohesion: 0.30
Nodes (11): barreArrondie(), BarreRepartition(), BarresHorizontales(), Histogramme(), ContexteToasts, STYLES, ToastsProvider(), useLangue() (+3 more)

### Community 36 - "backend/jauge_cluster.py"
Cohesion: 0.21
Nodes (6): mesurer(), niveau(), _reel(), synthese(), test_couleurs_aux_seuils_de_sawali(), test_limite_par_defaut_et_variable()

### Community 37 - "_envoyer_waba()"
Cohesion: 0.20
Nodes (5): _client(), _envoyer_waba(), _erreur_meta(), erreur_numero_invalide(), _televerser_media_waba()

### Community 38 - "test_lot16_page_vehicule.py"
Cohesion: 0.22
Nodes (5): c(), connexion(), test_apercu_des_tarifs_et_page_du_vehicule(), test_fiche_technique_publique(), test_vitrine_nos_vehicules()

### Community 39 - "test_documents_vehicules.py"
Cohesion: 0.29
Nodes (6): c(), connexion(), data_url(), test_carte_grise(), test_champs_tvm_et_scans(), test_tvm_sur_la_fiche_et_alerte()

### Community 40 - "test_lot24_retours_sawali.py"
Cohesion: 0.29
Nodes (6): c(), cle(), signe(), test_desinscription_et_journal(), test_signature_obligatoire(), test_statistiques_du_jour()

### Community 41 - "test_parcours.py"
Cohesion: 0.27
Nodes (5): c(), connexion(), test_affectation_manuelle_et_annulation(), test_back_office(), test_parcours_course_complet()

### Community 42 - "test_photos_vehicules.py"
Cohesion: 0.31
Nodes (6): c(), connexion(), data_url(), test_filtres_des_listes_et_courses_par_vehicule(), test_photo_trop_lourde_refusee(), test_photos_back_office_et_galerie_publique()

### Community 43 - "defilementTableaux.js"
Cohesion: 0.39
Nodes (8): appliquer(), appliquerATous(), compterLignes(), conteneurDeDefilement(), fondEntete(), hauteurMax(), installerDefilementTableaux(), LIGNES_MAX

### Community 44 - "version.js"
Cohesion: 0.25
Nodes (6): COMMIT, DATE_BUILD, DATE_BUILD_FR, LIBELLE_VERSION, LOT, VERSION

### Community 45 - "test_support_sawali_lot93.py"
Cohesion: 0.38
Nodes (3): application(), test_fichier_transcription_media(), test_refus_lisible()

### Community 46 - "JaugeCluster.jsx"
Cohesion: 0.53
Nodes (5): Barre(), Base(), JaugeCluster(), STYLES, useMesure()

### Community 47 - "valeurParDefaut.js"
Cohesion: 0.53
Nodes (5): champEligible(), ecrireValeur(), installerValeurParDefaut(), reprendreDefaut(), TYPES_TEXTE

### Community 50 - "SignalVisite.jsx"
Cohesion: 0.90
Nodes (4): ecrire(), identifiantVisiteur(), lire(), SignalVisite()

## Knowledge Gaps
- **5 isolated node(s):** `assetlinks.json et empreinte SHA-256`, `Limite de la localisation dans une PWA`, `Rôles admin, gestionnaire, chauffeur, mécanicien, client`, `Statuts d'une course (recherche à terminée)`, `Estimation de prix (distance, majoration nuit, promo)`
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 432 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **13 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `get_settings()` connect `get_settings()` to `_envoyer_waba()`, `auth.py`, `transmission_wa.py`, `server.py`, `test_partage_facebook.py`, `signal_connexion.py`, `config.py`, `jauge()`, `httpx`?**
  _High betweenness centrality (0.048) - this node is a cross-community bridge._
- **What connects `assetlinks.json et empreinte SHA-256`, `Limite de la localisation dans une PWA`, `Rôles admin, gestionnaire, chauffeur, mécanicien, client` to the rest of the system?**
  _5 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `metier.py` be split into smaller, more focused modules?**
  _Cohesion score 0.07832080200501253 - nodes in this community are weakly interconnected._
- **Why does `iso()` connect `iso()` to `metier.py`, `courses.py`, `photos_vehicules.py`, `admin.py`, `get_settings()`, `auth.py`, `server.py`, `test_lot24_retours_sawali.py`, `retours_sawali.py`?**
  _High betweenness centrality (0.031) - this node is a cross-community bridge._
- **Should `courses.py` be split into smaller, more focused modules?**
  _Cohesion score 0.09224318658280922 - nodes in this community are weakly interconnected._
- **Why does `react` connect `react` to `Parametres.jsx`, `useLangue()`, `package.json`, `App.jsx`, `SuiviCourse.jsx`, `TableauCrud.jsx`, `Chauffeur.jsx`, `JaugeCluster.jsx`, `Jauge()`, `SignalVisite.jsx`, `index.jsx`, `Commander.jsx`, `SupportPictos.jsx`?**
  _High betweenness centrality (0.019) - this node is a cross-community bridge._
- **Should `photos_vehicules.py` be split into smaller, more focused modules?**
  _Cohesion score 0.0573025856044724 - nodes in this community are weakly interconnected._