// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry

import android.Manifest
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import io.github.auborddulit.kit.Kit
import io.github.auborddulit.kit.ModeTheme
import io.github.auborddulit.dirtyhurry.data.Store
import io.github.auborddulit.dirtyhurry.model.Departure
import io.github.auborddulit.dirtyhurry.model.Formats
import io.github.auborddulit.dirtyhurry.model.GeoPoint
import io.github.auborddulit.dirtyhurry.model.Itinerary
import io.github.auborddulit.dirtyhurry.model.Line
import io.github.auborddulit.dirtyhurry.model.Place
import io.github.auborddulit.dirtyhurry.model.RealtimeStatus
import io.github.auborddulit.dirtyhurry.model.StatusKind
import io.github.auborddulit.dirtyhurry.model.VehicleKind
import io.github.auborddulit.dirtyhurry.motis.MotisClient
import io.github.auborddulit.dirtyhurry.ui.arret.ArretScreen
import io.github.auborddulit.dirtyhurry.ui.arret.StopViewModel
import io.github.auborddulit.dirtyhurry.ui.components.DepartureCompactRow
import io.github.auborddulit.dirtyhurry.ui.components.DepartureRow
import io.github.auborddulit.dirtyhurry.ui.components.ScreenHeader
import io.github.auborddulit.dirtyhurry.ui.detail.DetailScreen
import io.github.auborddulit.dirtyhurry.ui.favoris.FavorisScreen
import io.github.auborddulit.dirtyhurry.ui.favoris.HomeViewModel
import io.github.auborddulit.dirtyhurry.ui.itineraire.Field
import io.github.auborddulit.dirtyhurry.ui.itineraire.ItineraireScreen
import io.github.auborddulit.dirtyhurry.ui.itineraire.ResultsState
import io.github.auborddulit.dirtyhurry.ui.itineraire.TripSearchViewModel
import io.github.auborddulit.dirtyhurry.ui.theme.DirtyHurryTheme
import io.github.auborddulit.dirtyhurry.ui.trajets.TrajetsScreen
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
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.time.LocalDate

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
    private var pageFails = false

    private val villefranche = Place("Villefranche - Vernet-les-Bains", null, 42.59, 2.37, isStop = false)
    private val ganges = Place("GANGES - MAIRIE", null, 43.93, 3.70, isStop = false)

    @Before
    fun setUp() {
        server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = when (request.requestUrl!!.encodedPath) {
                // Une page « plus tôt / plus tard » échoue quand [pageFails] est vrai.
                "/api/v6/plan" -> if (pageFails && request.requestUrl!!.queryParameter("pageCursor") != null) {
                    MockResponse().setResponseCode(500).setBody("""{"error":"internal"}""")
                } else {
                    planDeDemain()
                }
                "/api/v6/stoptimes" -> deDemain("stoptimes_retard_suppression_retouche.json")
                else -> MockResponse().setResponseCode(404)
            }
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

    /** Réponse d'exemple enregistrée le 14 décembre, décalée à demain : l'app écarte les départs passés. */
    private fun deDemain(name: String): MockResponse {
        val body = ReponsesExemple.deplacer(resource(name), LocalDate.now(Formats.ZONE).plusDays(1))
        return MockResponse().setBody(body).setHeader("Content-Type", "application/json")
    }

    /** Le trajet Villefranche → Ganges. */
    private fun planDeDemain(): MockResponse = deDemain("plan_villefranche_ganges_arriver.json")

    private fun model() = TripSearchViewModel(store, MotisClient(userAgent = "DirtyHurry/test", baseUrl = server.url("/").toString()))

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
            DirtyHurryTheme(theme = ModeTheme.CLAIR) {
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
        val context = ApplicationProvider.getApplicationContext<DirtyHurryApp>()
        enTeteDeCarte(
            context.getString(R.string.route_from_to, villefranche.name, ganges.name),
            context.getString(R.string.time_range, Formats.hourMinute(itinerary.start), Formats.hourMinute(itinerary.end)),
        )
        compose.onNodeWithContentDescription("Retour").assertExists()
        capture("60-carte-trajet-en-tete")
    }

    @Test
    fun `carte des arrets, en-tete sur une ligne`() {
        enTeteDeCarte(ApplicationProvider.getApplicationContext<DirtyHurryApp>().getString(R.string.nearby_title), null)
        compose.onNodeWithContentDescription("Retour").assertExists()
        capture("61-carte-arrets-en-tete")
    }

    // ----- Étoile du trajet dans l'en-tête du détail (ticket n° 43)

    private fun afficherDetail(model: TripSearchViewModel, messages: MutableList<String> = mutableListOf()) {
        compose.setContent {
            DirtyHurryTheme(theme = ModeTheme.CLAIR) {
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
    fun `detail d'un trajet depuis ma position, l'etoile garde le trajet a partir de son premier arret`() {
        // Depuis le ticket n° 46, un trajet parti de « Ma position » peut être mis en favori, sans la position.
        val model = TripSearchViewModel(
            store,
            MotisClient(userAgent = "DirtyHurry/test", baseUrl = server.url("/").toString()),
            locate = { GeoPoint(42.59, 2.37) },
        )
        model.pickPosition(Field.FROM, "Ma position")
        model.pick(Field.TO, ganges)
        model.search()
        attendre { model.results.value is ResultsState.Loaded }
        val itinerary = (model.results.value as ResultsState.Loaded).itineraries.first { it.legs.any { leg -> leg.isTransit } }
        model.select(itinerary)
        assertTrue(model.canBeFavorite(itinerary))
        afficherDetail(model)
        compose.onNodeWithContentDescription("Partager").assertIsDisplayed()
        compose.onNodeWithContentDescription("Ajouter aux favoris").assertIsDisplayed().performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Retirer des favoris").assertIsDisplayed()
        capture("64-detail-favori-depuis-ma-position")

        val saved = store.favoriteTrips.value.single()
        val firstTransit = itinerary.legs.first { it.isTransit }
        // La position n'est pas enregistrée : le trajet commence à son premier arrêt.
        assertTrue(saved.from.here)
        assertEquals(0.0, saved.from.lat, 0.0)
        assertEquals(0.0, saved.from.lon, 0.0)
        assertEquals(firstTransit.fromName, saved.itinerary.legs.first().fromName)
        assertEquals(firstTransit.start, saved.itinerary.start)
        assertTrue("plus de marche depuis la position", saved.itinerary.legs.first().isTransit)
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

    // ----- Étoile pleine d'un arrêt favori, numéros de ligne alignés (ticket n° 42)

    private val gangesArret = Place("GANGES - MAIRIE", "fr-reseau-lio-occitanie_1001233", 43.93, 3.70, isStop = true)

    private fun afficherArret(messages: MutableList<String> = mutableListOf()) {
        val model = StopViewModel(gangesArret, store, MotisClient(userAgent = "DirtyHurry/test", baseUrl = server.url("/").toString()))
        compose.setContent {
            DirtyHurryTheme(theme = ModeTheme.CLAIR) { ArretScreen(model, onBack = {}, onMessage = { messages += it }) }
        }
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("Mis à jour", substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `arret, l'etoile est en contour puis pleine, sans ligne Dans mes favoris`() {
        val messages = mutableListOf<String>()
        afficherArret(messages)
        capture("66-arret-non-favori")
        compose.onNodeWithContentDescription("Ajouter aux favoris").assertIsDisplayed().performClick()
        compose.waitForIdle()
        assertEquals(listOf("Arrêt ajouté aux favoris."), messages)
        // Le lecteur d'écran dit toujours l'action ; la ligne « Dans mes favoris » sous le titre n'existe plus.
        compose.onNodeWithContentDescription("Retirer des favoris").assertIsDisplayed()
        compose.onNodeWithText("Dans mes favoris", useUnmergedTree = true).assertDoesNotExist()
        capture("67-arret-favori")
    }

    @Test
    fun `arret a police 200 %`() {
        RuntimeEnvironment.setFontScale(2f)
        afficherArret()
        capture("68-arret-200")
    }

    /** Départs mêlant « dans 5 min », « dans 27 min » en retard, une heure seule et un départ supprimé. */
    private fun afficherDeparts() {
        val now = Formats.epochSeconds(java.time.LocalDateTime.of(2026, 12, 14, 17, 30))
        fun depart(minutes: Int, kind: StatusKind, delay: Int = 0, line: String = "608", to: String = "Le Vigan") = Departure(
            tripId = "t$minutes", time = now + minutes * 60L, scheduledTime = now + (minutes - delay) * 60L,
            line = Line(VehicleKind.COACH, line, "liO"), destination = to, status = RealtimeStatus(kind, delay),
        )
        val list = listOf(
            depart(5, StatusKind.ON_TIME, to = "Montpellier"),
            depart(27, StatusKind.LATE, delay = 5),
            depart(72, StatusKind.THEORETICAL, line = "637", to = "Saint-Hippolyte-du-Fort"),
            depart(84, StatusKind.CANCELLED),
        )
        compose.setContent {
            DirtyHurryTheme(theme = ModeTheme.CLAIR) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                    list.forEach { DepartureRow(it, now = now) }
                    list.forEach { DepartureCompactRow(it, now = now) }
                }
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun `departs, les pastilles de ligne commencent au meme endroit`() {
        afficherDeparts()
        capture("69-departs-alignes")
    }

    @Test
    fun `departs a police 200 %, la colonne des heures grandit sans couper`() {
        RuntimeEnvironment.setFontScale(2f)
        afficherDeparts()
        capture("70-departs-alignes-200")
    }

    // ----- Liste des trajets (ticket n° 38)

    private fun afficherListe(model: TripSearchViewModel) {
        compose.setContent {
            DirtyHurryTheme(theme = ModeTheme.CLAIR) { TrajetsScreen(model, onBack = {}, onOpen = {}, onEdit = {}) }
        }
        compose.waitForIdle()
    }

    @Test
    fun `liste, depart dans combien de temps et d'ou, trajet conseille lu par le lecteur d'ecran`() {
        val model = model()
        choisirTrajet(model)
        afficherListe(model)
        // L'arrêt de la première étape en transport : ici la gare de départ.
        assertTrue(compose.onAllNodesWithText("depuis Villefranche - Vernet-les-Bains", substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        // Un seul trajet conseillé : sa carte le dit au lecteur d'écran, et porte l'étiquette « Le plus rapide ».
        val recommended = compose.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Trajet conseillé")).fetchSemanticsNodes()
        assertEquals(1, recommended.size)
        val spoken = recommended.single().config[SemanticsProperties.Text].joinToString(" ")
        assertTrue(spoken, spoken.contains("depuis Villefranche") && spoken.contains("Le plus rapide"))
        // « Trajets plus tôt » et « Trajets plus tard » sont des boutons.
        compose.onNode(hasText("Trajets plus tôt") and hasClickAction()).assertIsDisplayed()
        compose.onNode(hasText("Trajets plus tard") and hasClickAction()).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Trajets plus tôt", useUnmergedTree = true).performScrollTo()
        capture("71-trajets-conseille")
    }

    @Test
    fun `une page qui echoue affiche son message a la place du bouton touche`() {
        pageFails = true
        val model = model()
        choisirTrajet(model)
        afficherListe(model)
        compose.onNode(hasText("Trajets plus tard") and hasClickAction()).performScrollTo().performClick()
        attendre { (model.results.value as ResultsState.Loaded).pageError != null }
        compose.waitForIdle()
        compose.onNodeWithText("Trajets plus tard", useUnmergedTree = true).assertDoesNotExist()
        val message = compose.onNodeWithText("ne répond pas", substring = true, useUnmergedTree = true).performScrollTo()
        val retry = compose.onNode(hasText("Réessayer") and hasClickAction()).assertIsDisplayed()
        // Le message est juste au-dessus de « Réessayer », et les deux avant « Trajet retour ».
        val back = compose.onNode(hasText("Trajet retour") and hasClickAction()).fetchSemanticsNode().boundsInRoot
        assertTrue(message.fetchSemanticsNode().boundsInRoot.bottom <= retry.fetchSemanticsNode().boundsInRoot.top)
        assertTrue(retry.fetchSemanticsNode().boundsInRoot.bottom <= back.top)
        // « Trajets plus tôt », lui, reste un bouton.
        compose.onNode(hasText("Trajets plus tôt") and hasClickAction()).assertExists()
        capture("72-trajets-page-en-erreur")

        // Le serveur répond de nouveau : « Réessayer » ramène la page et le bouton.
        pageFails = false
        retry.performClick()
        attendre { (model.results.value as ResultsState.Loaded).let { it.pageError == null && !it.loadingLater } }
        compose.waitForIdle()
        compose.onNodeWithText("ne répond pas", substring = true, useUnmergedTree = true).assertDoesNotExist()
        compose.onNode(hasText("Trajets plus tard") and hasClickAction()).assertExists()
    }

    @Test
    fun `a police 200 %, les etiquettes gardent leur marge sur deux lignes`() {
        RuntimeEnvironment.setFontScale(2f)
        val model = model()
        choisirTrajet(model)
        afficherListe(model)
        compose.onNodeWithText("Moins de correspondances", useUnmergedTree = true).performScrollTo()
        capture("73-trajets-etiquettes-200")
    }

    // ----- Formulaire d'itinéraire (ticket n° 41)

    private fun afficherFormulaire(model: TripSearchViewModel, messages: MutableList<String> = mutableListOf()) {
        compose.setContent {
            DirtyHurryTheme(theme = ModeTheme.CLAIR) {
                ItineraireScreen(model, onOptions = {}, onSearch = {}, onMessage = { messages += it })
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun `effacer un champ le vide, et choisir ma position la marque comme envoyee`() {
        val model = model()
        model.pick(Field.FROM, villefranche)
        model.clear(Field.FROM)
        assertEquals("", model.form.value.fromText)
        assertEquals(null, model.form.value.from)
        // Le champ vidé propose de nouveau « Ma position » et les lieux enregistrés.
        assertEquals(Field.FROM, model.suggestions.value.field)
        model.pickPosition(Field.FROM, "Ma position")
        assertTrue(model.form.value.from!!.here)
        model.pick(Field.TO, ganges)
        model.clear(Field.TO)
        assertEquals(null, model.form.value.to)
        // L'autre champ n'a pas bougé.
        assertTrue(model.form.value.from!!.here)
    }

    @Test
    fun `formulaire vide, ma position dans le champ Depart, Passer par en lien`() {
        val app = ApplicationProvider.getApplicationContext<DirtyHurryApp>()
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
        val model = model()
        afficherFormulaire(model)
        compose.onNodeWithContentDescription("Partir de ma position").assertIsDisplayed()
        compose.onNodeWithContentDescription("Effacer le départ").assertDoesNotExist()
        compose.onNodeWithContentDescription("Effacer l’arrivée").assertDoesNotExist()
        compose.onNode(hasText("Passer par un arrêt") and hasClickAction()).assertIsDisplayed()
        capture("74-itineraire-vide")

        // Position déjà autorisée : le bouton choisit « Ma position », et la phrase sur l'envoi reste sous le champ.
        compose.onNodeWithContentDescription("Partir de ma position").performClick()
        compose.waitForIdle()
        assertTrue(model.form.value.from!!.here)
        compose.onNodeWithText("Envoyée au serveur de calcul pour cette recherche", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Partir de ma position").assertDoesNotExist()
        model.pick(Field.TO, ganges)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Effacer l’arrivée").assertIsDisplayed()
        capture("75-itineraire-rempli")

        // « Passer par un arrêt » ouvre son champ, avec sa croix de retrait.
        compose.onNode(hasText("Passer par un arrêt") and hasClickAction()).performClick()
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Retirer l’étape").assertIsDisplayed()
        compose.onNode(hasText("Passer par un arrêt") and hasClickAction()).assertDoesNotExist()
        capture("76-itineraire-passer-par")

        // La croix du départ le vide : « Ma position » et les lieux enregistrés sont de nouveau proposés.
        compose.onNodeWithContentDescription("Effacer le départ").performClick()
        compose.waitForIdle()
        assertEquals(null, model.form.value.from)
        compose.onNodeWithContentDescription("Partir de ma position").assertIsDisplayed()
        compose.onNodeWithText("Ma position", useUnmergedTree = true).assertIsDisplayed()
        capture("77-itineraire-depart-efface")
    }

    @Test
    @Config(qualifiers = "fr-w844dp-h390dp-land-xxhdpi")
    fun `en paysage, le calendrier defile et OK reste atteignable`() {
        afficherFormulaire(model())
        compose.onNode(hasText("Maintenant") and hasClickAction()).performScrollTo().performClick()
        compose.onNode(hasContentDescription("Date", substring = true) and hasClickAction()).performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNode(hasText("OK") and hasClickAction()).assertIsDisplayed()
        captureScreenRoboImage("build/captures/78-calendrier-paysage.png")
        // Le bas du calendrier (le 28 du mois, toujours sur la dernière ou l'avant-dernière ligne) vient à l'écran en faisant défiler.
        val day = hasText(" 28 ", substring = true) and hasClickAction()
        assertTrue("jours du mois attendus", compose.onAllNodes(day, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        // Le défilement vertical de la fenêtre (pas celui, horizontal, des mois).
        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange) and hasAnyAncestor(isDialog()))
            .performTouchInput { swipeUp() }
        compose.waitForIdle()
        compose.onAllNodes(day, useUnmergedTree = true)[0].assertIsDisplayed()
        compose.onNode(hasText("OK") and hasClickAction()).assertIsDisplayed()
        captureScreenRoboImage("build/captures/79-calendrier-paysage-defile.png")
    }

    // ----- Accueil vide (ticket n° 40)

    private fun afficherAccueilVide(theme: ModeTheme, onFindStop: () -> Unit = {}) {
        val home = HomeViewModel(store, MotisClient(userAgent = "DirtyHurry/test", baseUrl = server.url("/").toString()))
        compose.setContent {
            DirtyHurryTheme(theme = theme) {
                // Fond et couleur du texte viennent d'ordinaire du cadre de l'app (Scaffold), absent ici.
                Surface(Modifier.fillMaxSize(), color = Kit.couleurs.fond, contentColor = Kit.couleurs.texte) {
                FavorisScreen(
                    viewModel = home,
                    onOpenTrip = {},
                    onSearchAgain = {},
                    onOpenStop = {},
                    onOpenPlace = {},
                    onNewItinerary = {},
                    onFindStop = onFindStop,
                    onSettings = {},
                    onMessage = {},
                    onRemoved = { _, _ -> },
                )
                }
            }
        }
    }

    @Test
    fun `l'accueil vide dit quoi faire et mene aux arrets`() {
        var opened = 0
        afficherAccueilVide(ModeTheme.CLAIR) { opened++ }
        compose.onNodeWithText("Aucun favori pour l’instant", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Tes trajets et arrêts enregistrés s’affichent ici, avec leurs prochains départs.", useUnmergedTree = true)
            .assertIsDisplayed()
        // Depuis le ticket n° 43, on enregistre un trajet par son étoile : plus de bouton « Ajouter aux favoris » à citer.
        compose.onNodeWithText("Pour enregistrer\u00A0: touche l’étoile en haut d’un arrêt ou d’un trajet.", useUnmergedTree = true)
            .assertIsDisplayed()
        compose.onAllNodesWithText("Ajouter aux favoris", substring = true, useUnmergedTree = true).assertCountEquals(0)
        compose.onNodeWithText("Nouvel itinéraire", useUnmergedTree = true).assertIsDisplayed()
        capture("80-accueil-vide-clair")
        compose.onNode(hasText("Trouver un arrêt") and hasClickAction()).assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(1, opened)
    }

    @Test
    fun `l'accueil vide en theme sombre`() {
        afficherAccueilVide(ModeTheme.SOMBRE)
        compose.onNodeWithText("Aucun favori pour l’instant", useUnmergedTree = true).assertIsDisplayed()
        capture("81-accueil-vide-sombre")
    }

    @Test
    fun `l'accueil vide a police 200 % garde son en-tete et mene aux arrets`() {
        RuntimeEnvironment.setFontScale(2f)
        afficherAccueilVide(ModeTheme.CLAIR)
        compose.onNodeWithContentDescription("Dirty Hurry").assertIsDisplayed()
        capture("82-accueil-vide-200")
        compose.onNode(hasScrollToNodeAction()).performTouchInput { swipeUp() }
        compose.onNode(hasText("Trouver un arrêt") and hasClickAction()).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "fr-w844dp-h390dp-land-xxhdpi")
    fun `l'accueil vide en paysage garde son en-tete`() {
        afficherAccueilVide(ModeTheme.CLAIR)
        compose.onNodeWithContentDescription("Dirty Hurry").assertIsDisplayed()
        capture("83-accueil-vide-paysage")
    }
}
