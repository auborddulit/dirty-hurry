// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import io.github.auborddulit.dirtyhurry.data.FavoriteTrip
import io.github.auborddulit.dirtyhurry.model.GeoPoint
import io.github.auborddulit.dirtyhurry.model.Itinerary
import io.github.auborddulit.dirtyhurry.model.Leg
import io.github.auborddulit.dirtyhurry.model.Line
import io.github.auborddulit.dirtyhurry.model.ModeFilter
import io.github.auborddulit.dirtyhurry.model.Place
import io.github.auborddulit.dirtyhurry.model.RealtimeStatus
import io.github.auborddulit.dirtyhurry.model.StatusKind
import io.github.auborddulit.dirtyhurry.model.VehicleKind
import io.github.auborddulit.dirtyhurry.motis.MotisClient
import io.github.auborddulit.dirtyhurry.notifications.DelayWorker
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Instant

/** La vérification des alertes en arrière-plan (ticket n° 29), face à un faux serveur. Données fictives. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], application = AppDEssai::class)
class TravailAlertesTest {
    private lateinit var server: MockWebServer
    private lateinit var app: DirtyHurryApp
    private val requests = java.util.Collections.synchronizedList(ArrayList<okhttp3.HttpUrl>())

    /** Passages rendus pour chaque arrêt ; un arrêt absent répond par une erreur. */
    private val boards = HashMap<String, String>()

    /** Parcours rendus pour chaque véhicule. */
    private val vehicles = HashMap<String, String>()

    /** Réponse du calcul d'itinéraire : par défaut, le trajet n'est plus proposé. */
    @Volatile private var plan = """{"direct":[],"itineraries":[]}"""
    @Volatile private var planError = false

    private val now = System.currentTimeMillis() / 1000 / 60 * 60
    private fun at(minutes: Int): Long = now + minutes * 60L
    private fun iso(seconds: Long) = Instant.ofEpochSecond(seconds).toString()

    @Before
    fun setUp() {
        server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val url = request.requestUrl!!
                requests += url
                val body = when (url.encodedPath) {
                    "/api/v6/stoptimes" -> boards[url.queryParameter("stopId")]
                    "/api/v6/trip" -> vehicles[url.queryParameter("tripId")]
                    "/api/v6/plan" -> plan.takeUnless { planError }
                    else -> null
                }
                return if (body == null) MockResponse().setResponseCode(500) else MockResponse().setBody(body)
            }
        }
        server.start()
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("dirtyhurry", 0).edit().clear().commit()
        app.motis = MotisClient(userAgent = "DirtyHurry/test", baseUrl = server.url("/").toString())
        app.store.updateSettings { it.copy(notifications = true) }
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    @After
    fun tearDown() {
        runCatching { server.shutdown() }
    }

    private fun verifier() {
        val result = runBlocking { TestListenableWorkerBuilder<DelayWorker>(app).build().doWork() }
        assertEquals(ListenableWorker.Result.success(), result)
    }

    private fun titles(): List<String> = shadowOf(app.getSystemService(NotificationManager::class.java))
        .allNotifications.map { it.extras.getCharSequence(Notification.EXTRA_TITLE).toString() }

    private fun arret(id: String) = app.store.toggleFavoriteStop(Place("Arrêt $id", id, 43.6, 3.8, isStop = true))

    /** Un passage de car prévu dans [scheduled] minutes, en retard de [delaySeconds] secondes. */
    private fun passage(trip: String, scheduled: Int, delaySeconds: Int = 0, cancelled: Boolean = false): String {
        val planned = at(scheduled)
        return """{"place":{"name":"Mairie","departure":"${iso(planned + delaySeconds)}","scheduledDeparture":"${iso(planned)}",
            "cancelled":$cancelled},"mode":"BUS","realTime":true,"headsign":"Gare","routeId":"r_608",
            "routeShortName":"608","displayName":"608","tripId":"$trip","tripCancelled":$cancelled}"""
    }

    private fun tableau(vararg passages: String) = """{"stopTimes":[${passages.joinToString(",")}]}"""

    @Test
    fun `un car prevu il y a 5 minutes et en retard de 25 minutes donne une alerte`() {
        arret("a")
        boards["a"] = tableau(passage("t1", scheduled = -5, delaySeconds = 25 * 60))
        verifier()
        assertEquals(1, titles().size)
        assertTrue(titles().single(), "25" in titles().single())

        // Les 30 dernières minutes sont demandées, pour les suppressions annoncées après l'heure prévue.
        val url = requests.single()
        assertTrue(Instant.parse(url.queryParameter("time")).epochSecond <= System.currentTimeMillis() / 1000 - 30 * 60)
        assertEquals("9000", url.queryParameter("window"))
    }

    @Test
    fun `une suppression annoncee apres l'heure prevue donne une alerte pendant 30 minutes`() {
        arret("a")
        boards["a"] = tableau(passage("t1", scheduled = -5, cancelled = true), passage("t2", scheduled = -35, cancelled = true))
        verifier()
        assertEquals(1, titles().size)
    }

    @Test
    fun `l'alerte part a partir de 5 minutes pleines`() {
        arret("a")
        boards["a"] = tableau(passage("t1", scheduled = 10, delaySeconds = 45), passage("t2", scheduled = 20, delaySeconds = 299))
        verifier()
        assertTrue(titles().isEmpty())
        boards["a"] = tableau(passage("t2", scheduled = 20, delaySeconds = 300))
        verifier()
        assertEquals(1, titles().size)
    }

    private fun sansAutorisation() {
        arret("a")
        boards["a"] = tableau(passage("t1", scheduled = 10, delaySeconds = 600))
        verifier()
        assertTrue("aucun appel au serveur", requests.isEmpty())
        assertTrue("rien n'est noté comme envoyé", app.store.notified.isEmpty())
        assertTrue(titles().isEmpty())
    }

    @Test
    fun `sans l'autorisation de notification, rien n'est demande`() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        sansAutorisation()
    }

    @Test
    fun `notifications coupees dans les reglages du telephone, rien n'est demande`() {
        shadowOf(app.getSystemService(NotificationManager::class.java)).setNotificationsEnabled(false)
        sansAutorisation()
    }

    @Test
    fun `categorie d'alertes coupee dans les reglages du telephone, rien n'est demande`() {
        app.getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("delays", "Retards", NotificationManager.IMPORTANCE_NONE))
        sansAutorisation()
    }

    @Test
    fun `un arret et un trajet en erreur n'empechent pas les alertes des autres`() {
        arret("casse")
        arret("a")
        boards["a"] = tableau(passage("t1", scheduled = 10, delaySeconds = 600))
        planError = true
        favori(car("v1", 20))
        verifier()
        assertEquals(1, titles().size)
    }

    /** Une étape en car entre A et B, qui part dans [start] minutes et dure 10 minutes. */
    private fun car(trip: String, start: Int) = Leg(
        kind = VehicleKind.COACH, line = Line(VehicleKind.COACH, "608"), fromName = "A", toName = "B",
        from = GeoPoint(43.6, 3.8), to = GeoPoint(43.7, 3.9),
        start = at(start), scheduledStart = at(start), end = at(start + 10), scheduledEnd = at(start + 10),
        headsign = "Gare", status = RealtimeStatus(StatusKind.ON_TIME), path = emptyList(), alerts = emptyList(),
        distanceMeters = null, tripId = trip, fromStopId = "A", toStopId = "B",
    )

    private fun favori(vararg legs: Leg) {
        val itinerary = Itinerary("i", legs.first().start, legs.last().end, legs.size - 1, legs.toList())
        app.store.toggleFavoriteTrip(
            FavoriteTrip(
                itinerary = itinerary,
                from = Place("A", "A", 43.6, 3.8), to = Place("B", "B", 43.7, 3.9),
                modes = ModeFilter.ALL_TRANSIT, updatedAt = now,
            ),
        )
    }

    /** Le parcours du véhicule : il passe en A puis en B, avec [delay] minutes de retard. */
    private fun vehicule(leg: Leg, delay: Int = 0, cancelled: Boolean = false): String {
        fun time(seconds: Long) = iso(seconds + delay * 60)
        return """{"legs":[{"mode":"BUS","realTime":true,"cancelled":$cancelled,
            "from":{"name":"Terminus","stopId":"Z","scheduledDeparture":"${iso(leg.scheduledStart - 600)}"},
            "intermediateStops":[{"name":"A","stopId":"A","departure":"${time(leg.scheduledStart)}",
                "scheduledDeparture":"${iso(leg.scheduledStart)}","cancelled":$cancelled}],
            "to":{"name":"B","stopId":"B","arrival":"${time(leg.scheduledEnd)}",
                "scheduledArrival":"${iso(leg.scheduledEnd)}","cancelled":$cancelled}}]}"""
    }

    @Test
    fun `un trajet favori qui n'est plus propose parce que son car est supprime donne une alerte`() {
        val leg = car("v1", 20)
        favori(leg)
        vehicles["v1"] = vehicule(leg, cancelled = true)
        verifier()
        assertEquals(1, titles().size)
        verifier()
        assertEquals("une seule fois", 1, titles().size)
    }

    @Test
    fun `un trajet favori dont la correspondance ne tient plus est signale pour son retard`() {
        val first = car("v1", 20)
        val second = car("v2", 35)
        favori(first, second)
        vehicles["v1"] = vehicule(first, delay = 12)
        // Le deuxième véhicule est introuvable : le retard du premier est tout de même signalé.
        verifier()
        assertEquals(1, titles().size)
        assertTrue(titles().single(), "A" in titles().single())
    }

    @Test
    fun `un trajet favori plus propose mais dont les vehicules sont a l'heure ne donne rien`() {
        val leg = car("v1", 20)
        favori(leg)
        vehicles["v1"] = vehicule(leg)
        verifier()
        assertTrue(titles().isEmpty())
    }

    @Test
    fun `un trajet court en retard est signale apres son arrivee prevue`() {
        val leg = car("v1", -20)
        favori(leg)
        vehicles["v1"] = vehicule(leg, delay = 25)
        verifier()
        assertEquals(1, titles().size)
    }
}
