// Padpermi — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.padpermi

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.auborddulit.padpermi.ui.detail.DetailScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.auborddulit.padpermi.data.Store
import io.github.auborddulit.padpermi.data.ThemeChoice
import io.github.auborddulit.padpermi.model.Itinerary
import io.github.auborddulit.padpermi.model.Place
import io.github.auborddulit.padpermi.motis.MotisClient
import io.github.auborddulit.padpermi.model.Formats
import io.github.auborddulit.padpermi.model.GeoPoint
import io.github.auborddulit.padpermi.ui.components.ScreenHeader
import io.github.auborddulit.padpermi.ui.itineraire.Field
import io.github.auborddulit.padpermi.ui.itineraire.ResultsState
import io.github.auborddulit.padpermi.ui.itineraire.TripSearchViewModel
import io.github.auborddulit.padpermi.ui.theme.PadpermiTheme
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

/**
 * Captures du lot graphique (tickets n° 37 à 43) : en-têtes sur une ligne, étoiles de favori,
 * liste des trajets, formulaire d'itinéraire et accueil vide, à police normale et à 200 %.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = AppDEssai::class, qualifiers = "fr-w390dp-h844dp-xxhdpi")
class LotGraphiqueTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var server: MockWebServer
    private lateinit var store: Store

    private val villefranche = Place("Villefranche - Vernet-les-Bains", null, 42.59, 2.37, isStop = false)
    private val ganges = Place("GANGES - MAIRIE", null, 43.93, 3.70, isStop = false)

    @Before
    fun setUp() {
        server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse =
                if (request.requestUrl!!.encodedPath == "/api/v6/plan") planDeDemain() else MockResponse().setResponseCode(404)
        }
        server.start()
        val app = ApplicationProvider.getApplicationContext<PadpermiApp>()
        app.getSharedPreferences("padpermi", 0).edit().clear().commit()
        store = Store(app)
    }

    @After
    fun tearDown() {
        runCatching { server.shutdown() }
        RuntimeEnvironment.setFontScale(1f)
    }

    private fun resource(name: String) = javaClass.getResource("/motis/$name")!!.readText()

    /** Le trajet Villefranche → Ganges enregistré le 14 décembre, décalé à demain : l'app écarte les départs passés. */
    private fun planDeDemain(): MockResponse {
        val shift = ChronoUnit.DAYS.between(LocalDate.of(2026, 12, 14), LocalDate.now(ZoneOffset.UTC).plusDays(1))
        val body = Regex("""(\d{4}-\d{2}-\d{2})T""").replace(resource("plan_villefranche_ganges_arriver.json")) { match ->
            LocalDate.parse(match.groupValues[1]).plusDays(shift).toString() + "T"
        }
        return MockResponse().setBody(body).setHeader("Content-Type", "application/json")
    }

    private fun model() = TripSearchViewModel(store, MotisClient(userAgent = "Padpermi/test", baseUrl = server.url("/").toString()))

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

    /** Recherche Villefranche → Ganges, puis choix du premier trajet avec correspondance. */
    private fun choisirTrajet(model: TripSearchViewModel): Itinerary {
        model.pick(Field.FROM, villefranche)
        model.pick(Field.TO, ganges)
        model.search()
        attendre { model.results.value !is ResultsState.Loading }
        val itinerary = (model.results.value as ResultsState.Loaded).itineraries.first { it.transfers >= 1 }
        model.select(itinerary)
        return itinerary
    }

    private fun capture(name: String) {
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/captures/$name.png")
    }

    // ----- En-têtes sans maquette (ticket n° 37)

    /**
     * Les deux cartes ne peuvent pas s'afficher ici : MapLibre a besoin de sa bibliothèque native, absente
     * sans téléphone. On montre leur en-tête seul, avec les mêmes textes, au-dessus d'une zone grise.
     */
    private fun enTeteDeCarte(title: String, subtitle: String?) {
        compose.setContent {
            PadpermiTheme(theme = ThemeChoice.LIGHT) {
                Column(Modifier.fillMaxSize()) {
                    ScreenHeader(title, subtitle, onBack = {})
                    Box(Modifier.fillMaxSize().background(Color.LightGray))
                }
            }
        }
    }

    @Test
    fun `carte du trajet, en-tete sur une ligne`() {
        val model = model()
        val itinerary = choisirTrajet(model)
        val context = ApplicationProvider.getApplicationContext<PadpermiApp>()
        enTeteDeCarte(
            context.getString(R.string.route_from_to, villefranche.name, ganges.name),
            context.getString(R.string.time_range, Formats.hourMinute(itinerary.start), Formats.hourMinute(itinerary.end)),
        )
        compose.onNodeWithContentDescription("Retour").assertExists()
        capture("60-carte-trajet-en-tete")
    }

    @Test
    fun `carte des arrets, en-tete sur une ligne`() {
        enTeteDeCarte(ApplicationProvider.getApplicationContext<PadpermiApp>().getString(R.string.nearby_title), null)
        compose.onNodeWithContentDescription("Retour").assertExists()
        capture("61-carte-arrets-en-tete")
    }

    // ----- Étoile du trajet dans l'en-tête du détail (ticket n° 43)

    private fun afficherDetail(model: TripSearchViewModel, messages: MutableList<String> = mutableListOf()) {
        compose.setContent {
            PadpermiTheme(theme = ThemeChoice.LIGHT) {
                DetailScreen(model, onBack = {}, onMap = {}, onMessage = { messages += it })
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun `detail, l'etoile du trajet est dans l'en-tete, en contour puis pleine`() {
        val model = model()
        choisirTrajet(model)
        val messages = mutableListOf<String>()
        afficherDetail(model, messages)
        // Plus de bouton « Ajouter aux favoris » en bas ; « Mettre à jour » reste.
        compose.onNodeWithText("Ajouter aux favoris", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("Mettre à jour", useUnmergedTree = true).assertExists()
        compose.onNodeWithContentDescription("Partager").assertIsDisplayed()
        compose.onNodeWithContentDescription("Ajouter au calendrier").assertIsDisplayed()
        capture("62-detail-non-favori")

        compose.onNodeWithContentDescription("Ajouter aux favoris").assertIsDisplayed().performClick()
        compose.waitForIdle()
        assertEquals(listOf("Trajet ajouté aux favoris."), messages)
        assertEquals(1, store.favoriteTrips.value.size)
        compose.onNodeWithContentDescription("Retirer des favoris").assertIsDisplayed()
        capture("63-detail-favori")

        compose.onNodeWithContentDescription("Retirer des favoris").performClick()
        compose.waitForIdle()
        assertEquals("Trajet retiré des favoris.", messages.last())
        assertTrue(store.favoriteTrips.value.isEmpty())
    }

    @Test
    fun `detail d'un trajet depuis ma position, pas d'etoile`() {
        val model = TripSearchViewModel(
            store,
            MotisClient(userAgent = "Padpermi/test", baseUrl = server.url("/").toString()),
            locate = { GeoPoint(42.59, 2.37) },
        )
        model.pickPosition(Field.FROM, "Ma position")
        model.pick(Field.TO, ganges)
        model.search()
        attendre { model.results.value is ResultsState.Loaded }
        model.select((model.results.value as ResultsState.Loaded).itineraries.first())
        assertFalse(model.canBeFavorite())
        afficherDetail(model)
        compose.onNodeWithContentDescription("Partager").assertIsDisplayed()
        compose.onNodeWithContentDescription("Ajouter aux favoris").assertDoesNotExist()
        compose.onNodeWithContentDescription("Retirer des favoris").assertDoesNotExist()
        capture("64-detail-sans-etoile")
    }

    @Test
    @Config(qualifiers = "fr-w360dp-h800dp-xxhdpi")
    fun `detail sur 360 dp a police 200 %, la fleche, l'heure et les trois boutons tiennent sur la ligne`() {
        RuntimeEnvironment.setFontScale(2f)
        val model = model()
        choisirTrajet(model)
        afficherDetail(model)
        val back = compose.onNodeWithContentDescription("Retour").fetchSemanticsNode().boundsInRoot
        listOf("Ajouter aux favoris", "Partager", "Ajouter au calendrier").forEach { label ->
            val bounds = compose.onNodeWithContentDescription(label).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            assertEquals("$label sur la ligne de la flèche", back.top, bounds.top, 1f)
        }
        capture("65-detail-360-200")
    }
}
