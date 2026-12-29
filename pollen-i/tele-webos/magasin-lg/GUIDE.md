# Publier Pollen-i dans le magasin LG (LG Content Store) — guide pas à pas

Tout se fait dans un navigateur, sur le site « LG Seller Lounge ». Aucune commande à taper.
Durée annoncée par LG pour son contrôle : 2 à 3 semaines en moyenne. Chaque nouvelle version repasse le contrôle.

## Ce qui est prêt
| Élément | Fichier |
|---|---|
| Application | `com.ouoba.polleni.tele_1.0.2_all.ipk` |
| Icône du magasin (400 × 400) | `icone-magasin-400.png` |
| Captures (1920 × 1080) | dossier `captures/` |
| Textes de la fiche et note aux testeurs | `fiche-magasin.md` |
| Scénario des écrans (obligatoire) | `UX_Scenario_Pollen-i_1.0.2.pptx` |
| Grille d'auto-contrôle (obligatoire) | `Self_Checklist_Pollen-i_1.0.2.xlsx` |
| Politique de confidentialité | https://api.sawalismartsystems.com/pollen-i/tv/confidentialite |

## Étape 1 — Essayer l'application sur votre télé (obligatoire avant l'envoi)
Essai du 29/12/2026 sur une LG 55LJ540V (webOS 3.9) : la version 1.0.2 s'installe par webOS Dev Manager, apparaît dans le lanceur et son écran d'entrée
s'affiche en entier (la 1.0.1, déclarée en 1920 × 1080, était coupée). Les points 1 et 2 de la grille sont donc constatés.
Même jour (SAWALI lots 658 et 659) : le défilement piloté par le téléphone fonctionne sur cette télé ; captures et scénario des écrans refaits avec la nouvelle barre du haut
(logo, zoom, coccinelle, quitter) et la page « À Propos » (25 pages). Le fichier .ipk ne change pas : la page est servie par SAWALI et se recharge seule.
LG rejette un dossier dont la grille n'est pas remplie avec de VRAIS résultats. Installez le fichier `.ipk` sur la télé
(Mode développeur, voir `../LISEZ-MOI.md`), puis vérifiez les 26 points ci-dessous. Pour chacun qui fonctionne, écrivez **Pass**
dans la colonne « Test Result » de la grille (feuille 1). Les 27 autres lignes sont déjà remplies « N/A » avec leur raison.

| N° de la grille | À vérifier sur la télé |
|---|---|
| 1, 2 | L'application s'ouvre ; l'écran du code s'affiche en entier, sans rien de coupé sur les bords |
| 3 | Quitter puis rouvrir l'application : elle repart normalement |
| 5, 6, 8 | En démonstration, passer d'un onglet à l'autre : affichage correct, textes entiers, pas de clignotement |
| 7 | Le bouton choisi a un cadre orange ; l'onglet actif est blanc sur bleu marine |
| 10 | Chaque bouton fait ce que décrit le scénario des écrans |
| 11, 37 | Touche Retour : ferme la page ouverte ; depuis un onglet, quitte la démonstration ; depuis l'écran du code, quitte l'application |
| 13 | Aucun blocage de la télé pendant l'usage |
| 14 | Couper le Wi-Fi de la télé puis ouvrir l'application : message « Pas de connexion Internet » et bouton « Réessayer » |
| 26, 31, 33 | Télécommande ordinaire : les flèches déplacent le cadre, OK valide |
| 27, 28, 29, 30 | Télécommande Magic Remote : le pointeur et OK activent chaque bouton, la molette fait défiler |
| 34, 35, 36, 38, 39, 40 | Touches Accueil, Quitter (EXIT), TV en direct, volume, chiffres : comportement normal de la télé |
| 53 | (Si possible) après une réinitialisation de la télé, l'application s'ouvre et la démonstration fonctionne |

Si un point ne fonctionne pas, ne mettez pas « Pass » : dites-le-moi, je corrige avant l'envoi.

## Étape 2 — Créer le compte vendeur
1. Ouvrir http://seller.lgappstv.com et se connecter avec un compte LG.
2. Choisir le type de vendeur : **Corporate Seller** (au nom de SAWALI SMART SYSTEMS SARL, affiché comme « Company Name » dans le magasin) ou Individual Seller (nom personnel).
3. Accepter les conditions, remplir le formulaire (le pays se choisit à ce moment), valider l'e-mail reçu.

Non confirmé par les pages publiques de LG : les pièces demandées à une société, un éventuel coût, et la présence du Burkina Faso dans la liste des pays.
Vous le verrez à l'étape 3 du formulaire. Si le Burkina Faso n'est pas proposé, dites-le-moi avant d'aller plus loin.

## Étape 3 — Déposer l'application
1. Dans Seller Lounge : nouvelle application webOS TV.
2. Recopier les réglages et les textes de `fiche-magasin.md` (nom, catégorie, pays francophones, description, politique de confidentialité).
3. Envoyer le fichier `.ipk`, l'icône 400 × 400 et les captures.
4. Joindre le scénario des écrans (`.pptx`) et la grille d'auto-contrôle (`.xlsx`) : ouvrir d'abord le `.pptx` pour y écrire votre adresse e-mail (page 1).
5. Dans « Test Info » → « Enter a Note for Tester », coller la note en anglais de `fiche-magasin.md`.
6. Envoyer pour contrôle.

## Ce que LG peut refuser (et la réponse prévue)
- **Pas de compte d'essai** : la démonstration remplace le compte ; c'est écrit dans la note et dans le scénario.
- **Application sans anglais** : ne diffuser que dans les pays francophones. Une version anglaise de la télé est possible plus tard.
- **Boutons un peu bas** : LG recommande 75 pixels de haut ; les boutons de la barre du haut et les onglets du bas en font environ 67 à 70.
  C'est une recommandation, pas une obligation ; je peux les agrandir si LG le demande.
- **Page d'entrée et touche Retour** : gérée par la télé elle-même (accueil ou fenêtre « quitter » selon la version de webOS).

## Après l'approbation
L'application s'installe depuis le LG Content Store, sans Mode développeur, et ne disparaît plus.
Les écrans viennent de SAWALI : une amélioration de la télé de Pollen-i arrive sans nouveau dépôt chez LG.
Un nouveau dépôt n'est nécessaire que si le petit paquet `.ipk` change (icône, écran d'ouverture, adresse).
