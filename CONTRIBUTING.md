# Contribuer à Dirty Hurry

Dirty Hurry est une application Android libre pour se déplacer sans voiture en Occitanie. Ce document dit comment le projet avance, pour les personnes comme pour Claude Code.

## Esprit

Une app libre, sobre et honnête :

- pas de compte, pas de pistage, pas de publicité, aucun service Google ;
- elle dit ce qu'elle envoie au serveur ;
- elle ménage le serveur communautaire (Transitous) ;
- elle ne vend rien.

## Direction

Dans cet ordre :

1. fiabiliser l'app sur un vrai téléphone ;
2. finir le lien avec The French Tchou ;
3. nouvelles fonctions, chacune avec des maquettes validées par le propriétaire ;
4. préparer la publication : politique d'usage de Transitous, serveur dédié, F-Droid, vérification du nom.

## Public

Usage personnel d'abord, publication ensuite, comme dans le [cahier des charges](docs/cahier-des-charges.md).

## Comment le projet est piloté

Une conversation de pilotage propose des tickets. Le propriétaire (auborddulit) les valide. Chaque ticket est ensuite traité dans sa propre conversation de développement, avec une branche et une demande de fusion.

## Règles de contribution

- Tout changement passe par un ticket validé par le propriétaire, puis par une demande de fusion.
- Tout est en français : échanges, tickets, demandes de fusion, messages de commit.
- Le dépôt est public : aucune donnée personnelle ni vrai document (billet, justificatif…) dans le dépôt, les tickets ou les demandes de fusion. Les essais utilisent des données fictives.
- Tout changement d'interface suit une maquette validée par le propriétaire.
- La fabrication (GitHub Actions) doit être verte avant toute fusion.
- L'APK d'une demande de fusion est un APK d'essai, `DirtyHurry-essai.apk` (à télécharger dans l'artefact `apk-essai` de la fabrication), signé par la clé de test d'Android : il ne s'installe pas par-dessus la version publiée. Pour l'essayer, désinstaller d'abord l'app (les favoris et réglages sont alors perdus), ou attendre la fusion et installer la version publiée. Seules la branche principale et les versions publiées sont signées avec la clé stable.
- Versions : le troisième chiffre (0.1.72…) est le numéro de fabrication, ajouté seul à chaque fusion (fabrication commune du kit) ; 0.2, 0.3… sont décidés par le propriétaire.

## Lien avec The French Tchou

Le lien `dirtyhurry://itineraire…` et l'identifiant d'application `io.github.auborddulit.dirtyhurry` sont un contrat en service (détail dans le [cahier des charges](docs/cahier-des-charges.md)). Aucune modification sans l'accord du propriétaire : l'autre application doit changer en même temps. L'ancien lien `padpermi://itineraire…` reste accepté le temps de la transition (ticket n° 84).

## Pour aller plus loin

- [CLAUDE.md](CLAUDE.md) : les consignes techniques et les pièges déjà rencontrés.
- [Cahier des charges](docs/cahier-des-charges.md) : le comportement attendu.
- [Prompts de maintenance](docs/PROMPTS-MAINTENANCE.md) : comment demander une analyse ou un entretien.
