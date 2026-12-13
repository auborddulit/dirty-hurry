# Padpermi — consignes pour Claude Code

Padpermi est une application Android libre d'itinéraires sans voiture en Occitanie : cars liO, trains SNCF et réseaux urbains, avec le temps réel. Signature : « Le plein, c'est pour les autres. »

## Documents de référence

Lis-les avant d'écrire du code, et relis la partie concernée avant chaque changement.

| Fichier | Rôle | Fait foi pour |
|---|---|---|
| `docs/cahier-des-charges.md` | Périmètre, écrans, règles, critères d'acceptation | Le comportement |
| `docs/prototype/index.html` | Les neuf écrans cliquables, en HTML | L'apparence et les enchaînements |
| `docs/identite/` | Logo, mascotte, icônes, règles d'usage | L'identité visuelle |

Le prototype contient des données inventées et des fonds de carte schématiques : ne reprends ni ses horaires ni ses cartes, seulement sa mise en page, ses couleurs, ses textes et sa navigation.

Si deux documents se contredisent, ou si une demande contredit le cahier des charges, dis-le et demande avant de trancher.

## Avec qui tu travailles

Le propriétaire du projet (auborddulit) n'est pas développeur.

- Écris-lui en français simple, sans jargon. Explique tout terme technique que tu ne peux pas éviter.
- Ne lui demande jamais de lancer une commande, d'installer un outil ou de lire du code. Tout passe par GitHub et par l'APK à installer sur son téléphone.
- Quand une action de sa part est indispensable (créer un secret GitHub, autoriser un domaine, tester sur son téléphone), donne les étapes une par une, avec le nom exact des boutons.
- Termine chaque tâche par un compte rendu court : ce qui a changé pour l'utilisateur, ce qui a été vérifié et comment, ce qui n'a pas pu l'être, ce qu'il doit tester sur son téléphone.

## Règles techniques

- Kotlin, Jetpack Compose, Material 3. Android 8.0 minimum (API 26).
- Aucun service Google (pas de Google Play Services, Firebase, Google Maps), aucune publicité, aucune mesure d'audience, aucun compte utilisateur.
- Licence AGPL-3.0-or-later. Chaque fichier de code commence par :
  ```
  Padpermi — itinéraires sans voiture
  Copyright (C) 2026 auborddulit
  SPDX-License-Identifier: AGPL-3.0-or-later
  ```
- Avant d'ajouter une bibliothèque, vérifie que sa licence est compatible avec l'AGPL-3.0, et ajoute-la à la liste affichée dans « À propos ».
- Aucun texte visible en dur dans le code : tout est dans les ressources, en français (`values-fr`) et en anglais (`values`, langue par défaut).
- L'adresse du serveur MOTIS est définie à un seul endroit. Chaque requête porte un en-tête `User-Agent` qui identifie Padpermi et sa version.
- Pour le format des réponses MOTIS, lis la spécification `openapi.yaml` du dépôt `motis-project/motis` plutôt que de te fier à ta mémoire. Enregistre des réponses d'exemple dans les ressources de test.
- Les couleurs viennent d'un thème unique calculé à partir de l'accent choisi. Aucun code couleur dans les écrans.
- Zones tactiles d'au moins 48 dp, descriptions pour le lecteur d'écran sur chaque bouton à icône, et jamais d'information portée par la couleur seule.
- Aucun secret dans le dépôt : la clé de signature et ses mots de passe vivent dans les secrets GitHub.

## Vérifier avant de dire que c'est fini

- Les tests automatiques passent.
- L'app compile : la fabrication GitHub Actions est verte. Si le SDK Android n'est pas disponible dans ta session, pousse la branche et lis le résultat de la fabrication avec `gh`.
- Tu n'as pas de téléphone : dis clairement que rien n'a été vu à l'écran, et liste ce que le propriétaire doit vérifier lui-même.
- Si le serveur de données n'est pas joignable depuis ta session, dis-le au lieu de supposer que les appels fonctionnent, et appuie-toi sur les réponses d'exemple enregistrées.
- Ne déclare jamais une tâche terminée avec une fabrication rouge ou des tests en échec.

## Façon de travailler

- Une branche par tâche, puis une demande de fusion (pull request) décrite en français : quoi, pourquoi, comment tester.
- GitHub Actions fabrique un APK pour chaque demande de fusion et pour chaque version publiée.
- Messages de commit en français, à l'impératif, une idée par commit.
- Numéros de version : 0.1, 0.2… À chaque version, mets à jour `CHANGELOG.md` en français et en anglais.
- Quand un comportement change, mets à jour `docs/cahier-des-charges.md` dans la même demande de fusion.
- Quand tu apprends quelque chose d'utile pour la suite (piège, décision, convention), ajoute-le à ce fichier.

## À ne pas faire

- Ajouter une fonction classée « plus tard » ou « hors projet » dans le cahier des charges sans accord explicite.
- Proposer la voiture dans un itinéraire.
- Utiliser les logos ou les couleurs de liO, de la SNCF ou des réseaux urbains.
- Changer de bibliothèque, de serveur ou d'architecture sans l'expliquer et obtenir un accord.
- Supprimer ou affaiblir un test pour faire passer la fabrication.

## Notes apprises en cours de route

(À compléter au fil du projet.)
