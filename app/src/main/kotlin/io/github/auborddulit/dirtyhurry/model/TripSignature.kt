// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.model

/** Ce qui permet de reconnaître le même trajet d'une réponse du serveur à l'autre. */
object TripSignature {
    /**
     * Les véhicules du trajet et leurs heures prévues, et la façon de faire chaque bout sans véhicule (à pied ou à
     * vélo). Sans ces derniers, un trajet tout à pied et un trajet tout à vélo, ou le même car rejoint à pied ou à
     * vélo, se confondraient. L'heure prévue compte la date : le car de 11:51 d'un autre jour est un autre trajet.
     */
    fun of(itinerary: Itinerary): String = itinerary.legs.joinToString("|") {
        if (it.isTransit) vehicle(it) else it.kind.name
    }

    /** Un véhicule et son heure prévue. */
    fun vehicle(leg: Leg): String = (leg.tripId ?: leg.line?.label.orEmpty()) + "@" + leg.scheduledStart
}
