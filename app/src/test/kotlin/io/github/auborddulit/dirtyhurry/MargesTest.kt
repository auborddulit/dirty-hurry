// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry

import io.github.auborddulit.dirtyhurry.model.GeoPoint
import io.github.auborddulit.dirtyhurry.model.Itinerary
import io.github.auborddulit.dirtyhurry.model.Leg
import io.github.auborddulit.dirtyhurry.model.Line
import io.github.auborddulit.dirtyhurry.model.PlannedTrip
import io.github.auborddulit.dirtyhurry.model.RealtimeStatus
import io.github.auborddulit.dirtyhurry.model.StatusKind
import io.github.auborddulit.dirtyhurry.model.TransferComfort
import io.github.auborddulit.dirtyhurry.model.TransferMargins
import io.github.auborddulit.dirtyhurry.model.TripSignature
import io.github.auborddulit.dirtyhurry.model.VehicleKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/** Marges aux correspondances : le calcul seul. Données inventées, heures en minutes. */
class MargesTest {
    private val points = mutableMapOf<String, GeoPoint>()
    private fun point(name: String) = points.getOrPut(name) { GeoPoint(43.0 + points.size, 3.0) }

    private fun etape(kind: VehicleKind, from: String, to: String, start: Int, end: Int, cancelled: Boolean = false): Leg {
        val transit = kind != VehicleKind.WALK
        return Leg(
            kind = kind,
            line = if (transit) Line(kind, "L", "Réseau") else null,
            fromName = from, toName = to, from = point(from), to = point(to),
            start = start * 60L, scheduledStart = start * 60L, end = end * 60L, scheduledEnd = end * 60L,
            headsign = to,
            status = if (transit) RealtimeStatus(if (cancelled) StatusKind.CANCELLED else StatusKind.THEORETICAL) else null,
            path = emptyList(), alerts = emptyList(), distanceMeters = null,
            tripId = if (transit) "$kind-$from-$start" else null,
        )
    }

    private fun tram(start: Int, end: Int, cancelled: Boolean = false) = etape(VehicleKind.TRAM, "Ecole", "Gare tram", start, end, cancelled)
    private fun marche(start: Int, end: Int) = etape(VehicleKind.WALK, "Gare tram", "Gare", start, end)
    private fun train(start: Int, end: Int) = etape(VehicleKind.TRAIN, "Gare", "Nimes", start, end)
    private fun trajet(vararg legs: Leg) =
        Itinerary("origine", legs.first().start, legs.last().end, legs.count { it.isTransit } - 1, legs.toList())

    /** Le cas de Saint-Roch : 3 minutes entre le tram et le TGV, et trois trams plus tôt. */
    private val saintRoch = PlannedTrip(
        trajet(tram(92, 106), marche(106, 109), train(109, 135)),
        mapOf(0 to listOf(
            listOf(tram(84, 98), marche(98, 100)),
            listOf(tram(76, 90), marche(90, 92)),
            listOf(tram(67, 82), marche(82, 84)),
        )),
    )

    private fun ajuster(trip: PlannedTrip, comfort: TransferComfort, earliest: Int = 0) =
        TransferMargins.adjust(trip, comfort, earliest * 60L)

    private fun departs(itinerary: Itinerary) = itinerary.legs.filter { it.isTransit }.map { (it.start / 60).toInt() }

    @Test
    fun `la marge voulue depend du vehicule qu'on va prendre`() {
        fun minutes(from: VehicleKind, to: VehicleKind) = TransferComfort.entries.map { TransferMargins.wantedMinutes(from, to, it) }
        assertEquals(listOf(3, 3, 5), minutes(VehicleKind.TRAIN, VehicleKind.TRAM))
        assertEquals(listOf(3, 3, 5), minutes(VehicleKind.TRAM, VehicleKind.BUS))
        assertEquals(listOf(3, 5, 10), minutes(VehicleKind.TRAIN, VehicleKind.COACH))
        assertEquals(listOf(5, 8, 12), minutes(VehicleKind.TRAIN, VehicleKind.TRAIN))
        assertEquals(listOf(5, 10, 15), minutes(VehicleKind.TRAM, VehicleKind.TRAIN))
    }

    @Test
    fun `un tram plus tot donne la marge, pour le meme train`() {
        val normal = ajuster(saintRoch, TransferComfort.NORMAL)
        assertEquals(listOf(84, 109), departs(normal))
        assertEquals(84 * 60L, normal.start)
        assertEquals(135 * 60L, normal.end)
        assertEquals(1, normal.transfers)
        assertNotEquals("origine", normal.id)
        // Tranquille veut 15 minutes : encore un tram plus tôt.
        assertEquals(listOf(76, 109), departs(ajuster(saintRoch, TransferComfort.RELAXED)))
        // Serrée en veut 5 : 3 ne suffisent pas non plus.
        assertEquals(listOf(84, 109), departs(ajuster(saintRoch, TransferComfort.TIGHT)))
    }

    @Test
    fun `une marge deja suffisante ne change rien`() {
        val trip = PlannedTrip(trajet(tram(80, 94), marche(94, 97), train(109, 135)), saintRoch.alternatives)
        assertSame(trip.itinerary, ajuster(trip, TransferComfort.NORMAL))
    }

    @Test
    fun `jamais un tram deja parti, le trajet reste alors propose tel quel`() {
        assertSame(saintRoch.itinerary, ajuster(saintRoch, TransferComfort.NORMAL, earliest = 85))
    }

    @Test
    fun `pas plus de vingt minutes d'avance`() {
        val cars = PlannedTrip(
            trajet(etape(VehicleKind.COACH, "Ganges", "Gare", 60, 120), train(126, 150)),
            mapOf(0 to listOf(listOf(etape(VehicleKind.COACH, "Ganges", "Gare", 0, 60)))),
        )
        assertSame(cars.itinerary, ajuster(cars, TransferComfort.NORMAL))
    }

    @Test
    fun `un passage supprime n'est pas choisi`() {
        val trip = saintRoch.copy(alternatives = mapOf(0 to listOf(
            listOf(tram(84, 98, cancelled = true), marche(98, 100)),
            listOf(tram(76, 90), marche(90, 92)),
        )))
        assertEquals(listOf(76, 109), departs(ajuster(trip, TransferComfort.NORMAL)))
    }

    @Test
    fun `le dernier vehicule ne change jamais, on n'arrive pas plus tard`() {
        val trip = saintRoch.copy(alternatives = mapOf(2 to listOf(listOf(train(140, 166)))))
        assertSame(trip.itinerary, ajuster(trip, TransferComfort.NORMAL))
    }

    private fun bus(start: Int) = etape(VehicleKind.BUS, "Maison", "Ecole", start, start + 10)

    @Test
    fun `avancer une etape n'ecourte pas la correspondance d'avant`() {
        // Bus 70-80, tram 92-106, train 109. Le tram de 84 garde 4 minutes après le bus : c'est assez.
        val large = PlannedTrip(trajet(bus(70), tram(92, 106), marche(106, 109), train(109, 135)), mapOf(1 to saintRoch.alternatives.getValue(0)))
        assertEquals(listOf(70, 84, 109), departs(ajuster(large, TransferComfort.NORMAL)))

        // Bus 78-88 : le tram de 84 est manqué. Il faut aussi le bus de 68.
        val serre = PlannedTrip(
            trajet(bus(78), tram(92, 106), marche(106, 109), train(109, 135)),
            mapOf(0 to listOf(listOf(bus(68))), 1 to saintRoch.alternatives.getValue(0)),
        )
        assertEquals(listOf(68, 84, 109), departs(ajuster(serre, TransferComfort.NORMAL)))
    }

    @Test
    fun `on ne separe pas deux etapes faites a bord du meme vehicule`() {
        val suite = etape(VehicleKind.TRAM, "Gare tram", "Port", 106, 120).copy(stayOnBoard = true)
        val trip = PlannedTrip(trajet(tram(92, 106), suite), saintRoch.alternatives)
        assertSame(trip.itinerary, ajuster(trip, TransferComfort.RELAXED))
    }

    @Test
    fun `un trajet recompose est retrouve a la mise a jour, avec ses vehicules`() {
        val choisi = ajuster(saintRoch, TransferComfort.NORMAL)
        // À la mise à jour, le serveur propose de nouveau le dernier tram.
        val retrouve = TransferMargins.rebuild(saintRoch, choisi)!!
        assertEquals(TripSignature.of(choisi), TripSignature.of(retrouve))
        assertEquals(choisi, retrouve)
        assertSame(saintRoch.itinerary, TransferMargins.rebuild(saintRoch, saintRoch.itinerary))
        assertNull(TransferMargins.rebuild(saintRoch.copy(alternatives = emptyMap()), choisi))
    }
}
