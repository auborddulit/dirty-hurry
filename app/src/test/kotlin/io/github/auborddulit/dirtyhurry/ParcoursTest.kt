// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.SystemClock
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.auborddulit.kit.Accent
import io.github.auborddulit.kit.ModeTheme
import io.github.auborddulit.dirtyhurry.data.FavoriteTrip
import io.github.auborddulit.dirtyhurry.data.FavoriteTrips
import io.github.auborddulit.dirtyhurry.model.Formats
import io.github.auborddulit.dirtyhurry.model.ModeFilter
import io.github.auborddulit.dirtyhurry.model.Place
import io.github.auborddulit.dirtyhurry.model.PlanRequest
import io.github.auborddulit.dirtyhurry.model.TransferComfort
import io.github.auborddulit.dirtyhurry.model.TripPreference
import io.github.auborddulit.dirtyhurry.motis.MotisClient
import kotlinx.coroutines.runBlocking
import okhttp3.Dns
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.net.InetAddress
import java.net.UnknownHostException
import java.time.Instant
import java.time.LocalDate
import java.util.concurrent.TimeUnit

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
    private lateinit var app: DirtyHurryApp

    @Before
    fun setUp() {
        server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val url = request.requestUrl!!
                val file = when (url.encodedPath) {
                    "/api/v1/geocode" -> {
                        val text = url.queryParameter("text").orEmpty()
                        when {
                            text.contains("Vigan") -> "geocode_le_vigan.json"
                            text.contains("St Roch") -> "geocode_gare_montpellier_st_roch.json"
                            text.contains("Nîmes") -> "geocode_gare_nimes.json"
                            text.contains("Matabiau") -> "geocode_gare_toulouse_matabiau.json"
                            text.contains("Narbonne") -> "geocode_gare_narbonne.json"
                            text.contains("Zzyzx") -> "geocode_aucun_resultat.json"
                            else -> "geocode_ganges_mairie.json"
                        }
                    }
                    "/api/v6/stoptimes" -> "stoptimes_retard_suppression_retouche.json"
                    "/api/v6/plan" -> when {
                        // Départs suivants d'une étape : trajets directs d'arrêt à arrêt.
                        url.queryParameter("maxTransfers") != "0" -> "plan_retard_retouche.json"
                        url.queryParameter("fromPlace").orEmpty().endsWith("_41269") -> "plan_suivants_tram1.json"
                        else -> "plan_suivants_608.json"
                    }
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
        app.motis = MotisClient(userAgent = "DirtyHurry/test", baseUrl = server.url("/").toString())
    }

    /**
     * Les réponses d'exemple datent du 14 décembre 2026. On les déplace à demain,
     * sinon l'app écarte à juste titre des départs déjà passés et l'essai dépend du jour où il tourne.
     * « Demain » se compte à l'heure de Paris, comme dans l'app, et les heures restent celles de Paris.
     */
    private fun demain(body: String): String = ReponsesExemple.deplacer(body, LocalDate.now(Formats.ZONE).plusDays(1))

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
            // Accueil vide : l'insigne et une phrase guident l'utilisateur.
            waitForText("Mes favoris")
            compose.onNodeWithText("Aucun favori", substring = true, useUnmergedTree = true).assertIsDisplayed()
            capture("01-favoris-vide")

            // Recherche d'itinéraire, avec suggestions.
            compose.onNodeWithText("Nouvel itinéraire", useUnmergedTree = true).performClick()
            waitForText("Où vas-tu\u00A0?")
            // Le résumé des options dit les modes, puis la préférence.
            compose.onNodeWithText("Tous les transports · le plus rapide", useUnmergedTree = true).assertIsDisplayed()
            capture("02-itineraire")

            // Options de trajet : un interrupteur par mode, et jamais la voiture.
            compose.onNodeWithText("Options de trajet", useUnmergedTree = true).performClick()
            waitForText("Train à grande vitesse")
            compose.onNodeWithText("Train régional", useUnmergedTree = true).assertExists()
            compose.onNodeWithText("Voiture\u00A0: option indisponible. C’est voulu.", useUnmergedTree = true).assertExists()
            capture("02b-options")
            compose.onNodeWithText("Train à grande vitesse", useUnmergedTree = true).performScrollTo().performClick()
            waitForText("6 transports sur 7")
            // Pour cette recherche seulement : les réglages généraux ne bougent pas.
            compose.onNodeWithText("Pour cette recherche seulement.", substring = true, useUnmergedTree = true).assertExists()
            assert(io.github.auborddulit.dirtyhurry.model.ModeFilter.HIGH_SPEED in app.store.settings.value.modes)
            capture("02c-options-sans-tgv")
            compose.onNodeWithText("Train à grande vitesse", useUnmergedTree = true).performScrollTo().performClick()
            waitForText("Tous les transports")
            compose.onNodeWithContentDescription("Retour").performClick()
            waitForText("Où vas-tu\u00A0?")
            // Préférence de trajet : elle se choisit dans les options et se lit sur l'écran de recherche.
            compose.onNodeWithText("Options de trajet", useUnmergedTree = true).performClick()
            waitForText("Le moins de marche")
            compose.onNodeWithText("Le moins de marche", useUnmergedTree = true).performClick()
            compose.onNodeWithContentDescription("Retour").performClick()
            waitForText("Tous les transports · moins de marche")
            // Marge aux correspondances : « Normale » d'office.
            compose.onNodeWithText("Options de trajet", useUnmergedTree = true).performClick()
            waitForText("Tranquille")
            compose.onNodeWithText("Tranquille", useUnmergedTree = true).performScrollTo().performClick()
            compose.onNodeWithText("Tranquille").assertIsSelected()
            capture("02e-options-marge")
            compose.onNodeWithContentDescription("Retour").performClick()
            waitForText("Tous les transports · moins de marche")
            assertEquals(TripPreference.FASTEST, app.store.settings.value.preference)
            assertEquals(TransferComfort.NORMAL, app.store.settings.value.transferComfort)

            // Repasser par l'accueil commence une nouvelle recherche : elle repart des réglages généraux.
            compose.onNodeWithText("Favoris", useUnmergedTree = true).performClick()
            waitForText("Mes favoris")
            compose.onNodeWithText("Nouvel itinéraire", useUnmergedTree = true).performClick()
            waitForText("Tous les transports · le plus rapide")
            compose.onNodeWithText("Options de trajet", useUnmergedTree = true).performClick()
            waitForText("Normale")
            compose.onNodeWithText("Normale").assertIsSelected()
            compose.onNodeWithContentDescription("Retour").performClick()
            waitForText("Où vas-tu\u00A0?")

            // Champ Départ touché : « Ma position » est proposée, avec la phrase sur l'envoi au serveur.
            compose.onNodeWithText("Départ").performClick()
            waitForText("Ma position")
            compose.onNodeWithText("Envoyée au serveur de calcul pour cette recherche", useUnmergedTree = true).assertExists()
            compose.onNodeWithText("Enregistrer un lieu…", useUnmergedTree = true).assertExists()
            capture("02d-itineraire-raccourcis")

            compose.onNodeWithText("Départ").performTextInput("Ganges")
            waitForText("GANGES - MAIRIE")
            capture("03-itineraire-suggestions")

            // L'étoile d'une suggestion enregistre le lieu sous le nom qu'on veut.
            compose.onNodeWithContentDescription("Enregistrer GANGES - MAIRIE comme lieu").performClick()
            waitForText("Enregistrer ce lieu")
            compose.onNodeWithText("Nom").performTextInput("Maison")
            capture("03b-itineraire-nommer-lieu")
            compose.onNodeWithText("Enregistrer", useUnmergedTree = true).performClick()
            compose.waitUntil(5_000) { app.store.savedPlaces.value.singleOrNull()?.name == "Maison" }
            assert(app.store.savedPlaces.value.single().place.id == "fr-reseau-lio-occitanie_1001233")
            compose.onNodeWithText("GANGES - MAIRIE", useUnmergedTree = true).performClick()

            // « Passer par » : un champ en plus, qu'on peut retirer.
            compose.onNodeWithText("Passer par un arrêt", useUnmergedTree = true).performScrollTo().performClick()
            compose.onNodeWithContentDescription("Retirer l’étape").assertExists()
            capture("03c-itineraire-passer-par")
            compose.onNodeWithContentDescription("Retirer l’étape").performClick()
            compose.onNodeWithContentDescription("Retirer l’étape").assertDoesNotExist()
            compose.onNodeWithText("Arrivée").performTextInput("Le Vigan")
            waitForText("LE VIGAN - Gaujac")
            compose.onNodeWithText("LE VIGAN - Gaujac", useUnmergedTree = true).performClick()
            compose.onNodeWithText("Chercher", useUnmergedTree = true).performScrollTo().performClick()

            // Trajets proposés : le retard nomme la ligne.
            waitForText("Car 608 en retard de 4\u00A0min")
            compose.onNodeWithText("Aucune voiture n’a été utilisée pour cette recherche.", useUnmergedTree = true).assertExists()
            compose.onNodeWithText("Trajet retour", useUnmergedTree = true).assertExists()
            capture("04-trajets")

            // Le bandeau rouvre le formulaire déjà rempli ; « Chercher » relance la même recherche.
            compose.onNode(
                SemanticsMatcher("modifier la recherche") {
                    it.config.getOrNull(SemanticsActions.OnClick)?.label == "Modifier cette recherche"
                },
            ).performClick()
            waitForText("Chercher")
            compose.onNodeWithText("LE VIGAN - Gaujac", useUnmergedTree = true).assertExists()
            capture("04b-modifier-recherche")
            compose.onNodeWithText("Chercher", useUnmergedTree = true).performScrollTo().performClick()
            waitForText("Car 608 en retard de 4\u00A0min")

            // Détail du trajet, puis ajout aux favoris.
            compose.onNodeWithText("Car 608 en retard de 4\u00A0min", useUnmergedTree = true).performClick()
            waitForText("Retard de 4\u00A0min", substring = true)
            compose.onNodeWithText("608 a environ 4\u00A0min de retard", substring = true, ignoreCase = true, useUnmergedTree = true).assertExists()
            // Total à pied, distance, réseau, commune et arrêts intermédiaires.
            compose.onNodeWithText("à pied", substring = true, useUnmergedTree = true).assertExists()
            compose.onNodeWithText("vers Gare Sud de France · 310", substring = true, useUnmergedTree = true).assertExists()
            compose.onNodeWithText("Tram · TaM", useUnmergedTree = true).assertExists()
            // Le jour du trajet, sous les heures : les mêmes mots que la carte d'un trajet favori.
            compose.onNodeWithText("Demain · ", substring = true, useUnmergedTree = true).assertExists()
            waitForText("Gare Sud de France, Montpellier")
            // Partager et calendrier sont deux boutons à icône en haut ; la carte a son bouton en toutes lettres.
            compose.onNodeWithContentDescription("Partager").assertExists()
            compose.onNodeWithContentDescription("Ajouter au calendrier").assertExists()
            compose.onNodeWithText("Voir sur la carte", useUnmergedTree = true).assertExists()
            compose.onNodeWithText("Mettre à jour", useUnmergedTree = true).assertExists()
            compose.onNodeWithText("tire vers le bas pour mettre à jour", substring = true, useUnmergedTree = true).assertExists()
            capture("05-detail")
            compose.onNodeWithText("21 arrêts intermédiaires", useUnmergedTree = true).performClick()
            waitForText("Odysseum")
            capture("05b-detail-arrets")
            // L'étoile du trajet est dans l'en-tête, à gauche de « Partager » : plus de bouton en bas de la frise.
            compose.onNodeWithText("Ajouter aux favoris", useUnmergedTree = true).assertDoesNotExist()
            compose.onNodeWithContentDescription("Ajouter aux favoris").performClick()
            waitForText("Trajet ajouté aux favoris.")
            compose.onNodeWithContentDescription("Retirer des favoris").assertExists()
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
            waitForText("+6\u00A0min")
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
            waitForText("+6\u00A0min")
            // Le lieu enregistré pendant la recherche a sa section.
            compose.onNodeWithText("Lieux", useUnmergedTree = true).assertExists()
            compose.onNodeWithText("Maison", useUnmergedTree = true).assertExists()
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
            // L'ordre du guide : Notifications, Itinéraires (réglage de l'app), Apparence, Langue, L'appli ; le pied de page donne version et licence.
            val ordre = listOf("Notifications", "Itinéraires", "Apparence", "Langue", "L’appli").map { titre ->
                compose.onNodeWithText(titre, useUnmergedTree = true).fetchSemanticsNode().positionInRoot.y
            }
            assertEquals(ordre.sorted(), ordre)
            compose.onNodeWithText("Dirty Hurry ", substring = true, useUnmergedTree = true).assertExists()
            assertTrue(compose.onAllNodesWithText("Vas-y, fais-moi voyager.", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
            capture("10-reglages")

            // Options de trajet générales : gardées, et reprises par chaque nouvelle recherche.
            compose.onNodeWithText("Options de trajet", useUnmergedTree = true).performScrollTo().performClick()
            waitForText("Chaque nouvelle recherche part de ces options.", substring = true)
            capture("10b-options-generales")
            compose.onNodeWithText("Le moins de marche", useUnmergedTree = true).performScrollTo().performClick()
            compose.waitUntil(5_000) { app.store.settings.value.preference == TripPreference.LEAST_WALKING }
            compose.onNodeWithContentDescription("Retour").performClick()
            waitForText("Tous les transports · moins de marche")

            // « À propos » : un écran à part, ouvert par la ligne « À propos » des réglages.
            compose.onNodeWithText("À propos", useUnmergedTree = true).performScrollTo().performClick()
            waitForText("Ce que l’appli envoie sur Internet")
            compose.onNodeWithText("Vas-y, fais-moi voyager.", useUnmergedTree = true).assertExists()
            compose.onNodeWithText("AGPL-3.0 ou ultérieure", useUnmergedTree = true).assertExists()
            compose.onNodeWithText("© 2026 auborddulit", useUnmergedTree = true).assertExists()
            compose.onNodeWithText("github.com/auborddulit/dirty-hurry", useUnmergedTree = true).assertExists()
            compose.onNodeWithText("Au serveur de calcul Transitous", useUnmergedTree = true).assertExists()
            capture("10a-a-propos")
            compose.onNodeWithText("Bibliothèques", useUnmergedTree = true).performScrollTo().performClick()
            waitForText("Outfit (police)", substring = true)
            capture("10a2-a-propos-bibliotheques")

            // Quoi de neuf : le journal des changements, en français, depuis « À propos ».
            compose.onNodeWithText("Quoi de neuf", useUnmergedTree = true).performScrollTo().performClick()
            waitForText("Dans cette version (", substring = true)
            // La première version est tout en bas de la liste : on y fait défiler.
            compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Première version de Padpermi."))
            compose.onNodeWithText("Première version de Padpermi.", useUnmergedTree = true).assertExists()
            capture("10b-quoi-de-neuf")
            // Retour : on revient à « À propos », puis aux réglages.
            compose.onNodeWithContentDescription("Retour").performClick()
            waitForText("Ce que l’appli envoie sur Internet")
            compose.onNodeWithContentDescription("Retour").performClick()
            waitForText("Rien à régler côté moteur.")
            compose.onNodeWithContentDescription("Sapin").performClick()
            compose.onNodeWithText("Sombre", useUnmergedTree = true).performClick()
            compose.waitUntil(5_000) {
                app.store.settings.value.let { it.accent == Accent.SAPIN && it.theme == ModeTheme.SOMBRE }
            }
            capture("11-reglages-sombre-vert")
            compose.onNodeWithText("À propos", useUnmergedTree = true).performScrollTo().performClick()
            waitForText("Ce que l’appli envoie sur Internet")
            capture("11b-a-propos-sombre-vert")
            compose.onNodeWithContentDescription("Retour").performClick()
            waitForText("Rien à régler côté moteur.")
            compose.onNodeWithContentDescription("Retour").performClick()
            waitForText("Mes favoris")
            capture("12-favoris-sombre-vert")
        }
    }

    @Test
    fun `depuis l'accueil vide, Trouver un arret ouvre l'onglet Departs`() {
        ActivityScenario.launch(MainActivity::class.java).use {
            waitForText("Trouver un arrêt")
            compose.onNodeWithText("Trouver un arrêt", useUnmergedTree = true).performClick()
            waitForText("Arrêt ou gare")
            assertEquals(0, server.requestCount)
        }
    }

    @Test
    fun `les departs suivants ne sont demandes qu'au toucher, puis relancent la recherche depuis l'arret`() {
        donnerLaPosition()
        app.store.savePlace("Chez Mamie", Place("12 rue des Lilas", null, 43.9919626, 3.6062857, area = "Le Vigan", isStop = false))
        ActivityScenario.launch(MainActivity::class.java).use {
            waitForText("Lieux")
            compose.onNodeWithText("Chez Mamie", useUnmergedTree = true).performClick()
            waitForText("Car 608 en retard de 4\u00A0min")
            compose.onNodeWithText("Car 608 en retard de 4\u00A0min", useUnmergedTree = true).performClick()
            waitForText("Voir sur la carte")
            compose.waitForIdle()

            // Ouvrir le détail ne demande aucun départ suivant au serveur.
            fun directs() = generateSequence { server.takeRequest(200, TimeUnit.MILLISECONDS) }
                .map { it.requestUrl!! }.filter { it.queryParameter("maxTransfers") == "0" }.toList()
            assertTrue(directs().isEmpty())
            val suivants = compose.onAllNodesWithContentDescription("Voir les départs suivants")
            assertEquals(2, suivants.fetchSemanticsNodes().size)

            // Un toucher : un seul appel, pour l'étape du tram, d'arrêt à arrêt et sans correspondance.
            suivants[0].performScrollTo().performClick()
            compose.waitUntil(10_000) {
                compose.onAllNodesWithContentDescription("12:01, Théorique").fetchSemanticsNodes().isNotEmpty()
            }
            val appels = directs()
            assertEquals(1, appels.size)
            assertTrue(appels[0].queryParameter("fromPlace")!!.endsWith("_41269"))
            assertTrue(appels[0].queryParameter("toPlace")!!.endsWith("_41241"))
            // Le tram de 12:06 arrive à 12:49, trop tard pour le car de 12:49 après deux minutes de marche.
            compose.onNodeWithContentDescription("12:06, Théorique, correspondance suivante manquée").assertExists()
            compose.onNodeWithText("12:06\u00A0: correspondance suivante manquée", useUnmergedTree = true).assertExists()
            compose.onNodeWithText("Touche une heure pour chercher la suite depuis cet arrêt.", useUnmergedTree = true).assertExists()
            capture("05c-detail-departs-suivants")

            // Toucher un départ : la recherche repart de cet arrêt, à cette heure, vers la même arrivée.
            compose.onNodeWithContentDescription("12:06, Théorique, correspondance suivante manquée").performClick()
            waitForText("Gare Sud de France → Chez Mamie")
            val relance = generateSequence { server.takeRequest(1, TimeUnit.SECONDS) }
                .map { it.requestUrl!! }.first { it.encodedPath == "/api/v6/plan" && it.queryParameter("maxTransfers") != "0" }
            assertTrue(relance.queryParameter("fromPlace")!!.endsWith("_41269"))
            assertEquals("43.9919626,3.6062857", relance.queryParameter("toPlace"))
            // Le tram de 12:06 à Paris, demain.
            val demain = LocalDate.now(Formats.ZONE).plusDays(1)
            assertEquals(ReponsesExemple.heureUniverselle(demain, 12, 6), relance.queryParameter("time"))
            assertEquals("false", relance.queryParameter("arriveBy"))
        }
    }

    /** Donne l'autorisation de position et une position toute fraîche, à Ganges. */
    private fun donnerLaPosition() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
        val manager = app.getSystemService(LocationManager::class.java)
        shadowOf(manager).setProviderEnabled(LocationManager.NETWORK_PROVIDER, true)
        shadowOf(manager).setLastKnownLocation(
            LocationManager.NETWORK_PROVIDER,
            Location(LocationManager.NETWORK_PROVIDER).apply {
                latitude = 43.9341
                longitude = 3.7092
                time = System.currentTimeMillis()
                // L'horloge de l'essai avance par bonds : on date la position assez loin pour qu'elle reste « fraîche ».
                elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos() + 3_600_000_000_000L
            },
        )
    }

    @Test
    fun `un lieu enregistre lance la recherche depuis ma position, puis le trajet retour`() {
        donnerLaPosition()
        app.store.savePlace("Chez Mamie", Place("12 rue des Lilas", null, 43.9919626, 3.6062857, area = "Le Vigan", isStop = false))
        ActivityScenario.launch(MainActivity::class.java).use {
            waitForText("Lieux")
            compose.onNodeWithText("12 rue des Lilas, Le Vigan", useUnmergedTree = true).assertExists()
            compose.onNodeWithText("depuis ta position", substring = true, useUnmergedTree = true).assertExists()
            capture("13-favoris-lieux")

            // Toucher le lieu : départ « Ma position », arrivée le lieu, sous le nom donné.
            compose.onNodeWithText("Chez Mamie", useUnmergedTree = true).performClick()
            waitForText("Ma position → Chez Mamie")
            waitForText("Car 608 en retard de 4\u00A0min")
            val plan = generateSequence { server.takeRequest(1, TimeUnit.SECONDS) }
                .first { it.requestUrl!!.encodedPath == "/api/v6/plan" }.requestUrl!!
            assertEquals("43.9341,3.7092", plan.queryParameter("fromPlace"))
            assertEquals("43.9919626,3.6062857", plan.queryParameter("toPlace"))
            // Une position n'est pas une recherche récente (elle peut, depuis le ticket n° 46, donner un trajet favori).
            assertTrue(app.store.recents.value.isEmpty())
            capture("14-trajets-depuis-ma-position")

            // Trajet retour : départ et arrivée échangés.
            compose.onNodeWithText("Trajet retour", useUnmergedTree = true).performScrollTo().performClick()
            waitForText("Chez Mamie → Ma position")
            val retour = generateSequence { server.takeRequest(1, TimeUnit.SECONDS) }
                .first { it.requestUrl!!.encodedPath == "/api/v6/plan" }.requestUrl!!
            assertEquals("43.9341,3.7092", retour.queryParameter("toPlace"))
            waitForText("Car 608 en retard de 4\u00A0min")
            compose.onNodeWithText("Car 608 en retard de 4\u00A0min", useUnmergedTree = true).performClick()
            waitForText("Voir sur la carte")
            compose.onNodeWithText("Ajouter aux favoris", useUnmergedTree = true).assertDoesNotExist()

            // Renommer puis supprimer le lieu depuis l'accueil.
            compose.onNodeWithText("Favoris", useUnmergedTree = true).performClick()
            waitForText("Lieux")
            compose.onNodeWithContentDescription("Options pour Chez Mamie").performClick()
            waitForText("Renommer")
            compose.onNodeWithText("Renommer", useUnmergedTree = true).performClick()
            waitForText("Renommer ce lieu")
            compose.onNode(hasSetTextAction()).performTextReplacement("Mamie")
            compose.onNodeWithText("Enregistrer", useUnmergedTree = true).performClick()
            compose.waitUntil(5_000) { app.store.savedPlaces.value.single().name == "Mamie" }
            compose.onNodeWithContentDescription("Options pour Mamie").performClick()
            waitForText("Supprimer")
            compose.onNodeWithText("Supprimer", useUnmergedTree = true).performClick()
            waitForText("Lieu supprimé")
            assertTrue(app.store.savedPlaces.value.isEmpty())
        }
    }

    /**
     * Un trajet favori tel que l'étoile du détail l'enregistre : Sud de France → Le Vigan, 11:51 → 14:09,
     * [jours] jours après aujourd'hui (négatif : avant), mis à jour pour la dernière fois à [majA].
     */
    private fun trajetFavori(jours: Long, majA: Long): FavoriteTrip {
        val body = ReponsesExemple.deplacer(
            javaClass.getResource("/motis/plan_retard_retouche.json")!!.readText(), LocalDate.now(Formats.ZONE).plusDays(jours),
        )
        val local = MockWebServer()
        local.enqueue(MockResponse().setBody(body))
        local.start()
        val request = PlanRequest(
            Place("Gare Sud de France", "fr-offre-de-transport-tam-en-temps-reel-gtfs-rt-urbain-et-suburbain_U_41269", 43.5953, 3.9234),
            Place("Le Vigan", "fr-reseau-lio-occitanie_1001237", 43.9907, 3.6062),
            0, arriveBy = false, modes = ModeFilter.ALL_TRANSIT,
        )
        val itinerary = runBlocking { MotisClient(userAgent = "DirtyHurry/test", baseUrl = local.url("/").toString()).plan(request) }
            .itineraries.single()
        local.shutdown()
        return FavoriteTrips.create(request, itinerary, longWalk = false, communes = emptyMap(), updatedAt = majA)!!
    }

    /** « Demain · sam. 19 déc. » ou « Hier · jeu. 17 déc. » : le jour d'un trajet favori, en haut de sa carte et dans son détail. */
    private fun dayOnCard(trip: FavoriteTrip): String {
        val date = Formats.localDate(trip.itinerary.start)
        val day = if (date.isAfter(LocalDate.now(Formats.ZONE))) "Demain" else "Hier"
        return day + " · " + java.time.format.DateTimeFormatter.ofPattern("EEE d MMM", java.util.Locale.FRENCH).format(date)
    }

    @Test
    fun `l'accueil montre un trajet favori a venir puis un trajet passe, et le detail s'ouvre sans connexion`() {
        val maintenant = System.currentTimeMillis() / 1000
        val passe = trajetFavori(jours = -1, majA = maintenant - 24 * 3600)
        val aVenir = trajetFavori(jours = 1, majA = maintenant - 3600)
        // Enregistrés dans le désordre : l'accueil les classe lui-même.
        app.store.toggleFavoriteTrip(passe)
        app.store.toggleFavoriteTrip(aVenir)

        ActivityScenario.launch(MainActivity::class.java).use {
            waitForText("Trajet passé")
            waitForText("Demain · ", substring = true)
            // Le trajet à venir d'abord, le trajet passé ensuite, avec « Chercher à nouveau ».
            val demain = compose.onNodeWithText("Demain · ", substring = true, useUnmergedTree = true).fetchSemanticsNode().positionInRoot.y
            val hier = compose.onNodeWithText("Hier · ", substring = true, useUnmergedTree = true).fetchSemanticsNode().positionInRoot.y
            assertTrue("à venir avant passé", demain < hier)
            compose.onNodeWithText("Chercher à nouveau", useUnmergedTree = true).assertExists()
            capture("15-favoris-trajet-a-venir-et-passe")
            // Le trajet passé n'est jamais redemandé : seules partent des demandes pour celui de demain.
            compose.waitUntil(10_000) { app.store.favoriteTrips.value.any { it.key == aVenir.key && it.updatedAt > aVenir.updatedAt } }
            val veille = Formats.localDate(passe.itinerary.start).toString()
            assertTrue(plans().none { it.queryParameter("time")!!.startsWith(veille) })
        }

        // Plus de réseau : le favori s'ouvre tel qu'il a été enregistré, avec l'heure de sa dernière mise à jour.
        val sansReseau = OkHttpClient.Builder().dns(object : Dns {
            override fun lookup(hostname: String): List<InetAddress> = throw UnknownHostException("Unable to resolve host")
        }).build()
        app.motis = MotisClient(userAgent = "DirtyHurry/test", baseUrl = server.url("/").toString(), http = sansReseau)
        val majA = Formats.hourMinute(app.store.favoriteTrips.value.first { it.key == aVenir.key }.updatedAt)
        ActivityScenario.launch(MainActivity::class.java).use {
            waitForText("Pas de connexion", substring = true)
            waitForText("Demain · ", substring = true)
            compose.onNodeWithContentDescription("Demain, ", substring = true).performClick()
            waitForText("Voir sur la carte")
            compose.onNodeWithText("Mis à jour à $majA", substring = true, useUnmergedTree = true).assertExists()
            compose.onNodeWithText(dayOnCard(aVenir), useUnmergedTree = true).assertExists()
            // Le retard connu à la dernière mise à jour reste affiché.
            compose.onNodeWithText("Retard de 4\u00A0min", substring = true, useUnmergedTree = true).assertExists()
            compose.onNodeWithContentDescription("Retirer des favoris").assertExists()
            capture("16-detail-favori-sans-connexion")

            // Le trajet passé s'ouvre aussi ; il ne se met plus à jour.
            compose.onNodeWithContentDescription("Retour").performClick()
            waitForText("Trajet passé")
            compose.onNodeWithContentDescription("Hier, ", substring = true).performClick()
            waitForText("Ce trajet est passé", substring = true)
            compose.onNodeWithText("Mettre à jour", useUnmergedTree = true).assertDoesNotExist()
            compose.onNodeWithText(dayOnCard(passe), useUnmergedTree = true).assertExists()
            capture("17-detail-trajet-passe")
        }
    }

    private fun lien(uri: String) =
        Intent(Intent.ACTION_VIEW, Uri.parse(uri), ApplicationProvider.getApplicationContext(), MainActivity::class.java)

    private fun plans() = (1..server.requestCount).mapNotNull { server.takeRequest(1, TimeUnit.SECONDS) }
        .mapNotNull { it.requestUrl }.filter { it.encodedPath == "/api/v6/plan" }

    /** Le jour demandé au serveur, à l'heure de Paris : l'heure envoyée est universelle, encore à la veille juste après minuit. */
    private fun jourDemande(plan: HttpUrl): LocalDate =
        Formats.localDate(Instant.parse(plan.queryParameter("time")).epochSecond)

    @Test
    fun `un lien de The French Tchou remplit la gare et l'heure, et ne cherche qu'apres le choix du depart`() {
        app.store.savePlace("Chez Mamie", Place("12 rue des Lilas", null, 43.9919626, 3.6062857, area = "Le Vigan", isStop = false))
        val jour = LocalDate.now(Formats.ZONE).plusDays(1)
        val uri = "dirtyhurry://itineraire?gare=Montpellier%20St%20Roch&heure=${jour}T08:02&sens=arriver"
        ActivityScenario.launch<MainActivity>(lien(uri)).use {
            // La gare du billet (« St Roch ») est retrouvée sous le nom du serveur, et mise en arrivée.
            waitForText("Où vas-tu\u00A0?")
            waitForText("Montpellier Saint-Roch")
            compose.onNodeWithText("08:02", substring = true, useUnmergedTree = true).assertIsDisplayed()
            // Le champ Départ attend : ses propositions sont déjà là, et rien n'a été cherché.
            waitForText("Chez Mamie")
            capture("40-lien-gare-remplie")
            assertTrue("aucune recherche d'itinéraire avant le choix du départ", plans().isEmpty())

            // Le départ choisi, la recherche part toute seule.
            compose.onNodeWithText("Chez Mamie", useUnmergedTree = true).performClick()
            waitForText("Chez Mamie → Montpellier Saint-Roch")
            val plan = plans().single()
            assertEquals("true", plan.queryParameter("arriveBy"))
            assertTrue(plan.queryParameter("toPlace").orEmpty().endsWith("_87173"))
            // Le serveur reçoit l'heure universelle : 07:02 en hiver, 06:02 en été.
            assertEquals(ReponsesExemple.heureUniverselle(jour, 8, 2), plan.queryParameter("time"))
        }
    }

    @Test
    fun `une gare au nom incertain laisse le choix a l'utilisateur`() {
        val jour = LocalDate.now(Formats.ZONE).plusDays(1)
        val uri = "dirtyhurry://itineraire?gare=Gare%20de%20N%C3%AEmes&heure=${jour}T18:30&sens=partir"
        ActivityScenario.launch<MainActivity>(lien(uri)).use {
            waitForText("Où vas-tu\u00A0?")
            // Aucun arrêt ne porte exactement ce nom : la liste s'affiche, Dirty Hurry ne choisit pas seul.
            waitForText("Nîmes Centre")
            compose.onNodeWithText("Nîmes Pont du Gard", useUnmergedTree = true).assertExists()
            capture("41-lien-gare-a-choisir")
            assertTrue(plans().isEmpty())
        }
    }

    @Test
    fun `un lien a deux gares connues affiche directement les trajets`() {
        val jour = LocalDate.now(Formats.ZONE).plusDays(1)
        val uri = "dirtyhurry://itineraire?de=Toulouse%20Matabiau&a=Montpellier%20St%20Roch&heure=${jour}T08:12&sens=partir"
        ActivityScenario.launch<MainActivity>(lien(uri)).use {
            waitForText("Toulouse Matabiau → Montpellier Saint-Roch")
            capture("42-lien-deux-gares")
            val plan = plans().single()
            assertEquals("false", plan.queryParameter("arriveBy"))
            assertTrue(plan.queryParameter("fromPlace").orEmpty().contains("7429fb60"))
            assertTrue(plan.queryParameter("toPlace").orEmpty().endsWith("_87173"))
            assertEquals(ReponsesExemple.heureUniverselle(jour, 8, 12), plan.queryParameter("time"))
        }
    }

    @Test
    fun `l'ancien lien padpermi affiche les memes trajets que le nouveau`() {
        val jour = LocalDate.now(Formats.ZONE).plusDays(1)
        val uri = "padpermi://itineraire?de=Toulouse%20Matabiau&a=Montpellier%20St%20Roch&heure=${jour}T08:12&sens=partir"
        ActivityScenario.launch<MainActivity>(lien(uri)).use {
            waitForText("Toulouse Matabiau → Montpellier Saint-Roch")
            val plan = plans().single()
            assertEquals("false", plan.queryParameter("arriveBy"))
            assertTrue(plan.queryParameter("fromPlace").orEmpty().contains("7429fb60"))
            assertTrue(plan.queryParameter("toPlace").orEmpty().endsWith("_87173"))
            assertEquals(ReponsesExemple.heureUniverselle(jour, 8, 12), plan.queryParameter("time"))
        }
    }

    @Test
    fun `Android confie a l'app le nouveau lien et l'ancien`() {
        // Sans nommer l'app, comme le fait un lien touché ailleurs : c'est le manifeste qui répond.
        fun ouvre(uri: String) = app.packageManager.resolveActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(uri)).addCategory(Intent.CATEGORY_BROWSABLE),
            PackageManager.MATCH_DEFAULT_ONLY,
        )?.activityInfo?.name
        val params = "gare=Narbonne&heure=2026-12-20T08:02&sens=partir"
        assertEquals(MainActivity::class.java.name, ouvre("dirtyhurry://itineraire?$params"))
        assertEquals(MainActivity::class.java.name, ouvre("padpermi://itineraire?$params"))
        assertNull(ouvre("dirtyhurry://autre?$params"))
        assertNull(ouvre("padpermi://autre?$params"))
    }

    @Test
    fun `un lien a deux fois la meme gare ne remplit que le depart et ne cherche rien`() {
        val jour = LocalDate.now(Formats.ZONE).plusDays(1)
        val uri = "dirtyhurry://itineraire?de=Narbonne&a=NARBONNE&heure=${jour}T18:30&sens=partir"
        ActivityScenario.launch<MainActivity>(lien(uri)).use {
            waitForText("Où vas-tu\u00A0?")
            // Le départ est trouvé ; l'arrivée reste vide, avec « Ma position » proposée.
            waitForText("Ma position")
            compose.onNodeWithText("Narbonne", useUnmergedTree = true).assertExists()
            compose.onNodeWithText("NARBONNE", useUnmergedTree = true).assertDoesNotExist()
            capture("43b-lien-meme-gare")
            assertTrue(plans().isEmpty())
        }
    }

    @Test
    fun `avec deux gares dont une incertaine, la recherche attend le choix`() {
        val jour = LocalDate.now(Formats.ZONE).plusDays(1)
        val uri = "dirtyhurry://itineraire?de=Gare%20de%20N%C3%AEmes&a=Narbonne&heure=${jour}T18:30&sens=partir"
        ActivityScenario.launch<MainActivity>(lien(uri)).use {
            waitForText("Où vas-tu\u00A0?")
            // Narbonne est trouvée ; pour le départ, la liste s'affiche et rien n'est cherché.
            waitForText("Nîmes Centre")
            compose.onNodeWithText("Narbonne", useUnmergedTree = true).assertExists()
            capture("43-lien-deux-gares-une-a-choisir")
            assertTrue(plans().isEmpty())

            // Le départ choisi, la recherche part toute seule.
            compose.onNodeWithText("Nîmes Centre", useUnmergedTree = true).performClick()
            waitForText("Nîmes Centre → Narbonne")
            assertEquals(ReponsesExemple.heureUniverselle(jour, 18, 30), plans().single().queryParameter("time"))
        }
    }

    @Test
    fun `lien a une gare avec une heure passee, rien n'est cherche avant Partir maintenant`() {
        app.store.savePlace("Chez Mamie", Place("12 rue des Lilas", null, 43.9919626, 3.6062857, area = "Le Vigan", isStop = false))
        val hier = LocalDate.now(Formats.ZONE).minusDays(1)
        val uri = "dirtyhurry://itineraire?gare=Montpellier%20St%20Roch&heure=${hier}T08:02&sens=arriver"
        ActivityScenario.launch<MainActivity>(lien(uri)).use {
            waitForText("Où vas-tu\u00A0?")
            waitForText("Cette heure est déjà passée", substring = true)
            compose.onNodeWithText("Rien n'a encore été cherché", substring = true, useUnmergedTree = true).assertExists()
            compose.onNodeWithText("Partir maintenant", useUnmergedTree = true).assertExists()
            capture("44-lien-heure-passee-une-gare")

            // Même avec les deux lieux choisis, la recherche attend.
            waitForText("Chez Mamie")
            compose.onNodeWithText("Chez Mamie", useUnmergedTree = true).performClick()
            compose.waitForIdle()
            waitForText("Partir maintenant")
            assertTrue("aucune recherche d'itinéraire avec une heure passée", plans().isEmpty())
            capture("45-lien-heure-passee-lieux-choisis")

            // « Partir maintenant » : Partir, Maintenant, et la recherche part tout de suite.
            compose.onNodeWithText("Partir maintenant", useUnmergedTree = true).performScrollTo().performClick()
            waitForText("Chez Mamie → Montpellier Saint-Roch")
            val plan = plans().single()
            assertEquals("false", plan.queryParameter("arriveBy"))
            assertTrue(plan.queryParameter("toPlace").orEmpty().endsWith("_87173"))
            // « Maintenant » : l'heure n'est pas celle du lien (hier).
            assertNotEquals(hier, jourDemande(plan))
        }
    }

    @Test
    fun `lien a une gare avec une heure passee, Chercher cherche a l'heure affichee`() {
        app.store.savePlace("Chez Mamie", Place("12 rue des Lilas", null, 43.9919626, 3.6062857, area = "Le Vigan", isStop = false))
        val hier = LocalDate.now(Formats.ZONE).minusDays(1)
        val uri = "dirtyhurry://itineraire?gare=Toulouse%20Matabiau&heure=${hier}T08:12&sens=partir"
        ActivityScenario.launch<MainActivity>(lien(uri)).use {
            waitForText("Cette heure est déjà passée", substring = true)
            capture("46-lien-heure-passee-partir")
            assertTrue(plans().isEmpty())
            // L'arrivée est choisie à la main, puis Chercher : l'heure du lien est gardée.
            waitForText("Chez Mamie")
            compose.onNodeWithText("Chez Mamie", useUnmergedTree = true).performClick()
            compose.onNodeWithText("Chercher", useUnmergedTree = true).performScrollTo().performClick()
            waitForText("Toulouse Matabiau → Chez Mamie")
            val plan = plans().single()
            assertEquals("false", plan.queryParameter("arriveBy"))
            assertEquals(ReponsesExemple.heureUniverselle(hier, 8, 12), plan.queryParameter("time"))
        }
    }

    @Test
    fun `lien a deux gares avec une heure passee, rien n'est cherche avant Partir maintenant`() {
        val hier = LocalDate.now(Formats.ZONE).minusDays(1)
        val uri = "dirtyhurry://itineraire?de=Toulouse%20Matabiau&a=Montpellier%20St%20Roch&heure=${hier}T08:12&sens=partir"
        ActivityScenario.launch<MainActivity>(lien(uri)).use {
            waitForText("Cette heure est déjà passée", substring = true)
            // Les deux gares sont choisies, l'heure est affichée comme reçue, et rien n'est cherché.
            compose.waitUntil(10_000) {
                compose.onAllNodesWithText("Toulouse Matabiau", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() &&
                    compose.onAllNodesWithText("Montpellier Saint-Roch", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
            }
            capture("47-lien-heure-passee-deux-gares")
            assertTrue(plans().isEmpty())

            compose.onNodeWithText("Partir maintenant", useUnmergedTree = true).performScrollTo().performClick()
            waitForText("Toulouse Matabiau → Montpellier Saint-Roch")
            val plan = plans().single()
            assertEquals("false", plan.queryParameter("arriveBy"))
            assertNotEquals(hier, jourDemande(plan))
        }
    }

    @Test
    fun `une gare inconnue du serveur est dite, le nom reste et rien n'est cherche`() {
        val jour = LocalDate.now(Formats.ZONE).plusDays(1)
        val uri = "dirtyhurry://itineraire?de=Zzyzx%20Centrale&a=Narbonne&heure=${jour}T18:30&sens=partir"
        ActivityScenario.launch<MainActivity>(lien(uri)).use {
            waitForText("Dirty Hurry ne trouve pas la gare", substring = true)
            compose.onNodeWithText("«\u00a0Zzyzx Centrale\u00a0»", substring = true, useUnmergedTree = true).assertExists()
            compose.onNodeWithText("dans «\u00a0Départ\u00a0»", substring = true, useUnmergedTree = true).assertExists()
            // Le nom reçu reste dans le champ ; l'heure aussi ; aucun avertissement d'heure passée.
            compose.onNodeWithText("Zzyzx Centrale", useUnmergedTree = true).assertExists()
            compose.onNodeWithText("18:30", substring = true, useUnmergedTree = true).assertExists()
            assertTrue(compose.onAllNodesWithText("Cette heure est déjà passée", substring = true, useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
            capture("48-lien-gare-inconnue")
            assertTrue(plans().isEmpty())

            // Dès que le nom est modifié, l'encadré disparaît.
            compose.onNodeWithText("Zzyzx Centrale").performTextInput("e")
            compose.waitUntil(10_000) {
                compose.onAllNodesWithText("Dirty Hurry ne trouve pas la gare", substring = true, useUnmergedTree = true).fetchSemanticsNodes().isEmpty()
            }
            assertTrue(plans().isEmpty())
        }
    }

    @Test
    fun `un lien illisible ouvre l'accueil`() {
        ActivityScenario.launch<MainActivity>(lien("dirtyhurry://itineraire?gare=Narbonne&heure=demain&sens=partir")).use {
            waitForText("Mes favoris")
            assertEquals(0, server.requestCount)
        }
    }
}

/** L'application, avec un planificateur de tâches factice : le vrai n'existe que sur un appareil. */
class AppDEssai : DirtyHurryApp() {
    override fun onCreate() {
        androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(this)
        super.onCreate()
    }
}
