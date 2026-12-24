// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.ui.components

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
object AppIcons {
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
        scale: Float = 1f,
        translate: Float = 0f,
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = (24f * viewportHeight / viewportWidth).dp,
        viewportWidth = viewportWidth,
        viewportHeight = viewportHeight,
    ).apply {
        addGroup(scaleX = scale, scaleY = scale, translationX = translate, translationY = translate)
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
    val Ticket = icon(
        "ticket",
        listOf(
            "M4 6h16a1 1 0 0 1 1 1v2.5a2.5 2.5 0 0 0 0 5V17a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1v-2.5a2.5 2.5 0 0 0 0-5V7a1 1 0 0 1 1-1z",
            "M14.5 9v.5M14.5 11.75v.5M14.5 14.5v.5",
        ),
    )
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
    val ChevronDown = icon("chevron-down", listOf("M6 9.5l6 6 6-6"))
    val ChevronUp = icon("chevron-up", listOf("M6 14.5l6-6 6 6"))
    val ChevronRight = icon("chevron-right", listOf("M9.5 6l6 6-6 6"))
    val Walk = icon("walk", listOf(circle(13f, 4.5f, 1.6f), "M13 8.5l-3 3.5 3 3v5.5M10 12l-3 1M13 8.5l3 3 3 .8M10.5 16L8 21"))
    val Train = icon("train", listOf("M8 3.5h8a2.5 2.5 0 0 1 2.5 2.5v8.5a2.5 2.5 0 0 1-2.5 2.5H8a2.5 2.5 0 0 1-2.5-2.5V6A2.5 2.5 0 0 1 8 3.5z", "M5.5 10.5h13M9 14h.2M15 14h.2M8.5 17l-2 3.5M15.5 17l2 3.5"))
    val Tram = icon("tram", listOf("M8.5 6.5h7A2.5 2.5 0 0 1 18 9v6a2.5 2.5 0 0 1-2.5 2.5h-7A2.5 2.5 0 0 1 6 15V9a2.5 2.5 0 0 1 2.5-2.5z", "M9 2.5h6M12 2.5v4M6 12h12M9.5 17.5l-1.5 3M14.5 17.5l1.5 3"))
    val Bus = icon("bus", listOf("M6.5 4.5h11A2.5 2.5 0 0 1 20 7v8a2.5 2.5 0 0 1-2.5 2.5h-11A2.5 2.5 0 0 1 4 15V7a2.5 2.5 0 0 1 2.5-2.5z", "M4 11h16M8 14.2h.2M16 14.2h.2M8 17.5V20M16 17.5V20"))
    val Bike = icon("bike", listOf(circle(6f, 16f, 3.5f), circle(18f, 16f, 3.5f), "M6 16l4-7h5l3 7M10 9l3 7M9 6h2.5M15 9l-.8-3H16"))
    val More = icon(
        "more",
        strokes = emptyList(),
        fills = listOf(circle(12f, 5f, 1.7f), circle(12f, 12f, 1.7f), circle(12f, 19f, 1.7f)),
    )
    val Close = icon("close", listOf("M6 6l12 12M18 6L6 18"))
    val Plus = icon("plus", listOf("M12 5v14M5 12h14"))
    val Target = icon("target", listOf(circle(12f, 12f, 6.5f), "M12 2.5v3M12 18.5v3M2.5 12h3M18.5 12h3"), fills = listOf(circle(12f, 12f, 2.2f)))
    val Share = icon("share", listOf(circle(6f, 12f, 2.3f), circle(17.5f, 5.5f, 2.3f), circle(17.5f, 18.5f, 2.3f), "M8 10.9l7.5-4.3M8 13.1l7.5 4.3"))
    val Calendar = icon("calendar", listOf("M6 5.5h12A2.5 2.5 0 0 1 20.5 8v10a2.5 2.5 0 0 1-2.5 2.5H6A2.5 2.5 0 0 1 3.5 18V8A2.5 2.5 0 0 1 6 5.5z", "M3.5 10.5h17M8 3.5v4M16 3.5v4"))
    /** Ondes : heure donnée en temps réel. */
    val Live = icon("live", listOf("M5 19a.6.6 0 1 0 .01 0", "M5 13a6 6 0 0 1 6 6", "M5 7a12 12 0 0 1 12 12"), strokeWidth = 2.4f)
    val Pencil = icon("pencil", listOf("M4 20l1-4.5L16.5 4a2.1 2.1 0 0 1 3 3L8 18.5 4 20z", "M14.5 6l3 3"))
    val FitRoute = icon(
        "fit-route",
        listOf("M4 9V4h5M20 9V4h-5M4 15v5h5M20 15v5h-5", circle(8.5f, 14.5f, 1.6f), circle(15.5f, 9.5f, 1.6f), "M9.9 13.6l4.2-3.2"),
    )
    val Refresh = icon("refresh", listOf("M19.5 12a7.5 7.5 0 1 1-2.4-5.5M19.5 4.5V8H16"))
    val StarFilled = icon(
        "star-filled",
        listOf("M12 3.5l2.6 5.4 5.9.8-4.3 4.1 1 5.8L12 16.9 6.8 19.6l1-5.8L3.5 9.7l5.9-.8z"),
        fills = listOf("M12 3.5l2.6 5.4 5.9.8-4.3 4.1 1 5.8L12 16.9 6.8 19.6l1-5.8L3.5 9.7l5.9-.8z"),
    )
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

    // ----- L'insigne d'inspecteur, logo de Dirty Hurry, dans le repère de 48 du dessin de référence
    // (branding/arcticons/dirty_hurry.svg).

    const val INSIGNIA_SIZE = 48f

    /** Plaque. */
    const val INSIGNIA_PLATE =
        "M24 4.5C21 7.5 16 8.5 10.5 7c-1 2.5-2.5 4-4 5 1.8 3 2.2 6.5 2 10-.5 9.5 5.5 16.5 15.5 21.5 " +
            "10-5 16-12 15.5-21.5-.2-3.5.2-7 2-10-1.5-1-3-2.5-4-5-5.5 1.5-10.5.5-13.5-2.5z"

    /** Cadran de l'horloge. */
    const val INSIGNIA_CLOCK_X = 24f
    const val INSIGNIA_CLOCK_Y = 20.5f
    const val INSIGNIA_CLOCK_RADIUS = 8.5f

    /** Trait de l'insigne simplifié : plus épais, pour rester lisible en petit. */
    const val INSIGNIA_SIMPLE_STROKE = 2.4f

    private val insigniaSimple = listOf(
        INSIGNIA_PLATE,
        circle(INSIGNIA_CLOCK_X, INSIGNIA_CLOCK_Y, INSIGNIA_CLOCK_RADIUS),
        "M24 20.5v-4.5M24 20.5l3.4 2",
    )

    /** Insigne simplifié (plaque, horloge et aiguilles) : en-tête d'accueil et bandeau d'attente. */
    val InsigniaSimple = icon(
        "insignia-simple",
        insigniaSimple,
        viewportWidth = INSIGNIA_SIZE,
        viewportHeight = INSIGNIA_SIZE,
        strokeWidth = INSIGNIA_SIMPLE_STROKE,
    )

    /** Insigne complet, avec les quatre repères de l'horloge et l'étoile : « À propos » et listes vides. */
    val Insignia = icon(
        "insignia",
        insigniaSimple + listOf(
            "M24 13.6v1.4M24 26v1.4M17.1 20.5h1.4M29.5 20.5h1.4",
            "M24 31.1L24.94 33.71L27.71 33.79L25.52 35.49L26.29 38.16L24 36.6L21.71 38.16L22.48 35.49L20.29 33.79L23.06 33.71z",
        ),
        viewportWidth = INSIGNIA_SIZE,
        viewportHeight = INSIGNIA_SIZE,
        strokeWidth = 1.8f,
    )
}
