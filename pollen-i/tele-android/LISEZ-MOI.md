# Pollen-i Télé (Android TV)

Application Android (`com.ouoba.polleni.tele`) qui ouvre la télé de Pollen-i depuis le lanceur d'une télé Android TV / Google TV
(elle s'installe aussi sur une tablette). Elle affiche la page servie par SAWALI (`/pollen-i/tv`) : les nouveautés arrivent sans mise à jour.

- `MainActivity.kt` : la fenêtre web, la télécommande (OK = Entrée, Retour = fermer puis quitter), le message sans réseau.
- `Regles.kt` : règles pures testées (`ReglesTest`) : adresse ouverte, adresses permises, touches.
- Aucune autorisation autre qu'Internet ; seule la télé de Pollen-i peut s'ouvrir dans l'application.

Compilation : `gradle testDebugUnitTest assembleRelease` (clé permanente de ShuyahStore dans les variables `ANDROID_KEYSTORE_*`).
Version : `versionCode` + 1 et `versionName` à chaque APK livré ; publication dans ShuyahStore.

À sa première ouverture, la télé affiche un NOUVEAU code à saisir une fois dans Pollen-i (Plus → Ma Télé).
