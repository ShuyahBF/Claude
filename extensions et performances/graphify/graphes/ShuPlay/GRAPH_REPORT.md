# Graph Report - ShuPlay  (2026-11-28)

## Corpus Check
- Corpus is ~4,406 words - fits in a single context window. You may not need a graph.

## Summary
- 164 nodes · 300 edges · 11 communities (0 shown, 11 thin omitted)
- Extraction: 99% EXTRACTED · 1% INFERRED · 0% AMBIGUOUS · INFERRED: 2 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Community Hubs (Navigation)
- MainActivity.kt
- Presence.kt
- MainActivity
- Listener
- LogiqueTest
- Logique
- ServiceLecture.kt
- ShuPlay (lecteur audio et vidéo Android)

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 35 edges
2. `Logique` - 19 edges
3. `AdaptateurListe` - 11 edges
4. `Stockage` - 11 edges
5. `Listener` - 10 edges
6. `LogiqueTest` - 9 edges
7. `Ligne` - 7 edges
8. `ServiceLecture` - 7 edges
9. `Piste` - 6 edges
10. `Callback` - 6 edges

## Surprising Connections (you probably didn't know these)
- `AdaptateurListe` --references--> `Logique`  [EXTRACTED]
  app/src/main/java/com/shuyah/shuplay/AdaptateurListe.kt → app/src/main/java/com/shuyah/shuplay/Logique.kt
- `MainActivity` --references--> `AdaptateurListe`  [EXTRACTED]
  app/src/main/java/com/shuyah/shuplay/MainActivity.kt → app/src/main/java/com/shuyah/shuplay/AdaptateurListe.kt
- `MainActivity` --references--> `Stockage`  [EXTRACTED]
  app/src/main/java/com/shuyah/shuplay/MainActivity.kt → app/src/main/java/com/shuyah/shuplay/Stockage.kt
- `ShuPlay (lecteur audio et vidéo Android)` --references--> `Application Android seule (pas de version Windows)`  [EXTRACTED]
  README.md → CLAUDE.md

## Import Cycles
- None detected.

## Communities (11 total, 11 thin omitted)

## Knowledge Gaps
- **1 isolated node(s):** `ExoPlayer / Media3 dans ServiceLecture`
  These have ≤1 connection - possible missing edges. (Counts symbols only; 45 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **11 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `MainActivity` connect `MainActivity` to `MainActivity.kt`, `Presence.kt`, `Listener`, `LogiqueTest`, `Logique`?**
  _High betweenness centrality (0.407) - this node is a cross-community bridge._
- **What connects `ExoPlayer / Media3 dans ServiceLecture` to the rest of the system?**
  _1 weakly-connected nodes found - possible missing edges._
- **Should `MainActivity.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.08266129032258064 - nodes in this community are weakly interconnected._
- **Why does `Logique` connect `Logique` to `MainActivity.kt`, `Presence.kt`, `MainActivity`, `Listener`, `LogiqueTest`?**
  _High betweenness centrality (0.155) - this node is a cross-community bridge._
- **Should `Presence.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.0873015873015873 - nodes in this community are weakly interconnected._
- **Why does `AdaptateurListe` connect `MainActivity.kt` to `MainActivity`, `Listener`, `Logique`?**
  _High betweenness centrality (0.081) - this node is a cross-community bridge._
- **Should `MainActivity` be split into smaller, more focused modules?**
  _Cohesion score 0.1339031339031339 - nodes in this community are weakly interconnected._