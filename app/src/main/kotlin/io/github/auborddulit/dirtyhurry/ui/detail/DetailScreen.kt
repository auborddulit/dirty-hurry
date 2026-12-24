// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import io.github.auborddulit.kit.Kit
import io.github.auborddulit.dirtyhurry.R
import io.github.auborddulit.dirtyhurry.model.CalendarEvent
import io.github.auborddulit.dirtyhurry.model.Connections
import io.github.auborddulit.dirtyhurry.model.Delays
import io.github.auborddulit.dirtyhurry.model.Formats
import io.github.auborddulit.dirtyhurry.model.Itinerary
import io.github.auborddulit.dirtyhurry.model.Leg
import io.github.auborddulit.dirtyhurry.model.NextDeparture
import io.github.auborddulit.dirtyhurry.model.NextDepartures
import io.github.auborddulit.dirtyhurry.model.StatusKind
import io.github.auborddulit.dirtyhurry.model.StopPass
import io.github.auborddulit.dirtyhurry.model.TicketLinks
import io.github.auborddulit.dirtyhurry.model.TightConnection
import io.github.auborddulit.dirtyhurry.model.TripPosition
import io.github.auborddulit.dirtyhurry.model.TripProgress
import io.github.auborddulit.dirtyhurry.model.VehicleKind
import io.github.auborddulit.dirtyhurry.ui.components.AlertBox
import io.github.auborddulit.dirtyhurry.ui.components.FavoriteStarButton
import io.github.auborddulit.dirtyhurry.ui.components.LineBadge
import io.github.auborddulit.dirtyhurry.ui.components.OutlineChip
import io.github.auborddulit.dirtyhurry.ui.components.AppIcons
import io.github.auborddulit.dirtyhurry.ui.components.ScreenHeader
import io.github.auborddulit.dirtyhurry.ui.components.SecondaryButton
import io.github.auborddulit.dirtyhurry.ui.components.StatusLabel
import io.github.auborddulit.dirtyhurry.ui.components.UnderlinedLink
import io.github.auborddulit.dirtyhurry.ui.components.cancelledRes
import io.github.auborddulit.dirtyhurry.ui.components.commaList
import io.github.auborddulit.dirtyhurry.ui.components.distanceText
import io.github.auborddulit.dirtyhurry.ui.components.durationText
import io.github.auborddulit.dirtyhurry.ui.components.kindIcon
import io.github.auborddulit.dirtyhurry.ui.components.kindName
import io.github.auborddulit.dirtyhurry.ui.components.lineName
import io.github.auborddulit.dirtyhurry.ui.components.rememberNowSeconds
import io.github.auborddulit.dirtyhurry.ui.components.tripDaySpoken
import io.github.auborddulit.dirtyhurry.ui.components.tripDayText
import io.github.auborddulit.dirtyhurry.ui.components.statusColor
import io.github.auborddulit.dirtyhurry.ui.components.timeColumnWidth
import io.github.auborddulit.dirtyhurry.ui.components.trackText
import io.github.auborddulit.dirtyhurry.ui.components.transfersText
import io.github.auborddulit.dirtyhurry.ui.itineraire.NextState
import io.github.auborddulit.dirtyhurry.ui.itineraire.RefreshOutcome
import io.github.auborddulit.dirtyhurry.ui.itineraire.TripSearchViewModel
import kotlinx.coroutines.launch

/** Étapes montrées dans le détail : on saute les marches de moins d'une minute. */
fun detailLegs(itinerary: Itinerary): List<Leg> =
    itinerary.legs.filter { it.isTransit || it.durationSeconds >= 60 }.ifEmpty { itinerary.legs }

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    viewModel: TripSearchViewModel,
    onBack: () -> Unit,
    onMap: () -> Unit,
    onMessage: (String) -> Unit,
    /** Une nouvelle recherche vient d'être lancée depuis le détail : montrer la liste des trajets. */
    onSearchAgain: () -> Unit = {},
) {
    val selected by viewModel.selected.collectAsStateWithLifecycle()
    val nextDepartures by viewModel.nextDepartures.collectAsStateWithLifecycle()
    val request by viewModel.request.collectAsStateWithLifecycle()
    val favorites by viewModel.favoriteTrips.collectAsStateWithLifecycle()
    val itinerary = selected
    /** Vrai quand une nouvelle recherche a été lancée d'ici : l'écran se ferme déjà, inutile de revenir en arrière en plus. */
    var leaving by remember { mutableStateOf(false) }
    if (itinerary == null) {
        // L'app a été relancée par Android : le trajet n'est plus en mémoire, on revient à la liste.
        if (!leaving) LaunchedEffect(Unit) { onBack() }
        return
    }
    val opened by viewModel.openedFavorite.collectAsStateWithLifecycle()
    val saved = viewModel.savedFavorite(favorites, itinerary)
    val isFavorite = saved != null
    val now = rememberNowSeconds()
    // Trajet favori arrivé : plus aucun appel au serveur pour lui (ni mise à jour, ni départs suivants).
    val past = (opened != null || saved != null) && now >= itinerary.end
    val added = stringResource(R.string.favorite_trip_added)
    val removed = stringResource(R.string.favorite_trip_removed)
    val refreshed = stringResource(R.string.detail_refreshed)
    val refreshGone = stringResource(R.string.detail_refresh_gone)
    val refreshFailed = stringResource(R.string.detail_refresh_failed)
    val noCalendar = stringResource(R.string.detail_calendar_none)
    val status = Delays.itineraryStatus(itinerary.legs)
    val legs = detailLegs(itinerary)
    // Comme le retard : un trajet passé n'annonce plus rien.
    val tight = if (past) emptyList() else Connections.tight(legs)
    val communes by viewModel.communes.collectAsStateWithLifecycle()
    val refreshing by viewModel.refreshing.collectAsStateWithLifecycle()
    val updatedAt by viewModel.updatedAt.collectAsStateWithLifecycle()
    val position by viewModel.position.collectAsStateWithLifecycle()
    val here = remember(position, legs) { position?.let { TripProgress.locate(legs, it) } }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    /** Rendez-vous proposés dans la fenêtre du calendrier ; nul : fenêtre fermée. */
    var calendarEvents by remember(itinerary.id) { mutableStateOf<List<CalendarEvent>?>(null) }
    var calendarSent by remember(itinerary.id) { mutableStateOf(emptySet<Int>()) }
    calendarEvents?.let { events ->
        CalendarDialog(
            events = events,
            sent = calendarSent,
            onAdd = { index ->
                if (TripExport.addToCalendar(context, events[index])) calendarSent = calendarSent + index else onMessage(noCalendar)
            },
            onDismiss = { calendarEvents = null },
        )
    }
    // Relu à chaque retour sur l'écran : The French Tchou a pu être installé ou retiré entre-temps.
    var hasTicketApp by remember { mutableStateOf(TicketApp.canOpen(context)) }
    LifecycleResumeEffect(Unit) {
        hasTicketApp = TicketApp.canOpen(context)
        onPauseOrDispose { }
    }
    // Le billet n'est proposé que dans un trajet favori, passé compris, et seulement pour les trains.
    val tickets = if (isFavorite && hasTicketApp) TicketLinks.forLegs(legs) else emptyMap()
    val noTicketApp = stringResource(R.string.detail_ticket_failed)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val fromName = request?.from?.name ?: legs.first().fromName
    val toName = request?.to?.name ?: legs.last().toName
    val walkSeconds = itinerary.legs.filter { it.kind == VehicleKind.WALK }.sumOf { it.durationSeconds }
    val summary = stringResource(
        R.string.joined_with_dot, durationText(itinerary.durationSeconds), transfersText(itinerary.transfers),
    )

    // La position n'est lue que tant que cet écran est affiché, et seulement autour des heures du trajet.
    LaunchedEffect(lifecycle, itinerary.id) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { viewModel.trackPosition() }
    }

    fun refresh() {
        scope.launch {
            onMessage(
                when (viewModel.refreshSelected()) {
                    RefreshOutcome.UPDATED -> refreshed
                    RefreshOutcome.GONE -> refreshGone
                    RefreshOutcome.FAILED -> refreshFailed
                },
            )
        }
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = stringResource(R.string.time_range, Formats.hourMinute(itinerary.start), Formats.hourMinute(itinerary.end)),
            subtitle = if (walkSeconds >= 60) {
                stringResource(R.string.joined_with_dot, summary, stringResource(R.string.detail_walk_total, durationText(walkSeconds)))
            } else {
                summary
            },
            onBack = onBack,
            subtitleBelow = true,
            // Le jour du trajet, avec les mêmes mots que sa carte à l'accueil.
            caption = tripDayText(itinerary.start, now),
            captionSpoken = tripDaySpoken(itinerary.start, now),
            actions = {
                // Même étoile que pour un arrêt : pleine si le trajet est en favori, en contour sinon.
                if (viewModel.canBeFavorite(itinerary)) {
                    FavoriteStarButton(
                        isFavorite = isFavorite,
                        onClick = {
                            when (viewModel.toggleFavorite(itinerary)) {
                                true -> onMessage(added)
                                false -> onMessage(removed)
                                null -> Unit
                            }
                        },
                    )
                }
                IconButton(
                    onClick = { TripExport.share(context, TripExport.shareText(context, itinerary, fromName, toName)) },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(AppIcons.Share, contentDescription = stringResource(R.string.detail_share))
                }
                IconButton(
                    onClick = {
                        val events = TripExport.calendarEvents(context, itinerary, fromName, toName)
                        // Un seul véhicule : l'agenda s'ouvre tout de suite. Plusieurs : on les propose un par un.
                        if (events.size == 1) {
                            if (!TripExport.addToCalendar(context, events.first())) onMessage(noCalendar)
                        } else {
                            calendarEvents = events
                        }
                    },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(AppIcons.Calendar, contentDescription = stringResource(R.string.detail_calendar_add))
                }
            },
        )
        RefreshBox(enabled = !past, refreshing = refreshing, onRefresh = ::refresh) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                SecondaryButton(stringResource(R.string.detail_see_map), onClick = onMap, modifier = Modifier.fillMaxWidth(), icon = AppIcons.Map)

                // Favori que le serveur ne propose plus : les heures affichées sont celles qui étaient enregistrées.
                if (saved?.gone == true && !past) AlertBox(stringResource(R.string.favorites_trip_gone))

                // Un trajet passé n'a plus d'état en direct : le dernier retard connu n'est pas annoncé au présent.
                if (!past) when (status.kind) {
                    StatusKind.LATE -> {
                        val lateIndex = itinerary.legs.indexOfFirst { it.line == status.line && it.status?.kind == StatusKind.LATE }
                        val nextVehicle = itinerary.legs.drop(lateIndex + 1).firstOrNull { it.isTransit }
                        // « Reste possible » ne doit pas contredire une correspondance compromise juste après.
                        val hasNext = nextVehicle != null && tight.none { it.compromised && legs[it.legIndex] == nextVehicle }
                        val base = stringResource(R.string.detail_alert_late, lineName(status.line), status.delayMinutes)
                        AlertBox(if (hasNext) base + " " + stringResource(R.string.detail_alert_connection_ok) else base)
                    }
                    StatusKind.CANCELLED -> AlertBox(
                        stringResource(
                            cancelledRes(status.line, R.string.detail_alert_cancelled, R.string.detail_alert_cancelled_feminine),
                            lineName(status.line),
                        ),
                    )
                    else -> Unit
                }
                tight.forEach {
                    AlertBox(
                        if (it.compromised) stringResource(R.string.detail_alert_connection_compromised, it.stopName)
                        else stringResource(R.string.detail_alert_connection_short, it.stopName, it.minutes),
                    )
                }
                itinerary.legs.flatMap { it.alerts }.distinct().take(3).forEach { AlertBox(it) }

                TripTimeline(
                    legs, communes, here,
                    tight = tight,
                    next = nextDepartures,
                    onLoadNext = if (past) null else viewModel::loadNextDepartures,
                    onPickNext = { index, departure ->
                        leaving = true
                        onSearchAgain()
                        viewModel.searchFromLeg(index, departure)
                    },
                    tickets = tickets,
                    onTicket = { link -> if (!TicketApp.open(context, link)) onMessage(noTicketApp) },
                )

                if (past) {
                    Text(
                        stringResource(R.string.detail_trip_past, Formats.hourMinute(updatedAt)),
                        style = MaterialTheme.typography.bodySmall,
                        color = Kit.couleurs.texteSecondaire,
                    )
                } else {
                    if (updatedAt > 0) {
                        Text(
                            stringResource(R.string.detail_updated_pull, Formats.hourMinute(updatedAt)),
                            style = MaterialTheme.typography.bodySmall,
                            color = Kit.couleurs.texteSecondaire,
                        )
                    }

                    // Le tirer vers le bas a toujours son bouton, pour qui ne peut pas faire ce geste.
                    SecondaryButton(
                        stringResource(R.string.detail_refresh),
                        onClick = ::refresh,
                        icon = AppIcons.Refresh,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                }
            }
        }
    }
}

/** Le contenu, qu'on tire vers le bas pour le mettre à jour ; sans ce geste quand [enabled] est faux. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RefreshBox(enabled: Boolean, refreshing: Boolean, onRefresh: () -> Unit, content: @Composable () -> Unit) {
    if (enabled) {
        PullToRefreshBox(isRefreshing = refreshing, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) { content() }
    } else {
        Box(Modifier.fillMaxSize()) { content() }
    }
}

/** « Tu es ici, après Prades », « Tu es ici, à Prades » ou « Tu es ici » pendant une marche. */
@Composable
fun hereText(here: TripPosition, leg: Leg): String = when {
    here.atStop != null -> stringResource(R.string.here_at, here.atStop)
    leg.isTransit && here.afterStop != null -> stringResource(R.string.here_after, here.afterStop)
    else -> stringResource(R.string.here)
}

/** La frise du trajet : une étape après l'autre, puis l'arrivée. [here] : où se trouve l'utilisateur, s'il est sur le trajet. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TripTimeline(
    legs: List<Leg>,
    communes: Map<String, String>,
    here: TripPosition?,
    /** Correspondances serrées, à signaler sur l'étape où l'on monte. */
    tight: List<TightConnection> = emptyList(),
    /** Départs suivants déjà demandés, par rang d'étape. */
    next: Map<Int, NextState> = emptyMap(),
    /** Demande les départs suivants d'une étape ; nul : la ligne « Départs » n'est pas affichée. */
    onLoadNext: ((Int) -> Unit)? = null,
    /** Un départ suivant a été touché : chercher la suite depuis cet arrêt. */
    onPickNext: (Int, NextDeparture) -> Unit = { _, _ -> },
    /** Liens vers le billet, par rang d'étape (voir [TicketLinks.forLegs]) ; vide : aucun bouton. */
    tickets: Map<Int, String> = emptyMap(),
    onTicket: (String) -> Unit = {},
) {
    Column(Modifier.padding(horizontal = 4.dp)) {
        legs.forEachIndexed { index, leg ->
            TimelineStep(
                leg = leg,
                previous = legs.getOrNull(index - 1),
                first = index == 0,
                connection = tight.firstOrNull { it.legIndex == index },
                commune = communes[Formats.pointKey(leg.from)],
                here = here?.takeIf { it.legIndex == index },
                departures = if (onLoadNext != null && leg.isTransit && leg.fromStopId != null && leg.toStopId != null) {
                    {
                        DeparturesLine(
                            leg = leg,
                            state = next[index],
                            misses = { NextDepartures.missesNext(legs, index, it) },
                            onLoad = { onLoadNext(index) },
                            onPick = { onPickNext(index, it) },
                        )
                    }
                } else {
                    null
                },
                onTicket = tickets[index]?.let { link -> { onTicket(link) } },
            )
        }
        val last = legs.last()
        val late = last.end - last.scheduledEnd >= 60
        TimelineRow(
            time = Formats.hourMinute(last.end),
            timeColor = if (late) Kit.couleurs.erreur else Kit.couleurs.texte,
            endpoint = true,
            railKind = null,
        ) {
            StopLine(last.toName, communes[Formats.pointKey(last.to)], last.toTrack?.let { trackText(last.kind, it) })
            Text(
                if (late) stringResource(R.string.detail_arrival_planned, Formats.hourMinute(last.scheduledEnd))
                else stringResource(R.string.detail_arrival),
                style = MaterialTheme.typography.bodyMedium,
                color = Kit.couleurs.texteSecondaire,
            )
        }
    }
}

/** Nom de l'arrêt et, quand elle est connue, sa voie ou son quai dans une étiquette. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StopLine(name: String, commune: String?, track: String?) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        StopName(name, commune)
        if (track != null) OutlineChip(track)
    }
}

/** Ligne « Tu es ici » : un repère rond, puis la phrase. Le texte dit tout : la couleur n'est qu'un plus. */
@Composable
private fun HereLabel(text: String) {
    Row(
        Modifier.semantics(mergeDescendants = true) { },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(AppIcons.Target, contentDescription = null, tint = Kit.couleurs.texte, modifier = Modifier.size(18.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
    }
}

/** Pastille d'une étape : le triangle et la phrase, sur le fond doux de l'accent. */
@Composable
private fun ConnectionPill(text: String) {
    val c = Kit.couleurs
    Row(
        Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(c.accentDoux)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .semantics(mergeDescendants = true) { },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(AppIcons.Warning, contentDescription = null, tint = c.texte, modifier = Modifier.size(18.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, color = c.texte)
    }
}

/** Repère de position sur le trait : un halo, un disque de la couleur d'accent, un cercle sombre. */
private fun DrawScope.hereDot(center: Offset, accent: Color, ring: Color) {
    drawCircle(accent.copy(alpha = 0.35f), radius = 13.dp.toPx(), center = center)
    drawCircle(accent, radius = 8.dp.toPx(), center = center)
    drawCircle(ring, radius = 8.dp.toPx(), center = center, style = Stroke(width = 2.5.dp.toPx()))
}

@Composable
private fun TimelineStep(
    leg: Leg,
    previous: Leg?,
    first: Boolean,
    commune: String?,
    here: TripPosition? = null,
    departures: (@Composable () -> Unit)? = null,
    connection: TightConnection? = null,
    /** Ouvre le billet de ce train ; nul : pas de bouton. */
    onTicket: (() -> Unit)? = null,
) {
    val c = Kit.couleurs
    val status = leg.status
    val late = status?.kind == StatusKind.LATE || status?.kind == StatusKind.CANCELLED
    var stopsOpen by rememberSaveable(leg.start, leg.fromName) { mutableStateOf(false) }
    val showStops = stopsOpen && leg.intermediateStops.isNotEmpty()
    TimelineRow(
        time = Formats.hourMinute(leg.start),
        timeColor = if (late) c.erreur else c.texte,
        endpoint = first,
        railKind = leg.kind,
        joinBelow = showStops,
        // Arrêts dépliés : le repère est placé entre les arrêts, plus bas.
        hereFraction = if (showStops) null else here?.fraction,
    ) {
        StopLine(leg.fromName, commune, leg.fromTrack?.let { trackText(leg.kind, it) })
        if (previous != null) {
            val waitMinutes = ((leg.start - previous.end) / 60).toInt()
            val arrival = if (waitMinutes >= 1) {
                stringResource(R.string.detail_arrival_wait, Formats.hourMinute(previous.end), waitMinutes)
            } else {
                stringResource(R.string.detail_arrival_at, Formats.hourMinute(previous.end))
            }
            val arrivalTrack = previous.toTrack
            Text(
                if (arrivalTrack == null) arrival
                else stringResource(R.string.joined_with_dot, arrival, trackText(previous.kind, arrivalTrack)),
                style = MaterialTheme.typography.bodyMedium,
                color = c.texteSecondaire,
            )
        }
        if (connection != null) {
            ConnectionPill(
                if (connection.compromised) stringResource(R.string.connection_compromised)
                else stringResource(R.string.detail_connection_short, connection.minutes),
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
        val number = leg.trainNumber?.let { stringResource(R.string.detail_train_number, it) }
        if (leg.isTransit && (number != null || network.isNotBlank())) {
            Text(
                when {
                    number == null -> stringResource(R.string.joined_with_dot, kindName(leg.kind), network)
                    network.isBlank() -> number
                    else -> stringResource(R.string.joined_with_dot, number, network)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = c.texteSecondaire,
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
        departures?.invoke()
        if (onTicket != null) {
            SecondaryButton(
                stringResource(R.string.detail_ticket),
                onClick = onTicket,
                modifier = Modifier.fillMaxWidth(),
                icon = AppIcons.Ticket,
            )
        }
        if (here != null && !showStops) HereLabel(hereText(here, leg))
        if (leg.intermediateStops.isNotEmpty()) {
            StopsToggle(count = leg.intermediateStops.size, open = stopsOpen, onToggle = { stopsOpen = !stopsOpen })
        }
    }
    if (showStops) {
        // Le repère vient après le dernier arrêt dépassé ; avant le premier si aucun ne l'est encore.
        val hereAfter = here?.let { h -> leg.intermediateStops.indexOfLast { it.name == h.afterStop } }
        if (here != null && hereAfter == -1) HereRow(hereText(here, leg))
        leg.intermediateStops.forEachIndexed { index, stop ->
            StopPassRow(stop)
            if (here != null && hereAfter == index) HereRow(hereText(here, leg))
        }
        // Fin du trait jusqu'à l'étape suivante.
        Row(Modifier.height(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Spacer(Modifier.width(detailTimeWidth()))
            Box(Modifier.width(26.dp).fillMaxHeight().padding(bottom = 2.dp).drawBehind { transitRail(c.texte) })
        }
    }
}

/** Colonne des heures du détail, la même pour chaque ligne de la frise : mesurée sur la plus grande des heures. */
@Composable
private fun detailTimeWidth() = timeColumnWidth(MaterialTheme.typography.titleMedium)

/** Trait plein d'une étape en transport, sur toute la hauteur de la case. */
private fun DrawScope.transitRail(color: Color) {
    val x = size.width / 2
    drawLine(color, Offset(x, 0f), Offset(x, size.height), strokeWidth = 6.dp.toPx())
}

/** Un arrêt traversé : un point sur le trait, son heure à gauche, son nom à droite. */
@Composable
private fun StopPassRow(stop: StopPass) {
    val c = Kit.couleurs
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min).semantics(mergeDescendants = true) { },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            Formats.hourMinute(stop.time),
            style = MaterialTheme.typography.bodyMedium,
            color = c.texteSecondaire,
            modifier = Modifier.width(detailTimeWidth()),
        )
        Box(
            Modifier.width(26.dp).fillMaxHeight().drawBehind {
                transitRail(c.texte)
                drawCircle(c.fond, radius = 4.dp.toPx())
                drawCircle(c.texte, radius = 4.dp.toPx(), style = Stroke(width = 2.dp.toPx()))
            },
        )
        Text(
            stop.name,
            style = MaterialTheme.typography.bodyMedium,
            color = c.texteSecondaire,
            modifier = Modifier.weight(1f).padding(vertical = 4.dp),
        )
    }
}

/** « Tu es ici » entre deux arrêts traversés : le repère sur le trait, la phrase à droite. */
@Composable
private fun HereRow(text: String) {
    val c = Kit.couleurs
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.width(detailTimeWidth()))
        Box(
            Modifier.width(26.dp).fillMaxHeight().drawBehind {
                transitRail(c.texte)
                hereDot(center, c.accent, c.texte)
            },
        )
        Box(Modifier.weight(1f).padding(vertical = 8.dp)) { HereLabel(text) }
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
            withStyle(SpanStyle(color = Kit.couleurs.texteSecondaire, fontWeight = FontWeight.Normal)) { append(suffix) }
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
            if (open) AppIcons.ChevronUp else AppIcons.ChevronDown,
            contentDescription = null,
            tint = Kit.couleurs.texte,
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
    /** Part du trait déjà parcourue par l'utilisateur, s'il se trouve sur cette étape. */
    hereFraction: Float? = null,
    content: @Composable () -> Unit,
) {
    val c = Kit.couleurs
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(time, style = MaterialTheme.typography.titleMedium, color = timeColor, modifier = Modifier.width(detailTimeWidth()))
        Column(Modifier.width(26.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .padding(top = 5.dp)
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(if (endpoint) c.accent else c.fond)
                    .border(2.dp, c.texte, CircleShape),
            )
            if (railKind != null) {
                val transit = railKind != VehicleKind.WALK && railKind != VehicleKind.BIKE
                val railColor = if (transit) c.texte else c.texteAttenue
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
                            if (hereFraction != null) {
                                // Sous le pictogramme du mode, et jamais au-delà du bas du trait.
                                val top = minOf(54.dp.toPx(), size.height - 10.dp.toPx())
                                val y = (size.height * hereFraction).coerceIn(top, maxOf(top, size.height - 10.dp.toPx()))
                                hereDot(Offset(x, y), c.accent, c.texte)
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
                            .background(c.fond)
                            .border(2.dp, c.texte, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(kindIcon(railKind), contentDescription = null, tint = c.texte, modifier = Modifier.size(16.dp))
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

/**
 * Un rendez-vous par véhicule, à ajouter un par un : « Ajouter » ouvre l'agenda sur un rendez-vous déjà rempli.
 * [sent] : ceux déjà confiés à l'agenda. L'app ne sait pas s'ils y ont été enregistrés, d'où « Ouvert dans l'agenda ».
 */
@Composable
fun CalendarDialog(events: List<CalendarEvent>, sent: Set<Int>, onAdd: (Int) -> Unit, onDismiss: () -> Unit) {
    val c = Kit.couleurs
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.fond,
        titleContentColor = c.texte,
        textContentColor = c.texte,
        title = {
            Text(
                stringResource(R.string.detail_calendar_add),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(stringResource(R.string.calendar_dialog_hint), style = MaterialTheme.typography.bodyMedium, color = c.texteSecondaire)
                events.forEachIndexed { index, event ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            stringResource(R.string.calendar_dialog_item, index + 1, event.title),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Text(
                            stringResource(R.string.time_range, Formats.hourMinute(event.start), Formats.hourMinute(event.end)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.texteSecondaire,
                        )
                        if (index in sent) {
                            // Déjà confié à l'agenda : une coche et des mots, et le bouton reste là pour recommencer.
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(AppIcons.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(stringResource(R.string.calendar_dialog_sent), style = MaterialTheme.typography.labelLarge)
                            }
                            UnderlinedLink(stringResource(R.string.calendar_dialog_again), AppIcons.Calendar, onClick = { onAdd(index) })
                        } else {
                            SecondaryButton(stringResource(R.string.calendar_dialog_add, index + 1), onClick = { onAdd(index) }, icon = AppIcons.Calendar)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_done), color = c.texte) }
        },
    )
}

/**
 * Ligne « Départs » d'une étape en transport : l'heure prévue, puis, à la demande seulement, les départs suivants de la
 * même ligne. Chaque heure se touche pour chercher la suite du trajet depuis cet arrêt.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DeparturesLine(
    leg: Leg,
    state: NextState?,
    misses: (NextDeparture) -> Boolean,
    onLoad: () -> Unit,
    onPick: (NextDeparture) -> Unit,
) {
    val c = Kit.couleurs
    val loaded = (state as? NextState.Loaded)?.departures
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.next_label),
                style = MaterialTheme.typography.bodyMedium,
                color = c.texteSecondaire,
                modifier = Modifier.heightIn(min = 48.dp).wrapContentHeight(),
            )
            TimeChip(Formats.hourMinute(leg.start), current = true, spoken = stringResource(R.string.next_planned, Formats.hourMinute(leg.start)))
            when (state) {
                null, NextState.Failed -> TimeChip(
                    stringResource(R.string.next_more),
                    dashed = true,
                    trailing = AppIcons.ChevronDown,
                    spoken = stringResource(R.string.next_more_spoken),
                    onClick = onLoad,
                )
                NextState.Loading -> Text(
                    stringResource(R.string.loading_search),
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.texteSecondaire,
                    modifier = Modifier.heightIn(min = 48.dp).wrapContentHeight(),
                )
                is NextState.Loaded -> state.departures.forEach { departure ->
                    val time = Formats.hourMinute(departure.start)
                    val cancelled = departure.status.kind == StatusKind.CANCELLED
                    val live = departure.status.kind == StatusKind.ON_TIME || departure.status.kind == StatusKind.LATE
                    val missed = misses(departure)
                    val spoken = commaList(
                        listOfNotNull(
                            time,
                            stringResource(
                                when {
                                    cancelled -> R.string.status_cancelled
                                    live -> R.string.next_live
                                    else -> R.string.status_theoretical
                                },
                            ),
                            if (missed && !cancelled) stringResource(R.string.next_missed_spoken) else null,
                        ),
                    )
                    TimeChip(
                        if (cancelled) stringResource(R.string.next_cancelled, time) else time,
                        leading = if (live) AppIcons.Live else null,
                        trailing = if (missed && !cancelled) AppIcons.Warning else null,
                        spoken = spoken,
                        // Un départ supprimé ne mène nulle part : il ne se touche pas.
                        onClick = if (cancelled) null else ({ onPick(departure) }),
                    )
                }
            }
        }
        if (state == NextState.Failed) NextNote(stringResource(R.string.next_failed))
        if (loaded != null) {
            if (loaded.isEmpty()) NextNote(stringResource(R.string.next_none))
            loaded.filter { it.status.kind != StatusKind.CANCELLED && misses(it) }.forEach { departure ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(AppIcons.Warning, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(
                        stringResource(R.string.next_missed, Formats.hourMinute(departure.start)),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
            if (loaded.any { it.status.kind == StatusKind.ON_TIME || it.status.kind == StatusKind.LATE }) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(AppIcons.Live, contentDescription = null, modifier = Modifier.size(14.dp), tint = c.texteSecondaire)
                    NextNote(stringResource(R.string.next_live_legend))
                }
            }
            if (loaded.any { it.status.kind != StatusKind.CANCELLED }) NextNote(stringResource(R.string.next_pick_hint))
        }
    }
}

@Composable
private fun NextNote(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = Kit.couleurs.texteSecondaire)
}

/**
 * Petite pastille d'heure. Le dessin reste compact, mais la zone tactile fait 48 de haut.
 * [current] : l'heure du trajet, sur fond gris ; [dashed] : une action, bordée de pointillés.
 */
@Composable
private fun TimeChip(
    text: String,
    spoken: String,
    current: Boolean = false,
    dashed: Boolean = false,
    leading: ImageVector? = null,
    trailing: ImageVector? = null,
    onClick: (() -> Unit)? = null,
) {
    val c = Kit.couleurs
    val shape = RoundedCornerShape(50)
    Box(
        Modifier
            .heightIn(min = 48.dp)
            .then(if (onClick != null) Modifier.clip(shape).clickable(role = Role.Button, onClick = onClick) else Modifier)
            .semantics(mergeDescendants = true) { contentDescription = spoken },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .then(
                    when {
                        current -> Modifier.background(c.carte, shape)
                        dashed -> Modifier.drawBehind {
                            drawRoundRect(
                                color = c.texteAttenue,
                                cornerRadius = CornerRadius(size.height / 2),
                                style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))),
                            )
                        }
                        else -> Modifier.border(1.5.dp, c.texteAttenue, shape)
                    },
                )
                .padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (leading != null) Icon(leading, contentDescription = null, modifier = Modifier.size(14.dp))
            Text(
                text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (dashed) FontWeight.Normal else FontWeight.Bold,
                color = c.texte,
            )
            if (trailing != null) Icon(trailing, contentDescription = null, modifier = Modifier.size(16.dp))
        }
    }
}
