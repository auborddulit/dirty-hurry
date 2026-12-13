// Padpermi — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.padpermi.ui.favoris

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import io.github.auborddulit.padpermi.R
import io.github.auborddulit.padpermi.data.FavoriteTrip
import io.github.auborddulit.padpermi.data.TripSnapshot
import io.github.auborddulit.padpermi.model.Departure
import io.github.auborddulit.padpermi.model.Formats
import io.github.auborddulit.padpermi.model.Place
import io.github.auborddulit.padpermi.ui.components.DepartureCompactRow
import io.github.auborddulit.padpermi.ui.components.EmptyState
import io.github.auborddulit.padpermi.ui.components.ItineraryStatusLabel
import io.github.auborddulit.padpermi.ui.components.Mascot
import io.github.auborddulit.padpermi.ui.components.PadIcons
import io.github.auborddulit.padpermi.ui.components.SectionTitle
import io.github.auborddulit.padpermi.ui.components.Wordmark
import io.github.auborddulit.padpermi.ui.components.dayText
import io.github.auborddulit.padpermi.ui.theme.Pad
import kotlinx.coroutines.delay

/** Les listes de départs se rafraîchissent seules toutes les 30 secondes. */
const val REFRESH_MILLIS = 30_000L

@Composable
fun FavorisScreen(
    viewModel: HomeViewModel,
    onOpenTrip: (FavoriteTrip) -> Unit,
    onOpenStop: (Place) -> Unit,
    onNewItinerary: () -> Unit,
    onSettings: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val trips by viewModel.favoriteTrips.collectAsStateWithLifecycle()
    val stops by viewModel.favoriteStops.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val c = Pad.colors

    LaunchedEffect(lifecycle, trips.size, stops.size) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var tick = 0
            while (true) {
                viewModel.refresh(withTrips = tick % 4 == 0)
                tick++
                delay(REFRESH_MILLIS)
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().height(64.dp).padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Mascot(36.dp)
                    Wordmark(24.dp)
                }
                IconButton(onClick = onSettings, modifier = Modifier.size(48.dp)) {
                    Icon(PadIcons.Settings, contentDescription = stringResource(R.string.settings_title))
                }
            }
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    Column(Modifier.padding(bottom = 12.dp)) {
                        Text(
                            stringResource(R.string.favorites_title),
                            style = MaterialTheme.typography.headlineMedium,
                            modifier = Modifier.semantics { heading() },
                        )
                        val updated = state.cache.updatedAt
                        if ((trips.isNotEmpty() || stops.isNotEmpty()) && updated > 0) {
                            Text(
                                stringResource(R.string.updated_at, Formats.hourMinute(updated)),
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.onSurfaceVariant,
                            )
                        }
                        if ((trips.isNotEmpty() || stops.isNotEmpty()) && (state.offline || state.serverError)) {
                            Text(
                                stringResource(
                                    if (state.offline) R.string.favorites_offline else R.string.favorites_server_error,
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.onSurface,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    }
                }
                if (trips.isEmpty() && stops.isEmpty()) {
                    item { EmptyState(stringResource(R.string.favorites_empty)) }
                }
                if (trips.isNotEmpty()) {
                    item { SectionTitle(stringResource(R.string.favorites_trips)) }
                    items(trips, key = { "trip-" + it.key }) { trip ->
                        FavoriteTripCard(
                            trip = trip,
                            snapshot = state.cache.trips[trip.key],
                            known = state.cache.trips.containsKey(trip.key),
                            now = System.currentTimeMillis() / 1000,
                            onClick = { onOpenTrip(trip) },
                        )
                    }
                    item { Spacer(Modifier.height(8.dp)) }
                }
                if (stops.isNotEmpty()) {
                    item { SectionTitle(stringResource(R.string.favorites_stops)) }
                    items(stops, key = { "stop-" + it.key }) { stop ->
                        FavoriteStopCard(
                            stop = stop,
                            departures = state.cache.stops[stop.key],
                            onClick = { onOpenStop(stop) },
                        )
                    }
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = onNewItinerary,
            icon = { Icon(PadIcons.Route, contentDescription = null) },
            text = { Text(stringResource(R.string.favorites_new_itinerary), style = MaterialTheme.typography.labelLarge) },
            containerColor = c.accent,
            contentColor = c.onAccent,
            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 3.dp),
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }
}

@Composable
private fun FavoriteTripCard(trip: FavoriteTrip, snapshot: TripSnapshot?, known: Boolean, now: Long, onClick: () -> Unit) {
    val c = Pad.colors
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(c.card)
            .clickable(onClick = onClick, role = Role.Button)
            .padding(16.dp)
            .semantics(mergeDescendants = true) { },
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(stringResource(R.string.route_from_to, trip.from.name, trip.to.name), style = MaterialTheme.typography.titleMedium)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val text = when {
                snapshot == null && !known -> stringResource(R.string.loading_short)
                snapshot == null -> stringResource(R.string.favorites_no_trip)
                Formats.dayOffset(snapshot.start, now) == 0 -> stringResource(
                    R.string.favorites_trip_times, Formats.hourMinute(snapshot.start), Formats.hourMinute(snapshot.end),
                )
                else -> stringResource(
                    R.string.favorites_trip_later,
                    dayText(snapshot.start, now).replaceFirstChar { it.lowercase() },
                    Formats.hourMinute(snapshot.start),
                )
            }
            Text(text, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
            if (snapshot != null) ItineraryStatusLabel(snapshot.status, Modifier.weight(1f))
        }
    }
}

@Composable
private fun FavoriteStopCard(stop: Place, departures: List<Departure>?, onClick: () -> Unit) {
    val c = Pad.colors
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(c.card)
            .clickable(onClick = onClick, role = Role.Button)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stop.name, style = MaterialTheme.typography.titleMedium)
        when {
            departures == null -> Text(
                stringResource(R.string.loading_short), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant,
            )
            departures.isEmpty() -> Text(
                stringResource(R.string.stop_no_departures), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant,
            )
            else -> departures.forEach { DepartureCompactRow(it) }
        }
    }
}
