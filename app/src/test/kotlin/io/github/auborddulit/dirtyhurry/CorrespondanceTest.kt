// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry

import androidx.compose.material3.Surface
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.auborddulit.kit.Kit
import io.github.auborddulit.kit.ModeTheme
import io.github.auborddulit.dirtyhurry.data.Store
import io.github.auborddulit.dirtyhurry.model.Connections
import io.github.auborddulit.dirtyhurry.model.Formats
import io.github.auborddulit.dirtyhurry.model.GeoPoint
import io.github.auborddulit.dirtyhurry.model.Itinerary
import io.github.auborddulit.dirtyhurry.model.Leg
import io.github.auborddulit.dirtyhurry.model.Line
import io.github.auborddulit.dirtyhurry.model.ModeFilter
import io.github.auborddulit.dirtyhurry.model.Place
import io.github.auborddulit.dirtyhurry.model.PlanRequest
import io.github.auborddulit.dirtyhurry.model.RealtimeStatus
import io.github.auborddulit.dirtyhurry.model.StatusKind
import io.github.auborddulit.dirtyhurry.model.TightConnection
import io.github.auborddulit.dirtyhurry.model.VehicleKind
import io.github.auborddulit.dirtyhurry.motis.MotisClient
import io.github.auborddulit.dirtyhurry.ui.components.TripCard
import io.github.auborddulit.dirtyhurry.ui.detail.DetailScreen
import io.github.auborddulit.dirtyhurry.ui.itineraire.TripSearchViewModel
import io.github.auborddulit.dirtyhurry.ui.theme.DirtyHurryTheme
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Numéro du train et correspondance courte (ticket n° 72). Données inventées, sauf la réponse d'exemple. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = AppDEssai::class, qualifiers = "fr-w390dp-h844dp-xxhdpi")
class CorrespondanceTest {
    @get:Rule
    val compose = createComposeRule()

    @After
    fun tearDown() {
        RuntimeEnvironment.setFontScale(1f)
    }

    /** Demain à 08:05, pour que le trajet ne soit jamais passé. */
    private val base = Formats.epochSeconds(java.time.LocalDate.now(Formats.ZONE).plusDays(1).atTime(8, 5))

    private fun etape(
        kind: VehicleKind,
        from: String,
        to: String,
        start: Int,
        end: Int,
        number: String? = null,
        cancelled: Boolean = false,
    ): Leg {
        val transit = kind != VehicleKind.WALK
        return Leg(
            kind = kind,
            line = if (transit) Line(kind, "TER", "Réseau régional") else null,
            fromName = from,
            toName = to,
            from = GeoPoint(44.0, 3.0),
            to = GeoPoint(44.1, 3.1),
            start = base + start * 60L,
            scheduledStart = base + start * 60L,
            end = base + end * 60L,
            scheduledEnd = base + end * 60L,
            headsign = to,
            status = if (!transit) null else RealtimeStatus(if (cancelled) StatusKind.CANCELLED else StatusKind.THEORETICAL),
            path = emptyList(),
            alerts = emptyList(),
            distanceMeters = null,
            trainNumber = number,
        )
    }

    private fun trajet(vararg legs: Leg) =
        Itinerary("essai", legs.first().start, legs.last().end, legs.count { it.isTransit } - 1, legs.toList())

    /** Deux correspondances courtes (7 min puis 4 min) ; le car n'a pas de numéro. */
    private fun deuxCourtes() = trajet(
        etape(VehicleKind.TRAIN, "Les Tilleuls", "Belleville", 0, 109, number = "86412"),
        etape(VehicleKind.WALK, "Belleville", "Belleville", 109, 111),
        etape(VehicleKind.TRAIN, "Belleville", "Gare du Pont", 116, 169, number = "4311"),
        etape(VehicleKind.COACH, "Gare du Pont", "Le Moulin", 173, 200),
    )

    private fun correspondance(gap: Int) = Connections.tight(
        listOf(
            etape(VehicleKind.TRAIN, "A", "B", 0, 30),
            etape(VehicleKind.COACH, "B", "C", 30 + gap, 90),
        ),
    )

    @Test
    fun `9 minutes donne l'alerte, 10 minutes non`() {
        assertEquals(listOf(TightConnection(1, "B", 9, compromised = false)), correspondance(9))
        assertTrue(correspondance(10).isEmpty())
        assertEquals(listOf(TightConnection(1, "B", 0, compromised = false)), correspondance(0))
    }

    @Test
    fun `un depart avant l'arrivee rend la correspondance compromise`() {
        assertTrue(correspondance(-3).single().compromised)
    }

    @Test
    fun `rien pour un trajet direct, un vehicule supprime ou quand on reste a bord`() {
        assertTrue(Connections.tight(listOf(etape(VehicleKind.TRAIN, "A", "B", 0, 30))).isEmpty())
        val first = etape(VehicleKind.TRAIN, "A", "B", 0, 30)
        assertTrue(Connections.tight(listOf(first, etape(VehicleKind.COACH, "B", "C", 33, 90, cancelled = true))).isEmpty())
        assertTrue(Connections.tight(listOf(first, etape(VehicleKind.COACH, "B", "C", 30, 90).copy(stayOnBoard = true))).isEmpty())
    }

    @Test
    fun `le numero se lit dans la reponse du serveur, pour les trains seulement`() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody(javaClass.getResource("/motis/plan_villefranche_ganges_arriver.json")!!.readText()))
        server.start()
        val client = MotisClient(userAgent = "DirtyHurry/test", baseUrl = server.url("/").toString())
        val from = Place("Villefranche", null, 42.59, 2.37, isStop = false)
        val to = Place("Ganges", null, 43.93, 3.70, isStop = false)
        val legs = runBlocking { client.plan(PlanRequest(from, to, 0, true, ModeFilter.ALL_TRANSIT)) }
            .itineraries.flatMap { it.legs }
        server.shutdown()
        assertTrue(legs.any { it.trainNumber == "876414" })
        legs.filter { it.kind == VehicleKind.COACH || it.kind == VehicleKind.BUS || it.kind == VehicleKind.TRAM }
            .also { assertTrue(it.isNotEmpty()) }
            .forEach { assertNull(it.trainNumber) }
    }

    @Test
    fun `le numero est garde avec un trajet favori`() {
        val context = ApplicationProvider.getApplicationContext<DirtyHurryApp>()
        val prefs = context.getSharedPreferences("dirtyhurry", 0)
        prefs.edit().clear().putString("saved_trips", javaClass.getResource("/enregistrement/saved_trips_2026-12_numero.json")!!.readText()).commit()
        val trip = Store(context) { 1_797_240_000L }.favoriteTrips.value.first()
        assertEquals("876414", trip.itinerary.legs.first { it.isTransit }.trainNumber)
    }

    private fun texte(text: String) = compose.onAllNodesWithText(text, useUnmergedTree = true).fetchSemanticsNodes().size

    private fun afficherDetail(itinerary: Itinerary, theme: ModeTheme, name: String) {
        val app = ApplicationProvider.getApplicationContext<DirtyHurryApp>()
        app.getSharedPreferences("dirtyhurry", 0).edit().clear().commit()
        val server = MockWebServer()
        server.start()
        val model = TripSearchViewModel(Store(app), MotisClient(userAgent = "DirtyHurry/test", baseUrl = server.url("/").toString()))
        model.select(itinerary)
        compose.setContent {
            DirtyHurryTheme(theme = theme) {
                Surface(color = Kit.couleurs.fond, contentColor = Kit.couleurs.texte) {
                    DetailScreen(model, onBack = {}, onMap = {}, onMessage = {})
                }
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/captures/$name.png")
    }

    private fun verifierDetail() {
        assertEquals(1, texte("Correspondance courte à Belleville\u00A0: 7\u00A0min"))
        assertEquals(1, texte("Correspondance courte à Gare du Pont\u00A0: 4\u00A0min"))
        assertEquals(1, texte("Correspondance courte\u00A0: 7\u00A0min"))
        assertEquals(1, texte("Correspondance courte\u00A0: 4\u00A0min"))
        assertEquals(1, texte("Train n°\u00A086412 · Réseau régional"))
        assertEquals(1, texte("Train n°\u00A04311 · Réseau régional"))
        // Sans numéro, l'ancienne ligne.
        assertEquals(1, texte("Car · Réseau régional"))
    }

    @Test
    fun `detail clair`() {
        afficherDetail(deuxCourtes(), ModeTheme.CLAIR, "72-detail-clair")
        verifierDetail()
    }

    @Test
    fun `detail sombre`() {
        afficherDetail(deuxCourtes(), ModeTheme.SOMBRE, "72-detail-sombre")
        verifierDetail()
    }

    @Test
    fun `detail a 200 pour cent`() {
        RuntimeEnvironment.setFontScale(2f)
        afficherDetail(deuxCourtes(), ModeTheme.CLAIR, "72-detail-200")
        verifierDetail()
    }

    @Test
    @Config(qualifiers = "fr-w844dp-h390dp-land-xxhdpi")
    fun `detail en paysage`() {
        afficherDetail(deuxCourtes(), ModeTheme.CLAIR, "72-detail-paysage")
        verifierDetail()
    }

    @Test
    fun `detail compromis, sans dire que la correspondance reste possible`() {
        val first = etape(VehicleKind.TRAIN, "A", "B", 0, 40)
            .copy(status = RealtimeStatus(StatusKind.LATE, 10), scheduledEnd = base + 30 * 60L)
        afficherDetail(trajet(first, etape(VehicleKind.COACH, "B", "C", 37, 90)), ModeTheme.CLAIR, "72-detail-compromis")
        assertEquals(1, texte("Correspondance compromise à B"))
        assertEquals(1, texte("Correspondance compromise"))
        assertEquals(0, compose.onAllNodesWithText("reste possible", substring = true, useUnmergedTree = true).fetchSemanticsNodes().size)
    }

    private fun afficherCartes(theme: ModeTheme, name: String) {
        val direct = trajet(etape(VehicleKind.TRAIN, "Les Tilleuls", "Gare du Pont", 0, 214))
        compose.setContent {
            DirtyHurryTheme(theme = theme) {
                Surface(color = Kit.couleurs.fond, contentColor = Kit.couleurs.texte) {
                    androidx.compose.foundation.layout.Column {
                        TripCard(deuxCourtes(), highlighted = true, now = base, onClick = {}, recommendedLabel = "Le plus rapide")
                        TripCard(direct, highlighted = false, now = base, onClick = {})
                    }
                }
            }
        }
        compose.waitForIdle()
        // Une seule étiquette sur la carte aux deux correspondances, aucune sur le trajet direct.
        assertEquals(1, texte("Correspondance courte"))
        compose.onRoot().captureRoboImage("build/captures/$name.png")
    }

    @Test
    fun `cartes claires`() = afficherCartes(ModeTheme.CLAIR, "72-cartes-clair")

    @Test
    fun `cartes sombres`() = afficherCartes(ModeTheme.SOMBRE, "72-cartes-sombre")

    @Test
    fun `cartes a 200 pour cent`() {
        RuntimeEnvironment.setFontScale(2f)
        afficherCartes(ModeTheme.CLAIR, "72-cartes-200")
    }

    @Test
    @Config(qualifiers = "fr-w844dp-h390dp-land-xxhdpi")
    fun `cartes en paysage`() = afficherCartes(ModeTheme.CLAIR, "72-cartes-paysage")

    /** Critère 8 : à 12 minutes du départ, le compte à rebours et l'étiquette tiennent sur la même carte. */
    private fun afficherCarteBientot(theme: ModeTheme, name: String) {
        compose.setContent {
            DirtyHurryTheme(theme = theme) {
                Surface(color = Kit.couleurs.fond, contentColor = Kit.couleurs.texte) {
                    TripCard(deuxCourtes(), highlighted = true, now = base - 12 * 60L, onClick = {}, recommendedLabel = "Le plus rapide")
                }
            }
        }
        compose.waitForIdle()
        fun noeud(text: String) = compose.onAllNodesWithText(text, useUnmergedTree = true)[0].fetchSemanticsNode().boundsInRoot
        assertEquals(1, texte("dans\u00A012\u00A0min"))
        assertEquals(1, texte("Correspondance courte"))
        val heures = noeud("08:05 → 11:25")
        val compte = noeud("dans\u00A012\u00A0min")
        assertTrue("« dans 12 min » est à droite des heures", compte.left > heures.right && compte.top < heures.bottom)
        assertTrue("l'étiquette est sous les heures", noeud("Correspondance courte").top > heures.bottom)
        compose.onRoot().captureRoboImage("build/captures/$name.png")
    }

    @Test
    fun `carte a 12 minutes du depart, claire`() = afficherCarteBientot(ModeTheme.CLAIR, "72-carte-12-min-clair")

    @Test
    fun `carte a 12 minutes du depart, sombre`() = afficherCarteBientot(ModeTheme.SOMBRE, "72-carte-12-min-sombre")
}
