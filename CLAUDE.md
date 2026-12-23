# Padpermi — consignes pour Claude Code

Padpermi est une application Android libre d'itinéraires sans voiture en Occitanie : cars liO, trains SNCF et réseaux urbains, avec le temps réel. Signature : « Le plein, c'est pour les autres. »

## Documents de référence

Lis-les avant d'écrire du code, et relis la partie concernée avant chaque changement.

| Fichier | Rôle | Fait foi pour |
|---|---|---|
| `docs/cahier-des-charges.md` | Périmètre, écrans, règles, critères d'acceptation | Le comportement |
| `kit-graphisme-app/GUIDE-DE-STYLE.md` | Look commun des apps d'auborddulit (sous-module Git) | Les couleurs, les accents, la section « Apparence » des réglages |
| `docs/prototype/index.html` | Les neuf écrans cliquables, en HTML | La mise en page et les enchaînements (plus les couleurs) |
| `docs/identite/` | Logo, mascotte, icônes, règles d'usage | L'identité visuelle |

Le prototype contient des données inventées et des fonds de carte schématiques : ne reprends ni ses horaires ni ses cartes, seulement sa mise en page, ses textes et sa navigation. Il ne fait plus foi pour les couleurs : depuis le ticket n° 55, le kit graphisme l'emporte pour le look commun (le cahier des charges passe toujours avant le guide du kit pour le comportement).

Si deux documents se contredisent, ou si une demande contredit le cahier des charges, dis-le et demande avant de trancher.

## Avant de commencer un ticket

- Lis `CONTRIBUTING.md` (esprit, direction, règles de contribution) et le ticket en entier.
- Ne fais que ce que le ticket demande. Un défaut vu en passant se signale dans la demande de fusion ; il ne se corrige pas d'office.
- Une question ? Pose-la en commentaire du ticket et attends la réponse, plutôt que de trancher.
- Le lien `padpermi://itineraire…` et l'identifiant `io.github.auborddulit.padpermi` sont un contrat avec The French Tchou : ne les modifie jamais sans accord du propriétaire.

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
- Les textes français **tutoient** (« Où vas-tu ? », « Touche l'étoile »), jamais « vous », « votre », « vos » : règle du kit graphisme (§ 9). Tourne la phrase pour éviter un accord au genre de la personne (« Padpermi te préviendra », pas « tu seras prévenu »). `TutoiementTest` relit `values-fr/strings.xml` et échoue s'il trouve un vouvoiement. Le `CHANGELOG.md` (affiché dans « Quoi de neuf ») garde pour l'instant ses anciennes lignes au vouvoiement.
- L'adresse du serveur MOTIS est définie à un seul endroit. Chaque requête porte un en-tête `User-Agent` qui identifie Padpermi et sa version.
- Pour le format des réponses MOTIS, lis la spécification `openapi.yaml` du dépôt `motis-project/motis` plutôt que de te fier à ta mémoire. Enregistre des réponses d'exemple dans les ressources de test.
- Les couleurs viennent du thème du kit graphisme (`KitTheme`, lu par `Kit.couleurs`), calculé à partir de l'accent et du thème choisis. Aucun code couleur dans les écrans, ni dans `ui/theme/Theme.kt`.
- Zones tactiles d'au moins 48 dp, descriptions pour le lecteur d'écran sur chaque bouton à icône, et jamais d'information portée par la couleur seule.
- Aucun secret dans le dépôt : la clé de signature et ses mots de passe vivent dans les secrets GitHub.

## Vérifier avant de dire que c'est fini

- Les tests automatiques passent.
- L'app compile : la fabrication GitHub Actions est verte. Si le SDK Android n'est pas disponible dans ta session, pousse la branche et lis le résultat de la fabrication avec `gh`.
- Tu n'as pas de téléphone : dis clairement que rien n'a été vu à l'écran, et liste ce que le propriétaire doit vérifier lui-même.
- Si le serveur de données n'est pas joignable depuis ta session, dis-le au lieu de supposer que les appels fonctionnent, et appuie-toi sur les réponses d'exemple enregistrées.
- Ne déclare jamais une tâche terminée avec une fabrication rouge ou des tests en échec.

## Façon de travailler

- Une branche et une demande de fusion (pull request) par ticket, décrite en français : quoi, pourquoi, comment tester. La description contient `Closes #N` (N = numéro du ticket) : le mot-clé reste en anglais, sinon GitHub ne ferme pas le ticket (« Ferme #16 » n'a pas fermé le n° 16).
- Surveille la fabrication de la demande de fusion jusqu'au vert, et corrige-la si elle est rouge.
- GitHub Actions fabrique un APK d'essai pour chaque demande de fusion (artefact `apk-essai`). À chaque fusion dans `main`, il publie seul une version à trois chiffres (`v0.1.72`, `v0.1.73`…) et `latest`, avec `Padpermi.apk` et sa somme SHA-256.
- Messages de commit en français, à l'impératif, une idée par commit.
- Numéros de version : 0.1, 0.2… sont décidés par le propriétaire (`versionAffichee` dans `app/build.gradle.kts`) ; le troisième chiffre est le numéro de fabrication, ajouté à chaque fusion (fabrication commune du kit). Si le produit change, complète la partie « À venir » de `CHANGELOG.md` en français et en anglais : sa première partie sert de notes de version. Ne touche pas à `versionAffichee` sauf si le ticket le demande.
- Quand un comportement change, mets à jour `docs/cahier-des-charges.md` dans la même demande de fusion.
- Quand tu apprends quelque chose d'utile pour la suite (piège, décision, convention), ajoute-le à ce fichier.

## À ne pas faire

- Ajouter une fonction classée « plus tard » ou « hors projet » dans le cahier des charges sans accord explicite.
- Proposer la voiture dans un itinéraire.
- Utiliser les logos ou les couleurs de liO, de la SNCF ou des réseaux urbains.
- Changer de bibliothèque, de serveur ou d'architecture sans l'expliquer et obtenir un accord.
- Supprimer ou affaiblir un test pour faire passer la fabrication.

## Notes apprises en cours de route

- **Outils de fabrication (décembre 2026)** : Android Gradle Plugin 9 (Kotlin intégré, pas de plugin `kotlin-android`), Java 21, `compileSdk` 37.2 exigé par les bibliothèques AndroidX récentes, `targetSdk` 36.
- **Fabriquer dans une session cloud** : l'environnement « padpermi » autorise `api.transitous.org`, `dl.google.com` et `tiles.openfreemap.org`. Le SDK Android s'installe dans `/opt/android-sdk` (`platforms;android-37.2`, `build-tools`) ; lancer ensuite `ANDROID_HOME=/opt/android-sdk ./gradlew --no-daemon :app:testDebugUnitTest :app:lintDebug :app:assembleRelease`.
- **MOTIS version 6** : `/api/v6/plan`, `/api/v6/stoptimes`, `/api/v6/map/stops`, `/api/v6/stop`, `/api/v6/trip` ; la recherche de lieux reste `/api/v1/geocode`. Revérifier dans `openapi.yaml` avant d'y toucher.
- **Cars liO** : le serveur les classe en `BUS`. On les reconnaît à l'identifiant de ligne qui commence par `fr-reseau-lio` (voir `MotisMapper.kindOf`).
- **Noms « START » et « END »** : le serveur nomme ainsi le départ et l'arrivée donnés en coordonnées ; l'app les remplace par les noms choisis par l'utilisateur.
- **Heures** : toujours affichées dans le fuseau Europe/Paris (`model/Formats.kt`), jamais celui du téléphone.
- **Essai de parcours** (`ParcoursTest`) : lance l'app entière avec Robolectric face à un faux serveur et écrit des captures d'écran dans `app/build/captures`. Regarde ces captures après tout changement d'interface. Les cartes MapLibre n'y sont pas rendues.
- **Robolectric et Maven Central** : Maven Central limite le téléchargement des gros fichiers Robolectric (erreur 429). Le projet passe par la copie hébergée sur `maven-central.storage-download.googleapis.com` pour ces seuls fichiers (`settings.gradle.kts` et `app/build.gradle.kts`).
- **Dans les essais d'interface**, chercher les textes avec `useUnmergedTree = true` : les boutons fusionnent leur contenu.
- **Signature** : la fabrication lit quatre secrets GitHub (`PADPERMI_KEYSTORE_BASE64`, `PADPERMI_KEYSTORE_PASSWORD`, `PADPERMI_KEY_ALIAS`, `PADPERMI_KEY_PASSWORD`), passés à la fabrication commune du kit, qui ne les donne qu'à son travail « APK signé » (branche principale seulement) et les remet au build sous les noms `PADPERMI_KEYSTORE_FILE`, `PADPERMI_KEYSTORE_PASSWORD`, `PADPERMI_KEY_ALIAS`, `PADPERMI_KEY_PASSWORD`. L'APK d'une demande de fusion est toujours un APK d'essai (clé de test d'Android) : il ne s'installe pas par-dessus la version publiée ; pour l'essayer, désinstaller l'app d'abord, ou attendre la fusion. Sans secrets, rien n'est publié.
- **Sécurité de la fabrication** : `.github/workflows/fabrication.yml` appelle `auborddulit/kit-graphisme-app/.github/workflows/fabriquer-apk.yml@main`, qui reprend les règles de Padpermi (seul « Publication » écrit, sans aucun secret ; actions désignées par leur empreinte ; aucune valeur `${{ … }}` dans un `run:` ; aucune sortie du travail qui voit les secrets). Une correction de la fabrication se fait dans le kit, par une demande de fusion du kit, jamais d'ici.
- **Durées et heures dans les textes** : utiliser des espaces insécables (`\u00A0`) pour éviter une coupure du type « 1 / h 15 ».
- **Animations** : elles vivent dans `ui/components/Loading.kt` (mascotte qui marche, silhouettes d'attente, fondu `loadingFade`). Garde-les discrètes et courtes, sans information portée par le mouvement seul. Les essais Compose coupent d'eux-mêmes les animations sans fin : elles n'apparaissent pas en mouvement dans les captures.
- **Dates des réponses d'exemple** : elles datent du 14 décembre 2026. `ParcoursTest` décale leurs dates à demain (`demain()`), sinon l'app écarte les départs passés et l'essai échoue selon le jour. Fais de même pour tout nouvel essai qui dépend de « maintenant ».
- **Commune d'un arrêt** : `/api/v6/plan` ne la donne pas. Elle vient de `/api/v1/reverse-geocode` (zone marquée `default`), un appel par arrêt, gardé en mémoire dans `TripSearchViewModel`. `Formats.communeToShow` évite de la répéter quand le nom de l'arrêt la contient.
- **Distances dans les textes** : espace insécable aussi (« 310 m »).
- **Suggestions de recherche** : `MotisMapper.suggestions` ne garde que la France (zone de niveau administratif 2 nommée « France ») et classe par distance à `Locator.lastKnown`. Ce tri se fait sur le téléphone : ne jamais envoyer cette position au serveur depuis la recherche.
- **Branche de travail déjà en demande de fusion** : avant de repartir de `main`, vérifie que la branche n'a pas une demande de fusion encore ouverte, sinon tu écraserais son contenu.
- **Lignes d'un arrêt favori** : `Store.hiddenLines` retient les lignes et directions *décochées* (`LineChoice` = ligne + destination affichée), pas les cochées, pour qu'une ligne inconnue reste visible. Tout affichage ou alerte sur un arrêt favori passe par `LineChoices.visible`. L'écran de l'arrêt, lui, montre toujours tout.
- **Captures des menus** : dans `ParcoursTest`, les menus déroulants apparaissent tronqués dans les captures ; ce n'est pas un défaut de l'app.
- **Filtres de modes** : `ModeFilter` garde les anciens noms `TRAIN` et `URBAN` uniquement pour relire les favoris enregistrés avant ; ne les supprime pas, et passe toujours par `ModeFilter.normalize`.
- **Longue marche** : `MotisClient.plan` relance seul la recherche avec une heure de marche quand une adresse ne donne rien ; pour les pages « plus tôt / plus tard », repasser `longWalk` de la première réponse.
- **Version publiée par la fabrication** : chaque fusion dans `main` publie une version, même si elle ne change que des documents (règle commune du kit).
- **Carte du trajet** : le panneau des étapes (`TripStepsPanel`) est essayé seul dans `PanneauEtapesTest`, puisque la carte MapLibre ne s'affiche pas sans téléphone. Le déplacement de la carte vers une étape passe par le paramètre `focus` de `PadpermiMap`.
- **Champ de saisie dans une fenêtre** (`PlaceNameDialog`) : utiliser le champ « à état » (`OutlinedTextField(state = …)`). Avec l'ancienne forme (`value`/`onValueChange`), l'essai Robolectric ne revient jamais au repos dès qu'un champ est dans une fenêtre.
- **« Ma position »** : c'est un `Place` marqué `here = true`, sans coordonnées ; `TripSearchViewModel.search` les lit au moment de chercher. Jamais de recherche récente avec un tel lieu. Un trajet favori peut en partir (ticket n° 46) : `FavoriteTrips.savable` retire les bouts à pied ou à vélo qui touchent la position, `withoutPosition` remet ses coordonnées à zéro, et `refreshRequest` repart du premier (ou dernier) arrêt. La phrase sur l'envoi au serveur doit rester à l'écran partout où la position part (recherche, section « Lieux » de l'accueil).
- **Position pendant un trajet** : `TripSearchViewModel.trackPosition` ne tourne que tant que le détail ou la carte est à l'écran, et seulement autour des heures du trajet (`TripProgress.isOngoing`). Le calcul « Vous êtes ici » (`TripProgress.locate`) se fait sur le téléphone : ne jamais envoyer cette position.
- **« Passer par »** : le serveur n'accepte qu'un identifiant d'arrêt dans `via`, d'où la recherche limitée aux arrêts pour ce champ.
- **Voies et quais** : champ `track` des réponses ; présent seulement en gare et peu avant le départ (vu à Toulouse Matabiau et Montpellier). Réponse d'exemple : `stoptimes_toulouse_voies.json`.
- **Clés** : une recherche récente se reconnaît par `tripKey(from, to, via)` (`data/Store.kt`) ; un trajet favori par `favoriteTripKey` (`data/FavoriteTrips.kt` : sa date et `TripSignature`, plus ses lieux s'il n'a aucun véhicule). Jamais de concaténation à la main.
- **Trajets favoris datés** (ticket n° 46) : `FavoriteTrip` garde l'`Itinerary` entier (rendu `@Serializable`, avec `Leg`, `StopPass`, `GeoPoint`), la recherche d'origine, `updatedAt`, `gone` et les communes. Enregistrés sous la clé `saved_trips` ; l'ancienne clé `favorite_trips` est effacée à l'ouverture du `Store`. Toute mise à jour passe par `FavoriteTrips.findAgain`, jamais pour un trajet passé (`isPast`). Le `Store` et le `HomeViewModel` prennent une horloge (`clock`) pour les essais (`TrajetsFavorisTest`). Toucher une carte appelle `TripSearchViewModel.openSavedTrip` (aucun appel au serveur) ; le détail ouvert d'un favori n'a pas la liste des trajets derrière lui, d'où le repli de `onSearchAgain` dans `Navigation.kt`.
- **Format enregistré des trajets favoris** : `Itinerary`, `Leg`, `StopPass`, `GeoPoint` (et `FavoriteTrip`) sont relus à chaque ouverture ; un texte illisible rend `null` et **tous** les trajets favoris s'effacent sans message. Tout nouveau champ de ces classes a une valeur par défaut ; ne jamais renommer ni retirer un champ sans conversion à la lecture. `RelectureTrajetsFavorisTest` relit le texte brut figé `enregistrement/saved_trips_2026-12.json` (version du ticket n° 46) : ne jamais modifier ce fichier pour faire passer l'essai ; pour un nouveau format, ajouter un autre fichier à côté.
- **Jour d'un trajet** : `tripDayText` et `tripDaySpoken` (`ui/components/Texts.kt`) donnent le même texte à la carte d'un trajet favori et au détail (ligne `caption` de `ScreenHeader`, lue au lecteur d'écran par `captionSpoken`). Le texte partagé et l'agenda ne l'utilisent pas.
- **Carte d'un trajet favori** (`FavoriteTripCard`) : tout ce qui se lit est dans une `Column` en `clearAndSetSemantics` avec une seule phrase ; le menu « ⋮ » est posé par-dessus, en haut à droite, pour rester à part. Dans les essais, les textes s'y trouvent avec `useUnmergedTree = true` ; `hideFromAccessibility` ne retire pas un texte de la phrase fusionnée. `SideOrBelow(keepWhole = true)` met l'état dessous dès qu'il ne tient pas en entier à droite.
- **Quoi de neuf** : `CHANGELOG.md` est copié dans l'app à la fabrication (tâche `copierJournal`) et lu par `Changelog.parse`. Garde sa forme : `## version — date`, puis `### Français` et `### English`, une ligne par changement commençant par `- `.
- **Calendrier** : `TripExport.addToCalendar` ouvre l'agenda sur un rendez-vous déjà rempli (`Intent.ACTION_INSERT`), un véhicule à la fois ; la fenêtre `CalendarDialog` les propose un par un. Ne pas revenir à un fichier .ics à plusieurs rendez-vous : essayé sur le téléphone du propriétaire (agenda libre), seul le premier était gardé. Le fichier (`CalendarFile`, prêté par le `FileProvider` du manifeste, dossier `cache/calendar`) ne sert plus que de secours, avec un seul rendez-vous. L'app ne sait pas si le rendez-vous a été enregistré : dire « Ouvert dans l'agenda », pas « Ajouté ».
- **Capturer une fenêtre dans un essai** : `captureScreenRoboImage`, car `onRoot()` ne voit qu'une des deux racines.
- **En-tête d'écran** (`ScreenHeader`) : `actions` pour des boutons à icône en haut à droite, `onEdit` pour rendre le titre touchable (crayon). Dans les essais, on trouve ce titre touchable par le libellé de son action (`SemanticsActions.OnClick`), pas par un texte.
- **Revenir à la vue d'ensemble d'une carte** : paramètre `refit` de `PadpermiMap` (un compteur) ; `onMovedByUser` signale un déplacement au doigt. Le bouton rond `FitRouteButton` est essayé seul dans `PanneauEtapesTest`.
- **Départs suivants d'une étape** (`MotisClient.nextDepartures`, `NextDepartures`) : un `/api/v6/plan` d'arrêt à arrêt avec `maxTransfers=0`, jamais `/api/v6/stoptimes` — même ligne et même sens ne suffisent pas, certains véhicules s'arrêtent avant (car 608 : un sur deux ne va pas au Vigan). Appel seulement au toucher de « Suivants » ; ne jamais le lancer à l'ouverture du détail. Réponses d'exemple : `plan_suivants_tram1.json`, `plan_suivants_608.json`.
- **Relancer une recherche depuis le détail** : `search()` vide le trajet affiché, et le détail revient alors seul en arrière ; d'où le drapeau `leaving` dans `DetailScreen`, sans quoi on recule de deux écrans.
- **Lien reçu d'une autre application** (`padpermi://itineraire?gare=…&heure=…&sens=…`, `model/SearchLink.kt`) : format convenu avec The French Tchou, à ne pas changer d'un seul côté. `MainActivity` (une seule instance, `singleTask`) passe le lien à `PadpermiRoot`, qui attend le premier écran avant de naviguer (sinon plantage à froid : « Navigation graph has not been set »). La gare n'est choisie seule que par `SearchLinks.obvious` (même nom + trains) ; le drapeau `fromLink` du `TripSearchViewModel` lance la recherche dès que les deux lieux sont choisis. Avec deux gares (`de` et `a`, ticket n° 16), les listes des gares incertaines attendent leur tour dans `linkChoices` (départ, puis arrivée).
- **Essais qui dépendent de l'heure ou de la position** : `DetailEtDepartsTest` affiche seuls la frise, les lignes de départ et les cartes de trajet, avec une heure et une position données ; `ParcoursTest` a un second parcours avec l'autorisation de position accordée.
- **Reconnaître un trajet à la mise à jour** (`TripSignature.of`, `model/TripSignature.kt`) : véhicules et heures prévues, plus le mode de chaque bout sans véhicule (`WALK`, `BIKE`). La liste ne remplace que le trajet ouvert, par son identifiant, puis `distinctBy { it.id }` : la `LazyColumn` de `TrajetsScreen` plante si un identifiant y figure deux fois.
- **Pages « plus tôt / plus tard »** : la tâche vit dans `pageJob`, annulée par `search()` et `openLink` ; une page dont la `PlanRequest` n'est plus la courante est ignorée.
- **État vide après relance par Android** : `TrajetsScreen` revient au formulaire (`onEdit`) quand `results` vaut `Idle`, comme `DetailScreen` revient à la liste sans trajet choisi.
- **Essayer `TripSearchViewModel` seul** (`ListeTrajetsTest`) : `compose.waitUntil` ne fait pas tourner le fil principal tant qu'aucun écran n'est affiché ; utiliser la boucle `attendre` (avec `ShadowLooper.idleMainLooper()`). Pour une réponse retardée, bloquer le faux serveur sur un `CountDownLatch` et attendre que la demande y soit arrivée avant d'agir.
- **Cause d'une erreur** (ticket n° 32) : `MotisException.errorCause` donne `ErrorCause` (`OFFLINE`, `SERVER`, `NO_TIMETABLE`), que `ErrorState` et `errorText` traduisent. « Hors connexion » se lit dans l'échec lui-même (`UnknownHostException`, aucune route), pas dans l'état du réseau (autorisation de plus) ; le reste est `Unreachable`. Une date hors des horaires est une erreur 400 au message « outside of loaded timetable window » (réponse d'exemple `plan_hors_horaires_400.json`). Pour simuler l'absence de réseau dans un essai : un `OkHttpClient` dont le `Dns` lève `UnknownHostException`, avec l'adresse du faux serveur local (sinon le mandataire de la session cloud répond à la place du DNS).
- **Police agrandie et paysage** : une colonne d'heures d'une frise prend `timeColumnWidth(style)` (mesure de « 00:00 », 48 dp au moins), la même pour toutes ses lignes ; deux textes côte à côte dont le second est poussé à droite passent par `SideOrBelow`. Pas de `height(…)` fixe autour d'un texte : `heightIn(min = …)`. Un message d'erreur dans un écran à en-tête fixe va dans une `Column` qui défile. `AffichageTest` fait les captures à 200 % (`RuntimeEnvironment.setFontScale(2f)`, remis à 1 dans `@After`) et en paysage (`qualifiers = "fr-w844dp-h390dp-land-xxhdpi"`).
- **Comparer des captures avant/après** : plusieurs captures montrent l'heure du moment (« Mis à jour à 19:06 ») ou arrivent pendant un appel (commune, « Mise à jour… ») ; un écart limité à ces zones ne vient pas du changement.
- **Animations de la carte** : tout déplacement animé passe par `cameraAnimated` (`PadpermiMap.kt`), qui renonce à l'animation quand le téléphone les supprime.
- **Date d'un lien reçu** (ticket n° 30) : `SearchLinks.parse` refuse une date à plus d'un an d'aujourd'hui (paramètre `today`). Dans un essai, une date de lien écrite en dur vieillit : passer un `today` fixe (`SearchLinkTest`) ou partir de `LocalDate.now(…)` (`ParcoursTest`).
- **Calendrier Material 3** : `rememberDatePickerState` plante si le jour marqué sort de `DatePickerDefaults.YearRange` (et `toEpochMilli` déborde pour une année immense). Passer par `pickerStartDate` (`ItineraireScreen.kt`), essayé dans `ChoixDateTest`.
- **Étoile de favori** : `FavoriteStarButton` (pleine si favori, contour sinon ; le lecteur d'écran dit « Ajouter / Retirer des favoris »), dans les `actions` du `ScreenHeader` de l'arrêt et du détail. Dans le détail, seulement si `canBeFavorite()` (pas de trajet depuis ou vers « Ma position »). `subtitleBelow = true` met le résumé sous la ligne de la flèche, aligné sur le titre.
- **Listes de départs alignées** (ticket n° 68) : l'heure est toujours à gauche (`DepartureTime`, colonne `departureTimeWidth()` = mesure de « 00:00 », la même pour toutes les lignes), « dans X min » en gras puis l'état à droite (`DepartureCountdown`). À police agrandie, `DepartureRow` passe la destination, puis la partie droite, sous la ligne (`DepartureShape`, dont la largeur de la partie droite compte « dans 59 min ») au lieu de les rogner. Même règle sur `TripCard` et `FavoriteTripCard` (heures à gauche, « dans X min » à droite par `SideOrBelow`) ; `departureSpoken(departure, now)` lit le compte à rebours. Maquettes : `docs/maquettes/departs-heure-a-gauche/`.
- **Étiquettes des trajets proposés** : `TripLabels.forCards` donne au trajet conseillé l'étiquette de la préférence en premier, même à égalité ; `TripCard` l'affiche pleine (`recommendedLabel`) et le lecteur d'écran dit « Trajet conseillé ». `TripLabels.labels` et `preferred` ne changent pas.
- **Erreur d'une page plus tôt / plus tard** : affichée à la place du bouton touché (`PageButton` dans `TrajetsScreen`) ; une page réussie remet `pageError` à `null`, sinon le bouton ne revient plus.
- **Captures des cartes** : MapLibre ne se charge pas dans Robolectric (`UnsatisfiedLinkError`) ; `LotGraphiqueTest` capture l'en-tête des deux cartes seul, avec les mêmes textes.
- **Calendrier en paysage dans un essai** : les jours sont des textes (« Lundi 28 décembre 2026 », arbre non fusionné) ; pour faire défiler la fenêtre, viser le nœud à `VerticalScrollAxisRange` qui a un ancêtre `isDialog()` — `performScrollTo` fait défiler les mois, pas la fenêtre.
- **Écran essayé seul hors du cadre de l'app** : l'envelopper dans `Surface(color = Kit.couleurs.fond, contentColor = Kit.couleurs.texte)`, sinon le thème sombre garde un fond clair et des titres noirs (c'est le `Scaffold` qui les donne d'habitude).
- **Kit graphisme** (ticket n° 55) : sous-module `kit-graphisme-app/`, fixé au commit `5f0be16`, modules `:kit-base` et `:kit-compose` (`settings.gradle.kts`), `kit.compileSdk=37.2` dans `gradle.properties`. Les deux étapes « Récupérer le code » de la fabrication ont `submodules: true` ; sans cela : « Project directory … kit-base does not exist ». Pour monter de version : suivre `BRANCHER-LE-KIT.md` § 7 et dire ce qui change à l'écran.
- **Couleurs du kit** : `Kit.couleurs.fond`, `carte`, `texte`, `texteSecondaire`, `texteAttenue`, `separateur`, `accent`, `surAccent` (texte sur l'accent), `accentDoux`, `texteAccentDoux`, `erreur`, `sombre`. Correspondance avec les anciens noms : `surface` → `fond`, `onSurface` → `texte`, `onSurfaceVariant` → `texteSecondaire`, `outline` → `texteAttenue`, `outlineVariant` → `separateur`, `card` → `carte`, `onAccent` → `surAccent`, `accentContainer` → `accentDoux`, `late` → `erreur`. Il n'y a plus de vert « à l'heure » (`statusColor`) : seul le rouge est une couleur de sens. Sur le fond doux, le texte reste `texte` (plus contrasté que `texteAccentDoux`) ; `ContrasteTest` vérifie les paires utilisées.
- **Tailles de texte** : `PadpermiTheme` entoure l'app de `KitTheme`, puis remet la typographie Material 3 d'origine (`Typography()`) : celle du kit n'a pas été validée sur maquette pour Padpermi. Il remet aussi `inverseSurface` / `inverseOnSurface` sur `texte` / `fond`.
- **Réglages thème et accent** : `Settings.accent` est un `Accent` du kit, `Settings.theme` un `ModeTheme`, enregistrés par leur clé (`"ocre"`, `"clair"`…) grâce à `AccentSerializer` et `ThemeSerializer`, qui relisent aussi les anciens noms (`OldSettings`). Piège : tout le bloc des réglages est un seul texte JSON ; une valeur illisible le ferait repartir à zéro (langue, modes, préférence…). Ne jamais renommer une clé ni une valeur sans conversion à la lecture, et l'essayer à partir du texte brut de l'ancien format (`ConversionReglagesTest`). Accent par défaut : Ocre (écart voulu avec le guide, qui dit « Système »).
- **Publication et kit** : depuis la fabrication commune, une fusion qui ne fait que monter la version du kit publie aussi une version.
- **« À propos » et réglages** (ticket n° 58) : `AProposScreen` (`ui/reglages/`, route `apropos`) est un écran à part ; les réglages suivent l'ordre du guide (notifications, apparence, langue, « L'appli », `PiedDeVersion`). Les phrases « Ce que l'appli envoie sur Internet » doivent rester vraies : les comparer au tableau « Vie privée » du cahier des charges à chaque nouvel envoi vers un serveur. Le nom « Pad » + « permi » en Outfit n'est que sur cet écran. Dans un essai, la liste des bibliothèques (`R.array.libraries`) se déplie en touchant « Bibliothèques » ; `AffichageTest` capture l'écran à 200 %.
- **Correspondance courte et numéro du train** (ticket n° 72) : `Connections.tight` (`model/Connections.kt`) est la seule règle (moins de 10 min ; « compromise » si le départ précède l'arrivée), utilisée par le détail et `TripCard`. Le numéro (`Leg.trainNumber`, champ `tripShortName`) n'est gardé que pour les trains et s'il est fait de chiffres : les cars et réseaux urbains y mettent des codes internes (« 608-608/18301-12:45 »). Format enregistré avec ces champs : `enregistrement/saved_trips_2026-12_numero.json`.
- **Maven Central en erreur 429 dans une session cloud** : passer à Gradle un script d'initialisation (`-I`, gardé hors du dépôt) qui place `https://maven-central.storage-download.googleapis.com/maven2` devant les dépôts.
- **Alertes** (ticket n° 29) : `/api/v6/stoptimes` classe et filtre à l'heure **réelle**, et un passage supprimé disparaît dès son heure prévue ; la vérification demande donc les départs depuis 30 minutes (`time` + `window`, réponse de quelques Ko même en gare). `/api/v6/plan` ne propose pas un véhicule supprimé : quand un trajet favori n'est plus trouvé, `FavoriteTrips.checkVehicles` interroge `/api/v6/trip` véhicule par véhicule (lu dans le code de MOTIS, jamais vu avec une vraie suppression). Les choix sont dans `DelayCheck`, sans Android (`AlertesTest`) ; le travail entier est essayé dans `TravailAlertesTest`.
- **Textes français : espaces insécables et accords** (ticket n° 33) : dans `values-fr/strings.xml`, l'espace devant « min », « h », « : », « ; », « ? », « ! » et dans « » s'écrit `\u00A0` (`EspacesInsecablesTest` échoue sinon) ; un essai qui cherche un tel texte l'écrit aussi avec `\u00A0`. « Supprimé » s'accorde par `cancelledRes` : seule « Ligne » (mode inconnu, `VehicleKind.OTHER`) est féminine ; les textes `…_feminine` sont identiques en anglais. Compte à rebours : `countdownText` et `countdownSpoken` (« maintenant » sous une minute), énumération : `commaList`. Une espace en fin de ressource s'écrit `\u0020`, sinon Android la retire. En anglais, un seul mot : « trip », « location », « routing server ».
