// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry

import io.github.auborddulit.dirtyhurry.model.CalendarEvent
import io.github.auborddulit.dirtyhurry.model.CalendarFile
import io.github.auborddulit.dirtyhurry.model.Changelog
import io.github.auborddulit.dirtyhurry.model.Formats
import io.github.auborddulit.dirtyhurry.model.GeoPoint
import io.github.auborddulit.dirtyhurry.model.Itinerary
import io.github.auborddulit.dirtyhurry.model.Leg
import io.github.auborddulit.dirtyhurry.model.Line
import io.github.auborddulit.dirtyhurry.model.StopPass
import io.github.auborddulit.dirtyhurry.model.TripLabel
import io.github.auborddulit.dirtyhurry.model.TripLabels
import io.github.auborddulit.dirtyhurry.model.TripPreference
import io.github.auborddulit.dirtyhurry.model.TripProgress
import io.github.auborddulit.dirtyhurry.model.VehicleKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Calculs faits sur le téléphone : étiquettes des trajets, position sur le trajet, fichier calendrier, journal. */
class CalculsTrajetTest {
    private fun leg(kind: VehicleKind, start: Long, end: Long, from: GeoPoint = GeoPoint(43.0, 3.0), to: GeoPoint = GeoPoint(43.0, 3.1)) = Leg(
        kind = kind, line = if (kind == VehicleKind.WALK) null else Line(kind, "608"), fromName = "A", toName = "B",
        from = from, to = to, start = start, scheduledStart = start, end = end, scheduledEnd = end, headsign = "B",
        status = null, path = emptyList(), alerts = emptyList(), distanceMeters = null,
    )

    private fun trajet(id: String, start: Long, minutes: Int, transfers: Int, walkMinutes: Int): Itinerary {
        val walkEnd = start + walkMinutes * 60L
        val end = start + minutes * 60L
        return Itinerary(id, start, end, transfers, listOf(leg(VehicleKind.WALK, start, walkEnd), leg(VehicleKind.COACH, walkEnd, end)))
    }

    // ----- Étiquettes

    @Test
    fun `chaque etiquette va au meilleur trajet, et le premier l'emporte a egalite`() {
        val list = listOf(
            trajet("a", 0, minutes = 120, transfers = 2, walkMinutes = 5),
            trajet("b", 600, minutes = 90, transfers = 2, walkMinutes = 20),
            trajet("c", 1200, minutes = 90, transfers = 0, walkMinutes = 5),
        )
        val labels = TripLabels.labels(list)
        assertEquals(listOf(TripPreference.LEAST_WALKING), labels["a"])
        assertEquals(listOf(TripPreference.FASTEST), labels["b"])
        assertEquals(listOf(TripPreference.FEWEST_TRANSFERS), labels["c"])
        assertEquals("b", TripLabels.preferred(list, TripPreference.FASTEST))
        assertEquals("c", TripLabels.preferred(list, TripPreference.FEWEST_TRANSFERS))
        assertEquals("a", TripLabels.preferred(list, TripPreference.LEAST_WALKING))
    }

    @Test
    fun `pas d'etiquette quand tous les trajets se valent ou qu'il n'y en a qu'un`() {
        val same = listOf(trajet("a", 0, 60, 1, 5), trajet("b", 600, 60, 1, 5))
        assertTrue(TripLabels.labels(same).isEmpty())
        assertTrue(TripLabels.labels(same.take(1)).isEmpty())
        // Il y a quand même un trajet mis en avant : le premier.
        assertEquals("a", TripLabels.preferred(same, TripPreference.FASTEST))
        assertNull(TripLabels.preferred(emptyList(), TripPreference.FASTEST))
    }

    @Test
    fun `le trajet conseille porte toujours l'etiquette de la preference, en premier, meme a egalite`() {
        val list = listOf(
            trajet("a", 0, minutes = 120, transfers = 2, walkMinutes = 5),
            trajet("b", 600, minutes = 90, transfers = 2, walkMinutes = 20),
            trajet("c", 1200, minutes = 90, transfers = 0, walkMinutes = 5),
        )
        // « c » est conseillé pour le moins de correspondances, et garde son étiquette pleine.
        val cards = TripLabels.forCards(list, TripPreference.FEWEST_TRANSFERS)
        assertEquals(listOf(TripLabel(TripPreference.FEWEST_TRANSFERS, recommended = true)), cards["c"])
        assertEquals(listOf(TripLabel(TripPreference.FASTEST, recommended = false)), cards["b"])
        assertEquals(listOf(TripLabel(TripPreference.LEAST_WALKING, recommended = false)), cards["a"])
        // Le plus rapide est conseillé : son étiquette passe en premier, pleine ; les autres trajets n'en ont pas de pleine.
        val fastest = TripLabels.forCards(list, TripPreference.FASTEST)
        assertEquals(TripLabel(TripPreference.FASTEST, recommended = true), fastest["b"]!!.first())
        assertEquals(1, fastest.values.flatten().count { it.recommended })

        // À égalité, ou seul dans la liste, le trajet conseillé (le premier) a quand même son étiquette.
        val same = listOf(trajet("a", 0, 60, 1, 5), trajet("b", 600, 60, 1, 5))
        assertEquals(mapOf("a" to listOf(TripLabel(TripPreference.FASTEST, recommended = true))), TripLabels.forCards(same, TripPreference.FASTEST))
        assertEquals(
            mapOf("a" to listOf(TripLabel(TripPreference.LEAST_WALKING, recommended = true))),
            TripLabels.forCards(same.take(1), TripPreference.LEAST_WALKING),
        )
        assertTrue(TripLabels.forCards(emptyList(), TripPreference.FASTEST).isEmpty())
    }

    // ----- Position sur le trajet

    private val car = Leg(
        kind = VehicleKind.COACH, line = Line(VehicleKind.COACH, "608"), fromName = "Ganges", toName = "Le Vigan",
        from = GeoPoint(43.93, 3.70), to = GeoPoint(43.93, 3.60), start = 0, scheduledStart = 0, end = 1800, scheduledEnd = 1800,
        headsign = "Le Vigan", status = null,
        path = listOf(GeoPoint(43.93, 3.70), GeoPoint(43.93, 3.65), GeoPoint(43.93, 3.60)),
        alerts = emptyList(), distanceMeters = null,
        intermediateStops = listOf(StopPass("Pont d'Hérault", 900, GeoPoint(43.93, 3.65))),
    )
    private val marche = leg(VehicleKind.WALK, 1800, 2100, from = GeoPoint(43.93, 3.60), to = GeoPoint(43.94, 3.60))

    @Test
    fun `la position est placee sur la bonne etape, apres le dernier arret depasse`() {
        val avant = TripProgress.locate(listOf(car, marche), GeoPoint(43.9302, 3.68))!!
        assertEquals(0, avant.legIndex)
        assertEquals("Ganges", avant.afterStop)
        assertNull(avant.atStop)
        assertTrue(avant.fraction > 0.15f && avant.fraction < 0.25f)

        val apres = TripProgress.locate(listOf(car, marche), GeoPoint(43.9298, 3.63))!!
        assertEquals("Pont d'Hérault", apres.afterStop)
        assertTrue(apres.fraction > 0.65f && apres.fraction < 0.75f)

        val aLArret = TripProgress.locate(listOf(car, marche), GeoPoint(43.9301, 3.6501))!!
        assertEquals("Pont d'Hérault", aLArret.atStop)

        val aPied = TripProgress.locate(listOf(car, marche), GeoPoint(43.936, 3.6001))!!
        assertEquals(1, aPied.legIndex)
    }

    @Test
    fun `loin du trace, aucune position n'est affichee`() {
        assertNull(TripProgress.locate(listOf(car, marche), GeoPoint(43.95, 3.65)))
        assertNull(TripProgress.locate(emptyList(), GeoPoint(43.93, 3.65)))
    }

    @Test
    fun `le suivi ne vaut qu'autour des heures du trajet`() {
        val trajet = Itinerary("x", 10_000, 12_000, 0, listOf(car))
        assertFalse(TripProgress.isOngoing(trajet, 10_000 - 31 * 60))
        assertTrue(TripProgress.isOngoing(trajet, 10_000 - 29 * 60))
        assertTrue(TripProgress.isOngoing(trajet, 12_000 + 9 * 60))
        assertFalse(TripProgress.isOngoing(trajet, 12_000 + 11 * 60))
    }

    // ----- Fichier calendrier

    @Test
    fun `le fichier calendrier porte un rendez-vous par vehicule`() {
        val start = Formats.epochSeconds(java.time.LocalDateTime.of(2026, 12, 14, 12, 5))
        val file = CalendarFile.build(
            listOf(
                CalendarEvent("a@dirtyhurry", start, start + 47 * 60, "Train TER · Villefranche → Perpignan", "Villefranche (Voie 2)", "Ton voyage\nDurée : 5 h 39"),
                CalendarEvent("b@dirtyhurry", start + 3900, start + 13_800, "Car 140 · Nîmes → Ganges; Mairie, centre", "Nîmes", ""),
            ),
            createdAt = start - 3600,
        )
        assertTrue(file.startsWith("BEGIN:VCALENDAR\r\nVERSION:2.0\r\n"))
        assertTrue(file.endsWith("END:VCALENDAR\r\n"))
        assertEquals(2, Regex("BEGIN:VEVENT").findAll(file).count())
        // 12:05 à Paris en décembre, c'est 11:05 en temps universel.
        assertTrue(file.contains("DTSTART:20261214T110500Z\r\n"))
        assertTrue(file.contains("DTEND:20261214T115200Z\r\n"))
        assertTrue(file.contains("DESCRIPTION:Ton voyage\\nDurée : 5 h 39\r\n"))
        assertTrue(file.contains("Ganges\\; Mairie\\, centre"))
        assertTrue(file.contains("TRANSP:TRANSPARENT"))
        assertFalse("Pas de description vide", file.contains("DESCRIPTION:\r\n"))
    }

    @Test
    fun `les longues lignes du fichier calendrier sont repliees a 75 octets`() {
        val folded = CalendarFile.fold("SUMMARY:" + "é".repeat(100))
        val lines = folded.split("\r\n")
        assertTrue(lines.size > 2)
        assertTrue(lines.all { it.toByteArray(Charsets.UTF_8).size <= 75 })
        assertTrue(lines.drop(1).all { it.startsWith(" ") })
        assertEquals("SUMMARY:" + "é".repeat(100), lines.first() + lines.drop(1).joinToString("") { it.drop(1) })
    }

    // ----- Départs « dans 5 min »

    @Test
    fun `les minutes restantes ne sont donnees qu'a moins d'une heure`() {
        assertEquals(4, Formats.minutesUntil(1000 + 4 * 60 + 59, 1000))
        assertEquals(59, Formats.minutesUntil(1000 + 3599, 1000))
        assertNull(Formats.minutesUntil(1000 + 3600, 1000))
        assertEquals(0, Formats.minutesUntil(1000 - 30, 1000))
        assertNull(Formats.minutesUntil(1000 - 120, 1000))
    }

    // ----- Journal des changements

    @Test
    fun `le journal du depot se lit dans les deux langues`() {
        val text = java.io.File("../CHANGELOG.md").readText()
        val fr = Changelog.parse(text, french = true)
        val en = Changelog.parse(text, french = false)
        assertEquals(fr.size, en.size)
        assertTrue(fr.size >= 2)
        // Les versions vont de la plus récente à la plus ancienne ; seule la partie « À venir », si elle existe, n'a pas de numéro.
        assertTrue(fr.drop(1).all { it.version != null })
        val first = fr.last()
        assertEquals("0.1", first.version)
        assertEquals("2026-12-14", first.date)
        assertEquals("Première version de Padpermi.", first.intro)
        assertEquals("First version of Padpermi.", en.last().intro)
        assertTrue(first.items.any { it.startsWith("Mes favoris") })
        assertTrue(en.last().items.any { it.startsWith("My favourites") })
        assertEquals(fr.map { it.items.size }, en.map { it.items.size })
        assertNotNull(fr.first().items.firstOrNull())
    }
}
