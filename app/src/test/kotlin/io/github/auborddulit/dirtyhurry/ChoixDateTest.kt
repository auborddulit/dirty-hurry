// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.auborddulit.kit.ModeTheme
import io.github.auborddulit.dirtyhurry.data.Store
import io.github.auborddulit.dirtyhurry.model.Formats
import io.github.auborddulit.dirtyhurry.motis.MotisClient
import io.github.auborddulit.dirtyhurry.ui.itineraire.ItineraireScreen
import io.github.auborddulit.dirtyhurry.ui.itineraire.TripSearchViewModel
import io.github.auborddulit.dirtyhurry.ui.itineraire.pickerStartDate
import io.github.auborddulit.dirtyhurry.ui.theme.DirtyHurryTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalDateTime

/** Le calendrier du choix de date s'ouvre sans planter, quelle que soit la date affichée (ticket n° 30). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], application = AppDEssai::class, qualifiers = "fr-w390dp-h844dp-xxhdpi")
class ChoixDateTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `le jour marque a l'ouverture reste dans les annees du calendrier`() {
        val today = LocalDate.of(2026, 12, 17)
        assertEquals(LocalDate.of(2027, 3, 5), pickerStartDate(LocalDate.of(2027, 3, 5), today))
        listOf(LocalDate.MAX, LocalDate.MIN, LocalDate.of(9999, 1, 1), LocalDate.of(1, 1, 1), LocalDate.of(-1, 1, 1))
            .forEach { assertEquals(it.toString(), today, pickerStartDate(it, today)) }
    }

    @Test
    fun `le calendrier s'ouvre meme pour une date lointaine`() {
        val app = ApplicationProvider.getApplicationContext<DirtyHurryApp>()
        app.getSharedPreferences("dirtyhurry", 0).edit().clear().commit()
        val model = TripSearchViewModel(Store(app), MotisClient(userAgent = "DirtyHurry/test", baseUrl = "http://localhost:1/"))
        compose.setContent {
            DirtyHurryTheme(theme = ModeTheme.CLAIR) {
                ItineraireScreen(model, onOptions = {}, onSearch = {}, onMessage = {})
            }
        }
        // Le bouton de l'heure (« 1 janv. 00:00 ») ouvre le choix de la date et de l'heure.
        model.setDateTime(LocalDateTime.of(999_999_999, 1, 1, 0, 0))
        compose.onNode(hasText("00:00", substring = true) and hasClickAction()).performClick()
        listOf(
            LocalDateTime.of(999_999_999, 1, 1, 0, 0),
            LocalDateTime.of(9999, 1, 1, 0, 0),
            LocalDateTime.of(1, 1, 1, 0, 0),
            LocalDateTime.of(-1, 1, 1, 0, 0),
        ).forEach { far ->
            model.setDateTime(far)
            compose.waitForIdle()
            compose.onNode(hasContentDescription("Date\u00A0:", substring = true)).performClick()
            // Le calendrier s'ouvre sur aujourd'hui ; « OK » garde l'heure et prend ce jour.
            compose.onNodeWithText("OK", useUnmergedTree = true).performClick()
            compose.waitForIdle()
            val today = Formats.localDate(System.currentTimeMillis() / 1000)
            assertEquals(far.toString(), LocalDateTime.of(today, far.toLocalTime()), model.form.value.dateTime)
        }
    }
}
