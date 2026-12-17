// Padpermi — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.padpermi.ui.arret

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import io.github.auborddulit.padpermi.R
import io.github.auborddulit.padpermi.data.Store
import io.github.auborddulit.padpermi.model.Formats
import io.github.auborddulit.padpermi.model.Place
import io.github.auborddulit.padpermi.model.StopBoard
import io.github.auborddulit.padpermi.motis.MotisClient
import io.github.auborddulit.padpermi.motis.ErrorCause
import io.github.auborddulit.padpermi.motis.MotisException
import io.github.auborddulit.padpermi.motis.errorCause
import io.github.auborddulit.padpermi.ui.components.AlertBox
import io.github.auborddulit.padpermi.ui.components.CheckChip
import io.github.auborddulit.padpermi.ui.components.DepartureRow
import io.github.auborddulit.padpermi.ui.components.rememberNowSeconds
import io.github.auborddulit.padpermi.ui.components.DepartureRowPlaceholders
import io.github.auborddulit.padpermi.ui.components.EmptyState
import io.github.auborddulit.padpermi.ui.components.ErrorState
import io.github.auborddulit.padpermi.ui.components.LoadingList
import io.github.auborddulit.padpermi.ui.components.PadIcons
import io.github.auborddulit.padpermi.ui.components.loadingFade
import io.github.auborddulit.padpermi.ui.favoris.REFRESH_MILLIS
import io.github.auborddulit.padpermi.ui.theme.Pad
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val PHASE_LOADING = 0
private const val PHASE_ERROR = 1
private const val PHASE_LOADED = 2

data class StopState(
    val board: StopBoard? = null,
    val updatedAt: Long = 0,
    val loading: Boolean = true,
    val failed: Boolean = false,
    val cause: ErrorCause = ErrorCause.SERVER,
    /** Null : toutes les lignes. */
    val selectedLine: String? = null,
)

class StopViewModel(val stop: Place, private val store: Store, private val motis: MotisClient) : ViewModel() {
    private val _state = MutableStateFlow(StopState())
    val state: StateFlow<StopState> = _state.asStateFlow()
    val favoriteStops = store.favoriteStops

    suspend fun refresh() {
        val id = stop.id ?: return
        try {
            val board = motis.departures(id, stop.name)
            _state.update {
                it.copy(board = board, updatedAt = System.currentTimeMillis() / 1000, loading = false, failed = false)
            }
        } catch (e: MotisException) {
            _state.update { it.copy(loading = false, failed = true, cause = e.errorCause) }
        }
    }

    fun selectLine(line: String?) = _state.update { it.copy(selectedLine = line) }

    fun toggleFavorite(): Boolean = store.toggleFavoriteStop(stop.copy(name = _state.value.board?.stopName ?: stop.name))
}

@Composable
fun ArretScreen(viewModel: StopViewModel, onBack: () -> Unit, onMessage: (String) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val favorites by viewModel.favoriteStops.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    val now = rememberNowSeconds()
    val c = Pad.colors
    val isFavorite = favorites.any { it.key == viewModel.stop.key }
    val added = stringResource(R.string.favorite_stop_added)
    val removed = stringResource(R.string.favorite_stop_removed)

    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                viewModel.refresh()
                delay(REFRESH_MILLIS)
            }
        }
    }

    val board = state.board
    val lines = board?.departures?.map { it.line.label }?.filter { it.isNotBlank() }?.distinct().orEmpty()
    val shown = board?.departures.orEmpty().filter { state.selectedLine == null || it.line.label == state.selectedLine }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(PadIcons.Back, contentDescription = stringResource(R.string.action_back))
                }
                IconButton(
                    onClick = { onMessage(if (viewModel.toggleFavorite()) added else removed) },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        PadIcons.Star,
                        contentDescription = stringResource(if (isFavorite) R.string.favorite_remove else R.string.favorite_add),
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (isFavorite) c.accentContainer else Color.Transparent)
                            .padding(8.dp),
                    )
                }
            }
            Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    board?.stopName ?: viewModel.stop.name,
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.semantics { heading() },
                )
                val subtitle = when {
                    state.updatedAt > 0 && state.failed -> stringResource(
                        if (state.cause == ErrorCause.OFFLINE) R.string.stop_offline_updated else R.string.stop_error_updated,
                        Formats.hourMinute(state.updatedAt),
                    )
                    state.updatedAt > 0 -> stringResource(R.string.updated_at, Formats.hourMinute(state.updatedAt))
                    else -> null
                }
                if (subtitle != null) {
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                }
                if (isFavorite) {
                    Text(stringResource(R.string.favorite_in), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                }
            }
        }

        val current = when {
            board == null && state.loading -> PHASE_LOADING
            board == null -> PHASE_ERROR
            else -> PHASE_LOADED
        }
        AnimatedContent(
            targetState = current,
            transitionSpec = { loadingFade() },
            label = "departs",
            modifier = Modifier.fillMaxSize(),
        ) { phase ->
            when {
                phase == PHASE_LOADING -> LoadingList(stringResource(R.string.loading_departures)) {
                    DepartureRowPlaceholders()
                }
                // En paysage ou à grande police, l'en-tête prend de la place : le message défile pour garder « Réessayer ».
                phase == PHASE_ERROR || board == null -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    ErrorState(cause = state.cause, onRetry = { scope.launch { viewModel.refresh() } })
                }
                else -> LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                ) {
                    if (lines.size > 1) {
                        item {
                            Row(
                                Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CheckChip(
                                    stringResource(R.string.stop_all_lines),
                                    selected = state.selectedLine == null,
                                    onClick = { viewModel.selectLine(null) },
                                )
                                lines.forEach { line ->
                                    CheckChip(line, selected = state.selectedLine == line, onClick = { viewModel.selectLine(line) })
                                }
                            }
                        }
                    }
                    items(board.alerts.take(3)) { alert -> AlertBox(alert, Modifier.padding(bottom = 8.dp)) }
                    if (shown.isEmpty()) {
                        item { EmptyState(stringResource(R.string.stop_no_departures)) }
                    }
                    items(shown, key = { it.tripId + it.scheduledTime + it.line.label }) { departure -> DepartureRow(departure, now = now) }
                }
            }
        }
    }
}
