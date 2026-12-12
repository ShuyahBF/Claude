# Étapes nommées (multi-sites)

Journal des chantiers désignés par un nom convenu avec l'utilisateur, pour
pouvoir y référer plus tard sans tout réexpliquer — indépendant du site
concerné.

## Renforcement performances OCR

- **Fait pour** : `Site-SawaliSmartSystems` — voir `document-extraction-prototype/`
  (ce dépôt, commit `93259d8`, branche `fix/mobile-payments-deploy-render`).
  **Intégration réelle : lot 19 « OCR sur Pièces » publié et déployé en
  production le 2026-09-23** (vérifié sur sawalismartsystems.com : routes
  `/api/ocr-pieces*` en 401 au lieu de 404, bundle `main.05a42d18.js`
  contenant la page, le tableau de bord et la liste de chemins du Pharmacien
  suivi avec `/portal/vidal-fiche` ; la branche GitHub
  `Site-SawaliSmartSystems` n'était pas encore synchronisée à ce moment-là) (base `bd6b16b` de `Site-SawaliSmartSystems` ;
  livraison `sawali-portal-livraisons/sawali-portal-corrections_19_66b5ce6.patch`
  + `sawali-portal-prompt_19.md`). Page « OCR sur Pièces » (sidebar admin,
  pharmacien, Pharmacien suivi) : admin/superviseur = choix pharmacie +
  modèle, coût FCFA, étoiles + corrections, relance, tableau de bord ;
  pharmacies = leurs seules pièces, sans modèle/coût/évaluation. Inclut aussi
  la Fiche produit VIDAL ouverte au Pharmacien suivi (en plus de Posologie). Numéro de
  lot 19 déduit (Gestion de Stocks = lot 18) : à corriger si la numérotation
  réelle diffère.
- **Sawali lot 20 — Explorateur R2 de Gestion de Stocks** livré le 2026-09-23,
  **en attente de publication** (base : lot 19 appliqué sur `bd6b16b` ;
  `sawali-portal-livraisons/sawali-portal-corrections_20_a06ccf9.patch` +
  `sawali-portal-prompt_20.md` — remplace `bac3898`, `55df89f`, `d2217eb` et
  `8f2b3ac`, jamais soumises). Contenu : fil d'Ariane « Compartiment › client › dossier » ;
  dépôt multi-fichiers (bouton, glisser-déposer, progression) ; accès
  superviseur aux routes admin du module ; dépôt par utilisateur suivi
  autorisé par l'admin avec taille max par utilisateur (1,5 Mo par défaut,
  `tracked_users.r2_upload_*`) ; espace alloué par tenant (2 Go par défaut,
  `users.gestion_stocks_quota_gb`, réglé dans SMART Communications du
  client) ; refus motivés (413) ; jauge d'espace sur le tableau de bord du
  Pharmacien suivi et dans l'explorateur ; contenu réel du compartiment
  (tuile « Racine (hors dossier) », sous-dossiers existants) et création des
  6 dossiers standard dans R2 à la 1re ouverture (choix de l'utilisateur ;
  compartiment réel `gestionstocks`, un dossier par code client, ex. WDD ;
  nom par défaut du code corrigé en `gestionstocks` ; légende des couleurs
  de dossiers ; Centre de Messagerie en pleine largeur).
  Clés R2_STOCKS_* renseignées et
  explorateur vérifié par l'utilisateur le 2026-09-23.
- **Sawali lot 21 — Prospects WhatsApp Liluvine** livré le 2026-09-24,
  **en attente de publication, cumulé avec les lots 20 et 22** (voir
  lot 22 ci-dessous pour la livraison en cours).
  Contenu : prospect = numéro inconnu (`contact=None`) ou contact étiqueté
  `prospect` ; prompt dédié `settings.global.liluvine_wa_prospect_system_prompt`
  (défaut `DEFAULT_WA_PROSPECT_SYSTEM_PROMPT`) ; aucune donnée CRM injectée
  pour un prospect (fuite corrigée) ; consignes « Mode WhatsApp »
  modifiables (`liluvine_wa_mode_instructions`) ; case
  `liluvine_wa_prospect_enabled` ; tenant admin/superviseur exempté du
  contrôle de contrat ; badge « Prospect » dans l'historique. Règle
  convenue : les lots suivants s'empilent dans une seule livraison
  cumulée `20_to_<N>` tant que rien n'est publié.
- **Sawali lots 20 à 22** : patch consolidé **appliqué par Emergent le
  2026-09-25** (commit Emergent `6ea933f` sur la branche `conflict_230926_1008`, poussée sur GitHub le 2026-09-25 ; code identique à `780b226` dev, seuls `.emergent/*` diffèrent ; lot 23 vérifié applicable sur `818f935`) ; au 2026-09-25
  20:15 UTC la production servait encore le bundle du lot 19
  (`main.05a42d18.js`, routes lots 20-22 en 404) → déploiement Emergent à
  publier, vérification programmée.
- **Sawali lot 22 — Tags et recherche des documents R2** livré le
  2026-09-24 ; livraison cumulée (appliquée, voir ci-dessus) :
  `sawali-portal-livraisons/sawali-portal-corrections_20_to_22_cd6c45a.patch`
  + `sawali-portal-prompt_20_to_22.md` (base : lot 19 publié ; remplace
  `…_20_to_21_6dc688b`, jamais soumis). Contenu : collection Mongo
  `stock_files` (une fiche par fichier R2 — R2 ne sait pas chercher par
  tag), tags + description au dépôt et après coup, recherche tous dossiers
  (accents/majuscules ignorés) + pastilles de filtre, droits (staff : tout ;
  Pharmacien suivi autorisé : ses fichiers), suggestions IA facultatives
  par client (`users.gestion_stocks_ai_tags`, ocr_core + Haiku 4.5, jamais
  appliquées d'office). Dev : branche `claude/r2-explorer` du clone
  Sawali, commits 6022065 (20), 60aaac0 (21), 780b226 (22).
- **Sawali lot 23** livré le 2026-09-25, **publié et déployé le 2026-09-25** (commit Emergent `a708771` + `4c23f4b`, branche `conflict_230926_1008`, code identique à `689830c` ; production : bundle `main.57e162f4.js`, routes R2 en 401 ; lots 20-22 déployés en même temps)
  (base : `6ea933f` Emergent = `780b226` dev ;
  `sawali-portal-livraisons/sawali-portal-corrections_23_689830c.patch` +
  `sawali-portal-prompt_23.md` ; dev : branche `claude/lot23`, commit
  689830c). Contenu : R2 — suppression depuis l'écran (staff / suivi sur
  ses fichiers), « Nouveau dossier », renommage/fusion de tag, recherche
  plein texte (PDF/Word/Excel/PPT/txt extraits sans IA, `ai_text` pour les
  scans, réindexation) ; Liluvine — bouton « Prospect » sur les contacts,
  base de connaissance par public (`liluvine_knowledge.audience`) ; Centre
  de Messagerie — compteur de non-lus unique `_wa_unread_summary`
  (badge = pastilles = cloche), rapprochement par 8 derniers chiffres,
  dernière interaction scopée tenant hors `bulk` + date affichée,
  conversation auto-actualisée (8 s) et 1000 messages les plus récents,
  coller image/texte du presse-papiers. Point 5 (superviseur → écrans
  admin) abandonné par l'utilisateur.
- **Module commun `ocr-core/`** (ce dépôt, v1.0.0) : source unique de l'OCR,
  copiée à l'identique dans chaque site par `ocr-core/sync.sh` ; chaque site
  ne garde qu'un adaptateur (droits, stockage, collections). Sawali l'utilise
  dès le lot 19 ; Albarka migre au lot 2 (ci-dessous). Toute évolution de l'OCR se fait dans
  `ocr-core/`, puis un lot par site.
- **Albarka lot 2 — migration sur `ocr-core`** **publié et déployé en
  production le 2026-09-23** (commit Emergent `77a05fc`, arbre identique au
  patch hors `.emergent/emergent.yml` ; albarka-bf.com : routes OCR en 403
  sans session au lieu de 404, bundle `main.05611f3e.js` avec les composants
  communs) (base `28d9176` de `conflict_030926_0658` ;
  `albarka-portal-livraisons/albarka-portal-corrections_2_aaf483b.patch` +
  `albarka-portal-prompt_2.md`). Comportement constant (mêmes routes,
  réponses et collections ; KYC inchangé), sauf correctif : les Word/Excel ne
  sont plus envoyés à l'IA comme texte illisible. Après publication, les deux
  sites utilisent ocr-core 1.0.0.
- **Module commun `forms-core/`** (ce dépôt, v1.0.0) : gestion de formulaires
  réutilisable (constructeur 19 types, validation serveur, conditions,
  invitations personnelles par client, lien public + QR, réponses, stats par
  question, export CSV), copié par `forms-core/sync.sh` ; 10 tests.
- **Albarka lot 3 — Formulaires + Caissier + administrateur réservé + espace
  client** — **publié et déployé en production le 2026-09-26** (commit
  Emergent `2e0a021` + `3d6b60a`, arbre identique au patch hors `.emergent/` et
  une ligne `.gitignore` ; albarka-bf.com : `/api/forms`, `/api/client-space/*`,
  `/api/me/space` en 403 sans session au lieu de 404, bundle `main.d39a709b.js`)
  (base `b545832` de
  `conflict_030926_0658` ; `albarka-portal-livraisons/albarka-portal-corrections_3_49aecac.patch`
  + `albarka-portal-prompt_3.md`, remplace 7387b59 et 7a62fdf non publiés ;
  dev `claude/forms-lot3` 9e9bb41 dans `ShuyahBF/albarka-portal`).
  Formulaires (rôle `formulaires`, envoi clients, lien public, « Mes
  formulaires ») ; Caissier seul à encaisser/délivrer un reçu (superviseur compris : pas de
  passe-droit, décision utilisateur 2026-09-26 ; tableau de bord client non filtré : OK), reçu REC auto
  à l'encaissement (exclu des totaux) ; administrateur = compte
  admin@sawalismartsystems.com seul (rôles effectifs, rien effacé) ; espace
  client : dépôts sans OCR, factures mises à disposition, modules par client,
  page « Factures & documents », notification WhatsApp à textes réglables
  (modèle Meta hors 24 h, repli e-mail). 18 tests Albarka + parcours
  navigateur OK.
- **Albarka lot 4 — Superviseur réservé, suppression du personnel, comptes
  de test, Paramètres** — **publié et déployé en production le 2026-09-26**
  (commit Emergent `655653f` + `36d9fc1`, identique au patch hors .emergent ; routes
  /api/presence, /api/access, /api/push, /documents/multi, sw.js, manifest et
  bundle v2026.4 vérifiés sur albarka-bf.com) (base
  `3d6b60a` ; `albarka-portal-livraisons/albarka-portal-corrections_4_3156df6.patch`
  + `albarka-portal-prompt_4.md`, remplace 56d4b58, 37ad3ec, 90834f0, 8fd0653,
  439dc65 et af5114c non publiés ; dev `claude/albarka-lot4` 900bfee). + Dépôt
  multi-clients (même document chez les clients cochés, une notification chacun)
  et barre jaune date/heure + version (src/version.js, v2026.4). + Notifications
  push (Web Push maison, RFC 8291 vérifié par http_ece) et IP dans le Journal. + Liste blanche
  du personnel (appareils + IP, fausse 404, demandes d'appareils), jetons
  d'accès temporaires (admin ou e-mails désignés, e-mail + WhatsApp),
  tableau de bord « Derniers clients connectés » (Direction, Secrétariat, admin). + Déconnexion automatique
  (repris de Sawali, défaut 30 min, jamais pendant une tâche en cours). + Présence en temps réel (keep-alive 25 s,
  en ligne/absent/hors ligne, Clients, Personnels, chat, WhatsApp). + Actions sur les comptes (désactiver,
  réinitialiser le mot de passe avec fermeture des sessions via iat,
  dernière connexion / modification) ; suppression client par admin seul. Correction :
  « administrateur » = compte qui a tous les droits → règle Administrateur du
  lot 3 annulée (retour à l'origine) ; rôle Superviseur donné/retiré par
  admin@sawalismartsystems.com seul ; suppression d'un compte du personnel
  par le superviseur (trace deleted_users) ; « Créer comptes de test » (+alias
  e-mail, invisibles sauf superviseur, exclus des envois de masse) ;
  Paramètres superviseur seul (RGPD compris). 57 tests autonomes + navigateur OK.
- **Sawali lot 25 — droits d'accès alignés** — **publié le 2026-09-26** (GitHub bcb1032→793ef31, code identique hors
  `.emergent` ; production bundle main.3c611dee) (base `399c63f` = lot 24 publié ;
  `sawali-portal-livraisons/sawali-portal-corrections_25_0f62076.patch` +
  `sawali-portal-prompt_25.md` ; dev `claude/lot25` 5bb5aac). Traducteur →
  /portal/i18n, moderateur/moderator acceptés partout, Registre des erreurs
  aligné, « Administrateur plateforme (accès complet) », liens cryptés
  super-admin côté serveur, lien Caisse aligné, business_type du parent pour
  les suivis, Documentation/Formulaires toujours visibles aux créateurs,
  Voice Studio grisé, « Générer l'image », liste noire anti-verrouillage ;
  16 tests nouveaux, 67 autonomes OK, build OK.
- **Sawali lot 26 — le serveur ne se fige plus + valeurs des modèles WhatsApp**
  — **publié le 2026-09-26** (GitHub 55e46f2→d091c30, code identique hors `.emergent`) (base `793ef31` = lot 25 publié ;
  `sawali-portal-livraisons/sawali-portal-corrections_26_6bf4403.patch` +
  `sawali-portal-prompt_26.md` ; dev `claude/lot26` 6bf4403). Diagnostic :
  gel de ~35 s mesuré en production (17:58:35→17:59:10, 520 Cloudflare), cause
  principale storage.py synchrone (init 30 s, PUT 120 s, GET 60 s) appelé dans
  des routes async. Correctifs : storage non bloquant (init en arrière-plan,
  wrappers asyncio.to_thread, cache négatif 10 min) sur toutes les routes ;
  boucle WS chat qui pouvait tourner à vide ; empreinte /api/version calculée
  une fois ; Google Agenda, Qdrant/VIDAL, bcrypt en thread ; météo « indisponible »
  au lieu de 502 ; Content-Disposition RFC 6266 ; nettoyage des paramètres de
  modèles WA (#132018/#131008) dans _wa_send_template. 74 tests autonomes
  (7 nouveaux), build OK. Signalé, non corrigé : bloc APScheduler jamais exécuté
  (server.py ~22426-22865, après un return) → tâches planifiées inactives.
- **Sawali lot 27 — tâches planifiées réactivées (garde-fous) + modèles WA à Flow + emojis + annotation d'images + sondages WhatsApp + facturation/bilans IA + éditeur de formulaires**
  — **publié le 2026-09-27 (deploy_seq 54 ; GitHub 47e17b9→ce753a0, code identique hors `.emergent`)** (base `d091c30` = lot 26 publié ;
  `sawali-portal-livraisons/sawali-portal-corrections_27_478eecd.patch` +
  `sawali-portal-prompt_27.md`, remplace 8e70384, 4ca6874, 6eb9527, c83fc89, cf6ef53, ae43964 non publiés ; dev `claude/lot27` 478eecd ;
  sidebar : entrée unique « Formulaires & Sondages » avec bascule dans la page). Bloc APScheduler
  (26 tâches) sorti du code mort vers `_start_scheduler` (add_job protégés,
  start garanti, jamais en preview, DISABLE_SCHEDULER, page d'état
  /api/admin/scheduler/status). Garde-fous : envois WA/SMS programmés > 3 h de
  retard annulés (motif visible) ; relance Caisse cron ≥ 6 j et ≤ 90 j ;
  suspension auto derrière `contract_auto_suspend_enabled` (off) et jamais le
  super-admin ; snapshot + PDF hebdo en thread ; ping LLM horaire. EmojiPicker
  (conversation WA, SMS, boîte unifiée) + compteur SMS Unicode. Modèles à
  bouton FLOW (ex. suivilogiciels_fr) : composant flow + flow_token ajouté dans
  _wa_send_template d'après la définition Meta (cache 1 h, jeton dans
  whatsapp_flow_sends) ; réponse nfm_reply affichée, stockée
  (whatsapp_flow_responses), événement whatsapp.flow_completed. 87 tests
  autonomes (13 nouveaux), build OK. ImageAnnotator.jsx (canvas : flèche,
  cercle, rectangle, crayon, surligneur, texte, numéros, flou ; annuler/rétablir)
  branché sur la pièce jointe image de la conversation (Contacts.jsx), testé
  navigateur (bureau + mobile). Sondages WhatsApp : routes/wa_surveys.py
  (collections wa_surveys, wa_survey_invites à jeton, wa_survey_responses,
  wa_survey_campaigns ; envoi en tâche de fond auto modèle/texte selon 24 h,
  reprise au démarrage hors preview ; résultats avec filtre période, NPS,
  par entreprise ; relance ; CSV) + pages Surveys/SurveyEditor/SurveyResults,
  SurveySendModal, PublicSurvey /s/:token ; 97 tests autonomes, E2E navigateur OK.
  Ajouts : contributeurs (/me/wa-surveys-contributors, tenant ou global),
  sondage créé pour un client (client_id admin) ; routes/portfolio_billing.py
  (tarifs + prompt par client dans AdminClientFeatures, bilans avec IA
  claude-sonnet-5 via EMERGENT_LLM_KEY, PDF reportlab, lien public, facture via
  crochet cashier.create_invoice_for_client, TVA choisie par facture par le
  Superviseur, page /portal/portfolio-invoices) ; FormEditor façon Albarka
  (même modèle de données) ; Production : Recette -> Formulation.
  Doublons auto-liluvine : auto_add_new_contact_if_enabled cherchait « +digits »
  exact -> reconnaissance sur 8 derniers chiffres. 107 tests autonomes, E2E navigateur OK. Ensuite : découpage de server.py par lots. Lot 26 : 395/395 sondes OK sur 15 min.
- **Sawali lot 518 + 518.1 — sauvegarde de 03:00 sans pic de mémoire, rapport sur Gmail** — **publié** le 2026-12-09
  (PR #671 commit 923d71d version 1.708 ; PR #672 commit 7e34159). Constat Render : oomKilled (512 Mi) presque chaque
  nuit à 03:00:08–12, juste après _scheduled_sauvegarde_complete ; le 05/12 : 361 Mo → 512 Mo de 03:01 à 03:04.
  Cause : lots de 500 documents sans limite de taille (3–4 copies) + upload R2 à 10 morceaux parallèles.
  Correctif : lot 500 docs OU 1 Mo, curseur par 100, liberer_memoire() avant/après chaque collection,
  TransferConfig(max_concurrency=2, 8 Mo), log « sauvegarde automatique RÉUSSIE ». Render : MALLOC_ARENA_MAX=2.
  518.1 : variable SAUVEGARDE_RAPPORT_EMAIL (Gmail du propriétaire) prioritaire pour le rapport quotidien.
  À vérifier le 10/12 après 03:00 : pas d'événement oomKilled, ligne RÉUSSIE dans les journaux, e-mail reçu.
- **Sawali lot 517 — Registre des erreurs rouvert au serveur WebDev (Kalanda)** — **publié** le 2026-12-09
  (PR #670, commit 1d721d7, version 1.707). 185.124.200.63 (serveur WebDev du propriétaire, relais Aizenta/Biolog/eKol)
  en liste noire → 403 en boucle depuis ≥ 01/12. Exemption liste noire pour /api/errors/ingest seulement
  (ERRORS_INGEST_IPS_AUTORISEES), doublons 10 min → OK sans fiche, frein 30/min/IP (429), réglages en cache 15 s.
  Après déploiement : 503 = Registre EN PAUSE → le propriétaire doit lever la pause dans Paramètres.
- **Sawali lot 516 — fichiers absents mémorisés + état des postes Loois** — **publié** le 2026-12-09
  (PR #669, commit f321af7, version 1.706). /api/files lents = 404 de fichiers absents de R2 (4-6 lectures R2,
  2 à la fois, jusqu'à 13 s) → marque files.absent_stockage_le (24 h, jamais sur panne R2, effacée si retour),
  module fichiers_absents.py + storage.rehydrater_statut. Mesuré : 2,6 s puis 0,2 s. support-loois/etat :
  2 index + asyncio.gather. 7 tests. Repéré : POST /api/errors/ingest 403 en rafale (Loois), antérieur.
- **Sawali lot 515 — interrogations des postes Loois allégées** — **publié** le
  2026-12-09 (ShuyahBF/Emergent PR #668 fusionnée dans render-production, commit
  9827351, version 1.705, déploiement Render live 20:08 UTC, journaux sans erreur).
  Mesure de départ (depuis 03:00) : controle-distance/poste/demande 203 726 appels /
  4 818 s ; loois-sql/prochaine 101 232 / 4 466 s. « Aucune demande » mémorisée
  60 s par poste (vidée à chaque création de demande, compteur de génération) ;
  file SQL lue sans requetes.lignes/colonnes/schema ; machines interdites en cache
  5 s, remis à zéro à la modification. 5 tests (dont un qui échoue sur l'ancien
  code). Compte rendu e-mail envoyé. Reste : re-mesurer le tableau ; ensuite
  /api/files/{id} (4,3 s moy.), support-loois/etat.
- **Sawali lot 29 — Centre de Messagerie plus rapide + mesure des temps de réponse**
  — **publié** (production deploy_seq 56 le 2026-09-27 ; GitHub : commit 6e35b75 sur conflict_230926_1008, vérifié le 2026-12-09, aussi inclus dans render-production).
  Mesure réelle (361 contacts, X-Process-Time, 3 essais) : /me/contacts 407 → 193 ms (−53 %) ;
  /me/whatsapp/unread 110 → 21 ms (−81 %) ; /me/wa-pending-imports 17 → 10 ms ;
  /me/clients-roster inchangé (~15 ms, un essai à 54 ms) (base `ec599b9` = lot 28 publié ;
  `sawali-portal-livraisons/sawali-portal-corrections_29_1ca6c11.patch` (32 Ko) +
  `sawali-portal-prompt_29.md` ; dev `claude/lot29` 1ca6c11). /me/contacts :
  last_interaction par agrégation Mongo ($sort+$limit 20000+$group sur
  phone_digits/from/to, puis même _note) au lieu de 2×20 000 docs en Python ;
  /me/wa-pending-imports : suffixes 6/7/8 chiffres du carnet en mémoire au lieu
  de _find_contact_by_phone (regex) par numéro ; _resolve_visible_client_ids
  mémorisé 60 s ; 4 index composés en tâche de fond au démarrage ; frontend :
  non-lus partagés cloche → page (événement sawali:wa-unread) ; mesure
  _PERF_STATS par modèle de route + GET /api/admin/perf/routes + tableau dans
  Santé applicative. Tests d'équivalence (8, graines fixes) ; 34 fichiers de
  tests messagerie identiques avant/après ; photo : seule la nouvelle route ;
  démarrage réel identique ; git am sans avertissement + retour arrière exact.
  Mesure « avant » demandée à l'utilisateur (console, X-Process-Time).
- **Sawali lot 28 — zone de saisie pleine largeur + découpage de server.py**
  — **publié le 2026-09-27** (GitHub db42025→ec599b9, code identique hors `.emergent` ; production deploy_seq 55, /api/health ok ; NB : /health sans /api est servi par le frontend en production) (base `ce753a0` = lot 27 publié ;
  `sawali-portal-livraisons/sawali-portal-corrections_28_057b712.patch` +
  `sawali-portal-prompt_28.md`, remplace 8fbeb16 non publié ; dev `claude/lot28`
  057b712 ; étiquette locale `sauvegarde-avant-decoupage-serverpy`).
  Contacts.jsx : barre d'outils au-dessus du champ, champ pleine largeur.
  server.py 26 464 → ~1 110 lignes : 20 parties recopiées à l'identique dans
  backend/server_parts/ (p01…p20 + README), exécutées par `_inclure_partie()`
  dans l'espace de noms de server.py (exec, globals()). Preuves : reconstruction
  octet pour octet (hors ajout empreinte p06) ; photo identique (986 routes,
  OpenAPI, startup, middlewares, globaux) ; démarrage réel base simulée : 19
  réponses identiques ; suite complète 330 fichiers comparée test par test :
  aucun écart (hors nouveau test de garde). Empreinte /api/version inclut
  server_parts. Tests lisant server.py → tests/_source_serveur.py. Patch testé :
  git am sans avertissement + retour arrière (git revert) = ce753a0 exact.
  Prompt avec procédure de retour arrière. Étapes suivantes : transformer une
  partie à la fois en vrai module (petits lots, mêmes contrôles).
  Recette lots 27 et 8 terminée par l'utilisateur le 2026-09-27 : « très bon ».
- **Albarka lot 8 — paie Burkina Faso paramétrable (cabinet + clients), retenue et arrondis des factures**
  — **publié le 2026-09-27** (v2026.8 ; GitHub 34ae308→b7eee01, code identique hors `.emergent`) (base `7b86f23` = lot 7 publié ;
  `albarka-portal-livraisons/albarka-portal-corrections_8_20283d5.patch` +
  `albarka-portal-prompt_8.md`, remplace b1465a9 non publié ; dev
  `claude/albarka-lot8` 20283d5). Moteur
  albarka_paie_moteur.py (reproduit exactement le fichier Excel CARD-IPRO ;
  défauts : franc, base IUTS centaine inf., net centaine → 300 000 / 297 000),
  modèles paie_modeles (Appliquer / Restaurer les valeurs par défaut),
  paie_employeurs (modèle + personnalisation / Restaurer les valeurs du modèle,
  employeur « cabinet » pour le personnel propre), fiche paie (catégorie,
  charges, embauche → ancienneté dès 3 ans, brut→net / net→brut), bulletins
  paie_bulletins (brouillon/validé, PDF QR, impression groupée), livre de paie
  (charges patronales CNSS 16 % + TPA 3 %, PDF/CSV), tableau lot 7 alimenté.
  Factures : round_franc demi-haut, retenue IFU 5 % / sans IFU 10 % + libellé
  (doc settings). Défauts confirmés par l'utilisateur. Après revue : net négocié
  cherché sur la fiche seule (primes du mois en plus), sans catégorie = taux
  unique, employeur « Modèle par défaut » suivi, livre d'un client supprimé
  lisible, clés de lignes uniques, double préparation sans 500. 82 tests
  autonomes, E2E navigateur OK.
- **Albarka lot 5 — design SAWALI sur tout le portail + corrections de droits**
  — **publié le 2026-09-26** (GitHub d30e280→37de42f, code identique hors
  `.emergent`/`.gitignore` ; production v2026.5) (base `36d9fc1` = lot 4 publié ;
  `albarka-portal-livraisons/albarka-portal-corrections_5_64982f0.patch` +
  `albarka-portal-prompt_5.md`, remplace 17d196a non publié ; dev
  `claude/albarka-lot5` 477001c). Corrections : gestion du personnel réservée
  à Direction/DG/Administrateur/Superviseur (faille API fermée), Administrateur
  attribuable par Superviseur et admin, contrat de test + comptes de test
  visibles entre eux, Caisse protégée par rôle côté serveur, menus DG et
  Administrateur, Personnels pour l'adresse désignée, page d'arrivée selon le
  menu, lien Rapports en double, modules fermés masqués au tableau de bord
  client ; 63 tests autonomes. Thème
  « portail » (classe `portal-ui` sur body : Space Grotesk + Geist, champs,
  cases, tableaux, cartes, menu à pastille pleine), briques shadcn restylées
  (bouton, champ, zone de texte, étiquette, case, interrupteur, liste, tableau,
  fenêtre, onglets soulignés, badge, carte), forms-core 1.1.0 (`ui.js`,
  bibliothèque en cartes à boutons colorés, titre en double bloqué), actions
  colorées dans Clients / Personnels / Dépôt ; version v2026.5. Backend
  inchangé. 30 pages parcourues sans erreur + parcours Formulaires et dépôt
  multi-clients OK. Recettes complètes : Sawali
  https://claude.ai/artifact/TX7v7c7WR7LA7S8K6p3meZ (291 points), Albarka
  https://claude.ai/artifact/CmYGd3A1QPm8guDCstdYzC (139 points, v2026.5).
- **Albarka lot 6 — statistiques graphiques des formulaires (forms-core 1.2.0)**
  — **publié le 2026-09-26** (GitHub 0cd9b25, code identique hors `.emergent` ;
  production v2026.6) (base `37de42f` = lot 5 publié ;
  `albarka-portal-livraisons/albarka-portal-corrections_6_6d9a105.patch` +
  `albarka-portal-prompt_6.md` ; dev `claude/albarka-lot6` 6d9a105). Onglet
  Stats refait (raccourcis de période, export CSV, 6 indicateurs animés, barres
  par jour / cumul, provenance, identifiés/anonymes, entonnoir des invitations,
  jours de la semaine, carte de chaleur des heures, meilleurs répondants,
  10 dernières réponses, barres ou camembert par question, étoiles, nombres au
  format français) ; bibliothèque : cartes animées, courbe 30 jours, « Les plus
  remplis » cliquable. Backend : champs ajoutés seulement. v2026.6. 63 tests
  autonomes Albarka + 12 tests forms-core OK, build OK, navigateur (bureau et
  téléphone) OK.
- **Albarka lot 7 — factures au format du cabinet, documents & modèles, tableau de paie**
  — **publié le 2026-09-26** (GitHub 4313f2e→7b86f23, code identique hors
  `.emergent`/`.gitignore` ; production v2026.7, bundle main.e0917c3c) (base : lot 6 ; `albarka-portal-livraisons/albarka-portal-corrections_7_f8aa0cf.patch`
  + `albarka-portal-prompt_7.md` ; dev `claude/albarka-lot7` f8aa0cf).
  Factures/proformas : lignes de titre + détail multi-lignes, TVA unique 18 %,
  retenue sur HT, net à payer (encaissement et espace client sur le net), PDF
  ReportLab au format du modèle Word, somme en lettres, signataire, QR code →
  page publique /verifier. Papiers à en-tête multiples (images en-tête/pied ou
  préimprimé) + réglages documents. Éditeur « comme Word » sans dépendance
  (contentEditable, HTML nettoyé côté serveur) pour les missions et les
  modèles. Documents & modèles : variables automatiques/communes/par
  destinataire, modèle « Avis de mission » fourni, génération N documents
  (PDF PyMuPDF Story + QR, Word .doc, impression groupée, dépôt espace client),
  duplication, verrouillage. Tableau de paie mensuel (grille, reprise du mois
  précédent, PDF paysage + questionnaire RH, CSV). v2026.7. 73 tests autonomes
  (10 nouveaux), build OK, navigateur OK.
- **À refaire pour** : `Site-Albarka` — **lot 1 publié et déployé en production le
  2026-09-23** (commit Emergent `ccab0b2`, identique au patch ; routes et
  frontend vérifiés sur albarka-bf.com ; premier retour réel de l'utilisateur
  le 2026-09-23 : « l'OCR avec Sonnet donne très bien » (1 facture manuscrite + 1 facture
  avec filigrane évaluées) — Sonnet 5 reste le modèle par défaut ; étape
  suivante : évaluation d'un gros volume de pièces par une secrétaire). ⚠️ Le code réellement déployé d'Albarka est
  sur la branche `conflict_030926_0658` de `ShuyahBF/albarka-portal` (et non
  `main`, qui ne contient qu'un ancien pilote) : toujours partir de cette
  branche. Base du lot 1 : `ab2926e` ; livraison :
  `albarka-portal-livraisons/albarka-portal-corrections_1_65b42c1.patch` +
  `albarka-portal-prompt_1.md` (ce dépôt). Une 1ʳᵉ version ciblant `main` a été
  refusée à juste titre par Emergent (structure absente du pod). Contenu :
  choix du modèle (Opus 5 / Sonnet 5 / Haiku 4.5 daté) sur `/admin/documents`,
  PDF scannés convertis en images (avant : « PDF illisible »), coût réel FCFA
  via `send_message_with_tools().usage` (emergentintegrations 0.2.0),
  historique `document_ocr_runs` (synthèse courante inchangée dans
  `document_syntheses` pour les rapports), évaluation 1-5 étoiles +
  corrections, tableau de bord, modèle/coût masqués aux clients. Modèle par
  défaut inchangé (Sonnet 5). Point à surveiller au 1er test réel : identifiant
  `claude-opus-5` jamais encore appelé via le proxy Emergent.
- **Contenu de l'étape** : comparer les modèles Claude (Opus 5 / Sonnet 5 /
  Haiku 4.5) sur l'extraction de pièces comptables scannées transmises par
  les clients d'un cabinet comptable — imprimées et manuscrites, souvent
  avec filigrane/tampon. Livré : prototype FastAPI + interface web avec
  choix du modèle en liste déroulante avant téléversement, coût de
  reconnaissance affiché en FCFA par pièce (calculé sur les tokens réels,
  pas une estimation), validation humaine avec calcul de précision réelle
  (distincte de la confiance auto-déclarée du modèle), tableau de bord par
  période (coût cumulé, précision moyenne, coût moyen, nb pièces) — tout en
  FCFA. Détails/limites assumées : voir `document-extraction-prototype/README.md`.
- **Non fait dans cette étape** : intégration réelle dans le site (le
  prototype est autonome, base SQLite locale) ; test en conditions réelles
  (pas de clé API disponible dans l'environnement au moment du build) ;
  autres fournisseurs LLM (GPT-4o, Gemini, Mistral OCR) — non implémentés,
  à cadrer si demandé.
- **Sawali lot 24** livré le 2026-09-25, **publié et déployé le 2026-09-25** (commit Emergent `68a931c` + `399c63f`, branche `conflict_230926_1008`, code identique à `b98e5b1` ; production : bundle `main.0b1a8212.js`, routes doublons/décisions/mark-all-read en 401, CSS des fenêtres défilantes présent)
  (base : `a708771`/`4c23f4b` Emergent = `689830c` dev ;
  `sawali-portal-livraisons/sawali-portal-corrections_24_b98e5b1.patch` +
  `sawali-portal-prompt_24.md`, remplace `…_24_f4ddc14` jamais soumis ;
  dev : branche `claude/lot24`). Contenu : non-lus limités à 30 jours +
  « Tout marquer comme lu » ; « Dernière interaction » en colonne ;
  doublons à l'enregistrement des contacts inconnus corrigés (import
  idempotent, liste nettoyée, ajout auto Liluvine nettoie l'entrée, webhook
  reconnaît les numéros sans indicatif) ; outil « Doublons » **réservé au
  superviseur** (fiche la plus complète gardée, à égalité la plus ancienne,
  suppression des seules fiches cochées, messages rattachés) ; tag
  « Relayé » fond blanc/vert ; réponses Liluvine (annonces, corrections,
  !reactions) copiées dans le fil ; journal `liluvine_wa_autoreply_log` +
  écran « Pourquoi Liluvine n'a pas répondu ? » ; fenêtres modales hautes
  défilantes (règle CSS globale + DialogContent max-h-90vh).

## ALBARKA — suspension Render et page de maintenance (2026-12-09)
- albarka-frontend (srv-db13kom0tbcc739bnv70) et albarka-backend (srv-db13kom0tbcc739bnv6g) suspendus par l'utilisateur.
- Site statique `albarka-maintenance` (srv-dccmcpu8bjmc7383jfpg) créé : dépôt ShuyahBF/Claude, branche
  claude/serene-hawking-86aesu, publication du dossier `albarka-maintenance/` (index.html + 404.html,
  toutes les adresses affichent le message), auto-deploy désactivé. https://albarka-maintenance.onrender.com
- Domaines déplacés via l'API Render (clé API Render enregistrée dans l'environnement « SAWALI
  Environnement », injectée par le proxy pour api.render.com) : albarka-bf.com et www.albarka-bf.com
  retirés d'albarka-frontend et ajoutés à albarka-maintenance le 2026-12-09 ; vérifié : toutes les
  adresses affichent la page de maintenance (www redirige vers le domaine principal).
- Réouverture (je peux la faire via l'API) : retirer les domaines d'albarka-maintenance, les remettre sur
  albarka-frontend, Resume frontend + backend, puis suspendre ou supprimer albarka-maintenance.
- RÉOUVERTURE FAITE le 2026-12-10 à 02:13 (tâche planifiée demandée par le propriétaire), via l'API Render :
  albarka-backend et albarka-frontend repris (live à 02:15:50, backend déploiement 166, lot 120.14) ; albarka-bf.com
  retiré d'albarka-maintenance (www part avec lui) puis ajouté à albarka-frontend (www ajouté automatiquement,
  nouveaux identifiants cdm-dcd0mp68bjmc73dt8g4g / cdm-dcd0mp68bjmc73dt8g50), vérifiés à 02:16:33.
  Contrôles : https://albarka-bf.com et https://www.albarka-bf.com → 200, vrai portail « ALBARKA Consulting BF »
  (aucune mention de maintenance) ; /api/health du backend → {"status":"ok"}. albarka-maintenance SUSPENDU (pas supprimé).
- 10/12/2026 : échéance du contrat ALBARKA fixée au 30/12/2026 par le propriétaire (SAWALI → plateformes temps réel → Contrats) ;
  bandeau rouge disparu chez ALBARKA (confirmé par le propriétaire). Orange prévu du 25 au 30/12 si rien n'est repoussé.

## SAWALI lot 519 et auRor web 185 — partage de SMS par WhatsApp (2026-12-09)
- Constat : partages auRor SMP-2026-000002 à 000006 (22:57 UTC) envoyés vers +226 25 65 81 65, le numéro WhatsApp
  de Liluvine lui-même. Meta répond « (#100) Invalid parameter » (un numéro WhatsApp Business ne peut pas s'écrire).
  Ce n'est pas la fenêtre de 24 h. Le modèle média `document_cabinet` attend un DOCUMENT, pas une IMAGE (erreur 132012).
- SAWALI lot 519 (ShuyahBF/Emergent PR #673, 1a1661f) : destinataire égal à une ligne WhatsApp de la plateforme →
  422 en français ; refus Meta #100 expliqué en français ; modèle média à en-tête incompatible écarté jusqu'au
  redémarrage. La reconnaissance du numéro principal demande que `wa_principal_telephone` soit renseigné.
- auRor web 185 / lot 243 (ShuyahBF/Claude PR #243, f6e5303) : bouton « 🔁 Réessayer » dans le détail d'un partage
  en échec, avec changement de destinataire (POST /api/sms-partages/{id}/reessayer, 5 essais au plus, essais
  précédents affichés, identifiants Liluvine `smspart-<id>-r<n>-…`). Refus 422 de SAWALI relayé en français.
- auRor version 186 / lot 244 (PR #244, 45b1d97, en ligne à 23:42 UTC) : refus WhatsApp (Meta) traduits en français avec
  conseil (`motif_en_francais`) ; champ pays + aide « 8 chiffres suffisent » sous le numéro. Échecs de 23:30 :
  131049 « healthy ecosystem engagement » (limite des modèles Marketing) et limite SAWALI de 20 messages/h/destinataire.
- auRor version 187 / lot 245 (PR #245, 046992f, en ligne à 23:58 UTC) : SMS partagés en texte par défaut, « Réessayer »
  compris (`garder_images=False`) ; texte découpé en messages de 850 caractères au plus (`messages_texte`, ids txt/txt2…,
  `nb_textes`) ; avertissement quand un SMS est coché en image.
- 10/12/2026 00:49–00:59 UTC : partage auRor validé par le propriétaire, après un « Bonjour » à Liluvine qui a ouvert la
  fenêtre de 24 h. SMP-000006 reçu en texte (4 messages), SMP-000005 reçu en images (envoi direct, sans modèle).

## 10/12/2026 — SAWALI lot 520 et auRor version 188 (preuve infalsifiable)
- SAWALI lot 520 (PR #674, 4fb3227, en ligne 01:26 UTC) : message long découpé par SAWALI (texte libre dans la fenêtre de 24 h, sinon modèles de 900 caractères numérotés « (k/n) »), refus 422 au-delà de 4 096.
- auRor version 188 (PR #249, lot 249, e288da8, en ligne 01:33 UTC) : code de vérification par SMS partagé, QR code discret, filigrane « auRor · CODE », lien « 🔐 Vérifier » dans le texte, page publique auror.space/v/CODE (GET /api/preuves/{code}). TEXTE_MESSAGE_MAX passe à 4 000. 402 tests backend passés. Rapport envoyé par e-mail.
- En attente : test réel par le propriétaire (partage texte + image, scan du QR).

## SAWALI — contrôle de la sauvegarde de 03:00 après le lot 518 (2026-12-10 03:30, tâche planifiée)
- Sauvegarde RÉUSSIE à 03:08:33 : 1 241 051 documents, 81,3 Mo, 514 s, fichier sauvegardes_programmees/sawali/sawali-20261210-030000.sawali.
- Aucun événement Render (pas d'oomKilled) depuis 02:55 ; mémoire de 430 Mo avant, pic 454,7 Mo (≈ 434 Mio) pour une limite
  de 512 Mio → le lot 518 a bien supprimé le pic.
- ÉCHEC du seul e-mail « [SAWALI] Sauvegarde quotidienne » : `email_service - Email send failed: SMTP : délai dépassé (6 s)`
  à 03:08:39. Même erreur le 09/12 à 08:15 et 22:58 : TOUS les envois SMTP de SAWALI expirent. Correctif proposé : choisir
  dans le super-admin (lot 52) un service d'envoi HTTPS (Brevo, Resend ou ZeptoMail) avec sa clé, saisie par le propriétaire.

## SAWALI — alerte mémoire 87 % et lot 521 (2026-12-10)
- Alerte SAWALI reçue le matin : 445,8 Mo / 512 Mo (87 %). Analyse Render : ~280 Mo au démarrage ; la sauvegarde de 03:00 laisse
  ~120 Mo occupés (330 → 454 Mo) malgré gc.collect + malloc_trim + MALLOC_ARENA_MAX ; montée de ~80 Mo/jour par paliers (09/12 : 420 Mo
  à 07:00 → 502 Mo à 19:00). 467 Mo à 05:20 → limite prévue vers 11–13 h.
- 05:31 UTC : redémarrage de sawali-backend (accord du propriétaire) → 272 Mo.
- Lot 521 (ShuyahBF/Emergent PR #675, 664480a, version 1.712, en ligne 05:39:53) : sauvegarde de 03:00 (export chiffré + envoi R2)
  dans un processus séparé `sauvegarde_processus.py` (pymongo, sans FastAPI/Motor, ~75 Mo au repos, pic mesuré ~116 Mo avec données
  simulées en mémoire) qui rend sa mémoire en s'arrêtant ; paramètres par l'entrée standard ; repli SAUVEGARDE_PROCESSUS_SEPARE=0.
  Relevé « [memoire] » : appel ou tâche planifiée qui fait monter la mémoire de ≥ 5 Mo (journal + `hausses_memoire` de GET performance/appels).
- À vérifier le 11/12 après 03:00 : « sauvegarde automatique RÉUSSIE … (processus séparé) », mémoire revenue à son niveau d'avant 03:00,
  et lecture des lignes « [memoire] » de la journée pour trouver la source de la montée.
- Constat annexe : /api/errors/ingest renvoie 503 à Loois en rafale (registre des erreurs en pause, voulu par le propriétaire).

## 2026-12-10 — Kit d'annonce ShuyahStore
- Carrousel de 6 visuels 1080×1350 (marketing/shuyahstore/shuyahstore-1..6.png) : lancement, appli reçue par WhatsApp,
  transparence (signature, autorisations), 10 applis, léger/sans compte, appel à installer.
- Page d'annonce publiée (artifact privé) : https://claude.ai/artifact/GjvWhWXKSc9njFZrTnexmU — source marketing/shuyahstore/index.html.
  Liens : APK via https://shuyahstore.store/app/com.shuyah.store (pas d'adresse « dernière version » stable pour l'APK direct),
  site https://shuyahstore.store, Liluvine https://wa.me/22625658165. Aucun formulaire de prospect.
- Textes prêts à copier : message WhatsApp, publication Facebook/LinkedIn, statut court.
- Version anglaise (10/12) : carrousel marketing/shuyahstore/en/shuyahstore-en-1..6.png ; page devenue bilingue (sélecteur FR/EN :
  visuels, libellés, textes à copier, message pré-rempli pour Liluvine). Les captures d'écran du téléphone restent en français (l'appli l'est).
- En attente de décision : formulaire « personnes intéressées » hors Facebook (sur shuyahstore.store, dépôt ShuyahBF/ShuyahStore)
  et gestion du compte publicitaire Facebook (connecteur ou jeton d'utilisateur système Meta).
- Formulaire « personnes intéressées » LIVRÉ (10/12, ShuyahStore version 48, lot 64, PR ShuyahBF/ShuyahStore#64, commit ade0e0f) :
  https://shuyahstore.store/interesse et /en/interested (source par ?src=), bienvenue WhatsApp par Liluvine dans la langue de la personne,
  alerte équipe via INTERESSES_ALERTE_WHATSAPP (à saisir dans Render), section « Personnes intéressées » + pastille dans l'administration, export CSV.
  Page d'annonce et textes : 4e lien « Je suis intéressé(e) » avec ?src=whatsapp / facebook / statut / annonce.
- Page Facebook ShuyahStore (10/12) : photo de profil 720×720 et couvertures FR/EN 1640×624 (marketing/shuyahstore/facebook/),
  texte dans la zone visible sur téléphone (≈ 1108 px centraux), rien sous la photo de profil. Variable INTERESSES_ALERTE_WHATSAPP saisie par le propriétaire (2 numéros), déployée 07:29.
  Facebook : compte publicitaire « Sawali Portfolio » attribué à l'utilisateur système (Gérer les campagnes seulement) ; Page ShuyahStore à créer ; jeton à générer.
- Assistant de la Page Facebook LIVRÉ (10/12, ShuyahStore version 49, lot 65, PR ShuyahBF/ShuyahStore#65, commit 5ac3deb) : webhook signé
  /api/meta/webhook (fermé, 503, tant que META_APP_SECRET / META_VERIFY_TOKEN ne sont pas saisis), IA sur fiche fixe, modes Arrêt/Brouillon/Auto
  (défaut Brouillon), spam masqué, alerte WhatsApp si un humain doit répondre, section d'administration + pastille.
  Constat : ANTHROPIC_API_KEY ABSENTE de shuyahstore-api (réponses de repli fixes tant qu'elle manque ; la lecture des CNIB passe aussi en revue humaine).
  Facebook : Page ShuyahStore 1583559888164092 créée (Alphasofti), utilisateur système avec Contenu/Communauté/Messages/Publicités/Statistiques ;
  jeton bloqué « Aucune autorisation disponible » → donner à l'utilisateur système un rôle sur l'application Meta + produits Messenger/Webhooks/API Marketing.
- Vérification « Render fait » (10/12, 08:47) : META_APP_SECRET, META_VERIFY_TOKEN, META_SYSTEM_TOKEN et ANTHROPIC_API_KEY présentes ; webhook ouvert
  (mauvais jeton de vérification → 403, envoi non signé → 401). Jeton système SANS expiration (choix du propriétaire).
  Lot 66 (version 50, PR ShuyahBF/ShuyahStore#66, fe24445) : boutons « Tester La Connexion À Meta » et « Abonner La Page » dans l'administration.
- Assistant Messenger ShuyahStore OPÉRATIONNEL (10/12, 15:20) : webhook Page de l'app « n8n tuto » repointé vers
  https://api.shuyahstore.store/api/meta/webhook (champs messages + feed) ; WhatsApp SAWALI inchangé (objet distinct, vérifié).
  Jeton système regénéré avec pages_manage_engagement → diagnostic 4/4 vert. Clé ANTHROPIC_API_KEY remplacée (l'ancienne → 401).
  Essai réel : message reçu, brouillon rédigé par l'IA (Haiku 5.5), réponse envoyée depuis l'admin et reçue dans Messenger.
  Mode : Brouillon. Restent : commentaire d'essai, nom d'utilisateur de Page (m.me), App Review pages_messaging (accès avancé).
- Lots 67-69 ShuyahStore (10/12, 15:54, version 53) : bouton « Ignorer » clarifié (67) ; administration qui s'affiche section par section +
  lectures en parallèle (68) ; politique de confidentialité FR/EN /confidentialite (#suppression) + effacement des données d'une personne (69).
  Commentaires Facebook validés (un commentaire écrit AU NOM de la Page est ignoré exprès). Dossier App Review publié :
  https://claude.ai/artifact/RmWKdw2CngK1bnYmKXvkwD. Constat lenteur : API Render en Oregon, base Atlas Cluster0 à Paris (EU_WEST_3),
  ~140 ms par aller-retour → déplacement de l'API à Francfort proposé (accord du propriétaire requis).

## 10/12/2026 — ShuyahStore lots 70 à 74 (version 58)
- Lot 70 : messages Facebook actualisés automatiquement (15 s).
- Lot 71 : bip d'alerte de l'administrateur sur toutes les pages.
- Lot 72 : notification Windows (onglet caché) et « (n) ShuyahStore » dans le titre de l'onglet.
- Lot 73 : entête sur une seule ligne.
- Lot 74 : webhook limité à la Page ShuyahStore (aucune interférence avec les autres Pages SAWALI / clients).
- Politiques RGPD Alphasofti réécrites (confidentialité + suppression) et envoyées pour publication sur alphasoft-i.com.

## 10/12/2026 (soir) — ShuyahStore lots 75 et 76 (version 60)
- Lot 75 : assistant Facebook en onglets (À Traiter, Envoyés, Ignorés, Échecs, Masqués, Tous) avec pastilles ; liste et textes longs dans des blocs à défilement.
- Lot 76 : liens Page Facebook (facebook.com/shuyahstore) et Messenger (m.me/shuyahstore) : pied de page, « Je suis intéressé », Confidentialité.
- Politiques Alphasofti : contact corrigé en contact@sawalismartsystems.com (3 PDF renvoyés). Rappel du renouvellement du domaine programmé le 04/01/2027.

## 11/12/2026 03:30 — SAWALI : contrôle du lot 521 (sauvegarde en processus séparé)
- Sauvegarde de 03:00 RÉUSSIE (processus séparé) : 1 242 463 documents, 81,5 Mo, 256 s. Aucun OOM ni redémarrage.
- Mémoire (limite 512 Mo) : 444 Mo avant, pic 458 Mo, 399 Mo après.
- Origines « [memoire] » depuis le 10/12 05:40 : openapi.json +42,7 Mo (principale), liluvine_agenda/wa_memoire_indexation +43 Mo, presse-plateformes/resumer +33,5 Mo, files/{id} +11,9 Mo.
- Correctif proposé : openapi.json généré une fois dans un processus séparé et servi depuis un fichier (attente de l'accord du propriétaire).

## 11/12/2026 07:11 — SAWALI lot 522 (version 1.715) : description de l'API servie depuis un fichier
- openapi.json généré par `python openapi_fichier.py` AVANT uvicorn (commande de démarrage Render modifiée, « ; » pour ne jamais bloquer), servi depuis le disque (/api/openapi.json, /api/docs, /api/redoc). Repli : calcul à la demande.
- Effet mesuré sur le vrai serveur : +4 Mo au lieu de +50 Mo. Production : fichier 1,70 Mo écrit en 18,1 s au démarrage, 3 adresses en 200.
- Prochaines causes mémoire : tâches liluvine_agenda / wa_memoire_indexation (+43 Mo), presse-plateformes/resumer (+34 Mo).

## 11/12/2026 — SAWALI lot 523 (PR #677) : Qdrant sans fastembed/onnxruntime inutiles
- Bandeau de mise à jour absent pour le lot 522 : normal, il ne signale que les nouvelles versions de l'INTERFACE (empreintes main.*.js/css) ; le lot 522 ne touchait que le serveur.
- Enquête « Liluvine » : les +42/+43 Mo du 10/12 à 08:16 ne viennent PAS de l'agenda de Liluvine ; c'est le 1er passage de la mémoire WhatsApp (wa_memoire), dont l'import de qdrant_client chargeait aussi fastembed + onnxruntime (gel de 3,3 s, sentinelle). Les deux tâches lancées à la même minute se sont partagé la même hausse dans le journal.
- Correctif : sur un serveur < 1 Go (modèle local déjà interdit), fastembed est déclaré absent. Mesuré : import qdrant_client +63 Mo -> +31 Mo. Repli : QDRANT_FASTEMBED=1. 6 tests.

## 11/12/2026 — RÈGLE PERMANENTE « blocs bien visibles » (tous les projets)
- Demande du propriétaire : « rendre toujours les blocs bien visibles en entourant chaque bloc d'un mince filet bien marqué par rapport au fond de la page ou de la fenêtre sur laquelle ils s'affichent ».
- À appliquer à TOUT nouveau bloc (carte, panneau, fenêtre, liste encadrée) de tout projet ; appliquée d'abord à ShuyahStore et SAWALI.
- ShuyahStore lot 78 (v62, PR #78, ec10ce9, en ligne 07:43) : variable --filet-bloc #475569 ; .card, conteneurs arrondis à bordure grise, blocs blancs sans bordure (outline), panneau des fenêtres.
- SAWALI : extension de la règle « cartes » du lot 136 (réglage Paramètres → « 🖼️ Cadre des cartes ») — lot 524.

## 11/12/2026 07:49–08:02 — SAWALI lots 524 à 526 et ShuyahStore lot 79
- SAWALI 524 (1.717, PR #678) : notes vocales modifiables dans « Modifier » une intervention (ajout, réenregistrement, suppression avec $unset) ; avis « serveur mis à jour » au superviseur/administrateur (validé par le propriétaire) ; extension de la règle des filets.
- SAWALI 525 (1.718, PR #679) et ShuyahStore 79 (v63, PR #79) : bordures et anneaux de couleur claire des blocs assombris (nuance 600). Filets validés par le propriétaire (« oui c'est bon »).
- SAWALI 526 (1.719, PR #680) : contacts détectés par les modèles de réponse aux publicités placés en « Prospect ». Premier rattrapage (08:02) : 184 contacts détectés, 116 marqués, 68 déjà prospects, 0 exclu, 0 à importer. Rattrapage nocturne 04:20 + bouton « Marquer Prospects ».

## 11/12/2026 — SAWALI lot 527 (PR #681) : Claude appelé sans le SDK anthropic
- Question « presse-plateformes/resumer (+34 Mo) » : les résumés de presse ne sont pas en cause. Ils payaient seulement le 1er chargement du SDK anthropic après un redémarrage (même hausse le 11/12 : +30,8 Mo pendant le contrôle de santé IA ; aucune hausse pendant les 17 résumés de 06:01–06:03 quand le SDK était déjà chargé).
- Correctif : ia_client.requete_anthropic appelle POST /v1/messages en HTTP direct (httpx, déjà chargé) ; mêmes en-têtes et corps, 2 nouvelles tentatives sur erreur passagère, flux SSE au-delà de 16 000 jetons. L'avis Claude (outils GitHub) aussi.
- Mesure locale : 5 appels dans un processus neuf, ancien +49,8 Mo, nouveau +0,6 Mo. 6 tests ; lots 53 et 91 adaptés.

## 11/12/2026 — SAWALI lot 528 (PR #682) : lien Meta pour le superviseur
- Signalement : modules Meta (Pages, Messenger, Ads) activés pour SAWALI-2S mais absents de la barre latérale du superviseur support@.
- Cause : la barre de l'espace administration (adminLinks) n'avait aucun lien vers /portal/meta.
- Correctif : lien « Meta (Facebook/Messenger/Ads) » sous Templates WhatsApp (admin/superviseur) ; routes Meta : trois modules ouverts à l'admin et au superviseur (comme /me/features). 4 tests.
- À confirmer : rattachement de support@ au client SAWALI-2S (sinon la connexion Facebook est enregistrée à son nom).

## 11/12/2026 — SAWALI lot 529 (PR #683) : Meta, commentaires et erreurs expliquées
- Vérifié en lecture seule (accord du propriétaire) : support@ EST le client SAWALI-2S (features meta_* cochées) ; connexion Facebook enregistrée le 23/06/2026 (8 pages, 14 comptes publicitaires).
- Cause des erreurs Pages/Commentaires/Ads : Graph code 190 sous-code 460 (session invalidée : mot de passe Facebook changé ou sécurité). Remède : Déconnecter puis se reconnecter dans la page Meta.
- Lot 529 : erreur Graph journalisée sans jeton et traduite (190 → se reconnecter ; 10/2xx → permission manquante), affichée dans la page ; bouton commentaires par post (lecture + réponse au nom de la Page). 4 tests.
- Story Studio n'affiche que le nombre de commentaires ; la lecture et les réponses se font dans la page Meta.

## 11/12/2026 — SAWALI lot 530 (PR #684) : Meta complet (Messenger, Ads, solde FCFA)
- Retour du propriétaire : reconnexion Facebook OK (posts et commentaires visibles sur ShuyahStore et Sawali2s).
- Messenger : fil d'une conversation + réponse au nom de la Page (fenêtre de 24 h de Facebook expliquée).
- Ads : solde dû, dépensé, plafond, reste, statut et incidents de paiement du compte, avec équivalent FCFA (taux de « Services à renouveler », EUR fixe 655,957) ; campagnes → ensembles (budget, pays, âges, dates) → publicités (texte, lien, image, bouton), créés en pause et activables avec confirmation ; statistiques par niveau.
- Comptes Ads en bleu nuit et gras ; un seul bouton « Actualiser » (recharge l'onglet ouvert). Module pur backend/meta_ads_outils.py. 7 tests.
- Story Studio : non modifié (n'affiche que le nombre de commentaires) ; question posée au propriétaire.

## 11/12/2026 — SAWALI lot 531 (PR #685) : suivi Messenger, filtres de campagnes, taux FCFA synchronisés
- Comptes Ads : liste déroulante maison, seul le nom du compte en bleu nuit gras ; « (Read-Only) », devise et statut restent en noir.
- Messenger : sens du dernier message (↙ reçu / ↗ « Vous : »), non-lus, et coches ✓ envoyé / ✓✓ distribué / ✓✓ bleu lu (webhooks message_deliveries et message_reads, réabonnement automatique des pages). Course corrigée à l'ouverture d'une conversation (erreur 100/33).
- Erreur 4841021 (pause refusée) expliquée : campagne « Booster la publication », créée par une autre application, ou rôle insuffisant sur le compte.
- Campagnes filtrées par onglets : Actives, En pause, Terminées, Problèmes, Archivées, Toutes (avec compteurs).
- Taux FCFA : xe.com n'a pas d'API gratuite → synchronisation quotidienne 06:05 (et 2 min après démarrage) depuis open.er-api.com ; EUR reste fixe 655,957 ; bouton « Synchroniser maintenant » dans Services à renouveler. 7 tests.
- Graph : SAWALI en v25.0 (réglable), ShuyahStore en v23.0 par défaut ; sans conséquence tant que la version est supportée, passage en v27.0 proposé.
- Action propriétaire : cocher message_deliveries et message_reads dans les Webhooks (objet Page) de l'application Meta.

## 11/12/2026 — SAWALI lot 532 (PR #686) : bulles Meta, sélection groupée des campagnes, liens Facebook
- Barre latérale : 3 bulles sur le lien Meta — Pages (bleu, nouveaux commentaires de visiteurs depuis la dernière ouverture de l'onglet Pages), Messenger (violet, conversations avec messages reçus à lire), Ads (rouge, comptes en incident de paiement + campagnes « avec problèmes »). Calcul côté serveur gardé 2 min.
- Messenger : « non lu(s) » remplacé par « ↙ N reçu(s) à lire » (messages reçus pas encore lus par la Page) ; ouvrir la conversation envoie « vu » à Facebook (mark_seen).
- Ads : cases à cocher, Tout cocher / décocher, pause ou activation de la sélection (refus de Facebook affiché sous chaque campagne concernée).
- Lien « Ouvrir sur Facebook » (Gestionnaire de publicités) sur chaque campagne, ensemble et publicité ; un refus de changement de statut propose les liens Gestionnaire de publicités et Rôles et accès du compte. 5 tests.

## 11/12/2026 — SAWALI lot 533 (PR #687) et ShuyahStore lot 80 (PR #80)
- Retours du propriétaire : webhooks message_deliveries et message_reads cochés ; les liens « Ouvrir sur Facebook » des campagnes s'ouvrent bien.
- SAWALI 533 (1.726) : numéro Facebook de chaque campagne, ensemble et publicité (copiable) ; recherche de campagne par numéro (même partiel) ou texte du nom, sans majuscules ni accents, compteurs des filtres alignés ; toutes les campagnes du compte chargées (pages de 100, jusqu'à 500). 2 tests. En ligne à 10:46.
- ShuyahStore 80 (v64) : API Graph de Meta en v27.0 par défaut (accord du propriétaire ; aucune variable META_GRAPH_VERSION sur Render). 219 tests backend passés. En ligne à 10:46, aucune erreur Graph dans les journaux.

## 11/12/2026 — ShuyahStore lot 81 (PR #81) et SAWALI lot 534 (PR #688)
- Retours du propriétaire : bulles Meta et sélection groupée OK ; Graph v27.0 OK sur ShuyahStore (message reçu, réponse envoyée) ; le lien « Rôles et accès » ouvrait le choix de l'entreprise puis la bonne fiche (Paramètres de l'entreprise → Comptes publicitaires → Sawali Portfolio → personnes).
- ShuyahStore 81 (v65) : la réponse à « comment s'inscrire » était la réponse de SECOURS fixe, pas l'IA (aucune trace dans les journaux : chemins « clé absente » et « JSON illisible » silencieux). Correctif : JSON de l'IA lu avec retours à la ligne (strict=False), raison du secours journalisée et affichée, bouton « Refaire la proposition ». 222 tests.
- Carte « Follow ShuyahStore on Facebook? » reçue 15 min après : envoyée par Messenger lui-même (suggestion de suivre la Page), pas par ShuyahStore.
- SAWALI 534 (1.727) : refus de pause expliqué (publication boostée — les campagnes « Publication : « … » » de la capture sont des boosts —, accès en lecture seule, incident du compte) ; compte prépayé à 0 signalé (« Erreur de paiement » chez Facebook) avec lien « Ajouter des fonds » ; badge « Publication boostée » ; lien des rôles direct avec business_id. 4 tests.

## 11/12/2026 — SAWALI lot 535 (PR #689) : badge « Publication boostée » avec espace insécable
- Retours du propriétaire : ShuyahStore, « Refaire la proposition » donne une vraie réponse de l'IA (aucun compte pour télécharger, compte développeur), envoyée à 12:26. SAWALI : le diagnostic du refus de pause s'affiche (publication BOOSTÉE + compte en incident « Paiement en souffrance »).
- Correctif : le badge violet ne s'affichait pas car Facebook écrit « Publication : » avec une espace insécable ; espaces normalisées (interface et serveur). 1 test. En ligne à 13:44.
- contact@sawalismartsystems.com : le propriétaire a contacté Kalanda.net (hébergeur) pour informations.

## 11/12/2026 20:15 — SAWALI lot 536 (PR #690) : alertes WhatsApp, « Paiement Mobile » → auRor
- Signalement : chaque alerte WhatsApp (« 👀 Visite sur Paiement Mobile ») affichait l'ancien nom au lieu d'auRor.
- Cause : le nom vient de la fiche émetteur de la plateforme dans SAWALI (db.liluvine_emetteurs.nom), restée « Paiement Mobile » ; aucun écran ne permettait de le modifier après création.
- Correctif : renommage au démarrage (idempotent) — journal 20:15:10 « 1 plateforme(s) renommée(s) » ; champ « Nom » modifiable dans la liste des émetteurs (Paramètres → Transmission WA Universelle Liluvine). 3 tests.
- 12/12/2026 : confirmé par le propriétaire, l'alerte WhatsApp affiche bien « auRor ».

## 12/12/2026 — Loois PR #379 : SAC, case « Recalculer »
- Demande : dans la fenêtre SAC (Synthèse de l'Activité Commerciale), case « Recalculer ». Cochée, le recalcul est fait ; décochée, le tableau est affiché tel quel, sans recalcul.
- Réalisation : case cochée par défaut, donc le comportement habituel est inchangé. Décochée, le bouton devient « 📂 Afficher la table SAC » : la table SAC (dernière synthèse calculée et enregistrée) est lue et affichée telle quelle, sans lecture des ventes, sans calcul ni écriture. Excel et PDF restent disponibles. « Déclaré (TTC) » n'est pas modifiable dans ce mode. « Ventes non ventilées » demande un recalcul.
- Fusionnée dans claude/upbeat-cori-kn3l1v (commit ffb82cd). Tests SAC : 18/18. Compilation Windows OK. Disponible après `.\maj.ps1`.

## 12/12/2026 — Loois PR #380 : SAC, retours du propriétaire
- « Recalculer » est décochée par défaut. Avant d'écraser une période déjà présente dans la table SAC, une confirmation est demandée (Non par défaut).
- L'année et la période filtrent la table. Les mois sont écrits avec leur année (« Janvier 2026 »). Un recalcul ne remplace que sa période, les autres sont conservées.
- « Déclaré (TTC) » est modifiable, y compris sans recalcul (estimation des écarts, rien n'est enregistré).
- Export Excel « format selon Aizenta » (modèle desireeyaro_2026-12-04) : en-tête violet #542583, Arial 8, TOTAL CA en bleu, ligne « Somme ». Onglets « SAC » et « Détail écran ».
- Fusionnée dans claude/upbeat-cori-kn3l1v (commit 7ca39e6). Tests : 1384/1384. Le propriétaire va faire le 1er test.

## 12/12/2026 — Loois PR #381 : SAC, « Déclaré (TTC) » mémorisé
- Chaque saisie du déclaré (Comptant ou Crédit d'un mois) est enregistrée automatiquement dans la table SAC, sur la ligne de sa période (« Janvier 2026 »). Une confirmation s'affiche à l'écran.
- La table SAC est créée à l'affichage comme au recalcul. Les déclarés mémorisés sont repris à l'affichage et priment sur DosTVA lors d'un recalcul.
- Fusionnée dans claude/upbeat-cori-kn3l1v (commit ee11ab7). Tests : 1385/1385.

## 12/12/2026 — Loois PR #382 : menu « Récaps/Synthèses », Résumés Journaliers TVA
- SAC : la case « Recalculer » est alignée au-dessus du champ « Année ». Cause du défaut : un commentaire de la PR #380 neutralisait sa position.
- Supervision : le bouton « Récap des Arrêts de Caisse » est remplacé par le menu « 📚 Récaps/Synthèses ▾ ». Il contient Supervision (recharge), SAC (Arrêts de Caisse), des Résumés Journaliers TVA, et Récap des Arrêts de Caisse (gardé).
- Résumés Journaliers TVA : fenêtre du Récap, source grisée « Résumé Mensuel des Dossiers TVA ». Lecture de DosTVA_Jour, avec repli sur DosTVA. Espèces = comptant TTC, Bons = crédit TTC.
- Fusionnée dans claude/upbeat-cori-kn3l1v (commit ba3db64). Tests : 1390/1390.

## 12/12/2026 — Loois PR #383 : libellé « des Résumés Dossiers TVA »
- Le choix « des Résumés Journaliers TVA » du menu Récaps/Synthèses s'appelle désormais « des Résumés Dossiers TVA », titre de la fenêtre compris. « Récap des Arrêts de Caisse » reste dans le menu (accord du propriétaire).
