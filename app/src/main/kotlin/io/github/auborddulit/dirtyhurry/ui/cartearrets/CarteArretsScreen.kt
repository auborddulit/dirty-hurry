// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.ui.cartearrets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.auborddulit.kit.Kit
import io.github.auborddulit.dirtyhurry.R
import io.github.auborddulit.dirtyhurry.map.MapMarker
import io.github.auborddulit.dirtyhurry.map.MarkerKind
import io.github.auborddulit.dirtyhurry.map.DirtyHurryMap
import io.github.auborddulit.dirtyhurry.model.GeoPoint
import io.github.auborddulit.dirtyhurry.model.Place
import io.github.auborddulit.dirtyhurry.ui.components.LineBadge
import io.github.auborddulit.dirtyhurry.ui.components.PrimaryButton
import io.github.auborddulit.dirtyhurry.ui.components.ScreenHeader
import io.github.auborddulit.dirtyhurry.ui.components.approachText
import io.github.auborddulit.dirtyhurry.ui.departs.NearbyState
import io.github.auborddulit.dirtyhurry.ui.departs.NearbyViewModel

@Composable
fun CarteArretsScreen(viewModel: NearbyViewModel, onBack: () -> Unit, onOpenStop: (Place) -> Unit) {
    val nearby by viewModel.nearby.collectAsStateWithLifecycle()
    val state = nearby as? NearbyState.Loaded
    if (state == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val selected = state.stops.firstOrNull { it.place.key == state.selectedKey } ?: state.stops.firstOrNull()
    val markers = state.stops.map { stop ->
        MapMarker(
            id = stop.place.key,
            position = GeoPoint(stop.place.lat, stop.place.lon),
            kind = if (stop.place.key == selected?.place?.key) MarkerKind.STOP_SELECTED else MarkerKind.STOP,
        )
    } + MapMarker("user", state.position, MarkerKind.USER)
    // On cadre sur la position et les arrêts les plus proches, pas sur toute la liste.
    val fit = remember(state.position) {
        listOf(state.position) + state.stops.take(5).map { GeoPoint(it.place.lat, it.place.lon) }
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.nearby_title), null, onBack)
        DirtyHurryMap(
            lines = emptyList(),
            markers = markers,
            fitTo = fit,
            description = pluralStringResource(R.plurals.map_stops_description, state.stops.size, state.stops.size),
            onMarkerClick = viewModel::select,
            modifier = Modifier.fillMaxWidth().weight(1f),
        )
        HorizontalDivider(color = Kit.couleurs.separateur)
        if (selected != null) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(selected.place.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            approachText(selected.distanceMeters),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Kit.couleurs.texteSecondaire,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        selected.lines.orEmpty().take(3).forEach { LineBadge(it) }
                    }
                }
                PrimaryButton(
                    stringResource(R.string.nearby_see_departures),
                    onClick = { onOpenStop(selected.place) },
                    height = 48.dp,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
