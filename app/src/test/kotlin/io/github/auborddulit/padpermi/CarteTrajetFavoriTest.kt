// Padpermi — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.padpermi

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.auborddulit.kit.Kit
import io.github.auborddulit.kit.ModeTheme
import io.github.auborddulit.padpermi.data.FavoriteTrip
import io.github.auborddulit.padpermi.data.FavoriteTrips
import io.github.auborddulit.padpermi.model.Formats
import io.github.auborddulit.padpermi.model.ModeFilter
import io.github.auborddulit.padpermi.model.Place
import io.github.auborddulit.padpermi.model.PlanRequest
import io.github.auborddulit.padpermi.motis.MotisClient
import io.github.auborddulit.padpermi.ui.favoris.FavoriteTripCard
import io.github.auborddulit.padpermi.ui.theme.PadpermiTheme
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

/**
 * Carte d'un trajet favori à l'accueil (ticket n° 46, qui reprend le n° 39), affichée seule avec une heure choisie :
 * moins d'une heure avant le départ, plus d'une heure, la veille, pendant le trajet, après l'arrivée.
 * Le trajet est Sud de France → Le Vigan, 11:51 → 14:09 (tram 1 puis car 608 en retard de 4 min), données fictives.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = AppDEssai::class, qualifiers = "fr-w390dp-h844dp-xxhdpi")
class CarteTrajetFavoriTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var server: MockWebServer
    private lateinit var trip: FavoriteTrip
    private var searchedAgain = 0

    @Before
    fun setUp() {
        // La réponse d'exemple (14 décembre 2026) est déplacée à demain.
        val shift = ChronoUnit.DAYS.between(LocalDate.of(2026, 12, 14), LocalDate.now(ZoneOffset.UTC).plusDays(1))
        val body = Regex("""(\d{4}-\d{2}-\d{2})T""").replace(javaClass.getResource("/motis/plan_retard_retouche.json")!!.readText()) {
            LocalDate.parse(it.groupValues[1]).plusDays(shift).toString() + "T"
        }
        server = MockWebServer()
        server.enqueue(MockResponse().setBody(body))
        server.start()
        val motis = MotisClient(userAgent = "Padpermi/test", baseUrl = server.url("/").toString())
        val request = PlanRequest(
            Place("Sud de France", "gare_sdf", 43.59, 3.92), Place("Le Vigan", "le_vigan", 43.99, 3.60),
            0, arriveBy = false, modes = ModeFilter.ALL_TRANSIT,
        )
        val itinerary = runBlocking { motis.plan(request) }.itineraries.single()
        trip = FavoriteTrips.create(request, itinerary, longWalk = false, communes = emptyMap(), updatedAt = 0)!!
        assertEquals("11:51", Formats.hourMinute(trip.itinerary.start))
        assertEquals("14:09", Formats.hourMinute(trip.itinerary.end))
    }

    @After
    fun tearDown() {
        RuntimeEnvironment.setFontScale(1f)
        runCatching { server.shutdown() }
    }

    private val start get() = trip.itinerary.start

    /** Affiche la carte à l'heure [at] ; renvoie de quoi faire avancer l'horloge. */
    private fun afficher(at: Long, shown: FavoriteTrip = trip): (Long) -> Unit {
        var now by mutableLongStateOf(at)
        compose.setContent {
            PadpermiTheme(theme = ModeTheme.CLAIR) {
                Surface(Modifier.fillMaxSize(), color = Kit.couleurs.fond, contentColor = Kit.couleurs.texte) {
                    Column(Modifier.padding(16.dp)) {
                        FavoriteTripCard(shown, now = now, onClick = {}, onSearchAgain = { searchedAgain++ }, onDelete = {})
                    }
                }
            }
        }
        compose.waitForIdle()
        return { now = it }
    }

    // Le jour, déjà lu dans la phrase de la carte, est caché au lecteur d'écran : on vérifie qu'il existe.
    private fun texte(text: String, substring: Boolean = false) =
        compose.onNodeWithText(text, substring = substring, useUnmergedTree = true)

    private fun capture(name: String) {
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/captures/$name.png")
    }

    @Test
    fun `a moins d'une heure, dans X min a droite des heures, mis a jour seul sans appel au serveur`() {
        val calls = server.requestCount
        val setNow = afficher(start - 12 * 60)
        texte("dans\u00A012\u00A0min").assertIsDisplayed()
        // Les heures restent en grand à gauche, « dans 12 min » à droite sur la même ligne, durée avec les lieux.
        val heures = texte("11:51 → 14:09").fetchSemanticsNode().boundsInRoot
        val compte = texte("dans\u00A012\u00A0min").fetchSemanticsNode().boundsInRoot
        assertTrue("« dans 12 min » est à droite des heures", compte.left > heures.right)
        assertTrue("même ligne", compte.center.y > heures.top && compte.center.y < heures.bottom)
        texte("Aujourd’hui · ", substring = true).assertExists()
        texte("Sud de France → Le Vigan · 2\u00A0h\u00A018").assertIsDisplayed()
        texte("Car 608 en retard de 4", substring = true).assertIsDisplayed()
        // Le lecteur d'écran entend le jour, le départ, l'arrivée, la durée et l'état.
        compose.onNodeWithContentDescription(
            "De Sud de France à Le Vigan. Départ dans\u00A012\u00A0min, à 11:51, arrivée 14:09, durée 2\u00A0h\u00A018.", substring = true,
        ).assertExists()
        compose.onNodeWithContentDescription("Aujourd’hui, ", substring = true).assertExists()
        compose.onNodeWithContentDescription("Car 608 en retard de 4", substring = true).assertExists()
        // Le jour abrégé n'est pas lu en plus : la carte n'a que sa phrase.
        val card = compose.onNode(hasClickAction() and hasContentDescription("De Sud de France", substring = true)).fetchSemanticsNode()
        assertTrue(card.config.getOrNull(SemanticsProperties.Text).orEmpty().none { "Aujourd" in it.text })
        capture("90-favori-dans-12-min")

        // Une minute plus tard, le compte à rebours a changé tout seul.
        setNow(start - 11 * 60)
        compose.waitForIdle()
        texte("dans\u00A011\u00A0min").assertIsDisplayed()
        assertEquals("aucun appel de plus au serveur", calls, server.requestCount)
    }

    @Test
    fun `a plus d'une heure, les heures en grand comme sur la maquette`() {
        afficher(start - 3 * 3600)
        texte("11:51 → 14:09").assertIsDisplayed()
        compose.onNodeWithText("dans", substring = true, useUnmergedTree = true).assertDoesNotExist()
        texte("Car 608 en retard de 4", substring = true).assertIsDisplayed()
        capture("91-favori-plus-d-une-heure")
    }

    @Test
    fun `la veille, le jour dit demain`() {
        afficher(start - 24 * 3600)
        texte("Demain · ", substring = true).assertExists()
        texte("11:51 → 14:09").assertIsDisplayed()
        compose.onNodeWithContentDescription("Demain, ", substring = true).assertExists()
    }

    @Test
    fun `plusieurs jours avant, le jour et la date`() {
        afficher(start - 3 * 24 * 3600)
        val date = java.time.format.DateTimeFormatter.ofPattern("EEE d MMM", java.util.Locale.FRENCH)
            .format(Formats.localDate(start)).replaceFirstChar { it.titlecase(java.util.Locale.FRENCH) }
        texte(date).assertExists()
    }

    @Test
    fun `depart passe, trajet en cours, les heures restent en grand`() {
        afficher(start + 10 * 60)
        texte("11:51 → 14:09").assertIsDisplayed()
        compose.onNodeWithText("dans", substring = true, useUnmergedTree = true).assertDoesNotExist()
        texte("Car 608 en retard de 4", substring = true).assertIsDisplayed()
        texte("Chercher à nouveau").assertDoesNotExist()
    }

    @Test
    fun `apres l'arrivee, trajet passe et chercher a nouveau`() {
        afficher(start + 24 * 3600)
        texte("Hier · ", substring = true).assertExists()
        // L'état est écrit en toutes lettres : il ne tient pas à la couleur grise.
        texte("Trajet passé").assertIsDisplayed()
        texte("Car 608 en retard", substring = true).assertDoesNotExist()
        compose.onNodeWithContentDescription("Trajet passé.", substring = true).assertExists()
        compose.onNode(hasText("Chercher à nouveau") and hasClickAction()).assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(1, searchedAgain)
        capture("92-favori-passe")
    }

    @Test
    fun `un trajet que le serveur ne propose plus le dit a la place de l'etat`() {
        afficher(start - 3 * 3600, trip.copy(gone = true))
        texte("Ce trajet n’est plus proposé").assertIsDisplayed()
        texte("11:51 → 14:09").assertIsDisplayed()
        capture("93-favori-plus-propose")
    }

    @Test
    fun `le menu du favori garde une zone tactile de 48 dp`() {
        afficher(start - 3 * 3600)
        compose.onNodeWithContentDescription("Options pour Sud de France → Le Vigan").assertHeightIsAtLeast(48.dp)
    }

    @Test
    @Config(qualifiers = "fr-w360dp-h800dp-xxhdpi")
    fun `a police 200 %, l'etat passe sous les lignes plutot que lettre par lettre`() {
        RuntimeEnvironment.setFontScale(2f)
        afficher(start - 12 * 60)
        val status = texte("Car 608 en retard de 4", substring = true).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val badge = texte("608").fetchSemanticsNode().boundsInRoot
        assertTrue("l'état est sous les pastilles", status.top >= badge.bottom)
        // Sous les pastilles, il a toute la largeur de la carte : plusieurs mots par ligne, jamais une lettre.
        val card = compose.onNodeWithContentDescription("Options pour Sud de France → Le Vigan").fetchSemanticsNode().boundsInRoot
        assertTrue("l'état garde de la largeur", status.width > card.right / 2)
        capture("94-favori-200")
    }

    @Test
    @Config(qualifiers = "fr-w360dp-h800dp-xxhdpi")
    fun `a police 200 %, un trajet passe`() {
        RuntimeEnvironment.setFontScale(2f)
        afficher(start + 24 * 3600)
        texte("Trajet passé").assertIsDisplayed()
        texte("Chercher à nouveau").assertIsDisplayed()
        capture("95-favori-passe-200")
    }
}
