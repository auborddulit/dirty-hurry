# Prompt initial pour Claude Code

À coller tel quel dans une nouvelle session Claude Code ouverte sur le dépôt `auborddulit/dirty-hurry`.

---

Construis la version 1 complète de Dirty Hurry, en une seule fois.

Commence par lire `CLAUDE.md`, puis `docs/cahier-des-charges.md` en entier, puis ouvre `docs/prototype/index.html` et `docs/identite/REGLES-D-USAGE.md`. Ces fichiers définissent tout : le périmètre, les neuf écrans, les règles d'affichage, l'identité, les choix techniques et les critères d'acceptation. Le dépôt ne contient encore aucun code.

Je ne suis pas développeur. Je ne lancerai aucune commande et je ne lirai pas le code : je testerai l'APK sur mon téléphone Android. Écris-moi en français simple.

## Ce que j'attends à la fin

1. Une application Android qui couvre toute la version 1 du cahier des charges : favoris, calcul d'itinéraire, prochains départs, arrêts autour de moi, carte d'un trajet, carte des arrêts proches, notifications, réglages et À propos, en français et en anglais, thèmes clair et sombre, six couleurs d'accent.
2. Une fabrication automatique GitHub Actions qui produit un APK installable à chaque demande de fusion et à chaque version publiée.
3. Des tests automatiques sur la lecture des réponses du serveur et sur le calcul des retards.
4. Une seule demande de fusion vers `main`, avec une fabrication verte.
5. Un compte rendu en français, décrit plus bas.

## Ordre de travail conseillé

Avance dans cet ordre et fais un commit à chaque étape, pour que l'historique reste lisible. Ne t'arrête pas entre les étapes pour me demander mon accord, sauf blocage réel.

1. Squelette du projet, thème (accent, clair et sombre), navigation à trois onglets, fabrication GitHub Actions. Vérifie que la fabrication est verte avant d'aller plus loin.
2. Accès au serveur MOTIS : recherche d'arrêts, prochains départs, calcul d'itinéraire, détail d'un trajet. Lis la spécification `openapi.yaml` du dépôt `motis-project/motis` pour les noms exacts des champs et la version actuelle des appels. Enregistre des réponses d'exemple pour les tests.
3. Écrans Départs et Prochains départs d'un arrêt, avec les règles d'affichage du temps réel.
4. Écrans Recherche d'itinéraire, Trajets proposés et Détail d'un trajet.
5. Favoris et écran d'accueil, stockage local, recherches récentes.
6. Géolocalisation et « Autour de moi », sans Google Play Services.
7. Cartes (trajet et arrêts proches) avec MapLibre et un fond OpenStreetMap. Choisis un fournisseur de tuiles libre, vérifie ses conditions d'usage, et explique ton choix dans le compte rendu.
8. Notifications par vérification périodique en arrière-plan, selon les règles du cahier des charges.
9. Réglages, À propos, langue, icône adaptative à partir de `docs/identite/`.
10. États de chargement, vides, d'erreur et hors connexion sur chaque écran. Accessibilité.
11. Relecture finale : parcours les seize critères d'acceptation un par un et note pour chacun s'il est couvert par le code, couvert par un test, ou à vérifier sur un téléphone.

## Points d'attention

- **Fidélité visuelle** : reprends la mise en page, les couleurs, les textes et la navigation du prototype. Ses données et ses fonds de carte sont inventés, ne les reprends pas.
- **Fabrication** : si le SDK Android n'est pas installable dans ta session, ne reste pas bloqué. Pousse ta branche et sers-toi de GitHub Actions comme compilateur, en lisant les résultats avec `gh`.
- **Serveur de données** : l'app interroge `https://api.transitous.org`. Si ce domaine n'est pas joignable depuis ta session, dis-le-moi et explique-moi comment l'autoriser dans les réglages de l'environnement, puis continue avec les réponses d'exemple.
- **Signature de l'APK** : prépare la signature par une clé stable lue depuis les secrets GitHub. Tant que ces secrets n'existent pas, la fabrication doit quand même produire un APK de test installable. Dans ton compte rendu, guide-moi pas à pas pour créer la clé, l'enregistrer dans les secrets GitHub et en garder une copie de sauvegarde. Ne mets jamais la clé dans le dépôt.
- **Périmètre** : rien de ce qui est classé « plus tard » ou « hors projet ». Si une décision manque dans le cahier des charges, choisis l'option la plus simple, note-la dans le compte rendu et dans le cahier des charges.

## Compte rendu final

Écris-le en français, court, dans cet ordre :

1. **Comment installer l'APK** sur mon téléphone, étape par étape, depuis la page GitHub.
2. **Ce qui fonctionne**, écran par écran, en une ligne chacun.
3. **Ce que tu as vérifié** et comment (tests, fabrication, appels réels au serveur ou non).
4. **Ce que tu n'as pas pu vérifier** et que je dois tester moi-même, sous forme de liste à cocher reprenant les critères d'acceptation.
5. **Les décisions que tu as prises** à ma place, avec ta raison en une phrase.
6. **Ce que je dois faire** : clé de signature, autorisations éventuelles, fusion de la demande.
