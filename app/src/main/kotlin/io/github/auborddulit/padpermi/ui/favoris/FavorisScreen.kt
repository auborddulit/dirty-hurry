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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import io.github.auborddulit.kit.EnTeteAccueil
import io.github.auborddulit.kit.Kit
import io.github.auborddulit.padpermi.R
import io.github.auborddulit.padpermi.data.FavoriteTrip
import io.github.auborddulit.padpermi.data.FavoriteTrips
import io.github.auborddulit.padpermi.data.SavedPlace
import io.github.auborddulit.padpermi.location.Locator
import io.github.auborddulit.padpermi.model.Delays
import io.github.auborddulit.padpermi.model.Departure
import io.github.auborddulit.padpermi.model.Formats
import io.github.auborddulit.padpermi.model.LineChoice
import io.github.auborddulit.padpermi.model.Place
import io.github.auborddulit.padpermi.motis.ErrorCause
import io.github.auborddulit.padpermi.motis.MotisException
import io.github.auborddulit.padpermi.motis.errorCause
import io.github.auborddulit.padpermi.ui.components.DepartureCompactRow
import io.github.auborddulit.padpermi.ui.components.EmptyState
import io.github.auborddulit.padpermi.ui.components.ItineraryStatusLabel
import io.github.auborddulit.padpermi.ui.components.LegBadges
import io.github.auborddulit.padpermi.ui.components.LineBadge
import io.github.auborddulit.padpermi.ui.components.OutlineChip
import io.github.auborddulit.padpermi.ui.components.PadIcons
import io.github.auborddulit.padpermi.ui.components.PlaceNameDialog
import io.github.auborddulit.padpermi.ui.components.SectionTitle
import io.github.auborddulit.padpermi.ui.components.SideOrBelow
import io.github.auborddulit.padpermi.ui.components.TonalButton
import io.github.auborddulit.padpermi.ui.components.UnderlinedLink
import io.github.auborddulit.padpermi.ui.components.appLocale
import io.github.auborddulit.padpermi.ui.components.durationText
import io.github.auborddulit.padpermi.ui.components.errorText
import io.github.auborddulit.padpermi.ui.components.itineraryStatusText
import io.github.auborddulit.padpermi.ui.components.placeAddress
import io.github.auborddulit.padpermi.ui.components.rememberNowSeconds
import io.github.auborddulit.padpermi.ui.components.summaryLegs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter

/** Les listes de départs se rafraîchissent seules toutes les 30 secondes. */
const val REFRESH_MILLIS = 30_000L

@Composable
fun FavorisScreen(
    viewModel: HomeViewModel,
    /** Ouvre le détail enregistré d'un trajet favori, sans appel au serveur. */
    onOpenTrip: (FavoriteTrip) -> Unit,
    /** « Chercher à nouveau » d'un trajet passé : la même recherche, à partir de maintenant. */
    onSearchAgain: (FavoriteTrip) -> Unit,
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
    val c = Kit.couleurs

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
            EnTeteAccueil(
                icone = rememberVectorPainter(PadIcons.Mascot),
                debutNom = stringResource(R.string.about_name_start),
                finNom = stringResource(R.string.about_name_end),
                onReglages = onSettings,
            )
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
                                color = c.texteSecondaire,
                            )
                        }
                        if ((trips.isNotEmpty() || stops.isNotEmpty()) && (state.offline || state.serverError)) {
                            Text(
                                stringResource(
                                    if (state.offline) R.string.favorites_offline else R.string.favorites_server_error,
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.texte,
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
                    // Les trajets à venir par ordre de départ, puis les trajets passés.
                    items(FavoriteTrips.ordered(trips, now), key = { "trip-" + it.key }) { trip ->
                        FavoriteTripCard(
                            trip = trip,
                            now = now,
                            onClick = { onOpenTrip(trip) },
                            onSearchAgain = { onSearchAgain(trip) },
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
                                color = c.texteSecondaire,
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
                            Text(placeAddress(saved.place), style = MaterialTheme.typography.bodyMedium, color = c.texteSecondaire)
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
            contentColor = c.surAccent,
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
    val c = Kit.couleurs
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(c.carte)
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
            FavoriteMenu(title, onDelete, onChooseLines, onRename)
        }
        Column(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) { content() }
    }
}

/** Le bouton « ⋮ » d'un favori et son menu : choisir les lignes, renommer, supprimer. */
@Composable
private fun FavoriteMenu(
    title: String,
    onDelete: () -> Unit,
    onChooseLines: (() -> Unit)? = null,
    onRename: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val c = Kit.couleurs
    var menuOpen by remember { mutableStateOf(false) }
    Box(modifier) {
        IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(48.dp)) {
            Icon(
                PadIcons.More,
                contentDescription = stringResource(R.string.favorites_options, title),
                tint = c.texteSecondaire,
            )
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, containerColor = c.fond) {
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

@Composable
private fun MenuText(text: String) {
    Text(text, style = MaterialTheme.typography.bodyLarge, color = Kit.couleurs.texte)
}

/** « Aujourd'hui · mer. 16 déc. », « Demain · jeu. 17 déc. », « Hier · mar. 15 déc. » ou « Ven. 18 déc. ». */
@Composable
fun tripDayText(epochSeconds: Long, now: Long): String {
    val date = DateTimeFormatter.ofPattern("EEE d MMM", appLocale()).format(Formats.localDate(epochSeconds))
    val day = when (Formats.dayOffset(epochSeconds, now)) {
        0 -> R.string.day_today
        1 -> R.string.day_tomorrow
        -1 -> R.string.day_yesterday
        else -> null
    }
    return if (day == null) date.replaceFirstChar { it.titlecase(appLocale()) }
    else stringResource(R.string.joined_with_dot, stringResource(day), date)
}

/** Le jour en toutes lettres, pour le lecteur d'écran : « Aujourd'hui, mercredi 16 décembre ». */
@Composable
private fun tripDaySpoken(epochSeconds: Long, now: Long): String {
    val date = DateTimeFormatter.ofPattern("EEEE d MMMM", appLocale()).format(Formats.localDate(epochSeconds))
    val day = when (Formats.dayOffset(epochSeconds, now)) {
        0 -> R.string.day_today
        1 -> R.string.day_tomorrow
        -1 -> R.string.day_yesterday
        else -> null
    }
    return if (day == null) date.replaceFirstChar { it.titlecase(appLocale()) }
    else stringResource(R.string.a11y_day_date, stringResource(day), date)
}

/**
 * Carte d'un trajet favori : le jour en petit et le menu « ⋮ », les heures en grand (« dans 12 min » à moins d'une
 * heure du départ, les heures et la durée dessous), les lieux, puis les lignes et l'état. Le compte à rebours se
 * calcule depuis le dernier état connu : aucun appel au serveur. Un trajet passé garde la même carte, en gris, avec
 * l'étiquette « Trajet passé » et le lien « Chercher à nouveau ».
 */
@Composable
fun FavoriteTripCard(
    trip: FavoriteTrip,
    now: Long,
    onClick: () -> Unit,
    onSearchAgain: () -> Unit,
    onDelete: () -> Unit,
) {
    val c = Kit.couleurs
    val itinerary = trip.itinerary
    val past = trip.isPast(now)
    val main = if (past) c.texteSecondaire else c.texte
    val route = stringResource(R.string.route_from_to, trip.fromName, trip.toName)
    val via = trip.via
    val places = if (via == null) route else stringResource(R.string.joined_with_dot, route, stringResource(R.string.results_via, via.name))
    val times = stringResource(R.string.time_range, Formats.hourMinute(itinerary.start), Formats.hourMinute(itinerary.end))
    val duration = durationText(itinerary.durationSeconds)
    val minutes = if (past) null else Formats.minutesUntil(itinerary.start, now)
    val status = Delays.itineraryStatus(itinerary.legs)
    val state = when {
        past -> stringResource(R.string.favorites_trip_past)
        trip.gone -> stringResource(R.string.favorites_trip_gone)
        else -> itineraryStatusText(status)
    }
    val spokenRoute = stringResource(R.string.a11y_route_from_to, trip.fromName, trip.toName)
    val spoken = stringResource(
        R.string.a11y_favorite_trip,
        tripDaySpoken(itinerary.start, now),
        if (via == null) spokenRoute else stringResource(R.string.a11y_route_via, spokenRoute, via.name),
        if (minutes != null) stringResource(R.string.a11y_departure_in_minutes, minutes, Formats.hourMinute(itinerary.start))
        else Formats.hourMinute(itinerary.start),
        Formats.hourMinute(itinerary.end),
        duration,
        state,
    )
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(c.carte)
            .clickable(onClick = onClick, role = Role.Button),
    ) {
        // Tout ce qui se lit est dans une seule phrase pour le lecteur d'écran ; le menu « ⋮ » reste à part, en haut à droite.
        Box(Modifier.fillMaxWidth()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = if (past) 4.dp else 16.dp)
                    .clearAndSetSemantics { contentDescription = spoken },
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    tripDayText(itinerary.start, now),
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.texteSecondaire,
                    // La place du bouton « ⋮ », à droite.
                    modifier = Modifier.heightIn(min = 48.dp).padding(end = 36.dp).wrapContentHeight(Alignment.CenterVertically),
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (minutes != null) {
                        Text(
                            stringResource(R.string.departure_in_minutes, minutes),
                            style = MaterialTheme.typography.titleLarge,
                            color = main,
                        )
                        Text(
                            stringResource(R.string.joined_with_dot, times, duration),
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.texteSecondaire,
                        )
                    } else {
                        Text(times, style = MaterialTheme.typography.titleLarge, color = main)
                    }
                }
                Text(places, style = MaterialTheme.typography.bodyLarge, color = main)
                // L'état reste à droite s'il y tient en entier ; sinon (police agrandie, trajet à plusieurs lignes) il passe
                // dessous, plutôt que de s'écrire mot par mot, voire lettre par lettre.
                SideOrBelow(gap = 12.dp, keepWhole = true) {
                    LegBadges(summaryLegs(itinerary))
                    Box(contentAlignment = Alignment.CenterEnd) {
                        when {
                            past -> OutlineChip(state)
                            trip.gone -> Text(
                                state,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = c.texte,
                                textAlign = TextAlign.End,
                            )
                            else -> ItineraryStatusLabel(status)
                        }
                    }
                }
            }
            FavoriteMenu(route, onDelete, modifier = Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 4.dp))
        }
        if (past) {
            Column(Modifier.padding(start = 12.dp, end = 16.dp, bottom = 12.dp)) {
                UnderlinedLink(stringResource(R.string.favorites_trip_search_again), icon = PadIcons.Search, onClick = onSearchAgain)
                // Depuis « Ma position », la recherche relit la position et l'envoie au serveur : l'écran le dit.
                if (trip.from.here || trip.to.here) {
                    Text(
                        stringResource(R.string.place_my_position_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.texteSecondaire,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
            }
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
    val c = Kit.couleurs
    FavoriteCard(
        title = stop.name,
        onClick = onClick,
        onDelete = onDelete,
        // Sans identifiant d'arrêt, on ne peut pas demander ses lignes au serveur.
        onChooseLines = if (stop.id != null) onChooseLines else null,
    ) {
        when {
            departures == null -> Text(
                stringResource(R.string.loading_short), style = MaterialTheme.typography.bodyMedium, color = c.texteSecondaire,
            )
            departures.isEmpty() -> Text(
                stringResource(if (filtered) R.string.favorites_lines_no_departures else R.string.stop_no_departures), style = MaterialTheme.typography.bodyMedium, color = c.texteSecondaire,
            )
            else -> departures.forEach { DepartureCompactRow(it, now = now) }
        }
        if (filtered) {
            Text(
                stringResource(R.string.favorites_lines_filtered),
                style = MaterialTheme.typography.bodySmall,
                color = c.texteSecondaire,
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
    val c = Kit.couleurs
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
        containerColor = c.fond,
        titleContentColor = c.texte,
        textContentColor = c.texte,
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
                        color = c.texteSecondaire,
                    )
                    list.isEmpty() -> Text(stringResource(R.string.favorites_lines_empty), style = MaterialTheme.typography.bodyMedium)
                    else -> {
                        Text(
                            stringResource(R.string.favorites_lines_intro),
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.texteSecondaire,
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
                                            checkmarkColor = c.surAccent,
                                            uncheckedColor = c.texteSecondaire,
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
            ) { Text(stringResource(R.string.action_save), color = if (canSave) c.texte else c.texteSecondaire) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel), color = c.texte) }
        },
    )
}

/** Accueil sans aucun favori : ce que l'écran montrera, comment enregistrer, et un chemin vers les arrêts. */
@Composable
private fun FavoritesEmpty(onFindStop: () -> Unit) {
    val c = Kit.couleurs
    EmptyState(
        title = stringResource(R.string.favorites_empty_title),
        text = stringResource(R.string.favorites_empty_text),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(PadIcons.Star, contentDescription = null, tint = c.texte, modifier = Modifier.size(20.dp))
            Text(
                stringResource(R.string.favorites_empty_how),
                style = MaterialTheme.typography.bodyMedium,
                color = c.texteSecondaire,
            )
        }
        TonalButton(stringResource(R.string.favorites_find_stop), onClick = onFindStop, icon = PadIcons.Clock)
    }
}
