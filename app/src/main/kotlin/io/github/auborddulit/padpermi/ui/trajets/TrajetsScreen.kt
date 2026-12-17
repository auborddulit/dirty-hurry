// Padpermi — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.padpermi.ui.trajets

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Alignment
import io.github.auborddulit.padpermi.model.TripLabels
import io.github.auborddulit.padpermi.ui.components.SecondaryButton
import io.github.auborddulit.padpermi.ui.components.TonalButton
import io.github.auborddulit.padpermi.ui.components.preferenceLabelRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.auborddulit.padpermi.R
import io.github.auborddulit.padpermi.model.Formats
import io.github.auborddulit.padpermi.motis.ErrorCause
import io.github.auborddulit.padpermi.ui.components.errorText
import io.github.auborddulit.padpermi.ui.components.EmptyState
import io.github.auborddulit.padpermi.ui.components.ErrorState
import io.github.auborddulit.padpermi.ui.components.LoadingList
import io.github.auborddulit.padpermi.ui.components.PadIcons
import io.github.auborddulit.padpermi.ui.components.ScreenHeader
import io.github.auborddulit.padpermi.ui.components.TripCard
import io.github.auborddulit.padpermi.ui.components.TripCardPlaceholders
import io.github.auborddulit.padpermi.ui.components.UnderlinedLink
import io.github.auborddulit.padpermi.ui.components.dayText
import io.github.auborddulit.padpermi.ui.components.loadingFade
import io.github.auborddulit.padpermi.ui.itineraire.ResultsState
import io.github.auborddulit.padpermi.ui.itineraire.TripSearchViewModel
import io.github.auborddulit.padpermi.ui.theme.Pad

@Composable
fun TrajetsScreen(viewModel: TripSearchViewModel, onBack: () -> Unit, onOpen: () -> Unit, onEdit: () -> Unit) {
    val results by viewModel.results.collectAsStateWithLifecycle()
    val request by viewModel.request.collectAsStateWithLifecycle()
    val form by viewModel.form.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    if (results == ResultsState.Idle) {
        // L'app a été relancée par Android : la recherche n'est plus en mémoire, on revient au formulaire.
        LaunchedEffect(Unit) { onEdit() }
        return
    }
    val now = remember(results) { System.currentTimeMillis() / 1000 }
    val c = Pad.colors

    val title = stringResource(
        R.string.route_from_to,
        request?.from?.name ?: form.fromText,
        request?.to?.name ?: form.toText,
    )
    val subtitle = request?.let {
        val time = stringResource(
            if (it.arriveBy) R.string.results_arrive_before else R.string.results_depart_after,
            dayText(it.time, now),
            Formats.hourMinute(it.time),
        )
        val via = it.via
        if (via == null) time else stringResource(R.string.joined_with_dot, time, stringResource(R.string.results_via, via.name))
    }
    val returnButton: @Composable () -> Unit = {
        Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
            SecondaryButton(stringResource(R.string.results_return), onClick = viewModel::searchReturn, icon = PadIcons.Swap)
        }
    }

    Column(Modifier.fillMaxSize()) {
        // Le bandeau rouvre le formulaire, déjà rempli avec cette recherche.
        ScreenHeader(title, subtitle, onBack, onEdit = onEdit, editLabel = stringResource(R.string.results_edit))
        AnimatedContent(
            targetState = results,
            // Une page de résultats en plus ne doit pas rejouer le fondu : seul le passage attente → contenu l'anime.
            contentKey = {
                if (it is ResultsState.Loaded || it is ResultsState.Failed || it is ResultsState.NoPosition) it::class
                else ResultsState.Loading::class
            },
            transitionSpec = { loadingFade() },
            label = "trajets",
            modifier = Modifier.fillMaxSize(),
        ) { state ->
            when (state) {
                ResultsState.Idle, ResultsState.Loading -> LoadingList(stringResource(R.string.loading_search)) {
                    TripCardPlaceholders()
                }
                // Les deux messages défilent : en paysage ou à grande police, le bouton reste atteignable.
                is ResultsState.Failed -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    ErrorState(cause = state.cause, onRetry = viewModel::search, onEdit = onEdit)
                }
                ResultsState.NoPosition -> Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    EmptyState(stringResource(R.string.results_no_position))
                    TonalButton(stringResource(R.string.action_retry), onClick = viewModel::search)
                }
                is ResultsState.Loaded -> LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (state.itineraries.isEmpty()) {
                        item { EmptyState(stringResource(R.string.results_empty)) }
                        if (request != null) item { returnButton() }
                    } else {
                        val labels = TripLabels.labels(state.itineraries)
                        val preferred = TripLabels.preferred(state.itineraries, settings.preference)
                        if (state.longWalk) {
                            item {
                                Text(
                                    stringResource(R.string.results_long_walk),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Pad.colors.onSurfaceVariant,
                                    modifier = Modifier.padding(bottom = 4.dp),
                                )
                            }
                        }
                        if (state.previousCursor != null) {
                            item {
                                UnderlinedLink(
                                    stringResource(if (state.loadingEarlier) R.string.loading_search else R.string.results_earlier),
                                    PadIcons.ArrowUp,
                                    onClick = { viewModel.loadMore(earlier = true) },
                                    enabled = !state.loadingEarlier,
                                )
                            }
                        }
                        itemsIndexed(state.itineraries, key = { _, it -> it.id }) { _, itinerary ->
                            TripCard(
                                itinerary = itinerary,
                                // Le trajet mis en avant est celui qui répond le mieux à la préférence choisie.
                                highlighted = itinerary.id == preferred,
                                labels = labels[itinerary.id].orEmpty().map { stringResource(preferenceLabelRes(it)) },
                                now = now,
                                onClick = {
                                    viewModel.select(itinerary)
                                    onOpen()
                                },
                            )
                        }
                        if (state.nextCursor != null) {
                            item {
                                UnderlinedLink(
                                    stringResource(if (state.loadingLater) R.string.loading_search else R.string.results_later),
                                    PadIcons.ArrowDown,
                                    onClick = { viewModel.loadMore(earlier = false) },
                                    enabled = !state.loadingLater,
                                )
                            }
                        }
                        item { returnButton() }
                        val pageError = state.pageError
                        if (pageError != null) {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        errorText(pageError.cause),
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                    )
                                    if (pageError.cause != ErrorCause.NO_TIMETABLE) {
                                        TonalButton(
                                            stringResource(R.string.action_retry),
                                            onClick = { viewModel.loadMore(earlier = pageError.earlier) },
                                        )
                                    }
                                }
                            }
                        }
                        item {
                            Text(
                                stringResource(R.string.results_no_car),
                                style = MaterialTheme.typography.bodySmall,
                                color = c.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
