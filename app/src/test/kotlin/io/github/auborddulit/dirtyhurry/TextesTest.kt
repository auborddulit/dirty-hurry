// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.auborddulit.dirtyhurry

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.auborddulit.kit.Kit
import io.github.auborddulit.kit.ModeTheme
import io.github.auborddulit.dirtyhurry.data.FavoriteTrip
import io.github.auborddulit.dirtyhurry.model.Departure
import io.github.auborddulit.dirtyhurry.model.Formats
import io.github.auborddulit.dirtyhurry.model.GeoPoint
import io.github.auborddulit.dirtyhurry.model.Itinerary
import io.github.auborddulit.dirtyhurry.model.ItineraryStatus
import io.github.auborddulit.dirtyhurry.model.Leg
import io.github.auborddulit.dirtyhurry.model.Line
import io.github.auborddulit.dirtyhurry.model.ModeFilter
import io.github.auborddulit.dirtyhurry.model.Place
import io.github.auborddulit.dirtyhurry.model.RealtimeStatus
import io.github.auborddulit.dirtyhurry.model.StatusKind
import io.github.auborddulit.dirtyhurry.model.VehicleKind
import io.github.auborddulit.dirtyhurry.ui.components.DepartureCompactRow
import io.github.auborddulit.dirtyhurry.ui.components.DepartureRow
import io.github.auborddulit.dirtyhurry.ui.components.TripCard
import io.github.auborddulit.dirtyhurry.ui.components.cancelledRes
import io.github.auborddulit.dirtyhurry.ui.components.commaList
import io.github.auborddulit.dirtyhurry.ui.components.itineraryStatusText
import io.github.auborddulit.dirtyhurry.ui.components.lineName
import io.github.auborddulit.dirtyhurry.ui.favoris.FavoriteTripCard
import io.github.auborddulit.dirtyhurry.ui.theme.DirtyHurryTheme
import java.time.LocalDateTime
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Accords, pluriels et « maintenant », en français et en anglais (ticket n° 33). Données fictives. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = AppDEssai::class, qualifiers = "fr-w390dp-h844dp-xxhdpi")
class TextesTest {
    @get:Rule
    val compose = createComposeRule()

    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val depart = Formats.epochSeconds(LocalDateTime.of(2026, 12, 14, 17, 30))
    private val car = Line(VehicleKind.COACH, "608", "Réseau fictif")

    @After
    fun tearDown() = RuntimeEnvironment.setFontScale(1f)

    /** Le même départ aux quatre endroits : écran d'un arrêt, arrêt favori, trajet proposé, trajet favori. */
    private fun afficherLesQuatre(now: Long) {
        val departure = Departure(
            tripId = "t", time = depart, scheduledTime = depart, line = car, destination = "Le Vigan",
            status = RealtimeStatus(StatusKind.ON_TIME),
        )
        val leg = Leg(
            kind = VehicleKind.COACH, line = car, fromName = "Les Tilleuls", toName = "Gare du Pont",
            from = GeoPoint(43.6, 3.8), to = GeoPoint(43.7, 3.9),
            start = depart, scheduledStart = depart, end = depart + 2940, scheduledEnd = depart + 2940,
            headsign = "Le Vigan", status = RealtimeStatus(StatusKind.ON_TIME), path = emptyList(), alerts = emptyList(),
            distanceMeters = null, tripId = "t",
        )
        val itinerary = Itinerary("i", leg.start, leg.end, 0, listOf(leg))
        val favorite = FavoriteTrip(
            itinerary = itinerary,
            from = Place("Les Tilleuls", "A", 43.6, 3.8), to = Place("Gare du Pont", "B", 43.7, 3.9),
            modes = ModeFilter.ALL_TRANSIT, updatedAt = now,
        )
        compose.setContent {
            DirtyHurryTheme(theme = ModeTheme.CLAIR) {
                Surface(Modifier.fillMaxSize(), color = Kit.couleurs.fond, contentColor = Kit.couleurs.texte) {
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                        DepartureRow(departure, now = now)
                        DepartureCompactRow(departure, now = now)
                        TripCard(itinerary, highlighted = false, now = now, onClick = {})
                        FavoriteTripCard(favorite, now = now, onClick = {}, onSearchAgain = {}, onDelete = {})
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun compter(text: String, attendu: Int) = compose.onAllNodesWithText(text, useUnmergedTree = true).assertCountEquals(attendu)

    @Test
    fun `a moins d'une minute du depart, maintenant aux quatre endroits`() {
        afficherLesQuatre(now = depart - 59)
        compter("maintenant", 4)
        compter("dans\u00A00\u00A0min", 0)
        // Le lecteur d'écran aussi : deux lignes de départ, puis la carte du trajet favori.
        compose.onAllNodesWithContentDescription("Car 608 direction Le Vigan, maintenant, à 17:30", substring = true).assertCountEquals(2)
        compose.onAllNodesWithContentDescription("Départ maintenant, à 17:30", substring = true).assertCountEquals(1)
        compose.onRoot().captureRoboImage("build/captures/33-maintenant.png")
    }

    @Test
    fun `a une minute du depart, dans 1 min`() {
        afficherLesQuatre(now = depart - 60)
        compter("dans\u00A01\u00A0min", 4)
        compter("maintenant", 0)
    }

    @Test
    fun `maintenant a police 200 pour cent`() {
        RuntimeEnvironment.setFontScale(2f)
        afficherLesQuatre(now = depart)
        compter("maintenant", 4)
        compose.onRoot().captureRoboImage("build/captures/33-maintenant-200.png")
    }

    @Test
    @Config(qualifiers = "en-w390dp-h844dp-xxhdpi")
    fun `en anglais, now`() {
        afficherLesQuatre(now = depart)
        compter("now", 4)
        compose.onRoot().captureRoboImage("build/captures/33-maintenant-anglais.png")
    }

    @Test
    fun `supprime s'accorde avec le nom du vehicule`() {
        val ligne = Line(VehicleKind.OTHER, "5")
        fun phrase(line: Line, masculine: Int, feminine: Int) = context.getString(cancelledRes(line, masculine, feminine), lineName(context, line))
        listOf(
            R.string.trip_line_cancelled to R.string.trip_line_cancelled_feminine,
            R.string.notif_cancelled_title to R.string.notif_cancelled_title_feminine,
            R.string.notif_trip_cancelled_text to R.string.notif_trip_cancelled_text_feminine,
        ).forEach { (masculine, feminine) ->
            assertEquals("Ligne 5 supprimée", phrase(ligne, masculine, feminine))
            assertEquals("Car 608 supprimé", phrase(car, masculine, feminine))
        }
        assertEquals(
            "Ligne 5 est supprimée. Cherche un autre trajet.",
            phrase(ligne, R.string.detail_alert_cancelled, R.string.detail_alert_cancelled_feminine),
        )
        compose.setContent {
            Column {
                Text(itineraryStatusText(ItineraryStatus(StatusKind.CANCELLED, 0, ligne)))
                Text(itineraryStatusText(ItineraryStatus(StatusKind.CANCELLED, 0, car)))
                Text(commaList(listOf("Car 608", "Train TER", "À pied")))
            }
        }
        compter("Ligne 5 supprimée", 1)
        compter("Car 608 supprimé", 1)
        compter("Car 608, Train TER, À pied", 1)
    }

    private fun carteDesArrets(count: Int) = context.resources.getQuantityString(R.plurals.map_stops_description, count, count).substringBefore('.')

    @Test
    fun `la carte des arrets a son singulier`() {
        assertEquals("Carte de 1 arrêt autour de toi", carteDesArrets(1))
        assertEquals("Carte des 12 arrêts autour de toi", carteDesArrets(12))
        assertEquals("Le point qui sépare deux textes garde son espace", "1\u00A0h · ", context.getString(R.string.followed_by_dot, "1\u00A0h"))
    }

    @Test
    @Config(qualifiers = "en")
    fun `la carte des arrets a son singulier en anglais`() {
        assertEquals("Map of the 1 stop around you", carteDesArrets(1))
        assertEquals("Map of the 12 stops around you", carteDesArrets(12))
    }
}
