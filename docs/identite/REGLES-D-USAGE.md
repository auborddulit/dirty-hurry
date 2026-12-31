# Dirty Hurry — règles d'usage de l'identité

**Signature :** Vas-y, fais-moi voyager. (En anglais : *Go ahead, make my way.*)

## Le principe

Le logo est un insigne d'inspecteur : une plaque, une horloge au centre et une étoile à cinq branches dessous. Il se dessine toujours au trait, d'une épaisseur constante, à bouts ronds, sans aplat ni dégradé.

Il a deux dessins, sur le même tracé (repère de 48 × 48) :

| Dessin | Ce qu'il montre | Où | Trait |
|---|---|---|---|
| Complet | Plaque, horloge à quatre repères, deux aiguilles, étoile | Icône de l'app et calque monochrome | 2 |
| | | « À propos », listes vides | 1,8 |
| | | Arcticons | 1 |
| Simplifié | Plaque, horloge et aiguilles, sans repères ni étoile | En-tête d'accueil, bandeau d'attente | 2,4 |
| | | Icône de notification | 2,6 |

Pendant une attente, la grande aiguille de l'insigne simplifié tourne (un tour en deux secondes) ; l'insigne lui-même ne bouge pas.

Le nom s'écrit « Dirty Hurry », en police Outfit : « Dirty » fin et gris, « Hurry » gras et en couleur d'accent.

## Couleurs

Depuis le ticket n° 55, les couleurs de l'app viennent du kit graphisme commun aux apps d'auborddulit (`kit-graphisme-app`, `GUIDE-DE-STYLE.md`). En cas d'écart, le kit l'emporte pour le look commun ; ce document garde la main sur le logo et l'icône.

| Rôle | Couleur | Code |
|---|---|---|
| Encre du logo (trait, texte) | Noir doux | `#1C1B1F` |
| Blanc (fond clair, trait sur fond sombre) | Blanc pur | `#FFFFFF` |
| Fond de l'icône de l'app | Jaune | `#FFC21A` |
| Fond du logo dans ce dossier | Ocre | `#E8B02E` |

Dans l'app, l'accent est choisi par l'utilisateur : « Système » (la couleur du téléphone, Torrent sur Android 8 à 11), puis les six accents du kit. Accent par défaut : **Genêt**.

| Nom | Thème clair | Thème sombre |
|---|---|---|
| Grenat | `#9C144A` | `#F58CA6` |
| Abricot | `#B25200` | `#FFA571` |
| Genêt | `#806704` | `#F8D14F` |
| Sapin | `#09633D` | `#75D5A0` |
| Torrent | `#027493` | `#77D2F5` |
| Gentiane | `#4A38C8` | `#9BA1FB` |

Règles pour l'accent (« façon Tchou », celles du kit) :

- Thème clair : l'accent est foncé. Il peut servir de texte et de trait sur fond blanc ; le texte et l'insigne posés sur l'accent sont blancs.
- Thème sombre : l'accent est clair, sur fond noir pur ; le texte et l'insigne posés dessus sont presque noirs.
- Tout accent garde un contraste d'au moins 4,5:1 avec le fond, avec les cartes et avec le texte posé dessus.
- Le rouge d'erreur (retard, suppression, alerte) ne change jamais avec l'accent ; « à l'heure » n'a pas de couleur à lui.
- Sur le bandeau « Recherche en cours… » (fond d'accent doux), l'insigne prend la couleur du texte du bandeau, jamais l'accent.
- L'icône de l'app est au trait encre sur fond jaune `#FFC21A` (guide du kit, § 2), quel que soit l'accent choisi dans l'app. Dans l'en-tête d'accueil, l'insigne reste à l'encre (ou en clair en thème sombre) ; seul « Hurry » prend la couleur d'accent choisie. Dans les fichiers de ce dossier, « Hurry » est en ocre, la couleur d'origine.
- Anciens accents (Sauge, Terracotta, Ardoise, Argile) : retirés ; l'app qui les avait enregistrés passe sur « Système ».

## Fichiers

| Fichier | Usage |
|---|---|
| `dirty-hurry-logo-horizontal.svg` | Logo complet (insigne + nom) |
| `dirty-hurry-insigne.svg` | Insigne complet, à l'encre |
| `dirty-hurry-insigne-clair.svg` | Insigne complet, pour fond sombre |
| `dirty-hurry-insigne-simplifie.svg` | Insigne simplifié, à utiliser sous 48 px |
| `dirty-hurry-nom.svg`, `dirty-hurry-nom-clair.svg` | Nom seul (lettres converties en tracés), pour fond clair et pour fond sombre |
| `icone-app.svg`, `icone-app-512.png` | Première icône de l'app (ocre), remplacée le 31 décembre 2026 |
| `icone-app-sombre.svg` | Icône en version sombre |
| `android-icone-premier-plan.svg` | Calque de premier plan de l'icône adaptative Android |
| `android-icone-monochrome.svg` | Calque monochrome pour les icônes à thème d'Android |
| `planche-identite.png` | Vue d'ensemble |
| `../../branding/arcticons/dirty_hurry.svg` | Icône Arcticons (voir plus bas) |

## Icône Arcticons

Le kit graphisme (`GUIDE-DE-STYLE.md`, § 2 « Icônes ») demande une version Arcticons de l'icône : l'insigne complet en trait blanc fin, sans aplat.

- **Où** : `branding/arcticons/dirty_hurry.svg` (48 × 48, trait blanc `#FFFFFF` de 1 px, bouts et angles arrondis). C'est le dessin de référence de l'insigne, validé par le propriétaire le 24 décembre 2026 (`docs/maquettes/dirty-hurry/`).
- **À quoi elle sert** : à être rangée au même endroit que celles des autres apps d'auborddulit et, plus tard, à être proposée au projet Arcticons. Depuis le 31 décembre 2026, l'icône de l'app en est tirée aussi, par `outils/icones.py` du kit : trait encre sur fond jaune, avec son calque monochrome.
- **Licence** : Creative Commons BY-SA 4.0, comme le logo.
- Ne pas redessiner ni « nettoyer » le tracé.

## À respecter

- Laisser autour du logo un espace vide au moins égal au rayon de l'horloge.
- Insigne complet à partir de 48 px ; en dessous, l'insigne simplifié, jusqu'à 16 px.
- Ne pas remplir l'insigne, ne pas lui ajouter d'ombre, de contour ou de texte.
- Ne pas déformer, incliner ou recolorer le logo hors des couleurs ci-dessus.
- Ne pas associer le logo aux marques liO, SNCF ou à celles des réseaux urbains.

## Limites connues

- Le nom n'a pas fait l'objet d'une recherche de marque professionnelle.
- Le nom est en police Outfit, sous licence SIL OFL 1.1 (`kit-graphisme-app/licences/Outfit-OFL.txt`).
- À 48 px, le petit vide au centre de l'étoile est presque fermé : l'étoile reste reconnaissable, mais pas plus petit.
