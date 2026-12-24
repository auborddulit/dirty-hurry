// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.auborddulit.dirtyhurry.data.HomeCache
import io.github.auborddulit.dirtyhurry.data.Store
import io.github.auborddulit.dirtyhurry.model.Place
import io.github.auborddulit.dirtyhurry.motis.MotisClient
import io.github.auborddulit.dirtyhurry.ui.favoris.HomeViewModel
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
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Mise à jour de l'accueil face à un faux serveur : données fictives. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], application = AppDEssai::class)
class HomeViewModelTest {
    private lateinit var server: MockWebServer
    private lateinit var store: Store
    private lateinit var model: HomeViewModel
    private val planCalls = java.util.concurrent.atomic.AtomicInteger()

    private val stopA = Place("Arrêt A", "id_inconnu", 43.0, 3.0)
    private val stopB = Place("Arrêt B", "id_b", 43.1, 3.1)
    private val gare = Place("Gare", "id_gare", 43.2, 3.2)
    private val ville = Place("Ville", "id_ville", 43.3, 3.3)
    private val emptyPlan = """{"from":{"name":"Gare","lat":43.2,"lon":3.2,"vertexType":"TRANSIT"},"to":{"name":"Ville","lat":43.3,"lon":3.3,"vertexType":"TRANSIT"},"direct":[],"itineraries":[]}"""

    @Before
    fun setUp() {
        server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val url = request.requestUrl!!
                return when (url.encodedPath) {
                    "/api/v6/stoptimes" ->
                        if (url.queryParameter("stopId") == "id_inconnu") {
                            MockResponse().setResponseCode(404)
                        } else {
                            MockResponse().setBody(javaClass.getResource("/motis/stoptimes_ganges_mairie.json")!!.readText())
                        }
                    "/api/v6/plan" -> {
                        planCalls.incrementAndGet()
                        MockResponse().setBody(emptyPlan)
                    }
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }
        server.start()
        val app = ApplicationProvider.getApplicationContext<DirtyHurryApp>()
        app.getSharedPreferences("dirtyhurry", 0).edit().clear().commit()
        store = Store(app)
        model = HomeViewModel(store, MotisClient(userAgent = "DirtyHurry/test", baseUrl = server.url("/").toString()))
    }

    @After
    fun tearDown() {
        runCatching { server.shutdown() }
    }

    @Test
    fun `un arret en erreur ne bloque pas les autres et garde ses horaires`() = runBlocking {
        store.toggleFavoriteStop(stopA)
        store.toggleFavoriteStop(stopB)
        // L'arrêt A a déjà des horaires connus (liste vide, mais présente).
        store.homeCache = HomeCache(updatedAt = 1, stops = mapOf(stopA.key to emptyList()))
        val fresh = HomeViewModel(store, MotisClient(userAgent = "DirtyHurry/test", baseUrl = server.url("/").toString()))

        fresh.refresh(withTrips = false)

        val state = fresh.state.value
        assertFalse(state.serverError)
        assertFalse(state.offline)
        assertFalse(state.refreshing)
        assertTrue(state.cache.updatedAt > 1)
        assertTrue("B est à jour", state.cache.stops.containsKey(stopB.key))
        assertTrue("A garde ses derniers horaires", state.cache.stops.containsKey(stopA.key))
    }

    @Test
    fun `quand tout est en erreur on le dit et on garde l'affichage`() = runBlocking {
        store.toggleFavoriteStop(stopA)
        store.homeCache = HomeCache(updatedAt = 1, stops = mapOf(stopA.key to emptyList()))
        val fresh = HomeViewModel(store, MotisClient(userAgent = "DirtyHurry/test", baseUrl = server.url("/").toString()))

        fresh.refresh(withTrips = false)

        assertTrue(fresh.state.value.serverError)
        assertFalse(fresh.state.value.refreshing)
        assertEquals(1L, fresh.state.value.cache.updatedAt)
    }

    // Les trajets favoris (rythme des mises à jour, trajet passé…) ont leurs essais dans TrajetsFavorisTest.
}
