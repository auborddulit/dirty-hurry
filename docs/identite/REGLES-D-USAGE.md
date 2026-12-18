# Padpermi — règles d'usage de l'identité

**Signature :** Le plein, c'est pour les autres.

## Le principe

La mascotte est une épingle de carte qui marche. Elle se dessine toujours d'un seul trait d'épaisseur constante, à bouts ronds, sans aplat ni dégradé. Le nom s'écrit en minuscules, dans le même trait.

## Couleurs

Depuis le ticket n° 55, les couleurs de l'app viennent du kit graphisme commun aux apps d'auborddulit (`kit-graphisme-app`, `GUIDE-DE-STYLE.md`). En cas d'écart, le kit l'emporte pour le look commun ; ce document garde la main sur le logo, la mascotte et l'icône.

| Rôle | Couleur | Code |
|---|---|---|
| Encre du logo (trait, texte) | Noir doux | `#1C1B1F` |
| Blanc (fond clair, trait sur fond sombre) | Blanc pur | `#FFFFFF` |
| Fond de l'icône publiée | Ocre | `#E8B02E` |

Dans l'app, l'accent est choisi par l'utilisateur : « Système » (la couleur du téléphone, Sarcelle sur Android 8 à 11), puis les six accents du kit. Accent par défaut : **Ocre**.

| Nom | Thème clair | Thème sombre |
|---|---|---|
| Sarcelle | `#0F6E66` | `#4FD1C1` |
| Bleu | `#1D5FC2` | `#8AB4F8` |
| Prune | `#6750A4` | `#D0BCFF` |
| Cuivre | `#A3520F` | `#F0A060` |
| Ocre | `#8A6400` | `#E8B02E` |
| Vert | `#2E7D32` | `#8FD694` |

Règles pour l'accent (« façon Tchou », celles du kit) :

- Thème clair : l'accent est foncé. Il peut servir de texte et de trait sur fond blanc ; le texte et la mascotte posés sur l'accent sont blancs.
- Thème sombre : l'accent est clair, sur fond noir pur ; le texte et la mascotte posés dessus sont presque noirs.
- Tout accent garde un contraste d'au moins 4,5:1 avec le fond, avec les cartes et avec le texte posé dessus.
- Le rouge d'erreur (retard, suppression, alerte) ne change jamais avec l'accent ; « à l'heure » n'a pas de couleur à lui.
- Sur le bandeau foncé « Recherche en cours… », la mascotte prend la couleur du texte du bandeau, jamais l'accent.
- L'icône publiée dans les magasins d'applications reste en ocre `#E8B02E`, quel que soit l'accent choisi dans l'app. Dans l'en-tête d'accueil, la mascotte reste à l'encre (ou en clair en thème sombre) ; le nom s'écrit en police Outfit, « Pad » fin et gris, « permi » gras et en couleur d'accent choisie (ticket n° 60). Le lettrage dessiné ne sert plus à l'écran, seulement aux fichiers de ce dossier.
- Anciens accents (Sauge, Terracotta, Ardoise, Argile) : retirés ; l'app qui les avait enregistrés passe sur « Système ».

## Fichiers

| Fichier | Usage |
|---|---|
| `padpermi-logo-horizontal.svg` | Logo complet (mascotte + nom) |
| `padpermi-mascotte.svg` | Mascotte seule, à l'encre |
| `padpermi-mascotte-claire.svg` | Mascotte seule, pour fond sombre |
| `padpermi-mascotte-petite-taille.svg` | Trait épaissi, à utiliser sous 32 px |
| `padpermi-nom.svg`, `padpermi-nom-clair.svg` | Nom seul |
| `icone-app.svg`, `icone-app-512.png` | Icône de l'app (ocre) |
| `icone-app-sombre.svg` | Icône en version sombre |
| `android-icone-premier-plan.svg` | Calque de premier plan de l'icône adaptative Android |
| `android-icone-monochrome.svg` | Calque monochrome pour les icônes à thème d'Android |
| `planche-identite.png` | Vue d'ensemble |
| `../../branding/arcticons/padpermi.svg` | Icône Arcticons (voir plus bas) |

## Icône Arcticons

Le kit graphisme (`GUIDE-DE-STYLE.md`, § 2 « Icônes ») demande une version Arcticons de l'icône : la mascotte en trait blanc fin, sans aplat.

- **Où** : `branding/arcticons/padpermi.svg` (48 × 48, trait blanc `#FFFFFF` de 1 px, bouts et angles arrondis). La maquette validée par le propriétaire le 18 décembre 2026 est dans `docs/maquettes/kit-arcticons/`.
- **À quoi elle sert** : à être rangée au même endroit que celles des autres apps d'auborddulit et, plus tard, à être proposée au projet Arcticons. Elle ne remplace pas l'icône de l'app sur le téléphone (ocre, avec son calque monochrome).
- **Licence** : Creative Commons BY-SA 4.0, comme le logo et la mascotte.
- **Exception, pour cette icône seulement** : les yeux sont deux petits traits verticaux et non des points pleins, parce que ce style interdit les aplats. Partout ailleurs, les yeux de la mascotte restent des points pleins.
- Ne pas redessiner ni « nettoyer » le tracé.

## À respecter

- Laisser autour du logo un espace vide au moins égal à la largeur d'un œil de la mascotte fois quatre.
- Taille minimale de la mascotte : 16 px, avec le fichier « petite taille ».
- Ne pas remplir la mascotte, ne pas lui ajouter de bouche, d'ombre ou de contour.
- Ne pas déformer, incliner ou recolorer le logo hors des couleurs ci-dessus.
- Ne pas associer le logo aux marques liO, SNCF ou à celles des réseaux urbains.

## Limites connues

- Le nom n'a pas fait l'objet d'une recherche de marque professionnelle.
- Le lettrage est dessiné sur mesure : aucune police n'est à licencier, mais il n'existe pas en police de texte. Pour les textes de l'app, prévoir une police libre aux formes rondes.
