# Dirty Hurry — cahier des charges

13 décembre 2026 · auborddulit

## Présentation

Dirty Hurry est une application Android libre qui calcule des itinéraires sans voiture en Occitanie et affiche les prochains départs en temps réel. Elle réunit les cars liO, les trains SNCF et les réseaux urbains dans une seule interface, sans publicité, sans compte et sans pistage.

Signature : « Vas-y, fais-moi voyager. »

| Décision | Choix arrêté |
| --- | --- |
| Nom | Dirty Hurry, en deux mots |
| Public | Usage personnel d'abord, publication ensuite |
| Plateforme | Android uniquement |
| Logo | Insigne d'inspecteur, dessiné au trait : une plaque, une horloge et une étoile |
| Licence du code | AGPL-3.0 ou ultérieure |
| Licence du logo | Creative Commons BY-SA 4.0 |
| Titulaire des droits | auborddulit |
| Nom et icône | Non réservés : une version modifiée peut les garder |
| Langues | Français et anglais |
| Diffusion | Fichier APK publié sur GitHub |

Références visuelles : le [prototype cliquable](prototype/index.html) montre les neuf écrans et leurs enchaînements, et le dossier [identite](identite/) contient le logo et ses règles. Depuis le ticket n° 55, le look commun (couleurs, fonds, accents, réglages « Apparence ») vient du kit graphisme `kit-graphisme-app` et de son `GUIDE-DE-STYLE.md` : le prototype ne fait plus foi pour les couleurs. En cas d'écart, le kit fait foi pour le look commun, le prototype pour la mise en page, et ce document pour le comportement.

## Périmètre

La version 1 couvre six fonctions ; d'autres sont remises à plus tard.

| Fonction | Version 1 | Détail |
| --- | --- | --- |
| Favoris | Oui | Trajets et arrêts enregistrés, avec leur état en direct. C'est l'écran d'accueil. |
| Calcul d'itinéraire | Oui | De A à B, départ ou arrivée à une date et une heure choisies, filtres par mode. |
| Prochains départs | Oui | Par arrêt ou gare, avec retards, suppressions et perturbations. |
| Arrêts autour de moi | Oui | Liste des arrêts proches par géolocalisation, et carte de ces arrêts. |
| Carte d'un trajet | Oui | Tracé du trajet et de ses correspondances sur une carte. |
| Notifications | Oui | Alerte en cas de retard ou de suppression sur un favori. |
| Recherche demandée par une autre application | Oui | The French Tchou (billets de train) ouvre Dirty Hurry sur une recherche déjà remplie avec une gare et une heure. Les deux applications se parlent par un lien, sur le téléphone ; aucun serveur, aucun compte (ticket n° 13). |
| Voir son billet de train | Oui | Dans le détail d'un trajet favori, « Voir mon billet » ouvre The French Tchou sur le billet du train. Lien sur le téléphone ; Dirty Hurry ne lit aucun billet (ticket n° 14, décision du propriétaire). |
| Carte des cars en direct | Plus tard | Position des véhicules liO. Le flux existe, mais le serveur de calcul ne le traite pas. |
| Widget d'écran d'accueil | Plus tard | Prochains départs d'un arrêt favori. |
| Choisir un lieu sur la carte | Plus tard | Appui long : « Partir d'ici », « Aller ici » (ticket n° 10). |
| Trajet en cours sur l'écran verrouillé | Plus tard | Prochaine étape visible sans déverrouiller (ticket n° 11). |
| Achat de billets | Hors projet | Dirty Hurry informe, il ne vend rien. |

Réseaux couverts : cars liO, trains SNCF (TER, Intercités, TGV) et réseaux urbains des villes de correspondance, à commencer par Montpellier (TaM). La voiture n'est proposée dans aucun itinéraire.

## Écrans et parcours

L'app compte douze écrans, organisés autour de trois onglets en bas : Favoris, Itinéraire, Départs. Les réglages s'ouvrent par la roue en haut de l'accueil et s'affichent en plein écran.

| Écran | Contenu | Actions |
| --- | --- | --- |
| Mes favoris (accueil) | Trajets favoris : un trajet précis à une date précise, sur une carte par trajet (le jour en petit, « Aujourd’hui · mer. 16 déc. » ; les heures en grand, « 11:51 → 14:09 », et « dans 12 min » à leur droite, en gras, à moins d’une heure du départ ; dessous les lieux et la durée, « Les Tilleuls → Gare du Pont · 49 min » ; les pastilles des lignes et, à droite ou dessous s’il n’y tient pas en entier, l’état en toutes lettres), les trajets à venir d’abord par ordre de départ, puis les trajets passés (en gris, étiquette « Trajet passé » et lien « Chercher à nouveau ») ; arrêts favoris avec leurs prochains passages ; lieux enregistrés sous un nom choisi (« Maison », « Chez Mamie ») avec leur adresse | Ouvrir un trajet (son détail enregistré, même sans connexion) ou un arrêt ; « Chercher à nouveau » d’un trajet passé : la liste des trajets pour la même recherche, à partir de maintenant ; toucher un lieu pour chercher un trajet vers lui (depuis « Ma position » si la position est déjà autorisée, sinon le départ reste à choisir) ; bouton « ⋮ » de chaque favori : supprimer (avec « Annuler » pendant quelques secondes), pour un arrêt choisir les lignes et directions à afficher, pour un lieu le renommer ; bouton flottant « Nouvel itinéraire » ; roue des réglages |
| Recherche d'itinéraire | Départ, arrivée, étape « Passer par » facultative, Partir ou Arriver, date et heure, résumé des options de trajet, recherches récentes. Quand le champ Départ ou Arrivée est touché et encore vide : « Ma position » (avec la phrase « Envoyée au serveur de calcul pour cette recherche ») et les lieux enregistrés | Inverser départ et arrivée ; choisir « Ma position » ou un lieu enregistré ; partir de sa position par le bouton « Partir de ma position » du champ Départ vide (même chemin que « Ma position » : demande d'autorisation, message en cas de refus) ; une fois « Ma position » choisie, la phrase « Envoyée au serveur de calcul pour cette recherche » reste sous le champ ; vider un champ Départ ou Arrivée rempli par sa croix « Effacer », qui y place le curseur ; enregistrer une suggestion comme lieu par son étoile, en lui donnant un nom ; ajouter l'étape « Passer par » (un arrêt ou une gare) par le lien souligné « Passer par un arrêt » sous les champs, la retirer par la croix de son champ ; choisir date et heure (en paysage, le calendrier défile comme l'horloge, « OK » reste atteignable) ; ouvrir les options de trajet ; Chercher |
| Options de trajet | La préférence (le plus rapide, le moins de correspondances, le moins de marche), la marge aux correspondances (serrée, normale, tranquille), puis un interrupteur par mode : train à grande vitesse, train grandes lignes, train régional, car, métro, tram, bus, vélo. Jamais la voiture | Choisir la préférence ; choisir la marge ; activer ou couper un mode ; une phrase en haut dit à quoi servent ces choix. Ouvert depuis la recherche, l'écran ne change que cette recherche : elle garde ses options tant qu'on la modifie (trajets, retour au formulaire, trajet retour), et la suivante repart des réglages généraux. Ouvert depuis Réglages, il change les réglages généraux, gardés |
| Trajets proposés | Liste de trajets classés par heure : heures, durée ; les heures en grand et, à leur droite, dans combien de temps on part (« dans 12 min », en gras, à moins d'une heure du départ ; rien au-delà) ; dessous, d'où l'on part et la durée (« depuis Ganges Mairie · 49 min » ; l'arrêt est celui de la première étape en transport) ; modes, correspondances, état, et les étiquettes gagnées (« Le plus rapide », « Moins de correspondances », « Moins de marche ») ; l'étiquette « Correspondance courte » ou « Correspondance compromise », avec un triangle ; le trajet conseillé, celui qui répond le mieux à la préférence, est mis en avant et porte toujours l'étiquette de cette préférence, pleine (fond encre, texte clair, coche) ; le lecteur d'écran lit le départ, l'arrêt et « Trajet conseillé » avec la carte | Boutons à contour « Trajets plus tôt » et « Trajets plus tard » ; si une page ne vient pas, le message et « Réessayer » prennent la place du bouton touché ; ouvrir un trajet ; « Trajet retour » relance la recherche dans l'autre sens ; toucher le bandeau du haut (départ → arrivée, marqué d'un crayon) rouvre la recherche déjà remplie pour la modifier |
| Détail d'un trajet | Le jour du trajet sur une ligne à part, en petit gris, entre les heures et le résumé, avec les mêmes mots que la carte d'un trajet favori (« Demain · sam. 19 déc. », « Aujourd'hui · … », « Hier · … » ou le jour seul), que le trajet vienne d'une recherche ou d'un favori ; durée, correspondances et temps total à pied ; étapes une à une sur une frise (pictogramme du mode, marche en pointillé, transport en trait plein) ; commune de chaque arrêt ; distance des marches ; réseau de chaque ligne, précédé pour un train de son numéro (« Train n° 86412 · Réseau régional ») ; correspondances courtes signalées (voir la règle « Correspondance courte ») ; heure d'arrivée et attente à chaque correspondance ; voie ou quai quand le réseau l'annonce ; repère « Tu es ici » sur la frise pendant le trajet ; sous chaque étape en transport, une ligne « Départs » avec l'heure prévue et, à la demande, les deux départs suivants de la même ligne (icône d'ondes pour le temps réel, « supprimé » en toutes lettres, avertissement si la correspondance d'après serait manquée) ; heure de la dernière mise à jour ; alerte éventuelle | Déplier les arrêts intermédiaires d'une étape ; toucher « Suivants » pour demander les départs suivants d'une étape, puis toucher l'un d'eux pour chercher la suite du trajet depuis cet arrêt à cette heure ; partager le trajet en texte par le choix de partage du téléphone ; l'ajouter au calendrier (un rendez-vous par véhicule, proposés un par un) ; le mettre à jour en tirant vers le bas ou par le bouton « Mettre à jour » ; voir sur la carte ; ajouter aux favoris ou retirer par l'étoile de l'en-tête, à gauche de « Partager » et « Ajouter au calendrier » (pleine si le trajet est en favori, en contour sinon ; depuis ou vers « Ma position », le favori commence ou finit à l’arrêt, sans la position). Pour un trajet favori passé : ni mise à jour ni « Départs », une phrase le dit ; « Voir mon billet » reste (voir « Billet dans The French Tchou ») |
| Carte du trajet | Tracé par mode, arrêts de correspondance, numéro de chaque ligne écrit sur son tronçon ; en bas, un panneau avec le résumé et les étapes une à une (heure, lieu, ligne, durée) ; pendant le trajet, la position de l'utilisateur sur la carte et dans le panneau | Toucher une étape : la carte s'y déplace (la retoucher, ou toucher l'arrivée, revient au trajet entier) ; réduire ou rouvrir le panneau par sa poignée, d'un toucher ou en la faisant glisser ; un bouton rond « Voir tout le trajet » apparaît sur la carte dès qu'une étape est montrée ou que la carte a été déplacée, et y ramène ; retour au détail |
| Départs | Champ « Arrêt ou gare », arrêts autour de moi avec distance et lignes | Chercher un arrêt ; ouvrir la carte ; ouvrir un arrêt |
| Prochains départs d'un arrêt | Passages à venir (l'heure toujours à gauche, avec l'heure prévue barrée dessous en cas de retard ; à droite, « dans 22 min » en gras à moins d'une heure, puis l'état dessous ; au-delà d'une heure, l'état seul), voie ou quai quand le réseau l'annonce, filtre par ligne, perturbations | Filtrer par ligne ; ajouter l'arrêt aux favoris ou le retirer par l'étoile de l'en-tête (pleine si l'arrêt est en favori, en contour sinon) |
| Carte des arrêts proches | Position de l'utilisateur, arrêts alentour, fiche de l'arrêt sélectionné | Sélectionner un arrêt ; voir ses départs |
| Réglages | Dans l'ordre du guide de style du kit : notifications, itinéraires (une ligne « Options de trajet », avec leur résumé, qui ouvre les options générales), apparence (thème, puis couleur d'accent), langue, « L'appli » (une seule ligne « À propos »), puis en petit « Dirty Hurry version · AGPL-3.0 » | Changer chaque réglage ; ouvrir les options de trajet générales ; ouvrir « À propos » |
| À propos | Écran à part, qui défile : insigne complet, nom (« Dirty » fin et gris, « Hurry » gras en couleur d'accent, police Outfit) et signature ; version et « Quoi de neuf » ; « Ce que l'appli envoie sur Internet » (serveur de calcul Transitous, fond de carte OpenFreeMap, « Rien d'autre ») ; licence, code source (avec l'adresse `github.com/auborddulit/dirty-hurry` en petit sous le titre, puisque la touche ne fait rien sans navigateur), auteur (« © 2026 auborddulit »), bibliothèques avec leur licence (liste dépliable, annoncée « ouverte » ou « fermée » par le lecteur d'écran) ; crédits (données, carte, logo, police Outfit) | Ouvrir « Quoi de neuf » ; ouvrir le code source ; déplier les bibliothèques ; retour aux réglages |
| Quoi de neuf | Le journal des changements, version par version, dans la langue de l'app | Retour à « À propos » |

### Recherche demandée par une autre application

Lien convenu avec The French Tchou, avec une gare (`dirtyhurry://itineraire?gare=…&heure=…&sens=…`) ou deux (`dirtyhurry://itineraire?de=…&a=…&heure=…&sens=…`, tickets n° 13 et 16). Si ce format change ici, il doit changer aussi dans l'autre application.

L'ancien lien, `padpermi://itineraire…`, reste accepté le temps de la transition, avec les mêmes paramètres et le même comportement (ticket n° 84).

| Élément | Valeur |
| --- | --- |
| `gare` | Nom de la gare tel que l'autre application le connaît (« Montpellier Saint-Roch ») |
| `de`, `a` | À la place de `gare` : noms des gares de départ et d'arrivée. Il faut les deux |
| `heure` | Date et heure, fuseau Europe/Paris, au format `2026-12-20T08:02` |
| `sens` | `arriver` : la gare va dans « Arrivée », heure en « Arriver ». `partir` : la gare va dans « Départ », heure en « Partir » |

- La gare est cherchée parmi les arrêts seulement. Elle est choisie seule quand un arrêt en France porte le même nom (sans tenir compte des majuscules, des accents, des tirets, ni de « St » pour « Saint ») et que des trains s'y arrêtent. Deux arrêts de même nom à moins d'un kilomètre l'un de l'autre comptent pour la même gare. Dans tous les autres cas, la liste des arrêts trouvés s'affiche et l'utilisateur choisit.
- L'autre champ reste vide : le curseur y est placé, avec « Ma position » et les lieux enregistrés. Aucune recherche d'itinéraire ne part avant ce choix ; dès qu'il est fait, elle part toute seule.
- Avec deux gares : quand les deux sont trouvées sans doute, la recherche part toute seule et la liste des trajets s'affiche. Sinon, la liste des arrêts s'affiche pour la gare incertaine (le départ d'abord, puis l'arrivée), et la recherche part après le dernier choix.
- Un lien incomplet ou illisible ouvre l'accueil, sans message d'erreur. Un lien dont la date est à plus d'un an avant ou après aujourd'hui (à Paris) compte comme illisible (ticket n° 30).
- **Deux fois la même gare** : quand `de` et `a` portent le même nom (comparés comme pour reconnaître une gare : sans majuscules, accents, tirets, ni « St » pour « Saint »), seul le départ est rempli. L'arrivée reste à choisir, le curseur y est placé, et rien n'est cherché avant ce choix (ticket n° 30).
- **Choix de la date** : le calendrier s'ouvre sur le jour affiché. Si ce jour sort des années que le calendrier connaît, il s'ouvre sur aujourd'hui au lieu de faire planter l'app (ticket n° 30).
- **Heure déjà passée** (avant l'heure actuelle à Paris, même d'une minute) : l'écran s'ouvre rempli comme d'habitude, mais un encadré dit « Cette heure est déjà passée : il est 08:47. Rien n'a encore été cherché. » avec un bouton « Partir maintenant ». La recherche ne part jamais seule tant que l'heure est passée, même si les deux lieux sont choisis (une ou deux gares). « Partir maintenant » met « Partir » et « Maintenant », fait disparaître l'encadré, et la recherche part dès que les deux lieux sont choisis. « Chercher » reste utilisable et cherche à l'heure affichée. Si l'heure est changée à la main pour une heure à venir, l'encadré disparaît et la recherche ne part pas seule : c'est « Chercher » qui la lance (ticket n° 24).
- **Gare inconnue** : quand le serveur ne renvoie aucun arrêt pour le nom d'une gare du lien, un encadré dit « Dirty Hurry ne trouve pas la gare « … » demandée par The French Tchou. Corrigez le nom dans « Départ » (ou « Arrivée ») ou choisissez un arrêt proche : l'heure reste remplie. » Le nom reçu reste dans le champ, où le curseur est placé ; rien n'est cherché tant que la gare n'est pas choisie. Dès que le nom est modifié, les propositions habituelles reviennent et l'encadré disparaît (ticket n° 24).

### Billet dans The French Tchou

Dans le détail d'un **trajet favori** (étoile pleine), chaque étape en train porte le bouton « Voir mon billet » (ticket n° 14, maquette `docs/maquettes/voir-mon-billet/`, variante A) : un bouton à contour, à la largeur de l'étape, avec une icône de billet, sous la ligne « Départs ».

- Rien sur les cars, bus, trams et métros, ni dans une simple recherche, ni sur la carte du trajet. Mettre l'étoile fait apparaître le bouton, la retirer le fait disparaître. Il reste sur un trajet favori passé, tant que sa carte existe.
- Le bouton n'est montré que si The French Tchou (`io.github.auborddulit.tchou`) est installé **et sait ouvrir le lien** (depuis sa version 0.9.2). Avec une version plus ancienne, pas de bouton (décision du propriétaire).
- **Rester à bord** : quand un train change de numéro en route et qu'on ne descend pas, un seul bouton, sur la première des deux étapes, jusqu'à la gare où l'on descend vraiment (décision du propriétaire).

Le lien est `tchou://billet?date=…&de=…&a=…&heure=…`, convenu avec l'autre application : il ne change pas d'un seul côté. Le numéro du train n'en fait pas partie.

| Élément | Valeur |
| --- | --- |
| `date` | Jour du départ du train, à l'heure de Paris (`2026-12-20`) |
| `de`, `a` | Noms des gares de montée et de descente, tels que Dirty Hurry les affiche. C'est The French Tchou qui les rapproche de ceux du billet |
| `heure` | Heure de départ **prévue** (pas l'heure retardée), à l'heure de Paris (`08:12`) |

Le lien n'est envoyé qu'à The French Tchou, qui ouvre le billet ou, à défaut, sa liste de voyages. Dirty Hurry ne reçoit rien en retour.

### Règles d'affichage du temps réel

- Un passage **à l'heure** porte la mention « À l'heure », dans la couleur du texte (le vert a été retiré au ticket n° 55 : seul le rouge est une couleur de sens).
- Un passage **en retard** affiche la nouvelle heure en rouge, l'heure prévue barrée dessous et le retard en minutes. Dans une liste de trajets, le retard nomme la ligne concernée, par exemple « Car 608 en retard de 4 min ».
- Un passage **sans temps réel** porte la mention grise « Théorique » ou « Horaire théorique ».
- Un passage **supprimé** est barré et porte la mention rouge « Supprimé ».
- La couleur ne porte jamais seule l'information : chaque état a aussi son texte.
- Les listes de départs se rafraîchissent seules toutes les 30 secondes et affichent l'heure de dernière mise à jour.

### États à prévoir sur chaque écran

- Chargement : un bandeau « Recherche en cours… » où la grande aiguille de l'insigne simplifié tourne (un tour en deux secondes ; l'insigne ne bouge pas), suivi de silhouettes grises de la liste attendue qui battent lentement. Les données arrivent par un fondu court. Ces animations restent discrètes et se figent quand le téléphone est réglé pour supprimer les animations.
- Liste vide, avec une phrase et l'insigne complet, en gris. L'accueil sans aucun favori en dit plus : sous l'insigne, le titre « Aucun favori pour l'instant », une phrase qui dit ce que l'accueil montrera (« Tes trajets et arrêts enregistrés s'affichent ici, avec leurs prochains départs. »), une ligne avec une étoile qui dit comment enregistrer (l'étoile en haut d'un arrêt ou d'un trajet), et un bouton tonal « Trouver un arrêt » qui ouvre l'onglet Départs. Le bouton flottant « Nouvel itinéraire » reste le seul bouton plein.
- Erreur, avec un message qui en dit la cause et un bouton « Réessayer » : « Pas de connexion » quand le téléphone n'a pas de réseau, « Le serveur d'horaires ne répond pas » quand il en a mais que le serveur ne répond pas (ou répond par une erreur). Une date hors des horaires connus du serveur (par exemple dans un an) affiche « Aucun horaire connu pour cette date. », avec « Modifier cette recherche » à la place de « Réessayer », qui ne changerait rien.
- Fond de carte qui ne se charge pas : un encadré « Le fond de carte n'a pas pu se charger. » sur la carte.
- Police agrandie (réglage du téléphone, jusqu'à 200 %) et paysage : aucun texte rogné ; les cases grandissent avec le texte, et chaque message d'erreur défile pour que son bouton reste atteignable. À taille normale, l'apparence ne change pas.
- Animations supprimées dans le téléphone : la carte saute directement sur l'étape choisie, sans glisser.
- Hors connexion : les favoris restent visibles avec les derniers horaires connus et leur heure de mise à jour.
- Géolocalisation refusée : l'écran Départs garde la recherche par nom et explique comment activer la position.

## Données et temps réel

L'app n'embarque aucune donnée de transport : elle interroge un serveur de calcul MOTIS, d'abord celui de Transitous, puis un serveur propre au moment de la publication.

| Phase | Serveur | Coût | Condition |
| --- | --- | --- | --- |
| Usage personnel | [Transitous](https://transitous.org), service communautaire | Gratuit | S'identifier dans chaque requête et respecter sa politique d'usage |
| Publication | Serveur MOTIS dédié, chargé avec les réseaux d'Occitanie | Quelques euros par mois, à chiffrer | Ajouter chaque réseau urbain un par un |

L'adresse du serveur est un simple paramètre : passer de l'un à l'autre ne demande aucun changement dans les écrans.

### Sources

| Réseau | Horaires | Temps réel | Licence |
| --- | --- | --- | --- |
| liO (cars régionaux) | [Jeu de données liO](https://transport.data.gouv.fr/datasets/reseau-lio-occitanie) | Retards ; positions des véhicules publiées mais non exploitées en version 1 | ODbL |
| SNCF (TER, Intercités, TGV) | [Horaires SNCF](https://transport.data.gouv.fr/datasets/horaires-sncf) | Retards et perturbations | ODbL |
| TaM Montpellier et autres réseaux urbains | Jeux de données de chaque réseau | Selon le réseau | Selon le réseau |

La présence de ces trois sources dans Transitous a été vérifiée dans sa configuration le 13 décembre 2026. Les trajets Montpellier Sud de France → Le Vigan et Villefranche – Vernet-les-Bains → Ganges Mairie y ont été testés à la main et donnent des résultats corrects.

### Limites connues

- Les cars liO du secteur Aveyron n'ont pas de temps réel avant 2027.
- Le temps réel SNCF ne couvre que les trains de l'heure à venir, et la SNCF ne garantit son périmètre que pour TGV et Intercités. Des retards TER peuvent manquer.
- Un itinéraire entre deux communes passe souvent par un réseau urbain : tout réseau absent du serveur rend ces trajets incomplets.
- La politique d'usage de Transitous reste à lire en détail avant toute publication.

### Appels au serveur

| Besoin | Appel MOTIS |
| --- | --- |
| Chercher un arrêt ou une adresse | `/api/v1/geocode` |
| Arrêts autour d'une position | `/api/v6/map/stops`, puis `/api/v6/stop` pour les lignes des six arrêts les plus proches |
| Retrouver la gare demandée par une autre application | `/api/v1/geocode`, arrêts seulement, un appel par gare du lien reçu |
| Commune d'un arrêt, dans le détail d'un trajet | `/api/v1/reverse-geocode`, un appel par arrêt du trajet, gardé en mémoire |
| Prochains départs d'un arrêt | `/api/v6/stoptimes` |
| Départs suivants d'une étape, dans le détail d'un trajet | `/api/v6/plan` d'arrêt à arrêt, sans correspondance (`maxTransfers=0`) ; un appel par étape, seulement quand l'utilisateur touche « Suivants », gardé en mémoire tant que le trajet reste affiché |
| Calcul d'itinéraire | `/api/v6/plan`, avec trois minutes au moins par correspondance (`minTransferTime`) et jusqu'à quatre autres passages par étape (`numLegAlternatives`, sauf avec « Passer par ») ; l'étape « Passer par » y est envoyée dans `via` (identifiant d'arrêt uniquement) |
| Mise à jour d'un trajet favori | `/api/v6/plan`, la même recherche deux minutes avant l'heure prévue du trajet, qui est retrouvé par ses véhicules, y compris parmi les autres passages de chaque étape ; seulement tant qu'il n'est pas arrivé |
| Détail et tracé d'un trajet | `/api/v6/trip` (prévu dans le code, pas encore utilisé à l'écran : le tracé vient déjà avec l'itinéraire) |

Les numéros de version ont été revérifiés dans la spécification MOTIS au début du développement, le 13 décembre 2026 : le serveur de Transitous sert la version 6 de ces appels.

## Identité et interface

L'interface suit Material 3 avec le kit graphisme commun aux apps d'auborddulit (`kit-graphisme-app`, sous-module Git fixé au commit `9778b64`). Son `GUIDE-DE-STYLE.md` fait foi pour le look commun ; les couleurs viennent toutes de son thème (`KitTheme`), et aucun écran ne contient de code couleur.

La couleur d'accent est choisie par l'utilisateur : « Système » (la couleur du fond d'écran du téléphone, Material You ; Torrent sur Android 8 à 11, qui n'en donnent pas), puis six accents.

| Accent | Thème clair | Thème sombre |
| --- | --- | --- |
| Grenat | `#9C144A` | `#F58CA6` |
| Abricot | `#B25200` | `#FFA571` |
| Genêt (par défaut) | `#806704` | `#F8D14F` |
| Sapin | `#09633D` | `#75D5A0` |
| Torrent | `#027493` | `#77D2F5` |
| Gentiane | `#4A38C8` | `#9BA1FB` |

**Accent par défaut : Genêt**, et non « Système » comme le veut le guide du kit : c'est le jaune de l'identité de Dirty Hurry et de son icône (décision du propriétaire, 18 décembre 2026, alors sous le nom d'Ocre ; Genêt l'a remplacé dans la palette « Conflent » du kit, le 31 décembre 2026).

Anciens accents (avant le ticket n° 55) : Ocre devient Genêt et Prune devient Grenat ; Sauge, Terracotta, Ardoise et Argile deviennent « Système ». Le thème et l'accent déjà choisis sont convertis au premier lancement, sans rien perdre des autres réglages ni des favoris. Les accents de l'ancienne palette du kit aussi : Sarcelle → Torrent, Bleu → Gentiane, Prune → Grenat, Cuivre → Abricot, Ocre → Genêt, Vert → Sapin.

### Règles de couleur

- **Accent « façon Tchou »** : foncé en thème clair, clair en thème sombre. Il sert de texte, de bouton et de trait. Le texte posé dessus est blanc en clair, presque noir en sombre. Contraste d'au moins 4,5:1 avec le fond, les cartes et le texte posé dessus (vérifié par l'essai `ContrasteTest`).
- **Fond** : blanc `#FFFFFF` en thème clair, noir pur `#000000` en thème sombre.
- **Cartes et barre d'onglets** : `#F3F3F3` en clair, `#161616` en sombre, sans contour ni ombre.
- **Accent plein** : réservé à l'action principale de l'écran (bouton « Chercher », bouton flottant) et aux éléments actifs (interrupteurs, choix des réglages).
- **Fond doux de l'accent** (`accentDoux` du kit) : éléments sélectionnés, onglet actif, encadrés d'alerte, trajet conseillé. Le texte y garde la couleur du texte de l'écran, plus contrastée que le texte assorti du kit.
- **États** : seul le rouge d'erreur du kit (`#B3261E` en clair, `#F2B8B5` en sombre) a un sens, pour le retard, la suppression et l'alerte. « À l'heure » s'écrit dans la couleur du texte, « Théorique » en gris (texte secondaire). L'état est toujours écrit en toutes lettres.
- **Bandeau « Recherche en cours… »** : fond d'accent doux, coins de 16 dp ; l'insigne et le texte y prennent la couleur du texte (décision du propriétaire, 24 décembre 2026, ticket n° 85 ; avant, bandeau foncé).
- **Thème** : Système, Clair ou Sombre, dans cet ordre, dans les réglages.

### Réglages « Apparence »

Une carte « Apparence » en tête des réglages, par le composant commun du kit (`SectionApparence`) : le thème (Système · Clair · Sombre), puis la couleur d'accent (« Système » puis les six accents). Un choix s'applique tout de suite. Les réglages suivent l'ordre du guide : notifications, apparence, langue, « L'appli » (ligne « À propos » qui ouvre l'écran à part), pied de page « Dirty Hurry version · AGPL-3.0 ».

### Composants

- Barre de navigation Material 3 à trois onglets, avec pastille sur l'onglet actif.
- En-tête des écrans ouverts depuis un onglet (trajets proposés, détail, arrêt, options de trajet, réglages, Quoi de neuf, les deux cartes) : la flèche de retour, le titre et les boutons à icône sur une même ligne, le sous-titre sous le titre. Dans le détail d'un trajet, le sous-titre passe sous toute la ligne, aligné sur le titre. Un titre long passe à la ligne, jamais coupé, y compris à grande police ; il reste annoncé comme titre au lecteur d'écran. Sur la liste des trajets, le titre « Départ → Arrivée » est plus petit (16 sp) et reste touchable, avec son crayon, pour modifier la recherche.
- Un seul bouton plein par écran ; les actions secondaires sont en ton clair, en contour ou, pour une action rare, en texte souligné d'accent.
- Champs de saisie à contour, boutons segmentés, filtres avec coche, listes à séparateurs fins, interrupteur pour les notifications.
- Numéro de ligne dans une pastille foncée à coins de 6 ; modes sans numéro (navette, tram) dans une pastille à contour.
- Zones tactiles d'au moins 48 sur 48, même quand l'élément visible est plus petit, comme un lien souligné.
- Étiquettes (« Le plus rapide », « Voie 2 ») à coins arrondis de rayon fixe : à grande police, sur deux lignes, le texte garde sa marge.
- Police du téléphone pour les textes, aux tailles Material 3 d'origine (pas encore celles du kit) ; Outfit (venue avec le kit) sert au nom « Dirty Hurry » de l'en-tête d'accueil et de « À propos » : « Dirty » fin et gris, « Hurry » gras et en couleur d'accent. En-tête d'accueil : insigne simplifié à l'encre, nom (annoncé « Dirty Hurry », comme titre), roue des réglages dans un rond gris de 48 dp.

### Ton

Les textes français tutoient l'utilisateur, partout (règle commune du kit graphisme, § 9) : « Où vas-tu ? », « Vérifie ton réseau ». Quand une phrase aurait obligé à choisir un accord (« prévenu »), elle est tournée autrement (« Dirty Hurry te préviendra… »). Les textes communs du kit tutoient déjà.

L'humour est discret : une phrase par écran au plus, jamais dans un message d'erreur ni une alerte. Phrases validées : « Voiture : option indisponible. C'est voulu. », « Aucune voiture n'a été utilisée pour cette recherche. », « Rien à régler côté moteur. »

### Icône

Insigne complet au trait encre sur fond jaune `#FFC21A` pour l'icône de l'app (guide du kit, § 2), avec un calque monochrome pour les icônes à thème d'Android. L'icône ne change pas avec l'accent choisi dans l'app.

L'insigne a deux dessins (maquettes dans `docs/maquettes/dirty-hurry/`, règles dans `docs/identite/`) : **complet** (plaque, horloge à quatre repères, deux aiguilles, étoile) pour l'icône, « À propos » et les listes vides ; **simplifié** (plaque, horloge et aiguilles) pour l'en-tête d'accueil, l'icône de notification et le bandeau d'attente.

## Choix techniques

L'app est écrite en Kotlin avec Jetpack Compose et Material 3, pour Android 8 et versions suivantes. Elle ne dépend d'aucun service Google, ce qui la garde installable partout et compatible avec l'AGPL.

| Sujet | Choix | Raison |
| --- | --- | --- |
| Langage et interface | Kotlin, Jetpack Compose, Material 3 | Standard actuel d'Android, composants Material You fournis |
| Version minimale | Android 8.0 (API 26) | Couvre la quasi-totalité des téléphones en service |
| Réseau | Client HTTP et lecture JSON en bibliothèques libres | Aucune clé ni compte à gérer |
| Carte | MapLibre avec un fond OpenStreetMap | Libre, sans service Google ; fond de carte fourni par OpenFreeMap (voir « Décisions prises au développement ») |
| Position | Service de localisation d'Android, sans Google Play Services | Fonctionne sur tout téléphone |
| Stockage local | Favoris, recherches récentes et réglages sur le téléphone | Pas de compte, pas de synchronisation |
| Notifications | Vérification périodique en arrière-plan par l'app elle-même | Pas de serveur de notifications à héberger |
| Traductions | Tous les textes dans des fichiers de ressources, français et anglais | Ajout d'une langue sans toucher au code |
| Fabrication | GitHub Actions produit l'APK à chaque version | Aucun outil à installer sur un ordinateur |

### Notifications : fonctionnement et limite

L'app vérifie elle-même l'état des favoris, sans serveur d'envoi. Android n'autorise ces vérifications qu'environ toutes les 15 minutes, et peut les retarder pour économiser la batterie.

- La vérification ne tourne que si les notifications sont activées dans les réglages **et** si Android les laisse passer. Sans l'autorisation de notification du téléphone (ou avec la catégorie « Retards et suppressions » coupée), aucune demande n'est faite au serveur pour les alertes et rien n'est noté comme envoyé.
- Pour un arrêt favori, seules les lignes et directions cochées donnent lieu à une alerte. Un passage est surveillé à partir d'une heure avant son heure prévue et tant qu'il n'est pas réellement passé : un retard qui apparaît ou grandit après l'heure prévue est signalé.
- Une suppression est signalée jusqu'à 30 minutes après l'heure prévue (ou jusqu'au dernier retard annoncé, s'il est plus tard).
- Pour un trajet favori, elle ne porte que sur ce trajet, le jour prévu, d'une heure avant son départ jusqu'à son arrivée réelle. Il n'y a plus d'« heure habituelle » : un trajet favori ne se répète pas. Un trajet qui part juste après minuit est donc surveillé dès la veille au soir.
- Quand le serveur ne propose plus un trajet favori (véhicule supprimé, correspondance devenue impossible), l'app demande où en est chacun de ses véhicules, et signale la suppression ou le retard.
- Un favori auquel le serveur ne répond pas n'empêche pas les alertes des autres ; il est redemandé à la vérification suivante.
- Une alerte part pour un retard d'au moins 5 minutes pleines ou une suppression, une seule fois par changement. Elle repart si le retard s'aggrave d'au moins 5 minutes.
- Une alerte peut donc arriver avec plusieurs minutes de décalage : l'app le dit dans les réglages.

### Organisation du code

- Un module d'accès au serveur, seul endroit qui connaît l'adresse et le format MOTIS.
- Un module de données locales pour favoris, récents et réglages.
- Un dossier par écran, plus un dossier de composants partagés (pastille de ligne, ligne de départ, carte de trajet, encadré d'alerte).
- Un thème unique, celui du kit graphisme (`KitTheme`), qui calcule les couleurs à partir de l'accent et du thème choisis.
- Des tests automatiques sur la lecture des réponses du serveur et sur le calcul des retards, avec des réponses d'exemple enregistrées.

Chaque fichier de code commence par cet en-tête :

```
Dirty Hurry — itinéraires sans voiture
Copyright (C) 2026 auborddulit
SPDX-License-Identifier: AGPL-3.0-or-later
```

## Licence, mentions et vie privée

Le code est publié sous AGPL-3.0 ou ultérieure, le logo sous Creative Commons BY-SA 4.0, au nom de auborddulit.

- Le dépôt contient un fichier `LICENSE` avec le texte officiel de l'AGPL-3.0.
- Toute bibliothèque ajoutée doit avoir une licence compatible avec l'AGPL-3.0 ; la liste figure dans l'écran « À propos », avec la licence de chacune.
- L'écran « À propos » affiche la version (et « Quoi de neuf »), ce que l'app envoie sur Internet (en trois blocs, d'après le tableau ci-dessous), la licence, l'auteur, un lien vers le code source, les bibliothèques et les crédits (données avec leur licence, fond de carte, logo, police Outfit).
- Les marques liO, SNCF et celles des réseaux urbains n'apparaissent ni dans le nom, ni dans l'icône, ni dans les visuels de présentation. Elles ne servent qu'à désigner les réseaux dans les résultats.
- Le nom Dirty Hurry n'a fait l'objet d'aucune recherche de marque professionnelle ; une vérification sur la base de l'INPI reste à faire avant publication.

### Vie privée

| Donnée | Où elle va | Pourquoi |
| --- | --- | --- |
| Favoris, recherches récentes, réglages | Restent sur le téléphone. Un trajet favori y est gardé en entier (étapes, lignes, heures, arrêts, tracé, recherche d'origine), sans jamais la position du téléphone | Fonctionnement de l'app, affichage hors connexion |
| Trajet favori à venir | Redemandé au serveur de calcul (départ, arrivée, heure, comme une recherche), environ toutes les 2 minutes quand l'accueil est à l'écran, et par la vérification des alertes (qui demande aussi l'état de chacun de ses véhicules quand le serveur ne propose plus le trajet) ; depuis « Ma position », la demande part du premier arrêt du trajet. L'accueil ne demande plus rien une fois le trajet arrivé ; la vérification des alertes s'arrête une heure après l'arrivée connue, pour les retards qui grandissent | Retards et suppressions du moment |
| Départ, arrivée et heure d'une recherche | Envoyés au serveur de calcul | Calculer l'itinéraire |
| Texte tapé dans un champ de recherche (lieu ou arrêt), arrêt dont on consulte les départs | Envoyés au serveur de calcul | Proposer des lieux, afficher les prochains passages |
| Adresse réseau (IP) du téléphone | Vue par le serveur de calcul et par OpenFreeMap, comme pour tout site Internet ; l'app ne l'enregistre pas | Fonctionnement d'Internet |
| Zone affichée sur une carte | Envoyée à OpenFreeMap, fournisseur du fond de carte (second serveur, distinct du serveur de calcul) : il voit le quartier affiché, pas les coordonnées exactes ; sur « Autour de moi » la carte est centrée sur la position | Afficher la carte |
| Position du téléphone | Envoyée au serveur de calcul dans deux cas seulement : à l'ouverture de « Autour de moi », et quand « Ma position » est choisie comme départ ou arrivée d'une recherche (y compris en touchant un lieu enregistré à l'accueil, ou « Chercher à nouveau » d'un trajet favori parti de « Ma position », ce que l'écran annonce). Pour un trajet depuis « Ma position », elle est aussi renvoyée au même serveur pour connaître la commune du départ, à l'ouverture du détail et à chaque « Mettre à jour » | Trouver les arrêts proches ; calculer un trajet depuis ou vers l'endroit où l'on est |
| Position pendant un trajet | Reste sur le téléphone ; lue toutes les vingt secondes, seulement quand le détail ou la carte d'un trajet en cours est à l'écran et que l'autorisation est déjà donnée | Afficher « Tu es ici » sur la frise et sur la carte |
| Gare et heure reçues d'une autre application (The French Tchou) | Le nom de la gare (ou des deux gares) est envoyé au serveur de calcul pour retrouver l'arrêt ; la recherche part ensuite comme n'importe quelle autre. Rien d'autre du billet n'arrive dans Dirty Hurry, et Dirty Hurry ne renvoie rien | Remplir la recherche à la place de l'utilisateur |
| Date, gares de montée et de descente, heure de départ prévue d'un train d'un trajet favori | Remises à The French Tchou, sur le téléphone, seulement quand on touche « Voir mon billet ». Aucun envoi sur Internet par Dirty Hurry, qui ne lit aucun billet et ne reçoit rien en retour | Ouvrir le bon billet |
| Lieux enregistrés | Restent sur le téléphone | Retrouver ses adresses par leur nom |
| Trajet partagé ou mis au calendrier | Remis à l'application choisie par l'utilisateur (messagerie, agenda) ; l'app n'a pas accès à l'agenda | Partager ou noter un trajet |
| Dernière position connue du téléphone | Reste sur le téléphone ; lue seulement si l'autorisation de position a déjà été donnée | Classer les suggestions de recherche par proximité |
| Identité, contacts, publicité, mesure d'audience | Rien n'est collecté | Sans objet |

L'autorisation de localisation n'est demandée qu'au premier usage de « Autour de moi » ou de « Ma position », avec une phrase qui explique l'envoi de la position au serveur. Une recherche depuis « Ma position » n'est pas gardée dans les recherches récentes ; un de ses trajets peut être mis en favori, mais il commence (ou finit) à son arrêt et la position n'est pas enregistrée. L'app reste utilisable si elle est refusée.

## Diffusion et langues

La version 1 est distribuée en fichier APK sur la page « Releases » du dépôt GitHub `auborddulit/dirty-hurry`.

- Chaque version publiée porte un numéro (0.1, 0.2…) et une courte liste des changements, en français et en anglais.
- L'APK est signé avec une clé unique et stable, conservée hors du dépôt dans les secrets GitHub. Sans cela, une mise à jour refuse de s'installer par-dessus la précédente.
- La perte de cette clé oblige tous les utilisateurs à désinstaller puis réinstaller l'app : une copie de sauvegarde est à garder en lieu sûr.
- F-Droid et Google Play ne sont pas prévus en version 1. Rien dans les choix techniques ne les empêche ensuite.

### Langues

- L'app suit la langue du téléphone : français si le téléphone est en français, anglais dans tous les autres cas.
- Un réglage permet de forcer l'une ou l'autre.
- Les noms d'arrêts, de lignes et les messages de perturbation viennent des réseaux et restent dans leur langue d'origine.
- Les phrases d'humour sont adaptées en anglais, pas traduites mot à mot.
- En anglais, un seul mot par idée : « trip » (jamais « route »), « location » (jamais « position »), « routing server » (jamais « route server »).

## Critères d'acceptation

La version 1 est terminée quand chaque point ci-dessous est vérifié sur un vrai téléphone.

- [ ] L'APK fabriqué par GitHub s'installe, et une version suivante s'installe par-dessus sans désinstaller.
- [ ] Montpellier Sud de France → Le Vigan renvoie au moins un trajet réaliste combinant réseau urbain et car liO.
- [ ] Villefranche – Vernet-les-Bains → Ganges Mairie renvoie au moins un trajet réaliste combinant train et car liO.
- [ ] Une recherche avec « Arriver » et une date future donne des trajets qui arrivent avant l'heure demandée.
- [ ] L'arrêt Ganges Mairie affiche ses prochains départs, et le filtre par ligne ne garde que la ligne choisie.
- [ ] Un retard réel s'affiche avec la nouvelle heure en rouge, l'heure prévue barrée et le nombre de minutes.
- [ ] Un passage sans temps réel porte la mention « Théorique ».
- [ ] Un trajet et un arrêt ajoutés aux favoris réapparaissent à l'accueil après fermeture de l'app.
- [ ] « Autour de moi » liste les arrêts proches après autorisation, et reste utilisable par recherche si elle est refusée.
- [ ] La carte d'un trajet montre le tracé de chaque étape et ses correspondances.
- [ ] Une notification arrive pour un favori en retard d'au moins 5 minutes, notifications activées.
- [ ] « Système », les six accents et les trois thèmes s'appliquent à tous les écrans, et le choix survit à un redémarrage.
- [ ] Tous les textes existent en français et en anglais.
- [ ] Sans connexion, l'app affiche un message clair et les derniers horaires connus des favoris.
- [ ] L'écran « À propos » affiche licence, auteur, lien vers le code et sources des données.
- [ ] Le lecteur d'écran TalkBack annonce chaque bouton et chaque état de passage.

### Questions ouvertes

- Faut-il un tutoriel au premier lancement, ou l'accueil vide suffit-il à guider ?
- À partir de combien d'utilisateurs faut-il basculer de Transitous vers un serveur dédié ?

## Décisions prises au développement (version 0.1)

Ces points n'étaient pas tranchés dans ce document. Le choix le plus simple a été retenu à chaque fois ; chacun peut être revu.

| Sujet | Décision | Raison |
| --- | --- | --- |
| Fond de carte | OpenFreeMap, styles « positron » (clair) et « dark » (sombre) | Gratuit, sans clé ni compte, sans pistage, usage libre y compris pour une app ; données OpenStreetMap. Mention « © OpenStreetMap, OpenFreeMap » affichée sur les cartes et dans « À propos » |
| Identifiant de l'app | `io.github.auborddulit.dirtyhurry` | Compte GitHub du propriétaire, puis nom de l'app. C'était `io.github.auborddulit.padpermi` avant le renommage (ticket n° 84) : pour Android, c'est une autre app, et les favoris et réglages ne sont pas repris (décision du propriétaire, 24 décembre 2026). Il ne doit plus changer |
| Heures affichées | Toujours à l'heure de Paris | L'app ne couvre que l'Occitanie ; évite les erreurs si le téléphone est réglé sur un autre fuseau |
| Passage en avance | Affiché « À l'heure » | Le cahier des charges ne prévoit pas d'état « en avance » |
| Retard de moins d'une minute | Affiché « À l'heure » ; le retard se compte en minutes pleines (4 min 59 s = 4 min) | Évite un « +0 min » ; l'alerte part à 5 minutes pleines |
| État d'un trajet | Supprimé si une étape l'est ; sinon en retard si une étape l'est (la ligne la plus en retard est nommée) ; sinon théorique si aucune étape n'a de temps réel ; sinon à l'heure | Une seule mention lisible par trajet |
| Car ou bus | Les lignes du réseau liO sont des « cars », les autres bus sont des « bus » | Les données ne font pas la différence ; le réseau d'origine la donne |
| Filtre des modes | Les modes décochés sont retirés de la demande, puis les trajets reçus sont refiltrés par l'app | Le serveur ne sait pas séparer car et bus |
| Trajet mis en avant | Celui qui répond le mieux à la préférence choisie dans les options (le plus rapide par défaut) ; à égalité, le premier de la liste. Il porte toujours l'étiquette de cette préférence, pleine, même à égalité ou seul dans la liste. Les autres étiquettes ne sont données que lorsqu'elles distinguent un trajet, et restent à contour. La liste reste classée par heure et la préférence ne change pas la demande au serveur | Décision du propriétaire : étiqueter plutôt que retrier |
| Heure de la recherche | « Maintenant » par défaut | Usage le plus courant |
| Choix des lignes d'un arrêt favori | Depuis le menu « ⋮ » du favori, une case par ligne et par direction ; tout est coché au départ. Les lignes décochées disparaissent de l'accueil et des notifications, pas de l'écran de l'arrêt | Un arrêt sert souvent pour une seule direction. L'app retient les lignes décochées : une ligne inconnue au moment du choix reste affichée. La liste proposée vient des 200 prochains passages ; à l'accueil, l'app cherche les lignes cochées parmi les 40 prochains passages de l'arrêt (dans une très grande gare, une ligne rare peut donc n'apparaître qu'à l'approche de son départ) |
| Options de trajet | Écran à part (dixième écran), ouvert depuis la recherche, à la demande du propriétaire | Sept transports et le vélo ne tiennent plus en cases sur l'écran de recherche. Funiculaires, téléphériques, bateaux et navettes suivent le réglage « Bus ». Vitesse de marche et mobilité réduite ne sont pas proposées |
| Adresse sans arrêt proche | Si le départ ou l'arrivée est une adresse et qu'aucun trajet ne ressort, l'app relance la recherche en acceptant jusqu'à une heure de marche à chaque bout (et un trajet entièrement à pied d'une heure au plus), et le dit au-dessus des résultats | Le serveur limite d'habitude la marche à un quart d'heure, ce qui ne donne rien en zone rurale |
| Versions | Chaque fusion dans la branche principale qui touche l'app (`app/`, `gradle/`, `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties` ou `CHANGELOG.md`) publie seule une version à trois chiffres (0.1.1, 0.1.2…) avec son APK ; une fusion qui ne change que des documents ne publie rien (les essais et la fabrication tournent quand même) ; les numéros 0.2, 0.3 restent décidés par le propriétaire | Avoir un APK à installer après chaque changement de l'app, sans versions identiques à la précédente |
| Bas de la carte du trajet | Panneau des étapes à la place de la légende des traits | La légende n'apprenait rien ; le panneau met la carte et les étapes sur le même écran |
| Étoile de favori d'un arrêt | Dans l'en-tête de l'écran de l'arrêt ; pleine si l'arrêt est en favori, en contour sinon (plus de rond pâle derrière, plus de ligne « Dans mes favoris ») | Toujours visible, même liste longue ; le dessin dit l'état, pas seulement la couleur |
| Étoile de favori d'un trajet | Dans l'en-tête du détail, à gauche de « Partager » et « Ajouter au calendrier » ; plus de bouton « Ajouter aux favoris » sous la frise | Comme pour un arrêt : toujours visible sans faire défiler toute la frise |
| Rafraîchissement de l'accueil | Arrêts toutes les 30 secondes, trajets environ toutes les 2 minutes | Un calcul d'itinéraire coûte plus cher au serveur communautaire qu'une liste de départs |
| Lignes des arrêts proches | Affichées pour les six arrêts les plus proches seulement | Limite le nombre d'appels au serveur |
| Fichier APK | Pour téléphones ARM (la quasi-totalité), code non compressé | Fichier plus petit ; les messages d'erreur restent lisibles |
| Police | Police du téléphone (Roboto) | Aucune police à embarquer ni licence à suivre |
| APK sans clé stable | Tant que les secrets de signature n'existent pas, l'APK est signé par une clé de test qui change à chaque fabrication, et son nom finit par « -test » | L'app reste installable pour essai ; il faudra désinstaller avant chaque nouvelle version de test |
| APK d'une demande de fusion | Toujours signé par la clé de test (nom finissant par « -test ») ; seules la branche principale et les versions publiées reçoivent la clé stable | Le code d'une branche pas encore relue n'approche jamais la clé stable. Conséquence : pour essayer un tel APK, il faut désinstaller l'app, ou attendre la fusion |
| Commune d'un arrêt | Écrite en gris après le nom de l'arrêt, sauf si le nom la contient déjà (« LE VIGAN - Gaujac ») ; rien ne s'affiche si le serveur ne répond pas | Le calcul d'itinéraire ne donne pas la commune : il faut la demander à part, arrêt par arrêt |
| Arrêts intermédiaires | Le nombre affiché compte les arrêts traversés, sans la montée ni la descente ; la liste est repliée par défaut | Garde le détail court |
| Réseau d'une ligne | Écrit en toutes lettres tel que le serveur le donne (« TaM », « Herault Transport »), sans logo ni couleur de réseau | Respecte la règle sur les marques des réseaux |
| Suggestions de recherche | Seuls les lieux de France sont proposés. Ils sont classés du plus proche au plus lointain de la dernière position connue du téléphone, quand l'autorisation de position a déjà été donnée ; sinon l'ordre du serveur est gardé. Vaut pour Départ, Arrivée et « Arrêt ou gare » | Évite les homonymes à l'étranger et met en tête ce qui est près de soi. Conséquence : une gare étrangère (Barcelone, Portbou) ne peut plus être choisie |
| « Passer par » | Une seule étape, et seulement un arrêt ou une gare | Le serveur n'accepte pas d'adresse comme étape |
| Lieux enregistrés | Nom libre, choisi par l'utilisateur ; enregistrés depuis l'étoile d'une suggestion, gérés à l'accueil (renommer, supprimer) | Décision du propriétaire : « Domicile » et « Travail » seuls sont trop restrictifs |
| Calendrier | Un rendez-vous par véhicule, ajouté un par un : l'app ouvre l'écran « nouveau rendez-vous » de l'agenda du téléphone, déjà rempli (heures, titre, lieu, résumé du voyage à la manière de The French Tchou), et l'utilisateur l'enregistre. Trajet à un seul véhicule : l'agenda s'ouvre directement. Sans agenda qui sache le faire, le rendez-vous part en fichier calendrier (.ics) | Aucune autorisation d'accès à l'agenda ; décision du propriétaire pour « un par véhicule ». Le fichier unique à plusieurs rendez-vous a été abandonné : essayé sur téléphone, l'agenda n'en gardait que le premier |
| « Pas de connexion » ou « serveur injoignable » | Déduit de l'échec de l'appel : si le nom du serveur ne se résout pas ou qu'aucune route ne sort du téléphone, c'est « Pas de connexion » ; tout autre échec (refus, délai dépassé, erreur du serveur) est « Le serveur d'horaires ne répond pas ». Un réseau très faible peut donc être annoncé comme un serveur injoignable | Lire l'état du réseau du téléphone demanderait une autorisation de plus |
| Date hors des horaires | Reconnue au message d'erreur du serveur (erreur 400 « outside of loaded timetable window ») | Le serveur ne charge qu'environ un an d'horaires ; vérifié le 17 décembre 2026 |
| Voie ou quai | « Voie » pour train, métro et tram, « Quai » pour car et bus ; affiché seulement quand le réseau l'annonce (en gare, peu avant le départ) | L'information manque le plus souvent : ne rien afficher plutôt qu'une case vide |
| Trajets proposés sans recherche en mémoire | Si Android a fermé l'app en arrière-plan et la rouvre sur la liste des trajets, l'app revient au formulaire de recherche | La recherche n'est pas gardée quand l'app est fermée ; mieux vaut la relancer qu'attendre une réponse qui ne viendra pas |
| Mise à jour d'un trajet ouvert | Seul le trajet ouvert est remplacé dans la liste ; il est reconnu par ses véhicules, leurs heures prévues, et la façon de faire chaque bout sans véhicule (à pied ou à vélo) | Un trajet tout à pied et un trajet tout à vélo, ou le même car rejoint à pied ou à vélo, ne doivent pas être confondus |
| Pages « plus tôt / plus tard » | Une page qui arrive après une nouvelle recherche est ignorée | La liste affichée doit toujours répondre à la dernière recherche |
| Position sur le trajet | Affichée seulement entre une demi-heure avant le départ et dix minutes après l'arrivée, et à moins de 400 m du tracé ; sinon rien | Éviter un repère faux quand on n'est pas sur le trajet |
| Départs suivants d'une étape | Demandés seulement au toucher, étape par étape ; obtenus par une recherche directe entre l'arrêt de montée et l'arrêt de descente plutôt que par le tableau des départs | Ménager le serveur communautaire (décision du propriétaire) ; sur une même ligne et dans un même sens, certains véhicules s'arrêtent avant l'arrêt de descente (vu sur le car 608), et la recherche directe donne l'heure d'arrivée, donc l'état de la correspondance d'après, sans autre appel |
| Correspondance courte | Moins de 10 minutes entre l'arrivée d'un véhicule et le départ du suivant (9 min : oui ; 10 min : non), sur les heures réelles quand elles existent, sinon les heures prévues ; « compromise » quand le suivant part avant l'arrivée. Dans le détail : un bandeau par correspondance et une pastille sur l'étape ; sur la carte d'un trajet proposé : une seule étiquette. Toujours le triangle et le texte. Rien pour un véhicule supprimé, quand on reste à bord, pour un trajet favori passé, ni sur les cartes de l'accueil | Prévenir avant de partir |
| Options générales et options d'une recherche | Les mêmes options (préférence, marge, modes) existent en réglage général, et dans chaque recherche pour elle seule. Une nouvelle recherche commence quand on ouvre l'onglet « Itinéraire » depuis un autre onglet, par « Nouvel itinéraire », un lieu enregistré, un lien reçu ou au redémarrage de l'app. « Chercher à nouveau » d'un trajet favori garde les modes de ce trajet | Décision du propriétaire (2 janvier 2027) : un choix fait pour un trajet ne doit pas rester pour les suivants |
| Marge aux correspondances | Réglage à trois niveaux (serrée / normale / tranquille, normale par défaut), en minutes selon le véhicule à prendre : train depuis un autre train 5 / 8 / 12, train depuis un tram, un bus, un métro ou un car 5 / 10 / 15, car 3 / 5 / 10, tram, bus ou métro 3 / 3 / 5. Quand la marge manque, l'app prend un passage plus tôt pour une étape d'avant : jamais le dernier véhicule (on n'arrive pas plus tard), jamais un départ avant l'heure demandée ni avant maintenant, ni avancé de plus de vingt minutes. Sans passage qui convienne, le trajet reste proposé avec « Correspondance courte ». Rien n'est remplacé avec « Passer par » | Décision du propriétaire (2 janvier 2027) : le serveur compte 2 minutes entre le tram et le train à Montpellier Saint-Roch ; un minimum commun à toutes les correspondances ferait disparaître des cars peu fréquents |
| Numéro du train | Affiché pour les trains seulement, quand le serveur donne un numéro fait de chiffres ; les cars et réseaux urbains y mettent des codes internes | Pouvoir vérifier un train ailleurs (guichet, autre appli) |
| Mise à jour d'un trajet ouvert | La recherche est refaite et le même trajet y est retrouvé par ses véhicules ; s'il n'est plus proposé, l'app le dit et garde l'affichage | Le serveur n'a pas d'appel pour rafraîchir un trajet entier |
| Départs en minutes | L'heure reste toujours à gauche ; à moins d'une heure du départ, « dans 22 min » s'écrit à droite, en gras, au-dessus de l'état, et « maintenant » à moins d'une minute ; au-delà, l'état seul (ticket n° 68, qui remplace les choix des tickets n° 39 et 46). Vaut pour l'accueil, l'écran d'un arrêt, les trajets proposés et la carte d'un trajet favori, le jour même ; calculé sur le téléphone depuis le dernier état connu | Décision du propriétaire |
| Trajets favoris | Un trajet favori est un trajet précis à une date précise, enregistré en entier avec sa recherche d'origine ; il ne se répète pas. Sa clé est sa date et ses véhicules (avec leurs heures prévues) : plusieurs favoris entre les mêmes lieux sont possibles. Tant qu'il n'est pas arrivé, il est retrouvé sur le serveur par ses véhicules ; si le serveur ne le propose plus, la carte garde les heures enregistrées et dit « Ce trajet n'est plus proposé ». Arrivé, il devient « Trajet passé », n'est plus demandé au serveur, et disparaît seul deux jours après son arrivée. Les trajets favoris d'avant ce changement (une recherche et une heure habituelle) sont supprimés à la mise à jour | Décision du propriétaire (ticket n° 46) : l'ancien favori montrait le prochain départ entre deux lieux, qui pouvait être un tout autre trajet que celui choisi |
| Colonne des heures d'une liste de départs | Même largeur pour toutes les lignes d'une liste (écran d'un arrêt, carte d'un arrêt favori à l'accueil) : la place de « 00:00 » ; elle grandit avec la police, et les heures sont alignées avec ou sans compte à rebours. Quand la place manque (police agrandie), la destination passe sous l'heure et le numéro, puis « dans X min » et l'état aussi | Les numéros de ligne commencent tous au même endroit ; rien n'est rogné à 200 % |
