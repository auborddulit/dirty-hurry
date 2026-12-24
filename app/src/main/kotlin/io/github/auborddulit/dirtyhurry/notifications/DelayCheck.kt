// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.notifications

import io.github.auborddulit.dirtyhurry.data.NotifiedEntry
import io.github.auborddulit.dirtyhurry.model.Delays
import io.github.auborddulit.dirtyhurry.model.Itinerary
import io.github.auborddulit.dirtyhurry.model.RealtimeStatus
import io.github.auborddulit.dirtyhurry.model.StatusKind

/** Décide quelles alertes envoyer. Sans dépendance à Android, pour être testé. */
object DelayCheck {
    /** On ne surveille que les départs de l'heure à venir. */
    const val WINDOW_SECONDS = 3600L
    /** Une suppression annoncée après l'heure prévue est encore signalée pendant 30 minutes. */
    const val CANCELLED_GRACE_SECONDS = 30 * 60L
    /**
     * Jusqu'où regarder en avant dans les départs d'un arrêt : un passage très en retard doit rester dans la réponse
     * du serveur, qui classe les départs à leur heure réelle.
     */
    const val LOOK_AHEAD_SECONDS = 2 * 3600L
    /** Un trajet est encore redemandé une heure après son arrivée connue : son retard a pu grandir depuis. */
    const val LATE_MARGIN_SECONDS = 3600L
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
     * Un passage d'un arrêt favori : surveillé à partir d'une heure avant son heure prévue, et tant qu'il n'est pas
     * réellement passé (une minute après son heure réelle). Un véhicule supprimé ne passe jamais : il est signalé
     * jusqu'à 30 minutes après l'heure prévue, ou jusqu'à son dernier retard annoncé s'il est plus tard.
     */
    fun <T> departureCandidate(key: String, scheduled: Long, actual: Long, status: RealtimeStatus, payload: T) =
        Candidate(
            key = key,
            departure = scheduled,
            status = status,
            payload = payload,
            windowStart = scheduled - WINDOW_SECONDS,
            windowEnd = if (status.kind == StatusKind.CANCELLED) {
                maxOf(scheduled + CANCELLED_GRACE_SECONDS, actual + 60)
            } else {
                actual + 60
            },
        )

    /**
     * Un trajet favori : surveillé d'une heure avant son départ jusqu'à son arrivée réelle. [saved] est le trajet
     * enregistré, [fresh] ce que le serveur en dit maintenant. Une suppression reste signalée au moins 30 minutes
     * après le départ prévu, même pour un trajet très court.
     */
    fun <T> tripCandidate(key: String, saved: Itinerary, fresh: Itinerary, status: RealtimeStatus, payload: T): Candidate<T> {
        val (start, end) = tripWindow(saved)
        val (freshStart, freshEnd) = tripWindow(fresh)
        val lastEnd = maxOf(end, freshEnd)
        return Candidate(
            key = key,
            departure = fresh.scheduledStart,
            status = status,
            payload = payload,
            windowStart = minOf(start, freshStart) - WINDOW_SECONDS,
            windowEnd = if (status.kind == StatusKind.CANCELLED) {
                maxOf(lastEnd, saved.scheduledStart + CANCELLED_GRACE_SECONDS)
            } else {
                lastEnd
            },
        )
    }

    /** Faut-il interroger le serveur sur ce trajet enregistré ? Seulement autour de ses heures. */
    fun isTripToCheck(saved: Itinerary, now: Long): Boolean {
        val (start, end) = tripWindow(saved)
        return isInTripWindow(start, end + LATE_MARGIN_SECONDS, now)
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
