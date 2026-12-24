// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.auborddulit.kit.Accent
import io.github.auborddulit.kit.Kit
import io.github.auborddulit.kit.KitCouleurs
import io.github.auborddulit.kit.ModeTheme
import io.github.auborddulit.dirtyhurry.ui.theme.DirtyHurryTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Contraste d'au moins 4,5:1 pour les textes et les traits que Dirty Hurry pose sur les couleurs du kit,
 * pour les six accents, en clair et en sombre. « Système » prend la couleur du téléphone :
 * elle ne peut pas être vérifiée ici.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], application = AppDEssai::class)
class ContrasteTest {
    @get:Rule
    val compose = createComposeRule()

    private fun contraste(a: Color, b: Color): Double {
        val (clair, fonce) = listOf(a.luminance().toDouble(), b.luminance().toDouble()).sortedDescending()
        return (clair + 0.05) / (fonce + 0.05)
    }

    @Test
    fun `textes et traits lisibles avec chaque accent, en clair et en sombre`() {
        val couleurs = mutableMapOf<Pair<Accent, ModeTheme>, KitCouleurs>()
        val accents = Accent.entries - Accent.SYSTEME
        compose.setContent {
            accents.forEach { accent ->
                listOf(ModeTheme.CLAIR, ModeTheme.SOMBRE).forEach { theme ->
                    DirtyHurryTheme(accent = accent, theme = theme) { couleurs[accent to theme] = Kit.couleurs }
                }
            }
        }
        compose.waitForIdle()
        assertTrue(couleurs.size == accents.size * 2)

        val echecs = mutableListOf<String>()
        couleurs.forEach { (cle, c) ->
            val paires = mapOf(
                // Accent en texte ou en trait (lien souligné, carte), et texte posé sur l'accent (boutons).
                "accent sur fond" to (c.accent to c.fond),
                "accent sur carte" to (c.accent to c.carte),
                "texte sur accent" to (c.surAccent to c.accent),
                // Trajet conseillé, onglet actif, encadré d'alerte : fond doux avec le texte de l'écran.
                "texte sur fond doux" to (c.texte to c.accentDoux),
                "texte secondaire sur fond doux" to (c.texteSecondaire to c.accentDoux),
                "retard sur fond doux" to (c.erreur to c.accentDoux),
                // Retard et suppression, sur l'écran et sur une carte.
                "retard sur fond" to (c.erreur to c.fond),
                "retard sur carte" to (c.erreur to c.carte),
                "texte secondaire sur carte" to (c.texteSecondaire to c.carte),
                // Bandeau « Recherche en cours… » : insigne et texte de la couleur du texte, sur l'accent doux.
                "bandeau" to (c.texte to c.accentDoux),
            )
            paires.forEach { (nom, paire) ->
                val valeur = contraste(paire.first, paire.second)
                if (valeur < 4.5) echecs += "${cle.first} ${cle.second} $nom : %.2f".format(valeur)
            }
        }
        assertTrue(echecs.joinToString("\n"), echecs.isEmpty())
    }
}
