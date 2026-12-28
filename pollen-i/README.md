# Pollen-i

> **28/12/2026** : le serveur est désormais dans `ShuyahBF/Emergent`, dossier `backend/pollen_i/`, servi sous `https://api.sawalismartsystems.com/pollen-i`. Les mentions « polleni-api » ci-dessous sont de l'historique.

Aide aux études : matières, horaires, planning de révision et alertes de Liluvine. Conception : [CONCEPTION.md](CONCEPTION.md).

| Dossier | Contenu |
|---|---|
| `android/` | L'application (Android natif) |
| `web/` | Maquette de la future version web (non mise en ligne) |

```bash
cd android
gradle :app:testDebugUnitTest   # calculs, parcours des écrans et alerte
gradle :app:assembleRelease     # signé si les variables ANDROID_KEYSTORE_* sont définies
```

## Actualités (1.6.0) : les mêmes éléments que sur auRor
- Onglets des catégories avec pictogramme, nom du média et drapeau fixés en haut, illustrations, pastilles « Nouveau » et « Traduit vers FR »,
  flèches haut / bas, pastille du menu, crédit des photos, réglage des catégories, médias, pays et heure du passage.
- Le téléphone lit les médias lui-même ; `serveur/presse.py` ajoute une fois par jour (6 h) les résumés faits par l'IA de SAWALI pour les
  médias proposés (route `/api/presse`, clé `LILUVINE_WA_HMAC`).

## Page du parent : carte des trajets
- Carte (Leaflet servi par `serveur/carte/`, fonds OpenStreetMap), choix de la journée, départ, dernière position, distance, durée, rejeu, tableau triable.

## Compte en ligne (1.9.0)
- Menu Plus → Mon Compte En Ligne : sauvegarde et synchronisation chiffrées sur le téléphone ; en cas de double modification, l’apprenant choisit.
- Google : variables GOOGLE_CLIENT_ID et GOOGLE_CLIENT_SECRET dans Render (polleni-api) ; URI de redirection https://polleni-api.onrender.com/api/auth/google/retour. Sans elles, le bouton est masqué.

## Évaluations (1.16.0)
- Onglet « Eval » : liste des évaluations (date et heure, matière, nombre de questions, score), bulle des évaluations à traiter.
- « Automatiques » : par matière, chaque heure, jour ou semaine, à un moment au hasard entre 7 h et 21 h (pause à 3 en attente).
- Chaque série compte dans le quota du serveur (`EVAL_QUESTIONS_PAR_MOIS`, 40 par téléphone ; `EVAL_QUESTIONS_PAR_JOUR`, 200 au total).
