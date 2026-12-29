# Pollen-i — plateforme d’aide aux études : dossier de conception (v0.2)

> **28/12/2026** : le serveur est désormais dans `ShuyahBF/Emergent`, dossier `backend/pollen_i/`, servi sous `https://api.sawalismartsystems.com/pollen-i`. Les mentions « polleni-api » ci-dessous sont de l'historique.

Nom : **Pollen-i**. Public : élèves, étudiants (dont LMD), candidats libres.

## 1. Fonctions

| Domaine | Contenu |
|---|---|
| Compte | Nom et prénom (ex. « BADINI Awa »), classe ou filière, numéro WhatsApp, connexion par mot de passe / PIN, biométrie ou Google |
| Niveau | Simple / Moyen / Avancé, modifiable à tout moment, global ou par matière |
| Matières | Coefficient facultatif (1 par défaut) ; LMD : Semestre → UE → ECUE avec crédits |
| Cours et sujets | Photos du cahier, OCR, relecture et correction par l'apprenant, classement par matière et chapitre |
| Programme de l'année | Saisi ou photographié ; suivi « vu / à revoir / maîtrisé » par chapitre |
| Planning | Semaine et jour, par heure et période (matin, après-midi, soir), rappels |
| Liluvine | Questions au niveau choisi, explications, rappels, bilan hebdomadaire (application et WhatsApp) |
| IA | Complément de cours, schémas, corrections, annotations |
| Suivi | Notes de révision, progression par matière, points faibles, régularité |

Ajouts proposés :

- **Répétition espacée** : une notion revient à J+1, J+3, J+7, J+21 ; une notion ratée revient plus tôt.
- **Compte à rebours des examens** et mode « examen blanc » chronométré.
- **Hors connexion** : planning, cours et fiches lisibles sans Internet.
- **Espace parent ou tuteur** (facultatif) : assiduité et progression seulement.
- **Export PDF** du planning et des fiches.

## 2. Planning : l'exemple fourni

| Horaire | Lundi | Mardi | Mercredi | Jeudi | Vendredi | Samedi | Dimanche |
|---|---|---|---|---|---|---|---|
| 7h-10h | Mathématiques | Français | Physique-chimie | Philosophie | SVT | Histoire-géographie | |
| 15h-17h | Mathématiques | Français | Culture générale | Philosophie | Psychotechnique | Histoire-géographie | |
| 19h-20h | Économie / Droit | | Culture générale | | | | |

Sport : mercredi soir et dimanche soir. Total : 32 h d'étude.

À signaler par l'application sur cet exemple : **mercredi soir**, la culture générale (19h-20h) et le sport se chevauchent peut-être.

### Règle de génération

1. L'apprenant indique ses créneaux libres et ses activités bloquées (sport, cours, repos).
2. Poids d'une matière = coefficient (ou crédits) × facteur de difficulté (de 1 à 1,5 selon les scores).
3. Heures d'une matière = heures disponibles × poids / somme des poids, arrondies à l'heure, avec au moins 1 h par matière.
4. Placement : matières exigeantes aux heures où l'apprenant est le plus efficace ; pas plus d'un bloc de la même matière par jour quand c'est possible.
5. Les 20 dernières minutes d'un bloc long servent à revoir une notion ancienne.
6. Le planning reste modifiable à la main ; un créneau manqué est reporté.

Le calcul du planning se fait sur le téléphone, sans IA ni Internet : résultat immédiat, gratuit et vérifiable.

### Sécurité et alertes (ajouts de la version 1.1)

- **Son de l'alerte** : volume, sonnerie ou musique du téléphone, avec ou sans le mode silencieux.
- **Trajets** : désactivés par défaut ; notification visible tant que c'est actif ; points gardés 30 jours sur le téléphone ; partage seulement à la demande. Le suivi en direct par un parent demandera le serveur et l'accord explicite de l'apprenant et du parent.
- **Photos des cours** : avancées au lot 1 (matière, chapitre, note). La lecture du texte (OCR) reste au lot 2.

### Ajouts de la version 1.2

- **Barre « Pollen-i »** sur tous les écrans ; **Partager** (fichier d'installation) depuis le profil.
- **Échéances** : rappels avant et le jour même, répétition, montant facultatif.
- **Actualités** : flux RSS lus directement par le téléphone, médias modifiables.
- **Médicaments** : heures de prise, cases à cocher, rappels ; aucun conseil médical.
- **Météo** : Open-Meteo (gratuit pour un usage non commercial seulement : à revoir avant de vendre des abonnements).
- **Journal intime** : chiffré sur le téléphone. La conversation avec Liluvine, coach, attend le serveur (lot 2).

### Version 1.3 : suivi par un parent

- L'apprenant invite (lien), le parent accepte sur une page web ; chacun peut arrêter et effacer.
- Positions chiffrées par le téléphone (la clé est dans le lien, jamais sur le serveur) ; effacement après 7 jours sans envoi.
- Reprise après redémarrage si la localisation est « toujours autorisée ».
- Serveur `serveur/` (FastAPI, Render « polleni-api »), variable `MONGO_URL` (MongoDB Atlas).

## Version 1.4 — invitation du parent par Liluvine, bannières publicitaires

- **Invitation WhatsApp** : l'apprenant saisit le numéro du parent ; le serveur Pollen-i fait écrire Liluvine (SAWALI,
  émetteur `polleni`, requête signée avec `LILUVINE_WA_HMAC`). Texte fixe, seul le nom change ; 3 envois par suivi,
  3 par numéro et par jour ; STOP du destinataire respecté. Le parent accepte sur la page web. Le partage manuel reste en secours.
- **Confidentialité** : le lien contient la clé de lecture. Avec Liluvine il passe par le serveur Pollen-i, SAWALI et
  WhatsApp : les positions restent chiffrées en base, mais on ne peut plus dire que ces serveurs ne pourraient pas les lire.
- **Bannières** : régie de SAWALI, emplacement `polleni`, sur la page d'accueil (Planning) ; relais par le serveur
  (`/api/publicites`), aucune donnée de l'apprenant envoyée. Public souvent mineur : n'y placer que des annonces adaptées.
- **À activer** : dans SAWALI, créer l'émetteur `polleni` et saisir sa clé sur Render (service polleni-api) ; dans la
  régie, créer les bannières à l'emplacement « Pollen-i ».

## Version 1.5 — le parent répond par deux boutons WhatsApp

- SAWALI (lot 627) envoie le modèle Meta « invitation_suivi » : « Accepter » / « Plus tard ».
- « Accepter » (depuis le numéro invité seulement) : SAWALI prévient Pollen-i (retour signé), le suivi commence ; le lien du
  message sert ensuite à voir les trajets (un seul navigateur). « Plus tard » : rien n'est activé, l'apprenant le voit.
- **À activer** : créer le modèle dans SAWALI (Paramètres → Transmission WA Universelle), attendre l'approbation de Meta, et
  saisir l'URL de retour de l'émetteur `polleni` : `https://polleni-api.onrender.com/api/webhooks/liluvine-retour`.

## 3. Niveau de compréhension

| Niveau | Questions | Explications |
|---|---|---|
| Simple | QCM, vrai / faux, une étape à la fois | Mots courants, exemples concrets |
| Moyen | Réponses courtes, petits exercices | Définitions et méthode |
| Avancé | Problèmes, dissertations, sujets types | Raisonnement complet, rigueur |

L'application peut **proposer** un changement de niveau d'après les scores ; l'apprenant décide.

## 4. Architecture

- **Application** : Android natif (Kotlin, Jetpack Compose), base locale Room, fonctionne sans Internet.
- **Alertes** : Liluvine prévient avant la séance, à l'heure, puis demande à la fin si elle est faite (son, vibration, bandeau), même application fermée. Des notifications envoyées par le serveur pourront s'y ajouter au lot 2.
- **Version web** : prévue plus tard, après le serveur ; une première maquette est dans `web/`.
- **Serveur** : Python FastAPI sur Render, base MongoDB Atlas.
- **IA** : appelée par le serveur seulement (aucune clé dans l'application), avec un quota par formule.
- **OCR** : lecture des photos par une IA de vision côté serveur (l'écriture manuscrite cursive est mal lue par l'OCR embarqué) ; le texte est toujours relu par l'apprenant.
- **WhatsApp** : Liluvine via SAWALI. L'envoi signé existe déjà dans auRor. La **réception des réponses** des apprenants demande un lot côté SAWALI.

## 5. Données principales

`Apprenant`, `Matiere` (coefficient ou crédits, UE, semestre), `Chapitre` (programme), `Document` (photos, texte OCR), `Annotation` (auteur : IA ou apprenant), `Creneau` (disponibilité), `Seance` (planning, fait / manqué), `Question`, `Reponse` (correction, note), `Abonnement`.

## 6. Sécurité et vie privée

- Public souvent mineur : accord d'un parent ou tuteur à l'inscription, données minimales, suppression du compte possible.
- La biométrie reste dans le téléphone : l'application ne reçoit que « reconnu / refusé ».
- Mot de passe et PIN avec pictogramme œil.
- WhatsApp : numéro vérifié par code, accord explicite, STOP respecté. WhatsApp limite les messages envoyés hors des 24 h suivant un message de l'apprenant : les rappels quotidiens passent donc par les notifications de l'application.
- Toute correction ou tout complément d'IA est marqué comme tel, peut être contesté, et ne remplace pas le cours du professeur.

## 7. Formules d'abonnement (retenues ; prix réglables)

| | Gratuit | Essentiel | Premium |
|---|---|---|---|
| Matières, planning, rappels | ✔ | ✔ | ✔ |
| Pages OCR par mois | 20 | 200 | 600 |
| Questions et corrections IA | 10 par semaine | 20 par jour | 60 par jour |
| Cours complétés et schémas | ✘ | limité | ✔ |
| Liluvine sur WhatsApp | ✘ | ✔ | ✔ |
| Espace parent, examen blanc | ✘ | ✘ | ✔ |

Les **prix et les quotas sont réglables par l'administrateur**, dans l'écran d'administration du serveur Pollen-i, sans nouvelle version de l'application et **sans dépendre de SAWALI** (qui ne sert qu'à WhatsApp). Les chiffres ci-dessus sont les valeurs de départ. L'essai vise les trois publics : lycéens, candidats aux concours, étudiants LMD.

## 8. Lots de réalisation

| Lot | Contenu | Serveur |
|---|---|---|
| 1 | Android : compte local (PIN, empreinte), profil, niveau, matières, horaires, planning, alertes de Liluvine | Non |
| 2 | Compte en ligne et Google, synchronisation, photos de cours, OCR | Oui |
| 3 | Questions de Liluvine, corrections, scores, répétition espacée | Oui |
| 4 | WhatsApp (dépend de SAWALI) | Oui |
| 5 | Compléments IA, schémas, annotations, programme de l'année, LMD complet | Oui |
| 6 | Abonnements par mobile money, espace parent, publication | Oui |

Le lot 1 contient les champs LMD (semestre, UE, crédits) sur chaque matière.

## 9. Tarifs et parrainage annoncés par le propriétaire (27/12/2026, à réaliser)
- Quota d'évaluations : **40 séries par mois** pour l'instant ; il évoluera selon la formule d'abonnement.
- Formule **Basique** : 10 000 F par an, soit 5 000 F par semestre.
- Parrainage : **10 parrainages réussis** (filleul avec abonnement payant) donnent **30 points** à l'apprenant ; valeurs réglables dans SAWALI.
- Les points **prolongent l'abonnement**, au prorata : coût journalier = prix de la formule ÷ nombre de jours couverts
  (Basique : 10 000 F ÷ 365 = 27,40 F par jour) ; la valeur des points est convertie en jours sur cette base.
- **1 point = 100 F** (valeur réglable dans SAWALI). Ainsi 30 points = 3 000 F, soit 109 jours de la formule Basique annuelle
  (3 000 ÷ 27,40 ; jours entiers, arrondis à l'inférieur).
- Réalisé (Pollen-i 1.17.0, SAWALI lot 641) : « Plus » → « Abonnement », paiement PawaPay, parrainage à points. Aucune fonction n'est encore réservée aux abonnés.

## 10. Version 1.18 — formules, essai, parents et Classes

| Formule | Contenu | Questions générées |
|---|---|---|
| Essai (10 jours) | comme Basique | 10 par semaine |
| Basique | sans Journal Intime, Concentration ni Portefeuille | 10 par semaine |
| PRO | Basique + Journal Intime + Concentration | 30 par mois (total strict) |
| PLATINIUM | tous les services | 60 par mois |

- Après l'essai, sans abonnement : application bloquée (restent Plus, Abonnement, Compte, Profil ; les alertes sonnent toujours).
  Le blocage n'agit que si le paiement est activé dans SAWALI et qu'une formule est en vente.
- Réglages (durée d'essai, quotas, interrupteur du blocage, prix) : SAWALI → Paramètres → Formules des plateformes.
- `POLLENI_COMPTES_LIBRES` (Render, serveur Pollen-i) : numéros ou e-mails de comptes dispensés d'abonnement, séparés par des virgules.
- **Mes Parents** : bulletin (matières, planning, évaluations au choix) chiffré sur le téléphone, lu par un lien ; effacé après 30 jours sans mise à jour.
- **Mes Classes** : compte en ligne obligatoire ; code à 8 caractères ; messages, matières et cours, planning, évaluations avec scores.
  Le contenu d'une classe est conservé **lisible** sur le serveur (seuls les membres y ont accès par l'application).

## 11. Version 1.19 — flèche retour et suivi dans l'application

- Flèche « écran précédent » sous le titre.
- **Mes Parents → Suivre Dans Pollen-i** : l'apprenant envoie un lien ; le parent obtient un **espace à part** (base distincte), sans toucher à ses données,
  et choisit à l'ouverture l'espace sur lequel travailler.
- Synchronisation dans les deux sens : les ajouts, corrections et suppressions du parent (matières, horaires, planning, cours en texte, échéances,
  médicaments, évaluations et questions) reviennent chez l'apprenant. Si les deux ont changé la même chose, l'apprenant garde la sienne.
- Restent à l'apprenant : journal intime (jamais envoyé), réponses aux évaluations, prises de médicaments.
- Tout est chiffré avec la clé du lien. Le lien donne le droit de modifier : il se partage au seul parent ; « Arrêter Le Suivi » le coupe.

- Version 1.20 : le suivi est **gratuit pour le parent**. L'espace de l'enfant suit les droits de l'ENFANT (essai ou abonnement), et les questions
  préparées par le parent comptent sur le quota de l'enfant. Un parent sans abonnement garde accès à « Mes Parents » ; son propre espace reste soumis à sa formule.

- Version 1.21 : la page Web des parents montre aussi les cours et la progression ; bandeau de mise à jour compact ; pied de la page d'ouverture calé en bas.
- Version 1.22 : « Voir Le Suivi » (progression, évaluations, matières, cours) lu dans la seule base de l'enfant ; boutons renommés (apprenant : « Envoyer Mon Travail À Mon Parent ») ; son propre lien est refusé.
- Version 1.23 : un échec de mise à jour reste affiché dans le bandeau, avec la raison et la réponse d'Android, et un bouton « Réessayer » ; pas de seconde installation tant que la première attend.
- Version 1.24 : bulles de nouveautés dans l'espace de l'enfant (Planning, Matières, Cours, Eval, Échéances, Médicaments), effacées à la visite de l'onglet ; total affiché sur « Plus » dans mon espace.

## 12. Version 1.25 — classes comme des espaces

- **Invitation** : « Inviter Par WhatsApp » envoie `/classe#CODE` ; la page ouvre Pollen-i sur « Rejoindre » (compte en ligne exigé).
- **Créateur** : « Administrer La Classe » ouvre un espace à part (matières, coefficients, cours, horaires, planning, évaluations), publié par « Publier » et à chaque relève.
  « Inscrits » donne la liste et la progression de chacun.
- **Inscrit** : « Entrer Dans La Classe » ; planning en lecture seule, évaluations et progression seulement. Ses réponses restent quand la classe est mise à jour.
- À l'ouverture, chacun choisit « Mon Espace » ou une de ses classes. Les corrections de réponses comptent sur la formule de l'inscrit, la préparation des questions sur celle du créateur.
- Version 1.26 : l'inscrit lit aussi les cours, sous forme du texte lu par l'OCR (aucune photo), sans rien pouvoir modifier.
- Version 1.27 : dans l'espace de l'enfant, les cours montrent le texte seul (aucune photo transférée) ; abonnement et parrainage de l'enfant visibles par le parent ; après un refus « Permission denied », la mise à jour demande une confirmation visible.
- Version 1.28 : « partages » = contacts différents à qui le lien a été envoyé par WhatsApp depuis Pollen-i (empreinte du numéro seule, gardée sur le téléphone ; envoi non vérifiable), visible par le parent.
- Version 1.29 : Plus → Formations ouvre le Centre de formations dans un navigateur intégré ; réservé aux abonnés (toutes formules, essai exclu), contrôle fait dans l'application seulement.

## Version 1.30 : identité et accès (sécurité)
- Page /admin du serveur (super-administrateur, code WhatsApp) : valider, forcer, refuser, dispenser d'abonnement, journal, et l'interrupteur des règles (éteint par défaut).
- Règles allumées : parent et créateur de classe = CNIB (18 ans) ; apprenant = CNIB ou justificatif d'établissement (toujours validé à la main) ; abonnement exigé ; contrôles faits par le SERVEUR.
- Non concerné : le suivi des trajets sur la page Web du parent (positions seulement).
- Tout message destiné à un parent porte l'identité de l'apprenant ; une invitation de classe porte le nom de la classe.
- Version 1.31 : page Web du bulletin avec connexion, CNIB et abonnement du parent ; paiement PI-SPI (manuel, confirmé dans SAWALI) à côté de PawaPay.
- Version 1.32 : second facteur paramétrable dans /admin (TOTP + codes de secours), entrée par le compte Google désigné (POLLENI_SUPER_ADMIN_GOOGLE), logos PawaPay et PI-SPI sur les pages de connexion.
- Version 1.33 : double authentification facultative du compte (activée sur la page Web du parent, demandée aussi par l'application) ; réinitialisation par le super-administrateur.
- Version 1.34 : page de connexion sur fond blanc ; Formations et Pièce d'identité sont des icônes de « Plus » comme les autres.
- Version 1.34 : la flèche « écran précédent » est sur la ligne du titre, à sa gauche.
- Version 1.35 : cours sur tout l'écran (page précédente / suivante), surlignage, notes et dessin sur la photo. À venir (formule PREMIUM) : explications par l'IA ou un groupe de révision, illustrations, schémas à annoter.
- Version 1.36 (PLATINIUM) : explication d'un passage par Liluvine, un groupe (Classes) ou les parents ; illustrations dessinées à partir d'un schéma contrôlé ; questions à schéma à annoter. Serveur : platinium.py (IA directe, plafond PLATINIUM_IA_PAR_MOIS).
- Version 1.36.1 : le compte lié au Google du super-administrateur est toujours admis ; l'écran « Réservé Aux Inscrits » ne passe plus sous la barre d'état.
- Version 1.37.0 : temps d'écran limité à 1 h 30 puis pause de 5 à 30 minutes (sauf super-administrateur) ; comptes de POLLENI_COMPTES_LIBRES jamais bloqués ; logos de paiement réduits de moitié.
- Version 1.37.1 : partage aux parents réparé (session lue dans X-Compte) ; icône du profil rouge pour le super-administrateur, logo Google si la session vient de Google.
- Page du bulletin : le champ du second facteur ne s'affiche que s'il est demandé ; POLLENI_COMPTES_LIBRES accepte les numéros à 8 chiffres.
- Version 1.38.0 : « Ma Télé » : la télé ouvre /tv et affiche un code ; le téléphone relié y recopie ses écrans Pollen-i (sauf journal intime, portefeuille, pièce d'identité, compte, mot de passe) ; la lecture d'un cours y passe en grand texte (mémoire du serveur seulement).
- Version 1.38.1 : « Format télé » : le téléphone passe à l'horizontale tant que la télé est reliée (désactivable) ; la page télé agrandit l'image.
- Version 1.38.2 : le téléphone reste en portrait ; la télé présente un écran haut en deux colonnes pour remplir le format paysage.
- La page télé se recharge d'elle-même quand la liaison est perdue, pour ne jamais rester sur une ancienne présentation.
- Version 1.39.0 : la télé a un code permanent, jamais réattribué, gardé sur le téléphone et dans le compte ; les pages de travail y sont redessinées en grandes cartes au format paysage (plus de colonnes).
- Version 1.40.0 : la télé devient un écran de révision qu'on parcourt à la télécommande (cours et photos, planning de la semaine, évaluations) ; le téléphone y dépose les révisions (30 jours, effacées avec « Oublier »). La recopie d'écran est retirée.
- **Pollen-i Télé 1.0.2 (29/12/2026)** : petite fenêtre (image dans l'image, `PolleniTele.pip()`, Android 8+ si la télé le permet) et démarrage automatique (`Demarrage`, option éteinte au départ ;
  Android 10+ exige l'autorisation « afficher par-dessus », d'où `SYSTEM_ALERT_WINDOW`). Réglés dans la page télé (SAWALI lot 661). Impossibles sur webOS grand public.
- **1.50.0 (29/12/2026) — pastille de Liluvine sur les alertes** : chaque alerte de Liluvine (séance, échéance, médicament, évaluation) porte en grande image la pastille servie par SAWALI (lot 663 : logo de SAWALI SMART SYSTEMS + avatar de Liluvine, logo seul sans avatar valable). `PastilleLiluvine.kt` : copie sur le téléphone relue une fois par jour à l'ouverture, en arrière-plan ; jamais autre chose qu'un PNG de 512 Ko au plus ; un échec garde la copie ; sans copie l'alerte s'affiche comme avant. Aucune copie de l'image dans le programme. Test `PastilleLiluvineTest`. La petite icône de la barre d'état reste la silhouette de Pollen-i (imposé par Android).
- **1.49.0 et Pollen-i Télé 1.0.1 (29/12/2026)** : « À Propos » donne le WhatsApp de Liluvine (+226 25 65 81 65, lien `wa.me`). Android TV : pont `PolleniTele.quitter()` ;
  la page télé (SAWALI lot 660) n'affiche « Quitter » que si ce pont existe (ou sur webOS).
- **1.48.0 (29/12/2026)** : tuile « À Propos » dans « Plus » (éditeur, droits, version, contacts) ; le dossier de la télé porte `eleve` (nom de l'apprenant suivi, quand le parent est dans l'espace de son enfant).
- **Télé, SAWALI lots 656 à 658 (29/12/2026)** : sur webOS 3.9 la fenêtre de l'application ne défile pas ; la page télé déplace elle-même son contenu (`allerA`, `bouger`, jamais `window.scrollBy`).
  Barre du haut : logo, zoom de 60 à 100 % (`polleni_zoom`), 🐞 = « Suivre mon téléphone », ⏻ = quitter (webOS), nom de l'apprenant suivi. Démonstration : sept pages, six schémas dessinés sur place. « Plus » → « À Propos ».
- **1.47.0 (29/12/2026)** : tuile « Guide » dans « Plus » (`TuileGuide`, `ADRESSE_GUIDE`) : ouvre le guide en ligne dans le navigateur du téléphone.
- **Application webOS 1.0.2 (29/12/2026)** : premier essai réel sur une LG 55LJ540V (webOS 3.9) : installation par webOS Dev Manager réussie, mais écran COUPÉ (seuls les deux tiers
  gauches visibles) avec `"resolution": "1920x1080"`. Passée à `"1280x720"` (la télé agrandit elle-même) : CONFIRMÉ par le propriétaire (photo du 29/12/2026, écran entier). Ne jamais revenir à 1920x1080. Le paquet se fabrique depuis un dossier
  qui ne contient que les cinq fichiers de l'application (jamais `magasin-lg/`).
- **Guide d'utilisation (29/12/2026, SAWALI lot 655)** : page publique `https://api.sawalismartsystems.com/pollen-i/aide` (`backend/pollen_i/aide.html` dans Emergent), module par module.
  Tout module ajouté ou modifié dans l'application met ce guide à jour. Publicité Meta : `pollen-i/publicite-meta/` (textes, visuels, `visuels.py` pour les refaire).
- **Télé rechargée seule (lot 655)** : `/api/tv/{id}` rend l'empreinte de la page ; une télé restée sur une ancienne page se recharge. Cause du constat « Progression ouvre Plus » (télé ouverte avant le déploiement).
- **1.46.0 (29/12/2026)** : (1) dans l'espace d'un enfant, une image PRÉSENTE sur le téléphone du parent s'affiche (liste des cours, fiche de la page, lecteur) :
  `imagePresente` ; avant, ces écrans cachaient toujours les images, donc le parent ne voyait pas les illustrations qu'il venait de créer. (2) L'onglet « Progression »
  est reproduit sur la télé (`reponses` dans le dossier, sans le texte des réponses ; écran `progression`, SAWALI lot 654).
- **Magasin LG (29/12/2026)** : la télé propose, sans téléphone relié, « Voir Une Démonstration » (données inventées, pour les testeurs de LG et pour découvrir) et « Confidentialité » ;
  page publique `/pollen-i/tv/confidentialite`. Dossier de dépôt : `pollen-i/tele-webos/magasin-lg/` (guide, fiche, icône, captures). Les deux documents de LG remplis
  (scénario des écrans, grille d'auto-contrôle) sont remis au propriétaire, pas rangés dans ce dépôt (modèles appartenant à LG).
- **1.45.0 (29/12/2026) — la télé est le MIROIR du téléphone** (propriétaire : « il faut voir la TV comme le miroir du téléphone ») :
  la page télé (`backend/pollen_i/tv.html`, SAWALI lot 652) reprend les écrans du téléphone un à un : mêmes couleurs, mêmes tableaux et cartes, mêmes onglets en bas
  (Planning, Matières, Cours, Eval, Plus). Chaque écran du téléphone décrit ce qu'il montre (`PageTele` : écran, colonne triée et sens, filtre, taille du texte) et sa
  hauteur de défilement (`DefilementTele`, de 0 à 1000) ; `Tele.ou()` les envoie, la télé les reproduit. Tout écran créé ou retouché sur le téléphone doit être repris sur la télé
  (même présentation) et appeler `PageTele`. Non reproduits : la saisie d'une réponse, l'onglet « Progression », le zoom d'une photo, les boutons d'action (créer, photographier).
  La bande « La télé suit mon téléphone » est sous la barre du haut (elle ne cache plus les onglets).
- **Applications télé (29/12/2026)** : `pollen-i/tele-webos` (LG webOS, paquet `.ipk`) et `pollen-i/tele-android` (Android TV, `com.ouoba.polleni.tele`, ShuyahStore) ouvrent la même page
  depuis le lanceur de la télé (`?app=webos|android&v=…`). Voir leur `LISEZ-MOI.md`.
- **1.44.0 (28/12/2026) — « Suivre mon téléphone »** (remplace la recopie d'écran de la 1.43.0, refusée par le propriétaire : « exactement l'affichage TV ») :
  bascule dans le bandeau du haut de la télé. Le téléphone n'envoie que des NUMÉROS (page, matière, jour, question, défilement) ; la télé ouvre la même page avec
  son propre affichage paysage (planning en jour ou en semaine selon le téléphone). La bascule ne s'active que sur la télé ; bandeau et « Arrêter » sur le téléphone.
  Code : `Tele.ou / regarder / envoyerOu`, `tv.html` (fonction `aller`), SAWALI lot 651.
- **1.44.0 — Illustrations par le parent** : dans l'espace d'un enfant, le parent (formule PLATINIUM de SON compte) peut illustrer une page ; la description du
  schéma part avec la page et l'image est redessinée chez l'enfant à sa synchronisation (`Platinium.joindre / redessiner`). Les deux téléphones doivent être à jour.
