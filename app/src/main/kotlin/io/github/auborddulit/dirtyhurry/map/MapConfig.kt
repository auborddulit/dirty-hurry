// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.map

/**
 * Fond de carte : OpenFreeMap, tuiles vectorielles libres construites sur OpenStreetMap.
 * Sans clé, sans compte, sans limite d'usage annoncée ; l'attribution est affichée sur la carte et dans « À propos ».
 * Seul endroit qui connaît l'adresse du fournisseur de tuiles.
 */
object MapConfig {
    const val STYLE_LIGHT = "https://tiles.openfreemap.org/styles/positron"
    const val STYLE_DARK = "https://tiles.openfreemap.org/styles/dark"

    /** Police fournie par le serveur de tuiles, pour les noms d'arrêts sur la carte. */
    const val LABEL_FONT = "Noto Sans Regular"

    /** Police grasse du même serveur, pour les numéros de ligne posés sur le tracé. */
    const val LABEL_FONT_BOLD = "Noto Sans Bold"
}
