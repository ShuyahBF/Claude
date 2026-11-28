# Graph Report - auto--cole-pro  (2026-11-28)

## Corpus Check
- Corpus is ~48,824 words - fits in a single context window. You may not need a graph.

## Summary
- 826 nodes · 2899 edges · 38 communities (31 shown, 7 thin omitted)
- Extraction: 100% EXTRACTED · 0% INFERRED · 0% AMBIGUOUS · INFERRED: 7 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Community Hubs (Navigation)
- api()
- entete()
- uuid
- texte()
- tarifs.py
- securite.py
- base()
- examens.py
- eleves.py
- avis.py
- package.json
- CollectionEcole
- journaliser()
- messagerie.py
- whatsapp.py
- services
- main.py
- re
- env()
- brut()
- recu_pdf()
- AutoÉcole Pro (multi-écoles, multi-pays 
- lister()
- modifier()
- lister()
- defilementTableaux.js
- modifier_mon_ecole()
- notifier()
- _traiter_reponse()
- livret()
- compteurs()
- dossier_pdf()
- retour_sawali()
- supprimer()
- heure()

## God Nodes (most connected - your core abstractions)
1. `base()` - 113 edges
2. `journaliser()` - 71 edges
3. `api()` - 67 edges
4. `useApp()` - 66 edges
5. `Bouton()` - 64 edges
6. `texte()` - 48 edges
7. `brut()` - 46 edges
8. `Texte()` - 39 edges
9. `erreur()` - 37 edges
10. `entete()` - 37 edges

## Surprising Connections (you probably didn't know these)
- `journaliser()` --calls--> `brut()`  [EXTRACTED]
  backend/app/auth.py → backend/app/db.py
- `demander()` --calls--> `journaliser()`  [EXTRACTED]
  backend/app/avis.py → backend/app/auth.py
- `traiter()` --calls--> `journaliser()`  [EXTRACTED]
  backend/app/avis.py → backend/app/auth.py
- `creer()` --calls--> `journaliser()`  [EXTRACTED]
  backend/app/ecoles.py → backend/app/auth.py
- `modifier()` --calls--> `journaliser()`  [EXTRACTED]
  backend/app/ecoles.py → backend/app/auth.py

## Import Cycles
- None detected.

## Communities (38 total, 7 thin omitted)

### Community 0 - "api()"
Cohesion: 0.08
Nodes (113): App(), BandeauVersion(), Bouton(), BoutonIcone(), STYLES, ChampMotDePasse(), Case(), Champ() (+105 more)

### Community 1 - "entete()"
Cohesion: 0.08
Nodes (43): creer_index(), definir_base(), client(), entete(), nouveau_tarif(), nouvel_eleve(), test_agence_limitee(), test_dossier_pieces_et_statut() (+35 more)

### Community 2 - "uuid"
Cohesion: 0.09
Nodes (23): alertes(), annuler_intervention(), calculer_alertes(), _consommations(), creer(), creer_intervention(), declarer_panne(), demarrer() (+15 more)

### Community 3 - "texte()"
Cohesion: 0.10
Nodes (23): _config_depuis_corps(), creer(), _liste_de_dicts(), _prefixe(), creer_session(), enregistrer_resultats(), encaisser(), _champs_vehicule() (+15 more)

### Community 4 - "tarifs.py"
Cohesion: 0.14
Nodes (4): _compter_echec(), exiger_roles(), utilisateur_courant(), fixer_ecole()

### Community 5 - "securite.py"
Cohesion: 0.08
Nodes (14): connexion(), _lire_utilisateur(), verifier_non_bloque(), creer_jeton(), hacher_mot_de_passe(), lire_jeton(), mot_de_passe_assez_fort(), _secret() (+6 more)

### Community 6 - "base()"
Cohesion: 0.13
Nodes (19): base(), numero_suivant(), _couts_visibles(), changer_statut(), creer(), creer_commande(), creer_fournisseur(), _lignes_commande() (+11 more)

### Community 7 - "examens.py"
Cohesion: 0.12
Nodes (16): controle_eligibilite(), convocation(), detail_session(), _ecole(), eligibles(), _entete_pdf(), examens_eleve(), inscrire() (+8 more)

### Community 8 - "eleves.py"
Cohesion: 0.11
Nodes (15): changer_statut(), _echeances(), _ecole(), _eleve_visible(), fiche(), _filtre_agence(), _identite(), inscrire() (+7 more)

### Community 9 - "avis.py"
Cohesion: 0.10
Nodes (12): creer_demande(), _demande_par_jeton(), demander(), _empreinte(), formulaire(), lister(), _maintenant(), _public() (+4 more)

### Community 10 - "package.json"
Cohesion: 0.09
Nodes (25): dependencies, lucide-react@0.468.0, react@18.3.1, react-dom@18.3.1, react-router-dom@6.28.0, devDependencies, autoprefixer@10.4.20, postcss@8.4.49 (+17 more)

### Community 11 - "CollectionEcole"
Cohesion: 0.12
Nodes (4): BaseEcole, CollectionEcole, _ecole_ou_erreur(), _filtre()

### Community 12 - "journaliser()"
Cohesion: 0.11
Nodes (12): journaliser(), maintenant(), creer_agence(), creer_une_agence(), retirer(), amorcer_super_admin(), supprimer(), entrant() (+4 more)

### Community 13 - "messagerie.py"
Cohesion: 0.15
Nodes (10): _contact(), conversation(), envoyer(), etat(), lister_contacts(), lister_modeles(), modifier_modele(), _public() (+2 more)

### Community 14 - "whatsapp.py"
Cohesion: 0.16
Nodes (6): _corps_signe(), _appel_http(), _champ_media(), cles_de_retour(), _envoyer_via(), signer()

### Community 15 - "services"
Cohesion: 0.11
Nodes (18): generateValue, key, sync, value, destination, source, type, services (+10 more)

### Community 16 - "main.py"
Cohesion: 0.15
Nodes (6): cycle_de_vie(), demarrage(), presence_sawali(), rappels_en_boucle(), sante(), version()

### Community 17 - "re"
Cohesion: 0.15
Nodes (7): _contact_pour_eleve(), creer_contact(), envoi_groupe(), importer_eleves(), normaliser(), normaliser_numero(), variable_cle_ecole()

### Community 18 - "env()"
Cohesion: 0.17
Nodes (8): env(), _expedier(), lancer(), poster(), canal_de_l_ecole(), configure(), envoyer(), ligne_de_l_ecole()

### Community 19 - "brut()"
Cohesion: 0.17
Nodes (8): brut(), _ecole(), ecrire_parametres(), lire_parametres(), regler_ligne(), travail(), _stats_du_jour(), decimales_ecole()

### Community 20 - "recu_pdf()"
Cohesion: 0.17
Nodes (6): annuler(), _ecole(), impayes(), lister(), _public(), recu_pdf()

### Community 21 - "AutoÉcole Pro (multi-écoles, multi-pays "
Cohesion: 0.22
Nodes (9): Architecture multi-écoles (locataire ecole_id, db.base / db.brut), AutoÉcole Pro (multi-écoles, multi-pays paramétrable), Évaluations par lien personnel à usage unique, Examens, éligibilité et progression des épreuves, Messagerie WhatsApp par Transmission universelle, Paiements, reçus PDF et impayés, Parc automobile (kilométrage, pannes, pièces, alertes), Transferts de dossiers entre agences et écoles (+1 more)

### Community 22 - "lister()"
Cohesion: 0.22
Nodes (4): lister(), lister_agences(), lister_pays(), mon_ecole()

### Community 23 - "modifier()"
Cohesion: 0.25
Nodes (4): lister(), lister_promotions(), modifier(), _public()

### Community 24 - "lister()"
Cohesion: 0.22
Nodes (4): journal(), lister(), moi(), _public()

### Community 25 - "defilementTableaux.js"
Cohesion: 0.39
Nodes (8): appliquer(), appliquerATous(), compterLignes(), conteneurDeDefilement(), fondEntete(), hauteurMax(), installerDefilementTableaux(), LIGNES_MAX

### Community 26 - "modifier_mon_ecole()"
Cohesion: 0.29
Nodes (4): modifier(), modifier_agence(), modifier_mon_ecole(), _public()

### Community 27 - "notifier()"
Cohesion: 0.29
Nodes (3): appliquer_variables(), notifier(), rappels_veille()

### Community 28 - "_traiter_reponse()"
Cohesion: 0.38
Nodes (5): creer_modele(), _maintenant(), _modeles(), _noter_message(), _traiter_reponse()

### Community 29 - "livret()"
Cohesion: 0.40
Nodes (3): livret(), planning_moniteur(), _public()

### Community 30 - "compteurs()"
Cohesion: 0.33
Nodes (3): compteurs(), _mois_precedent(), tableau()

## Knowledge Gaps
- **8 isolated node(s):** `Architecture multi-écoles (locataire ecole_id, db.base / db.brut)`, `Examens, éligibilité et progression des épreuves`, `Transferts de dossiers entre agences et écoles`, `Parc automobile (kilométrage, pannes, pièces, alertes)`, `Messagerie WhatsApp par Transmission universelle` (+3 more)
  These have ≤1 connection - possible missing edges. (Counts symbols only; 295 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **7 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `base()` connect `base()` to `entete()`, `uuid`, `texte()`, `tarifs.py`, `examens.py`, `eleves.py`, `avis.py`, `CollectionEcole`, `journaliser()`, `messagerie.py`, `re`, `brut()`, `recu_pdf()`, `lister()`, `modifier()`, `modifier_mon_ecole()`, `notifier()`, `_traiter_reponse()`, `livret()`, `compteurs()`, `dossier_pdf()`, `supprimer()`?**
  _High betweenness centrality (0.144) - this node is a cross-community bridge._
- **What connects `Architecture multi-écoles (locataire ecole_id, db.base / db.brut)`, `Examens, éligibilité et progression des épreuves`, `Transferts de dossiers entre agences et écoles` to the rest of the system?**
  _8 weakly-connected nodes found - possible missing edges._
- **Should `api()` be split into smaller, more focused modules?**
  _Cohesion score 0.08395475492249686 - nodes in this community are weakly interconnected._
- **Why does `brut()` connect `brut()` to `entete()`, `texte()`, `tarifs.py`, `securite.py`, `base()`, `examens.py`, `eleves.py`, `avis.py`, `journaliser()`, `whatsapp.py`, `main.py`, `env()`, `recu_pdf()`, `lister()`, `lister()`, `modifier_mon_ecole()`, `notifier()`, `_traiter_reponse()`, `compteurs()`, `dossier_pdf()`?**
  _High betweenness centrality (0.056) - this node is a cross-community bridge._
- **Should `entete()` be split into smaller, more focused modules?**
  _Cohesion score 0.08076923076923077 - nodes in this community are weakly interconnected._
- **Why does `journaliser()` connect `journaliser()` to `supprimer()`, `uuid`, `texte()`, `tarifs.py`, `securite.py`, `base()`, `examens.py`, `eleves.py`, `avis.py`, `messagerie.py`, `re`, `brut()`, `recu_pdf()`, `modifier()`, `modifier_mon_ecole()`, `dossier_pdf()`?**
  _High betweenness centrality (0.055) - this node is a cross-community bridge._
- **Should `uuid` be split into smaller, more focused modules?**
  _Cohesion score 0.09343200740055504 - nodes in this community are weakly interconnected._