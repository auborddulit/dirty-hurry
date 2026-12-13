// Padpermi — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.padpermi.ui.cartetrajet

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.auborddulit.padpermi.R
import io.github.auborddulit.padpermi.map.LineStyle
import io.github.auborddulit.padpermi.map.MapLine
import io.github.auborddulit.padpermi.map.MapMarker
import io.github.auborddulit.padpermi.map.MarkerKind
import io.github.auborddulit.padpermi.map.PadpermiMap
import io.github.auborddulit.padpermi.model.Delays
import io.github.auborddulit.padpermi.model.Formats
import io.github.auborddulit.padpermi.model.Leg
import io.github.auborddulit.padpermi.model.StatusKind
import io.github.auborddulit.padpermi.model.VehicleKind
import io.github.auborddulit.padpermi.ui.components.LineBadge
import io.github.auborddulit.padpermi.ui.components.ScreenHeader
import io.github.auborddulit.padpermi.ui.components.durationText
import io.github.auborddulit.padpermi.ui.components.itineraryStatusText
import io.github.auborddulit.padpermi.ui.components.kindName
import io.github.auborddulit.padpermi.ui.components.lineName
import io.github.auborddulit.padpermi.ui.components.statusColor
import io.github.auborddulit.padpermi.ui.components.transfersText
import io.github.auborddulit.padpermi.ui.detail.detailLegs
import io.github.auborddulit.padpermi.ui.itineraire.TripSearchViewModel
import io.github.auborddulit.padpermi.ui.theme.Pad

/** Tracé par mode : pointillé à pied ou à vélo, trait moyen en ville, trait fort pour le car et le train. */
fun lineStyleOf(kind: VehicleKind): LineStyle = when (kind) {
    VehicleKind.WALK, VehicleKind.BIKE -> LineStyle.DOTTED
    VehicleKind.COACH, VehicleKind.TRAIN -> LineStyle.MAIN
    else -> LineStyle.URBAN
}

@OptIn(ExperimentalLayoutApi::class)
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
    val lines = remember(itinerary) {
        itinerary.legs.map { leg ->
            MapLine(leg.path.ifEmpty { listOf(leg.from, leg.to) }, lineStyleOf(leg.kind))
        }
    }
    val markers = remember(itinerary) {
        val first = legs.first()
        val last = legs.last()
        buildList {
            add(MapMarker("start", first.from, MarkerKind.ENDPOINT, first.fromName))
            legs.drop(1).forEachIndexed { index, leg -> add(MapMarker("t$index", leg.from, MarkerKind.TRANSFER, leg.fromName)) }
            add(MapMarker("end", last.to, MarkerKind.ENDPOINT, last.toName))
        }
    }
    val fit = remember(itinerary) { lines.flatMap { it.points } }
    val status = Delays.itineraryStatus(itinerary.legs)
    val legNames = legs.map { if (it.line != null) lineName(it.line) else kindName(it.kind) }.joinToString(", ")

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = stringResource(R.string.route_from_to, request?.from?.name ?: legs.first().fromName, request?.to?.name ?: legs.last().toName),
            subtitle = stringResource(R.string.time_range, Formats.hourMinute(itinerary.start), Formats.hourMinute(itinerary.end)),
            onBack = onBack,
        )
        PadpermiMap(
            lines = lines,
            markers = markers,
            fitTo = fit,
            description = stringResource(R.string.map_trip_description, legNames),
            modifier = Modifier.fillMaxWidth().weight(1f),
        )
        HorizontalDivider(color = Pad.colors.outlineVariant)
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                legs.distinctBy { it.kind to it.line?.label }.forEach { leg -> LegendItem(leg) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(
                        R.string.joined_with_dot,
                        durationText(itinerary.durationSeconds),
                        transfersText(itinerary.transfers),
                    ) + " · ",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Pad.colors.onSurfaceVariant,
                )
                Text(
                    itineraryStatusText(status),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (status.kind == StatusKind.THEORETICAL) Pad.colors.onSurfaceVariant else statusColor(status.kind),
                )
            }
        }
    }
}

@Composable
private fun LegendItem(leg: Leg) {
    val c = Pad.colors
    val style = lineStyleOf(leg.kind)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(Modifier.width(28.dp).height(8.dp)) {
            val y = size.height / 2
            when (style) {
                LineStyle.DOTTED -> drawLine(
                    c.outline, Offset(2.dp.toPx(), y), Offset(size.width, y), strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.1f, 8.dp.toPx())),
                )
                LineStyle.URBAN -> drawLine(c.outline, Offset(0f, y), Offset(size.width, y), strokeWidth = 5.dp.toPx())
                LineStyle.MAIN -> drawLine(c.onSurface, Offset(0f, y), Offset(size.width, y), strokeWidth = 6.dp.toPx())
            }
        }
        LineBadge(leg.line, leg.kind)
    }
}
