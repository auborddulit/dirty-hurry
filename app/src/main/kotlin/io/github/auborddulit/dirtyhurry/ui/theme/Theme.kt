// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import io.github.auborddulit.kit.Accent
import io.github.auborddulit.kit.Kit
import io.github.auborddulit.kit.KitTheme
import io.github.auborddulit.kit.ModeTheme

// Aucune couleur ici : elles viennent toutes du kit graphisme (kit-graphisme-app), et les écrans
// les lisent par Kit.couleurs.

/**
 * Le thème de l'app : celui du kit graphisme (couleurs, accent, barres du téléphone).
 * Dirty Hurry garde pour l'instant les tailles de texte Material 3 d'origine, et non celles du kit.
 */
@Composable
fun DirtyHurryTheme(
    accent: Accent = Accent.GENET,
    theme: ModeTheme = ModeTheme.SYSTEME,
    content: @Composable () -> Unit,
) {
    KitTheme(mode = theme, accent = accent) {
        val c = Kit.couleurs
        MaterialTheme(
            // Le bandeau en bas de l'écran et les infobulles : couleur du texte en fond, fond de l'écran en texte.
            colorScheme = MaterialTheme.colorScheme.copy(inverseSurface = c.texte, inverseOnSurface = c.fond),
            typography = Typography(),
            content = content,
        )
    }
}
