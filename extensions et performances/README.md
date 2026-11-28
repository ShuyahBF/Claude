# Extensions et performances

Outils ajoutés à Claude pour travailler plus vite et mieux comprendre les projets. Créé le 28/11/2026.

## Graphify — graphe de connaissances d'un dossier

Transforme un dossier (code, documents, images) en graphe interrogeable : structure, liens entre fichiers, « nœuds » centraux, rapport en clair.
Commande dans Claude Code : `/graphify .` — paquet officiel PyPI **`graphifyy`** (double « y »), dépôt `Graphify-Labs/graphify`, documentation https://docs.graphify.com.
Le calcul est local (pas de serveur). Option : hook git `graphify hook install` pour reconstruire le graphe à chaque commit.

### Où il est installé
| Où | Comment | État |
|---|---|---|
| **Sessions cloud** (web, téléphone, tablette) | Script de préparation de l'environnement (`graphify/installer-graphify.sh`), exécuté à chaque NOUVELLE session | Ajouté à l'environnement « R2 Aizenta Key » (28/11/2026). Environnement « Default » : à faire dans ses paramètres (voir ci-dessous) |
| **PC Windows** | `graphify/installer-graphify-windows.ps1` (fichier unique commenté, mode d'emploi en tête) | Non testé sous Windows |

### Ajouter le script à un environnement cloud (ex. « Default »)
Dans une session, menu de l'environnement cloud dans la barre de titre → choisir l'environnement → **Edit** → champ **Setup script** → coller le contenu de `graphify/installer-graphify.sh` → enregistrer.
Le script ne s'exécute que lorsqu'un conteneur est construit à neuf (pas à la reprise d'une session) et se termine toujours normalement : un échec n'empêche jamais la session de démarrer.

### Mise à jour / retrait
- Mise à jour : `uv tool upgrade graphifyy` (ou `pipx upgrade graphifyy` sous Windows), puis `graphify install --platform claude`.
- Retrait : `graphify uninstall`.

### Sécurité
Le paquet a été vérifié sur PyPI avant installation (nom, version, dépôt). Son installateur écrit `~/.claude/skills/graphify/` et une ligne de rappel dans `~/.claude/CLAUDE.md`.
Le texte du skill est du contenu tiers : à relire lors d'une mise à jour majeure.

### Graphes déjà construits
Le dossier `graphify/graphes/` contient les graphes des **17 dépôts publics** de ShuyahBF (code + tous les `.md`), avec leurs rapports ; voir son `README.md` pour l'interrogation, le coût et les limites.
Celui de GeMAO est dans `ShuyahBF/gemao` (`graphify-out/`). Les dépôts privés ne sont pas publiés ici.

## Obsidian

Plugin Claude **« obsidian »** (skills Markdown, Bases, Canvas, Obsidian CLI) : à activer sur le compte Claude, il est alors disponible sur tous les appareils.
L'application Obsidian elle-même s'installe sur chaque appareil (PC, téléphone, tablette). Pour retrouver le même coffre partout : le placer dans un dépôt GitHub **privé**
synchronisé par le plugin Obsidian « Git » ; les sessions cloud lisent et écrivent alors dans ce dépôt (à rattacher à la session).

## Performances

Aucune mesure n'a encore été faite pour ces extensions : à compléter ici quand il y en aura (par exemple temps d'exploration d'un projet avant / après Graphify).
Pour les plateformes, voir la règle 7 du `CLAUDE.md` (toute route d'affichage < 1 s) ; GeMAO la contrôle dans Paramètres → Performances.
