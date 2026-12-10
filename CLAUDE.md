# Règles permanentes du propriétaire (ShuyahBF) — dépôt Paiement Mobile

Les règles générales (livraison, version et lot, tableaux, HFSQL, chargement des pages…) sont reprises dans le CLAUDE.md des autres dépôts
(ex. ShuyahBF/Emergent) ; la règle 12 ci-dessous s apparente à tous les dépôts.

## Outils de la session et comptes rendus par e-mail (règle 12, 17/10/2026 : « ajoute cette règle partout »)
- **Outils différés** : dans une session, les outils des connecteurs (Gmail, Google Drive, Agenda, Render, GitHub…) apparaissent par leur NOM
  seulement ; ils ne sont utilisables qu'après les avoir chargés avec ToolSearch. AVANT de dire qu'un outil manque, le CHERCHER avec ToolSearch
  (ex. « gmail send message », « google drive create file »). Ne jamais conclure « je n'ai pas l'outil » sans cette recherche.
- **Compte rendu par e-mail** : après chaque livraison, envoyer l'e-mail HTML à jfrancois.ouoba@gmail.com avec l'outil Gmail
  (`mcp__Gmail__send_message`, champ `htmlBody`) : date et heure, identification (dépôt, lot, commit), périmètre, comment vérifier, à activer,
  points d'attention, reste à faire. Ce n'est pas un envoi « à un tiers » : le propriétaire l'a demandé de façon permanente (règle « Livraison et déploiement »).
- **Google Drive** : disponible pour déposer ou lire des documents si le propriétaire le demande ; jamais de secret dans un document.

## Exemples d'identification dans les formulaires (règle 13, 06/11/2026)
- Dans TOUT formulaire où la personne s'identifie (nom, e-mail), les exemples affichés sont LOCAUX : nom « BADINI Awa » (NOM puis prénom) et
  e-mail Gmail « awa.badini@gmail.com ». Jamais « Jean Dupont », « Prénom Nom » ni « @entreprise.fr / @exemple.com ».
- Une seule source par plateforme : SAWALI = constantes `EXEMPLE_NOM` / `EXEMPLE_EMAIL` dans `frontend/src/lib/exemplesIdentite.js`, importées par
  chaque formulaire ; ailleurs, créer le même fichier (ou l'équivalent côté application : texte d'indication des champs, WinForms comprises).

## Boutons « Actualiser » et toasts (règle 17, 14/11/2026 : « C'est une règle. Ne suppose pas »)
- Après TOUTE correction ou nouveauté qui change des RÉSULTATS présentés (graphique, totaux, liste, statut, calcul), l'écran concerné a un bouton « Actualiser » (avec pictogramme,
  règle 15) que l'utilisateur peut actionner : on ne suppose jamais qu'il verra la correction apparaître tout seul.
- TOUTE actualisation affiche un TOAST « … en cours » dès l'appui, puis un toast de résultat (ce qui a été relu, nombre d'éléments, erreurs éventuelles). Jamais d'actualisation silencieuse.
- On ne suppose pas non plus ce que montre l'écran de l'utilisateur : si un résultat ne change pas après une correction, demander la capture et la version affichée, et vérifier avec les valeurs réelles.
- Mise en œuvre : Concentration = `Avis.enCours` / `Avis.resultat` ; web = `toast` de l'application ; WinForms = infobulle ou message d'état.

## Menus et sous-menus : majuscule à chaque mot (règle 18, 14/11/2026 : « chaque 1ère lettre des mots est en majuscule sauf si le contraire est précisé. Valable pour toutes les plateformes »)
- Dans TOUS les menus et sous-menus (barre latérale, groupes dépliables, onglets de navigation, menus d'application), **chaque mot du libellé commence par une majuscule** :
  « Gestion Des Contacts », « Demandes À SAWALI », « Contacts Clients ». Seule exception : quand le propriétaire précise le contraire pour un libellé.
- Seule la première lettre de chaque mot est forcée en majuscule : les sigles et noms déjà en majuscules (SAWALI, DG, OHADA, PI-SPI) ne sont jamais abaissés ; un mot qui suit une apostrophe garde sa casse (« L'ordre »).
- Mise en œuvre : UNE fonction par plateforme, appliquée au dessin des libellés (web : `titreMenu` ; WinForms / Android : équivalent), avec une option « casse libre » pour une exception. On n'écrit pas les majuscules à la main libellé par libellé.
- Valable pour toutes les plateformes, existantes ou à venir.

## Tableaux : toutes les colonnes triables (règle 19, 15/11/2026 : « pour tout tableau présentant des données, rends toutes les colonnes triables si les types de champs le permettent »)
- Sur TOUT tableau qui présente des données (écran, application, état), **chaque colonne est triable** d'un clic sur son en-tête dès que le type de champ le permet (texte, nombre, montant, date) :
  1er clic = croissant (▲), 2e clic = décroissant (▼), 3e clic = ordre d'origine. L'en-tête de la colonne triée est mis en évidence (orange) avec son pictogramme ▲ / ▼ ; les autres colonnes portent un pictogramme ⇅ discret.
- Les valeurs VIDES restent toujours en dernier, quel que soit le sens. Les textes se comparent sans accents ni majuscules, les nombres et montants numériquement, les dates chronologiquement (jamais comme du texte).
- Tableau PAGINÉ ou chargé par morceaux : le tri se fait côté SERVEUR, sur toutes les lignes filtrées, AVANT la pagination (trier seulement les lignes affichées donnerait un faux classement). Petit tableau entièrement chargé : tri dans le navigateur.
- Seules les colonnes d'ACTIONS (boutons) et les colonnes sans valeur comparable (case à cocher de sélection, pictogramme seul) ne sont pas triables.
- Mise en œuvre : SAWALI = `frontend/src/lib/tri.js` (`useTri`, `trierLignes`) et `frontend/src/components/ThTri.jsx` (en-tête triable), tri serveur de Transactions SMS dans `backend/routes/transactions_sms.py` (`trier`) ; e-Kol = `triTableaux.js` ; WinForms = `DataGridView` avec `SortMode = Automatic` ; Android Compose = en-tête cliquable. Même règle sur toute plateforme, existante ou à venir.
- Cette règle complète la règle 3 « Tableaux » (survol, sélection, nombres à droite).


## APK livré à CHAQUE livraison (règle du propriétaire, 16/11/2026 : « Tu ne m'envoies plus les APK »)
- Après toute livraison qui touche cette application (même quand le changement vit dans le site affiché par l'application), construire un APK **release** (non débogable, jamais « debug » dans le nom) et l'ENVOYER au propriétaire avec `SendUserFile`, dans le chat, sans attendre qu'il le demande.
- Numéro de version +1 à chaque APK ; nom du fichier livré sans « debug » ni « release » (ex. `concentration-1.38.apk`, `personnel-maison-1.33.apk`, `auror-direct-2.12.0.apk`).
- Build : option Gradle `-PsignerAvecCleLocale=true` (clé locale de l'environnement, aucune clé dans le dépôt). Vérifier que le fichier contient bien la nouvelle version avant de l'envoyer.
- Mentionner dans le compte rendu que Android refuse parfois la mise à jour (signature différente) et que la désinstallation efface les données locales.


## Pictogramme œil sur toute saisie secrète (règle 22, 16/11/2026 : « pour toute saisie d'un mot de passe, pin ou passphrase mettre un pictogramme œil pour afficher ou masquer. Applique cela à tous nos projets, web comme Android »)
- **Toute saisie d'un mot de passe, d'un code PIN, d'une phrase secrète, d'un jeton ou d'une clé secrète** (connexion, création, confirmation, changement, ouverture d'un coffre, fenêtre de sécurité d'un paiement, paramètres…) porte un **pictogramme œil** : œil ouvert = saisie masquée (un clic l'affiche), œil barré / singe = saisie visible (un clic la masque). **Masquée par défaut** à chaque ouverture.
- Le pictogramme est **dans le champ** (à droite), avec une description d'accessibilité (« Afficher la saisie » / « Masquer la saisie ») et une zone tactile d'au moins 44 px.
- **Un seul composant par plateforme**, utilisé partout (jamais un `<input type="password">` nu) : web = `ChampMotDePasse` / `MotDePasse` / `PasswordInput` (ou le champ de base de l'interface qui l'intègre quand `type="password"`) ; Android Compose = champ avec `trailingIcon` (`Visibility` / `VisibilityOff`) ; Android à vues = `FrameLayout` + œil ; WinForms = case ou bouton œil qui bascule `UseSystemPasswordChar`.
- Un nouvel écran, un nouveau projet : le champ secret reçoit l'œil dès la première version. Exception : la saisie d'un code à usage unique (code reçu par e-mail ou SMS, code de l'application d'authentification), qui n'est pas un secret durable.

## Énergie SONABEL et publication dans ShuyahStore (17/11/2026)
- « Payée » (et « payee ») compte comme une dépense ; la facture SONABEL (« Tsdaae », « Tde », « TVA », « Cout energie ») compte pour son TOTAL (somme de l'énergie et des taxes, ou la ligne « Total ») ; rubrique « énergie » ; carte « ⚡ Énergie (SONABEL) — dépenses par mois » dans « Lecture des SMS » (`energieParMois`). Le SMS détaillé de la SONABEL n'est pas compté une 2e fois quand l'opérateur a envoyé sa propre confirmation du même montant à moins de 15 minutes (`marquerDoublonsEnergie`). Seuls les 10 premiers caractères d'un SMS sont gardés.
- Règle du propriétaire (17/11/2026) : publier l'APK dans ShuyahStore à CHAQUE livraison (`POST https://shuyahstore-api.onrender.com/api/dev/depot`, jeton injecté par le secret réseau, clé de signature PERMANENTE), sauf indication contraire.

## Avant toute livraison du site auRor (17/11/2026, après la page blanche du lot 190)
- `cd mobile-payments-web/frontend && npm test` : logique des SMS, calcul local du code USSD, cache chiffré hors connexion et **rendu des écrans de paiement** (`tests/rendu.test.mjs` : chaque écran est dessiné une fois ; il détecte un écran qui plante à l'affichage). `npm run build` seul ne le voit pas.
- `npm run lint:paiement` : ordre des déclarations de l'écran de paiement direct.
- Hors connexion (lot 192) : cache chiffré des opérateurs / services / marchands, paiement préparé sur le téléphone (`lib/ussdLocal.js`, même calcul que `backend/ussd.py`), file d'attente chiffrée envoyée par `POST /api/paiements/hors-ligne` (idempotent, le serveur recalcule le code, jamais de code secret gardé).

## Tableaux de plus de 30 lignes : barre de défilement (règle 24, 18/11/2026 : « C'est une règle à considérer partout sur toutes les plateformes »)
- Tout tableau qui présente PLUS DE 30 LIGNES défile dans son cadre (hauteur = 30 lignes + l'en-tête) au lieu d'allonger la page ; l'en-tête reste visible en haut pendant le défilement ;
  à l'impression, toutes les lignes sortent. Exception possible : `<table data-sans-defilement>`.
- Mise en œuvre ici : module global `mobile-payments-web/frontend/src/lib/defilementTableaux.js` installé au démarrage du site (règles CSS dans `index.css`) : rien à ajouter tableau par tableau.

## Compte rendu par e-mail AUTOMATIQUE après toute livraison (règle du propriétaire, 19/11/2026 : « L'envoi de l'e-mail doit être automatique »)
- L'e-mail HTML à jfrancois.ouoba@gmail.com (outil Gmail, voir règle 12) part TOUT SEUL à la fin de CHAQUE livraison, sans que le
  propriétaire ait à le demander ni à le rappeler, et sans demander confirmation avant l'envoi.
- « Livraison » = tout ce qui atteint le propriétaire ou les utilisateurs, même sans fusion ni déploiement Render : dépôt d'un APK ou d'une
  nouvelle version dans ShuyahStore, publication d'une version, correction, changement de libellé, simple règle ajoutée au CLAUDE.md, fichier
  envoyé au propriétaire. Aucune exception de taille.
- Ne pas conclure « la règle ne s'applique pas, rien n'a été déployé sur Render » : en cas de doute, envoyer l'e-mail.
- Contenu : date et heure, identification (dépôt, branche, commit, version, lot), périmètre, comment vérifier, à activer, points
  d'attention, reste à faire. Jamais de secret (clé, mot de passe, chaîne de connexion) dans l'e-mail.
- Charger l'outil Gmail avec ToolSearch AVANT de dire qu'il manque ; s'il est vraiment indisponible, le dire dans le chat et ne pas clore la livraison.


## Signature et publication des APK : clé permanente seulement, publication directe dans ShuyahStore (règle du propriétaire, 19/11/2026)
- **Plus JAMAIS la clé de test** (option `-PsignerAvecCleLocale=true`, clé « Android Debug ») pour un APK livré au propriétaire, **sauf demande EXPRESSE** de sa part dans la conversation. Cette règle remplace toute consigne plus ancienne qui l'autorisait.
- Tout APK est signé avec la clé PERMANENTE de ShuyahStore (variables `ANDROID_KEYSTORE_FILE` / `_PASSWORD` / `ANDROID_KEY_ALIAS` / `ANDROID_KEY_PASSWORD`). Avant de livrer, vérifier avec `apksigner verify --print-certs` que le certificat est celui de ShuyahStore (« CN=ShuyahStore »), jamais « Android Debug ».
- **Fichier de clé absent** (chemin de `ANDROID_KEYSTORE_FILE` introuvable : c'est le cas dans une session neuve) : ne construire AUCUN APK de remplacement. Le dire au propriétaire et lui demander de joindre `cle-shuyahstore-shuyahstore.p12` à la conversation (pièce jointe, jamais collé dans le texte) ; le recopier à l'emplacement attendu, sans l'afficher ni le commiter.
- **Publication DIRECTE dans ShuyahStore à CHAQUE livraison** (`POST https://shuyahstore-api.onrender.com/api/dev/depot`, jeton injecté par le secret réseau « Jeton de dépôt ShuyahStore »), en plus de l'envoi de l'APK dans le chat. Dire dans le compte rendu si la version a été publiée directement ou mise en validation.

## Copie de sécurité chiffrée en fichier (web 168 · Android 2.38.0, propriétaire 23/11/2026 : « sauvegarder toutes les données sur le périphérique, de manière cryptée »)
- Profil → « Sécurité et sauvegarde » → « Copie de sécurité sur ce téléphone (fichier chiffré) » : même instantané (journal, carnet, lignes de SMS) et même chiffrement que la sauvegarde en ligne (clé du coffre), enregistré dans un fichier `.aursauv` (« AURSAUV1 » + contenu base64) choisi par l'utilisateur ; restauration SANS RIEN ÉCRASER (éléments absents ajoutés).
  Code : `frontend/src/lib/copieLocale.js` (test `tests/copieLocale.test.mjs`), `BlocSauvegarde.jsx` ; pont Android `enregistrerFichier` / `choisirFichier` (`PontAuRor.kt`, `WebActivity.kt` : sélecteur de fichiers d'Android, aucune autorisation). Application d'avant la 2.38 : message « mettez l'application à jour ».
- auRor se connecte déjà par téléphone ou e-mail + mot de passe ; aucun identifiant de sauvegarde supplémentaire n'est nécessaire (le coffre est lié au compte).
- (Corrigé le 09/12/2026, web 180 : `liluvineStore` utilise l'heure donnée, plus l'horloge réelle, pour la fin du silence ; `tests/liluvineReglage.test.mjs` ne dépend plus de la date du jour.)

## Budget de dépenses et détails des SMS (web 169, lot 217, propriétaire 23/11/2026)
- Profil → « Mon budget de dépenses » (`components/BudgetProfil.jsx`, logique pure `lib/budget.js`, test `tests/budget.test.mjs`) : plafond en FCFA sur une période (jour, semaine, quinzaine, mois, trimestre, an), TOUS opérateurs confondus ; modifiable (bouton Enregistrer actif si modifié), désactivable (réglage conservé), réinitialisable (le compteur repart de zéro à cet instant, confirmation). Gardé sur le téléphone (`auror_budget`), jamais envoyé au serveur.
- Les dépenses comptées = lignes de SMS « payées » qui sont de vraies transactions (ni recette, ni promo, ni doublon), depuis le début de la période ou la dernière réinitialisation. Sans SMS lus (hors application Android « direct »), le niveau reste à zéro.
- Payer.jsx : à chaque paiement préparé, `NiveauBudget` montre le niveau (barre, reste, part de chaque portefeuille) AVEC le montant saisi ; si le paiement ferait dépasser, une fenêtre propose « Forcer le paiement » ou « Annuler ». Un paiement égal au reste n'est pas un dépassement.
- Mes SMS de paiement : bouton « Détails / Motif » par ligne (`DetailsLigneSms.jsx`) : motif (liste finie + « Autre… »), détail des achats, jusqu'à 3 photos de ticket ou facture pour une dépense ; motif et note pour un paiement reçu. Texte gardé dans la ligne (donc dans la sauvegarde chiffrée) ; photos réduites dans IndexedDB (`lib/piecesSms.js`), NON sauvegardées en ligne.

## Calculette, rubriques en tableau, évolution du solde (web 170, lot 218, propriétaire 23/11/2026)
- Calculette (`components/CalculetteMontant.jsx`, calcul sûr sans eval `lib/calcul.js`, test `tests/calcul.test.mjs`) : bouton « 🧮 Calculer » à côté du montant du budget et dans chaque rubrique ; « Valider » met le résultat (entier) dans le champ, à enregistrer ensuite.
- Détail des achats en TABLEAU (`DetailsLigneSms.jsx`) : rubrique, montant, catégorie (liste finie), total et écart avec le SMS ; gardé dans la ligne (`articles`, donc dans la sauvegarde chiffrée). Recherche plein texte (`RechercheRubriques.jsx`, `rechercherRubriques`) : une ligne par rubrique trouvée (SMS, date et heure, intitulé, catégorie, montant), colonnes triables, total collé dessous, clic = détails du SMS.
- Profil → budget : graphique « Évolution de mon solde sur la période » (`GraphiqueSolde.jsx`, `serieSolde`) : somme des derniers soldes annoncés par les SMS de chaque portefeuille ; les entrées d'argent (paiements reçus) sont repérées en vert et listées. Sans solde dans les SMS, pas de courbe (message explicatif).

## Limites par bénéficiaire (web 172, lot 221, propriétaire 23/11/2026 : « le budget par opérateur n'est pas une bonne chose »)
- Le budget par OPÉRATEUR (lot 219) est REMPLACÉ par des limites par BÉNÉFICIAIRE de paiement : Profil → budget → « Limites par bénéficiaire » : on ajoute un bénéficiaire (liste des personnes / marchands déjà payés d'après les SMS, ou « Autre… » : nom et/ou numéro) avec sa limite, sur la même période que le budget global ; calculette 🧮 et suppression 🗑️ par ligne. Les anciens plafonds d'opérateurs enregistrés sont ignorés.
- Reconnaissance (`lib/budget.js`, `correspond`) : même numéro (8 derniers chiffres) OU même nom (sans accents ni casse, l'un contient l'autre, 3 caractères au moins). `niveauBudget(..., beneficiaire {nom, tel})` rend `beneficiaires[]` et `benefDepasse` ; Payer.jsx passe le numéro saisi et le nom du marchand connu pour le code, et ouvre l'alerte « Forcer / Annuler » si le global OU la limite du bénéficiaire serait dépassé. Le budget global reste obligatoire. Tests : `tests/budget.test.mjs`.

## Connexion par compte Google (web 173, lot 222, Android 2.41.0, propriétaire 24/11/2026 : « avec auRor et ShuyahStore »)
- Flux OpenID Connect « à code », serveur → Google → serveur (`backend/google_auth.py` logique pure, `backend/routes/google.py`, test `tests/test_google.py`, aucun accès réseau) : `/auth/google/demarrer` (état signé 10 min), `/auth/google/retour` (échange du code avec le SECRET du client, contrôle émetteur / destinataire / échéance / e-mail VÉRIFIÉ), code à usage unique de 2 min remis au site, `/auth/google/echange` → session. Liaison / retrait : `/auth/google/lier-url`, `/auth/google/delier` (mot de passe redemandé), `/auth/google/etat`.
- SÉCURITÉ : aucun compte n'est créé ni rapproché par e-mail (risque de détournement) ; seul un compte DÉJÀ LIÉ (depuis le Profil, connecté) ouvre une session par Google ; une identité Google = un seul compte (index unique `google.sub`).
- ACTIVATION (propriétaire) : dans Google Cloud Console → identifiants → « ID client OAuth » de type APPLICATION WEB, avec l'URI de redirection `https://<api auRor>/api/auth/google/retour` ; puis variables Render `GOOGLE_CLIENT_ID` et `GOOGLE_CLIENT_SECRET` (SECRET, saisi par le propriétaire, jamais dans le chat). Sans elles, le bouton « Se connecter avec Google » n'apparaît pas.
- Android : Google interdit sa page dans une fenêtre intégrée → pont `ouvrirNavigateur` (adresses Google ou « /api/auth/google/ » seulement), retour par `auror://google?code=…` (filtre d'intention, `launchMode singleTask`, `onNewIntent`) qui charge `/connexion-google`. Site : `lib/google.js`, `pages/ConnexionGoogle.jsx`, `components/GoogleProfil.jsx`.
- (Corrigé le 09/12/2026 : les tests d'un même fichier ne laissent plus de données aux suivants — marchand 445566 nettoyé par `test_lot120`, téléphone d'inscription unique dans `test_lot85` ; suite backend : 359 tests, 0 échec.)

## Synchronisation en temps réel entre appareils (web 174, lot 223, Android 2.42.0, propriétaire 24/11/2026 : « synchroniser en temps réel les données de chaque plateforme sur chaque appareil »)
- Principe : le serveur ne garde qu'un JOURNAL ORDONNÉ de changements CHIFFRÉS (`backend/routes/flux.py`, collection `flux`, 5 000 changements au plus par compte, au-delà `reinitialiser` = repartir de la sauvegarde en ligne puis du flux). Il ne lit rien : chaque changement est chiffré avec la clé du coffre (la même sur tous les appareils du compte).
- Client : `lib/synchro.js` (logique PURE testée : empreinte par fiche, changements, « le plus récent gagne » fiche par fiche, suppressions = pierres tombales, aucune résurrection) et `lib/synchroTempsReel.js` (écoute longue de 25 s, envoi toutes les 4 s si les données ont bougé, reprise au retour du réseau / de l'écran). Types synchronisés : journal, carnet, lignes de SMS (détails, rubriques ; PAS les photos), budget (jamais supprimé).
- Réglage par appareil : Profil → « Synchronisation entre appareils » (`SynchroProfil.jsx`, toasts « … en cours » puis résultat, bouton Actualiser) ; `SynchroAuto` dans `Layout.jsx`. La sauvegarde automatique attend le premier tour complet (`synchroPrete`) pour ne jamais envoyer des données en retard.
- Tests : `tests/test_flux.py`, `tests/synchro.test.mjs`. Reste : Personnel de maison (flux sur ShuyahStore) ; Concentration n'a pas de compte.

## Journal : conversation avec Liluvine en CHAT, repliée à l'ouverture (web 175, lot 224, Android 2.43.0, propriétaire 25/11/2026 : « afficher ça sous forme de chat bien formaté… replié à l'ouverture »)
- « Garder dans mon journal » enregistre toujours la conversation en un texte (`[17/11/2026 01:05] Liluvine : … [17/11/2026 01:06] Moi : …`). `lib/conversationJournal.js` (`analyserConversation`, pure, test `tests/conversationJournal.test.mjs`) la relit ; un texte libre n'est JAMAIS pris pour un chat (le texte doit commencer par le repère horodaté).
- Liste du journal (`pages/Journal.jsx`) : une conversation est un bloc `<details>` REPLIÉ à l'ouverture (« 💬 mar. 17 nov. · Conversation avec Liluvine · n messages », fond bleu clair), qui se déploie en bulles (`components/BullesConversation.jsx` : Liluvine à gauche en bleu clair avec une fleur, moi à droite en bleu plein, heure sous chaque bulle, retours à la ligne gardés) ; « ✏️ Ouvrir / modifier » ouvre la fenêtre de l'entrée, qui montre le chat puis le texte brut modifiable. Les autres entrées ne changent pas.

## Graphe de connaissances Graphify : le consulter AVANT de répondre (règle du propriétaire, 28/11/2026 : « ajoute la règle aux CLAUDE.md »)
- Avant de répondre à une question sur un projet ou de modifier son code : lire d'abord `graphify-out/GRAPH_REPORT.md` du dépôt s'il existe
  (modules principaux, liens entre fichiers, communautés), puis, si `graphify-out/graph.json` est présent, interroger le graphe
  (`graphify query "<question>"`, `graphify path "A" "B"`, `graphify explain "X"`). Ensuite seulement, chercher dans les fichiers.
- Dépôt sans dossier `graphify-out/` : les graphes PUBLICS sont dans `ShuyahBF/Claude`, dossier `extensions et performances/graphify/graphes/<dépôt>/` ;
  les graphes PRIVÉS (ZandGo, Aizenta, Loois, Déplacés internes, DentalCare, e-Kol) sont dans Google Drive, dossier « Graphes ShuyahBF (privés) »
  (`<dépôt>-GRAPH_REPORT.md` et `<dépôt>-graph.json.gz`).
- Un graphe peut être en retard sur le code : en cas de doute, vérifier dans le code et le dire ; après un gros changement, proposer `graphify update`.
- Jamais de secret dans un graphe ou un rapport ; un graphe de dépôt privé n'est jamais publié dans un dépôt public.

## Ergonomie et convivialité (recommandations du propriétaire, 01/12/2026 : « étends les règles d'ergonomie aux autres dépôts en respectant la charte graphique »)
- **Saisie assistée, jamais bloquée** : tout champ dont les valeurs courantes sont connues (fabricant, modèle, catégorie, ville, motif…) propose des suggestions dans la liste du champ, mais accepte une saisie libre ;
  un choix connu pré-remplit les champs liés SANS écraser ce que l'utilisateur a déjà saisi. Ce que les utilisateurs saisissent peut enrichir le référentiel (noms seulement, jamais de donnée personnelle ni d'un autre client).
- **Listes** : liste finie = liste déroulante (règle 10) ; plus d'une dizaine d'options = liste déroulante (choisir puis configurer l'élément), jamais toutes les options empilées sur la page.
- **Import de données externes** : action explicite d'un administrateur en trois temps — chercher, cocher, importer ; jamais d'import en bloc aveugle ; toast « … en cours » puis résultat (règle 17).
- **Nouvelle version** : un bandeau prévient l'utilisateur dès qu'une version plus récente est déployée (la page compare la version chargée à la version déployée — route de version ou fichier `version.json` du build — toutes les 5 minutes et au retour sur l'onglet),
  avec « Actualiser maintenant » / « Plus tard » ; personne ne reste sur une page périmée sans le savoir.
- **Une fenêtre, un geste** : « Nouveau … » dans l'en-tête de page, crayon dans la ligne, UNE fenêtre pour créer ET modifier, onglets pour les fiches riches ; pictogrammes expressifs plutôt que gros boutons ; modales dimensionnées (règle 11).
- **Fenêtres de création et de modification** (règle 16) : bandeau d'en-tête avec pastille de pictogramme colorée et titre, sections à liseré de couleur, libellés AU-DESSUS des champs, pictogramme dans chaque champ, astérisque sur les champs obligatoires,
  aide sous le champ, focus coloré, pied avec « Modifié, non enregistré » (règle 15). Pas de formulaire nu ni de champs sans mise en valeur ; les écrans existants suivent lot par lot, tout écran créé ou retouché applique la règle.
- **Outils et scripts livrés** : compte rendu concis (ce que fait l'outil, pas le détail de l'implémentation) pour garder une vue d'ensemble.
- **Charte graphique de CE dépôt** (ne jamais reprendre celle d'une autre plateforme, par exemple GeMAO : graphite / blanc / orange) : charte auRor (`mobile-payments-web/frontend/tailwind.config.js`) — `primary` azur #006bf7 (boutons, liens), `primary-dark`, `accent` bleu profond #0a3d9e (sur-titres), `ink` #0f1d3d (texte et bandeaux), `creme` (fond), échelle `nuit-950…600` pour les bandeaux sombres ; touches `auror.*` (cyan, menthe, violet, émeraude, rouge) rares, jamais seules (règle 16). S'applique à `mobile-payments-web` ; l'application Android `mobile-payments-app` suit sa charte Compose existante.

## Filet bleu autour de chaque bloc de SMS (web 179, Android 2.48.0, propriétaire 09/12/2026)
- Dans « Mes SMS de paiement » (`components/LectureSms.jsx`), chaque bloc de SMS est entouré d'un mince filet bleu (`border-primary/70`, fond blanc, ombre légère) pour voir où il commence et finit.

## Reprise du paiement après activation d'Accessibilité, et numéros de pièces en double (web 181, Android 2.50.0, propriétaire 09/12/2026)
- Paiement direct : après « Activer (une fois) », le paiement REPREND TOUT SEUL au retour dans auRor (`PontAuRor.repriseApresActivation`, relancée par `WebActivity.onResume` → `surRetourAuPremierPlan`, 5 minutes au plus) ; la fenêtre de sécurité (montant retapé, code secret) s'affiche comme d'habitude. Service toujours inactif au retour : message « pas encore activé… Réessayer ». À essayer sur téléphone.
- Pièces : `retirerNumerosEnDouble` (`lib/piecesNumeros.js`, testé) retire le numéro des pièces qui portent le même numéro qu'une autre (numérotation locale de la 2.46) : le paiement le plus ancien le garde, les autres sont renumérotées par le compteur du serveur (`numeroterManquantes`) ; résultat identique sur deux téléphones. Limite : une pièce papier déjà annotée de l'ancien numéro doit être reportée avec le nouveau.

## Partage de SMS de paiement par WhatsApp : « SMSPartagés » (web 182, Android 2.51.0, propriétaire 09/12/2026)
- « Mes SMS de paiement » : case à cocher par SMS + « Tout sélectionner » (SMS filtrés, 100 au plus) + « 💬 Partager par WhatsApp » + « 📚 SMS partagés » (`components/PartageSms.jsx`, `HistoriquePartagesSms.jsx`, `lib/partageSms.js`). Le TEXTE COMPLET est relu dans la boîte de réception du téléphone (les lignes n'en gardent que 10 caractères) ; un SMS qui n'y est plus n'est pas partagé.
- Le SOLDE est BIFFÉ (remplacé par « •••• », le montant du paiement est gardé) par le site (`lib/biffer.js`) ET de nouveau par le serveur (`backend/sms_partage.py`, `biffer_solde`), même règle, tests des deux côtés. Chaque SMS peut partir en TEXTE (un message qui les regroupe) ou en IMAGE (PNG dessinée par le site, `imageSms`).
- Table `sms_partages` (« SMSPartagés ») : numéro automatique SMP-ANNÉE-000001 (compteur par compte), date et heure, numéro destinataire, numéro d'origine, intitulé d'origine, SMS partagés (texte avec solde biffé, jamais les images), statut (en_cours → envoye / echec). Routes `POST` et `GET /api/sms-partages` (`routes/sms_partages.py`).
- Envoi par la transmission WhatsApp de Liluvine (`routes/cartes.poster_a_liluvine`, SAWALI) EN ARRIÈRE-PLAN (règle 7) ; accord du destinataire déclaré ; 20 partages par jour et par compte, 8 SMS au plus ; STOP du destinataire respecté (409 : échec lisible). Même clé `LILUVINE_WA_HMAC` que les cartes (sans elle : 503).
- Profil → « Intitulé de la source des partages de SMS » (`IntitulePartageProfil.jsx`, `GET` / `PUT /api/sms-partages/intitule`) : nom vu par le destinataire ; par défaut le numéro WhatsApp du compte ; vide = retour au numéro. Tests : `backend/tests/test_sms_partages.py`, `frontend/tests/partageSms.test.mjs`.

## Réception des SMS partagés et image à la demande (web 183, Android 2.52.0, propriétaire 09/12/2026 : « comment savoir si le SMS a été bien reçu par le destinataire ? et comment voir l'image »)
- « Envoyé » = accepté par Liluvine seulement. La RÉCEPTION vient de l'adresse de retour de SAWALI (règle 7) : `POST /api/webhooks/liluvine-retour` (`backend/routes/retours_sawali.py`, signée `LILUVINE_WA_HMAC`, 5 minutes) ; un retour `statut` dont l'identifiant est `smspart-<partage>-txt|img<n>` range l'état (remis / lu / échec + cause) dans `sms_partages.suivi` ; « remis » et « lu » sont définitifs (aucun recul).
  `reception(p)` (dans `routes/sms_partages.py`) : un partage = 1 message pour les SMS en texte + 1 par image ; il est « remis » / « lu » quand TOUS le sont. Aucun texte ni numéro dans les journaux. Retours `stats_du_jour` (nombres seulement), `desinscription`, `reponse` : acceptés, rien de personnel gardé.
- À SAISIR dans SAWALI (émetteur « paiementmobile » → « URL de retour », « URL des statistiques » vide) : `https://<adresse du serveur auRor>/api/webhooks/liluvine-retour`. Sans cela, le statut reste « Envoyé · en attente de réception ».
- Écran « SMS partagés » : statuts « Envoyé · en attente de réception / Remis / Lu / Non remis » (`lib/receptionPartage.js`, test `tests/receptionPartage.test.mjs`), phrase de détail (« 2 messages sur 2 remis, 1 lu ») ; bouton « 🖼️ Voir l'image » par SMS : l'image est REFABRIQUÉE à partir du texte gardé (solde biffé, même dessin que l'envoi, jamais stockée) avec « Enregistrer l'image ». Tests : `tests/test_sms_partages.py`.

## Plus de 8 SMS : envoi en plusieurs partages (web 184, propriétaire 09/12/2026 : « Partage impossible … at most 8 items … not 18 »)
- Le serveur garde 8 SMS au plus par partage (`ELEMENTS_MAX`). Le site découpe l'envoi (`decouperEnLots` dans `lib/lotsPartage.js`, test `tests/lotsPartage.test.mjs`) : 18 SMS → 3 partages (8 + 8 + 2) envoyés l'un après l'autre, chacun avec son numéro SMP-… et compté dans les 20 partages par jour d'un utilisateur ; l'ADMINISTRATEUR (propriétaire, rôle « admin ») n'a AUCUN plafond (`sans_plafond`) ; bandeau « 📦 … en N partages » et bouton « Envoyer 18 SMS en 3 partages ».
- Échec en cours de route (ex. 20 partages par jour atteints) : les partages partis sont annoncés, seuls les SMS envoyés sont décochés ; les autres restent cochés (aucun doublon). Les images sont fabriquées lot par lot.
- Refus de validation (422) EN FRANÇAIS pour toute l'API (`backend/messages_validation.py`, gestionnaire dans `server.py`, test `tests/test_messages_validation.py`) : traduction d'après le TYPE d'erreur Pydantic (« 8 éléments au maximum, 18 reçus »), champ lisible (« SMS choisis », « n° 4 »), même format {loc, msg, type}, l'entrée envoyée n'est jamais recopiée. Plus aucun message anglais du type « List should have at most… ».

## Réessayer un partage en échec (web 185, propriétaire 09/12/2026 : « possibilité de Réessayer l'envoi en changeant le destinataire »)
- Historique « SMS partagés » → détail d'un partage en échec (envoi refusé ou message non remis) : bloc « 🔁 Réessayer » avec le numéro (modifiable) et l'accord du destinataire.
- `POST /api/sms-partages/{id}/reessayer {telephone, accord, images}` : même numéro SMP ; l'essai précédent est noté dans `essais` (destinataire, motif) ; 5 nouveaux essais au plus (`ESSAIS_MAX`) ; ne compte pas dans les 20 partages par jour.
- Les images ne sont jamais gardées : le site les refabrique (`reessayerPartage` dans `lib/partageSms.js`).
- Identifiant chez Liluvine : `smspart-<id>-r<n>-txt` / `-r<n>-img<k>` au n-ième essai (sinon l'idempotence de Liluvine le prendrait pour un doublon) ; les retours de statut d'un ANCIEN essai sont ignorés (`retours_sawali.noter_statut`).
- Un refus 422 de SAWALI (déjà en français, ex. envoi vers le numéro WhatsApp de Liluvine lui-même, lot SAWALI 519) est relayé tel quel par `poster_a_liluvine`.
- Version 186 : refus de WhatsApp (Meta) traduits en français avec le conseil à suivre (`MOTIFS_META` / `motif_en_francais` dans `routes/sms_partages.py`, appliqués à l'affichage, donc aussi aux anciens partages) ; un 502 « Échec envoi WhatsApp : … » de SAWALI est relayé et traduit. Cas du 09/12/2026 : « healthy ecosystem engagement » (131049) = trop de messages modèles « Marketing » vers un même numéro ; remède : le destinataire écrit d'abord à Liluvine (fenêtre de 24 h ouverte → envoi direct, sans modèle).
- Champ du numéro (partage et « Réessayer ») : `ChampTelephone` (pays et indicatif, +226 par défaut) + aide `AIDE_NUMERO` (8 chiffres suffisent au Burkina).
- Version 187 (propriétaire, 09/12/2026 : « passe l'envoi des SMS en texte par défaut ») : le partage est EN TEXTE par défaut (case « 🖼️ En image » décochée, avertissement `AVERTISSEMENT_IMAGES` dès qu'une est cochée) ; « Réessayer » repart EN TEXTE (`garder_images=False` par défaut, case « Renvoyer plutôt les images »). Les SMS en texte sont regroupés en messages de 850 caractères au plus (`TEXTE_MESSAGE_MAX`, `messages_texte` : limite de 900 des modèles WhatsApp), identifiants `txt`, `txt2`…, nombre gardé dans `nb_textes` pour le suivi de réception.
- Version 188 (propriétaire, 10/12/2026 : « Fait le découpage par SAWALI » et « que le SMS ou l'image soit infalsifiable… filigrane très discret ou QR code ») :
  - Découpage confié à SAWALI (lot 520 : texte libre dans la fenêtre de 24 h, sinon modèles de 900 caractères numérotés « (k/n) ») : `TEXTE_MESSAGE_MAX` passe à 4 000 (auRor ne coupe plus qu'au-delà d'un message WhatsApp).
  - PREUVE INFALSIFIABLE : chaque SMS partagé a un CODE DE VÉRIFICATION de 12 caractères (alphabet sans 0/O/1/I/L, ≈ 59 bits), tiré par le site (`lib/preuve.js`, `codeVerification`, test `tests/preuve.test.mjs`) pour être imprimé dans l'image AVANT l'envoi, sinon par le serveur (`nouveau_code_verif`) ; format contrôlé et unicité (422 / 409), gardé dans `sms[i].verif` (index `sms.verif`). L'image porte un QR code discret (modules entiers + marge de 4 modules), « 🔐 Vérif. XXXX-XXXX-XXXX » et un filigrane très pâle « auRor · CODE » en diagonale ; le texte et la légende WhatsApp portent « 🔐 Vérifier : https://auror.space/v/CODE ». « Réessayer » et « Voir l'image » gardent le même code.
  - Page PUBLIQUE `/v/:code` (`pages/VerifierPreuve.jsx`, route avant `RouteProtegee`) ← `GET /api/preuves/{code}` (`routeur_preuves`, sans compte, limiteur `limiter_appels_publics`) : montre le SMS ORIGINAL (solde masqué), le n° SMP, la date et l'intitulé de la source ; JAMAIS le numéro du destinataire ni le compte. 404 « Preuve introuvable ». Limite dite au propriétaire : prouve que le texte n'a pas été modifié depuis son partage via auRor, pas que l'opérateur a réellement émis le SMS.

## Vigie — caméras et détections (dossier `vigie-cameras/`, version 1.2.0, propriétaire 09/12/2026 : « paramétrer tout type de caméra avec les protocoles existants… détections visages et plaques »)
- Trois parties : `passerelle/` (Python FastAPI, à installer sur un PC du réseau des caméras : lit les flux, fait les détections, journal SQLite local, sert le site), `site/` (React, servi par la passerelle), `android/` (coquille `com.ouoba.vigie` : adresse de la passerelle puis WebView).
- Protocoles (`passerelle/protocoles.py`, liste finie + 16 fabricants en suggestion) : RTSP / RTSPS, ONVIF (`onvif.py` : découverte du réseau et lecture du flux), MJPEG, image fixe HTTP, HLS, RTMP, webcam USB, fichier vidéo d'essai, adresse complète. Détections (`detection.py`) : visages = YuNet d'OpenCV (repérage seulement, AUCUNE identification), plaques = fast-alpr (repérage + lecture). Tout est calculé sur la passerelle.
- Journal (`flux.py`, `FiltreEvenements`) : une plaque est notée après 2 lectures identiques en 5 s, puis plus pendant 60 s ; un « passage » de visage après 2 détections de suite. Conservation 30 jours par défaut.
- Sécurité : mot de passe choisi au premier lancement (empreinte scrypt), jeton de session en en-tête, billets de 5 minutes pour les adresses d'images ; le mot de passe d'une caméra ne sort jamais de l'API.
- Charte graphique de Vigie (ne pas reprendre celle d'auRor) : sarcelle #0e7c86, nuit pétrole #0b1f24, ambre #f2b705 (`site/tailwind.config.js`).
- Avant toute livraison : `cd vigie-cameras/passerelle && python -m pytest tests` ; `cd vigie-cameras/site && npm test && npm run build`. La version est la même dans `passerelle/version.py`, `site/src/version.js` et `site/package.json` (test `version.test.mjs`).
- Téléphone comme caméra (1.1.0, propriétaire 10/12/2026) : protocole `telephone` ; le téléphone ENVOIE ses images par `PUT /api/telephone/{id}/image` (en-têtes `X-Cle-Vigie`, `X-Rotation`), la clé (colonne `mot_de_passe`, créée par la passerelle, jamais renvoyée par la fiche) se lit par `GET /api/cameras/{id}/liaison` sous la forme « id.clé » (`POST …/liaison/renouveler` pour en changer). Code : `flux.py` (`DepotTelephones`, `SourceTelephone`), `serveur.py`, site `LiaisonTelephone.jsx`, Android `CameraActivity` (CameraX) ouverte par le pont `ouvrirModeCamera()`. Test : `test_telephone_comme_camera`.
- Envoi en arrière-plan et mode découverte (1.2.0, propriétaire 10/12/2026) : l'envoi du téléphone-caméra est un service de premier plan (`EnvoiCameraService`, type `camera`, notification « Arrêter », WakeLock) piloté par `CameraActivity` ; sans adresse de passerelle l'application charge le site de DÉCOUVERTE embarqué (`site/src/lib/demo.js`, données fictives, aucun réseau : `WebViewAssetLoader`, tout autre hôte refusé + CSP `connect-src 'self'`). AVANT de construire l'APK : `cd vigie-cameras/site && npm run construire-android` (copie dans `android/app/src/main/assets/demo/`, non commité). Pont : `modeDecouverte()`, `changerAdresse()`, `quitterLaPasserelle()`, `ouvrirModeCamera()`. Test : `site/tests/demo.test.mjs` ; copie des protocoles : `passerelle/exporter_reference.py`.
