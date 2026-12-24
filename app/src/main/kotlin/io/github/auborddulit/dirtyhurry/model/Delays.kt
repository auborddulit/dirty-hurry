// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.model

/** Règles de calcul du temps réel. Tout l'affichage des retards part d'ici. */
object Delays {

    /** Retard à partir duquel une notification est envoyée. */
    const val NOTIFY_THRESHOLD_MINUTES = 5

    /**
     * Retard en minutes pleines : moins de 60 secondes comptent pour zéro, 4 min 59 pour 4 minutes.
     * Négatif si le véhicule est en avance d'au moins une minute.
     */
    fun delayMinutes(actual: Long, scheduled: Long): Int =
        ((actual - scheduled) / 60).toInt()

    /**
     * - supprimé : passe avant tout ;
     * - sans temps réel : « Théorique » ;
     * - au moins une minute de retard : « En retard » ;
     * - sinon (à l'heure ou en avance) : « À l'heure ».
     */
    fun status(realTime: Boolean, cancelled: Boolean, actual: Long, scheduled: Long): RealtimeStatus {
        if (cancelled) return RealtimeStatus(StatusKind.CANCELLED)
        if (!realTime) return RealtimeStatus(StatusKind.THEORETICAL)
        val delay = delayMinutes(actual, scheduled)
        return if (delay >= 1) RealtimeStatus(StatusKind.LATE, delay) else RealtimeStatus(StatusKind.ON_TIME)
    }

    /**
     * État d'un trajet entier :
     * une suppression l'emporte, puis le plus gros retard (en nommant la ligne),
     * puis « à l'heure » si au moins une étape a du temps réel, sinon « théorique ».
     */
    fun itineraryStatus(legs: List<Leg>): ItineraryStatus {
        val transit = legs.filter { it.isTransit && it.status != null }
        transit.firstOrNull { it.status!!.kind == StatusKind.CANCELLED }?.let {
            return ItineraryStatus(StatusKind.CANCELLED, line = it.line)
        }
        val worst = transit.filter { it.status!!.kind == StatusKind.LATE }.maxByOrNull { it.status!!.delayMinutes }
        if (worst != null) return ItineraryStatus(StatusKind.LATE, worst.status!!.delayMinutes, worst.line)
        return if (transit.any { it.status!!.kind == StatusKind.ON_TIME }) {
            ItineraryStatus(StatusKind.ON_TIME)
        } else {
            ItineraryStatus(StatusKind.THEORETICAL)
        }
    }

    /**
     * Faut-il prévenir l'utilisateur ? Une seule alerte par changement :
     * à la première suppression, au premier retard d'au moins 5 minutes,
     * puis seulement si le retard s'aggrave encore d'au moins 5 minutes.
     */
    fun shouldNotify(previous: RealtimeStatus?, current: RealtimeStatus): Boolean = when (current.kind) {
        StatusKind.CANCELLED -> previous?.kind != StatusKind.CANCELLED
        StatusKind.LATE ->
            current.delayMinutes >= NOTIFY_THRESHOLD_MINUTES &&
                (previous == null || previous.kind != StatusKind.LATE ||
                    current.delayMinutes - previous.delayMinutes >= NOTIFY_THRESHOLD_MINUTES)
        else -> false
    }
}
