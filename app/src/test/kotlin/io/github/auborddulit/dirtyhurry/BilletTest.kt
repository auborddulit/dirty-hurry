// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry

import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.material3.Surface
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.auborddulit.kit.Kit
import io.github.auborddulit.kit.ModeTheme
import io.github.auborddulit.dirtyhurry.data.FavoriteTrip
import io.github.auborddulit.dirtyhurry.data.Store
import io.github.auborddulit.dirtyhurry.model.Formats
import io.github.auborddulit.dirtyhurry.model.GeoPoint
import io.github.auborddulit.dirtyhurry.model.Itinerary
import io.github.auborddulit.dirtyhurry.model.Leg
import io.github.auborddulit.dirtyhurry.model.Line
import io.github.auborddulit.dirtyhurry.model.ModeFilter
import io.github.auborddulit.dirtyhurry.model.Place
import io.github.auborddulit.dirtyhurry.model.RealtimeStatus
import io.github.auborddulit.dirtyhurry.model.StatusKind
import io.github.auborddulit.dirtyhurry.model.TicketLinks
import io.github.auborddulit.dirtyhurry.model.VehicleKind
import io.github.auborddulit.dirtyhurry.motis.MotisClient
import io.github.auborddulit.dirtyhurry.ui.detail.DetailScreen
import io.github.auborddulit.dirtyhurry.ui.itineraire.Field
import io.github.auborddulit.dirtyhurry.ui.itineraire.ResultsState
import io.github.auborddulit.dirtyhurry.ui.itineraire.TripSearchViewModel
import io.github.auborddulit.dirtyhurry.ui.theme.DirtyHurryTheme
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.net.URLDecoder
import java.time.LocalDate
import java.time.LocalDateTime

private const val BOUTON = "Voir mon billet"

/** Heure d'Occitanie d'un jour donné, en secondes depuis 1970. */
private fun heure(day: LocalDate, hour: Int, minute: Int): Long = Formats.epochSeconds(day.atTime(hour, minute))

private fun etape(
    kind: VehicleKind,
    from: String,
    to: String,
    start: Long,
    minutes: Int,
    delay: Int = 0,
    stayOnBoard: Boolean = false,
): Leg {
    val transit = kind != VehicleKind.WALK && kind != VehicleKind.BIKE
    return Leg(
        kind = kind,
        line = if (transit) Line(kind, if (kind == VehicleKind.TRAIN) "TER" else "512", "Réseau régional") else null,
        fromName = from,
        toName = to,
        from = GeoPoint(43.6, 3.8),
        to = GeoPoint(43.7, 3.9),
        start = start + delay * 60,
        scheduledStart = start,
        end = start + (delay + minutes) * 60,
        scheduledEnd = start + minutes * 60,
        headsign = if (transit) to else "",
        status = when {
            !transit -> null
            delay > 0 -> RealtimeStatus(StatusKind.LATE, delay)
            else -> RealtimeStatus(StatusKind.THEORETICAL)
        },
        path = emptyList(),
        alerts = emptyList(),
        distanceMeters = if (transit) null else 300,
        tripId = if (transit) "essai-$from" else null,
        trainNumber = if (kind == VehicleKind.TRAIN) "86412" else null,
        stayOnBoard = stayOnBoard,
        // Avec ses arrêts, l'étape montre aussi la ligne « Départs ».
        fromStopId = if (transit) "arret-$from" else null,
        toStopId = if (transit) "arret-$to" else null,
    )
}

private fun trajet(legs: List<Leg>) = Itinerary("essai-billet", legs.first().start, legs.last().end, 1, legs)

/** Le trajet de la maquette : un train, une marche, un car. Données inventées. */
private fun trajetDeLaMaquette(day: LocalDate, delay: Int = 0) = trajet(
    listOf(
        etape(VehicleKind.TRAIN, "Les Tilleuls", "Belleville", heure(day, 8, 5), 109, delay = delay),
        etape(VehicleKind.WALK, "Belleville", "Belleville – Gare routière", heure(day, 9, 54) + delay * 60, 4),
        etape(VehicleKind.COACH, "Belleville – Gare routière", "Gare du Pont", heure(day, 10, 12), 42),
    ),
)

/** Le lien « billet » envoyé à The French Tchou (ticket n° 14) : sa forme, et les étapes qui le proposent. */
class LienBilletTest {
    private val day = LocalDate.of(2026, 12, 20)

    @Test
    fun `le lien a la forme convenue avec The French Tchou`() {
        assertEquals(
            "tchou://billet?date=2026-12-20&de=Montpellier%20St%20Roch&a=Paris%20Gare%20de%20Lyon&heure=08:12",
            TicketLinks.uri(heure(day, 8, 12), "Montpellier St Roch", "Paris Gare de Lyon"),
        )
    }

    @Test
    fun `accents, esperluette, plus et diese sont relus tels quels`() {
        val from = "Nîmes – Pont-du-Gard"
        val to = "Gare A & B + C #2 = 100 %"
        val link = TicketLinks.uri(heure(day, 8, 12), from, to)
        // Relu comme le fait The French Tchou (URLDecoder).
        val params = link.substringAfter('?').split('&').associate {
            it.substringBefore('=') to URLDecoder.decode(it.substringAfter('='), "UTF-8")
        }
        assertEquals(mapOf("date" to "2026-12-20", "de" to from, "a" to to, "heure" to "08:12"), params)
        assertEquals("aucune espace ni « + » ambigu", null, link.firstOrNull { it == ' ' || it == '+' || it == '#' })
    }

    @Test
    fun `la date et l'heure sont celles de Paris, l'ete comme apres minuit`() {
        // 00:30 à Paris le 15 juillet, c'est encore le 14 en heure universelle.
        val summer = Formats.epochSeconds(LocalDateTime.of(2027, 7, 15, 0, 30))
        assertEquals("tchou://billet?date=2027-07-15&de=A&a=B&heure=00:30", TicketLinks.uri(summer, "A", "B"))
    }

    @Test
    fun `un train en retard donne son heure prevue`() {
        val links = TicketLinks.forLegs(trajetDeLaMaquette(day, delay = 25).legs)
        assertEquals("tchou://billet?date=2026-12-20&de=Les%20Tilleuls&a=Belleville&heure=08:05", links.getValue(0))
    }

    @Test
    fun `seuls les trains ont un lien`() {
        val start = heure(day, 8, 0)
        val autres = VehicleKind.entries.filter { it != VehicleKind.TRAIN }.map { etape(it, "A", "B", start, 10) }
        assertEquals(emptyMap<Int, String>(), TicketLinks.forLegs(autres))
        assertEquals(setOf(0), TicketLinks.forLegs(trajetDeLaMaquette(day).legs).keys)
    }

    @Test
    fun `deux trains differents ont chacun leur lien`() {
        val legs = listOf(
            etape(VehicleKind.TRAIN, "A", "B", heure(day, 8, 0), 30),
            etape(VehicleKind.TRAIN, "B", "C", heure(day, 9, 0), 30),
        )
        assertEquals(
            mapOf(
                0 to "tchou://billet?date=2026-12-20&de=A&a=B&heure=08:00",
                1 to "tchou://billet?date=2026-12-20&de=B&a=C&heure=09:00",
            ),
            TicketLinks.forLegs(legs),
        )
    }

    @Test
    fun `rester a bord d'un train qui change de numero donne un seul lien, jusqu'au bout`() {
        val legs = listOf(
            etape(VehicleKind.TRAIN, "A", "B", heure(day, 8, 0), 30),
            etape(VehicleKind.TRAIN, "B", "C", heure(day, 8, 30), 30, stayOnBoard = true),
            etape(VehicleKind.TRAIN, "C", "D", heure(day, 9, 0), 30, stayOnBoard = true),
        )
        assertEquals(mapOf(0 to "tchou://billet?date=2026-12-20&de=A&a=D&heure=08:00"), TicketLinks.forLegs(legs))
    }
}

/** Le bouton « Voir mon billet » dans le détail d'un trajet (ticket n° 14). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = AppDEssai::class, qualifiers = "fr-w412dp-h800dp-xhdpi")
class BoutonBilletTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var server: MockWebServer
    private lateinit var store: Store
    private val app get() = ApplicationProvider.getApplicationContext<DirtyHurryApp>()
    private val tomorrow = LocalDate.now(Formats.ZONE).plusDays(1)
    private val messages = mutableListOf<String>()

    private val from = Place("Les Tilleuls", null, 43.6, 3.8, isStop = false)
    private val to = Place("Gare du Pont", null, 43.7, 3.9, isStop = false)

    @Before
    fun setUp() {
        server = MockWebServer()
        // La recherche ne sert qu'à donner un contexte au détail : le trajet affiché est choisi par l'essai.
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse =
                if (request.requestUrl!!.encodedPath == "/api/v6/plan") {
                    MockResponse()
                        .setBody(javaClass.getResource("/motis/plan_villefranche_ganges_arriver.json")!!.readText())
                        .setHeader("Content-Type", "application/json")
                } else {
                    MockResponse().setResponseCode(404)
                }
        }
        server.start()
        app.getSharedPreferences("dirtyhurry", 0).edit().clear().commit()
        store = Store(app)
    }

    @After
    fun tearDown() {
        runCatching { server.shutdown() }
        RuntimeEnvironment.setFontScale(1f)
    }

    /** Fait comme si The French Tchou était installé ; [avecLien] faux : une version d'avant le lien « billet ». */
    private fun installerTchou(avecLien: Boolean = true) {
        val packages = shadowOf(app.packageManager)
        val activity = ComponentName(TicketLinks.PACKAGE, "${TicketLinks.PACKAGE}.MainActivity")
        packages.addActivityIfNotPresent(activity)
        if (avecLien) {
            // Le même filtre que dans le manifeste de The French Tchou.
            packages.addIntentFilterForActivity(
                activity,
                IntentFilter(Intent.ACTION_VIEW).apply {
                    addCategory(Intent.CATEGORY_DEFAULT)
                    addCategory(Intent.CATEGORY_BROWSABLE)
                    addDataScheme("tchou")
                    addDataAuthority("billet", null)
                },
            )
        }
    }

    private fun model(itinerary: Itinerary): TripSearchViewModel {
        val model = TripSearchViewModel(store, MotisClient(userAgent = "DirtyHurry/test", baseUrl = server.url("/").toString()))
        model.pick(Field.FROM, from)
        model.pick(Field.TO, to)
        model.search()
        val limit = System.currentTimeMillis() + 5_000
        while (model.results.value is ResultsState.Loading) {
            ShadowLooper.idleMainLooper()
            check(System.currentTimeMillis() < limit) { "Recherche jamais finie" }
            Thread.sleep(10)
        }
        model.select(itinerary)
        return model
    }

    private fun afficher(model: TripSearchViewModel, theme: ModeTheme = ModeTheme.CLAIR) {
        compose.setContent {
            DirtyHurryTheme(theme = theme) {
                Surface(color = Kit.couleurs.fond, contentColor = Kit.couleurs.texte) {
                    DetailScreen(model, onBack = {}, onMap = {}, onMessage = { messages += it })
                }
            }
        }
        compose.waitForIdle()
    }

    private fun boutons() = compose.onAllNodesWithText(BOUTON, useUnmergedTree = true)
    private fun bouton() = compose.onNode(hasText(BOUTON) and hasClickAction())

    private fun capture(name: String) {
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/captures/$name.png")
    }

    private fun etoile(label: String) {
        compose.onNodeWithContentDescription(label).performClick()
        compose.waitForIdle()
    }

    @Test
    fun `l'etoile fait apparaitre le bouton sur le train seulement, et la retirer le fait disparaitre`() {
        installerTchou()
        afficher(model(trajetDeLaMaquette(tomorrow)))
        boutons().assertCountEquals(0)

        etoile("Ajouter aux favoris")
        // Un train et un car : un seul bouton.
        boutons().assertCountEquals(1)
        bouton().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        // Sous la ligne « Départs » du train (maquette, variante A).
        val departs = compose.onAllNodesWithText("Départs", substring = true, useUnmergedTree = true)[0].fetchSemanticsNode().boundsInRoot
        assertTrue(bouton().fetchSemanticsNode().boundsInRoot.top >= departs.bottom)
        capture("100-billet-clair")

        etoile("Retirer des favoris")
        boutons().assertCountEquals(0)
    }

    @Test
    fun `toucher le bouton envoie le lien a The French Tchou seulement, avec l'heure prevue`() {
        installerTchou()
        afficher(model(trajetDeLaMaquette(tomorrow, delay = 12)))
        etoile("Ajouter aux favoris")
        val requetes = server.requestCount
        bouton().performScrollTo().performClick()
        compose.waitForIdle()

        val sent = shadowOf(app).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, sent.action)
        assertEquals(TicketLinks.PACKAGE, sent.`package`)
        assertEquals("tchou://billet?date=$tomorrow&de=Les%20Tilleuls&a=Belleville&heure=08:05", sent.dataString)
        assertNull(shadowOf(app).nextStartedActivity)
        assertEquals("aucun appel au serveur en plus", requetes, server.requestCount)
    }

    @Test
    fun `sans The French Tchou, pas de bouton`() {
        afficher(model(trajetDeLaMaquette(tomorrow)))
        etoile("Ajouter aux favoris")
        boutons().assertCountEquals(0)
    }

    @Test
    fun `avec un The French Tchou trop ancien pour le lien, pas de bouton`() {
        installerTchou(avecLien = false)
        afficher(model(trajetDeLaMaquette(tomorrow)))
        etoile("Ajouter aux favoris")
        boutons().assertCountEquals(0)
    }

    @Test
    fun `un trajet favori passe garde le bouton`() {
        installerTchou()
        val itinerary = trajetDeLaMaquette(LocalDate.now(Formats.ZONE).minusDays(1))
        val trip = FavoriteTrip(itinerary, from, to, modes = ModeFilter.ALL_TRANSIT, updatedAt = itinerary.start - 3600)
        store.toggleFavoriteTrip(trip)
        val model = TripSearchViewModel(store, MotisClient(userAgent = "DirtyHurry/test", baseUrl = server.url("/").toString()))
        model.openSavedTrip(trip)
        afficher(model)
        compose.onNodeWithContentDescription("Retirer des favoris").assertIsDisplayed()
        boutons().assertCountEquals(1)
        capture("101-billet-trajet-passe")
    }

    @Test
    fun `en theme sombre`() {
        installerTchou()
        afficher(model(trajetDeLaMaquette(tomorrow)), ModeTheme.SOMBRE)
        etoile("Ajouter aux favoris")
        boutons().assertCountEquals(1)
        capture("102-billet-sombre")
    }

    @Test
    fun `a police 200 %, le bouton grandit avec son texte`() {
        RuntimeEnvironment.setFontScale(2f)
        installerTchou()
        afficher(model(trajetDeLaMaquette(tomorrow)))
        etoile("Ajouter aux favoris")
        bouton().performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        capture("103-billet-200")
    }

    @Test
    @Config(qualifiers = "fr-w844dp-h390dp-land-xhdpi")
    fun `en paysage, le bouton reste atteignable`() {
        installerTchou()
        afficher(model(trajetDeLaMaquette(tomorrow)))
        etoile("Ajouter aux favoris")
        bouton().performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        capture("104-billet-paysage")
    }
}
