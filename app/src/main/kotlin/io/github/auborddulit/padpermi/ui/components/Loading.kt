// Padpermi — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.padpermi.ui.components

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.auborddulit.padpermi.ui.theme.Pad
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

// Animations de chargement. Elles restent discrètes : un pas de mascotte, un battement lent
// des formes d'attente, un fondu court à l'arrivée des données. Quand le téléphone est réglé
// sur « Supprimer les animations », Compose les fige de lui-même.

private const val WALK_MILLIS = 760
private const val PULSE_MILLIS = 900
private const val FADE_IN_MILLIS = 220
private const val FADE_OUT_MILLIS = 120

/** Corps de la mascotte, dans le même repère de 256 que l'icône du kit d'identité. */
private const val MASCOT_BODY = "M128 184C110 160 64 144 64 104a64 64 0 0 1 128 0c0 40-46 56-64 80z"

/**
 * La mascotte qui marche sur place : le corps se soulève à peine, les pieds avancent l'un après l'autre.
 * Purement décorative, elle n'est pas annoncée par le lecteur d'écran.
 */
@Composable
fun WalkingMascot(size: Dp, modifier: Modifier = Modifier, tint: Color = Pad.colors.onSurface) {
    val transition = rememberInfiniteTransition(label = "mascotte")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(WALK_MILLIS, easing = LinearEasing), RepeatMode.Restart),
        label = "pas",
    )
    val body = remember { PathParser().parsePathString(MASCOT_BODY).toPath() }
    Canvas(modifier.size(size).clearAndSetSemantics { }) {
        val angle = phase * 2f * PI.toFloat()
        val bob = 3f * abs(sin(angle))
        val stroke = Stroke(width = 17f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        scale(this.size.minDimension / 256f, pivot = Offset.Zero) {
            translate(top = -bob) {
                drawPath(body, tint, style = stroke)
                drawCircle(tint, radius = 9.5f, center = Offset(110f, 102f))
                drawCircle(tint, radius = 9.5f, center = Offset(146f, 102f))
            }
            // Un pied se lève quand il avance, l'autre reste au sol.
            drawLeg(hip = Offset(104f, 162f - bob), restX = 96f, swing = sin(angle), lift = max(0f, cos(angle)), color = tint, stroke = stroke)
            drawLeg(hip = Offset(152f, 162f - bob), restX = 160f, swing = -sin(angle), lift = max(0f, -cos(angle)), color = tint, stroke = stroke)
        }
    }
}

private fun DrawScope.drawLeg(hip: Offset, restX: Float, swing: Float, lift: Float, color: Color, stroke: Stroke) {
    val footX = restX + 9f * swing
    val footY = 216f - 6f * lift
    val leg = Path().apply {
        moveTo(hip.x, hip.y)
        lineTo(footX, footY)
        lineTo(footX + 22f, footY)
    }
    drawPath(leg, color, style = stroke)
}

/** Fondu court entre l'attente et le contenu : le contenu arrive pendant que l'attente s'efface. */
fun loadingFade(): ContentTransform =
    fadeIn(tween(FADE_IN_MILLIS, delayMillis = FADE_OUT_MILLIS / 2)) togetherWith fadeOut(tween(FADE_OUT_MILLIS))

/** Bandeau de chargement suivi de formes d'attente qui annoncent la liste à venir. */
@Composable
fun LoadingList(message: String, modifier: Modifier = Modifier, placeholders: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LoadingBanner(message)
        placeholders()
    }
}

@Composable
private fun rememberPulse(): State<Float> = rememberInfiniteTransition(label = "attente").animateFloat(
    initialValue = 0.45f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(tween(PULSE_MILLIS, easing = FastOutSlowInEasing), RepeatMode.Reverse),
    label = "battement",
)

@Composable
private fun PlaceholderBlock(width: Dp, height: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(width, height).clip(RoundedCornerShape(6.dp)).background(Pad.colors.outlineVariant))
}

/** Silhouettes de cartes de trajet, affichées pendant une recherche d'itinéraire. */
@Composable
fun TripCardPlaceholders(modifier: Modifier = Modifier, count: Int = 3) {
    val pulse = rememberPulse()
    Column(
        modifier.fillMaxWidth().graphicsLayer { alpha = pulse.value }.clearAndSetSemantics { },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        repeat(count) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Pad.colors.card)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PlaceholderBlock(132.dp, 28.dp)
                    Spacer(Modifier.weight(1f))
                    PlaceholderBlock(48.dp, 20.dp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PlaceholderBlock(64.dp, 24.dp)
                    PlaceholderBlock(56.dp, 24.dp)
                    PlaceholderBlock(40.dp, 24.dp)
                }
                PlaceholderBlock(148.dp, 20.dp)
            }
        }
    }
}

/** Silhouettes de lignes de départ, affichées pendant le chargement d'un arrêt. */
@Composable
fun DepartureRowPlaceholders(modifier: Modifier = Modifier, count: Int = 5) {
    val pulse = rememberPulse()
    Column(modifier.fillMaxWidth().graphicsLayer { alpha = pulse.value }.clearAndSetSemantics { }) {
        repeat(count) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PlaceholderBlock(48.dp, 24.dp)
                PlaceholderBlock(40.dp, 24.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PlaceholderBlock(140.dp, 18.dp)
                    PlaceholderBlock(72.dp, 14.dp)
                }
                PlaceholderBlock(56.dp, 16.dp)
            }
            HorizontalDivider(color = Pad.colors.outlineVariant)
        }
    }
}
