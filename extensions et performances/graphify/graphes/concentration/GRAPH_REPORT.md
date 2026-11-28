# Graph Report - concentration  (2026-11-28)

## Corpus Check
- 64 files · ~51,156 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 13 file(s) not represented in the graph (top: .xml 9, .properties 2, (none) 1)

## Summary
- 869 nodes · 2148 edges · 30 communities (21 shown, 9 thin omitted)
- Extraction: 99% EXTRACTED · 1% INFERRED · 0% AMBIGUOUS · INFERRED: 29 edges (avg confidence: 0.84)
- Token cost: 0 input · 0 output

## Community Hubs (Navigation)
- Ecran()
- OngletPaiements()
- EnregistreurEcran.kt
- SectionVerifOperateur()
- MainActivity.kt
- Biometrie.kt
- Consommation
- Agenda
- .noter()
- CopieLocale.kt
- Plage
- SoldeTest
- .envoyer()
- Historique
- EcranBloque.kt
- Presence.kt
- ImportSms
- .appliquer()
- MiseAJourStore
- EcransDonnees.kt
- .controler()
- EcransPaiements.kt
- Concentration (Android, plages sans dist
- Dp
- .onCreate()

## God Nodes (most connected - your core abstractions)
1. `Ecran()` - 74 edges
2. `Reglages` - 55 edges
3. `OngletPaiements()` - 41 edges
4. `Paiements` - 32 edges
5. `SectionVerifOperateur()` - 26 edges
6. `Historique` - 20 edges
7. `OngletConsommation()` - 19 edges
8. `Agenda` - 18 edges
9. `Reseau` - 18 edges
10. `StatsPaiements` - 18 edges

## Surprising Connections (you probably didn't know these)
- `Ecran()` --calls--> `BandeauMiseAJour()`  [INFERRED]
  app/src/main/java/org/shuyah/concentration/MainActivity.kt → app/src/main/java/org/shuyah/concentration/BandeauMiseAJour.kt
- `OngletAgenda()` --calls--> `ListeBornee()`  [INFERRED]
  app/src/main/java/org/shuyah/concentration/EcranAgenda.kt → app/src/main/java/org/shuyah/concentration/ListeBornee.kt
- `OngletAgenda()` --calls--> `Section()`  [INFERRED]
  app/src/main/java/org/shuyah/concentration/EcranAgenda.kt → app/src/main/java/org/shuyah/concentration/MainActivity.kt
- `Ecran()` --calls--> `OngletAgenda()`  [INFERRED]
  app/src/main/java/org/shuyah/concentration/MainActivity.kt → app/src/main/java/org/shuyah/concentration/EcranAgenda.kt
- `SectionCopieLocale()` --calls--> `Section()`  [INFERRED]
  app/src/main/java/org/shuyah/concentration/EcranCopieLocale.kt → app/src/main/java/org/shuyah/concentration/MainActivity.kt

## Import Cycles
- None detected.

## Communities (30 total, 9 thin omitted)

### Community 0 - "Ecran()"
Cohesion: 0.08
Nodes (5): Ecran(), Reglages, Reseau, CarteSim, Version

### Community 1 - "OngletPaiements()"
Cohesion: 0.07
Nodes (18): Camembert(), francs(), Histogramme(), libelleBarre(), Liste(), OngletPaiements(), PastilleCategorie(), Paiements (+10 more)

### Community 2 - "EnregistreurEcran.kt"
Cohesion: 0.05
Nodes (9): EnregistreurEcran, ServiceEnregistrementEcran, Callback, EnregistreurEcranLogique, RecepteurExpiration, RecepteurReseau, UssdResponseCallback, ReponseUssd (+1 more)

### Community 3 - "SectionVerifOperateur()"
Cohesion: 0.06
Nodes (9): Attente, RecepteurAttente, SectionVerifOperateur(), LectureMenu, ServiceVerrou, AccessibilityButtonCallback, VerifOperateur, ListeOperationsTest (+1 more)

### Community 4 - "MainActivity.kt"
Cohesion: 0.06
Nodes (18): Appli, accesNotifications(), accessibiliteActive(), Action(), Autorisation(), batterieLibre(), Carte(), ChoixApplications() (+10 more)

### Community 5 - "Biometrie.kt"
Cohesion: 0.07
Nodes (3): Biometrie, AuthenticationCallback, AuthenticationCallback

### Community 6 - "Consommation"
Cohesion: 0.14
Nodes (5): Consommation, Intervalle, Mesure, ConsommationTest, MesuresAberrantesTest

### Community 7 - "Agenda"
Cohesion: 0.11
Nodes (8): Agenda, Etat, Evenement, Proposition, Reponse, Avis, OngletAgenda(), AgendaTest

### Community 8 - ".noter()"
Cohesion: 0.11
Nodes (5): Applications, JournalPare, JournalPareLogique, ServiceVpn, JournalPareTest

### Community 9 - "CopieLocale.kt"
Cohesion: 0.12
Nodes (14): CopieCrypto, Apercu, apercu(), compter(), copieFaite(), derniereCopie(), preparer(), reglages() (+6 more)

### Community 10 - "Plage"
Cohesion: 0.11
Nodes (9): ClassificationSms, Categorie, ALERTE, MESSAGE, PROMO, TRANSACTION, Contacts, Plage (+1 more)

### Community 11 - "SoldeTest"
Cohesion: 0.15
Nodes (3): Solde, DateLue, SoldeTest

### Community 12 - ".envoyer()"
Cohesion: 0.15
Nodes (4): EcouteurNotifications, EnvoiSawali, Bilan, EnvoiSawaliTest

### Community 16 - "Presence.kt"
Cohesion: 0.18
Nodes (4): CodesUssd, Code, Copie, Presence

### Community 17 - "ImportSms"
Cohesion: 0.19
Nodes (4): ImportSms, Bilan, Sms, ImportSmsTest

### Community 18 - ".appliquer()"
Cohesion: 0.18
Nodes (3): Pare, RecepteurPlanning, Plantage

### Community 19 - "MiseAJourStore"
Cohesion: 0.22
Nodes (4): BandeauMiseAJour(), MiseAJourStore, Nouvelle, MiseAJourStoreTest

### Community 20 - "EcransDonnees.kt"
Cohesion: 0.22
Nodes (6): BarresParJour(), CourbeRestant(), dateHeure(), jourCourt(), LigneChiffre(), OngletConsommation()

### Community 21 - ".controler()"
Cohesion: 0.17
Nodes (6): Sons, Signal, DEBUT, FIN, PAUSE, REPRISE

### Community 22 - "EcransPaiements.kt"
Cohesion: 0.19
Nodes (4): BoutonDate(), Chiffre(), dateHeure(), jour()

### Community 23 - "Concentration (Android, plages sans dist"
Cohesion: 0.21
Nodes (12): Copie de sécurité chiffrée .concsauv (PBKDF2, AES-256-GCM), Journal du pare-feu (JournalPare.kt), Publication dans ShuyahStore à chaque APK, auRor (base centrale des codes USSD), Concentration (Android, plages sans distraction), Consommation Internet et mesures aberrantes, Envoi des paiements à SAWALI par lots de 300, Niveau 1 : notifications retardées (+4 more)

## Knowledge Gaps
- **13 isolated node(s):** `TRANSACTION`, `PROMO`, `ALERTE`, `MESSAGE`, `DEBUT` (+8 more)
  These have ≤1 connection - possible missing edges. (Counts symbols only; 110 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **9 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Ecran()` connect `Ecran()` to `OngletPaiements()`, `MainActivity.kt`, `Agenda`, `.noter()`, `CopieLocale.kt`, `Plage`, `SoldeTest`, `.appliquer()`, `MiseAJourStore`, `EcransDonnees.kt`?**
  _High betweenness centrality (0.295) - this node is a cross-community bridge._
- **Are the 6 inferred relationships involving `Ecran()` (e.g. with `BandeauMiseAJour()` and `OngletAgenda()`) actually correct?**
  _`Ecran()` has 6 INFERRED edges - model-reasoned connections that need verification._
- **What connects `TRANSACTION`, `PROMO`, `ALERTE` to the rest of the system?**
  _13 weakly-connected nodes found - possible missing edges._
- **Should `Ecran()` be split into smaller, more focused modules?**
  _Cohesion score 0.08376362593230063 - nodes in this community are weakly interconnected._
- **Why does `OngletPaiements()` connect `OngletPaiements()` to `Ecran()`, `SectionVerifOperateur()`, `MainActivity.kt`, `Agenda`, `.envoyer()`, `ImportSms`, `EcransPaiements.kt`, `Dp`?**
  _High betweenness centrality (0.152) - this node is a cross-community bridge._
- **Are the 7 inferred relationships involving `OngletPaiements()` (e.g. with `SectionVerifOperateur()` and `ListeBornee()`) actually correct?**
  _`OngletPaiements()` has 7 INFERRED edges - model-reasoned connections that need verification._
- **Should `OngletPaiements()` be split into smaller, more focused modules?**
  _Cohesion score 0.06590151795631248 - nodes in this community are weakly interconnected._