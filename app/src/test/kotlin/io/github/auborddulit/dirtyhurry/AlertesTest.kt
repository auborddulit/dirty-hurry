// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry

import io.github.auborddulit.dirtyhurry.model.Delays
import io.github.auborddulit.dirtyhurry.model.GeoPoint
import io.github.auborddulit.dirtyhurry.model.Itinerary
import io.github.auborddulit.dirtyhurry.model.Leg
import io.github.auborddulit.dirtyhurry.model.RealtimeStatus
import io.github.auborddulit.dirtyhurry.model.StatusKind
import io.github.auborddulit.dirtyhurry.model.VehicleKind
import io.github.auborddulit.dirtyhurry.notifications.DelayCheck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

/** Quel départ suivre, alerter ou non (ticket n° 29), avec des heures fictives. */
class AlertesTest {
    private fun heure(hour: Int, minute: Int, day: Int = 14): Long =
        LocalDateTime.of(2026, 12, day, hour, minute).atZone(ZoneId.of("Europe/Paris")).toEpochSecond()

    private fun late(minutes: Int) = RealtimeStatus(StatusKind.LATE, minutes)
    private val cancelled = RealtimeStatus(StatusKind.CANCELLED)

    /** Le car prévu à 8:00, tel qu'on le voit à un moment donné. */
    private fun car(actual: Long, status: RealtimeStatus) =
        DelayCheck.departureCandidate("car", heure(8, 0), actual, status, "car")

    private fun alerts(candidate: DelayCheck.Candidate<String>, now: Long) =
        DelayCheck.decide(listOf(candidate), emptyMap(), now).alerts.size

    @Test
    fun `un retard qui grandit apres l'heure prevue donne une alerte`() {
        assertEquals("3 minutes à 7:50 : rien", 0, alerts(car(heure(8, 3), late(3)), heure(7, 50)))
        assertEquals("25 minutes à 8:05", 1, alerts(car(heure(8, 25), late(25)), heure(8, 5)))
        assertEquals("toujours pas passé", 1, alerts(car(heure(8, 25), late(25)), heure(8, 25)))
        assertEquals("passé", 0, alerts(car(heure(8, 25), late(25)), heure(8, 27)))
        assertEquals("plus d'une heure avant", 0, alerts(car(heure(8, 25), late(25)), heure(6, 59)))
    }

    @Test
    fun `une suppression est signalee jusqu'a 30 minutes apres l'heure prevue`() {
        assertEquals(1, alerts(car(heure(8, 0), cancelled), heure(8, 5)))
        assertEquals(1, alerts(car(heure(8, 0), cancelled), heure(8, 30)))
        assertEquals(0, alerts(car(heure(8, 0), cancelled), heure(8, 31)))
        // Annoncé à 8:45 puis supprimé : on attendait encore le car.
        assertEquals(1, alerts(car(heure(8, 45), cancelled), heure(8, 40)))
    }

    @Test
    fun `moins d'une minute de retard est a l'heure, et l'alerte part a 5 minutes pleines`() {
        val prevu = heure(8, 0)
        assertEquals(RealtimeStatus(StatusKind.ON_TIME), Delays.status(true, false, prevu + 30, prevu))
        assertEquals(RealtimeStatus(StatusKind.ON_TIME), Delays.status(true, false, prevu + 59, prevu))
        assertEquals(late(1), Delays.status(true, false, prevu + 60, prevu))
        assertFalse(Delays.shouldNotify(null, Delays.status(true, false, prevu + 299, prevu)))
        assertTrue(Delays.shouldNotify(null, Delays.status(true, false, prevu + 300, prevu)))
    }

    private fun trajet(depart: Long, arrivee: Long): Itinerary {
        val leg = Leg(
            kind = VehicleKind.COACH, line = null, fromName = "A", toName = "B",
            from = GeoPoint(0.0, 0.0), to = GeoPoint(0.0, 0.0),
            start = depart, scheduledStart = depart, end = arrivee, scheduledEnd = arrivee,
            headsign = "", status = null, path = emptyList(), alerts = emptyList(), distanceMeters = null,
        )
        return Itinerary("t", depart, arrivee, 0, listOf(leg))
    }

    @Test
    fun `un trajet qui part juste apres minuit est surveille des la veille au soir`() {
        val saved = trajet(heure(0, 20, day = 15), heure(1, 10, day = 15))
        assertFalse(DelayCheck.isTripToCheck(saved, heure(23, 19)))
        assertTrue(DelayCheck.isTripToCheck(saved, heure(23, 20)))
        val candidate = DelayCheck.tripCandidate("trip", saved, saved, late(12), "trajet")
        assertEquals(1, alerts(candidate, heure(23, 30)))
    }

    @Test
    fun `un trajet court tres en retard est encore surveille apres son arrivee prevue`() {
        val saved = trajet(heure(8, 0), heure(8, 10))
        val fresh = saved.copy(end = heure(8, 35))
        assertTrue(DelayCheck.isTripToCheck(saved, heure(8, 20)))
        assertEquals(1, alerts(DelayCheck.tripCandidate("trip", saved, fresh, late(25), "trajet"), heure(8, 20)))
        assertEquals("arrivé", 0, alerts(DelayCheck.tripCandidate("trip", saved, fresh, late(25), "trajet"), heure(8, 36)))
        assertEquals("supprimé", 1, alerts(DelayCheck.tripCandidate("trip", saved, saved, cancelled, "trajet"), heure(8, 20)))
        assertFalse(DelayCheck.isTripToCheck(saved, heure(9, 11)))
    }
}
