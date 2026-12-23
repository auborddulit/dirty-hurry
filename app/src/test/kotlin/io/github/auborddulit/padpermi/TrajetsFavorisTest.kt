// Padpermi — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.padpermi

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.auborddulit.padpermi.data.FavoriteTrip
import io.github.auborddulit.padpermi.data.FavoriteTrips
import io.github.auborddulit.padpermi.data.Store
import io.github.auborddulit.padpermi.model.Delays
import io.github.auborddulit.padpermi.model.Formats
import io.github.auborddulit.padpermi.model.ModeFilter
import io.github.auborddulit.padpermi.model.Place
import io.github.auborddulit.padpermi.model.PlanRequest
import io.github.auborddulit.padpermi.model.StatusKind
import io.github.auborddulit.padpermi.motis.MotisClient
import io.github.auborddulit.padpermi.ui.favoris.HomeViewModel
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Trajets favoris datés (ticket n° 46) : un trajet précis, enregistré en entier, mis à jour par ses véhicules,
 * puis « passé » et nettoyé. Face à un faux serveur ; données fictives (réponses d'exemple décalées dans le temps).
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], application = AppDEssai::class)
class TrajetsFavorisTest {
    private lateinit var server: MockWebServer
    private lateinit var app: PadpermiApp
    private lateinit var store: Store
    private lateinit var motis: MotisClient
    private val planCalls = AtomicInteger()
    private val planRequests = java.util.Collections.synchronizedList(ArrayList<okhttp3.HttpUrl>())

    /** Réponse servie au calcul d'itinéraire ; rien : aucun trajet trouvé. */
    @Volatile private var planFile: String? = "plan_sud_de_france_le_vigan.json"

    /** Décalage des réponses d'exemple, en jours à partir d'aujourd'hui. */
    @Volatile private var days = 1L

    /** Heure de l'essai, en secondes ; les essais la déplacent à leur guise. */
    @Volatile private var now = System.currentTimeMillis() / 1000

    private val gare = Place("Gare Sud de France", "fr-offre-de-transport-tam-en-temps-reel-gtfs-rt-urbain-et-suburbain_U_41269", 43.5953, 3.9234)
    private val vigan = Place("Le Vigan", "fr-reseau-lio-occitanie_1001237", 43.9907, 3.6062)
    private val emptyPlan = """{"from":{"name":"A","lat":43.2,"lon":3.2,"vertexType":"TRANSIT"},"to":{"name":"B","lat":43.3,"lon":3.3,"vertexType":"TRANSIT"},"direct":[],"itineraries":[]}"""

    /** Les réponses d'exemple datent du 14 décembre 2026 : on les déplace au jour voulu. */
    private fun shifted(body: String): String {
        val shift = ChronoUnit.DAYS.between(LocalDate.of(2026, 12, 14), LocalDate.now(Formats.ZONE).plusDays(days))
        return Regex("""(\d{4}-\d{2}-\d{2})T""").replace(body) { match ->
            LocalDate.parse(match.groupValues[1]).plusDays(shift).toString() + "T"
        }
    }

    @Before
    fun setUp() {
        server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val url = request.requestUrl!!
                if (url.encodedPath != "/api/v6/plan") return MockResponse().setResponseCode(404)
                planCalls.incrementAndGet()
                planRequests += url
                val file = planFile ?: return MockResponse().setBody(emptyPlan)
                return MockResponse().setBody(shifted(javaClass.getResource("/motis/$file")!!.readText()))
            }
        }
        server.start()
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("padpermi", 0).edit().clear().commit()
        motis = MotisClient(userAgent = "Padpermi/test", baseUrl = server.url("/").toString())
        store = Store(app) { now }
    }

    @After
    fun tearDown() {
        runCatching { server.shutdown() }
    }

    private fun model() = HomeViewModel(store, motis) { now }

    /** Le favori que donnerait l'étoile du détail sur le trajet n° [index] de la réponse, [days] jours après aujourd'hui. */
    private fun favori(index: Int, inDays: Long = 1): FavoriteTrip {
        val before = planFile
        days = inDays
        planFile = "plan_sud_de_france_le_vigan.json"
        val request = PlanRequest(gare, vigan, now, arriveBy = false, modes = ModeFilter.ALL_TRANSIT)
        val itinerary = runBlocking { motis.plan(request) }.itineraries[index]
        planFile = before
        planCalls.set(0)
        planRequests.clear()
        return FavoriteTrips.create(request, itinerary, longWalk = false, communes = emptyMap(), updatedAt = now)!!
    }

    @Test
    fun `un trajet favori est garde en entier et relu apres redemarrage`() {
        val trip = favori(0)
        assertTrue(store.toggleFavoriteTrip(trip))

        val relu = Store(app) { now }.favoriteTrips.value.single()
        assertEquals(trip, relu)
        // Date, étapes, lignes, heures, arrêts et tracé : tout est là, sans appel au serveur.
        assertEquals(5, relu.itinerary.legs.size)
        assertEquals(listOf("1", "608"), relu.itinerary.legs.filter { it.isTransit }.map { it.line!!.label })
        assertTrue(relu.itinerary.legs.all { it.path.isNotEmpty() })
        assertEquals(trip.itinerary.legs.first { it.isTransit }.intermediateStops, relu.itinerary.legs.first { it.isTransit }.intermediateStops)
        assertEquals(gare, relu.from)
        assertEquals(vigan, relu.to)
        assertEquals(0, planCalls.get())
    }

    @Test
    fun `deux trajets entre les memes lieux sont deux favoris`() {
        val matin = favori(0)
        val midi = favori(1)
        assertNotEquals(matin.key, midi.key)
        assertTrue(store.toggleFavoriteTrip(matin))
        assertTrue(store.toggleFavoriteTrip(midi))
        assertEquals(2, store.favoriteTrips.value.size)

        // Le même car un autre jour est un autre trajet.
        val surlendemain = favori(0, inDays = 2)
        assertNotEquals(matin.key, surlendemain.key)
        assertTrue(store.toggleFavoriteTrip(surlendemain))
        assertEquals(3, store.favoriteTrips.value.size)

        // Le même trajet, le même jour : l'étoile le retire.
        assertFalse(store.toggleFavoriteTrip(favori(0)))
        assertEquals(listOf(midi.key, surlendemain.key), store.favoriteTrips.value.map { it.key })
    }

    @Test
    fun `la mise a jour retrouve le trajet par ses vehicules et garde son retard`() = runBlocking {
        val trip = favori(0)
        store.toggleFavoriteTrip(trip)
        assertEquals(StatusKind.THEORETICAL, Delays.itineraryStatus(trip.itinerary.legs).kind)
        now = trip.itinerary.start - 1800
        planFile = "plan_retard_retouche.json"

        model().refresh(withTrips = true)

        val fresh = store.favoriteTrips.value.single()
        val status = Delays.itineraryStatus(fresh.itinerary.legs)
        assertEquals(StatusKind.LATE, status.kind)
        assertEquals(4, status.delayMinutes)
        assertEquals("608", status.line!!.label)
        assertFalse(fresh.gone)
        assertEquals(now, fresh.updatedAt)
        assertEquals("la clé ne change pas", trip.key, fresh.key)
        // Une seule demande, d'arrêt à arrêt, un peu avant l'heure prévue du trajet.
        assertEquals(1, planCalls.get())
        val asked = planRequests.single()
        assertEquals(gare.id, asked.queryParameter("fromPlace"))
        assertEquals(vigan.id, asked.queryParameter("toPlace"))
        assertEquals(Instant.ofEpochSecond(trip.itinerary.scheduledStart - 120).toString(), asked.queryParameter("time"))
    }

    @Test
    fun `un trajet que le serveur ne propose plus garde ses heures et le dit`() = runBlocking {
        val trip = favori(0)
        store.toggleFavoriteTrip(trip)
        now = trip.itinerary.start - 1800
        planFile = null

        model().refresh(withTrips = true)

        val gone = store.favoriteTrips.value.single()
        assertTrue(gone.gone)
        assertEquals(trip.itinerary, gone.itinerary)
        assertEquals(now, gone.updatedAt)

        // S'il revient, la marque s'efface.
        planFile = "plan_sud_de_france_le_vigan.json"
        model().refresh(withTrips = true)
        assertFalse(store.favoriteTrips.value.single().gone)
    }

    @Test
    fun `le compte a rebours ne demande rien au serveur, seul le rythme des trajets le fait`() = runBlocking {
        val trip = favori(0)
        store.toggleFavoriteTrip(trip)
        now = trip.itinerary.start - 30 * 60
        val home = model()

        // Les mises à jour des arrêts, toutes les 30 secondes : aucun calcul d'itinéraire.
        repeat(3) {
            home.refresh(withTrips = false)
            now += 30
        }
        assertEquals(0, planCalls.get())

        // Le rythme des trajets (environ 2 minutes), lui, redemande le trajet.
        home.refresh(withTrips = true)
        assertEquals(1, planCalls.get())
    }

    @Test
    fun `un trajet arrive passe en bas et n'est plus jamais demande au serveur`() = runBlocking {
        val matin = favori(0)
        val midi = favori(1)
        store.toggleFavoriteTrip(midi)
        store.toggleFavoriteTrip(matin)
        now = matin.itinerary.end + 60
        assertTrue(matin.isPast(now))
        assertFalse(midi.isPast(now))

        // Les trajets à venir d'abord, par ordre de départ, puis les trajets passés.
        assertEquals(listOf(midi.key, matin.key), FavoriteTrips.ordered(store.favoriteTrips.value, now).map { it.key })

        model().refresh(withTrips = true)
        assertEquals("seul le trajet à venir est demandé", 1, planCalls.get())

        now = midi.itinerary.end + 60
        val home = model()
        repeat(3) { home.refresh(withTrips = true) }
        assertEquals("plus rien après l'arrivée", 1, planCalls.get())
    }

    @Test
    fun `un trajet passe disparait seul deux jours apres son arrivee`() = runBlocking {
        val trip = favori(0)
        store.toggleFavoriteTrip(trip)
        val twoDays = 2 * 24 * 3600L

        now = trip.itinerary.end + twoDays - 60
        model().refresh(withTrips = true)
        assertEquals(1, store.favoriteTrips.value.size)
        assertEquals(1, Store(app) { now }.favoriteTrips.value.size)

        now = trip.itinerary.end + twoDays
        // À l'ouverture de l'app…
        assertTrue(Store(app) { now }.favoriteTrips.value.isEmpty())
        // …comme à la mise à jour de l'accueil, l'app restant ouverte.
        model().refresh(withTrips = false)
        assertTrue(store.favoriteTrips.value.isEmpty())
        assertEquals(0, planCalls.get())
    }

    @Test
    fun `les anciens trajets favoris sont supprimes sans plantage et sans rien perdre d'autre`() {
        // Données écrites telles quelles par la version d'avant (une recherche et une heure habituelle).
        val depart = """{"name":"Gare Sud de France","id":"gare_sdf","lat":43.5948,"lon":3.9234}"""
        val arrivee = """{"name":"Le Vigan","id":"le_vigan","lat":43.9906,"lon":3.6063}"""
        val prefs = app.getSharedPreferences("padpermi", 0)
        prefs.edit().clear()
            .putString("favorite_trips", """[{"from":$depart,"to":$arrivee,"modes":["COACH","TRAIN"],"usualDepartureMinutes":450}]""")
            .putString("favorite_stops", """[{"name":"Ganges - Mairie","id":"ganges_mairie","lat":43.9339,"lon":3.7086}]""")
            .putString("hidden_lines", """{"ganges_mairie":[{"line":{"kind":"COACH","label":"608","network":"liO"},"destination":"Montpellier"}]}""")
            .putString("recents", """[{"from":$arrivee,"to":$depart}]""")
            .putString("saved_places", """[{"name":"Maison","place":{"name":"1 rue des Essais","lat":43.6,"lon":3.88,"isStop":false}}]""")
            .putString("settings", """{"language":"FRENCH","notifications":true,"modes":["COACH"]}""")
            .putString(
                "home_cache",
                """{"updatedAt":5,"stops":{"ganges_mairie":[]},"trips":{"gare_sdf>le_vigan":{"start":1,"end":2,"status":{"kind":"ON_TIME"}}}}""",
            )
            .commit()

        val opened = Store(app) { now }

        assertTrue(opened.favoriteTrips.value.isEmpty())
        assertFalse("l'ancien format est effacé", prefs.contains("favorite_trips"))
        assertEquals("Ganges - Mairie", opened.favoriteStops.value.single().name)
        assertEquals("608", opened.hiddenLines.value.getValue("ganges_mairie").single().line.label)
        assertEquals("Le Vigan", opened.recents.value.single().from.name)
        assertEquals("Maison", opened.savedPlaces.value.single().name)
        assertTrue(opened.settings.value.notifications)
        assertEquals(setOf(ModeFilter.COACH), opened.settings.value.modes)
        // L'ancien cache de l'accueil se relit encore : les arrêts gardent leurs horaires.
        assertEquals(5L, opened.homeCache.updatedAt)
        assertTrue(opened.homeCache.stops.containsKey("ganges_mairie"))

        // Un nouveau favori s'enregistre et se relit normalement.
        opened.toggleFavoriteTrip(favori(0))
        assertEquals(1, Store(app) { now }.favoriteTrips.value.size)
    }

    @Test
    fun `depuis ma position, le favori commence a son premier arret et la position n'est pas gardee`() {
        val position = Place("Ma position", lat = 43.6012, lon = 3.9101, isStop = false, here = true)
        val request = PlanRequest(position, vigan, now, arriveBy = false, modes = ModeFilter.ALL_TRANSIT)
        days = 1
        val itinerary = runBlocking { motis.plan(request) }.itineraries[0]
        val trip = FavoriteTrips.create(request, itinerary, longWalk = false, communes = emptyMap(), updatedAt = now)!!

        assertTrue(trip.from.here)
        assertEquals(0.0, trip.from.lat, 0.0)
        assertEquals(0.0, trip.from.lon, 0.0)
        val firstTransit = itinerary.legs.first { it.isTransit }
        assertTrue(trip.itinerary.legs.first().isTransit)
        assertEquals(firstTransit.start, trip.itinerary.start)
        assertEquals(firstTransit.fromName, trip.fromName)

        // La mise à jour repart du premier arrêt, et retrouve le même trajet.
        val refresh = trip.refreshRequest()
        assertEquals(firstTransit.fromStopId, refresh.from.id)
        assertFalse(refresh.from.here)
        planFile = "plan_retard_retouche.json"
        val fresh = runBlocking { FavoriteTrips.findAgain(motis, trip) }!!
        assertEquals(StatusKind.LATE, Delays.itineraryStatus(fresh.legs).kind)
        assertTrue(fresh.legs.first().isTransit)
        assertEquals(firstTransit.fromStopId, planRequests.last().queryParameter("fromPlace"))

        // Un trajet tout à pied depuis « Ma position » n'aurait plus aucun arrêt : il ne peut pas être gardé.
        val walk = itinerary.copy(legs = itinerary.legs.filter { !it.isTransit }.take(1))
        assertEquals(null, FavoriteTrips.create(request, walk, false, emptyMap(), now))
    }
}
