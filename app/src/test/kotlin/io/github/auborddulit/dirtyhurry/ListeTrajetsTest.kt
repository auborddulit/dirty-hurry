// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.auborddulit.kit.ModeTheme
import io.github.auborddulit.dirtyhurry.data.Store
import io.github.auborddulit.dirtyhurry.model.Place
import io.github.auborddulit.dirtyhurry.model.TripPreference
import io.github.auborddulit.dirtyhurry.model.TransferComfort
import io.github.auborddulit.dirtyhurry.model.ModeFilter
import io.github.auborddulit.dirtyhurry.model.VehicleKind
import io.github.auborddulit.dirtyhurry.motis.MotisClient
import io.github.auborddulit.dirtyhurry.ui.itineraire.Field
import io.github.auborddulit.dirtyhurry.ui.itineraire.RefreshOutcome
import io.github.auborddulit.dirtyhurry.ui.itineraire.ResultsState
import io.github.auborddulit.dirtyhurry.ui.itineraire.TripSearchViewModel
import io.github.auborddulit.dirtyhurry.ui.theme.DirtyHurryTheme
import io.github.auborddulit.dirtyhurry.ui.trajets.TrajetsScreen
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/** Liste des trajets proposés face à un faux serveur, avec des réponses fictives (ticket n° 27). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], application = AppDEssai::class, qualifiers = "fr")
class ListeTrajetsTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var server: MockWebServer
    private lateinit var store: Store

    private val lieuA = Place("Arrêt A", "id_a", 43.60, 3.87)
    private val lieuB = Place("Arrêt B", "id_b", 43.61, 3.88)

    /** Réponses rendues par le faux serveur, par appel ; remplies par chaque essai. */
    private var answer: (RecordedRequest) -> MockResponse = { MockResponse().setResponseCode(404) }

    @Before
    fun setUp() {
        server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse =
                if (request.requestUrl!!.encodedPath == "/api/v6/plan") answer(request) else MockResponse().setResponseCode(404)
        }
        server.start()
        val app = ApplicationProvider.getApplicationContext<DirtyHurryApp>()
        app.getSharedPreferences("dirtyhurry", 0).edit().clear().commit()
        store = Store(app)
    }

    @After
    fun tearDown() {
        runCatching { server.shutdown() }
    }

    private fun model() = TripSearchViewModel(store, MotisClient(userAgent = "DirtyHurry/test", baseUrl = server.url("/").toString()))

    private fun json(body: String) = MockResponse().setBody(body).setHeader("Content-Type", "application/json")

    /** Une heure de demain, au format du serveur : l'app écarte les départs passés. */
    private fun demain(minutes: Long): String =
        Instant.now().truncatedTo(ChronoUnit.HOURS).plus(1, ChronoUnit.DAYS).plus(minutes, ChronoUnit.MINUTES).toString()

    /** Trajet d'une seule étape, à pied, à vélo ou en car. */
    private fun trajet(id: String, mode: String, start: Long, end: Long, trip: String? = null): String {
        val line = if (trip == null) "" else ""","tripId":"$trip","routeShortName":"$trip","routeId":"r_$trip","agencyName":"Réseau fictif""""
        return """{"id":"$id","startTime":"${demain(start)}","endTime":"${demain(end)}","transfers":0,"legs":[
            {"mode":"$mode","from":{"name":"Arrêt A","stopId":"id_a","lat":43.60,"lon":3.87},
             "to":{"name":"Arrêt B","stopId":"id_b","lat":43.61,"lon":3.88},
             "startTime":"${demain(start)}","endTime":"${demain(end)}",
             "scheduledStartTime":"${demain(start)}","scheduledEndTime":"${demain(end)}"$line}]}"""
    }

    private fun plan(direct: List<String>, itineraries: List<String>, next: String = "") =
        """{"direct":[${direct.joinToString(",")}],"itineraries":[${itineraries.joinToString(",")}],"previousPageCursor":"","nextPageCursor":"$next"}"""

    private fun TripSearchViewModel.chercher(from: Place, to: Place) {
        pick(Field.FROM, from)
        pick(Field.TO, to)
        search()
    }

    /** Laisse tourner l'app (fil principal compris) jusqu'à ce que [condition] soit vraie. */
    private fun attendre(condition: () -> Boolean) {
        val limit = System.currentTimeMillis() + 5_000
        while (true) {
            ShadowLooper.idleMainLooper()
            if (condition()) return
            check(System.currentTimeMillis() < limit) { "Condition jamais remplie" }
            Thread.sleep(10)
        }
    }

    private fun loaded(model: TripSearchViewModel): ResultsState.Loaded? = model.results.value as? ResultsState.Loaded

    @Test
    fun `apres une mise a jour, le trajet a pied et le trajet a velo gardent chacun leur identifiant`() {
        val calls = AtomicInteger()
        answer = {
            // La seconde réponse (la mise à jour) donne aux mêmes trajets de nouveaux identifiants, comme le vrai serveur.
            val round = calls.incrementAndGet()
            json(plan(listOf(trajet("marche-$round", "WALK", 0, 40), trajet("velo-$round", "BIKE", 0, 15)), emptyList()))
        }
        val model = model()
        model.chercher(lieuA, lieuB)
        attendre { loaded(model) != null }
        val before = loaded(model)!!.itineraries
        assertEquals(2, before.size)
        val walk = before.first { it.legs.single().kind == VehicleKind.WALK }
        model.select(walk)

        val outcome = runBlocking { model.refreshSelected() }

        assertEquals(RefreshOutcome.UPDATED, outcome)
        val after = loaded(model)!!.itineraries
        assertEquals("deux identifiants distincts", 2, after.map { it.id }.distinct().size)
        assertEquals(setOf("marche-2", "velo-1"), after.map { it.id }.toSet())
        assertEquals(VehicleKind.BIKE, after.first { it.id == "velo-1" }.legs.single().kind)
        assertEquals(VehicleKind.WALK, model.selected.value!!.legs.single().kind)

        // Retour sur la liste : elle s'affiche sans planter.
        compose.setContent {
            DirtyHurryTheme(theme = ModeTheme.CLAIR) { TrajetsScreen(model, onBack = {}, onOpen = {}, onEdit = {}) }
        }
        compose.waitForIdle()
        assertTrue(compose.onAllNodesWithText("Arrêt A → Arrêt B", substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun `une mise a jour ne confond pas deux trajets par le meme car avec une approche differente`() {
        val calls = AtomicInteger()
        answer = {
            val round = calls.incrementAndGet()
            json(
                plan(
                    emptyList(),
                    listOf(
                        """{"id":"pied-$round","startTime":"${demain(0)}","endTime":"${demain(50)}","transfers":0,"legs":[
                            {"mode":"WALK","from":{"name":"Arrêt A","lat":43.60,"lon":3.87},"to":{"name":"Arrêt C","stopId":"id_c","lat":43.605,"lon":3.875},
                             "startTime":"${demain(0)}","endTime":"${demain(20)}","scheduledStartTime":"${demain(0)}","scheduledEndTime":"${demain(20)}"},
                            {"mode":"BUS","tripId":"car_1","routeShortName":"101","routeId":"r_101","agencyName":"Réseau fictif",
                             "from":{"name":"Arrêt C","stopId":"id_c","lat":43.605,"lon":3.875},"to":{"name":"Arrêt B","stopId":"id_b","lat":43.61,"lon":3.88},
                             "startTime":"${demain(20)}","endTime":"${demain(50)}","scheduledStartTime":"${demain(20)}","scheduledEndTime":"${demain(50)}"}]}""",
                        """{"id":"velo-$round","startTime":"${demain(12)}","endTime":"${demain(50)}","transfers":0,"legs":[
                            {"mode":"BIKE","from":{"name":"Arrêt A","lat":43.60,"lon":3.87},"to":{"name":"Arrêt C","stopId":"id_c","lat":43.605,"lon":3.875},
                             "startTime":"${demain(12)}","endTime":"${demain(20)}","scheduledStartTime":"${demain(12)}","scheduledEndTime":"${demain(20)}"},
                            {"mode":"BUS","tripId":"car_1","routeShortName":"101","routeId":"r_101","agencyName":"Réseau fictif",
                             "from":{"name":"Arrêt C","stopId":"id_c","lat":43.605,"lon":3.875},"to":{"name":"Arrêt B","stopId":"id_b","lat":43.61,"lon":3.88},
                             "startTime":"${demain(20)}","endTime":"${demain(50)}","scheduledStartTime":"${demain(20)}","scheduledEndTime":"${demain(50)}"}]}""",
                    ),
                ),
            )
        }
        val model = model()
        model.chercher(lieuA, lieuB)
        attendre { loaded(model) != null }
        model.select(loaded(model)!!.itineraries.first { it.id == "velo-1" })

        assertEquals(RefreshOutcome.UPDATED, runBlocking { model.refreshSelected() })

        assertEquals("velo-2", model.selected.value!!.id)
        assertEquals(VehicleKind.BIKE, model.selected.value!!.legs.first().kind)
        assertEquals(setOf("pied-1", "velo-2"), loaded(model)!!.itineraries.map { it.id }.toSet())
    }

    @Test
    fun `une page plus tard qui arrive apres le trajet retour est ignoree`() {
        val release = CountDownLatch(1)
        val pageAsked = AtomicBoolean(false)
        val pageServed = AtomicBoolean(false)
        answer = { request ->
            val url = request.requestUrl!!
            when {
                url.queryParameter("pageCursor") != null -> {
                    pageAsked.set(true)
                    release.await(10, TimeUnit.SECONDS)
                    pageServed.set(true)
                    json(plan(emptyList(), listOf(trajet("aller-tard", "BUS", 120, 150, trip = "ALLER2"))))
                }
                url.queryParameter("fromPlace") == "id_a" ->
                    json(plan(emptyList(), listOf(trajet("aller", "BUS", 0, 30, trip = "ALLER1")), next = "suite"))
                else -> json(plan(emptyList(), listOf(trajet("retour", "BUS", 60, 90, trip = "RETOUR1"))))
            }
        }
        val model = model()
        model.chercher(lieuA, lieuB)
        attendre { loaded(model) != null }
        assertEquals(listOf("aller"), loaded(model)!!.itineraries.map { it.id })

        model.loadMore(earlier = false)
        assertTrue(loaded(model)!!.loadingLater)
        // La page est partie vers le serveur, qui tarde à répondre ; on touche « Trajet retour ».
        attendre { pageAsked.get() }
        model.searchReturn()
        attendre { loaded(model)?.itineraries?.map { it.id } == listOf("retour") }

        // La page de l'aller arrive enfin.
        release.countDown()
        attendre { pageServed.get() }
        repeat(30) {
            Thread.sleep(10)
            ShadowLooper.idleMainLooper()
        }

        val state = loaded(model)!!
        assertEquals(listOf("retour"), state.itineraries.map { it.id })
        assertFalse(state.loadingLater)
        assertEquals("Arrêt B", model.request.value!!.from.name)
    }

    @Test
    fun `sans recherche ni resultat, l'ecran des trajets revient au formulaire`() {
        val model = model()
        var edits = 0
        var backs = 0
        compose.setContent {
            DirtyHurryTheme(theme = ModeTheme.CLAIR) {
                TrajetsScreen(model, onBack = { backs++ }, onOpen = {}, onEdit = { edits++ })
            }
        }
        compose.waitForIdle()
        assertEquals("retour au formulaire de recherche", 1, edits)
        assertEquals(0, backs)
        assertTrue(compose.onAllNodesWithText("Recherche en cours", substring = true, useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `les options changees pour une recherche ne touchent pas les reglages et repartent d'eux`() {
        store.updateSettings { it.copy(transferComfort = TransferComfort.RELAXED) }
        val urls = java.util.concurrent.CopyOnWriteArrayList<okhttp3.HttpUrl>()
        answer = { urls += it.requestUrl!!; json(plan(emptyList(), listOf(trajet("car", "BUS", 0, 30, "L1")))) }
        val model = model()
        val generales = store.settings.value.tripOptions
        assertEquals(generales, model.form.value.options)

        model.setOptions(generales.toggled(ModeFilter.TRAM).copy(preference = TripPreference.LEAST_WALKING))
        model.chercher(lieuA, lieuB)
        attendre { loaded(model) != null }
        assertFalse("TRAM" in urls.single().queryParameter("transitModes")!!.split(","))
        assertEquals(generales, store.settings.value.tripOptions)

        // La même recherche dans l'autre sens garde ses options.
        model.searchReturn()
        attendre { urls.size == 2 && loaded(model) != null }
        assertFalse("TRAM" in urls[1].queryParameter("transitModes")!!.split(","))

        // Une nouvelle recherche repart des réglages, même changés entre-temps.
        store.updateSettings { it.copy(preference = TripPreference.FEWEST_TRANSFERS) }
        model.resetOptions()
        assertEquals(store.settings.value.tripOptions, model.form.value.options)
        assertEquals(TripPreference.FEWEST_TRANSFERS, model.form.value.options.preference)
        assertEquals(TransferComfort.RELAXED, model.form.value.options.comfort)

        // Un lieu enregistré ouvre aussi une nouvelle recherche.
        model.setOptions(generales.toggled(ModeFilter.BUS))
        model.openPlace(io.github.auborddulit.dirtyhurry.data.SavedPlace("Maison", lieuB), positionName = null)
        assertEquals(store.settings.value.tripOptions, model.form.value.options)
    }
}
