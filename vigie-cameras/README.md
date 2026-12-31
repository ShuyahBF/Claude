# Vigie — caméras et détections

Plateforme pour **paramétrer tout type de caméra** avec les protocoles existants, puis **brancher deux détections** sur le flux vidéo :

1. **Visages** (personnes) : le visage est repéré et encadré. Aucune identification de la personne.
2. **Plaques d'immatriculation** (véhicules) : la plaque est repérée, ses caractères sont lus, le pays est estimé.

## Les trois parties

| Dossier | Rôle |
|---|---|
| `passerelle/` | Programme Python (FastAPI) à installer sur un PC du **réseau des caméras**. Il lit les flux, fait les détections, tient le journal et sert le site. |
| `site/` | Site web (React) : caméras, direct, journal des détections, réglages. Servi par la passerelle ; utilisable sur ordinateur, tablette et téléphone. |
| `android/` | Application Android : demande l'adresse de la passerelle puis affiche le site. |

Pourquoi une passerelle : un navigateur ou un téléphone ne sait pas lire le RTSP d'une caméra, et les caméras sont sur le réseau local. La passerelle fait le pont. Toutes les images sont analysées sur ce PC : rien ne part vers Internet.

## Protocoles pris en charge

RTSP et RTSPS, ONVIF (découverte des caméras du réseau et lecture automatique de leur flux), HTTP MJPEG, HTTP image fixe (JPEG), HLS, RTMP, webcam USB de la passerelle, **téléphone utilisé comme caméra** (voir ci-dessous), fichier vidéo (essai sans caméra), et toute adresse complète (SRT, UDP, RTP…). Seize fabricants sont proposés en suggestion (Hikvision, Dahua, Axis, Reolink, TP-Link Tapo…) pour pré-remplir le port et le chemin du flux.

## Installer et lancer la passerelle (Windows ou Linux, Python 3.11 ou plus)

```
cd vigie-cameras/site
npm ci
npm run build                 (fabrique site/dist, servi par la passerelle)

cd ../passerelle
pip install -r requirements.txt
uvicorn serveur:app --host 0.0.0.0 --port 8000
```

Puis ouvrir `http://<adresse du PC>:8000` : au premier lancement, le site demande de **choisir le mot de passe** d'accès.
Au premier usage de la lecture des plaques, la passerelle télécharge une fois ses modèles (11 Mo) : Internet est nécessaire ce jour-là seulement.

Les données (base `vigie.db`, vignettes, dossier `videos`) sont dans `passerelle/donnees/` (ou le dossier de la variable `VIGIE_DONNEES`).

## Vérifier

```
cd vigie-cameras/passerelle && pip install -r requirements-dev.txt && python -m pytest tests
cd vigie-cameras/site && npm test && npm run build
```

Les tests de la passerelle font tourner la chaîne complète sur une vidéo fabriquée (flux → visage détecté, plaque lue → journal).

## Sécurité et vie privée

- Rien n'est accessible sans le mot de passe (gardé sous forme d'empreinte) ; 5 essais par minute au plus.
- Le mot de passe d'une caméra ne sort jamais de la passerelle (ni dans l'API, ni dans les adresses affichées).
- Les détections sont effacées après 30 jours par défaut (réglable).
- La passerelle parle en HTTP sur le réseau local : ne pas l'exposer telle quelle sur Internet (prévoir un VPN ou un accès HTTPS).
- La vidéosurveillance et la lecture de plaques sont encadrées par la loi sur les données personnelles (déclaration, affichage d'information) : à vérifier avant une mise en service réelle.

## Utiliser un téléphone comme caméra (version 1.1.0)

1. Dans le site : « Nouvelle Caméra » → protocole **Téléphone** → Enregistrer. Rouvrez la caméra (crayon) : le **code de liaison** s'affiche (masqué, œil pour le voir ; « Nouveau Code » annule l'ancien).
2. Sur le téléphone (Android, même Wi-Fi que la passerelle) : application Vigie → « Ce Téléphone Comme Caméra » → coller le code → « Démarrer L'envoi ». L'écran reste allumé : gardez l'application ouverte et le téléphone branché.
3. La passerelle reçoit les images (`PUT /api/telephone/{id}/image`, clé du code dans l'en-tête `X-Cle-Vigie`) et branche les détections comme pour n'importe quelle caméra. « Surveillance continue » : les détections tournent dès que le téléphone envoie.

L'envoi continue **en arrière-plan et écran éteint** (service de premier plan avec notification « Arrêter »). Si l'envoi s'arrête écran éteint, réglez la batterie de Vigie sur « Sans restriction » (bouton « Régler La Batterie »). Pendant l'envoi, l'aperçu de cadrage est indisponible : arrêtez pour recadrer.

## Mode découverte (version 1.2.0)

L'application Android s'ouvre **sans adresse de passerelle** : elle affiche le site avec des données fictives (3 caméras, un journal), sans aucun accès réseau, pour découvrir toute l'interface. Réglages → « Définir L'adresse De La Passerelle » (ou le bandeau jaune) enregistre l'adresse IP ; « Retirer L'adresse (Mode Découverte) » y revient.

Depuis la version 2.0.0, l'application n'embarque plus ce site de démonstration : sans passerelle, elle fonctionne en **mode autonome** (voir plus bas). Le site de découverte reste constructible (`npm run construire-demo`, `VITE_DEMO=1`) pour une démonstration. Après toute modification de `passerelle/protocoles.py` : `python passerelle/exporter_reference.py` (un test vérifie la copie des protocoles).

## Recherche de tous les appareils du réseau (version 1.3.0)

« Chercher Sur Le Réseau » réunit deux méthodes : ONVIF (les caméras compatibles répondent d'elles-mêmes) et le **sondage du réseau** de la passerelle, qui liste tous les appareils qui répondent : adresse, adresse MAC **fixe** ou **aléatoire**, fabricant d'après l'adresse MAC, type estimé. Une caméra sans ONVIF (Xiaomi, Tapo…) apparaît donc aussi ; le crayon « Créer la fiche » ouvre « Nouvelle Caméra » avec l'adresse et le fabricant déjà remplis.

- Le type est une **estimation** (fabricant, ports de caméra ouverts) ; le réseau est supposé en /24 (254 adresses, le cas d'une box).
- La liste des fabricants est téléchargée une fois par la passerelle puis gardée 30 jours ; aucune adresse MAC du réseau n'est envoyée sur Internet. Sans Internet, une liste réduite (fabricants de caméras) livrée avec la passerelle sert seule.
- En mode découverte, les appareils affichés sont marqués « Exemple fictif » et portent des adresses qui n'existent sur aucun réseau réel (192.0.2.x).

## Mode autonome : le téléphone seul, sans passerelle (version 2.0.0)

L'application est téléchargée par tout le monde : installer une passerelle sur un PC n'est plus nécessaire. **Sans adresse de passerelle, le téléphone fait tout lui-même** ; la passerelle devient une option avancée (Réglages → « Passerelle (Option Avancée) » → « Relier Une Passerelle »).

| Fonction | Mode autonome (téléphone) | Avec une passerelle (PC) |
|---|---|---|
| Caméras RTSP, ONVIF, HLS, MJPEG, image fixe, adresse complète | oui | oui |
| Webcam USB, fichier vidéo, RTMP, téléphone comme caméra | non | oui |
| Recherche sur le réseau | ONVIF + ports de caméra (pas d'adresse MAC ni de fabricant : limite d'Android) | complète |
| Direct | écran vidéo de l'application (Media3 / ExoPlayer), « Capturer », « Enregistrer » (1 image / 5 s) | dans le site |
| Visages | repérés pendant que le direct est ouvert (ML Kit, sur le téléphone) | en continu |
| Plaques | non | oui |

**Stockage sur le téléphone** (Réglages → « Stockage Sur Ce Téléphone ») :

- **emplacement** : mémoire interne ou carte SD (dossier privé de l'application, aucune autorisation ; changer d'emplacement déplace les images) ;
- **espace réservé à Vigie** (Mo ou Go, 500 Mo par défaut) : les images ne le dépassent jamais ; si le téléphone a moins de place libre, Vigie se limite à ce qui reste ;
- **alerte** quand il reste moins de X % de cet espace (10 % par défaut) : bandeau en haut de chaque écran, notification Android et ligne de l'écran du direct ;
- **quand c'est plein** : effacer les images les plus anciennes (par défaut) ou arrêter d'enregistrer ; durée de conservation (30 jours par défaut).

Code : site `src/lib/autonome.js` (passerelle locale : mêmes chemins et réponses que la passerelle), `onvifLocal.js`, `natif.js` (pont `window.VigieAndroid.appeler` → `window.__vigieNatif`), `stockage.js`, `BlocStockage.jsx`, `AlerteStockage.jsx` ; Android `Autonome.kt` (aiguillage), `RechercheReseau.kt`, `DirectActivity.kt`, `Stockage.kt` (journal SQLite, fichiers) et `PolitiqueStockage.kt` (calculs purs).
Tests : `site/tests/autonome.test.mjs` (faux téléphone) et `gradle :app:testDebugUnitTest` (règles du stockage).

Fabrication : `cd site && npm run construire-android` construit le site autonome (`VITE_AUTONOME=1`, routes par « # ») et le copie dans `android/app/src/main/assets/autonome/` (dossier généré, non commité) — à lancer **avant** de construire l'APK.

Limites connues : la surveillance ne fonctionne que tant que l'écran du direct est ouvert ; les caméras sans flux standard (beaucoup de Xiaomi, Tapo sans RTSP activé) ne sont pas lisibles ; identification HTTP « Digest » non gérée pour MJPEG / image fixe ; ce qui est gardé est une suite d'images, pas une vidéo.

## Catalogue mondial, caméras Tuya / Smart Life et pilotage (version 2.2.0)

**60 marques des trois continents.** Dans le formulaire d'une caméra, le champ « Fabricant » propose 60 marques (Amériques, Europe,
Asie-Pacifique). En choisir une pré-remplit le port, le chemin du flux et le type de pilotage. La saisie reste libre.

**Marques qui passent par Internet.** Pour une marque qui ne se lit pas comme une caméra ordinaire, Vigie affiche le bon chemin
d'accès au lieu de laisser chercher :

| Marque | Accès | Dans Vigie |
|---|---|---|
| Tuya / Smart Life | interface officielle (Tuya Cloud) | protocole « Tuya / Smart Life » (avec une passerelle) |
| Google Nest | interface officielle (Device Access, accord Google) | pas encore pris en charge |
| Ring, Arlo | interface réservée aux partenaires agréés | non lisible |
| Verkada, Ubiquiti UniFi, Ezviz, Wyze, Eufy, TP-Link Tapo | flux local à activer dans l'application de la marque | RTSP ou « Adresse complète » |
| Xiaomi, Blink | aucune interface officielle connue | non lisible (relais go2rtc pour Xiaomi) |

**Caméra Tuya / Smart Life** (une seule fois) : sur la plateforme développeur de Tuya, créer un projet « Cloud », y autoriser le
service « IoT Video Live Stream », relier le compte Smart Life (« Link Tuya App Account »). Puis, dans Vigie : protocole
« Tuya / Smart Life », centre de données, identifiant de l'appareil, Access ID et Access Secret du projet.

**Piloter une caméra motorisée.** Dans la fiche, section « Pilotage » : choisir le type (ONVIF d'abord ; sinon Hikvision, Dahua,
Axis ou Foscam), puis « Essayer Le Pilotage » (la caméra ne bouge pas ; pour ONVIF le port est trouvé seul). Dans le direct, un pavé
apparaît : maintenir une flèche pour tourner, relâcher pour arrêter ; zoom ; positions mémorisées dans la caméra.
Le mouvement s'arrête seul après 4 secondes. En mode autonome (téléphone seul), le pilotage se fait par ONVIF.

**Limites connues.** Les chemins et ordres suivent les notices des fabricants ; ils n'ont pas été essayés sur de vraies caméras.
Le flux Tuya n'a pas été essayé sur un vrai compte. Pas de pilotage pour les caméras Tuya.
