// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry

import io.github.auborddulit.dirtyhurry.data.NotifiedEntry
import io.github.auborddulit.dirtyhurry.model.Delays
import io.github.auborddulit.dirtyhurry.model.GeoPoint
import io.github.auborddulit.dirtyhurry.model.Leg
import io.github.auborddulit.dirtyhurry.model.Line
import io.github.auborddulit.dirtyhurry.model.RealtimeStatus
import io.github.auborddulit.dirtyhurry.model.StatusKind
import io.github.auborddulit.dirtyhurry.model.VehicleKind
import io.github.auborddulit.dirtyhurry.notifications.DelayCheck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Calcul des retards et règles d'envoi des notifications. */
class DelaysTest {
    private val t0 = 1_800_000_000L

    private fun leg(kind: VehicleKind, label: String, status: RealtimeStatus?) = Leg(
        kind = kind, line = if (status != null) Line(kind, label) else null,
        fromName = "A", toName = "B", from = GeoPoint(0.0, 0.0), to = GeoPoint(0.0, 0.0),
        start = t0, scheduledStart = t0, end = t0 + 600, scheduledEnd = t0 + 600,
        headsign = "", status = status, path = emptyList(), alerts = emptyList(), distanceMeters = null,
    )

    @Test
    fun `le retard se compte en minutes pleines`() {
        assertEquals(0, Delays.delayMinutes(t0, t0))
        assertEquals(6, Delays.delayMinutes(t0 + 360, t0))
        assertEquals(3, Delays.delayMinutes(t0 + 230, t0))
        assertEquals(0, Delays.delayMinutes(t0 + 30, t0))
        assertEquals(0, Delays.delayMinutes(t0 + 59, t0))
        assertEquals(1, Delays.delayMinutes(t0 + 60, t0))
        assertEquals(4, Delays.delayMinutes(t0 + 299, t0))
        assertEquals(5, Delays.delayMinutes(t0 + 300, t0))
        assertEquals(-2, Delays.delayMinutes(t0 - 120, t0))
    }

    @Test
    fun `un passage avec temps reel et sans retard est a l'heure`() {
        assertEquals(RealtimeStatus(StatusKind.ON_TIME), Delays.status(true, false, t0, t0))
    }

    @Test
    fun `un passage en avance est affiche a l'heure`() {
        assertEquals(RealtimeStatus(StatusKind.ON_TIME), Delays.status(true, false, t0 - 120, t0))
    }

    @Test
    fun `un passage en retard porte son nombre de minutes`() {
        assertEquals(RealtimeStatus(StatusKind.LATE, 6), Delays.status(true, false, t0 + 360, t0))
        assertEquals(RealtimeStatus(StatusKind.LATE, 1), Delays.status(true, false, t0 + 60, t0))
    }

    @Test
    fun `un passage sans temps reel est theorique meme si les heures different`() {
        assertEquals(RealtimeStatus(StatusKind.THEORETICAL), Delays.status(false, false, t0, t0))
        assertEquals(RealtimeStatus(StatusKind.THEORETICAL), Delays.status(false, false, t0 + 300, t0))
    }

    @Test
    fun `une suppression l'emporte sur tout le reste`() {
        assertEquals(RealtimeStatus(StatusKind.CANCELLED), Delays.status(true, true, t0 + 360, t0))
        assertEquals(RealtimeStatus(StatusKind.CANCELLED), Delays.status(false, true, t0, t0))
    }

    @Test
    fun `l'etat d'un trajet nomme la ligne la plus en retard`() {
        val status = Delays.itineraryStatus(
            listOf(
                leg(VehicleKind.WALK, "", null),
                leg(VehicleKind.TRAM, "1", RealtimeStatus(StatusKind.LATE, 2)),
                leg(VehicleKind.COACH, "608", RealtimeStatus(StatusKind.LATE, 4)),
            ),
        )
        assertEquals(StatusKind.LATE, status.kind)
        assertEquals(4, status.delayMinutes)
        assertEquals("608", status.line!!.label)
    }

    @Test
    fun `un trajet avec une etape supprimee est supprime`() {
        val status = Delays.itineraryStatus(
            listOf(
                leg(VehicleKind.TRAM, "1", RealtimeStatus(StatusKind.LATE, 9)),
                leg(VehicleKind.COACH, "608", RealtimeStatus(StatusKind.CANCELLED)),
            ),
        )
        assertEquals(StatusKind.CANCELLED, status.kind)
        assertEquals("608", status.line!!.label)
    }

    @Test
    fun `un trajet sans aucun temps reel est theorique, sinon a l'heure`() {
        val theoretical = RealtimeStatus(StatusKind.THEORETICAL)
        val onTime = RealtimeStatus(StatusKind.ON_TIME)
        assertEquals(
            StatusKind.THEORETICAL,
            Delays.itineraryStatus(listOf(leg(VehicleKind.TRAM, "1", theoretical), leg(VehicleKind.COACH, "608", theoretical))).kind,
        )
        assertEquals(
            StatusKind.ON_TIME,
            Delays.itineraryStatus(listOf(leg(VehicleKind.TRAM, "1", onTime), leg(VehicleKind.COACH, "608", theoretical))).kind,
        )
        assertNull(Delays.itineraryStatus(listOf(leg(VehicleKind.WALK, "", null))).line)
    }

    @Test
    fun `on previent a partir de 5 minutes de retard, pas avant`() {
        assertFalse(Delays.shouldNotify(null, RealtimeStatus(StatusKind.LATE, 4)))
        assertTrue(Delays.shouldNotify(null, RealtimeStatus(StatusKind.LATE, 5)))
        assertFalse(Delays.shouldNotify(null, RealtimeStatus(StatusKind.ON_TIME)))
        assertFalse(Delays.shouldNotify(null, RealtimeStatus(StatusKind.THEORETICAL)))
    }

    @Test
    fun `on ne previent qu'une fois par changement`() {
        val six = RealtimeStatus(StatusKind.LATE, 6)
        assertFalse(Delays.shouldNotify(six, six))
        assertFalse(Delays.shouldNotify(six, RealtimeStatus(StatusKind.LATE, 8)))
        assertTrue(Delays.shouldNotify(six, RealtimeStatus(StatusKind.LATE, 11)))
        assertTrue(Delays.shouldNotify(six, RealtimeStatus(StatusKind.CANCELLED)))
        assertFalse(Delays.shouldNotify(RealtimeStatus(StatusKind.CANCELLED), RealtimeStatus(StatusKind.CANCELLED)))
    }

    @Test
    fun `la verification en arriere-plan n'alerte que pour l'heure a venir et retient ce qu'elle a dit`() {
        val soonLate = DelayCheck.Candidate("a", t0 + 900, RealtimeStatus(StatusKind.LATE, 7), "car en retard")
        val soonSmall = DelayCheck.Candidate("b", t0 + 900, RealtimeStatus(StatusKind.LATE, 3), "petit retard")
        val farLate = DelayCheck.Candidate("c", t0 + 7200, RealtimeStatus(StatusKind.LATE, 20), "trop loin")
        val cancelled = DelayCheck.Candidate("d", t0 + 1800, RealtimeStatus(StatusKind.CANCELLED), "supprimé")

        val first = DelayCheck.decide(listOf(soonLate, soonSmall, farLate, cancelled), emptyMap(), t0)
        assertEquals(listOf("car en retard", "supprimé"), first.alerts.map { it.payload })

        val second = DelayCheck.decide(listOf(soonLate, soonSmall, farLate, cancelled), first.remembered, t0 + 900)
        assertTrue("Rien de nouveau : aucune alerte", second.alerts.isEmpty())

        val worse = soonLate.copy(status = RealtimeStatus(StatusKind.LATE, 13))
        assertEquals(1, DelayCheck.decide(listOf(worse), first.remembered, t0 + 900).alerts.size)
    }

    @Test
    fun `les anciennes alertes sont oubliees apres un jour`() {
        val old = mapOf("a" to NotifiedEntry(RealtimeStatus(StatusKind.LATE, 7), t0 - 2 * 24 * 3600))
        assertTrue(DelayCheck.decide(emptyList<DelayCheck.Candidate<String>>(), old, t0).remembered.isEmpty())
    }

    @Test
    fun `un trajet favori est surveille le jour prevu seulement, d'une heure avant le depart jusqu'a l'arrivee`() {
        val day = 24 * 3600L
        val departure = t0 + 17 * 3600 + 52 * 60
        val arrival = departure + 73 * 60
        assertTrue(DelayCheck.isInTripWindow(departure, arrival, departure - 3600))
        assertTrue(DelayCheck.isInTripWindow(departure, arrival, departure - 1200))
        assertTrue(DelayCheck.isInTripWindow(departure, arrival, departure))
        assertTrue("pendant le trajet", DelayCheck.isInTripWindow(departure, arrival, departure + 1800))
        assertTrue(DelayCheck.isInTripWindow(departure, arrival, arrival))
        assertFalse(DelayCheck.isInTripWindow(departure, arrival, departure - 3601))
        assertFalse("après l'arrivée", DelayCheck.isInTripWindow(departure, arrival, arrival + 1))
        // Plus d'heure habituelle : à la même heure, la veille et le lendemain, rien n'est surveillé.
        assertFalse("la veille", DelayCheck.isInTripWindow(departure, arrival, departure - day - 1200))
        assertFalse("le lendemain", DelayCheck.isInTripWindow(departure, arrival, departure + day - 1200))
        // Départ à 00:20 : la surveillance commence la veille à 23:20, avec la date.
        val midnight = t0 + day + 20 * 60
        assertTrue(DelayCheck.isInTripWindow(midnight, midnight + 3600, midnight - 50 * 60))
        assertFalse(DelayCheck.isInTripWindow(midnight, midnight + 3600, midnight - 61 * 60))
    }

    @Test
    fun `l'alerte d'un trajet favori peut partir jusqu'a son arrivee`() {
        val departure = t0 + 3600
        val trip = DelayCheck.Candidate(
            "trip|a", departure, RealtimeStatus(StatusKind.LATE, 8), "trajet",
            windowStart = departure - 3600, windowEnd = departure + 2 * 3600,
        )
        assertTrue("trop tôt", DelayCheck.decide(listOf(trip), emptyMap(), departure - 3700).alerts.isEmpty())
        assertEquals("en route", 1, DelayCheck.decide(listOf(trip), emptyMap(), departure + 1800).alerts.size)
        assertTrue("arrivé", DelayCheck.decide(listOf(trip), emptyMap(), departure + 2 * 3600 + 1).alerts.isEmpty())
    }
}
