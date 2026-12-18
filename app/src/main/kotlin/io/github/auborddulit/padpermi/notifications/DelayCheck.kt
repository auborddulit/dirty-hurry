// Padpermi — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.padpermi.notifications

import io.github.auborddulit.padpermi.data.NotifiedEntry
import io.github.auborddulit.padpermi.model.Delays
import io.github.auborddulit.padpermi.model.Itinerary
import io.github.auborddulit.padpermi.model.RealtimeStatus

/** Décide quelles alertes envoyer. Sans dépendance à Android, pour être testé. */
object DelayCheck {
    /** On ne surveille que les départs de l'heure à venir. */
    const val WINDOW_SECONDS = 3600L
    private const val KEEP_SECONDS = 24 * 3600L

    /**
     * Un passage ou un trajet surveillé, avec sa clé stable et son état actuel. Il est surveillé de [windowStart] à
     * [windowEnd] : pour un passage, de l'heure qui précède son départ jusqu'à une minute après.
     */
    data class Candidate<T>(
        val key: String,
        val departure: Long,
        val status: RealtimeStatus,
        val payload: T,
        val windowStart: Long = departure - WINDOW_SECONDS,
        val windowEnd: Long = departure + 60,
    )

    data class Decision<T>(val alerts: List<Candidate<T>>, val remembered: Map<String, NotifiedEntry>)

    /**
     * Garde les candidats dans leur fenêtre de surveillance et dont l'état mérite une alerte
     * (retard d'au moins 5 minutes ou suppression), une seule fois par changement.
     */
    fun <T> decide(candidates: List<Candidate<T>>, previous: Map<String, NotifiedEntry>, now: Long): Decision<T> {
        val remembered = previous.filterValues { now - it.at < KEEP_SECONDS }.toMutableMap()
        val alerts = ArrayList<Candidate<T>>()
        for (candidate in candidates) {
            if (now < candidate.windowStart || now > candidate.windowEnd) continue
            if (Delays.shouldNotify(remembered[candidate.key]?.status, candidate.status)) {
                alerts += candidate
                remembered[candidate.key] = NotifiedEntry(candidate.status, now)
            }
        }
        return Decision(alerts, remembered)
    }

    /**
     * Un trajet favori est surveillé le jour prévu seulement, d'une heure avant son départ jusqu'à son arrivée.
     * Les heures sont en secondes depuis 1970 : elles portent la date, le passage de minuit est donc compris.
     */
    fun isInTripWindow(departure: Long, arrival: Long, now: Long): Boolean =
        now >= departure - WINDOW_SECONDS && now <= arrival

    /** Début et fin de la surveillance d'un trajet : son départ le plus tôt (prévu ou réel), son arrivée la plus tard. */
    fun tripWindow(itinerary: Itinerary): Pair<Long, Long> =
        minOf(itinerary.start, itinerary.scheduledStart) to maxOf(itinerary.end, itinerary.scheduledEnd)
}
