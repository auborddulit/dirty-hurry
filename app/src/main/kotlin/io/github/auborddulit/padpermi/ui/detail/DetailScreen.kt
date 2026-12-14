// Padpermi — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.padpermi.ui.detail

import androidx.compose.foundation.background
import io.github.auborddulit.padpermi.model.StopPass
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Icon
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import io.github.auborddulit.padpermi.ui.components.distanceText
import io.github.auborddulit.padpermi.ui.components.kindIcon
import io.github.auborddulit.padpermi.ui.components.kindName
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.auborddulit.padpermi.R
import io.github.auborddulit.padpermi.model.Delays
import io.github.auborddulit.padpermi.model.Formats
import io.github.auborddulit.padpermi.model.Itinerary
import io.github.auborddulit.padpermi.model.Leg
import io.github.auborddulit.padpermi.model.StatusKind
import io.github.auborddulit.padpermi.model.VehicleKind
import io.github.auborddulit.padpermi.ui.components.AlertBox
import io.github.auborddulit.padpermi.ui.components.LineBadge
import io.github.auborddulit.padpermi.ui.components.PadIcons
import io.github.auborddulit.padpermi.ui.components.ScreenHeader
import io.github.auborddulit.padpermi.ui.components.SecondaryButton
import io.github.auborddulit.padpermi.ui.components.StatusLabel
import io.github.auborddulit.padpermi.ui.components.TonalButton
import io.github.auborddulit.padpermi.ui.components.durationText
import io.github.auborddulit.padpermi.ui.components.lineName
import io.github.auborddulit.padpermi.ui.components.statusColor
import io.github.auborddulit.padpermi.ui.components.transfersText
import io.github.auborddulit.padpermi.ui.itineraire.TripSearchViewModel
import io.github.auborddulit.padpermi.ui.theme.Pad

/** Étapes montrées dans le détail : on saute les marches de moins d'une minute. */
fun detailLegs(itinerary: Itinerary): List<Leg> =
    itinerary.legs.filter { it.isTransit || it.durationSeconds >= 60 }.ifEmpty { itinerary.legs }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetailScreen(
    viewModel: TripSearchViewModel,
    onBack: () -> Unit,
    onMap: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val selected by viewModel.selected.collectAsStateWithLifecycle()
    val request by viewModel.request.collectAsStateWithLifecycle()
    val favorites by viewModel.favoriteTrips.collectAsStateWithLifecycle()
    val itinerary = selected
    if (itinerary == null) {
        // L'app a été relancée par Android : le trajet n'est plus en mémoire, on revient à la liste.
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val isFavorite = request?.let { r -> favorites.any { it.key == r.from.key + ">" + r.to.key } } ?: false
    val added = stringResource(R.string.favorite_trip_added)
    val removed = stringResource(R.string.favorite_trip_removed)
    val status = Delays.itineraryStatus(itinerary.legs)
    val legs = detailLegs(itinerary)
    val communes by viewModel.communes.collectAsStateWithLifecycle()
    val walkSeconds = itinerary.legs.filter { it.kind == VehicleKind.WALK }.sumOf { it.durationSeconds }
    val summary = stringResource(
        R.string.joined_with_dot, durationText(itinerary.durationSeconds), transfersText(itinerary.transfers),
    )

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = stringResource(R.string.time_range, Formats.hourMinute(itinerary.start), Formats.hourMinute(itinerary.end)),
            subtitle = if (walkSeconds >= 60) {
                stringResource(R.string.joined_with_dot, summary, stringResource(R.string.detail_walk_total, durationText(walkSeconds)))
            } else {
                summary
            },
            onBack = onBack,
        )
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            when (status.kind) {
                StatusKind.LATE -> {
                    val lateIndex = itinerary.legs.indexOfFirst { it.line == status.line && it.status?.kind == StatusKind.LATE }
                    val hasNext = itinerary.legs.drop(lateIndex + 1).any { it.isTransit }
                    val base = stringResource(R.string.detail_alert_late, lineName(status.line), status.delayMinutes)
                    AlertBox(if (hasNext) base + " " + stringResource(R.string.detail_alert_connection_ok) else base)
                }
                StatusKind.CANCELLED -> AlertBox(stringResource(R.string.detail_alert_cancelled, lineName(status.line)))
                else -> Unit
            }
            itinerary.legs.flatMap { it.alerts }.distinct().take(3).forEach { AlertBox(it) }

            Column(Modifier.padding(horizontal = 4.dp)) {
                legs.forEachIndexed { index, leg ->
                    val previous = legs.getOrNull(index - 1)
                    TimelineStep(
                        leg = leg,
                        previous = previous,
                        first = index == 0,
                        commune = communes[Formats.pointKey(leg.from)],
                    )
                }
                val last = legs.last()
                val late = last.end - last.scheduledEnd >= 60
                TimelineRow(
                    time = Formats.hourMinute(last.end),
                    timeColor = if (late) Pad.colors.late else Pad.colors.onSurface,
                    endpoint = true,
                    railKind = null,
                ) {
                    StopName(last.toName, communes[Formats.pointKey(last.to)])
                    Text(
                        if (late) stringResource(R.string.detail_arrival_planned, Formats.hourMinute(last.scheduledEnd))
                        else stringResource(R.string.detail_arrival),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Pad.colors.onSurfaceVariant,
                    )
                }
            }

            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SecondaryButton(stringResource(R.string.detail_see_map), onClick = onMap, icon = PadIcons.Map)
                TonalButton(
                    stringResource(if (isFavorite) R.string.favorite_in else R.string.favorite_add),
                    onClick = {
                        when (viewModel.toggleFavorite(itinerary)) {
                            true -> onMessage(added)
                            false -> onMessage(removed)
                            null -> Unit
                        }
                    },
                    icon = PadIcons.Star,
                )
            }
        }
    }
}

@Composable
private fun TimelineStep(leg: Leg, previous: Leg?, first: Boolean, commune: String?) {
    val c = Pad.colors
    val status = leg.status
    val late = status?.kind == StatusKind.LATE || status?.kind == StatusKind.CANCELLED
    var stopsOpen by rememberSaveable(leg.start, leg.fromName) { mutableStateOf(false) }
    val showStops = stopsOpen && leg.intermediateStops.isNotEmpty()
    TimelineRow(
        time = Formats.hourMinute(leg.start),
        timeColor = if (late) c.late else c.onSurface,
        endpoint = first,
        railKind = leg.kind,
        joinBelow = showStops,
    ) {
        StopName(leg.fromName, commune)
        if (previous != null) {
            val waitMinutes = ((leg.start - previous.end) / 60).toInt()
            Text(
                if (waitMinutes >= 1) {
                    stringResource(R.string.detail_arrival_wait, Formats.hourMinute(previous.end), waitMinutes)
                } else {
                    stringResource(R.string.detail_arrival_at, Formats.hourMinute(previous.end))
                },
                style = MaterialTheme.typography.bodyMedium,
                color = c.onSurfaceVariant,
            )
        }
        Row(
            Modifier.semantics(mergeDescendants = true) { },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LineBadge(leg.line, leg.kind)
            val duration = durationText(leg.durationSeconds)
            Text(
                if (leg.isTransit && leg.headsign.isNotBlank()) {
                    stringResource(R.string.detail_direction, leg.headsign, duration)
                } else if (!leg.isTransit && leg.distanceMeters != null && leg.distanceMeters > 0) {
                    stringResource(R.string.detail_towards_distance, leg.toName, distanceText(leg.distanceMeters), duration)
                } else {
                    stringResource(R.string.detail_towards, leg.toName, duration)
                },
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        val network = leg.line?.network.orEmpty()
        if (leg.isTransit && network.isNotBlank()) {
            Text(
                stringResource(R.string.joined_with_dot, kindName(leg.kind), network),
                style = MaterialTheme.typography.bodyMedium,
                color = c.onSurfaceVariant,
            )
        }
        if (status != null) {
            if (status.kind == StatusKind.LATE) {
                Text(
                    stringResource(R.string.detail_late_planned, status.delayMinutes, Formats.hourMinute(leg.scheduledStart)),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = statusColor(status.kind),
                )
            } else {
                StatusLabel(status)
            }
        }
        if (leg.intermediateStops.isNotEmpty()) {
            StopsToggle(count = leg.intermediateStops.size, open = stopsOpen, onToggle = { stopsOpen = !stopsOpen })
        }
    }
    if (showStops) {
        leg.intermediateStops.forEach { stop -> StopPassRow(stop) }
        // Fin du trait jusqu'à l'étape suivante.
        Row(Modifier.height(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Spacer(Modifier.width(48.dp))
            Box(Modifier.width(26.dp).fillMaxHeight().padding(bottom = 2.dp).drawBehind { transitRail(c.onSurface) })
        }
    }
}

/** Trait plein d'une étape en transport, sur toute la hauteur de la case. */
private fun DrawScope.transitRail(color: Color) {
    val x = size.width / 2
    drawLine(color, Offset(x, 0f), Offset(x, size.height), strokeWidth = 6.dp.toPx())
}

/** Un arrêt traversé : un point sur le trait, son heure à gauche, son nom à droite. */
@Composable
private fun StopPassRow(stop: StopPass) {
    val c = Pad.colors
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min).semantics(mergeDescendants = true) { },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            Formats.hourMinute(stop.time),
            style = MaterialTheme.typography.bodyMedium,
            color = c.onSurfaceVariant,
            modifier = Modifier.width(48.dp),
        )
        Box(
            Modifier.width(26.dp).fillMaxHeight().drawBehind {
                transitRail(c.onSurface)
                drawCircle(c.surface, radius = 4.dp.toPx())
                drawCircle(c.onSurface, radius = 4.dp.toPx(), style = Stroke(width = 2.dp.toPx()))
            },
        )
        Text(
            stop.name,
            style = MaterialTheme.typography.bodyMedium,
            color = c.onSurfaceVariant,
            modifier = Modifier.weight(1f).padding(vertical = 4.dp),
        )
    }
}

/** Nom d'un arrêt, suivi de sa commune en gris quand le nom ne la dit pas déjà. */
@Composable
private fun StopName(name: String, commune: String?) {
    val shown = Formats.communeToShow(name, commune)
    val suffix = if (shown != null) stringResource(R.string.place_area_suffix, shown) else ""
    Text(
        buildAnnotatedString {
            append(name)
            withStyle(SpanStyle(color = Pad.colors.onSurfaceVariant, fontWeight = FontWeight.Normal)) { append(suffix) }
        },
        style = MaterialTheme.typography.titleMedium,
    )
}

/** Ligne à toucher qui déplie ou replie les arrêts traversés. */
@Composable
private fun StopsToggle(count: Int, open: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(
                onClickLabel = stringResource(if (open) R.string.detail_stops_hide else R.string.detail_stops_show),
                role = Role.Button,
                onClick = onToggle,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            if (open) PadIcons.ChevronUp else PadIcons.ChevronDown,
            contentDescription = null,
            tint = Pad.colors.onSurface,
            modifier = Modifier.size(20.dp),
        )
        Text(
            pluralStringResource(R.plurals.detail_stops, count, count),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
        )
    }
}

/**
 * Une ligne de la frise : heure, point, trait vers l'étape suivante avec le pictogramme du mode, contenu.
 * La marche et le vélo sont en pointillé, les transports en trait plein épais.
 */
@Composable
private fun TimelineRow(
    time: String,
    timeColor: Color,
    endpoint: Boolean,
    railKind: VehicleKind?,
    joinBelow: Boolean = false,
    content: @Composable () -> Unit,
) {
    val c = Pad.colors
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(time, style = MaterialTheme.typography.titleMedium, color = timeColor, modifier = Modifier.width(48.dp))
        Column(Modifier.width(26.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .padding(top = 5.dp)
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(if (endpoint) c.accent else c.surface)
                    .border(2.dp, c.onSurface, CircleShape),
            )
            if (railKind != null) {
                val transit = railKind != VehicleKind.WALK && railKind != VehicleKind.BIKE
                val railColor = if (transit) c.onSurface else c.outline
                Box(
                    Modifier
                        .padding(top = 2.dp, bottom = if (joinBelow) 0.dp else 2.dp)
                        .fillMaxWidth()
                        .weight(1f)
                        .drawBehind {
                            val x = size.width / 2
                            if (transit) {
                                drawLine(
                                    railColor,
                                    Offset(x, 0f),
                                    Offset(x, size.height),
                                    strokeWidth = 6.dp.toPx(),
                                    cap = if (joinBelow) StrokeCap.Butt else StrokeCap.Round,
                                )
                            } else {
                                val dot = 4.dp.toPx()
                                drawLine(
                                    railColor,
                                    Offset(x, dot / 2),
                                    Offset(x, size.height - dot / 2),
                                    strokeWidth = dot,
                                    cap = StrokeCap.Round,
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(0f, dot * 2.2f)),
                                )
                            }
                        },
                    contentAlignment = Alignment.TopCenter,
                ) {
                    // Décoratif : le mode est déjà écrit dans l'étape.
                    Box(
                        Modifier
                            .padding(top = 14.dp)
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(c.surface)
                            .border(2.dp, c.onSurface, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(kindIcon(railKind), contentDescription = null, tint = c.onSurface, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
        Column(
            Modifier.weight(1f).padding(bottom = if (railKind == null || joinBelow) 0.dp else 20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            content()
        }
    }
}
