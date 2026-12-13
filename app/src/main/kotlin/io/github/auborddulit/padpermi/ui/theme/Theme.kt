// Padpermi — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.padpermi.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import io.github.auborddulit.padpermi.data.AccentChoice
import io.github.auborddulit.padpermi.data.ThemeChoice

// Seul fichier de l'app qui contient des codes couleur. Les écrans passent tous par PadpermiTheme.

/** Les six accents du kit d'identité. */
fun AccentChoice.color(): Color = when (this) {
    AccentChoice.OCRE -> Color(0xFFE8B02E)
    AccentChoice.SAUGE -> Color(0xFF7DBA6C)
    AccentChoice.TERRACOTTA -> Color(0xFFE67F58)
    AccentChoice.ARDOISE -> Color(0xFF78A6D6)
    AccentChoice.ARGILE -> Color(0xFFE09A52)
    AccentChoice.PRUNE -> Color(0xFFB885CC)
}

/** Part d'accent mêlée au fond pour les éléments sélectionnés et les encadrés. */
private const val ACCENT_CONTAINER_SHARE = 0.26f

private val Ink = Color(0xFF1C1B1F)

@Immutable
data class PadpermiColors(
    val accent: Color,
    val onAccent: Color,
    /** Accent clair : onglet actif, éléments sélectionnés, alertes, trajet recommandé. */
    val accentContainer: Color,
    val surface: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val outline: Color,
    val outlineVariant: Color,
    /** Fond des cartes et de la barre d'onglets. */
    val card: Color,
    val onTime: Color,
    val late: Color,
    val theoretical: Color,
    val inverse: Color,
    val onInverse: Color,
    val isDark: Boolean,
)

fun padpermiColors(accent: Color, dark: Boolean): PadpermiColors {
    val surface = if (dark) Color(0xFF141218) else Color(0xFFFFFFFF)
    val onSurfaceVariant = if (dark) Color(0xFFCAC4D0) else Color(0xFF49454F)
    return PadpermiColors(
        accent = accent,
        onAccent = Ink,
        accentContainer = lerp(surface, accent, ACCENT_CONTAINER_SHARE),
        surface = surface,
        onSurface = if (dark) Color(0xFFE6E0E9) else Ink,
        onSurfaceVariant = onSurfaceVariant,
        outline = if (dark) Color(0xFF938F99) else Color(0xFF79747E),
        outlineVariant = if (dark) Color(0xFF49454F) else Color(0xFFCAC4D0),
        card = if (dark) Color(0xFF211F26) else Color(0xFFF3F3F3),
        onTime = if (dark) Color(0xFF7BD88F) else Color(0xFF146C2E),
        late = if (dark) Color(0xFFF2B8B5) else Color(0xFFB3261E),
        theoretical = onSurfaceVariant,
        inverse = if (dark) Color(0xFFE6E0E9) else Color(0xFF322F35),
        onInverse = if (dark) Color(0xFF141218) else Color(0xFFFFFFFF),
        isDark = dark,
    )
}

val LocalPadpermiColors = staticCompositionLocalOf { padpermiColors(AccentChoice.OCRE.color(), dark = false) }

/** Raccourci : `Pad.colors.accent`. */
object Pad {
    val colors: PadpermiColors
        @Composable get() = LocalPadpermiColors.current
}

@Composable
fun PadpermiTheme(
    accent: AccentChoice = AccentChoice.OCRE,
    theme: ThemeChoice = ThemeChoice.SYSTEM,
    content: @Composable () -> Unit,
) {
    val dark = when (theme) {
        ThemeChoice.LIGHT -> false
        ThemeChoice.DARK -> true
        ThemeChoice.SYSTEM -> isSystemInDarkTheme()
    }
    val c = padpermiColors(accent.color(), dark)
    val scheme = if (dark) darkColorScheme() else lightColorScheme()
    val colorScheme = scheme.copy(
        primary = c.accent,
        onPrimary = c.onAccent,
        primaryContainer = c.accentContainer,
        onPrimaryContainer = c.onSurface,
        secondary = c.onSurface,
        onSecondary = c.surface,
        secondaryContainer = c.accentContainer,
        onSecondaryContainer = c.onSurface,
        tertiary = c.onSurface,
        onTertiary = c.surface,
        background = c.surface,
        onBackground = c.onSurface,
        surface = c.surface,
        onSurface = c.onSurface,
        surfaceVariant = c.card,
        onSurfaceVariant = c.onSurfaceVariant,
        surfaceTint = Color.Transparent,
        surfaceContainerLowest = c.surface,
        surfaceContainerLow = c.card,
        surfaceContainer = c.card,
        surfaceContainerHigh = c.card,
        surfaceContainerHighest = c.card,
        surfaceBright = c.surface,
        surfaceDim = c.card,
        outline = c.outline,
        outlineVariant = c.outlineVariant,
        error = c.late,
        onError = c.surface,
        inverseSurface = c.inverse,
        inverseOnSurface = c.onInverse,
        inversePrimary = c.accent,
        scrim = Color.Black,
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }

    CompositionLocalProvider(LocalPadpermiColors provides c) {
        MaterialTheme(colorScheme = colorScheme, content = content)
    }
}
