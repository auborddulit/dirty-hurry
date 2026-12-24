// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.ui.departs

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.auborddulit.dirtyhurry.data.Store
import io.github.auborddulit.dirtyhurry.location.Locator
import io.github.auborddulit.dirtyhurry.model.Formats
import io.github.auborddulit.dirtyhurry.model.GeoPoint
import io.github.auborddulit.dirtyhurry.model.NearbyStop
import io.github.auborddulit.dirtyhurry.model.Place
import io.github.auborddulit.dirtyhurry.motis.MotisClient
import io.github.auborddulit.dirtyhurry.motis.ErrorCause
import io.github.auborddulit.dirtyhurry.motis.MotisException
import io.github.auborddulit.dirtyhurry.motis.errorCause
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface NearbyState {
    /** La position n'a jamais été demandée : on explique avant de demander. */
    data object NeedsPermission : NearbyState
    data object Denied : NearbyState
    data object LocationOff : NearbyState
    data object Locating : NearbyState
    data object NoPosition : NearbyState
    data class Failed(val cause: ErrorCause) : NearbyState
    data class Loaded(val position: GeoPoint, val stops: List<NearbyStop>, val selectedKey: String?) : NearbyState
}

data class StopSearch(
    val query: String = "",
    val loading: Boolean = false,
    val places: List<Place> = emptyList(),
    val failed: Boolean = false,
    val cause: ErrorCause = ErrorCause.SERVER,
)

/** Arrêts autour de moi et recherche d'un arrêt par son nom. Partagé avec la carte des arrêts proches. */
class NearbyViewModel(private val store: Store, private val motis: MotisClient) : ViewModel() {
    private val _nearby = MutableStateFlow<NearbyState>(NearbyState.NeedsPermission)
    val nearby: StateFlow<NearbyState> = _nearby.asStateFlow()

    private val _search = MutableStateFlow(StopSearch())
    val search: StateFlow<StopSearch> = _search.asStateFlow()

    private var searchJob: Job? = null
    private var nearbyJob: Job? = null

    fun onQuery(query: String) {
        searchJob?.cancel()
        if (query.trim().length < 2) {
            _search.value = StopSearch(query)
            return
        }
        _search.update { it.copy(query = query, loading = true, failed = false) }
        searchJob = viewModelScope.launch {
            delay(350)
            _search.value = try {
                StopSearch(query, places = motis.searchPlaces(query.trim(), stopsOnly = true))
            } catch (e: MotisException) {
                StopSearch(query, failed = true, cause = e.errorCause)
            }
        }
    }

    /** À l'ouverture de l'écran : ne demande rien, regarde seulement où on en est. */
    fun onOpen(context: Context) {
        when {
            Locator.hasPermission(context) -> if (_nearby.value !is NearbyState.Loaded) load(context)
            store.settings.value.locationAsked -> _nearby.value = NearbyState.Denied
            else -> _nearby.value = NearbyState.NeedsPermission
        }
    }

    fun onPermissionResult(context: Context, granted: Boolean) {
        store.updateSettings { it.copy(locationAsked = true) }
        if (granted) load(context) else _nearby.value = NearbyState.Denied
    }

    /** La position n'est envoyée au serveur qu'ici, à l'ouverture de « Autour de moi ». */
    fun load(context: Context) {
        val appContext = context.applicationContext
        nearbyJob?.cancel()
        if (!Locator.isEnabled(appContext)) {
            _nearby.value = NearbyState.LocationOff
            return
        }
        _nearby.value = NearbyState.Locating
        nearbyJob = viewModelScope.launch {
            val position = Locator.current(appContext)
            if (position == null) {
                _nearby.value = NearbyState.NoPosition
                return@launch
            }
            try {
                var places = motis.stopsAround(position, NEAR_SPAN)
                if (places.size < 3) places = motis.stopsAround(position, WIDE_SPAN)
                val stops = places
                    .map { NearbyStop(it, Formats.distanceMeters(position, GeoPoint(it.lat, it.lon))) }
                    .sortedBy { it.distanceMeters }
                    .take(MAX_STOPS)
                _nearby.value = NearbyState.Loaded(position, stops, stops.firstOrNull()?.place?.key)
                loadLines(stops)
            } catch (e: MotisException) {
                _nearby.value = NearbyState.Failed(e.errorCause)
            }
        }
    }

    /** Les lignes de chaque arrêt arrivent après coup, pour les plus proches seulement. */
    private suspend fun loadLines(stops: List<NearbyStop>) = coroutineScope {
        val lines = stops.take(STOPS_WITH_LINES).map { stop ->
            async {
                val id = stop.place.id ?: return@async null
                runCatching { stop.place.key to motis.stopLines(id) }.getOrNull()
            }
        }.awaitAll().filterNotNull().toMap()
        _nearby.update { state ->
            if (state is NearbyState.Loaded) {
                state.copy(stops = state.stops.map { it.copy(lines = lines[it.place.key] ?: it.lines) })
            } else {
                state
            }
        }
    }

    fun select(key: String) = _nearby.update { if (it is NearbyState.Loaded) it.copy(selectedKey = key) else it }

    private companion object {
        const val NEAR_SPAN = 0.009
        const val WIDE_SPAN = 0.03
        const val MAX_STOPS = 12
        const val STOPS_WITH_LINES = 6
    }
}
