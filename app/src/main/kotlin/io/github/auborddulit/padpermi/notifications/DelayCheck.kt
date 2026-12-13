// Padpermi — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.padpermi.notifications

import io.github.auborddulit.padpermi.data.NotifiedEntry
import io.github.auborddulit.padpermi.model.Delays
import io.github.auborddulit.padpermi.model.RealtimeStatus

/** Décide quelles alertes envoyer. Sans dépendance à Android, pour être testé. */
object DelayCheck {
    /** On ne surveille que les départs de l'heure à venir. */
    const val WINDOW_SECONDS = 3600L
    private const val KEEP_SECONDS = 24 * 3600L
    private const val MINUTES_PER_DAY = 24 * 60

    /** Un passage ou un trajet surveillé, avec sa clé stable et son état actuel. */
    data class Candidate<T>(val key: String, val departure: Long, val status: RealtimeStatus, val payload: T)

    data class Decision<T>(val alerts: List<Candidate<T>>, val remembered: Map<String, NotifiedEntry>)

    /**
     * Garde les candidats qui partent dans l'heure et dont l'état mérite une alerte
     * (retard d'au moins 5 minutes ou suppression), une seule fois par changement.
     */
    fun <T> decide(candidates: List<Candidate<T>>, previous: Map<String, NotifiedEntry>, now: Long): Decision<T> {
        val remembered = previous.filterValues { now - it.at < KEEP_SECONDS }.toMutableMap()
        val alerts = ArrayList<Candidate<T>>()
        for (candidate in candidates) {
            if (candidate.departure < now - 60 || candidate.departure > now + WINDOW_SECONDS) continue
            if (Delays.shouldNotify(remembered[candidate.key]?.status, candidate.status)) {
                alerts += candidate
                remembered[candidate.key] = NotifiedEntry(candidate.status, now)
            }
        }
        return Decision(alerts, remembered)
    }

    /**
     * Un trajet favori est surveillé pendant l'heure qui précède son départ habituel.
     * Les deux heures sont en minutes depuis minuit ; le passage de minuit est géré.
     */
    fun isInTripWindow(usualDepartureMinutes: Int, nowMinutes: Int): Boolean {
        val until = ((usualDepartureMinutes - nowMinutes) % MINUTES_PER_DAY + MINUTES_PER_DAY) % MINUTES_PER_DAY
        return until <= 60
    }
}
