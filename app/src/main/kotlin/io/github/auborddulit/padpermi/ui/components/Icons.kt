// Padpermi — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.padpermi.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Icônes au trait, reprises du prototype et du kit d'identité.
 * Elles sont dessinées en noir puis teintées par le thème au moment de l'affichage.
 */
object PadIcons {
    private val mask = SolidColor(Color.Black)

    private fun circle(cx: Float, cy: Float, r: Float): String =
        "M${cx - r},${cy}a$r,$r 0 1,0 ${2 * r},0a$r,$r 0 1,0 ${-2 * r},0z"

    private fun icon(
        name: String,
        strokes: List<String>,
        fills: List<String> = emptyList(),
        viewportWidth: Float = 24f,
        viewportHeight: Float = 24f,
        strokeWidth: Float = 2f,
        offsetY: Float = 0f,
        scale: Float = 1f,
        translate: Float = 0f,
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = (24f * viewportHeight / viewportWidth).dp,
        viewportWidth = viewportWidth,
        viewportHeight = viewportHeight,
    ).apply {
        addGroup(scaleX = scale, scaleY = scale, translationX = translate, translationY = translate - offsetY)
        strokes.forEach { d ->
            addPath(
                pathData = addPathNodes(d),
                stroke = mask,
                strokeLineWidth = strokeWidth,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
        fills.forEach { d -> addPath(pathData = addPathNodes(d), fill = mask) }
        clearGroup()
    }.build()

    val Star = icon("star", listOf("M12 3.5l2.6 5.4 5.9.8-4.3 4.1 1 5.8L12 16.9 6.8 19.6l1-5.8L3.5 9.7l5.9-.8z"))
    val Route = icon(
        "route",
        listOf(circle(6f, 18f, 2.5f), circle(18f, 6f, 2.5f), "M8.5 18H14a3.5 3.5 0 0 0 0-7h-4a3.5 3.5 0 0 1 0-7h5.5"),
    )
    val Clock = icon("clock", listOf(circle(12f, 12f, 8.5f), "M12 7.5V12l3 2"))
    val Back = icon("back", listOf("M19 12H5M11 6l-6 6 6 6"))
    val Swap = icon("swap", listOf("M8 4v15M8 19l-3.5-3.5M8 19l3.5-3.5M16 20V5M16 5l-3.5 3.5M16 5l3.5 3.5"))
    val Search = icon("search", listOf(circle(11f, 11f, 6.5f), "M16 16l4.5 4.5"))
    val History = icon("history", listOf("M4 12a8 8 0 1 0 2.6-5.9M4 4.5V8h3.5M12 8v4.5l3 1.5"))
    val Map = icon("map", listOf("M9 4.5L3.5 6.5v13L9 17.5l6 2 5.5-2v-13L15 6.5z", "M9 4.5v13M15 6.5v13"))
    val Warning = icon("warning", listOf("M12 4l9 15.5H3z", "M12 10v4.5M12 17v.3"))
    val Check = icon("check", listOf("M5 12.5l4.5 4.5L19 7.5"))
    val Pin = icon("pin", listOf("M12 21c-4-5-7-8.2-7-11.5a7 7 0 0 1 14 0c0 3.3-3 6.5-7 11.5z", circle(12f, 9.5f, 2.2f)))
    val ArrowUp = icon("arrow-up", listOf("M12 19V5M6 11l6-6 6 6"), strokeWidth = 2.5f)
    val ArrowDown = icon("arrow-down", listOf("M12 5v14M6 13l6 6 6-6"), strokeWidth = 2.5f)
    val Close = icon("close", listOf("M6 6l12 12M18 6L6 18"))
    val Settings = icon(
        "settings",
        listOf(
            circle(12f, 12f, 3f),
            "M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1 0 2.83 2 2 0 0 1-2.83 0l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-2 2 2 2 0 0 1-2-2v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83 0 2 2 0 0 1 0-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1-2-2 2 2 0 0 1 2-2h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 0-2.83 2 2 0 0 1 2.83 0l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 2-2 2 2 0 0 1 2 2v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 0 2 2 0 0 1 0 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 2 2 2 2 0 0 1-2 2h-.09a1.65 1.65 0 0 0-1.51 1z",
        ),
        strokeWidth = 2.2f,
        scale = 0.9f,
        translate = 1.2f,
    )

    private val mascotStrokes = listOf(
        "M128 184C110 160 64 144 64 104a64 64 0 0 1 128 0c0 40-46 56-64 80z",
        "M104 162l-8 54h22",
        "M152 162l8 54h22",
    )

    /** Mascotte : l'épingle de carte qui marche. Trait de 17, comme dans le prototype. */
    val Mascot = icon(
        "mascot",
        mascotStrokes,
        fills = listOf(circle(110f, 102f, 9.5f), circle(146f, 102f, 9.5f)),
        viewportWidth = 256f,
        viewportHeight = 256f,
        strokeWidth = 17f,
    )

    /** Le nom « padpermi », lettrage dessiné du logo. */
    val Wordmark = icon(
        "wordmark",
        listOf(
            "M10 100V236M10 140a40 40 0 1 1 80 0a40 40 0 1 1 -80 0M114 140a40 40 0 1 1 80 0a40 40 0 1 1 -80 0M194 100V180M228 140a40 40 0 1 1 80 0a40 40 0 1 1 -80 0M308 44V180M348 100V236M348 140a40 40 0 1 1 80 0a40 40 0 1 1 -80 0M452 140H532A40 40 0 1 0 521.7 166.8M566 100V180M566 140A40 40 0 0 1 614.3 100.9M648.3 100V180M648.3 132a32 32 0 0 1 64 0V180M712.3 132a32 32 0 0 1 64 0V180M816.3 100V180",
        ),
        fills = listOf(circle(816.3f, 68f, 10.2f)),
        viewportWidth = 826f,
        viewportHeight = 208f,
        strokeWidth = 15f,
        offsetY = 36f,
    )
}
