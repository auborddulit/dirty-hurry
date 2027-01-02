// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.motis

/**
 * Seul endroit qui connaît l'adresse du serveur de calcul.
 * Pour passer de Transitous à un serveur dédié, il suffit de changer BASE_URL.
 */
object MotisConfig {
    const val BASE_URL = "https://api.transitous.org"

    const val SOURCE_URL = "https://github.com/auborddulit/dirty-hurry"

    /** Transitous demande à chaque application de s'identifier. */
    fun userAgent(version: String): String = "DirtyHurry/$version (+$SOURCE_URL)"

    /** Centre approximatif de l'Occitanie, pour privilégier les résultats de la région. */
    const val BIAS_PLACE = "43.7,2.6"

    /** Nom du pays servi, tel que le serveur le donne (niveau administratif 2), en français comme en anglais. */
    const val COUNTRY = "France"

    /**
     * Marche acceptée (en secondes) quand une adresse n'a aucun arrêt à proximité : une heure,
     * au lieu du quart d'heure que le serveur applique d'habitude.
     */
    const val LONG_WALK_SECONDS = 3600

    /** Autres passages demandés par étape, pour élargir une correspondance. Chacun alourdit la réponse. */
    const val LEG_ALTERNATIVES = 4

    /** Un peu plus à la mise à jour d'un trajet : avec les retards, son véhicule a pu reculer dans la liste. */
    const val LEG_ALTERNATIVES_REFRESH = 6
}
