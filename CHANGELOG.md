# Journal des changements · Changelog

## À venir · Unreleased

### Français
- Options de trajet : elles se règlent une fois pour toutes dans Réglages › Options de trajet (préférence, marge aux correspondances, modes). Dans la recherche, tu peux les changer pour cette recherche seulement : la suivante repart de tes réglages.
- Marge aux correspondances : Dirty Hurry laisse maintenant 10 minutes pour prendre un train (8 entre deux trains), 5 pour un car et 3 pour un tram, un bus ou un métro. Si c'est trop court, l'app choisit un passage plus tôt, sans faire arriver plus tard ; si aucun ne convient, le trajet reste proposé avec « Correspondance courte ». Dans « Options de trajet », tu peux choisir une marge serrée, normale ou tranquille.
- Padpermi s'appelle maintenant Dirty Hurry : « Vas-y, fais-moi voyager. » Pour Android, c'est une autre app : elle s'installe à côté de Padpermi, et les favoris et les réglages sont à refaire.
- Nouveau logo : un insigne d'inspecteur, avec une horloge et une étoile, remplace l'épingle qui marche. Il est sur l'icône de l'app, les notifications, l'accueil et « À propos ». Pendant une recherche, l'aiguille de l'insigne tourne, dans un bandeau de la couleur d'accent adoucie.
- Lien d'une autre application : il commence maintenant par « dirtyhurry:// » ; l'ancien, « padpermi:// », marche encore le temps de la transition.
- Code source : le dépôt s'appelle maintenant github.com/auborddulit/dirty-hurry ; « À propos » ouvre la nouvelle adresse, et l'ancienne y mène toujours.
- Billet de train : dans le détail d'un trajet favori, « Voir mon billet » ouvre The French Tchou (version 0.9.2 ou plus récente) sur le billet de ce train. Le bouton n'apparaît que si elle est installée.
- Textes : une durée ou un signe ne se coupe plus en fin de ligne (« +4 min », « Où vas-tu ? »). Un départ à moins d'une minute affiche « maintenant » au lieu de « dans 0 min ». « Ligne 5 supprimée » s'accorde.
- Détail d'un trajet : le numéro du train s'affiche sous la ligne (« Train n° 86412 »).
- Correspondance de moins de 10 minutes : une alerte avec un triangle dans le détail, et une étiquette « Correspondance courte » dans les trajets proposés. Si un retard fait arriver après le départ suivant, elle devient « Correspondance compromise ».
- Alertes : un retard qui apparaît ou grandit après l'heure prévue est maintenant signalé, comme une suppression annoncée jusqu'à 30 minutes après. Un trajet favori supprimé, ou dont la correspondance ne tient plus, donne aussi une alerte.
- Alertes : un favori que le serveur n'arrive pas à renseigner ne bloque plus les alertes des autres. Si les notifications sont bloquées dans les réglages du téléphone, l'app n'interroge plus le serveur pour rien.
- Retards : moins d'une minute de retard s'affiche « À l'heure », et les minutes se comptent en entier (4 min 30 = « +4 min ») ; l'alerte part à partir de 5 minutes pleines.
- Départs et trajets : l'heure reste toujours à gauche, et « dans 28 min » passe à droite, en gras, au-dessus de l'état (« Théorique », « À l'heure », « +6 min »). Les heures sont alignées dans la liste et la destination n'est plus coupée. C'est pareil à l'accueil, sur l'écran d'un arrêt, dans les trajets proposés et sur la carte d'un trajet favori.
- Détail d'un trajet : le jour du trajet s'affiche sous les heures (« Demain · sam. 19 déc. »), avec les mêmes mots que la carte d'un trajet favori.
- Trajets favoris : l'étoile du détail garde désormais un trajet précis à une date précise (le car de 11:51 du mercredi 16), en entier. Tu peux en avoir plusieurs entre les mêmes lieux, et même depuis « Ma position » (le trajet commence alors à son premier arrêt, ta position n'est pas gardée). À l'accueil, chaque carte montre le jour, les heures en grand (« dans 12 min » à moins d'une heure du départ), les lieux, les lignes et l'état ; toucher la carte ouvre le trajet enregistré, même sans connexion. Une fois arrivé, le trajet passe en bas, en gris, avec « Trajet passé » et « Chercher à nouveau », puis disparaît seul deux jours après. Les alertes ne portent plus que sur ce trajet, le jour prévu, d'une heure avant le départ jusqu'à l'arrivée. Les trajets favoris enregistrés avant cette version sont supprimés (les arrêts, les lieux et les réglages restent).
- Accueil : l'en-tête prend le look du guide commun. Le nom s'écrit « Padpermi » en police Outfit, « Pad » fin et gris, « permi » gras et dans la couleur d'accent choisie ; la roue des réglages est dans un rond gris. La mascotte reste à l'encre.

- L'app tutoie : tous les textes français passent du « vous » au « tu » (« Où vas-tu ? », « Tu es ici »).
- Nouveau look, commun aux apps d'auborddulit : la couleur d'accent est foncée en thème clair et claire en thème sombre, avec du texte blanc (ou presque noir) posé dessus ; en thème sombre, le fond est noir et les cartes gris très foncé. Accents proposés : « Système » (la couleur de votre téléphone, sarcelle sur Android 8 à 11), Sarcelle, Bleu, Prune, Cuivre, Ocre et Vert ; Ocre reste le choix par défaut. Si vous aviez choisi Sauge, Terracotta, Ardoise ou Argile, l'app passe sur « Système » ; vos favoris et autres réglages sont gardés.
- Réglages : une carte « Apparence » avec le thème, dans l'ordre Système · Clair · Sombre, puis la couleur d'accent. « Aperçu du bouton » disparaît.
- « À l'heure » s'écrit désormais dans la couleur du texte : seuls le retard, la suppression et l'alerte sont en rouge, et l'état reste toujours écrit en toutes lettres. Sur le bandeau « Recherche en cours… », la mascotte prend la couleur du texte.
- En-têtes : la flèche de retour, le titre et les boutons tiennent sur une ligne, le résumé passe dessous (trajets proposés, arrêt, détail, options, réglages, « Quoi de neuf », cartes). Un titre long passe à la ligne au lieu d'être coupé.
- Favoris : un trajet s'ajoute ou se retire par l'étoile de l'en-tête du détail, à gauche de « Partager » ; le bouton « Ajouter aux favoris » sous la frise disparaît. L'étoile d'un arrêt est pleine quand il est en favori, en contour sinon.
- Départs d'un arrêt et arrêts favoris de l'accueil : les numéros de ligne commencent tous au même endroit, et la colonne des heures grandit avec la police.
- Trajets proposés : sous les heures, « dans 12 min · depuis Ganges Mairie ». Le trajet conseillé porte toujours l'étiquette de votre préférence, pleine avec une coche ; les autres étiquettes sont en contour. « Trajets plus tôt / plus tard » deviennent de vrais boutons, et leur message d'erreur s'affiche à leur place avec « Réessayer ».
- Recherche : bouton « Partir de ma position » dans le champ Départ vide, croix pour effacer un champ rempli, et « Passer par un arrêt » en lien sous les champs. En paysage, le calendrier défile et « OK » reste atteignable.
- Accueil vide : il dit ce qu'il montrera, comment enregistrer (l'étoile d'un arrêt ou d'un trajet), et propose « Trouver un arrêt ».
- Affichage : avec la police du téléphone agrandie (jusqu'à 200 %), les heures, les numéros de ligne, le résumé de la carte du trajet, l'état des trajets proposés et les boutons à choix ne sont plus coupés ni rognés. En paysage, les messages d'erreur et le choix de l'heure défilent pour garder leurs boutons. À taille normale, rien ne change.
- Messages d'erreur : « Pas de connexion » n'apparaît plus quand c'est le serveur qui ne répond pas ; chaque message a son bouton « Réessayer » (suggestions de recherche, « Trajets plus tôt / plus tard », « Lignes à afficher »). Une date trop lointaine pour le serveur affiche « Aucun horaire connu pour cette date. ».
- Carte : un encadré prévient quand le fond de carte ne se charge pas. Si le téléphone est réglé pour supprimer les animations, la carte se déplace sans glisser.
- Trajets proposés : « Mettre à jour » dans le détail ne peut plus faire planter la liste au retour (un trajet à pied et un trajet à vélo étaient pris l'un pour l'autre). Une page « Trajets plus tôt / plus tard » qui arrive après une nouvelle recherche (« Trajet retour ») est ignorée au lieu de remplacer les nouveaux trajets. Si Android a fermé l'app en arrière-plan, la liste rouvre la recherche au lieu d'afficher « Recherche en cours… » sans fin.
- Lien de The French Tchou : un lien dont la date est à plus d'un an d'aujourd'hui ouvre l'accueil, comme tout lien illisible. Avec deux fois la même gare, seul le départ est rempli et rien n'est cherché. Le choix de la date ne peut plus faire planter l'app, même avec une date très lointaine.
- Lien de The French Tchou : si l'heure reçue est déjà passée, Padpermi le dit (« il est 08:47 ») et ne cherche rien tout seul ; le bouton « Partir maintenant » lance la recherche à l'heure actuelle. Si la gare demandée est inconnue du serveur, un encadré l'explique et laisse corriger le nom, l'heure restant remplie.
- Accueil : un favori que le serveur n'arrive pas à renseigner ne bloque plus la mise à jour des autres ; il garde ses derniers horaires. Un trajet favori sans départ trouvé n'est plus recalculé toutes les 30 secondes, mais seulement avec les autres trajets (environ toutes les 2 minutes).
- Vie privée : l'écran « Départs » dit que la carte charge son fond chez OpenFreeMap, qui voit la zone affichée. Le cahier des charges décrit aussi cet envoi et celui de la commune du départ.
- The French Tchou peut aussi ouvrir Padpermi avec deux gares, départ et arrivée (train supprimé, correspondance ratée) : si les deux sont reconnues, les trajets s'affichent directement ; sinon Padpermi demande de choisir avant de chercher.
- Padpermi peut être ouvert par l'application de billets The French Tchou sur une recherche déjà remplie avec la gare et l'heure d'un train. Il reste à choisir l'autre lieu, et la recherche part. La gare est retrouvée parmi les arrêts ; si son nom laisse un doute, une liste est proposée.
- Détail d'un trajet : sous chaque étape en transport, une ligne « Départs » avec l'heure prévue. Toucher « Suivants » montre les deux départs suivants de la même ligne qui vont jusqu'à votre arrêt de descente ; un départ qui ferait manquer la correspondance d'après est signalé. Toucher une de ces heures cherche la suite du trajet depuis cet arrêt. Le serveur n'est interrogé qu'à ce moment-là.
- Calendrier : les véhicules d'un trajet s'ajoutent un par un. Chaque « Ajouter » ouvre l'agenda sur un rendez-vous déjà rempli, qu'il reste à enregistrer. Avant, beaucoup d'agendas ne gardaient que le premier véhicule.
- Trajets proposés : toucher le bandeau du haut (départ → arrivée, avec un crayon) rouvre la recherche déjà remplie, pour la modifier.
- Détail d'un trajet : « Voir sur la carte » prend toute la largeur ; « Partager » et « Ajouter au calendrier » deviennent deux icônes en haut à droite.
- Carte d'un trajet : un bouton rond revient à la vue de tout le trajet après avoir touché une étape ou déplacé la carte.
- « Ma position » comme départ ou arrivée d'une recherche. L'écran prévient : la position est alors envoyée au serveur de calcul, pour cette recherche seulement.
- Lieux enregistrés : l'étoile d'une suggestion enregistre une adresse ou un arrêt sous le nom de votre choix (« Maison », « Chez Mamie »). Ils sont proposés dans la recherche et rangés à l'accueil, où on peut les renommer, les supprimer, ou les toucher pour chercher un trajet.
- « Passer par » : la recherche peut imposer un arrêt ou une gare sur le chemin.
- Préférence de trajet, dans « Options de trajet » : le plus rapide, le moins de correspondances ou le moins de marche. Les trajets proposés portent une étiquette (« Le plus rapide »…) et celui qui répond à la préférence est mis en avant.
- « Trajet retour » : un bouton relance la recherche dans l'autre sens.
- Détail d'un trajet : boutons « Partager » (texte, avec les applications du téléphone) et « Calendrier » (un rendez-vous par véhicule dans l'agenda du téléphone).
- Détail d'un trajet : tirer vers le bas, ou « Mettre à jour », redemande les retards du moment.
- Voie ou quai, quand le réseau l'annonce, dans le détail d'un trajet et dans les prochains départs.
- « Vous êtes ici » : pendant un trajet, votre position apparaît sur la frise du détail, dans le panneau de la carte et sur la carte. Elle ne quitte pas le téléphone.
- Prochains départs : à moins d'une heure, « dans 22 min » avec l'heure dessous.
- « Quoi de neuf » : ce journal se lit dans l'app, depuis Réglages › À propos.
- Carte d'un trajet : la légende du bas est remplacée par un panneau des étapes (heure, lieu, ligne, durée). Toucher une étape déplace la carte dessus ; la poignée réduit le panneau pour agrandir la carte. Le numéro de chaque ligne est écrit sur son tronçon.
- Options de trajet : un nouvel écran, ouvert depuis la recherche, avec un interrupteur par mode. Le train est séparé en trois : grande vitesse (TGV, Ouigo), grandes lignes (Intercités), régional (TER). Métro, tram et bus sont séparés aussi. Le choix est gardé d'une recherche à l'autre.
- Adresse loin de tout arrêt : l'app propose maintenant des trajets avec une marche plus longue (jusqu'à une heure) pour rejoindre un arrêt, au lieu de ne rien trouver.
- Une version est publiée automatiquement à chaque changement accepté (0.1.1, 0.1.2…).
- Mes favoris : le bouton « ⋮ » de chaque favori permet de le supprimer, avec « Annuler » pendant quelques secondes.
- Arrêts favoris : « Choisir les lignes » permet de cocher les lignes et les directions à suivre. Seules celles-ci apparaissent à l'accueil et dans les notifications.
- Suggestions de recherche : seuls les lieux de France sont proposés, classés du plus proche au plus lointain de votre dernière position connue. Ce classement se fait sur le téléphone : la position n'est pas envoyée.
- « À propos » devient un écran à part, ouvert par la ligne « À propos » des réglages : mascotte, nom et signature, version, « Quoi de neuf », ce que l'appli envoie sur Internet (le serveur de calcul Transitous, le fond de carte OpenFreeMap, rien d'autre), licence, code source, auteur, bibliothèques avec leur licence, et crédits. Les réglages passent dans l'ordre commun aux apps d'auborddulit : notifications, apparence, langue, « L'appli », avec « Padpermi version · AGPL-3.0 » en bas.
- À propos : « Code source » affiche l'adresse du dépôt (github.com/auborddulit/padpermi) sous le titre ; la mention « © 2026 auborddulit » revient à la ligne « Auteur » ; le lecteur d'écran dit si la liste « Bibliothèques » est ouverte ou fermée.
- Six nouvelles couleurs d'accent, inspirées du Conflent : Grenat, Abricot, Genêt, Sapin, Torrent et Gentiane. La couleur que tu avais choisie devient celle qui la remplace. Le jaune de départ, Ocre, devient Genêt.
- Nouvelle icône : le même dessin au trait, sur fond jaune, dans le style commun à toutes mes applis.

### English
- Trip options: set them once and for all in Settings › Trip options (preference, connection time, modes). In a search, you can change them for that search only: the next one starts again from your settings.
- Connection time: Dirty Hurry now leaves 10 minutes to catch a train (8 between two trains), 5 for a coach and 3 for a tram, bus or metro. If a connection is too short, the app picks an earlier departure without making you arrive later; if none fits, the trip is still shown as “Short connection”. In “Trip options” you can choose tight, normal or relaxed.
- Padpermi is now called Dirty Hurry: “Go ahead, make my way.” For Android it is a different app: it installs next to Padpermi, and favourites and settings have to be set up again.
- New logo: an inspector's badge, with a clock and a star, replaces the walking pin. It is on the app icon, notifications, the home screen and “About”. During a search, the hand of the badge turns, on a banner in a soft shade of the accent colour.
- Link from another app: it now starts with “dirtyhurry://”; the old one, “padpermi://”, still works during the transition.
- Source code: the repository is now github.com/auborddulit/dirty-hurry; “About” opens the new address, and the old one still leads there.
- Train ticket: in the details of a favourite trip, “View my ticket” opens The French Tchou (version 0.9.2 or later) on the ticket for that train. The button only appears if that app is installed.
- Wording: a departure less than a minute away reads “now” instead of “in 0 min”. The app now always says “trip” (no longer “route”), “location” (no longer “position”) and “routing server”. The message shown when location is not allowed is clearer.
- Trip details: the train number is shown under the line (“Train no. 86412”).
- Connections under 10 minutes: a warning with a triangle in the trip details, and a “Short connection” tag on suggested trips. If a delay means arriving after the next departure, it reads “Connection at risk”.
- Alerts: a delay that appears or grows after the planned time is now reported, as is a cancellation announced up to 30 minutes later. A cancelled favourite trip, or one whose connection no longer works, also raises an alert.
- Alerts: a favourite the server cannot answer for no longer blocks alerts for the others. When notifications are blocked in the phone settings, the app no longer queries the server for nothing.
- Delays: less than a minute late shows as “On time”, and only full minutes count (4 min 30 = “+4 min”); the alert starts at 5 full minutes.
- Departures and trips: the time always stays on the left, and “in 28 min” moves to the right, in bold, above the status (“Scheduled”, “On time”, “+6 min”). Times line up down the list and the destination is no longer cut off. This applies to the home screen, a stop's departures, suggested trips and favourite trip cards.
- Trip details: the day of the trip is shown under the times ("Tomorrow · Sat 19 Dec"), in the same words as a favourite trip card.
- Favourite trips: the star in the trip details now keeps one specific trip on one specific date (the 11:51 coach on Wednesday 16th), in full. You can keep several between the same places, even from "My location" (the trip then starts at its first stop; your location is not saved). On the home screen each card shows the day, the times in large type ("in 12 min" less than an hour before departure), the places, the lines and the status; tapping it opens the saved trip, even offline. Once it has arrived, the trip moves to the bottom, greyed out, with "Past trip" and "Search again", and disappears on its own two days later. Alerts now only cover this trip, on its day, from one hour before departure until arrival. Favourite trips saved before this version are removed (stops, places and settings are kept).
- About: "Source code" shows the repository address (github.com/auborddulit/padpermi) under its title; the "© 2026 auborddulit" notice is back on the "Author" line; the screen reader says whether the "Libraries" list is open or closed.
- Home: the header follows the shared style guide. The name is written "Padpermi" in Outfit, a thin grey "Pad" and a bold "permi" in the chosen accent colour; the settings wheel sits in a grey circle. The mascot stays ink-coloured.

- French texts now use the informal « tu » instead of « vous »; the English texts are unchanged.
- New look, shared by auborddulit's apps: the accent colour is dark in the light theme and light in the dark theme, with white (or near-black) text on it; in the dark theme, the background is black and cards are very dark grey. Accents: “System” (your phone's colour, teal on Android 8 to 11), Teal, Blue, Plum, Copper, Ochre and Green; Ochre stays the default. If you had chosen Sage, Terracotta, Slate or Clay, the app switches to “System”; your favourites and other settings are kept.
- Settings: an “Appearance” card with the theme, in the order System · Light · Dark, then the accent colour. “Button preview” is gone.
- “On time” is now written in the text colour: only delays, cancellations and alerts are red, and the status is always spelled out. On the “Searching…” banner, the mascot takes the text colour.
- Headers: the back arrow, the title and the buttons fit on one line, with the summary below (suggested routes, stop, route details, options, settings, “What’s new”, maps). A long title wraps instead of being cut.
- Favourites: a route is added or removed with the star in the route details header, left of “Share”; the “Add to favourites” button below the timeline is gone. A stop's star is filled when it is a favourite, outlined otherwise.
- Stop departures and favourite stops on the home screen: line numbers all start at the same place, and the time column grows with the font size.
- Suggested routes: below the times, “in 12 min · from Ganges Mairie”. The recommended route always carries your preference label, filled with a tick; other labels are outlined. “Earlier / later routes” become real buttons, and their error message shows in their place with “Try again”.
- Search: a “Start from my position” button in the empty From field, a cross to clear a filled field, and “Go via a stop” as a link below the fields. In landscape, the calendar scrolls and “OK” stays reachable.
- Empty home screen: it says what it will show, how to save (the star of a stop or a route), and offers “Find a stop”.
- Display: with the phone's text size enlarged (up to 200%), times, line numbers, the trip map summary, the status of suggested trips and choice buttons are no longer cut off. In landscape, error messages and the time picker scroll so that their buttons stay reachable. At normal size, nothing changes.
- Error messages: “No connection” no longer appears when it is the server that does not respond; each message has its “Try again” button (search suggestions, “Earlier / Later trips”, “Lines to show”). A date too far ahead for the server shows “No timetable known for this date.”
- Map: a box tells you when the background map cannot be loaded. If the phone is set to remove animations, the map moves without sliding.
- Suggested trips: “Update” in the trip details can no longer make the list crash when going back (a walking trip and a cycling trip were mistaken for each other). An “Earlier / Later trips” page that arrives after a new search (“Return trip”) is ignored instead of replacing the new trips. If Android closed the app in the background, the list reopens the search instead of showing “Searching…” forever.
- Link from The French Tchou: a link whose date is more than a year away from today opens the home screen, like any unreadable link. With the same station twice, only the origin is filled in and nothing is searched. Picking the date can no longer make the app crash, even with a very distant date.
- Link from The French Tchou: if the time received has already passed, Padpermi says so (“it is 08:47”) and searches nothing by itself; the “Depart now” button searches from the current time. If the requested station is unknown to the server, a box explains it and lets you correct the name, with the time kept.
- Home: a favourite the server cannot answer for no longer blocks the others from updating; it keeps its last known times. A favourite trip with no departure found is no longer recalculated every 30 seconds, only along with the other trips (about every 2 minutes).
- Privacy: the Departures screen now says the map loads its background from OpenFreeMap, which sees the area shown. The specification also describes this and the start town lookup.
- The French Tchou can also open Padpermi with two stations, origin and destination (cancelled train, missed connection): if both are recognised, the trips are shown straight away; otherwise Padpermi asks you to choose before searching.
- Padpermi can be opened by the ticket app The French Tchou on a search already filled in with a train’s station and time. Choose the other place and the search starts. The station is looked up among stops; if its name is ambiguous, a list is offered.
- Trip detail: under each transit step, a “Departures” line with the planned time. Tapping “Next” shows the next two departures of the same line that reach your alighting stop; a departure that would miss the following connection is flagged. Tapping one of those times searches for the rest of the trip from that stop. The server is only queried at that moment.
- Calendar: the vehicles of a trip are added one at a time. Each “Add” opens the calendar on an event that is already filled in, ready to save. Before, many calendar apps kept only the first vehicle.
- Trip results: tapping the top banner (origin → destination, with a pencil) reopens the search, already filled in, so you can change it.
- Trip detail: “View on map” takes the full width; “Share” and “Add to calendar” become two icons at the top right.
- Trip map: a round button returns to the view of the whole trip after tapping a step or moving the map.
- “My position” as the origin or destination of a search. The screen says so: the position is then sent to the route server, for that search only.
- Saved places: the star on a suggestion saves an address or a stop under any name you like (“Home”, “Grandma’s”). They are offered in the search and listed on the home screen, where you can rename them, delete them, or tap them to search for a trip.
- “Via”: the search can require a stop or station on the way.
- Trip preference, in “Trip options”: fastest, fewest connections or least walking. Suggested trips carry a label (“Fastest”…) and the one matching the preference is highlighted.
- “Return trip”: a button runs the search the other way round.
- Trip details: “Share” (text, with the phone’s apps) and “Calendar” (one event per vehicle in the phone’s calendar).
- Trip details: pull down, or tap “Update”, to fetch the current delays.
- Platform or bay, when the network announces it, in trip details and in next departures.
- “You are here”: during a trip, your position shows on the timeline, in the map panel and on the map. It never leaves the phone.
- Next departures: under one hour, “in 22 min” with the time below.
- “What’s new”: this changelog can be read in the app, from Settings › About.
- Trip map: the bottom legend is replaced by a steps panel (time, place, line, duration). Tapping a step moves the map to it; the handle collapses the panel to enlarge the map. Each line number is written on its section.
- Trip options: a new screen, opened from the search, with one switch per mode. Trains are split in three: high-speed (TGV, Ouigo), long-distance (Intercités), regional (TER). Metro, tram and bus are separate too. The choice is kept between searches.
- Address far from any stop: the app now offers trips with a longer walk (up to one hour) to reach a stop, instead of finding nothing.
- A version is published automatically for each accepted change (0.1.1, 0.1.2…).
- My favourites: the “⋮” button on each favourite lets you delete it, with “Cancel” available for a few seconds.
- Favourite stops: “Choose lines” lets you tick the lines and directions to follow. Only those appear on the home screen and in notifications.
- Search suggestions: only places in France are offered, sorted from nearest to farthest from your last known position. Sorting happens on the phone: the position is not sent.
- “About” is now a screen of its own, opened from the “About” row in the settings: mascot, name and tagline, version, “What's new”, what the app sends over the Internet (the Transitous routing server, the OpenFreeMap map background, nothing else), licence, source code, author, libraries with their licences, and credits. The settings now follow the order shared by auborddulit's apps: notifications, appearance, language, “The app”, with “Padpermi version · AGPL-3.0” at the bottom.
- Six new accent colours, inspired by the Conflent valley: Garnet, Apricot, Broom, Fir, Torrent and Gentian. The colour you had chosen becomes the one that replaces it. The starting yellow, Ochre, becomes Broom.
- New icon: the same line drawing, on a yellow background, in the style shared by all my apps.

## 0.1 — 2026-12-14

### Français

Première version de Padpermi.

- Mes favoris : trajets et arrêts favoris, avec le prochain départ et son état, mis à jour seuls.
- Itinéraire : départ, arrivée, « Partir » ou « Arriver », date et heure, choix des modes (train, car, bus, tram, métro, marche, vélo), recherches récentes. Jamais de voiture.
- Trajets proposés : heures, durée, correspondances, état en temps réel, trajets plus tôt et plus tard.
- Détail d'un trajet : étapes une à une, attente aux correspondances, alerte en cas de retard, ajout aux favoris.
- Départs : recherche d'un arrêt ou d'une gare, arrêts autour de soi avec distance et lignes.
- Prochains départs d'un arrêt : temps réel, filtre par ligne, perturbations, ajout aux favoris.
- Cartes : tracé d'un trajet et arrêts proches, sur fond OpenStreetMap (OpenFreeMap).
- Notifications : retard d'au moins 5 minutes ou suppression sur un favori.
- Réglages : six couleurs d'accent, thème clair, sombre ou automatique, langue, À propos.
- Détail d'un trajet enrichi : arrêts intermédiaires à déplier, distance de chaque marche et temps total à pied, frise avec un pictogramme par mode (marche en pointillé), commune de chaque arrêt, réseau de chaque ligne.
- Chargements animés : la mascotte marche dans le bandeau « Recherche en cours… », des silhouettes de la liste attendue battent doucement, et les résultats arrivent par un fondu court.
- Français et anglais.

### English

First version of Padpermi.

- My favourites: favourite trips and stops, with the next departure and its status, refreshed automatically.
- Itinerary: origin, destination, "Depart" or "Arrive", date and time, choice of modes (train, coach, bus, tram, metro, walking, cycling), recent searches. Never a car.
- Suggested trips: times, duration, connections, real-time status, earlier and later trips.
- Trip details: step by step, waiting time at connections, alert when delayed, add to favourites.
- Departures: search for a stop or station, stops around you with distance and lines.
- Next departures at a stop: real time, filter by line, disruptions, add to favourites.
- Maps: trip route and nearby stops, on an OpenStreetMap background (OpenFreeMap).
- Notifications: delay of 5 minutes or more, or cancellation, on a favourite.
- Settings: six accent colours, light, dark or automatic theme, language, About.
- Richer trip details: expandable intermediate stops, distance of each walk and total walking time, timeline with one pictogram per mode (dotted for walking), town of each stop, network of each line.
- Animated loading: the mascot walks in the “Searching…” banner, soft placeholders hint at the coming list, and results fade in.
- French and English.
