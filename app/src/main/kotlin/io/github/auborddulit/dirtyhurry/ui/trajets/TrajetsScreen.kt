// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.ui.trajets

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.auborddulit.kit.Kit
import io.github.auborddulit.dirtyhurry.R
import io.github.auborddulit.dirtyhurry.model.Formats
import io.github.auborddulit.dirtyhurry.model.TripLabels
import io.github.auborddulit.dirtyhurry.motis.ErrorCause
import io.github.auborddulit.dirtyhurry.ui.components.EmptyState
import io.github.auborddulit.dirtyhurry.ui.components.ErrorState
import io.github.auborddulit.dirtyhurry.ui.components.LoadingList
import io.github.auborddulit.dirtyhurry.ui.components.AppIcons
import io.github.auborddulit.dirtyhurry.ui.components.ScreenHeader
import io.github.auborddulit.dirtyhurry.ui.components.SecondaryButton
import io.github.auborddulit.dirtyhurry.ui.components.TonalButton
import io.github.auborddulit.dirtyhurry.ui.components.TripCard
import io.github.auborddulit.dirtyhurry.ui.components.TripCardPlaceholders
import io.github.auborddulit.dirtyhurry.ui.components.dayText
import io.github.auborddulit.dirtyhurry.ui.components.errorText
import io.github.auborddulit.dirtyhurry.ui.components.loadingFade
import io.github.auborddulit.dirtyhurry.ui.components.preferenceLabelRes
import io.github.auborddulit.dirtyhurry.ui.components.rememberNowSeconds
import io.github.auborddulit.dirtyhurry.ui.itineraire.PageError
import io.github.auborddulit.dirtyhurry.ui.itineraire.ResultsState
import io.github.auborddulit.dirtyhurry.ui.itineraire.TripSearchViewModel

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
    // Relue régulièrement : les « dans 12 min » des cartes restent justes tant que la liste est affichée.
    val now = rememberNowSeconds()
    val c = Kit.couleurs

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
            SecondaryButton(stringResource(R.string.results_return), onClick = viewModel::searchReturn, icon = AppIcons.Swap)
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
                        val labels = TripLabels.forCards(state.itineraries, settings.preference)
                        val preferred = TripLabels.preferred(state.itineraries, settings.preference)
                        val pageError = state.pageError
                        if (state.longWalk) {
                            item {
                                Text(
                                    stringResource(R.string.results_long_walk),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Kit.couleurs.texteSecondaire,
                                    modifier = Modifier.padding(bottom = 4.dp),
                                )
                            }
                        }
                        if (state.previousCursor != null) {
                            item(key = "earlier") {
                                PageButton(
                                    earlier = true,
                                    loading = state.loadingEarlier,
                                    error = pageError?.takeIf { it.earlier },
                                    onLoad = { viewModel.loadMore(earlier = true) },
                                )
                            }
                        }
                        itemsIndexed(state.itineraries, key = { _, it -> it.id }) { _, itinerary ->
                            TripCard(
                                itinerary = itinerary,
                                // Le trajet mis en avant est celui qui répond le mieux à la préférence choisie.
                                highlighted = itinerary.id == preferred,
                                labels = labels[itinerary.id].orEmpty().filter { !it.recommended }
                                    .map { stringResource(preferenceLabelRes(it.preference)) },
                                recommendedLabel = labels[itinerary.id].orEmpty().firstOrNull { it.recommended }
                                    ?.let { stringResource(preferenceLabelRes(it.preference)) },
                                now = now,
                                onClick = {
                                    viewModel.select(itinerary)
                                    onOpen()
                                },
                            )
                        }
                        if (state.nextCursor != null) {
                            item(key = "later") {
                                PageButton(
                                    earlier = false,
                                    loading = state.loadingLater,
                                    error = pageError?.takeIf { !it.earlier },
                                    onLoad = { viewModel.loadMore(earlier = false) },
                                )
                            }
                        }
                        item { returnButton() }
                        item {
                            Text(
                                stringResource(R.string.results_no_car),
                                style = MaterialTheme.typography.bodySmall,
                                color = c.texteSecondaire,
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

/**
 * « Trajets plus tôt » ou « Trajets plus tard » : un bouton à contour, centré. Si cette page n'a pas pu venir,
 * le message et « Réessayer » prennent sa place, près du geste.
 */
@Composable
private fun PageButton(earlier: Boolean, loading: Boolean, error: PageError?, onLoad: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (error != null && !loading) {
            Text(
                errorText(error.cause),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            // Pour une date hors des horaires, réessayer ne changerait rien.
            if (error.cause != ErrorCause.NO_TIMETABLE) {
                SecondaryButton(stringResource(R.string.action_retry), onClick = onLoad, icon = AppIcons.Refresh)
            }
        } else {
            SecondaryButton(
                stringResource(if (loading) R.string.loading_search else if (earlier) R.string.results_earlier else R.string.results_later),
                onClick = onLoad,
                icon = if (earlier) AppIcons.ArrowUp else AppIcons.ArrowDown,
                enabled = !loading,
            )
        }
    }
}
