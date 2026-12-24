// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry

import android.content.Intent
import android.provider.CalendarContract
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import io.github.auborddulit.kit.ModeTheme
import io.github.auborddulit.dirtyhurry.model.CalendarFile
import io.github.auborddulit.dirtyhurry.model.Departure
import io.github.auborddulit.dirtyhurry.model.Formats
import io.github.auborddulit.dirtyhurry.model.Itinerary
import io.github.auborddulit.dirtyhurry.model.Line
import io.github.auborddulit.dirtyhurry.model.ModeFilter
import io.github.auborddulit.dirtyhurry.model.Place
import io.github.auborddulit.dirtyhurry.model.PlanRequest
import io.github.auborddulit.dirtyhurry.model.RealtimeStatus
import io.github.auborddulit.dirtyhurry.model.StatusKind
import io.github.auborddulit.dirtyhurry.model.TripLabels
import io.github.auborddulit.dirtyhurry.model.TripPreference
import io.github.auborddulit.dirtyhurry.model.TripProgress
import io.github.auborddulit.dirtyhurry.model.VehicleKind
import io.github.auborddulit.dirtyhurry.motis.MotisClient
import io.github.auborddulit.dirtyhurry.ui.components.DepartureCompactRow
import io.github.auborddulit.dirtyhurry.ui.components.DepartureRow
import io.github.auborddulit.dirtyhurry.ui.components.TripCard
import io.github.auborddulit.dirtyhurry.ui.components.preferenceLabelRes
import io.github.auborddulit.dirtyhurry.ui.detail.CalendarDialog
import io.github.auborddulit.dirtyhurry.ui.detail.TripExport
import io.github.auborddulit.dirtyhurry.ui.detail.TripTimeline
import io.github.auborddulit.dirtyhurry.ui.detail.detailLegs
import io.github.auborddulit.dirtyhurry.ui.theme.DirtyHurryTheme
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Morceaux d'écran qui dépendent de l'heure ou de la position, affichés seuls avec des données choisies :
 * la frise du détail (voies, « Tu es ici »), les départs « dans 5 min », le texte partagé et le calendrier.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = AppDEssai::class, qualifiers = "fr-w390dp-h844dp-xxhdpi")
class DetailEtDepartsTest {
    @get:Rule
    val compose = createComposeRule()

    /** Un vrai trajet enregistré (Villefranche → Ganges), auquel on ajoute des voies. */
    private fun trajet(): Itinerary {
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody(javaClass.getResource("/motis/plan_villefranche_ganges_arriver.json")!!.readText()))
        server.start()
        val client = MotisClient(userAgent = "DirtyHurry/test (+https://example.invalid)", baseUrl = server.url("/").toString())
        val from = Place("Villefranche - Vernet-les-Bains", null, 42.59, 2.37, isStop = false)
        val to = Place("GANGES - MAIRIE", null, 43.93, 3.70, isStop = false)
        val found = runBlocking { client.plan(PlanRequest(from, to, 0, true, ModeFilter.ALL_TRANSIT)) }
            .itineraries.first { it.transfers >= 1 }
        server.shutdown()
        var seen = 0
        return found.copy(
            legs = found.legs.map { leg ->
                if (!leg.isTransit) leg else leg.copy(fromTrack = listOf("2", "C", "7")[seen % 3], toTrack = "A").also { seen++ }
            },
        )
    }

    @Test
    fun `la frise montre les voies et la position, y compris entre les arrets deplies`() {
        val itinerary = trajet()
        val legs = detailLegs(itinerary)
        val index = legs.indexOfFirst { it.isTransit && it.intermediateStops.size >= 2 }
        val leg = legs[index]
        // Position à mi-chemin entre le premier et le deuxième arrêt traversé.
        val a = leg.intermediateStops[0].point!!
        val b = leg.intermediateStops[1].point!!
        val here = TripProgress.locate(legs, io.github.auborddulit.dirtyhurry.model.GeoPoint((a.lat + b.lat) / 2, (a.lon + b.lon) / 2))!!
        assertEquals(index, here.legIndex)
        assertEquals(leg.intermediateStops[0].name, here.afterStop)

        compose.setContent {
            DirtyHurryTheme(theme = ModeTheme.CLAIR) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                    TripTimeline(legs, emptyMap(), here)
                }
            }
        }
        val phrase = "Tu es ici, après ${leg.intermediateStops[0].name}"
        compose.onNodeWithText(phrase, useUnmergedTree = true).assertExists()
        val rail = leg.kind == VehicleKind.TRAIN || leg.kind == VehicleKind.TRAM || leg.kind == VehicleKind.METRO
        assertTrue(compose.onAllNodesWithText(if (rail) "Voie 2" else "Quai 2", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(compose.onAllNodesWithText("A", substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        compose.onRoot().captureRoboImage("build/captures/30-detail-voies-position.png")

        // Arrêts dépliés : la phrase se place entre les deux arrêts, une seule fois.
        compose.onAllNodesWithText("arrêts intermédiaires", substring = true, useUnmergedTree = true)[0].performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(1, compose.onAllNodesWithText(phrase, useUnmergedTree = true).fetchSemanticsNodes().size)
        compose.onRoot().captureRoboImage("build/captures/31-detail-position-arrets.png")
    }

    @Test
    fun `un depart a moins d'une heure garde son heure a gauche et met dans X min a droite`() {
        val now = Formats.epochSeconds(java.time.LocalDateTime.of(2026, 12, 14, 6, 39))
        fun depart(minutes: Int, kind: StatusKind, delay: Int = 0, track: String? = null, to: String = "Le Vigan") = Departure(
            tripId = "t$minutes", time = now + minutes * 60L, scheduledTime = now + (minutes - delay) * 60L,
            line = Line(VehicleKind.COACH, "608", "liO"), destination = to, status = RealtimeStatus(kind, delay), track = track,
        )
        val list = listOf(
            depart(4, StatusKind.LATE, delay = 6),
            depart(22, StatusKind.ON_TIME, track = "3", to = "Ganges"),
            depart(40, StatusKind.CANCELLED),
            depart(106, StatusKind.THEORETICAL),
        )
        compose.setContent {
            DirtyHurryTheme(theme = ModeTheme.CLAIR) {
                Column(Modifier.fillMaxSize().padding(16.dp)) {
                    list.forEach { DepartureRow(it, now = now) }
                    list.take(2).forEach { DepartureCompactRow(it, now = now) }
                }
            }
        }
        // Les lignes fusionnent leur contenu pour le lecteur d'écran : on cherche les textes dans l'arbre non fusionné.
        fun noeud(text: String, index: Int = 0) = compose.onAllNodesWithText(text, useUnmergedTree = true)[index].fetchSemanticsNode().boundsInRoot
        // L'heure reste à gauche, « dans 4 min » à droite, et l'état dessous.
        val heure = noeud("06:43")
        val compte = noeud("dans\u00A04\u00A0min")
        val etat = noeud("+6\u00A0min")
        assertTrue("le compte à rebours est à droite de l'heure", compte.left > heure.right)
        assertTrue("l'état est sous le compte à rebours", etat.top >= compte.bottom - 1f && etat.right == compte.right)
        // Le départ supprimé n'a pas de compte à rebours ; au-delà d'une heure, l'état seul.
        assertEquals(2, compose.onAllNodesWithText("dans\u00A04\u00A0min", useUnmergedTree = true).fetchSemanticsNodes().size) // la ligne et sa version courte
        assertEquals(0, compose.onAllNodesWithText("dans\u00A040\u00A0min", useUnmergedTree = true).fetchSemanticsNodes().size)
        assertEquals(0, compose.onAllNodesWithText("dans\u00A0106\u00A0min", useUnmergedTree = true).fetchSemanticsNodes().size)
        // Même colonne d'heure avec ou sans compte à rebours : la destination de la 1re ligne (« dans 4 min ») et celle
        // de la 3e (08:25, sans compte à rebours) commencent au même endroit.
        assertEquals(noeud("Le Vigan", 0).left, noeud("Le Vigan", 2).left, 0.5f)
        // Le lecteur d'écran lit l'heure et le compte à rebours, une seule fois par ligne.
        compose.onAllNodesWithContentDescription("Car 608 direction Le Vigan, dans\u00A04\u00A0min, à 06:43", substring = true)
            .assertCountEquals(2)
        compose.onRoot().captureRoboImage("build/captures/32-departs-en-minutes.png")
    }

    @Test
    fun `le texte partage et le calendrier decrivent le trajet, un rendez-vous par vehicule`() {
        val itinerary = trajet()
        val context = ApplicationProvider.getApplicationContext<DirtyHurryApp>()
        val text = TripExport.shareText(context, itinerary, "Villefranche", "Ganges")
        val lines = text.lines()
        assertEquals("Villefranche → Ganges", lines[0])
        assertTrue(lines[1], lines[1].contains(Formats.hourMinute(itinerary.start) + " → " + Formats.hourMinute(itinerary.end)))
        assertEquals(detailLegs(itinerary).size, lines.drop(3).takeWhile { it.isNotBlank() }.size)
        assertTrue(text, text.contains("(Voie 2)") || text.contains("(Quai 2)"))
        assertEquals("Envoyé depuis Dirty Hurry", lines.last())

        val vehicles = itinerary.legs.filter { it.isTransit }
        val events = TripExport.calendarEvents(context, itinerary, "Villefranche", "Ganges")
        assertEquals(vehicles.size, events.size)
        events.forEachIndexed { index, event ->
            assertEquals(vehicles[index].start, event.start)
            assertEquals(vehicles[index].end, event.end)
            assertTrue(event.title, event.title.contains(vehicles[index].fromName + " → " + vehicles[index].toName))
            assertTrue(event.location.startsWith(vehicles[index].fromName))
            assertTrue(event.description, event.description.contains("Étape ${index + 1} sur ${vehicles.size}"))
            assertTrue(event.description.contains("Ton voyage\nVillefranche → Ganges\nDépart le "))
            assertTrue(event.description.contains("Correspondance à "))
        }
        assertEquals(events.size, events.map { it.uid }.distinct().size)
        val file = CalendarFile.build(events, 0)
        assertEquals(vehicles.size, Regex("BEGIN:VEVENT").findAll(file).count())
        println("----- Texte partagé\n$text\n----- Premier rendez-vous\n${events.first().title}\n${events.first().location}\n${events.first().description}")
    }

    @Test
    fun `les trajets proposes portent leurs etiquettes, et la preference decide de celui mis en avant`() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody(javaClass.getResource("/motis/plan_villefranche_ganges_arriver.json")!!.readText()))
        server.start()
        val client = MotisClient(userAgent = "DirtyHurry/test (+https://example.invalid)", baseUrl = server.url("/").toString())
        val from = Place("Villefranche - Vernet-les-Bains", null, 42.59, 2.37, isStop = false)
        val to = Place("GANGES - MAIRIE", null, 43.93, 3.70, isStop = false)
        val list = runBlocking { client.plan(PlanRequest(from, to, 0, true, ModeFilter.ALL_TRANSIT)) }.itineraries
        server.shutdown()
        assertTrue("Il faut plusieurs trajets pour comparer", list.size >= 2)
        val labels = TripLabels.labels(list)
        val preferred = TripLabels.preferred(list, TripPreference.FEWEST_TRANSFERS)
        assertEquals(list.minOf { it.transfers }, list.first { it.id == preferred }.transfers)
        compose.setContent {
            DirtyHurryTheme(theme = ModeTheme.CLAIR) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                    list.forEach { itinerary ->
                        TripCard(
                            itinerary = itinerary,
                            highlighted = itinerary.id == preferred,
                            now = itinerary.start,
                            onClick = { },
                            labels = labels[itinerary.id].orEmpty().map { stringResource(preferenceLabelRes(it)) },
                        )
                    }
                }
            }
        }
        // Chaque étiquette gagnée est écrite en toutes lettres sur sa carte.
        labels.values.flatten().distinct().forEach { label ->
            val text = when (label) {
                TripPreference.FASTEST -> "Le plus rapide"
                TripPreference.FEWEST_TRANSFERS -> "Moins de correspondances"
                TripPreference.LEAST_WALKING -> "Moins de marche"
            }
            assertEquals(1, compose.onAllNodesWithText(text, useUnmergedTree = true).fetchSemanticsNodes().size)
        }
        println("ETIQUETTES " + list.map { Triple(it.durationSeconds / 60, it.transfers, labels[it.id]) })
        compose.onRoot().captureRoboImage("build/captures/33-trajets-etiquettes.png")
    }

    @Test
    fun `le calendrier propose les vehicules un par un et remplit le rendez-vous de l'agenda`() {
        val itinerary = trajet()
        val context = ApplicationProvider.getApplicationContext<DirtyHurryApp>()
        val events = TripExport.calendarEvents(context, itinerary, "Villefranche", "Ganges")
        assertTrue(events.size >= 2)

        // Ce que reçoit l'agenda : un nouveau rendez-vous, avec ses heures, son titre, son lieu et sa description.
        val intent = TripExport.insertIntent(events[1])
        assertEquals(Intent.ACTION_INSERT, intent.action)
        assertEquals(CalendarContract.Events.CONTENT_URI, intent.data)
        assertEquals(events[1].start * 1000, intent.getLongExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, 0))
        assertEquals(events[1].end * 1000, intent.getLongExtra(CalendarContract.EXTRA_EVENT_END_TIME, 0))
        assertEquals(events[1].title, intent.getStringExtra(CalendarContract.Events.TITLE))
        assertEquals(events[1].location, intent.getStringExtra(CalendarContract.Events.EVENT_LOCATION))
        assertEquals(events[1].description, intent.getStringExtra(CalendarContract.Events.DESCRIPTION))

        var sent by mutableStateOf(emptySet<Int>())
        var closed = false
        compose.setContent {
            DirtyHurryTheme(theme = ModeTheme.CLAIR) {
                CalendarDialog(events, sent, onAdd = { sent = sent + it }, onDismiss = { closed = true })
            }
        }
        events.forEachIndexed { index, _ ->
            compose.onNodeWithText("Ajouter le rendez-vous ${index + 1}", useUnmergedTree = true).assertExists()
        }
        compose.onNodeWithText("Ajouter le rendez-vous 1", useUnmergedTree = true).performClick()
        compose.waitForIdle()
        assertEquals(setOf(0), sent)
        // Le premier est marqué par une coche et des mots ; les suivants restent à ajouter.
        compose.onNodeWithText("Ouvert dans l’agenda", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Ajouter le rendez-vous 1", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("Ajouter le rendez-vous 2", useUnmergedTree = true).assertExists()
        captureScreenRoboImage("build/captures/34-calendrier-un-par-un.png")
        compose.onNodeWithText("Terminé", useUnmergedTree = true).performClick()
        assertTrue(closed)
    }
}
