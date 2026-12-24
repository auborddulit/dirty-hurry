// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.ui.components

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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.auborddulit.kit.Kit

// Animations de chargement. Elles restent discrètes : une aiguille qui tourne, un battement lent
// des formes d'attente, un fondu court à l'arrivée des données. Quand le téléphone est réglé
// sur « Supprimer les animations », Compose les fige de lui-même.

/** Un tour de la grande aiguille. */
private const val TURN_MILLIS = 2_000
private const val PULSE_MILLIS = 900
private const val FADE_IN_MILLIS = 220
private const val FADE_OUT_MILLIS = 120

/** Aiguilles de l'insigne animé, dans le repère de 48 de l'insigne. */
private const val STILL_HAND_LENGTH = 4.25f
private const val TURNING_HAND_LENGTH = 5.2f

/** Départ de la grande aiguille (4 heures) : immobile, l'insigne ressemble à celui de l'en-tête d'accueil. */
private const val TURNING_HAND_START = 120f

/**
 * L'insigne simplifié dont la grande aiguille tourne ; la plaque et l'autre aiguille ne bougent pas.
 * Purement décoratif, il n'est pas annoncé par le lecteur d'écran.
 */
@Composable
fun TickingInsignia(size: Dp, modifier: Modifier = Modifier, tint: Color = Kit.couleurs.texte) {
    val transition = rememberInfiniteTransition(label = "insigne")
    val angle = transition.animateFloat(
        initialValue = TURNING_HAND_START,
        targetValue = TURNING_HAND_START + 360f,
        animationSpec = infiniteRepeatable(tween(TURN_MILLIS, easing = LinearEasing), RepeatMode.Restart),
        label = "aiguille",
    )
    val plate = remember { PathParser().parsePathString(AppIcons.INSIGNIA_PLATE).toPath() }
    Canvas(modifier.size(size).clearAndSetSemantics { }) {
        val center = Offset(AppIcons.INSIGNIA_CLOCK_X, AppIcons.INSIGNIA_CLOCK_Y)
        val width = AppIcons.INSIGNIA_SIMPLE_STROKE
        val stroke = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round)
        scale(this.size.minDimension / AppIcons.INSIGNIA_SIZE, pivot = Offset.Zero) {
            drawPath(plate, tint, style = stroke)
            drawCircle(tint, radius = AppIcons.INSIGNIA_CLOCK_RADIUS, center = center, style = stroke)
            drawLine(tint, center, center - Offset(0f, STILL_HAND_LENGTH), strokeWidth = width, cap = StrokeCap.Round)
            rotate(angle.value, pivot = center) {
                drawLine(tint, center, center - Offset(0f, TURNING_HAND_LENGTH), strokeWidth = width, cap = StrokeCap.Round)
            }
        }
    }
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
    Box(modifier.size(width, height).clip(RoundedCornerShape(6.dp)).background(Kit.couleurs.separateur))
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
                    .background(Kit.couleurs.carte)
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
            HorizontalDivider(color = Kit.couleurs.separateur)
        }
    }
}
