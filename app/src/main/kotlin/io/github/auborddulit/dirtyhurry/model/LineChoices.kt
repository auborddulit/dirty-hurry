// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.model

import kotlinx.serialization.Serializable

/** Une ligne dans une direction, telle qu'on la choisit pour un arrêt favori. */
@Serializable
data class LineChoice(val line: Line, val destination: String) {
    val key: String get() = line.kind.name + "|" + line.network + "|" + line.label + "|" + destination
}

/**
 * Choix des lignes d'un arrêt favori. On retient les lignes décochées plutôt que les lignes cochées :
 * une ligne encore inconnue au moment du choix (service de nuit, nouvelle desserte) reste donc affichée.
 */
object LineChoices {
    fun of(departure: Departure): LineChoice = LineChoice(departure.line, departure.destination)

    /** Les départs à garder, une fois retirées les lignes décochées. */
    fun visible(departures: List<Departure>, hidden: Collection<LineChoice>): List<Departure> {
        if (hidden.isEmpty()) return departures
        val keys = hidden.mapTo(HashSet()) { it.key }
        return departures.filterNot { of(it).key in keys }
    }

    /**
     * Tout ce qu'on peut proposer de cocher : les lignes vues dans les prochains départs,
     * plus celles déjà décochées (pour pouvoir les recocher même si elles ne passent pas en ce moment).
     */
    fun available(departures: List<Departure>, hidden: Collection<LineChoice>): List<LineChoice> =
        (departures.map(::of) + hidden)
            .distinctBy { it.key }
            .sortedWith(
                compareBy<LineChoice> { it.line.label.toIntOrNull() ?: Int.MAX_VALUE }
                    .thenBy { it.line.label }
                    .thenBy { it.destination },
            )
}
