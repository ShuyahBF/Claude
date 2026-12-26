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
