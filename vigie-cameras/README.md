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

Fabrication : `cd site && npm run construire-android` construit le site de découverte (`VITE_DEMO=1`, routes par « # ») et le copie dans `android/app/src/main/assets/demo/` (dossier généré, non commité) — à lancer **avant** de construire l'APK. Après toute modification de `passerelle/protocoles.py` : `python passerelle/exporter_reference.py` (un test vérifie la copie des protocoles).

## Recherche de tous les appareils du réseau (version 1.3.0)

« Chercher Sur Le Réseau » réunit deux méthodes : ONVIF (les caméras compatibles répondent d'elles-mêmes) et le **sondage du réseau** de la passerelle, qui liste tous les appareils qui répondent : adresse, adresse MAC **fixe** ou **aléatoire**, fabricant d'après l'adresse MAC, type estimé. Une caméra sans ONVIF (Xiaomi, Tapo…) apparaît donc aussi ; le crayon « Créer la fiche » ouvre « Nouvelle Caméra » avec l'adresse et le fabricant déjà remplis.

- Le type est une **estimation** (fabricant, ports de caméra ouverts) ; le réseau est supposé en /24 (254 adresses, le cas d'une box).
- La liste des fabricants est téléchargée une fois par la passerelle puis gardée 30 jours ; aucune adresse MAC du réseau n'est envoyée sur Internet. Sans Internet, une liste réduite (fabricants de caméras) livrée avec la passerelle sert seule.
- En mode découverte, les appareils affichés sont marqués « Exemple fictif » et portent des adresses qui n'existent sur aucun réseau réel (192.0.2.x).
