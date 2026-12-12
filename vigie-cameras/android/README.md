# Vigie — application Android

## À quoi sert l'application

Vigie est une plateforme de paramétrage de caméras IP (RTSP, ONVIF…) avec détection de visages et de plaques.
Une **passerelle** (serveur installé sur un PC du réseau local des caméras) sert le site complet sur `http://<adresse>:8000`.

Depuis la version 2.0.0, l'application fonctionne **seule** (mode autonome, voir le README de `vigie-cameras/`) : sans adresse de passerelle,
elle affiche le site embarqué (`assets/autonome/`) et gère elle-même les caméras, le direct et le stockage des images
(`Autonome.kt`, `RechercheReseau.kt`, `DirectActivity.kt`, `Stockage.kt`, `PolitiqueStockage.kt`). Avant de construire l'APK :
`cd ../site && npm run construire-android`.

Avec une passerelle (option avancée), elle redevient une simple **coquille** :

1. Réglages → « Relier Une Passerelle » demande l'**adresse de la passerelle** (exemple : `http://192.168.1.20:8000`), la vérifie
   (`GET <adresse>/api/version`, la réponse doit contenir `"application":"vigie"`) et la garde sur le téléphone ;
2. ensuite, elle affiche le site de la passerelle en plein écran.

Si la passerelle ne répond pas, un écran « Passerelle injoignable » propose « Réessayer » et « Changer L'adresse ».
Le téléphone doit être sur le même réseau Wi-Fi que le PC de la passerelle.

Le site peut appeler deux fonctions de l'application (seulement depuis l'adresse enregistrée de la passerelle) :

| Appel JavaScript | Effet |
|---|---|
| `window.VigieAndroid.changerAdresse()` | ouvre l'écran « Adresse De La Passerelle » |
| `window.VigieAndroid.versionApplication()` | rend le numéro de version de l'application (ex. `"1.0.0"`) |

## Comment la construire

Il faut Java 17 ou plus, Gradle 8.9 ou plus et le SDK Android (plateforme `android-35`, `build-tools;35.0.0`).

```bash
export ANDROID_HOME=/chemin/du/sdk/android
cd vigie-cameras/android
gradle :app:assembleRelease
```

L'APK est produit dans `app/build/outputs/apk/release/`.
À chaque livraison : augmenter `versionCode` de 1 et `versionName` dans `app/build.gradle.kts`.

## Signature : clé permanente de ShuyahStore

Aucune clé ni mot de passe n'est dans le dépôt. La signature se fait avec la **clé permanente de ShuyahStore**, donnée par 4 variables
d'environnement (ou propriétés Gradle `-P…`) :

| Variable | Contenu |
|---|---|
| `ANDROID_KEYSTORE_FILE` | chemin du fichier de clés (`.p12`) |
| `ANDROID_KEYSTORE_PASSWORD` | mot de passe du fichier de clés |
| `ANDROID_KEY_ALIAS` | nom de la clé dans le fichier |
| `ANDROID_KEY_PASSWORD` | mot de passe de la clé |

- Les 4 variables sont présentes et le fichier existe : l'APK est signé. Vérifier avant de livrer :
  `apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk` doit afficher « CN=ShuyahStore ».
- Une variable manque : l'APK sort **non signé** (`app-release-unsigned.apk`). Il sert seulement à vérifier que la compilation passe ;
  il ne s'installe pas et ne se livre pas.
- Il n'existe aucune option pour signer avec une clé de test.
