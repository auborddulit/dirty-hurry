// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry

import io.github.auborddulit.dirtyhurry.model.NextDepartures
import io.github.auborddulit.dirtyhurry.model.Delays
import io.github.auborddulit.dirtyhurry.model.Formats
import io.github.auborddulit.dirtyhurry.model.GeoPoint
import io.github.auborddulit.dirtyhurry.model.ModeFilter
import io.github.auborddulit.dirtyhurry.model.Place
import io.github.auborddulit.dirtyhurry.model.PlanRequest
import io.github.auborddulit.dirtyhurry.model.StatusKind
import io.github.auborddulit.dirtyhurry.model.VehicleKind
import io.github.auborddulit.dirtyhurry.motis.MotisMapper
import io.github.auborddulit.dirtyhurry.motis.MatchDto
import io.github.auborddulit.dirtyhurry.motis.AreaDto
import io.github.auborddulit.dirtyhurry.motis.MotisClient
import io.github.auborddulit.dirtyhurry.motis.ErrorCause
import io.github.auborddulit.dirtyhurry.motis.MotisException
import io.github.auborddulit.dirtyhurry.motis.errorCause
import okhttp3.Dns
import okhttp3.OkHttpClient
import java.net.InetAddress
import java.net.UnknownHostException
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.time.Instant

/**
 * Lecture des réponses du serveur MOTIS, à partir de réponses réelles de Transitous
 * enregistrées le 13 décembre 2026. Les fichiers « retouche » sont des réponses réelles
 * modifiées à la main pour contenir un retard ou une suppression.
 */
class MotisClientTest {
    private lateinit var server: MockWebServer
    private lateinit var client: MotisClient

    private val allModes = setOf(ModeFilter.TRAIN, ModeFilter.COACH, ModeFilter.URBAN)
    private val sudDeFrance = Place("Montpellier Sud de France", "fr-horaires-sncf_FR::LMO:088d68e0-dfc4-11e9-b6b4-bd729ab025b9:", 43.595146, 3.924009)
    private val leVigan = Place("Le Vigan", null, 43.9919626, 3.6062857, isStop = false)
    private val gangesMairie = Place("GANGES - MAIRIE", "fr-reseau-lio-occitanie_1001233", 43.935547, 3.708544)

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        client = MotisClient(userAgent = "DirtyHurry/test (+https://example.invalid)", baseUrl = server.url("/").toString())
    }

    @After
    fun tearDown() {
        runCatching { server.shutdown() }
    }

    private fun enqueue(file: String) {
        val body = javaClass.getResource("/motis/$file")!!.readText()
        server.enqueue(MockResponse().setBody(body).setHeader("Content-Type", "application/json"))
    }

    private fun epoch(iso: String) = Instant.parse(iso).epochSecond

    @Test
    fun `chercher un arret envoie le bon appel et s'identifie`() = runBlocking {
        enqueue("geocode_ganges_mairie.json")
        val places = client.searchPlaces("Ganges Mairie", stopsOnly = true)

        val request = server.takeRequest()
        assertEquals("/api/v1/geocode", request.requestUrl!!.encodedPath)
        assertEquals("Ganges Mairie", request.requestUrl!!.queryParameter("text"))
        assertEquals("STOP", request.requestUrl!!.queryParameter("type"))
        assertTrue(request.getHeader("User-Agent")!!.startsWith("DirtyHurry/"))

        assertEquals("GANGES - MAIRIE", places.first().name)
        assertEquals("fr-reseau-lio-occitanie_1001233", places.first().id)
        assertTrue(places.first().isStop)
        assertEquals("Ganges", places.first().area)
    }

    @Test
    fun `seuls les lieux de France sont proposes`() = runBlocking {
        enqueue("geocode_avignon.json")
        val places = client.searchPlaces("Avignon", stopsOnly = false)
        // La réponse enregistrée contient aussi un Avignon à Hong Kong et un « Avignon Close » en Angleterre.
        assertEquals(8, places.size)
        assertTrue(places.none { it.name == "Avignon Close" })
        assertEquals("Sans position connue, l'ordre du serveur est gardé", "Avignon", places.first().name)
    }

    @Test
    fun `les suggestions sont classees par proximite sans envoyer la position`() = runBlocking {
        val montpellier = GeoPoint(43.6109, 3.8763)
        val proche = MotisClient(userAgent = "DirtyHurry/test", baseUrl = server.url("/").toString(), near = { montpellier })
        enqueue("geocode_avignon.json")
        val places = proche.searchPlaces("Avignon", stopsOnly = false)

        val url = server.takeRequest().requestUrl!!.toString()
        assertFalse("La position ne part pas au serveur", url.contains("43.6109") || url.contains("3.8763"))
        val distances = places.map { Formats.distanceMeters(montpellier, GeoPoint(it.lat, it.lon)) }
        assertEquals(distances.sorted(), distances)
        assertTrue("Le plus proche est en Provence", distances.first() < 120_000)
    }

    @Test
    fun `la France est reconnue par le niveau pays, pas par un nom de rue`() {
        fun lieu(nom: String, niveau: Double) = MatchDto(areas = listOf(AreaDto(name = nom, adminLevel = niveau)))
        assertTrue(MotisMapper.inCountry(lieu("France", 2.0)))
        assertFalse(MotisMapper.inCountry(lieu("España", 2.0)))
        assertFalse(MotisMapper.inCountry(lieu("France", 10.0)))
        assertFalse(MotisMapper.inCountry(MatchDto()))
    }

    @Test
    fun `un lieu qui n'est pas un arret n'a pas d'identifiant d'arret`() = runBlocking {
        enqueue("geocode_le_vigan.json")
        val place = client.searchPlaces("Le Vigan", stopsOnly = false).first()
        assertEquals("Le Vigan", place.name)
        assertFalse(place.isStop)
        assertNull(place.id)
        assertEquals("Le Vigan", place.area)
    }

    @Test
    fun `les prochains departs de Ganges Mairie sont lus et sans temps reel sont theoriques`() = runBlocking {
        enqueue("stoptimes_ganges_mairie.json")
        val board = client.departures(gangesMairie.id!!, gangesMairie.name)

        assertEquals("/api/v6/stoptimes", server.takeRequest().requestUrl!!.encodedPath)
        assertEquals("GANGES - MAIRIE", board.stopName)
        assertTrue(board.departures.isNotEmpty())
        assertTrue(board.departures.all { it.status.kind == StatusKind.THEORETICAL })
        assertTrue(board.departures.all { it.line.label == "608" && it.line.kind == VehicleKind.COACH })
        assertEquals("06:20", Formats.hourMinute(board.departures.first().time))
        assertEquals("Ganges - Occitanie", board.departures.first().destination)
        assertEquals(board.departures.sortedBy { it.time }, board.departures)
        // Aucun passage en double.
        assertEquals(board.departures.size, board.departures.distinctBy { it.tripId to it.scheduledTime }.size)
    }

    @Test
    fun `retard, suppression et perturbation sont reconnus`() = runBlocking {
        enqueue("stoptimes_retard_suppression_retouche.json")
        val board = client.departures(gangesMairie.id!!, gangesMairie.name)
        val (late, onTime, cancelled, theoretical) = board.departures

        assertEquals(StatusKind.LATE, late.status.kind)
        assertEquals(6, late.status.delayMinutes)
        assertEquals("06:43", Formats.hourMinute(late.time))
        assertEquals("06:37", Formats.hourMinute(late.scheduledTime))
        assertEquals(StatusKind.ON_TIME, onTime.status.kind)
        assertEquals(StatusKind.CANCELLED, cancelled.status.kind)
        assertEquals(StatusKind.THEORETICAL, theoretical.status.kind)
        assertEquals(listOf("Perturbation signalée sur la ligne 608."), board.alerts)
    }

    @Test
    fun `les arrets autour d'une position sont lus`() = runBlocking {
        enqueue("map_stops_ganges.json")
        val stops = client.stopsAround(GeoPoint(43.9355, 3.7085), 0.01)

        val request = server.takeRequest()
        assertEquals("/api/v6/map/stops", request.requestUrl!!.encodedPath)
        assertNotNull(request.requestUrl!!.queryParameter("min"))
        assertNotNull(request.requestUrl!!.queryParameter("max"))
        assertEquals(10, stops.size)
        assertTrue(stops.all { it.id != null && it.name.isNotBlank() })
    }

    @Test
    fun `les lignes d'un arret sont lues`() = runBlocking {
        enqueue("stop_ganges_mairie.json")
        val lines = client.stopLines(gangesMairie.id!!)
        assertEquals("/api/v6/stop", server.takeRequest().requestUrl!!.encodedPath)
        assertEquals(listOf("608"), lines.map { it.label })
        assertEquals(VehicleKind.COACH, lines.single().kind)
    }

    @Test
    fun `Sud de France vers Le Vigan combine reseau urbain et car liO`() = runBlocking {
        enqueue("plan_sud_de_france_le_vigan.json")
        val time = epoch("2026-12-14T07:00:00Z")
        val result = client.plan(PlanRequest(sudDeFrance, leVigan, time, arriveBy = false, modes = allModes))

        val url = server.takeRequest().requestUrl!!
        assertEquals("/api/v6/plan", url.encodedPath)
        assertEquals(sudDeFrance.id, url.queryParameter("fromPlace"))
        assertEquals("43.9919626,3.6062857", url.queryParameter("toPlace"))
        assertEquals("false", url.queryParameter("arriveBy"))
        assertEquals("2026-12-14T07:00:00Z", url.queryParameter("time"))
        assertEquals("WALK", url.queryParameter("directModes"))
        assertFalse("La voiture n'est jamais demandée", url.toString().contains("CAR"))

        assertEquals(2, result.itineraries.size)
        assertNotNull(result.previousCursor)
        assertNotNull(result.nextCursor)

        val first = result.itineraries.first()
        assertEquals(
            listOf(VehicleKind.WALK, VehicleKind.TRAM, VehicleKind.WALK, VehicleKind.COACH, VehicleKind.WALK),
            first.legs.map { it.kind },
        )
        assertEquals(1, first.transfers)
        assertEquals("11:51", Formats.hourMinute(first.start))
        assertEquals("14:05", Formats.hourMinute(first.end))
        assertEquals("1", first.legs[1].line!!.label)
        assertEquals("Mosson", first.legs[1].headsign)
        assertEquals("608", first.legs[3].line!!.label)
        // L'arrivée est une adresse : son nom remplace le « END » du serveur.
        assertEquals("Le Vigan", first.legs.last().toName)
        assertTrue("Le tracé du car est décodé", first.legs[3].path.size > 100)
        val start = first.legs[3].path.first()
        assertEquals(43.635, start.lat, 0.01)
        assertEquals(3.848, start.lon, 0.01)
        assertEquals(StatusKind.THEORETICAL, Delays.itineraryStatus(first.legs).kind)
    }

    @Test
    fun `Villefranche vers Ganges en mode Arriver combine train et car et arrive avant l'heure`() = runBlocking {
        enqueue("plan_villefranche_ganges_arriver.json")
        val villefranche = Place("Villefranche - Vernet-les-Bains", "fr-horaires-sncf_FR::LMU:633a5980-cb0a-11e8-8bfa-f784c1c7c611:", 42.5917, 2.370354)
        val arriveBefore = epoch("2026-12-15T17:00:00Z")
        val result = client.plan(PlanRequest(villefranche, gangesMairie, arriveBefore, arriveBy = true, modes = allModes))

        assertEquals("true", server.takeRequest().requestUrl!!.queryParameter("arriveBy"))
        assertTrue(result.itineraries.isNotEmpty())
        result.itineraries.forEach { itinerary ->
            assertTrue("Arrivée avant l'heure demandée", itinerary.end <= arriveBefore)
            val kinds = itinerary.legs.map { it.kind }
            assertTrue(VehicleKind.TRAIN in kinds)
            assertTrue(VehicleKind.COACH in kinds)
        }
        assertEquals("TER", result.itineraries.first().legs.first().line!!.label)
    }

    @Test
    fun `les arrets intermediaires et la distance a pied d'un trajet sont lus`() = runBlocking {
        enqueue("plan_sud_de_france_le_vigan.json")
        val time = epoch("2026-12-14T07:00:00Z")
        val legs = client.plan(PlanRequest(sudDeFrance, leVigan, time, arriveBy = false, modes = allModes)).itineraries.first().legs

        val tram = legs.first { it.isTransit }
        assertEquals(21, tram.intermediateStops.size)
        assertEquals("Odysseum", tram.intermediateStops.first().name)
        assertEquals(epoch("2026-12-14T10:59:00Z"), tram.intermediateStops.first().time)
        assertEquals("TaM", tram.line?.network)
        assertTrue(tram.intermediateStops.zipWithNext().all { (a, b) -> a.time <= b.time })

        val walk = legs.first()
        assertEquals(310, walk.distanceMeters)
        assertTrue(walk.intermediateStops.isEmpty())
    }

    @Test
    fun `la commune d'un arret est demandee par ses coordonnees`() = runBlocking {
        enqueue("reverse_geocode_gare_sud_de_france.json")
        val commune = client.communeAt(GeoPoint(43.597042, 3.9220638))

        val url = server.takeRequest().requestUrl!!
        assertEquals("/api/v1/reverse-geocode", url.encodedPath)
        assertEquals("43.597042,3.9220638", url.queryParameter("place"))
        assertEquals("Montpellier", commune)
    }

    @Test
    fun `le retard d'un car est porte par le trajet et nomme la ligne`() = runBlocking {
        enqueue("plan_retard_retouche.json")
        val result = client.plan(PlanRequest(sudDeFrance, leVigan, epoch("2026-12-14T07:00:00Z"), false, allModes))
        val itinerary = result.itineraries.single()
        val status = Delays.itineraryStatus(itinerary.legs)

        assertEquals(StatusKind.LATE, status.kind)
        assertEquals(4, status.delayMinutes)
        assertEquals("608", status.line!!.label)
        assertEquals(VehicleKind.COACH, status.line!!.kind)
        assertEquals(StatusKind.ON_TIME, itinerary.legs[1].status!!.kind)
        assertEquals("14:09", Formats.hourMinute(itinerary.end))
        assertEquals("14:05", Formats.hourMinute(itinerary.scheduledEnd))
    }

    @Test
    fun `sans le filtre Car, les trajets en car sont retires`() = runBlocking {
        enqueue("plan_sud_de_france_le_vigan.json")
        // L'arrivée est une adresse et rien ne reste : l'app retente avec une longue marche.
        enqueue("plan_sud_de_france_le_vigan.json")
        val result = client.plan(
            PlanRequest(sudDeFrance, leVigan, epoch("2026-12-14T07:00:00Z"), false, setOf(ModeFilter.TRAIN, ModeFilter.URBAN)),
        )
        val modes = server.takeRequest().requestUrl!!.queryParameter("transitModes")!!
        assertFalse(modes.contains("COACH"))
        assertTrue(result.itineraries.isEmpty())
    }

    @Test
    fun `chaque sorte de train se demande separement`() {
        assertEquals(listOf("HIGHSPEED_RAIL"), MotisMapper.transitModes(setOf(ModeFilter.HIGH_SPEED)))
        assertEquals(listOf("LONG_DISTANCE", "NIGHT_RAIL"), MotisMapper.transitModes(setOf(ModeFilter.INTERCITY)))
        assertEquals(listOf("REGIONAL_RAIL", "SUBURBAN"), MotisMapper.transitModes(setOf(ModeFilter.REGIONAL)))
        assertEquals(listOf("SUBWAY"), MotisMapper.transitModes(setOf(ModeFilter.METRO)))
        assertEquals(listOf("TRAM"), MotisMapper.transitModes(setOf(ModeFilter.TRAM)))
        assertTrue(MotisMapper.transitModes(setOf(ModeFilter.BIKE)).isEmpty())
        val tout = MotisMapper.transitModes(ModeFilter.ALL_TRANSIT)
        assertFalse("La voiture n'est jamais demandée", tout.any { it.contains("CAR") })
        assertTrue(tout.containsAll(listOf("HIGHSPEED_RAIL", "REGIONAL_RAIL", "COACH", "BUS", "TRAM", "SUBWAY")))
    }

    @Test
    fun `les anciens filtres des favoris gardent leur sens`() {
        assertEquals(
            setOf(ModeFilter.HIGH_SPEED, ModeFilter.INTERCITY, ModeFilter.REGIONAL, ModeFilter.METRO, ModeFilter.TRAM, ModeFilter.BUS),
            ModeFilter.normalize(setOf(ModeFilter.TRAIN, ModeFilter.URBAN)),
        )
        assertEquals(
            MotisMapper.transitModes(ModeFilter.TRAINS.toSet()),
            MotisMapper.transitModes(setOf(ModeFilter.TRAIN)),
        )
    }

    @Test
    fun `une adresse sans arret proche relance la recherche avec une longue marche`() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"direct":[],"itineraries":[]}""").setHeader("Content-Type", "application/json"))
        enqueue("plan_sud_de_france_le_vigan.json")
        val result = client.plan(PlanRequest(sudDeFrance, leVigan, epoch("2026-12-14T07:00:00Z"), false, ModeFilter.ALL_TRANSIT))

        val premiere = server.takeRequest().requestUrl!!
        assertEquals(null, premiere.queryParameter("maxPreTransitTime"))
        val seconde = server.takeRequest().requestUrl!!
        assertEquals("3600", seconde.queryParameter("maxPreTransitTime"))
        assertEquals("3600", seconde.queryParameter("maxPostTransitTime"))
        assertEquals("3600", seconde.queryParameter("maxDirectTime"))
        assertEquals("WALK", seconde.queryParameter("directModes"))
        assertTrue(result.longWalk)
        assertEquals(2, result.itineraries.size)
    }

    @Test
    fun `entre deux arrets, pas de seconde recherche`() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"direct":[],"itineraries":[]}""").setHeader("Content-Type", "application/json"))
        val result = client.plan(PlanRequest(sudDeFrance, gangesMairie, 0, false, ModeFilter.ALL_TRANSIT))
        assertEquals(1, server.requestCount)
        assertFalse(result.longWalk)
        assertTrue(result.itineraries.isEmpty())
    }

    @Test
    fun `les pages suivantes gardent la longue marche`() = runBlocking {
        enqueue("plan_sud_de_france_le_vigan.json")
        client.plan(PlanRequest(sudDeFrance, leVigan, 0, false, ModeFilter.ALL_TRANSIT), pageCursor = "suite", longWalk = true)
        val url = server.takeRequest().requestUrl!!
        assertEquals("suite", url.queryParameter("pageCursor"))
        assertEquals("3600", url.queryParameter("maxPreTransitTime"))
    }

    @Test
    fun `le velo n'est demande que si le filtre est coche`() = runBlocking {
        enqueue("plan_sud_de_france_le_vigan.json")
        client.plan(PlanRequest(sudDeFrance, leVigan, 0, false, allModes + ModeFilter.BIKE))
        val url = server.takeRequest().requestUrl!!
        assertEquals("WALK,BIKE", url.queryParameter("directModes"))
        assertEquals("WALK,BIKE", url.queryParameter("preTransitModes"))
    }

    @Test
    fun `le parcours d'un car est lu`() = runBlocking {
        enqueue("trip_608.json")
        val trip = client.trip("20261214_12:45_fr-reseau-lio-occitanie_1005369-1012084")!!
        assertEquals("/api/v6/trip", server.takeRequest().requestUrl!!.encodedPath)
        assertEquals(VehicleKind.COACH, trip.legs.single().kind)
        assertEquals("608", trip.legs.single().line!!.label)
    }

    @Test
    fun `une erreur du serveur est signalee comme telle`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(503))
        try {
            client.departures("x", "x")
            fail("Une erreur était attendue")
        } catch (e: MotisException.Server) {
            assertEquals(503, e.code)
        }
    }

    @Test
    fun `une reponse illisible est signalee comme telle`() = runBlocking {
        server.enqueue(MockResponse().setBody("<html>oups</html>"))
        try {
            client.departures("x", "x")
            fail("Une erreur était attendue")
        } catch (e: MotisException.Format) {
            // attendu
        }
    }

    @Test
    fun `un serveur qui refuse la connexion est signale comme injoignable, pas comme hors connexion`() = runBlocking {
        server.shutdown()
        try {
            client.departures("x", "x")
            fail("Une erreur était attendue")
        } catch (e: MotisException.Unreachable) {
            assertEquals(ErrorCause.SERVER, e.errorCause)
        }
    }

    @Test
    fun `sans reseau, le nom du serveur ne se resout pas, c'est hors connexion`() = runBlocking {
        // Ce que fait Android en mode avion : aucune adresse ne se résout.
        val sansReseau = OkHttpClient.Builder().dns(object : Dns {
            override fun lookup(hostname: String): List<InetAddress> = throw UnknownHostException("Unable to resolve host")
        }).build()
        val offline = MotisClient(userAgent = "DirtyHurry/test", baseUrl = server.url("/").toString(), http = sansReseau)
        try {
            offline.departures("x", "x")
            fail("Une erreur était attendue")
        } catch (e: MotisException.Offline) {
            assertEquals(ErrorCause.OFFLINE, e.errorCause)
        }
    }

    @Test
    fun `une erreur 500 est une erreur de serveur`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(500).setBody("""{"error":"internal"}"""))
        try {
            client.plan(PlanRequest(sudDeFrance, leVigan, 0, false, ModeFilter.ALL_TRANSIT))
            fail("Une erreur était attendue")
        } catch (e: MotisException.Server) {
            assertEquals(500, e.code)
            assertEquals(ErrorCause.SERVER, e.errorCause)
        }
    }

    @Test
    fun `une date hors des horaires du serveur est reconnue (erreur 400 enregistree)`() = runBlocking {
        // Réponse du vrai serveur, le 17 décembre 2026, pour une recherche un an plus tard.
        server.enqueue(
            MockResponse().setResponseCode(400)
                .setBody(javaClass.getResource("/motis/plan_hors_horaires_400.json")!!.readText())
                .setHeader("Content-Type", "application/json"),
        )
        try {
            client.plan(PlanRequest(sudDeFrance, leVigan, epoch("2027-12-17T08:00:00Z"), false, ModeFilter.ALL_TRANSIT))
            fail("Une erreur était attendue")
        } catch (e: MotisException.OutsideTimetable) {
            assertEquals(ErrorCause.NO_TIMETABLE, e.errorCause)
        }
    }

    @Test
    fun `une autre erreur 400 reste une erreur de serveur`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(400).setBody("""{"error":"bad request"}"""))
        try {
            client.departures("x", "x")
            fail("Une erreur était attendue")
        } catch (e: MotisException.Server) {
            assertEquals(400, e.code)
        }
    }

    @Test
    fun `l'etape Passer par est demandee au serveur par son identifiant d'arret`() = runBlocking {
        enqueue("plan_sud_de_france_le_vigan.json")
        client.plan(PlanRequest(sudDeFrance, leVigan, 0, false, ModeFilter.ALL_TRANSIT, via = gangesMairie))
        assertEquals(gangesMairie.id, server.takeRequest().requestUrl!!.queryParameter("via"))

        enqueue("plan_sud_de_france_le_vigan.json")
        client.plan(PlanRequest(sudDeFrance, leVigan, 0, false, ModeFilter.ALL_TRANSIT))
        assertNull(server.takeRequest().requestUrl!!.queryParameter("via"))
    }

    @Test
    fun `la voie annoncee est lue quand le reseau la publie`() = runBlocking {
        // Réponse réelle de Toulouse Matabiau, enregistrée le 14 décembre 2026 et réduite à cinq départs.
        enqueue("stoptimes_toulouse_voies.json")
        val board = client.departures("fr-horaires-sncf_FR::LMU:7429fb60-cb0a-11e8-8bfa-f784c1c7c611:", "Toulouse Matabiau")
        assertEquals(listOf(null, "8", "2", "1B", null), board.departures.map { it.track })
        assertEquals(VehicleKind.TRAIN, board.departures[3].line.kind)
    }

    @Test
    fun `chaque etape garde l'identifiant de son vehicule et la position des arrets traverses`() = runBlocking {
        enqueue("plan_sud_de_france_le_vigan.json")
        val legs = client.plan(PlanRequest(sudDeFrance, leVigan, 0, false, ModeFilter.ALL_TRANSIT)).itineraries.first().legs
        assertTrue(legs.filter { it.isTransit }.all { !it.tripId.isNullOrBlank() })
        assertTrue(legs.filterNot { it.isTransit }.all { it.fromTrack == null && it.toTrack == null })
        val stops = legs.flatMap { it.intermediateStops }
        assertTrue(stops.isNotEmpty() && stops.all { it.point != null && it.point!!.lat > 43.0 })
    }

    @Test
    fun `les departs suivants sont ceux de la meme ligne qui vont jusqu'a l'arret de descente`() = runBlocking {
        enqueue("plan_sud_de_france_le_vigan.json")
        val legs = client.plan(PlanRequest(sudDeFrance, leVigan, 0, false, ModeFilter.ALL_TRANSIT)).itineraries.first().legs
        server.takeRequest()
        val car = legs.last { it.isTransit }
        assertEquals("fr-reseau-lio-occitanie_608", car.routeId)

        // Réponse réelle du 14 décembre 2026 : trajets directs entre les deux arrêts du car 608 (tracés retirés).
        enqueue("plan_suivants_608.json")
        val suivants = client.nextDepartures(car)
        val url = server.takeRequest().requestUrl!!
        assertEquals("/api/v6/plan", url.encodedPath)
        assertEquals(car.fromStopId, url.queryParameter("fromPlace"))
        assertEquals(car.toStopId, url.queryParameter("toPlace"))
        assertEquals("0", url.queryParameter("maxTransfers"))
        assertEquals("2026-12-14T11:45:00Z", url.queryParameter("time"))
        // Le départ du trajet lui-même est écarté, celui du lendemain aussi ; il en reste deux.
        assertEquals(listOf("17:45", "18:05"), suivants.map { Formats.hourMinute(it.scheduledStart) })
        assertEquals(listOf("19:00", "19:21"), suivants.map { Formats.hourMinute(it.end) })
        assertTrue(suivants.all { it.status.kind == StatusKind.THEORETICAL })

        // Sans identifiant d'arrêt, rien n'est demandé.
        assertTrue(client.nextDepartures(car.copy(fromStopId = null)).isEmpty())
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `un depart suivant qui arrive trop tard signale la correspondance manquee`() = runBlocking {
        enqueue("plan_retard_retouche.json")
        val legs = client.plan(PlanRequest(sudDeFrance, leVigan, 0, false, ModeFilter.ALL_TRANSIT)).itineraries.first().legs
        val tram = legs.indexOfFirst { it.isTransit }
        enqueue("plan_suivants_tram1.json")
        val suivants = client.nextDepartures(legs[tram])
        assertEquals(listOf("12:01", "12:06"), suivants.map { Formats.hourMinute(it.scheduledStart) })
        // Car à 12:49 après deux minutes de marche : le tram arrivé à 12:44 passe, celui de 12:49 non.
        assertEquals(listOf(false, true), suivants.map { NextDepartures.missesNext(legs, tram, it) })
        // Après la dernière étape en transport, il n'y a plus rien à manquer.
        val car = legs.indexOfLast { it.isTransit }
        assertFalse(NextDepartures.missesNext(legs, car, suivants[1].copy(end = Long.MAX_VALUE / 2)))
    }
}
