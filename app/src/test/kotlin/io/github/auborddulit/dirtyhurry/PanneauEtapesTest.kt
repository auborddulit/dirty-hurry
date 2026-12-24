// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.auborddulit.kit.ModeTheme
import io.github.auborddulit.dirtyhurry.model.Itinerary
import io.github.auborddulit.dirtyhurry.model.ModeFilter
import io.github.auborddulit.dirtyhurry.model.Place
import io.github.auborddulit.dirtyhurry.model.PlanRequest
import io.github.auborddulit.dirtyhurry.model.TripProgress
import io.github.auborddulit.dirtyhurry.motis.MotisClient
import io.github.auborddulit.dirtyhurry.ui.cartetrajet.FitRouteButton
import io.github.auborddulit.dirtyhurry.ui.cartetrajet.TripStepsPanel
import io.github.auborddulit.dirtyhurry.ui.cartetrajet.legPoints
import io.github.auborddulit.dirtyhurry.ui.detail.detailLegs
import io.github.auborddulit.dirtyhurry.ui.theme.DirtyHurryTheme
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Panneau des étapes affiché sous la carte d'un trajet. La carte elle-même ne peut pas être essayée
 * sans téléphone ; le panneau, si : il est affiché seul, avec un vrai trajet enregistré.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = AppDEssai::class, qualifiers = "fr-w390dp-h844dp-xxhdpi")
class PanneauEtapesTest {
    @get:Rule
    val compose = createComposeRule()

    private fun trajet(): Itinerary {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .setBody(javaClass.getResource("/motis/plan_villefranche_ganges_arriver.json")!!.readText())
                .setHeader("Content-Type", "application/json"),
        )
        server.start()
        val client = MotisClient(userAgent = "DirtyHurry/test (+https://example.invalid)", baseUrl = server.url("/").toString())
        val from = Place("Villefranche - Vernet-les-Bains", null, 42.59, 2.37, isStop = false)
        val to = Place("GANGES - MAIRIE", null, 43.93, 3.70, isStop = false)
        return runBlocking { client.plan(PlanRequest(from, to, 0, true, ModeFilter.ALL_TRANSIT)) }
            .itineraries.first { it.transfers >= 1 }
            .also { server.shutdown() }
    }

    @Test
    fun `le panneau liste les etapes, en montre une, se reduit et se rouvre`() {
        val itinerary = trajet()
        val legs = detailLegs(itinerary)
        var shown by mutableStateOf<Int?>(null)
        var open by mutableStateOf(true)
        compose.setContent {
            DirtyHurryTheme(theme = ModeTheme.CLAIR) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                    TripStepsPanel(
                        itinerary = itinerary, legs = legs, shownLeg = shown, open = open, listMaxHeight = 420.dp,
                        onToggle = { open = !open }, onSetOpen = { open = it },
                        onShowLeg = { shown = if (shown == it) null else it },
                    )
                }
            }
        }
        // Chaque étape a son lieu de départ, et la dernière ligne est l'arrivée.
        val premiere = legs.first()
        assertTrue(compose.onAllNodesWithText(premiere.fromName, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(compose.onAllNodesWithText(legs.last().toName, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        compose.onRoot().captureRoboImage("build/captures/20-carte-panneau.png")

        // Toucher une étape la désigne à la carte ; la retoucher revient au trajet entier.
        val indexTransport = legs.indexOfFirst { it.isTransit }
        val nom = legs[indexTransport].fromName
        compose.onAllNodesWithText(nom, useUnmergedTree = true)[0].performClick()
        compose.waitForIdle()
        assertTrue(shown != null)
        assertTrue(legPoints(legs[shown!!]).size >= 2)
        compose.onRoot().captureRoboImage("build/captures/21-carte-panneau-etape.png")
        compose.onAllNodesWithText(nom, useUnmergedTree = true)[0].performClick()
        compose.waitForIdle()
        assertEquals(null, shown)

        // La poignée réduit le panneau : le résumé reste, les étapes disparaissent.
        compose.onNodeWithContentDescription("Réduire les étapes").performClick()
        compose.waitForIdle()
        assertFalse(open)
        assertTrue(compose.onAllNodesWithText(legs.last().toName, useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        compose.onRoot().captureRoboImage("build/captures/22-carte-panneau-reduit.png")
        compose.onNodeWithContentDescription("Afficher les étapes").performClick()
        compose.waitForIdle()
        assertTrue(open)
    }

    @Test
    fun `le panneau dit ou l'on se trouve sur le trajet`() {
        val itinerary = trajet()
        val legs = detailLegs(itinerary)
        val index = legs.indexOfFirst { it.isTransit && it.intermediateStops.any { stop -> stop.point != null } }
        val stop = legs[index].intermediateStops.first { it.point != null }
        // Une position posée sur un arrêt traversé : le calcul doit retrouver l'étape et l'arrêt.
        val here = TripProgress.locate(legs, stop.point!!)!!
        assertEquals(index, here.legIndex)
        assertEquals(stop.name, here.atStop)
        compose.setContent {
            DirtyHurryTheme(theme = ModeTheme.CLAIR) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                    TripStepsPanel(
                        itinerary = itinerary, legs = legs, shownLeg = null, open = true, listMaxHeight = 420.dp,
                        onToggle = { }, onSetOpen = { }, onShowLeg = { }, here = here,
                    )
                }
            }
        }
        assertTrue(
            compose.onAllNodesWithText("Tu es ici, à ${stop.name}", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty(),
        )
        compose.onRoot().captureRoboImage("build/captures/23-carte-panneau-position.png")
    }

    @Test
    fun le_bouton_de_vue_d_ensemble_n_apparait_que_si_la_carte_a_bouge() {
        var visible by mutableStateOf(false)
        var touches = 0
        compose.setContent {
            DirtyHurryTheme(theme = ModeTheme.CLAIR) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomEnd) {
                    FitRouteButton(visible = visible, onClick = { touches++ })
                }
            }
        }
        compose.onNodeWithContentDescription("Voir tout le trajet").assertDoesNotExist()
        visible = true
        compose.onNodeWithContentDescription("Voir tout le trajet").performClick()
        assertEquals(1, touches)
    }
}
