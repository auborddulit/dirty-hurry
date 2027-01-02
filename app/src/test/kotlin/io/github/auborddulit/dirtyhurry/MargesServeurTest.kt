// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry

import io.github.auborddulit.dirtyhurry.data.FavoriteTrips
import io.github.auborddulit.dirtyhurry.model.Connections
import io.github.auborddulit.dirtyhurry.model.Formats
import io.github.auborddulit.dirtyhurry.model.Itinerary
import io.github.auborddulit.dirtyhurry.model.ModeFilter
import io.github.auborddulit.dirtyhurry.model.Place
import io.github.auborddulit.dirtyhurry.model.PlanRequest
import io.github.auborddulit.dirtyhurry.model.TransferComfort
import io.github.auborddulit.dirtyhurry.model.TripSignature
import io.github.auborddulit.dirtyhurry.motis.MotisClient
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant

/**
 * Marges aux correspondances, avec une réponse du serveur : Saint-Éloi → Nîmes par la gare Saint-Roch, demandée à
 * Transitous le 2 janvier 2027 et réduite aux champs lus par l'app.
 */
class MargesServeurTest {
    private val server = MockWebServer()
    private lateinit var client: MotisClient
    private val saintEloi = Place("Saint-Éloi", "saint_eloi", 43.626987, 3.86562)
    private val nimes = Place("Nîmes Centre", "nimes", 43.832313, 4.365872)

    /** La veille du trajet : aucun tram n'est encore parti. */
    private var now = Instant.parse("2027-01-03T12:00:00Z").epochSecond

    @Before
    fun setUp() {
        server.start()
        client = MotisClient(userAgent = "DirtyHurry/test", baseUrl = server.url("/").toString(), clock = { now })
    }

    @After
    fun tearDown() = server.shutdown()

    private fun demande(comfort: TransferComfort?, via: Place? = null, arriveBy: Boolean = false, heure: String = "2027-01-04T07:00:00Z") =
        PlanRequest(saintEloi, nimes, Instant.parse(heure).epochSecond, arriveBy, ModeFilter.ALL_TRANSIT, via, comfort)

    private fun chercher(request: PlanRequest): Itinerary {
        server.enqueue(MockResponse().setBody(javaClass.getResource("/motis/plan_saint_eloi_nimes_passages.json")!!.readText()))
        return runBlocking { client.plan(request) }.itineraries.single()
    }

    private fun heures(itinerary: Itinerary) = itinerary.legs.filter { it.isTransit }.map { Formats.hourMinute(it.start) }

    @Test
    fun `a Saint-Roch, le tram d'avant laisse 11 minutes pour le meme TGV`() {
        val trajet = chercher(demande(TransferComfort.NORMAL))
        val url = server.takeRequest().requestUrl!!
        assertEquals("3", url.queryParameter("minTransferTime"))
        assertEquals("4", url.queryParameter("numLegAlternatives"))
        assertEquals(listOf("08:24", "08:49"), heures(trajet))
        assertEquals("09:15", Formats.hourMinute(trajet.end))
        assertEquals("6202", trajet.legs.last().trainNumber)
        assertTrue(Connections.tight(trajet.legs).isEmpty())
    }

    @Test
    fun `sans marge demandee, le trajet et la demande ne changent pas`() {
        val trajet = chercher(demande(null))
        val url = server.takeRequest().requestUrl!!
        assertNull(url.queryParameter("minTransferTime"))
        assertNull(url.queryParameter("numLegAlternatives"))
        assertEquals(listOf("08:32", "08:49"), heures(trajet))
    }

    @Test
    fun `le depart n'est avance ni avant l'heure demandee, ni avant maintenant`() {
        assertEquals(listOf("08:32", "08:49"), heures(chercher(demande(TransferComfort.NORMAL, heure = "2027-01-04T07:28:00Z"))))
        now = Instant.parse("2027-01-04T07:28:00Z").epochSecond
        val arriver = demande(TransferComfort.NORMAL, arriveBy = true, heure = "2027-01-04T08:30:00Z")
        val trajet = chercher(arriver)
        assertEquals(listOf("08:32", "08:49"), heures(trajet))
        // Il reste proposé, avec son étiquette « Correspondance courte ».
        assertEquals(3, Connections.tight(trajet.legs).single().minutes)
    }

    @Test
    fun `avec une etape imposee, aucun passage n'est remplace`() {
        val trajet = chercher(demande(TransferComfort.NORMAL, via = Place("Comédie", "comedie", 43.608, 3.879)))
        val url = server.takeRequest().requestUrl!!
        assertEquals("3", url.queryParameter("minTransferTime"))
        assertNull(url.queryParameter("numLegAlternatives"))
        assertEquals(listOf("08:32", "08:49"), heures(trajet))
    }

    @Test
    fun `un favori dont le tram a ete avance est retrouve a la mise a jour`() {
        val request = demande(TransferComfort.NORMAL)
        val choisi = chercher(request)
        server.takeRequest()
        val favori = FavoriteTrips.create(request, choisi, longWalk = false, communes = emptyMap(), updatedAt = now)!!
        server.enqueue(MockResponse().setBody(javaClass.getResource("/motis/plan_saint_eloi_nimes_passages.json")!!.readText()))
        val retrouve = runBlocking { FavoriteTrips.findAgain(client, favori) }
        assertNotNull("Le favori ne doit pas passer pour « plus proposé »", retrouve)
        assertEquals(TripSignature.of(choisi), TripSignature.of(retrouve!!))
        val url = server.takeRequest().requestUrl!!
        // Sans minimum : un retard qui raccourcit la correspondance ne doit pas faire disparaître le trajet.
        assertNull(url.queryParameter("minTransferTime"))
        assertEquals("6", url.queryParameter("numLegAlternatives"))
    }
}
