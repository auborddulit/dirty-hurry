// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.model

import java.net.URLEncoder

/**
 * Billet demandé à The French Tchou : `tchou://billet?date=…&de=…&a=…&heure=…`.
 * Ce format est convenu avec l'autre application (ticket n° 14). Elle ne renvoie rien.
 */
object TicketLinks {
    /** Identifiant de The French Tchou : le lien n'est envoyé qu'à elle. */
    const val PACKAGE = "io.github.auborddulit.tchou"
    const val PREFIX = "tchou://billet"

    /** [departure] : heure de départ prévue, écrite à l'heure de Paris. [from], [to] : les gares, telles qu'affichées. */
    fun uri(departure: Long, from: String, to: String): String =
        "$PREFIX?date=${Formats.localDate(departure)}&de=${encode(from)}&a=${encode(to)}&heure=${Formats.hourMinute(departure)}"

    /**
     * Les liens à proposer dans le détail, par rang d'étape : un par train. Quand on reste à bord d'un train qui change
     * de numéro, le billet couvre le tout : un seul lien, sur la première étape, jusqu'à la dernière gare de descente.
     * L'heure est la prévue, même si le train a du retard.
     */
    fun forLegs(legs: List<Leg>): Map<Int, String> {
        fun continues(index: Int): Boolean {
            val leg = legs.getOrNull(index) ?: return false
            return leg.kind == VehicleKind.TRAIN && leg.stayOnBoard && legs.getOrNull(index - 1)?.kind == VehicleKind.TRAIN
        }
        return legs.indices
            .filter { legs[it].kind == VehicleKind.TRAIN && !continues(it) }
            .associateWith { first ->
                var last = first
                while (continues(last + 1)) last++
                uri(legs[first].scheduledStart, legs[first].fromName, legs[last].toName)
            }
    }

    /** Une espace s'écrit `%20`, pas `+` : tous les lecteurs de liens la comprennent. */
    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")
}
