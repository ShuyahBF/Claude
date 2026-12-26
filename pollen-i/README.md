# Pollen-i

Aide aux études : matières, horaires et planning de révision. Conception : [CONCEPTION.md](CONCEPTION.md).

| Dossier | Contenu |
|---|---|
| `web/` | Le site (React) : toute l'application, utilisable dans un navigateur |
| `android/` | L'application Android : elle embarque et affiche ce site, avec empreinte et rappels |

```bash
cd web && npm install
npm test                       # calculs du planning
npm run build && npm run parcours   # parcours complet dans un navigateur
npm run construire-android     # copie le site dans l'application
cd ../android && gradle :app:assembleRelease   # signé si les variables ANDROID_KEYSTORE_* sont définies
```
