// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry

import io.github.auborddulit.dirtyhurry.model.Formats
import io.github.auborddulit.dirtyhurry.model.Place
import io.github.auborddulit.dirtyhurry.model.SearchLink
import io.github.auborddulit.dirtyhurry.model.SearchLinks
import io.github.auborddulit.dirtyhurry.model.StationCandidate
import io.github.auborddulit.dirtyhurry.motis.MotisClient
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

/** Lien envoyé par The French Tchou : lecture, puis choix de la gare parmi les arrêts du serveur. */
class SearchLinkTest {

    /** Jour fixe pour lire les liens : leurs dates restent ainsi à moins d'un an, quel que soit le jour de l'essai. */
    private val today = LocalDate.of(2026, 12, 17)

    private fun parse(uri: String?) = SearchLinks.parse(uri, today)

    @Test
    fun `sens arriver, la gare et l'heure sont lues`() {
        assertEquals(
            SearchLink(from = null, to = "Montpellier Saint-Roch", LocalDateTime.of(2026, 12, 20, 8, 2), arriveBy = true),
            parse("dirtyhurry://itineraire?gare=Montpellier%20Saint-Roch&heure=2026-12-20T08:02&sens=arriver"),
        )
    }

    @Test
    fun `sens partir, avec des plus pour les espaces et des accents`() {
        assertEquals(
            SearchLink(from = "Béziers Gare", to = null, LocalDateTime.of(2026, 12, 20, 18, 45), arriveBy = false),
            parse("dirtyhurry://itineraire?sens=partir&heure=2026-12-20T18%3A45&gare=B%C3%A9ziers+Gare"),
        )
    }

    @Test
    fun `deux gares, depart et arrivee`() {
        assertEquals(
            SearchLink("Toulouse Matabiau", "Montpellier Saint-Roch", LocalDateTime.of(2026, 12, 20, 8, 12), arriveBy = false),
            parse("dirtyhurry://itineraire?de=Toulouse%20Matabiau&a=Montpellier%20Saint-Roch&heure=2026-12-20T08:12&sens=partir"),
        )
        // « arriver » reste accepté avec deux gares.
        assertEquals(
            SearchLink("Sète", "Narbonne", LocalDateTime.of(2026, 12, 20, 8, 12), arriveBy = true),
            parse("dirtyhurry://itineraire?a=Narbonne&de=S%C3%A8te&heure=2026-12-20T08:12&sens=arriver"),
        )
    }

    @Test
    fun `l'ancien lien padpermi se lit comme le nouveau`() {
        assertEquals("dirtyhurry", SearchLinks.SCHEME)
        listOf(
            "gare=Montpellier%20Saint-Roch&heure=2026-12-20T08:02&sens=arriver",
            "gare=B%C3%A9ziers+Gare&heure=2026-12-20T18%3A45&sens=partir",
            "de=Toulouse%20Matabiau&a=Montpellier%20Saint-Roch&heure=2026-12-20T08:12&sens=partir",
        ).forEach { params ->
            val nouveau = parse("dirtyhurry://itineraire?$params")
            assertNotNull(params, nouveau)
            assertEquals(params, nouveau, parse("padpermi://itineraire?$params"))
        }
        assertNull(parse("padpermi://autre?gare=Narbonne&heure=2026-12-20T08:02&sens=partir"))
        assertNull(parse("padpermi://itineraire?gare=Narbonne&heure=demain&sens=partir"))
    }

    @Test
    fun `un lien incomplet ou illisible ne donne rien`() {
        listOf(
            "dirtyhurry://itineraire?de=Narbonne&heure=2026-12-20T08:02&sens=partir",
            "dirtyhurry://itineraire?a=Narbonne&heure=2026-12-20T08:02&sens=partir",
            "dirtyhurry://itineraire?de=Narbonne&a=&heure=2026-12-20T08:02&sens=partir",
            "dirtyhurry://itineraire?de=Narbonne&a=S%C3%A8te&heure=2026-12-20T08:02",
            "dirtyhurry://itineraire?de=Narbonne&gare=S%C3%A8te&heure=2026-12-20T08:02&sens=partir",
            null,
            "",
            "dirtyhurry://itineraire",
            "dirtyhurry://itineraire?gare=Narbonne&heure=2026-12-20T08:02",
            "dirtyhurry://itineraire?heure=2026-12-20T08:02&sens=partir",
            "dirtyhurry://itineraire?gare=&heure=2026-12-20T08:02&sens=partir",
            "dirtyhurry://itineraire?gare=Narbonne&sens=partir",
            "dirtyhurry://itineraire?gare=Narbonne&heure=demain&sens=partir",
            "dirtyhurry://itineraire?gare=Narbonne&heure=2026-13-40T08:02&sens=partir",
            "dirtyhurry://itineraire?gare=Narbonne&heure=2026-12-20T08:02&sens=voler",
            "dirtyhurry://itineraire?gare=%E0%A4%A&heure=2026-12-20T08:02&sens=partir",
            "dirtyhurry://itineraire?gare=${"a".repeat(200)}&heure=2026-12-20T08:02&sens=partir",
            "dirtyhurry://autre?gare=Narbonne&heure=2026-12-20T08:02&sens=partir",
            "https://itineraire?gare=Narbonne&heure=2026-12-20T08:02&sens=partir",
        ).forEach { assertNull(it, parse(it)) }
    }

    @Test
    fun `une annee absurde rend le lien illisible`() {
        listOf("%2B999999999-01-01T00:00", "9999-01-01T00:00", "0001-01-01T00:00", "-0001-01-01T00:00").forEach { heure ->
            val uri = "dirtyhurry://itineraire?gare=Narbonne&heure=$heure&sens=partir"
            assertNull(uri, SearchLinks.parse(uri))
            assertNull(uri, parse(uri))
        }
    }

    @Test
    fun `une heure d'hier ou de dans six mois est acceptee`() {
        val now = LocalDateTime.now(Formats.ZONE).withSecond(0).withNano(0)
        listOf(now.minusDays(1), now.plusMonths(6)).forEach { heure ->
            assertEquals(
                SearchLink("Narbonne", null, heure, arriveBy = false),
                SearchLinks.parse("dirtyhurry://itineraire?gare=Narbonne&heure=$heure&sens=partir"),
            )
        }
    }

    @Test
    fun `la date doit rester a un an au plus d'aujourd'hui`() {
        fun at(day: LocalDate) = parse("dirtyhurry://itineraire?gare=Narbonne&heure=${day}T08:00&sens=partir")
        assertEquals(LocalDate.of(2025, 12, 17), at(LocalDate.of(2025, 12, 17))?.dateTime?.toLocalDate())
        assertEquals(LocalDate.of(2027, 12, 17), at(LocalDate.of(2027, 12, 17))?.dateTime?.toLocalDate())
        assertNull(at(LocalDate.of(2025, 12, 16)))
        assertNull(at(LocalDate.of(2027, 12, 18)))
    }

    @Test
    fun `deux fois la meme gare, ecrite differemment, ne garde que le depart`() {
        assertEquals(
            SearchLink("Sète", null, LocalDateTime.of(2026, 12, 20, 8, 12), arriveBy = false),
            parse("dirtyhurry://itineraire?de=S%C3%A8te&a=SETE&heure=2026-12-20T08:12&sens=partir"),
        )
        assertEquals(
            SearchLink("St-Pierre", null, LocalDateTime.of(2026, 12, 20, 8, 12), arriveBy = true),
            parse("dirtyhurry://itineraire?de=St-Pierre&a=saint%20pierre&heure=2026-12-20T08:12&sens=arriver"),
        )
    }

    @Test
    fun `les noms sont compares sans majuscules, accents, tirets ni abreviation de saint`() {
        assertEquals("montpellier saint roch", SearchLinks.normalize("MONTPELLIER St-Roch"))
        assertEquals(SearchLinks.normalize("Nîmes Centre"), SearchLinks.normalize("nimes  centre"))
        assertEquals("sainte cecile", SearchLinks.normalize("Ste Cécile"))
    }

    private fun candidates(file: String, name: String): List<StationCandidate> {
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody(javaClass.getResource("/motis/$file")!!.readText()))
        server.start()
        return try {
            runBlocking { MotisClient(userAgent = "DirtyHurry/test", baseUrl = server.url("/").toString()).stationCandidates(name) }.also {
                val url = server.takeRequest().requestUrl!!
                assertEquals("/api/v1/geocode", url.encodedPath)
                assertEquals(name, url.queryParameter("text"))
                assertEquals("STOP", url.queryParameter("type"))
            }
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `la gare ecrite comme sur le billet est retrouvee, pas l'arret de car devant elle`() {
        val candidates = candidates("geocode_gare_montpellier_st_roch.json", "Montpellier St Roch")
        // Le serveur place l'arrêt de car « MONTPELLIER - Gare St Roch » en premier.
        assertEquals("MONTPELLIER - Gare St Roch", candidates.first().place.name)
        assertEquals("Montpellier Saint-Roch", SearchLinks.obvious("Montpellier St Roch", candidates)?.name)
    }

    @Test
    fun `parmi des homonymes, seul l'arret ou passent des trains est retenu`() {
        val candidates = candidates("geocode_gare_narbonne.json", "Narbonne")
        assertEquals(4, candidates.count { it.place.name == "Narbonne" })
        val station = SearchLinks.obvious("Narbonne", candidates)
        assertEquals("Narbonne", station?.name)
        assertEquals("Narbonne", station?.area)
    }

    @Test
    fun `sans nom identique, rien n'est choisi`() {
        assertNull(SearchLinks.obvious("Gare de Nîmes", candidates("geocode_gare_nimes.json", "Gare de Nîmes")))
    }

    @Test
    fun `deux gares differentes de meme nom ne sont pas departagees`() {
        val one = StationCandidate(Place("Saint-Pierre", "a", 43.0, 3.0), rail = true)
        val far = StationCandidate(Place("Saint Pierre", "b", 45.0, 1.0), rail = true)
        val twin = StationCandidate(Place("St Pierre", "c", 43.001, 3.001), rail = true)
        assertNull(SearchLinks.obvious("St Pierre", listOf(one, far)))
        assertEquals("a", SearchLinks.obvious("St Pierre", listOf(one, twin))?.id)
        assertNull(SearchLinks.obvious("St Pierre", listOf(one.copy(rail = false))))
    }
}
