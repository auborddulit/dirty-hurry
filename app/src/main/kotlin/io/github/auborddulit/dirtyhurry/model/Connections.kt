// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.model

/**
 * Une correspondance serrée. [legIndex] : rang, dans la liste donnée, de l'étape où l'on monte ; [stopName] : son
 * arrêt de montée ; [minutes] : minutes entières entre l'arrivée d'un véhicule et le départ du suivant.
 * [compromised] : avec les heures connues, le suivant part avant qu'on soit arrivé.
 */
data class TightConnection(val legIndex: Int, val stopName: String, val minutes: Int, val compromised: Boolean)

object Connections {

    /** En dessous de ce délai, une correspondance est « courte ». */
    private const val SHORT_SECONDS = 10 * 60L

    /**
     * Les correspondances courtes ou compromises d'un trajet. Les heures des étapes sont les heures réelles quand le
     * temps réel existe, sinon les heures prévues. Un véhicule supprimé a déjà sa propre alerte : il est ignoré.
     */
    fun tight(legs: List<Leg>): List<TightConnection> =
        legs.withIndex().filter { it.value.isTransit }.zipWithNext().mapNotNull { (from, to) ->
            val previous = from.value
            val next = to.value
            val cancelled = previous.status?.kind == StatusKind.CANCELLED || next.status?.kind == StatusKind.CANCELLED
            val gap = next.start - previous.end
            if (next.stayOnBoard || cancelled || gap >= SHORT_SECONDS) {
                null
            } else {
                TightConnection(to.index, next.fromName, Math.floorDiv(gap, 60L).toInt(), compromised = gap < 0)
            }
        }
}
