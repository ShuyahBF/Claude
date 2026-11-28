# Graphes de connaissances des dépôts publics de ShuyahBF

Construits le 28/11/2026 avec Graphify (paquet `graphifyy`) : **code** (extraction par arbre syntaxique, locale et gratuite) et **tous les fichiers `.md` / `.MD`** (extraction par Claude).
Un dossier par dépôt : `GRAPH_REPORT.md` (rapport lisible : nœuds centraux, communautés, liens surprenants, questions suggérées) et `graph.json.gz` (le graphe).

| Dépôt | Nœuds | Liens | graph.json.gz |
|---|---:|---:|---:|
| `albarka-portal` | 11027 | 26001 | 0.75 Mo |
| `auto--cole-pro` | 826 | 2899 | 0.06 Mo |
| `BiologCorrectionRecus` | 181 | 306 | 0.01 Mo |
| `Claude` | 4438 | 10429 | 0.31 Mo |
| `concentration` | 869 | 2148 | 0.06 Mo |
| `dialyse` | 1920 | 6148 | 0.14 Mo |
| `Emergent` | 28138 | 69320 | 2.03 Mo |
| `Loois-MAJ` | 1 | 0 | 0.00 Mo |
| `personnel-maison` | 1981 | 5635 | 0.15 Mo |
| `reglesmetier_claude` | 6 | 5 | 0.00 Mo |
| `sawali-bfmobility` | 1158 | 3214 | 0.08 Mo |
| `ShuPlay` | 164 | 300 | 0.01 Mo |
| `shuTest1` | 15 | 2 | 0.00 Mo |
| `Shuyah` | 1 | 0 | 0.00 Mo |
| `ShuyahStore` | 2080 | 5441 | 0.15 Mo |
| `site-meetafrican` | 2890 | 7416 | 0.21 Mo |
| `telecom-boutique` | 4630 | 13416 | 0.33 Mo |

Le graphe de **GeMAO** est dans son propre dépôt (`ShuyahBF/gemao`, dossier `graphify-out/`).

## Interroger un graphe
```
gunzip -k "<dépôt>/graph.json.gz"
graphify query "ta question" --graph "<dépôt>/graph.json"
graphify explain "NomDuNœud" --graph "<dépôt>/graph.json"
```
Dans Claude Code, `/graphify query "ta question"` dans un dossier qui contient `graphify-out/graph.json`.

## Ce qui n'est PAS dans ces graphes (choix volontaires)
- **Images, PDF et vidéos** (environ 350 fichiers) : une image coûte un sous-agent à vision. Fichiers `.txt`, `.html` et autres documents non-`.md` aussi.
- **Liens entre dépôts** : chaque graphe est celui d'un seul dépôt (quelques dizaines de liens entre dépôts ont été écartés).
- **Dépôts privés** (ZandGo, Aizenta, Loois, deplaces-internes, DentalCare, e-Kol) : volontairement NON publiés ici, ce dépôt étant public.
- **Dépôts absents** : `NewRepo` (vide) et `shuyah-mirror` (accès refusé par le contrôle de la session).

## Coût et limites (à lire)
- Extraction des `.md` par sous-agents : environ **2,9 millions de jetons** au total pour les 24 dépôts. Le champ « Token cost : 0 » des rapports est inexact : le pilote automatique n'a pas relevé la consommation réelle.
- Les communautés sont nommées d'après leur nœud le plus connecté (pas de noms rédigés à la main) : certains noms sont techniques.
- Les rapports d'Emergent, albarka-portal et Claude n'ont pas de `graph.html` (graphes de plus de 5 000 nœuds).
- Le graphe se périme quand le code change : `/graphify <dossier> --update`, ou `graphify hook install` pour le reconstruire à chaque commit.
- Le décompte de nœuds annoncé par un sous-agent peut différer du nombre réel : le tableau ci-dessus vient des fichiers, pas des rapports des sous-agents.
