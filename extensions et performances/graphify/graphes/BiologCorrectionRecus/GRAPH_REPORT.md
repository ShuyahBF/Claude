# Graph Report - BiologCorrectionRecus  (2026-11-28)

## Corpus Check
- Corpus is ~9,550 words - fits in a single context window. You may not need a graph.

## Summary
- 181 nodes · 306 edges · 10 communities (7 shown, 3 thin omitted)
- Extraction: 97% EXTRACTED · 3% INFERRED · 0% AMBIGUOUS · INFERRED: 10 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Community Hubs (Navigation)
- BiologCorrectionRecus.Modeles
- LoginForm
- AppConfig
- LigneRecu
- HfsqlConnectionManager.CreerConnexion()
- FormPrincipal
- Utilisateur
- BiologCorrectionRecus.csproj
- Biolog Correction des recus (WinForms VS

## God Nodes (most connected - your core abstractions)
1. `AppConfig` - 27 edges
2. `FormPrincipal` - 26 edges
3. `LoginForm` - 25 edges
4. `FormParametresLogiciel` - 16 edges
5. `LigneRecu` - 12 edges
6. `BiologCorrectionRecus.Modeles` - 11 edges
7. `Recu` - 11 edges
8. `Utilisateur` - 11 edges
9. `BiologCorrectionRecus.Formulaires` - 8 edges
10. `BiologCorrectionRecus.Configuration` - 7 edges

## Surprising Connections (you probably didn't know these)
- `AppConfig` --references--> `Utilisateur`  [EXTRACTED]
  BiologCorrectionRecus/Configuration/AppConfig.cs → BiologCorrectionRecus/Modeles/Utilisateur.cs
- `FormPrincipal` --references--> `Recu`  [EXTRACTED]
  BiologCorrectionRecus/Formulaires/FormPrincipal.Designer.cs → BiologCorrectionRecus/Modeles/Recu.cs
- `FormPrincipal` --references--> `Utilisateur`  [EXTRACTED]
  BiologCorrectionRecus/Formulaires/FormPrincipal.Designer.cs → BiologCorrectionRecus/Modeles/Utilisateur.cs

## Import Cycles
- None detected.

## Communities (10 total, 3 thin omitted)

### Community 0 - "BiologCorrectionRecus.Modeles"
Cohesion: 0.09
Nodes (7): Config, IniFileReader, BiologCorrectionRecus.Formulaires, BiologCorrectionRecus.Modeles, BiologCorrectionRecus.Configuration, BiologCorrectionRecus.Data, BiologCorrectionRecus

### Community 2 - "AppConfig"
Cohesion: 0.09
Nodes (20): AppConfig, ChaineConnexion, CheminExeDentalCareImportHFSQL, CheminFichierIni, ColonneId, ColonneLogin, ColonneMotDePasse, ColonneNomComplet (+12 more)

### Community 3 - "LigneRecu"
Cohesion: 0.10
Nodes (16): LigneRecu, CodeArticle, DateEmission, DateValiditeCorrigee, Designation, EstPediatrie, IdLigne, IdVente (+8 more)

### Community 4 - "HfsqlConnectionManager.CreerConnexion()"
Cohesion: 0.19
Nodes (5): HfsqlConnectionManager, RepositoryRecus, ResultatVerification, ServiceVerification, BiologCorrectionRecus.Services

### Community 6 - "Utilisateur"
Cohesion: 0.20
Nodes (6): LoginApplicationContext, Utilisateur, IdUtilisateur, Login, NomComplet, Program

### Community 7 - "BiologCorrectionRecus.csproj"
Cohesion: 0.33
Nodes (4): net8.0-windows, PdfSharpCore (1.3.65), System.Data.OleDb (8.0.0), Microsoft.NET.Sdk

### Community 9 - "Biolog Correction des recus (WinForms VS"
Cohesion: 0.50
Nodes (5): Biolog Correction des recus (WinForms VS2026), Connexion HFSQL commune a deux etages (appsettings.json + .ini), Trois hypotheses techniques a verifier (jointure medecin, joker SQL, blob), PDF corrige des recus avec ligne PEDIAT (PdfSharpCore), Protection multi-postes (WHERE EstCorrige = 0)

## Knowledge Gaps
- **41 isolated node(s):** `net8.0-windows`, `System.Data.OleDb (8.0.0)`, `PdfSharpCore (1.3.65)`, `Microsoft.NET.Sdk`, `ServeurHFSQL` (+36 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 69 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **3 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `FormPrincipal` connect `FormPrincipal` to `BiologCorrectionRecus.Modeles`, `LoginForm`, `LigneRecu`, `HfsqlConnectionManager.CreerConnexion()`, `Utilisateur`?**
  _High betweenness centrality (0.265) - this node is a cross-community bridge._
- **Are the 2 inferred relationships involving `FormPrincipal` (e.g. with `LoginApplicationContext.AfficherMenuPrincipal()` and `Program.Main()`) actually correct?**
  _`FormPrincipal` has 2 INFERRED edges - model-reasoned connections that need verification._
- **What connects `net8.0-windows`, `System.Data.OleDb (8.0.0)`, `PdfSharpCore (1.3.65)` to the rest of the system?**
  _41 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `BiologCorrectionRecus.Modeles` be split into smaller, more focused modules?**
  _Cohesion score 0.0946969696969697 - nodes in this community are weakly interconnected._
- **Why does `AppConfig` connect `AppConfig` to `BiologCorrectionRecus.Modeles`, `LoginForm`, `Utilisateur`?**
  _High betweenness centrality (0.247) - this node is a cross-community bridge._
- **Should `LoginForm` be split into smaller, more focused modules?**
  _Cohesion score 0.10984848484848485 - nodes in this community are weakly interconnected._
- **Why does `LoginForm` connect `LoginForm` to `BiologCorrectionRecus.Modeles`, `LoginForm.PanelBarreTitre_MouseDown()`, `Utilisateur`?**
  _High betweenness centrality (0.175) - this node is a cross-community bridge._