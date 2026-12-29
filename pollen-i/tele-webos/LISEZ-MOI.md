# Pollen-i sur une télé LG (webOS)

Application webOS qui ouvre la télé de Pollen-i depuis l'accueil de la télé : plus de navigateur, plus d'adresse à saisir.
Elle affiche la page servie par SAWALI (`/pollen-i/tv`) : les nouveautés arrivent sans réinstaller l'application.

## Contenu
- `appinfo.json` : identité de l'application (`com.ouoba.polleni.tele`, version, icônes, touche Retour remise à la page).
- `index.html` : écran d'ouverture ; sans réseau, message et bouton « Réessayer ».
- `icon.png` (80 × 80) et `largeIcon.png` (130 × 130) : le grain de pollen.

## Fabriquer le paquet
copier `appinfo.json`, `index.html`, `icon.png`, `largeIcon.png` et `splash.png` dans un dossier vide (sans `magasin-lg/` ni ce fichier), puis `npx @webos-tools/cli ares-package --no-minify <ce dossier> -o sortie` → `com.ouoba.polleni.tele_1.0.2_all.ipk`.
À chaque version : changer `version` dans `appinfo.json` ET le `v=` de l'adresse dans `index.html`.

## Installer sur une télé (hors magasin LG)
LG n'autorise l'installation d'un fichier `.ipk` que par le « Mode développeur » :
1. Sur la télé : LG Content Store → chercher « Developer Mode » → installer → se connecter avec un compte développeur LG (gratuit, créé sur webostv.developer.lge.com) → activer « Dev Mode Status » puis « Key Server » (la télé redémarre).
2. Sur un PC du même réseau : installer « webOS Dev Manager » (logiciel graphique, github.com/webosbrew/dev-manager-desktop), ajouter la télé (adresse IP et phrase affichées par l'application Developer Mode), puis « Install » et choisir le fichier `.ipk`.
3. L'application « Pollen-i » apparaît dans le lanceur de la télé.

Limites imposées par LG : la session du Mode développeur expire (elle se prolonge dans l'application Developer Mode ou dans webOS Dev Manager) ; expirée, les applications installées ainsi sont retirées.
Diffusion durable et publique : publier l'application dans le LG Content Store (compte vendeur « LG Seller Lounge », contrôle par LG).

## À savoir
- L'application a sa propre mémoire : à sa première ouverture la télé affiche un NOUVEAU code à saisir une fois dans Pollen-i (Plus → Ma Télé).
- Touche Retour : ferme ce qui est ouvert, puis quitte l'application depuis un onglet.
