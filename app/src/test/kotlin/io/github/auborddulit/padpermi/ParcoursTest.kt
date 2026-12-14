// Padpermi — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.padpermi

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.auborddulit.padpermi.data.AccentChoice
import io.github.auborddulit.padpermi.data.ThemeChoice
import io.github.auborddulit.padpermi.motis.MotisClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Parcours de l'app entière, sans téléphone : l'application est lancée pour de bon,
 * face à un faux serveur qui renvoie les réponses d'exemple enregistrées.
 * Chaque étape vérifie un texte attendu et enregistre une capture dans app/build/captures.
 * Les deux cartes ne sont pas couvertes : leur moteur d'affichage n'existe que sur un vrai appareil.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = AppDEssai::class, qualifiers = "fr-w390dp-h844dp-xxhdpi")
class ParcoursTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private lateinit var server: MockWebServer
    private lateinit var app: PadpermiApp

    @Before
    fun setUp() {
        server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val url = request.requestUrl!!
                val file = when (url.encodedPath) {
                    "/api/v1/geocode" ->
                        if (url.queryParameter("text").orEmpty().contains("Vigan")) "geocode_le_vigan.json" else "geocode_ganges_mairie.json"
                    "/api/v6/stoptimes" -> "stoptimes_retard_suppression_retouche.json"
                    "/api/v6/plan" -> "plan_retard_retouche.json"
                    "/api/v6/stop" -> "stop_ganges_mairie.json"
                    "/api/v6/map/stops" -> "map_stops_ganges.json"
                    "/api/v1/reverse-geocode" -> "reverse_geocode_gare_sud_de_france.json"
                    else -> return MockResponse().setResponseCode(404)
                }
                return MockResponse().setBody(demain(javaClass.getResource("/motis/$file")!!.readText()))
            }
        }
        server.start()
        app = ApplicationProvider.getApplicationContext()
        app.motis = MotisClient(userAgent = "Padpermi/test", baseUrl = server.url("/").toString())
    }

    /**
     * Les réponses d'exemple datent du 14 décembre 2026. On décale leurs dates à demain,
     * sinon l'app écarte à juste titre des départs déjà passés et l'essai dépend du jour où il tourne.
     */
    private fun demain(body: String): String {
        val shift = ChronoUnit.DAYS.between(LocalDate.of(2026, 12, 14), LocalDate.now(ZoneOffset.UTC).plusDays(1))
        return Regex("""(\d{4}-\d{2}-\d{2})T""").replace(body) { match ->
            LocalDate.parse(match.groupValues[1]).plusDays(shift).toString() + "T"
        }
    }

    @After
    fun tearDown() {
        runCatching { server.shutdown() }.isSuccess
    }

    private fun capture(name: String) {
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/captures/$name.png")
    }

    private fun waitForText(text: String, substring: Boolean = false) {
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText(text, substring = substring, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `parcours complet, de la recherche aux favoris`() {
        ActivityScenario.launch(MainActivity::class.java).use {
            // Accueil vide : la mascotte et une phrase guident l'utilisateur.
            waitForText("Mes favoris")
            compose.onNodeWithText("Aucun favori", substring = true, useUnmergedTree = true).assertIsDisplayed()
            capture("01-favoris-vide")

            // Recherche d'itinéraire, avec suggestions.
            compose.onNodeWithText("Nouvel itinéraire", useUnmergedTree = true).performClick()
            waitForText("Où allez-vous ?")
            compose.onNodeWithText("Tous les transports", useUnmergedTree = true).assertIsDisplayed()
            capture("02-itineraire")

            // Options de trajet : un interrupteur par mode, et jamais la voiture.
            compose.onNodeWithText("Options de trajet", useUnmergedTree = true).performClick()
            waitForText("Train à grande vitesse")
            compose.onNodeWithText("Train régional", useUnmergedTree = true).assertExists()
            compose.onNodeWithText("Voiture : option indisponible. C’est voulu.", useUnmergedTree = true).assertExists()
            capture("02b-options")
            compose.onNodeWithText("Train à grande vitesse", useUnmergedTree = true).performClick()
            waitForText("6 transports sur 7")
            assert(io.github.auborddulit.padpermi.model.ModeFilter.HIGH_SPEED !in app.store.settings.value.modes)
            capture("02c-options-sans-tgv")
            compose.onNodeWithText("Train à grande vitesse", useUnmergedTree = true).performClick()
            waitForText("Tous les transports")
            compose.onNodeWithContentDescription("Retour").performClick()
            waitForText("Où allez-vous ?")
            compose.onNodeWithText("Départ").performTextInput("Ganges")
            waitForText("GANGES - MAIRIE")
            capture("03-itineraire-suggestions")
            compose.onNodeWithText("GANGES - MAIRIE", useUnmergedTree = true).performClick()
            compose.onNodeWithText("Arrivée").performTextInput("Le Vigan")
            waitForText("LE VIGAN - Gaujac")
            compose.onNodeWithText("LE VIGAN - Gaujac", useUnmergedTree = true).performClick()
            compose.onNodeWithText("Chercher", useUnmergedTree = true).performScrollTo().performClick()

            // Trajets proposés : le retard nomme la ligne.
            waitForText("Car 608 en retard de 4 min")
            compose.onNodeWithText("Aucune voiture n’a été utilisée pour cette recherche.", useUnmergedTree = true).assertExists()
            capture("04-trajets")

            // Détail du trajet, puis ajout aux favoris.
            compose.onNodeWithText("Car 608 en retard de 4 min", useUnmergedTree = true).performClick()
            waitForText("Retard de 4 min", substring = true)
            compose.onNodeWithText("608 a environ 4 min de retard", substring = true, ignoreCase = true, useUnmergedTree = true).assertExists()
            // Total à pied, distance, réseau, commune et arrêts intermédiaires.
            compose.onNodeWithText("à pied", substring = true, useUnmergedTree = true).assertExists()
            compose.onNodeWithText("vers Gare Sud de France · 310", substring = true, useUnmergedTree = true).assertExists()
            compose.onNodeWithText("Tram · TaM", useUnmergedTree = true).assertExists()
            waitForText("Gare Sud de France, Montpellier")
            capture("05-detail")
            compose.onNodeWithText("21 arrêts intermédiaires", useUnmergedTree = true).performClick()
            waitForText("Odysseum")
            capture("05b-detail-arrets")
            compose.onNodeWithText("Ajouter aux favoris", useUnmergedTree = true).performScrollTo().performClick()
            waitForText("Dans mes favoris")
            capture("06-detail-favori")

            // Départs : sans autorisation de position, la recherche par nom reste possible.
            compose.onNodeWithText("Départs", useUnmergedTree = true).performClick()
            waitForText("Arrêt ou gare")
            compose.onNodeWithText("Utiliser ma position", useUnmergedTree = true).assertIsDisplayed()
            capture("07-departs")
            compose.onNodeWithText("Arrêt ou gare").performTextInput("Ganges")
            waitForText("GANGES - MAIRIE")
            compose.onNodeWithText("GANGES - MAIRIE", useUnmergedTree = true).performClick()

            // Prochains départs : retard, à l'heure, supprimé, théorique, perturbation.
            waitForText("+6 min")
            compose.onNodeWithText("Supprimé", useUnmergedTree = true).assertExists()
            compose.onNodeWithText("Théorique", useUnmergedTree = true).assertExists()
            compose.onNodeWithText("À l’heure", useUnmergedTree = true).assertExists()
            compose.onNodeWithText("Perturbation signalée sur la ligne 608.", useUnmergedTree = true).assertExists()
            capture("08-arret")
            compose.onNodeWithContentDescription("Ajouter aux favoris").performClick()
            waitForText("Arrêt ajouté aux favoris.")

            // Retour à l'accueil : le trajet et l'arrêt favoris y sont, avec leur état.
            compose.onNodeWithText("Favoris", useUnmergedTree = true).performClick()
            waitForText("Trajets")
            waitForText("+6 min")
            capture("09-favoris")

            // Choix des lignes d'un arrêt favori : on décoche une direction, elle quitte l'accueil.
            waitForText("Ganges - Occitanie")
            compose.onNodeWithContentDescription("Options pour GANGES - MAIRIE").performClick()
            waitForText("Choisir les lignes")
            capture("09b-favoris-menu")
            compose.onNodeWithText("Choisir les lignes", useUnmergedTree = true).performClick()
            waitForText("vers Ganges - Occitanie")
            compose.onNodeWithText("vers Le Vigan - Occitanie", useUnmergedTree = true).assertExists()
            compose.onNodeWithText("vers Ganges - Occitanie", useUnmergedTree = true).performClick()
            capture("09c-favoris-lignes")
            compose.onNodeWithText("Enregistrer", useUnmergedTree = true).performClick()
            waitForText("Certaines lignes sont masquées")
            compose.waitUntil(10_000) {
                compose.onAllNodesWithText("Ganges - Occitanie", useUnmergedTree = true).fetchSemanticsNodes().isEmpty()
            }
            compose.onAllNodesWithText("Le Vigan - Occitanie", useUnmergedTree = true).fetchSemanticsNodes()
                .let { assert(it.size == 2) { "attendu : deux départs vers Le Vigan, trouvé ${it.size}" } }
            assert(app.store.hiddenLines.value.values.single().single().destination == "Ganges - Occitanie")
            capture("09d-favoris-filtre")

            // Suppression d'un trajet favori depuis son menu, puis annulation.
            val trajet = app.store.favoriteTrips.value.single()
            compose.onNodeWithContentDescription("Options pour ${trajet.from.name} → ${trajet.to.name}").performClick()
            waitForText("Supprimer")
            compose.onNodeWithText("Supprimer", useUnmergedTree = true).performClick()
            waitForText("Trajet retiré des favoris.")
            assert(app.store.favoriteTrips.value.isEmpty())
            capture("09e-favoris-trajet-supprime")
            compose.onNodeWithText("Annuler", useUnmergedTree = true).performClick()
            compose.waitUntil(5_000) { app.store.favoriteTrips.value.size == 1 }
            waitForText("Trajets")

            // Réglages : accent, thème sombre, À propos.
            compose.onNodeWithContentDescription("Réglages").performClick()
            waitForText("Rien à régler côté moteur.")
            compose.onNodeWithText("AGPL-3.0 ou ultérieure", useUnmergedTree = true).assertExists()
            compose.onNodeWithText("Le plein, c’est pour les autres.", useUnmergedTree = true).assertExists()
            capture("10-reglages")
            compose.onNodeWithContentDescription("Sauge").performClick()
            compose.onNodeWithText("Sombre", useUnmergedTree = true).performClick()
            compose.waitUntil(5_000) {
                app.store.settings.value.let { it.accent == AccentChoice.SAUGE && it.theme == ThemeChoice.DARK }
            }
            capture("11-reglages-sombre-sauge")
            compose.onNodeWithContentDescription("Retour").performClick()
            waitForText("Mes favoris")
            capture("12-favoris-sombre-sauge")
        }
    }
}

/** L'application, avec un planificateur de tâches factice : le vrai n'existe que sur un appareil. */
class AppDEssai : PadpermiApp() {
    override fun onCreate() {
        androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(this)
        super.onCreate()
    }
}
