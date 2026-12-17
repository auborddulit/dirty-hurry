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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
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
import io.github.auborddulit.padpermi.model.LineChoice
import io.github.auborddulit.padpermi.model.Place
import io.github.auborddulit.padpermi.motis.ErrorCause
import io.github.auborddulit.padpermi.motis.MotisException
import io.github.auborddulit.padpermi.motis.errorCause
import io.github.auborddulit.padpermi.ui.components.TonalButton
import io.github.auborddulit.padpermi.ui.components.errorText
import io.github.auborddulit.padpermi.ui.components.DepartureCompactRow
import io.github.auborddulit.padpermi.ui.components.EmptyState
import io.github.auborddulit.padpermi.ui.components.ItineraryStatusLabel
import io.github.auborddulit.padpermi.ui.components.LineBadge
import io.github.auborddulit.padpermi.ui.components.Mascot
import io.github.auborddulit.padpermi.ui.components.PadIcons
import io.github.auborddulit.padpermi.ui.components.SectionTitle
import io.github.auborddulit.padpermi.ui.components.Wordmark
import io.github.auborddulit.padpermi.ui.components.dayText
import io.github.auborddulit.padpermi.ui.theme.Pad
import androidx.compose.ui.platform.LocalContext
import io.github.auborddulit.padpermi.data.SavedPlace
import io.github.auborddulit.padpermi.location.Locator
import io.github.auborddulit.padpermi.ui.components.PlaceNameDialog
import io.github.auborddulit.padpermi.ui.components.placeAddress
import io.github.auborddulit.padpermi.ui.components.rememberNowSeconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Les listes de départs se rafraîchissent seules toutes les 30 secondes. */
const val REFRESH_MILLIS = 30_000L

@Composable
fun FavorisScreen(
    viewModel: HomeViewModel,
    onOpenTrip: (FavoriteTrip) -> Unit,
    onOpenStop: (Place) -> Unit,
    onOpenPlace: (SavedPlace) -> Unit,
    onNewItinerary: () -> Unit,
    /** « Trouver un arrêt » de l'accueil vide : ouvre l'onglet Départs. */
    onFindStop: () -> Unit,
    onSettings: () -> Unit,
    onMessage: (String) -> Unit,
    /** Suppression faite : message à montrer, et de quoi l'annuler. */
    onRemoved: (message: String, undo: () -> Unit) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val trips by viewModel.favoriteTrips.collectAsStateWithLifecycle()
    val stops by viewModel.favoriteStops.collectAsStateWithLifecycle()
    val hiddenLines by viewModel.hiddenLines.collectAsStateWithLifecycle()
    val places by viewModel.savedPlaces.collectAsStateWithLifecycle()
    val now = rememberNowSeconds()
    val context = LocalContext.current
    var renaming by remember { mutableStateOf<SavedPlace?>(null) }
    val placeRemoved = stringResource(R.string.place_removed)
    val placeRenamed = stringResource(R.string.place_saved)
    val scope = rememberCoroutineScope()
    var choosingLines by remember { mutableStateOf<Place?>(null) }
    val tripRemoved = stringResource(R.string.favorite_trip_removed)
    val stopRemoved = stringResource(R.string.favorite_stop_removed)
    val linesSaved = stringResource(R.string.favorites_lines_saved)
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
                if (trips.isEmpty() && stops.isEmpty() && places.isEmpty()) {
                    item { FavoritesEmpty(onFindStop) }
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
                            onDelete = { onRemoved(tripRemoved, viewModel.removeTrip(trip)) },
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
                            filtered = !hiddenLines[stop.key].isNullOrEmpty(),
                            now = now,
                            onClick = { onOpenStop(stop) },
                            onChooseLines = { choosingLines = stop },
                            onDelete = { onRemoved(stopRemoved, viewModel.removeStop(stop)) },
                        )
                    }
                    item { Spacer(Modifier.height(8.dp)) }
                }
                if (places.isNotEmpty()) {
                    item {
                        Column {
                            SectionTitle(stringResource(R.string.favorites_places))
                            Text(
                                // Avec l'autorisation de position, toucher un lieu lance la recherche depuis là où l'on est.
                                stringResource(
                                    if (Locator.hasPermission(context)) R.string.favorites_places_note_position
                                    else R.string.favorites_places_note,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = c.onSurfaceVariant,
                            )
                        }
                    }
                    items(places, key = { "place-" + it.key }) { saved ->
                        FavoriteCard(
                            title = saved.name,
                            onClick = { onOpenPlace(saved) },
                            onDelete = { onRemoved(placeRemoved, viewModel.removePlace(saved)) },
                            onRename = { renaming = saved },
                        ) {
                            Text(placeAddress(saved.place), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                        }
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

    renaming?.let { saved ->
        PlaceNameDialog(
            title = stringResource(R.string.place_rename_title),
            address = placeAddress(saved.place),
            initialName = saved.name,
            onSave = { name ->
                viewModel.renamePlace(saved, name)
                renaming = null
                onMessage(placeRenamed)
            },
            onDismiss = { renaming = null },
        )
    }

    choosingLines?.let { stop ->
        LineChoiceDialog(
            stop = stop,
            hidden = hiddenLines[stop.key].orEmpty(),
            load = { viewModel.lineChoices(stop) },
            onSave = { hidden ->
                viewModel.setHiddenLines(stop, hidden)
                choosingLines = null
                onMessage(linesSaved)
                scope.launch { viewModel.refresh(withTrips = false) }
            },
            onDismiss = { choosingLines = null },
        )
    }
}

/** Carte d'un favori : un titre, le bouton « ⋮ » et son menu, puis le contenu. */
@Composable
private fun FavoriteCard(
    title: String,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    onChooseLines: (() -> Unit)? = null,
    onRename: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val c = Pad.colors
    var menuOpen by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(c.card)
            .clickable(onClick = onClick, role = Role.Button),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f).padding(vertical = 8.dp),
            )
            Box {
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(48.dp)) {
                    Icon(
                        PadIcons.More,
                        contentDescription = stringResource(R.string.favorites_options, title),
                        tint = c.onSurfaceVariant,
                    )
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, containerColor = c.surface) {
                    if (onChooseLines != null) {
                        DropdownMenuItem(
                            text = { MenuText(stringResource(R.string.favorites_choose_lines)) },
                            onClick = {
                                menuOpen = false
                                onChooseLines()
                            },
                        )
                    }
                    if (onRename != null) {
                        DropdownMenuItem(
                            text = { MenuText(stringResource(R.string.favorites_rename)) },
                            onClick = {
                                menuOpen = false
                                onRename()
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { MenuText(stringResource(R.string.favorites_delete)) },
                        onClick = {
                            menuOpen = false
                            onDelete()
                        },
                    )
                }
            }
        }
        Column(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) { content() }
    }
}

@Composable
private fun MenuText(text: String) {
    Text(text, style = MaterialTheme.typography.bodyLarge, color = Pad.colors.onSurface)
}

@Composable
private fun FavoriteTripCard(
    trip: FavoriteTrip,
    snapshot: TripSnapshot?,
    known: Boolean,
    now: Long,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val c = Pad.colors
    val route = stringResource(R.string.route_from_to, trip.from.name, trip.to.name)
    val via = trip.via
    FavoriteCard(
        title = if (via == null) route else stringResource(R.string.joined_with_dot, route, stringResource(R.string.results_via, via.name)),
        onClick = onClick,
        onDelete = onDelete,
    ) {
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
private fun FavoriteStopCard(
    stop: Place,
    departures: List<Departure>?,
    filtered: Boolean,
    now: Long,
    onClick: () -> Unit,
    onChooseLines: () -> Unit,
    onDelete: () -> Unit,
) {
    val c = Pad.colors
    FavoriteCard(
        title = stop.name,
        onClick = onClick,
        onDelete = onDelete,
        // Sans identifiant d'arrêt, on ne peut pas demander ses lignes au serveur.
        onChooseLines = if (stop.id != null) onChooseLines else null,
    ) {
        when {
            departures == null -> Text(
                stringResource(R.string.loading_short), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant,
            )
            departures.isEmpty() -> Text(
                stringResource(if (filtered) R.string.favorites_lines_no_departures else R.string.stop_no_departures), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant,
            )
            else -> departures.forEach { DepartureCompactRow(it, now = now) }
        }
        if (filtered) {
            Text(
                stringResource(R.string.favorites_lines_filtered),
                style = MaterialTheme.typography.bodySmall,
                color = c.onSurfaceVariant,
            )
        }
    }
}

/** Fenêtre « Lignes à afficher » : une case par ligne et par direction. */
@Composable
private fun LineChoiceDialog(
    stop: Place,
    hidden: List<LineChoice>,
    load: suspend () -> List<LineChoice>,
    onSave: (List<LineChoice>) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = Pad.colors
    var choices by remember { mutableStateOf<List<LineChoice>?>(null) }
    var failure by remember { mutableStateOf<ErrorCause?>(null) }
    var unchecked by remember { mutableStateOf(hidden.map { it.key }.toSet()) }
    // « Réessayer » augmente ce compteur, ce qui relance la demande.
    var attempt by remember { mutableIntStateOf(0) }

    LaunchedEffect(stop.key, attempt) {
        try {
            choices = load()
        } catch (e: MotisException) {
            failure = e.errorCause
        }
    }

    val list = choices
    val error = failure
    val canSave = list != null && list.isNotEmpty() && list.any { it.key !in unchecked }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        titleContentColor = c.onSurface,
        textContentColor = c.onSurface,
        title = {
            Text(
                stringResource(R.string.favorites_lines_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stop.name, style = MaterialTheme.typography.titleMedium)
                when {
                    error != null -> {
                        Text(
                            stringResource(R.string.favorites_lines_error) + " " + errorText(error),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                        TonalButton(stringResource(R.string.action_retry), onClick = {
                            failure = null
                            choices = null
                            attempt++
                        })
                    }
                    list == null -> Text(
                        stringResource(R.string.loading_short),
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.onSurfaceVariant,
                    )
                    list.isEmpty() -> Text(stringResource(R.string.favorites_lines_empty), style = MaterialTheme.typography.bodyMedium)
                    else -> {
                        Text(
                            stringResource(R.string.favorites_lines_intro),
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.onSurfaceVariant,
                        )
                        Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                            list.forEach { choice ->
                                val checked = choice.key !in unchecked
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .toggleable(
                                            value = checked,
                                            role = Role.Checkbox,
                                            onValueChange = { on ->
                                                unchecked = if (on) unchecked - choice.key else unchecked + choice.key
                                            },
                                        ),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = null,
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = c.accent,
                                            checkmarkColor = c.onAccent,
                                            uncheckedColor = c.onSurfaceVariant,
                                        ),
                                    )
                                    LineBadge(choice.line)
                                    Text(
                                        stringResource(R.string.favorites_lines_towards, choice.destination),
                                        style = MaterialTheme.typography.bodyLarge,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                        if (!canSave) {
                            Text(stringResource(R.string.favorites_lines_none_checked), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = canSave,
                onClick = { onSave(list.orEmpty().filter { it.key in unchecked }) },
            ) { Text(stringResource(R.string.action_save), color = if (canSave) c.onSurface else c.onSurfaceVariant) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel), color = c.onSurface) }
        },
    )
}

/** Accueil sans aucun favori : ce que l'écran montrera, comment enregistrer, et un chemin vers les arrêts. */
@Composable
private fun FavoritesEmpty(onFindStop: () -> Unit) {
    val c = Pad.colors
    EmptyState(
        title = stringResource(R.string.favorites_empty_title),
        text = stringResource(R.string.favorites_empty_text),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(PadIcons.Star, contentDescription = null, tint = c.onSurface, modifier = Modifier.size(20.dp))
            Text(
                stringResource(R.string.favorites_empty_how),
                style = MaterialTheme.typography.bodyMedium,
                color = c.onSurfaceVariant,
            )
        }
        TonalButton(stringResource(R.string.favorites_find_stop), onClick = onFindStop, icon = PadIcons.Clock)
    }
}
