// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.ui.cartetrajet

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import io.github.auborddulit.kit.Kit
import io.github.auborddulit.dirtyhurry.R
import io.github.auborddulit.dirtyhurry.map.LineStyle
import io.github.auborddulit.dirtyhurry.map.MapLine
import io.github.auborddulit.dirtyhurry.map.MapMarker
import io.github.auborddulit.dirtyhurry.map.MarkerKind
import io.github.auborddulit.dirtyhurry.map.DirtyHurryMap
import io.github.auborddulit.dirtyhurry.model.Delays
import io.github.auborddulit.dirtyhurry.model.Formats
import io.github.auborddulit.dirtyhurry.model.GeoPoint
import io.github.auborddulit.dirtyhurry.model.Itinerary
import io.github.auborddulit.dirtyhurry.model.Leg
import io.github.auborddulit.dirtyhurry.model.StatusKind
import io.github.auborddulit.dirtyhurry.model.TripPosition
import io.github.auborddulit.dirtyhurry.model.TripProgress
import io.github.auborddulit.dirtyhurry.model.VehicleKind
import io.github.auborddulit.dirtyhurry.ui.components.LineBadge
import io.github.auborddulit.dirtyhurry.ui.components.AppIcons
import io.github.auborddulit.dirtyhurry.ui.components.ScreenHeader
import io.github.auborddulit.dirtyhurry.ui.components.commaList
import io.github.auborddulit.dirtyhurry.ui.components.distanceText
import io.github.auborddulit.dirtyhurry.ui.components.durationText
import io.github.auborddulit.dirtyhurry.ui.components.itineraryStatusText
import io.github.auborddulit.dirtyhurry.ui.components.kindName
import io.github.auborddulit.dirtyhurry.ui.components.lineName
import io.github.auborddulit.dirtyhurry.ui.components.statusColor
import io.github.auborddulit.dirtyhurry.ui.components.timeColumnWidth
import io.github.auborddulit.dirtyhurry.ui.components.transfersText
import io.github.auborddulit.dirtyhurry.ui.detail.detailLegs
import io.github.auborddulit.dirtyhurry.ui.detail.hereText
import io.github.auborddulit.dirtyhurry.ui.itineraire.TripSearchViewModel

/** Tracé par mode : pointillé à pied ou à vélo, trait moyen en ville, trait fort pour le car et le train. */
fun lineStyleOf(kind: VehicleKind): LineStyle = when (kind) {
    VehicleKind.WALK, VehicleKind.BIKE -> LineStyle.DOTTED
    VehicleKind.COACH, VehicleKind.TRAIN -> LineStyle.MAIN
    else -> LineStyle.URBAN
}

/** Tracé d'une étape, ou à défaut la ligne droite entre ses deux bouts. */
fun legPoints(leg: Leg): List<GeoPoint> = leg.path.ifEmpty { listOf(leg.from, leg.to) }

@Composable
fun CarteTrajetScreen(viewModel: TripSearchViewModel, onBack: () -> Unit) {
    val selected by viewModel.selected.collectAsStateWithLifecycle()
    val request by viewModel.request.collectAsStateWithLifecycle()
    val itinerary = selected
    if (itinerary == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val legs = remember(itinerary) { detailLegs(itinerary) }
    val position by viewModel.position.collectAsStateWithLifecycle()
    val here = remember(position, legs) { position?.let { TripProgress.locate(legs, it) } }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    // La position n'est lue que tant que la carte est affichée, et seulement autour des heures du trajet.
    LaunchedEffect(lifecycle, itinerary.id) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { viewModel.trackPosition() }
    }
    val lines = remember(itinerary) { itinerary.legs.map { leg -> MapLine(legPoints(leg), lineStyleOf(leg.kind)) } }
    val markers = remember(itinerary) {
        val first = legs.first()
        val last = legs.last()
        buildList {
            add(MapMarker("start", first.from, MarkerKind.ENDPOINT, first.fromName))
            legs.drop(1).forEachIndexed { index, leg -> add(MapMarker("t$index", leg.from, MarkerKind.TRANSFER, leg.fromName)) }
            add(MapMarker("end", last.to, MarkerKind.ENDPOINT, last.toName))
            // Le numéro de chaque ligne est écrit au milieu de son tronçon : plus besoin de légende.
            legs.forEachIndexed { index, leg ->
                val label = leg.line?.label?.takeIf { it.isNotBlank() } ?: return@forEachIndexed
                val points = legPoints(leg)
                add(MapMarker("l$index", points[points.size / 2], MarkerKind.LINE, label))
            }
        }
    }
    val fit = remember(itinerary) { lines.flatMap { it.points } }
    val legNames = commaList(legs.map { if (it.line != null) lineName(it.line) else kindName(it.kind) })
    /** Étape montrée par la carte ; nul : le trajet entier. */
    var shownLeg by rememberSaveable(itinerary.id) { mutableStateOf<Int?>(null) }
    var panelOpen by rememberSaveable { mutableStateOf(true) }
    /** Vrai dès que l'utilisateur a déplacé la carte du doigt : la vue d'ensemble n'est plus garantie. */
    var movedByUser by rememberSaveable(itinerary.id) { mutableStateOf(false) }
    var refit by remember { mutableStateOf(0) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val listMaxHeight = maxHeight * 0.38f
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(
                title = stringResource(
                    R.string.route_from_to, request?.from?.name ?: legs.first().fromName, request?.to?.name ?: legs.last().toName,
                ),
                subtitle = stringResource(R.string.time_range, Formats.hourMinute(itinerary.start), Formats.hourMinute(itinerary.end)),
                onBack = onBack,
            )
            Box(Modifier.fillMaxWidth().weight(1f)) {
            DirtyHurryMap(
                lines = lines,
                // Le point « Tu es ici » n'est posé que si l'utilisateur est bien sur le trajet.
                markers = if (here != null) markers + listOfNotNull(position?.let { MapMarker("here", it, MarkerKind.USER) }) else markers,
                fitTo = fit,
                focus = shownLeg?.let { legs.getOrNull(it) }?.let(::legPoints),
                description = stringResource(R.string.map_trip_description, legNames),
                modifier = Modifier.fillMaxSize(),
                refit = refit,
                onMovedByUser = { movedByUser = true },
            )
            FitRouteButton(
                // Inutile tant que la carte montre déjà tout le trajet.
                visible = shownLeg != null || movedByUser,
                onClick = {
                    shownLeg = null
                    movedByUser = false
                    refit++
                },
                modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp),
            )
            }
            TripStepsPanel(
                itinerary = itinerary,
                legs = legs,
                shownLeg = shownLeg,
                here = here,
                open = panelOpen,
                listMaxHeight = listMaxHeight,
                onToggle = { panelOpen = !panelOpen },
                onSetOpen = { panelOpen = it },
                // Toucher l'étape déjà montrée revient au trajet entier.
                onShowLeg = { index -> shownLeg = if (shownLeg == index) null else index },
            )
        }
    }
}

/** Bouton rond posé sur la carte : revient à la vue de tout le trajet. */
@Composable
fun FitRouteButton(visible: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Kit.couleurs
    AnimatedVisibility(visible, modifier, enter = fadeIn(), exit = fadeOut()) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = c.fond,
            contentColor = c.texte,
            border = BorderStroke(1.dp, c.texteAttenue),
            shadowElevation = 3.dp,
            modifier = Modifier.size(52.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(AppIcons.FitRoute, contentDescription = stringResource(R.string.map_fit_route))
            }
        }
    }
}

/**
 * Panneau du bas de la carte : résumé, puis les étapes une à une. Toucher une étape y déplace la carte.
 * La poignée le réduit ou le rouvre, d'un toucher ou en la faisant glisser.
 */
@Composable
fun TripStepsPanel(
    itinerary: Itinerary,
    legs: List<Leg>,
    shownLeg: Int?,
    open: Boolean,
    listMaxHeight: Dp,
    onToggle: () -> Unit,
    onSetOpen: (Boolean) -> Unit,
    onShowLeg: (Int?) -> Unit,
    /** Où se trouve l'utilisateur, s'il est sur le trajet. */
    here: TripPosition? = null,
) {
    val c = Kit.couleurs
    val status = Delays.itineraryStatus(itinerary.legs)
    Column(Modifier.fillMaxWidth().background(c.fond).animateContentSize()) {
        HorizontalDivider(color = c.separateur)
        val handleLabel = stringResource(if (open) R.string.map_steps_hide else R.string.map_steps_show)
        Box(
            Modifier
                .fillMaxWidth()
                // Hauteur minimale, pas fixe : à grande police, le résumé grandit au lieu d'être rogné.
                .heightIn(min = 48.dp)
                .clickable(onClick = onToggle, role = Role.Button)
                .pointerInput(Unit) {
                    var total = 0f
                    detectVerticalDragGestures(
                        onDragStart = { total = 0f },
                        onDragEnd = { if (total > 24.dp.toPx()) onSetOpen(false) else if (total < -24.dp.toPx()) onSetOpen(true) },
                    ) { _, amount -> total += amount }
                }
                .semantics { contentDescription = handleLabel },
            contentAlignment = Alignment.TopCenter,
        ) {
            Box(Modifier.padding(top = 8.dp).width(40.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(c.texteAttenue))
            FlowRow(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    stringResource(
                        R.string.followed_by_dot,
                        stringResource(R.string.joined_with_dot, durationText(itinerary.durationSeconds), transfersText(itinerary.transfers)),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.texteSecondaire,
                )
                Text(
                    itineraryStatusText(status),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (status.kind == StatusKind.THEORETICAL) c.texteSecondaire else statusColor(status.kind),
                )
            }
        }
        if (open) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = listMaxHeight)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 8.dp, end = 8.dp, bottom = 12.dp),
            ) {
                legs.forEachIndexed { index, leg ->
                    StepRow(
                        time = Formats.hourMinute(leg.start),
                        name = leg.fromName,
                        leg = leg,
                        previous = legs.getOrNull(index - 1),
                        selected = shownLeg == index,
                        here = here?.takeIf { it.legIndex == index },
                        onClick = { onShowLeg(index) },
                    )
                }
                val last = legs.last()
                StepRow(
                    time = Formats.hourMinute(last.end),
                    name = last.toName,
                    leg = null,
                    previous = last,
                    selected = false,
                    onClick = { onShowLeg(null) },
                )
            }
        }
    }
}

/** Une ligne du panneau : heure, point sur la frise, lieu, puis la ligne empruntée. [leg] nul : l'arrivée. [previous] : l'étape d'avant. */
@Composable
private fun StepRow(
    time: String,
    name: String,
    leg: Leg?,
    previous: Leg?,
    selected: Boolean,
    onClick: () -> Unit,
    here: TripPosition? = null,
) {
    val c = Kit.couleurs
    val shown = stringResource(R.string.map_step_shown)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) c.accentDoux else c.fond)
            .selectable(selected = selected, role = Role.Button, onClick = onClick)
            .semantics { if (selected) stateDescription = shown }
            .heightIn(min = if (leg == null) 48.dp else 60.dp)
            .height(IntrinsicSize.Min)
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val timeStyle = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
        Text(
            time,
            style = timeStyle,
            modifier = Modifier.width(timeColumnWidth(timeStyle)).padding(top = 8.dp),
        )
        Canvas(Modifier.width(14.dp).fillMaxHeight()) {
            val x = size.width / 2
            val dot = 20.dp.toPx()
            fun rail(of: Leg, from: Float, to: Float) {
                if (lineStyleOf(of.kind) == LineStyle.DOTTED) {
                    drawLine(
                        c.texteAttenue, Offset(x, from), Offset(x, to), strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.1f, 8.dp.toPx())),
                    )
                } else {
                    drawLine(c.texte, Offset(x, from), Offset(x, to), strokeWidth = 5.dp.toPx())
                }
            }
            // Au-dessus du point, la fin de l'étape précédente ; en dessous, le début de celle-ci.
            if (previous != null) rail(previous, 0f, dot)
            if (leg != null) rail(leg, dot, size.height)
            drawCircle(c.fond, radius = 5.5.dp.toPx(), center = Offset(x, dot))
            drawCircle(c.texte, radius = 5.5.dp.toPx(), center = Offset(x, dot), style = Stroke(2.5.dp.toPx()))
            if (here != null) {
                val top = minOf(dot + 16.dp.toPx(), size.height - 8.dp.toPx())
                val y = (dot + (size.height - dot) * here.fraction).coerceIn(top, maxOf(top, size.height - 8.dp.toPx()))
                drawCircle(c.accent, radius = 6.5.dp.toPx(), center = Offset(x, y))
                drawCircle(c.texte, radius = 6.5.dp.toPx(), center = Offset(x, y), style = Stroke(2.dp.toPx()))
            }
        }
        Column(Modifier.weight(1f).padding(top = 8.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            )
            if (leg != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LineBadge(leg.line, leg.kind)
                    val duration = durationText(leg.durationSeconds)
                    val distance = leg.distanceMeters
                    Text(
                        when {
                            leg.isTransit -> stringResource(R.string.detail_towards, leg.toName, duration)
                            distance != null && distance > 0 -> stringResource(R.string.joined_with_dot, distanceText(distance), duration)
                            else -> duration
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.texteSecondaire,
                    )
                }
                if (here != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(AppIcons.Target, contentDescription = null, tint = c.texte, modifier = Modifier.size(18.dp))
                        Text(hereText(here, leg), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
