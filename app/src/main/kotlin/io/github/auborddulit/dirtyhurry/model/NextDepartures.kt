// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.model

/** Un départ suivant de la même ligne, entre les deux mêmes arrêts. Heures en secondes depuis 1970 (UTC). */
data class NextDeparture(
    val tripId: String?,
    val start: Long,
    val scheduledStart: Long,
    /** Arrivée à l'arrêt de descente. */
    val end: Long,
    val status: RealtimeStatus,
)

/** Choisit les départs suivants d'une étape et dit s'ils laissent le temps d'attraper la suite. Tout se calcule sur le téléphone. */
object NextDepartures {
    private const val NIGHT_SECONDS = 6 * 3600L

    /**
     * Parmi des trajets directs entre les deux arrêts de [leg], garde les [count] premiers départs après celui du trajet,
     * sur la même ligne. On s'arrête à la fin de la journée (ou six heures plus tard, pour les départs de nuit).
     */
    fun pick(leg: Leg, candidates: List<Itinerary>, count: Int = 2): List<NextDeparture> = candidates
        .mapNotNull { itinerary -> itinerary.legs.filter { it.isTransit }.singleOrNull() }
        .filter { other ->
            val sameLine = if (leg.routeId != null && other.routeId != null) leg.routeId == other.routeId else leg.line == other.line
            val sameDay = Formats.localDate(other.scheduledStart) == Formats.localDate(leg.scheduledStart) ||
                other.scheduledStart - leg.scheduledStart <= NIGHT_SECONDS
            sameLine && sameDay && other.scheduledStart > leg.scheduledStart && (other.tripId == null || other.tripId != leg.tripId)
        }
        .sortedBy { it.scheduledStart }
        .distinctBy { it.tripId ?: it.scheduledStart.toString() }
        .take(count)
        .map { NextDeparture(it.tripId, it.start, it.scheduledStart, it.end, it.status ?: RealtimeStatus(StatusKind.THEORETICAL)) }

    /**
     * Vrai si, en prenant [departure] à la place de l'étape [index], on arrive trop tard pour le véhicule suivant du trajet.
     * Les marches entre les deux gardent leur durée. Sans véhicule ensuite, rien n'est manqué.
     */
    fun missesNext(legs: List<Leg>, index: Int, departure: NextDeparture): Boolean {
        val next = (index + 1 until legs.size).firstOrNull { legs[it].isTransit } ?: return false
        val between = (index + 1 until next).sumOf { legs[it].durationSeconds }
        return departure.end + between > legs[next].start
    }
}
