# Pollen-i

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
