// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry

import android.animation.ValueAnimator
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.auborddulit.kit.Kit
import io.github.auborddulit.kit.ModeTheme
import io.github.auborddulit.dirtyhurry.data.Store
import io.github.auborddulit.dirtyhurry.map.cameraAnimated
import io.github.auborddulit.dirtyhurry.model.Formats
import io.github.auborddulit.dirtyhurry.model.Itinerary
import io.github.auborddulit.dirtyhurry.model.Place
import io.github.auborddulit.dirtyhurry.motis.ErrorCause
import io.github.auborddulit.dirtyhurry.motis.MotisClient
import io.github.auborddulit.dirtyhurry.ui.cartetrajet.TripStepsPanel
import io.github.auborddulit.dirtyhurry.ui.detail.DetailScreen
import io.github.auborddulit.dirtyhurry.ui.detail.TripTimeline
import io.github.auborddulit.dirtyhurry.ui.detail.detailLegs
import io.github.auborddulit.dirtyhurry.ui.itineraire.Field
import io.github.auborddulit.dirtyhurry.ui.itineraire.ResultsState
import io.github.auborddulit.dirtyhurry.ui.itineraire.TripSearchViewModel
import io.github.auborddulit.dirtyhurry.ui.reglages.AProposScreen
import io.github.auborddulit.dirtyhurry.ui.theme.DirtyHurryTheme
import io.github.auborddulit.dirtyhurry.ui.trajets.TrajetsScreen
import okhttp3.Dns
import okhttp3.OkHttpClient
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
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import org.robolectric.util.ReflectionHelpers
import java.net.InetAddress
import java.net.UnknownHostException
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * Affichage à grande police, en paysage, et messages d'erreur selon leur cause (ticket n° 32).
 * Les captures « -200 » sont faites avec la police du téléphone réglée à 200 %.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = AppDEssai::class, qualifiers = "fr-w390dp-h844dp-xxhdpi")
class AffichageTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var server: MockWebServer
    private lateinit var store: Store

    private val villefranche = Place("Villefranche - Vernet-les-Bains", null, 42.59, 2.37, isStop = false)
    private val ganges = Place("GANGES - MAIRIE", null, 43.93, 3.70, isStop = false)

    /** Réponse du faux serveur à `/api/v6/plan`, changée par chaque essai. */
    private var answer: () -> MockResponse = { planDeDemain() }

    @Before
    fun setUp() {
        server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse =
                if (request.requestUrl!!.encodedPath == "/api/v6/plan") answer() else MockResponse().setResponseCode(404)
        }
        server.start()
        val app = ApplicationProvider.getApplicationContext<DirtyHurryApp>()
        app.getSharedPreferences("dirtyhurry", 0).edit().clear().commit()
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
        val body = ReponsesExemple.deplacer(resource("plan_villefranche_ganges_arriver.json"), LocalDate.now(Formats.ZONE).plusDays(1))
        return MockResponse().setBody(body).setHeader("Content-Type", "application/json")
    }

    private fun model(http: OkHttpClient? = null): TripSearchViewModel {
        val base = server.url("/").toString()
        val client = if (http == null) MotisClient(userAgent = "DirtyHurry/test", baseUrl = base)
        else MotisClient(userAgent = "DirtyHurry/test", baseUrl = base, http = http)
        return TripSearchViewModel(store, client)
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

    private fun chercher(model: TripSearchViewModel) {
        model.pick(Field.FROM, villefranche)
        model.pick(Field.TO, ganges)
        model.search()
        attendre { model.results.value !is ResultsState.Loading }
    }

    private fun afficherListe(model: TripSearchViewModel, onEdit: () -> Unit = {}) {
        compose.setContent {
            DirtyHurryTheme(theme = ModeTheme.CLAIR) {
                TrajetsScreen(model, onBack = {}, onOpen = {}, onEdit = onEdit)
            }
        }
        compose.waitForIdle()
    }

    private fun capture(name: String) {
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/captures/$name.png")
    }

    private fun trajet(): Itinerary {
        val model = model()
        chercher(model)
        return (model.results.value as ResultsState.Loaded).itineraries.first { it.transfers >= 1 }
    }

    // ----- Messages d'erreur selon la cause

    @Test
    fun `hors connexion, la liste dit pas de connexion et propose Reessayer`() {
        val sansReseau = OkHttpClient.Builder().dns(object : Dns {
            override fun lookup(hostname: String): List<InetAddress> = throw UnknownHostException("Unable to resolve host")
        }).build()
        val model = model(sansReseau)
        chercher(model)
        assertEquals(ResultsState.Failed(ErrorCause.OFFLINE), model.results.value)
        afficherListe(model)
        compose.onNodeWithText("Pas de connexion", substring = true, useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Réessayer", useUnmergedTree = true).assertIsDisplayed()
        capture("50-erreur-hors-connexion")
    }

    @Test
    @Config(qualifiers = "fr-w844dp-h390dp-land-xxhdpi")
    fun `en paysage a police 200 %, serveur injoignable garde Reessayer atteignable, et Reessayer relance`() {
        RuntimeEnvironment.setFontScale(2f)
        answer = { MockResponse().setResponseCode(500).setBody("""{"error":"internal"}""") }
        val model = model()
        chercher(model)
        assertEquals(ResultsState.Failed(ErrorCause.SERVER), model.results.value)
        afficherListe(model)
        compose.onNodeWithText("ne répond pas", substring = true, useUnmergedTree = true).assertExists()
        assertTrue(compose.onAllNodesWithText("Pas de connexion", substring = true, useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        // Le bouton entier (pas seulement son texte) doit pouvoir venir à l'écran.
        val retry = compose.onNode(hasText("Réessayer") and hasClickAction())
        retry.performScrollTo().assertIsDisplayed()
        capture("51-erreur-serveur-paysage-200")

        // Le serveur répond de nouveau : « Réessayer » relance la recherche.
        answer = { planDeDemain() }
        retry.performClick()
        attendre { model.results.value is ResultsState.Loaded }
    }

    @Test
    fun `une date hors des horaires du serveur le dit, et propose de modifier la recherche`() {
        answer = {
            MockResponse().setResponseCode(400).setBody(resource("plan_hors_horaires_400.json"))
                .setHeader("Content-Type", "application/json")
        }
        val model = model()
        chercher(model)
        assertEquals(ResultsState.Failed(ErrorCause.NO_TIMETABLE), model.results.value)
        var edited = false
        afficherListe(model, onEdit = { edited = true })
        compose.onNodeWithText("Aucun horaire connu pour cette date.", useUnmergedTree = true).assertIsDisplayed()
        capture("52-erreur-date-hors-horaires")
        // Réessayer ne changerait rien : le bouton rouvre le formulaire pour choisir une autre date.
        assertTrue(compose.onAllNodesWithText("Réessayer", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        compose.onNodeWithText("Modifier cette recherche", useUnmergedTree = true).performClick()
        compose.waitForIdle()
        assertTrue(edited)
    }

    // ----- Police 200 % et paysage

    @Test
    fun `a police 200 %, la liste des trajets grandit avec le texte`() {
        RuntimeEnvironment.setFontScale(2f)
        val model = model()
        chercher(model)
        afficherListe(model)
        capture("53-trajets-200")
    }

    @Test
    fun `a police 200 %, la frise du detail garde ses heures sur une ligne`() {
        RuntimeEnvironment.setFontScale(2f)
        val legs = detailLegs(trajet())
        compose.setContent {
            DirtyHurryTheme(theme = ModeTheme.CLAIR) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                    TripTimeline(legs, emptyMap(), null)
                }
            }
        }
        compose.onAllNodesWithText("arrêts intermédiaires", substring = true, useUnmergedTree = true)[0].performScrollTo().performClick()
        capture("54-detail-200")
    }

    /** Le détail du trajet choisi, à la taille de l'écran ; le jour du trajet doit être lisible en entier. */
    private fun detailAvecLeJour(name: String) {
        val model = model()
        chercher(model)
        val itinerary = (model.results.value as ResultsState.Loaded).itineraries.first { it.transfers >= 1 }
        model.select(itinerary)
        compose.setContent {
            DirtyHurryTheme(theme = ModeTheme.CLAIR) {
                Surface(color = Kit.couleurs.fond, contentColor = Kit.couleurs.texte) {
                    DetailScreen(model, onBack = {}, onMap = {}, onMessage = {})
                }
            }
        }
        compose.waitForIdle()
        // Les mêmes mots que la carte d'un trajet favori : « Demain · sam. 19 déc. » ou « Dim. 20 déc. ».
        val date = Formats.localDate(itinerary.start)
        val shown = DateTimeFormatter.ofPattern("EEE d MMM", Locale.FRENCH).format(date)
        val spoken = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRENCH).format(date)
        val (text, description) = when (ChronoUnit.DAYS.between(LocalDate.now(Formats.ZONE), date)) {
            0L -> "Aujourd’hui · $shown" to "Aujourd’hui, $spoken"
            1L -> "Demain · $shown" to "Demain, $spoken"
            else -> shown.replaceFirstChar { it.titlecase(Locale.FRENCH) } to spoken.replaceFirstChar { it.titlecase(Locale.FRENCH) }
        }
        val day = compose.onNodeWithText(text, useUnmergedTree = true).assertIsDisplayed()
        // Le lecteur d'écran lit le jour en toutes lettres.
        compose.onNodeWithContentDescription(description, useUnmergedTree = true).assertExists()
        // Rien de rogné : la ligne tient dans la largeur de l'écran, et n'est pas cassée lettre par lettre.
        val bounds = day.fetchSemanticsNode().boundsInRoot
        val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
        assertTrue("jour dans l'écran", bounds.left >= root.left && bounds.right <= root.right)
        assertTrue("jour pas cassé lettre par lettre", bounds.width > bounds.height)
        capture(name)
    }

    @Test
    fun `a police 200 %, le detail dit le jour du trajet sans le rogner`() {
        RuntimeEnvironment.setFontScale(2f)
        detailAvecLeJour("54b-detail-jour-200")
    }

    @Test
    @Config(qualifiers = "fr-w844dp-h390dp-land-xxhdpi")
    fun `en paysage a police 200 %, le detail dit le jour du trajet sans le rogner`() {
        RuntimeEnvironment.setFontScale(2f)
        detailAvecLeJour("54c-detail-jour-paysage-200")
    }

    @Test
    fun `a police 200 %, le resume du panneau de la carte n'est pas rogne`() {
        RuntimeEnvironment.setFontScale(2f)
        val itinerary = trajet()
        val legs = detailLegs(itinerary)
        compose.setContent {
            DirtyHurryTheme(theme = ModeTheme.CLAIR) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                    TripStepsPanel(
                        itinerary = itinerary, legs = legs, shownLeg = null, open = true, listMaxHeight = 420.dp,
                        onToggle = { }, onSetOpen = { }, onShowLeg = { },
                    )
                }
            }
        }
        capture("55-carte-panneau-200")
        compose.onAllNodesWithText(legs.last().toName, useUnmergedTree = true)[0].performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "fr-w844dp-h390dp-land-xxhdpi")
    fun `en paysage a police 200 %, la liste des trajets defile jusqu'au bout`() {
        RuntimeEnvironment.setFontScale(2f)
        val model = model()
        chercher(model)
        afficherListe(model)
        capture("56-trajets-paysage-200")
        // Le bas de la liste reste atteignable en faisant défiler.
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Aucune voiture", substring = true))
        compose.onNodeWithText("Aucune voiture", substring = true, useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "fr-w844dp-h390dp-land-xxhdpi")
    fun `en paysage a police 200 %, le panneau de la carte montre la derniere etape en faisant defiler`() {
        RuntimeEnvironment.setFontScale(2f)
        val itinerary = trajet()
        val legs = detailLegs(itinerary)
        compose.setContent {
            DirtyHurryTheme(theme = ModeTheme.CLAIR) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                    TripStepsPanel(
                        itinerary = itinerary, legs = legs, shownLeg = null, open = true, listMaxHeight = 200.dp,
                        onToggle = { }, onSetOpen = { }, onShowLeg = { },
                    )
                }
            }
        }
        compose.onAllNodesWithText(legs.last().toName, useUnmergedTree = true)[0].performScrollTo().assertIsDisplayed()
        capture("57-carte-panneau-paysage-200")
    }

    // ----- Écran « À propos » (ticket n° 58)

    @Test
    fun `a propos a police 200 %, rien n'est rogne, la liste depliee defile jusqu'a la derniere bibliotheque`() {
        RuntimeEnvironment.setFontScale(2f)
        compose.setContent {
            DirtyHurryTheme(theme = ModeTheme.CLAIR) {
                Surface(color = Kit.couleurs.fond, contentColor = Kit.couleurs.texte) {
                    AProposScreen(onBack = {}, onChangelog = {})
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Dirty Hurry").assertIsDisplayed()
        capture("58c-a-propos-haut-200")
        compose.onNodeWithText("Au serveur de calcul Transitous", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Rien d’autre", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("github.com/auborddulit/dirty-hurry", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("© 2026 auborddulit", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        capture("58-a-propos-200")

        compose.onNodeWithText("Bibliothèques", useUnmergedTree = true).performScrollTo().performClick()
        compose.onNodeWithText("Outfit (police)", substring = true, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Police", substring = true, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        capture("58b-a-propos-bibliotheques-200")
    }

    private fun capturerAPropos(theme: ModeTheme, nom: String) {
        compose.setContent {
            DirtyHurryTheme(theme = theme) {
                Surface(color = Kit.couleurs.fond, contentColor = Kit.couleurs.texte) {
                    AProposScreen(onBack = {}, onChangelog = {})
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Dirty Hurry").assertIsDisplayed()
        compose.onNodeWithText("Vas-y, fais-moi voyager.", useUnmergedTree = true).assertIsDisplayed()
        capture(nom)
    }

    @Test
    fun `a propos montre l'insigne, le nom et la signature`() = capturerAPropos(ModeTheme.CLAIR, "59-a-propos-clair")

    @Test
    fun `a propos en theme sombre`() = capturerAPropos(ModeTheme.SOMBRE, "59b-a-propos-sombre")

    @Test
    @Config(qualifiers = "fr-w844dp-h390dp-land-xxhdpi")
    fun `a propos en paysage`() = capturerAPropos(ModeTheme.CLAIR, "59c-a-propos-paysage")

    @Test
    fun `a propos, le lecteur d'ecran annonce Bibliotheques fermee puis ouverte`() {
        compose.setContent {
            DirtyHurryTheme(theme = ModeTheme.CLAIR) {
                Surface(color = Kit.couleurs.fond, contentColor = Kit.couleurs.texte) {
                    AProposScreen(onBack = {}, onChangelog = {})
                }
            }
        }
        compose.waitForIdle()
        fun etat() = compose.onNode(hasText("Bibliothèques") and hasClickAction())
            .performScrollTo().fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)
        assertEquals("Fermée", etat())
        compose.onNodeWithText("Bibliothèques", useUnmergedTree = true).performClick()
        compose.waitForIdle()
        assertEquals("Ouverte", etat())
    }

    // ----- Animations supprimées

    @Test
    fun `animations supprimees dans le telephone, la carte se deplace sans animation`() {
        assertTrue(cameraAnimated(requested = true))
        // Ce que fait Android quand on règle « Supprimer les animations » (échelle de durée à zéro).
        fun echelle(value: Float) = ReflectionHelpers.callStaticMethod<Unit>(
            ValueAnimator::class.java, "setDurationScale", ReflectionHelpers.ClassParameter.from(Float::class.javaPrimitiveType, value),
        )
        echelle(0f)
        try {
            assertFalse(cameraAnimated(requested = true))
        } finally {
            echelle(1f)
        }
        assertFalse(cameraAnimated(requested = false))
    }
}
