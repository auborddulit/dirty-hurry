// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.auborddulit.kit.Kit
import io.github.auborddulit.kit.ModeTheme
import io.github.auborddulit.dirtyhurry.ui.components.LoadingBanner
import io.github.auborddulit.dirtyhurry.ui.theme.DirtyHurryTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Bandeau « Recherche en cours… » avec les couleurs du kit (ticket n° 55) : la mascotte prend
 * la couleur du texte du bandeau, en clair comme en sombre. Captures dans app/build/captures.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = AppDEssai::class, qualifiers = "fr-w390dp-h844dp-xxhdpi")
class BandeauRechercheTest {
    @get:Rule
    val compose = createComposeRule()

    private fun afficher(theme: ModeTheme, nom: String) {
        compose.setContent {
            DirtyHurryTheme(theme = theme) {
                Surface(color = Kit.couleurs.fond, contentColor = Kit.couleurs.texte) {
                    LoadingBanner("Recherche en cours…", Modifier.fillMaxWidth().padding(16.dp))
                }
            }
        }
        compose.onNodeWithText("Recherche en cours…", useUnmergedTree = true).assertExists()
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/captures/$nom.png")
    }

    @Test
    fun `bandeau de recherche en theme clair`() = afficher(ModeTheme.CLAIR, "90-bandeau-recherche-clair")

    @Test
    fun `bandeau de recherche en theme sombre`() = afficher(ModeTheme.SOMBRE, "91-bandeau-recherche-sombre")
}
