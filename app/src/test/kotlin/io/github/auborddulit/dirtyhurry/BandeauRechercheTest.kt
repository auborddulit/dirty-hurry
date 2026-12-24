// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.auborddulit.dirtyhurry.ui.components.LoadingBanner
import io.github.auborddulit.dirtyhurry.ui.components.TickingInsignia
import io.github.auborddulit.dirtyhurry.ui.theme.DirtyHurryTheme
import io.github.auborddulit.kit.Kit
import io.github.auborddulit.kit.ModeTheme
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
import kotlin.math.hypot

/**
 * Bandeau « Recherche en cours… » avec les couleurs du kit (tickets n° 55 et 85) : l'insigne prend
 * la couleur du texte du bandeau, en clair comme en sombre ; seule sa grande aiguille tourne.
 * Captures dans app/build/captures.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = AppDEssai::class, qualifiers = "fr-w390dp-h844dp-xxhdpi")
class BandeauRechercheTest {
    @get:Rule
    val compose = createComposeRule(
        // La durée des animations réglée dans le téléphone : 0 quand elles sont supprimées.
        effectContext = object : MotionDurationScale {
            override val scaleFactor: Float get() = animations
        },
    )

    private var animations = 1f

    @After
    fun tearDown() = RuntimeEnvironment.setFontScale(1f)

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

    @Test
    fun `bandeau de recherche a police 200 %`() {
        RuntimeEnvironment.setFontScale(2f)
        afficher(ModeTheme.CLAIR, "92-bandeau-recherche-200")
    }

    @Test
    @Config(qualifiers = "fr-w844dp-h390dp-land-xxhdpi")
    fun `bandeau de recherche en paysage`() = afficher(ModeTheme.CLAIR, "93-bandeau-recherche-paysage")

    /** Affiche l'insigne animé seul, avec une horloge que l'essai avance lui-même. */
    private fun afficherInsigne() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            DirtyHurryTheme(theme = ModeTheme.CLAIR) {
                Surface(color = Kit.couleurs.fond) { Box(Modifier.testTag("insigne")) { TickingInsignia(96.dp) } }
            }
        }
        compose.mainClock.advanceTimeByFrame()
    }

    private fun image(): Bitmap = compose.onNodeWithTag("insigne").captureToImage().asAndroidBitmap()

    /** Points qui diffèrent entre deux images, en part de la largeur et de la hauteur de l'insigne. */
    private fun ecarts(a: Bitmap, b: Bitmap): List<Pair<Float, Float>> = buildList {
        for (y in 0 until a.height) for (x in 0 until a.width) {
            if (a.getPixel(x, y) != b.getPixel(x, y)) add(x / a.width.toFloat() to y / a.height.toFloat())
        }
    }

    @Test
    fun `l'aiguille tourne dans l'horloge, le reste de l'insigne ne bouge pas`() {
        afficherInsigne()
        val depart = image()
        compose.mainClock.advanceTimeBy(700)
        val apres = image()
        val ecarts = ecarts(depart, apres)
        assertTrue("L'aiguille devrait avoir tourné", ecarts.isNotEmpty())
        // Rien ne change hors du cadran : centre (24 ; 20,5) et rayon 8,5 dans le dessin de 48.
        ecarts.forEach { (x, y) ->
            assertTrue("Changement hors du cadran : $x ; $y", hypot(x * 48 - 24, y * 48 - 20.5f) < 8.5f)
        }
        compose.onRoot().captureRoboImage("build/captures/94-insigne-aiguille.png")
    }

    @Test
    fun `animations supprimees dans le telephone, l'insigne reste immobile`() {
        animations = 0f
        afficherInsigne()
        val depart = image()
        listOf(300L, 700L, 1_100L).forEach { duree ->
            compose.mainClock.advanceTimeBy(duree)
            assertTrue("L'insigne ne devrait pas bouger", ecarts(depart, image()).isEmpty())
        }
    }

    @Test
    fun `le lecteur d'ecran ne lit que le texte du bandeau`() {
        compose.setContent { DirtyHurryTheme(theme = ModeTheme.CLAIR) { LoadingBanner("Recherche en cours…") } }
        val bandeau = compose.onNodeWithText("Recherche en cours…").fetchSemanticsNode().config
        assertEquals(listOf("Recherche en cours…"), bandeau[SemanticsProperties.Text].map { it.text })
        assertEquals(LiveRegionMode.Polite, bandeau[SemanticsProperties.LiveRegion])
        assertNull(bandeau.getOrNull(SemanticsProperties.ContentDescription))
    }
}
