# Prompts de maintenance pour Claude Code

Chaque bloc se colle dans une nouvelle session Claude Code ouverte sur le dépôt. Remplacez les passages entre crochets. `CLAUDE.md` est lu automatiquement à chaque session : inutile de répéter ses règles.

## Signaler un problème

```
J'ai un problème dans Padpermi, version [numéro affiché dans À propos].

Ce que j'ai fait : [les gestes, dans l'ordre]
Ce que j'attendais : [...]
Ce qui s'est passé : [...]
Mon téléphone : [marque, modèle, version d'Android]
[Capture d'écran jointe si possible]

Trouve la cause avant de corriger, et explique-la-moi en une ou deux phrases simples. Ajoute un test qui échoue à cause de ce problème, puis corrige. Dis-moi ce que je dois vérifier sur mon téléphone avec le nouvel APK.
```

## Demander une nouvelle fonction

```
Je voudrais ajouter ceci à Padpermi : [description, avec un exemple d'usage].

Avant de coder, relis docs/cahier-des-charges.md et dis-moi :
- si cette fonction y est déjà prévue, classée « plus tard » ou absente ;
- ce qu'elle change dans les écrans existants ;
- ce qu'elle risque de compliquer ou de casser ;
- les questions auxquelles je dois répondre.

Attends ma réponse, puis mets à jour le cahier des charges et réalise la fonction dans la même demande de fusion.
```

## Publier une nouvelle version

```
Prépare la version [numéro] de Padpermi.

- Vérifie que la branche main est verte.
- Mets à jour le numéro de version et CHANGELOG.md, en français et en anglais, avec des phrases compréhensibles par un utilisateur.
- Crée la version sur GitHub avec l'APK signé joint.
- Donne-moi le texte court à copier pour annoncer la version, et la liste de ce que je dois vérifier sur mon téléphone avant de la partager.
```

## Entretien régulier (une fois par mois environ)

```
Fais l'entretien de Padpermi.

1. Bibliothèques et outils : regarde ce qui est périmé, mets à jour ce qui est sûr, et signale ce qui demande une décision. Vérifie que les licences restent compatibles avec l'AGPL-3.0.
2. Serveur de données : relis la spécification MOTIS actuelle et compare-la à nos appels. Signale tout appel déprécié ou tout champ qui a changé.
3. Sources : vérifie que les jeux de données liO et SNCF sont toujours publiés aux adresses citées dans le cahier des charges, et si le temps réel du secteur Aveyron est arrivé.
4. Android : signale toute nouvelle exigence qui nous concerne.
5. Lance les tests et la fabrication.

Termine par un compte rendu : ce que tu as mis à jour, ce qui reste à décider, ce que je dois tester. Ne change aucun comportement visible sans me le demander.
```

## Ajouter un réseau de transport

```
Je voudrais que Padpermi couvre aussi le réseau [nom du réseau, ville].

Vérifie d'abord si ses horaires et son temps réel sont publiés en données ouvertes, sous quelle licence, et si notre serveur de calcul les intègre déjà. Dis-moi ce que tu trouves et ce que cela implique. S'il n'y a rien à changer dans l'app, ajoute seulement le réseau aux sources citées dans À propos et dans le cahier des charges.
```

## Passer sur un serveur de calcul dédié

```
Je veux préparer le passage de Transitous à notre propre serveur MOTIS.

Explique-moi d'abord, simplement : ce qu'il faut louer, ce que cela coûte environ par mois, ce qu'il faudra entretenir, et les risques. Liste les réseaux d'Occitanie à charger et l'adresse de leurs données. Ne change rien dans l'app tant que je n'ai pas validé : à la fin, seul le réglage de l'adresse du serveur doit bouger.
```

## Ajouter ou corriger une traduction

```
[Ajoute la langue : ... / Corrige ces textes en anglais : ...]

Garde le ton de l'app : sobre, avec une pointe d'humour à froid. Les phrases d'humour s'adaptent, elles ne se traduisent pas mot à mot. Montre-moi les textes avant de les intégrer.
```

## Reprendre après une longue pause

```
Je reviens sur Padpermi après une pause. Fais-moi un état des lieux en français simple : où en est le projet par rapport au cahier des charges, ce qui est publié, les demandes de fusion ouvertes, les problèmes connus, et les trois prochaines choses que tu me conseilles de faire, dans l'ordre.
```
