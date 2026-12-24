// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry

import io.github.auborddulit.dirtyhurry.model.Formats
import io.github.auborddulit.dirtyhurry.model.GeoPoint
import io.github.auborddulit.dirtyhurry.motis.Polyline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime

/** Heures, durées, distances et décodage des tracés. */
class FormatsTest {
    @Test
    fun `la commune n'est ecrite que si le nom de l'arret ne la dit pas deja`() {
        assertEquals("Montpellier", Formats.communeToShow("Gare Sud de France", "Montpellier"))
        assertEquals("Fuilla", Formats.communeToShow("Villefranche - Vernet-les-Bains", "Fuilla"))
        assertEquals(null, Formats.communeToShow("LE VIGAN - Gaujac", "Le Vigan"))
        assertEquals(null, Formats.communeToShow("Montpellier Sud de France", "Montpellier"))
        assertEquals(null, Formats.communeToShow("SAINT-GÉLY-DU-FESC - Mairie", "Saint-Gély-du-Fesc"))
        assertEquals(null, Formats.communeToShow("Gare Sud de France", null))
        assertEquals(null, Formats.communeToShow("Gare Sud de France", " "))
    }

    private fun epoch(iso: String) = Instant.parse(iso).epochSecond

    @Test
    fun `les heures sont affichees a l'heure d'Occitanie, hiver comme ete`() {
        assertEquals("06:20", Formats.hourMinute(epoch("2026-12-14T05:20:00Z")))
        assertEquals("07:20", Formats.hourMinute(epoch("2026-07-14T05:20:00Z")))
    }

    @Test
    fun `une heure choisie a l'ecran est convertie pour le serveur`() {
        assertEquals(epoch("2026-12-14T16:30:00Z"), Formats.epochSeconds(LocalDateTime.of(2026, 12, 14, 17, 30)))
    }

    @Test
    fun `aujourd'hui et demain sont comptes a l'heure locale`() {
        val now = epoch("2026-12-13T22:30:00Z") // 23:30 à Montpellier
        assertEquals(0, Formats.dayOffset(epoch("2026-12-13T22:45:00Z"), now))
        assertEquals(1, Formats.dayOffset(epoch("2026-12-13T23:15:00Z"), now)) // 00:15 le lendemain
        assertEquals(1, Formats.dayOffset(epoch("2026-12-14T05:12:00Z"), now))
    }

    @Test
    fun `les durees sont separees en heures et minutes`() {
        assertEquals(2 to 17, Formats.hoursAndMinutes(8220))
        assertEquals(0 to 8, Formats.hoursAndMinutes(480))
        assertEquals(1 to 0, Formats.hoursAndMinutes(3600))
        assertEquals(0 to 0, Formats.hoursAndMinutes(-5))
    }

    @Test
    fun `la distance entre deux points est juste a quelques metres pres`() {
        val mairie = GeoPoint(43.935547, 3.708544)
        val meters = Formats.distanceMeters(mairie, GeoPoint(43.936626, 3.708544))
        assertTrue("≈ 120 m, obtenu $meters", meters in 115..125)
        assertEquals(0, Formats.distanceMeters(mairie, mairie))
    }

    @Test
    fun `l'approche est estimee a pied puis a velo`() {
        assertEquals(Formats.Approach(byBike = false, minutes = 2), Formats.approach(120))
        assertEquals(Formats.Approach(byBike = false, minutes = 8), Formats.approach(600))
        assertEquals(Formats.Approach(byBike = true, minutes = 8), Formats.approach(2100))
        assertEquals(1, Formats.approach(10).minutes)
    }

    @Test
    fun `les distances sont arrondies pour l'affichage`() {
        assertEquals(Formats.DisplayDistance(false, 120.0), Formats.displayDistance(123))
        assertEquals(Formats.DisplayDistance(true, 2.1), Formats.displayDistance(2130))
        assertFalse(Formats.displayDistance(999).kilometers)
    }

    @Test
    fun `un trace compresse est decode`() {
        // Exemple de référence de la documentation du format (précision 5).
        val points = Polyline.decode("_p~iF~ps|U_ulLnnqC_mqNvxq`@", 5)
        assertEquals(3, points.size)
        assertEquals(38.5, points[0].lat, 1e-9)
        assertEquals(-120.2, points[0].lon, 1e-9)
        assertEquals(40.7, points[1].lat, 1e-9)
        assertEquals(-120.95, points[1].lon, 1e-9)
        assertEquals(43.252, points[2].lat, 1e-9)
        assertEquals(-126.453, points[2].lon, 1e-9)
    }

    @Test
    fun `un trace vide ou tronque ne fait pas planter`() {
        assertTrue(Polyline.decode("", 6).isEmpty())
        assertEquals(1, Polyline.decode("_p~iF~ps|U_ulL", 5).size)
    }
}
