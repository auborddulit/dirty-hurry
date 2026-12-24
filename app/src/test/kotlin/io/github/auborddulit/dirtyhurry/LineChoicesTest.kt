// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry

import io.github.auborddulit.dirtyhurry.model.Departure
import io.github.auborddulit.dirtyhurry.model.Line
import io.github.auborddulit.dirtyhurry.model.LineChoice
import io.github.auborddulit.dirtyhurry.model.LineChoices
import io.github.auborddulit.dirtyhurry.model.RealtimeStatus
import io.github.auborddulit.dirtyhurry.model.StatusKind
import io.github.auborddulit.dirtyhurry.model.VehicleKind
import org.junit.Assert.assertEquals
import org.junit.Test

class LineChoicesTest {
    private val car608 = Line(VehicleKind.COACH, "608", "liO")
    private val bus12 = Line(VehicleKind.BUS, "12", "TaM")
    private val ter = Line(VehicleKind.TRAIN, "TER", "SNCF")

    private fun departure(line: Line, destination: String, time: Long) = Departure(
        tripId = "$destination-$time", time = time, scheduledTime = time, line = line,
        destination = destination, status = RealtimeStatus(StatusKind.ON_TIME, 0),
    )

    private val board = listOf(
        departure(car608, "Le Vigan", 100),
        departure(car608, "Ganges", 200),
        departure(bus12, "Gare", 300),
        departure(car608, "Le Vigan", 400),
    )

    @Test
    fun `sans choix, tous les départs restent`() {
        assertEquals(board, LineChoices.visible(board, emptyList()))
    }

    @Test
    fun `une direction décochée disparaît, l'autre direction de la même ligne reste`() {
        val visible = LineChoices.visible(board, listOf(LineChoice(car608, "Le Vigan")))
        assertEquals(listOf("Ganges", "Gare"), visible.map { it.destination })
    }

    @Test
    fun `deux lignes de même numéro sur deux réseaux ne se confondent pas`() {
        val autre = Line(VehicleKind.BUS, "12", "Autre réseau")
        val departs = board + departure(autre, "Gare", 500)
        val visible = LineChoices.visible(departs, listOf(LineChoice(bus12, "Gare")))
        assertEquals(listOf(100L, 200L, 400L, 500L), visible.map { it.time })
    }

    @Test
    fun `la liste proposée est sans doublon, triée par numéro, et garde les lignes décochées absentes`() {
        val nuit = LineChoice(ter, "Nîmes")
        val choices = LineChoices.available(board, listOf(nuit, LineChoice(car608, "Ganges")))
        assertEquals(
            listOf("12 Gare", "608 Ganges", "608 Le Vigan", "TER Nîmes"),
            choices.map { it.line.label + " " + it.destination },
        )
    }
}
