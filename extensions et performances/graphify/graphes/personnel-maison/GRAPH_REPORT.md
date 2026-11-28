# Graph Report - personnel-maison  (2026-11-28)

## Corpus Check
- 123 files · ~149,666 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 11 file(s) not represented in the graph (top: .xml 8, .properties 2, (none) 1)

## Summary
- 1981 nodes · 5635 edges · 93 communities (44 shown, 49 thin omitted)
- Extraction: 93% EXTRACTED · 7% INFERRED · 0% AMBIGUOUS · INFERRED: 379 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Community Hubs (Navigation)
- SauvegardeEnLigne
- Appareil
- MesureAr
- RecognitionListener
- DaoMaison
- ClientFamille
- Carte()
- RappelsMedicaments
- EcranMesure.kt
- Base.kt
- CaptureCamera.kt
- EcranBudgetStats()
- Dp
- EnregistreurEcran.kt
- Ecran
- MesureSurface
- FamilleNfc
- LaboNfc
- MesureSurfaceTest
- Tele
- EcransExtra.kt
- Racine()
- PlanificateurMedicaments.kt
- .p()
- EcranOuSuisJe()
- CalculsTest
- Pieces.kt
- Personnel de maison (Android)
- FamillePosition
- MesureEnDirect()
- Balises
- .suiviMois()
- MainActivity.kt
- Agenda
- PlanificateurMedicaments
- BarreEtat()
- MesureSurPhoto()
- EnregistreurEcranLogiqueTest
- .dao()
- Biometrie
- Calculs
- MiseAJourStore
- ServicePosition.kt
- Test
- audit_ecritures.py
- Flow
- EcranRepas()
- MainActivity
- FamilleCrypto
- OuSuisJe.kt
- ServiceRecepteur.kt
- EcranNoter()
- EcranRecepteur()
- BalisesTest
- Operation
- Biometrie.kt
- EtiquetteNfc
- .detections()
- .tenter()
- JournalDonnees
- ServiceCamera.kt
- ElementsPlus.kt
- file
- EcransAide.kt
- EtiquetteNfcTest
- .installer()
- Personnel
- Context
- OuSuisJeTest
- JournalPointage
- AuthenticationCallback
- .tolerance()
- .cycle()
- AgendaTest
- Test
- .instructions()
- EcranSuiviPaie.kt
- EcranTele()
- AnalyseIdentite
- LigneOperation
- .ajouterNumero()
- Etat
- Evaluation
- PrefsChiffreesTest.kt
- ChatPermanent()
- EcranAide()

## God Nodes (most connected - your core abstractions)
1. `DaoMaison` - 108 edges
2. `SauvegardeEnLigne` - 75 edges
3. `MesureSurface` - 64 edges
4. `EcranSauvegarde()` - 54 edges
5. `Carte()` - 53 edges
6. `Racine()` - 47 edges
7. `Page()` - 43 edges
8. `ClientFamille` - 39 edges
9. `Tuile()` - 39 edges
10. `MesureEnDirect()` - 36 edges

## Surprising Connections (you probably didn't know these)
- `EcranFormSociete()` --calls--> `Societe`  [INFERRED]
  app/src/main/java/org/shuyah/personnelmaison/EcransSocietes.kt → app/src/main/java/org/shuyah/personnelmaison/Base.kt
- `EcranFormPersonnel()` --calls--> `Personnel`  [INFERRED]
  app/src/main/java/org/shuyah/personnelmaison/EcransPersonnel.kt → app/src/main/java/org/shuyah/personnelmaison/Base.kt
- `noterHeure()` --calls--> `Pointage`  [INFERRED]
  app/src/main/java/org/shuyah/personnelmaison/Pointage.kt → app/src/main/java/org/shuyah/personnelmaison/Base.kt
- `EcranFichePersonnel()` --calls--> `NotePerso`  [INFERRED]
  app/src/main/java/org/shuyah/personnelmaison/EcransPersonnel.kt → app/src/main/java/org/shuyah/personnelmaison/Base.kt
- `EcranFormPersonnel()` --calls--> `HorairePersonnel`  [INFERRED]
  app/src/main/java/org/shuyah/personnelmaison/EcransPersonnel.kt → app/src/main/java/org/shuyah/personnelmaison/Base.kt

## Import Cycles
- None detected.

## Communities (93 total, 49 thin omitted)

### Community 0 - "SauvegardeEnLigne"
Cohesion: 0.06
Nodes (18): annoncer(), ChampPhrase(), dateLisible(), EcranSauvegarde(), GardeFouPhrase, Verdict, SauvegardeCrypto, Cles (+10 more)

### Community 1 - "Appareil"
Cohesion: 0.07
Nodes (26): aLeSuivi(), Bilan, depuisCurseur(), ecrireBase(), lire(), lireBase(), normaliser(), Requeteur (+18 more)

### Community 2 - "MesureAr"
Cohesion: 0.06
Nodes (3): MesureAr, Etat, Instantane

### Community 3 - "RecognitionListener"
Cohesion: 0.06
Nodes (10): CommandeVocale, RecognitionListener, CommandeVocaleLogique, Commande, ANNULER, POSER, TERMINER, Localisation (+2 more)

### Community 5 - "ClientFamille"
Cohesion: 0.14
Nodes (13): ClientFamille, Erreur, EvenementVu, ImageVue, Lien, Message, CarteCameraProche(), clickableLigne() (+5 more)

### Community 6 - "Carte()"
Cohesion: 0.16
Nodes (31): EcranBalises(), EcranLaboNfc(), EcranFormOperation(), EcranPieceOperation(), BlocDocuments(), BlocNumeros(), BlocPaiements(), BlocTaches() (+23 more)

### Community 7 - "RappelsMedicaments"
Cohesion: 0.10
Nodes (7): RappelsMedicaments, Evenement, RappelsRepas, Evenement, Repas, RappelsMedicamentsTest, RappelsRepasTest

### Community 8 - "EcranMesure.kt"
Cohesion: 0.06
Nodes (6): Affichage, chargerPhoto(), ecrireFacteur(), Enregistrement, etiquette(), lireFacteur()

### Community 9 - "Base.kt"
Cohesion: 0.09
Nodes (10): BaseDonnees, DocumentSociete, Medicament, MesureEnregistree, NotePerso, NumeroTel, PriseMedicament, ProfilUtilisateur (+2 more)

### Community 10 - "CaptureCamera.kt"
Cohesion: 0.08
Nodes (7): photo(), photoDetaillee(), StateCallback, StateCallback, raisonErreur(), FamilleImage, FamilleImageTest

### Community 11 - "EcranBudgetStats()"
Cohesion: 0.14
Nodes (8): AnalyseTicket, Article, Resultat, CalculsBudget, Listes, Totaux, EcranBudgetStats(), BudgetTest

### Community 13 - "EnregistreurEcran.kt"
Cohesion: 0.11
Nodes (3): EnregistreurEcran, ServiceEnregistrementEcran, Callback

### Community 14 - "Ecran"
Cohesion: 0.06
Nodes (36): Ecran, Agenda, Aide, Aujourdhui, Balises, Budget, BudgetStats, Correction (+28 more)

### Community 15 - "MesureSurface"
Cohesion: 0.14
Nodes (13): PanneauEcarts(), texteEcarts(), MesureSurface, Ecart, LigneEcart, Objectif, Rectangle, Reference (+5 more)

### Community 16 - "FamilleNfc"
Cohesion: 0.12
Nodes (4): CarteEtiquetteRepas(), FamilleNfc, Etat, ServiceNfcFamille

### Community 17 - "LaboNfc"
Cohesion: 0.15
Nodes (9): LaboNfc, CarteVue, Etape, GenreCarte, AVEC_CONTENU, FORMATEE_VIDE, NON_INSCRIPTIBLE, VERROUILLEE (+1 more)

### Community 18 - "MesureSurfaceTest"
Cohesion: 0.15
Nodes (3): P2, Resultat, MesureSurfaceTest

### Community 19 - "Tele"
Cohesion: 0.10
Nodes (7): Tele, Abonnement, Defi, Ecran, Formule, Reponse, Video

### Community 20 - "EcransExtra.kt"
Cohesion: 0.15
Nodes (5): Barre(), LigneEdit, PieceEdit, appeler(), Plage

### Community 21 - "Racine()"
Cohesion: 0.11
Nodes (17): EcranAgenda(), Msg, EcranAujourdhui(), couleur(), EcranBudget(), EcranFicheOperation(), EcranPlus(), Miniature() (+9 more)

### Community 22 - "PlanificateurMedicaments.kt"
Cohesion: 0.12
Nodes (5): RecepteurMedicament, RecepteurRepas, Presence, RecepteurSurveillance, SurveillanceFamille

### Community 23 - ".p()"
Cohesion: 0.21
Nodes (4): CarteCameraFamille(), CartePositionFamille(), clickableSimple(), ReglagesFamille

### Community 24 - "EcranOuSuisJe()"
Cohesion: 0.15
Nodes (4): EcranOuSuisJe(), ScanBalises, ScanCallback, Vue

### Community 25 - "CalculsTest"
Cohesion: 0.17
Nodes (6): ContratInfo, Creneau, Horaires, JourPointage, StatsMois, CalculsTest

### Community 27 - "Personnel de maison (Android)"
Cohesion: 0.10
Nodes (26): APK release livré à chaque livraison (SendUserFile), tools/audit_ecritures.py : audit de toutes les écritures, Clé permanente et publication directe dans ShuyahStore, Règle : aucun déclencheur ne porte de clause de conflit, Copie de sécurité chiffrée .pmsauv, Deux appareils : comparer avant de remplacer, Base.ecrireEtRafraichir, Base.atomique : écritures tout ou rien (+18 more)

### Community 28 - "FamillePosition"
Cohesion: 0.16
Nodes (7): PositionVue, CartePositionProche(), FamillePosition, Etat, Lieu, Position, FamillePositionNfcTest

### Community 29 - "MesureEnDirect()"
Cohesion: 0.18
Nodes (4): CorrectionPoints(), DialogueEtalonnage(), MesureEnDirect(), P3

### Community 30 - "Balises"
Cohesion: 0.12
Nodes (5): Balises, Annonce, Evenement, Lissage, Suivi

### Community 31 - ".suiviMois()"
Cohesion: 0.16
Nodes (8): StatutPaie, A_VENIR, EN_RETARD, PARTIEL, PAYE, RIEN, SuiviMois, SuiviPaieTest

### Community 34 - "Agenda"
Cohesion: 0.17
Nodes (5): Agenda, Etat, Evenement, Proposition, Reponse

### Community 37 - "BarreEtat()"
Cohesion: 0.16
Nodes (4): ChatLogique, BarreEtat(), InfosAppareil, InfosAppareilTest

### Community 38 - "MesureSurPhoto()"
Cohesion: 0.24
Nodes (10): BandeauResultat(), ChoixMesure(), copier(), DetailMesure(), DialogueEnregistrer(), DialogueObjectif(), EcranMesure(), MesuresEnregistrees() (+2 more)

### Community 40 - ".dao()"
Cohesion: 0.22
Nodes (5): Base, EcranProfil(), EcranFormSociete(), EcranListeSocietes(), LigneNumero()

### Community 43 - "MiseAJourStore"
Cohesion: 0.24
Nodes (4): BandeauMiseAJour(), MiseAJourStore, Nouvelle, MiseAJourStoreTest

### Community 45 - "Test"
Cohesion: 0.20
Nodes (3): LaboNfcLienTest, LaboNfcTest, LaboNfcTriTest

### Community 46 - "audit_ecritures.py"
Cohesion: 0.18
Nodes (7): audit(), colonnes(), ecrire(), instructions(), ligne(), main(), monde()

### Community 47 - "Flow"
Cohesion: 0.17
Nodes (4): NombrePieces, Paiement, Pointage, Versement

### Community 52 - "OuSuisJe.kt"
Cohesion: 0.17
Nodes (10): adresseResolution(), candidats(), desechapper(), Lieu, lireLieu(), plusProche(), Reponse, Echec (+2 more)

### Community 54 - "EcranNoter()"
Cohesion: 0.27
Nodes (6): EcranCorrection(), EcranCorrections(), EcranNoter(), horodatage(), ListeBornee(), Question()

### Community 55 - "EcranRecepteur()"
Cohesion: 0.32
Nodes (3): EcranRecepteur(), PresenceRecepteur, Statut

### Community 71 - "Personnel"
Cohesion: 0.25
Nodes (4): HorairePersonnel, Personnel, creneauDuJour(), horairesDe()

### Community 74 - "JournalPointage"
Cohesion: 0.43
Nodes (4): JournalPointage, Genre, noterAbsence(), noterHeure()

### Community 85 - ".ajouterNumero()"
Cohesion: 0.40
Nodes (3): enregistrerNumeros(), NumeroEdit, numerosEdit()

### Community 86 - "Etat"
Cohesion: 0.40
Nodes (5): Etat, ECHEC, EN_COURS, INFO, OK

## Knowledge Gaps
- **71 isolated node(s):** `PAYE`, `PARTIEL`, `EN_RETARD`, `A_VENIR`, `RIEN` (+66 more)
  These have ≤1 connection - possible missing edges. (Counts symbols only; 309 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **49 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Racine()` connect `Racine()` to `SauvegardeEnLigne`, `ClientFamille`, `Carte()`, `EcranBudgetStats()`, `EcranOuSuisJe()`, `MainActivity.kt`, `MesureSurPhoto()`, `.dao()`, `Biometrie`, `Calculs`, `MiseAJourStore`, `EcranRepas()`, `MainActivity`, `EcranNoter()`, `EcranRecepteur()`, `Biometrie.kt`, `.tolerance()`, `EcranTele()`, `ChatPermanent()`, `EcranAide()`?**
  _High betweenness centrality (0.076) - this node is a cross-community bridge._
- **What connects `PAYE`, `PARTIEL`, `EN_RETARD` to the rest of the system?**
  _71 weakly-connected nodes found - possible missing edges._
- **Should `SauvegardeEnLigne` be split into smaller, more focused modules?**
  _Cohesion score 0.05620915032679739 - nodes in this community are weakly interconnected._
- **Why does `DaoMaison` connect `DaoMaison` to `Personnel`, `.dao()`, `Base.kt`, `JournalPointage`, `Flow`, `LaboNfc`, `LigneOperation`, `.ajouterNumero()`, `Evaluation`, `Operation`?**
  _High betweenness centrality (0.075) - this node is a cross-community bridge._
- **Should `Appareil` be split into smaller, more focused modules?**
  _Cohesion score 0.07450444292549556 - nodes in this community are weakly interconnected._
- **Why does `Carte()` connect `Carte()` to `SauvegardeEnLigne`, `Appareil`, `ClientFamille`, `MesureSurPhoto()`, `.dao()`, `Calculs`, `EcranBudgetStats()`, `FamilleNfc`, `EcranRepas()`, `EcranTele()`, `.p()`, `Racine()`, `EcranNoter()`, `EcranRecepteur()`, `EcranOuSuisJe()`, `EcranAide()`, `FamillePosition`, `MesureEnDirect()`?**
  _High betweenness centrality (0.069) - this node is a cross-community bridge._
- **Should `MesureAr` be split into smaller, more focused modules?**
  _Cohesion score 0.05519480519480519 - nodes in this community are weakly interconnected._