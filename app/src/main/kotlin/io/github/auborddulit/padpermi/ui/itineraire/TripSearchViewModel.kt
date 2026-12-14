// Padpermi — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.padpermi.ui.itineraire

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.auborddulit.padpermi.ui.detail.detailLegs
import io.github.auborddulit.padpermi.data.FavoriteTrip
import io.github.auborddulit.padpermi.data.RecentSearch
import io.github.auborddulit.padpermi.data.Store
import io.github.auborddulit.padpermi.model.Formats
import io.github.auborddulit.padpermi.model.Itinerary
import io.github.auborddulit.padpermi.model.ModeFilter
import io.github.auborddulit.padpermi.model.Place
import io.github.auborddulit.padpermi.model.PlanRequest
import io.github.auborddulit.padpermi.motis.MotisClient
import io.github.auborddulit.padpermi.motis.MotisException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDateTime

enum class Field { FROM, TO }

data class SearchForm(
    val fromText: String = "",
    val from: Place? = null,
    val toText: String = "",
    val to: Place? = null,
    val arriveBy: Boolean = false,
    /** Heure choisie, à l'heure d'Occitanie. Null : maintenant. */
    val dateTime: LocalDateTime? = null,
    val modes: Set<ModeFilter> = ModeFilter.ALL_TRANSIT,
)

data class Suggestions(
    val field: Field? = null,
    val loading: Boolean = false,
    val places: List<Place> = emptyList(),
    val failed: Boolean = false,
)

sealed interface ResultsState {
    data object Idle : ResultsState
    data object Loading : ResultsState
    data class Failed(val offline: Boolean) : ResultsState
    data class Loaded(
        val itineraries: List<Itinerary>,
        val previousCursor: String?,
        val nextCursor: String?,
        /** Vrai si ces trajets ont été trouvés en acceptant une longue marche (adresse sans arrêt proche). */
        val longWalk: Boolean = false,
        val loadingEarlier: Boolean = false,
        val loadingLater: Boolean = false,
        val pageFailed: Boolean = false,
    ) : ResultsState
}

/** Recherche d'itinéraire, partagée par les écrans Recherche, Trajets proposés, Détail et Carte du trajet. */
class TripSearchViewModel(private val store: Store, private val motis: MotisClient) : ViewModel() {
    private val _form = MutableStateFlow(SearchForm(modes = ModeFilter.normalize(store.settings.value.modes)))
    val form: StateFlow<SearchForm> = _form.asStateFlow()

    private val _suggestions = MutableStateFlow(Suggestions())
    val suggestions: StateFlow<Suggestions> = _suggestions.asStateFlow()

    private val _results = MutableStateFlow<ResultsState>(ResultsState.Idle)
    val results: StateFlow<ResultsState> = _results.asStateFlow()

    private val _request = MutableStateFlow<PlanRequest?>(null)
    val request: StateFlow<PlanRequest?> = _request.asStateFlow()

    private val _selected = MutableStateFlow<Itinerary?>(null)
    val selected: StateFlow<Itinerary?> = _selected.asStateFlow()

    private val _communes = MutableStateFlow<Map<String, String>>(emptyMap())

    /** Communes des arrêts du trajet affiché, par clé de point (voir Formats.pointKey). */
    val communes: StateFlow<Map<String, String>> = _communes.asStateFlow()
    private var communeJob: Job? = null

    val recents = store.recents
    val favoriteTrips = store.favoriteTrips

    private var suggestionJob: Job? = null
    private var searchJob: Job? = null

    fun onText(field: Field, text: String) {
        _form.update {
            if (field == Field.FROM) it.copy(fromText = text, from = null) else it.copy(toText = text, to = null)
        }
        suggestionJob?.cancel()
        if (text.trim().length < 2) {
            _suggestions.value = Suggestions(field)
            return
        }
        _suggestions.update { Suggestions(field, loading = true, places = if (it.field == field) it.places else emptyList()) }
        suggestionJob = viewModelScope.launch {
            delay(350)
            _suggestions.value = try {
                Suggestions(field, places = motis.searchPlaces(text.trim(), stopsOnly = false))
            } catch (e: MotisException) {
                Suggestions(field, failed = true)
            }
        }
    }

    fun onFocus(field: Field?) {
        if (_suggestions.value.field != field) {
            suggestionJob?.cancel()
            _suggestions.value = Suggestions(field)
        }
    }

    fun pick(field: Field, place: Place) {
        suggestionJob?.cancel()
        _form.update {
            if (field == Field.FROM) it.copy(fromText = place.name, from = place) else it.copy(toText = place.name, to = place)
        }
        _suggestions.value = Suggestions()
    }

    fun swap() = _form.update {
        it.copy(fromText = it.toText, from = it.to, toText = it.fromText, to = it.from)
    }

    fun setArriveBy(arriveBy: Boolean) = _form.update { it.copy(arriveBy = arriveBy) }

    fun setDateTime(dateTime: LocalDateTime?) = _form.update { it.copy(dateTime = dateTime) }

    fun toggleMode(mode: ModeFilter) {
        _form.update { it.copy(modes = if (mode in it.modes) it.modes - mode else it.modes + mode) }
        val modes = _form.value.modes
        store.updateSettings { it.copy(modes = modes) }
    }

    /** Vrai si le formulaire permet de lancer la recherche (un départ et une arrivée sont indiqués). */
    fun canSearch(): Boolean = with(_form.value) {
        (from != null || fromText.trim().length >= 2) && (to != null || toText.trim().length >= 2)
    }

    fun search() {
        val form = _form.value
        searchJob?.cancel()
        _selected.value = null
        _results.value = ResultsState.Loading
        searchJob = viewModelScope.launch {
            try {
                // Un nom tapé sans choisir de suggestion : on prend le premier résultat du serveur.
                val from = form.from ?: motis.searchPlaces(form.fromText.trim(), stopsOnly = false).firstOrNull()
                val to = form.to ?: motis.searchPlaces(form.toText.trim(), stopsOnly = false).firstOrNull()
                if (from == null || to == null) {
                    _request.value = null
                    _results.value = ResultsState.Loaded(emptyList(), null, null)
                    return@launch
                }
                _form.update { it.copy(from = from, fromText = from.name, to = to, toText = to.name) }
                val time = form.dateTime?.let { Formats.epochSeconds(it) } ?: (System.currentTimeMillis() / 1000)
                val request = PlanRequest(from, to, time, form.arriveBy, form.modes)
                _request.value = request
                store.addRecent(RecentSearch(from, to))
                val result = motis.plan(request)
                _results.value = ResultsState.Loaded(
                    result.itineraries, result.previousCursor, result.nextCursor, longWalk = result.longWalk,
                )
            } catch (e: MotisException) {
                _results.value = ResultsState.Failed(offline = e is MotisException.Offline)
            }
        }
    }

    fun openRecent(recent: RecentSearch) {
        _form.update { it.copy(fromText = recent.from.name, from = recent.from, toText = recent.to.name, to = recent.to) }
        search()
    }

    fun openFavorite(trip: FavoriteTrip) {
        _form.value = SearchForm(
            fromText = trip.from.name, from = trip.from, toText = trip.to.name, to = trip.to, modes = ModeFilter.normalize(trip.modes),
        )
        search()
    }

    fun loadMore(earlier: Boolean) {
        val loaded = _results.value as? ResultsState.Loaded ?: return
        val request = _request.value ?: return
        val cursor = (if (earlier) loaded.previousCursor else loaded.nextCursor) ?: return
        if (loaded.loadingEarlier || loaded.loadingLater) return
        _results.value = loaded.copy(loadingEarlier = earlier, loadingLater = !earlier, pageFailed = false)
        viewModelScope.launch {
            try {
                val page = motis.plan(request, pageCursor = cursor, longWalk = loaded.longWalk)
                val merged = (if (earlier) page.itineraries + loaded.itineraries else loaded.itineraries + page.itineraries)
                    .distinctBy { it.id }.sortedBy { it.start }
                _results.value = loaded.copy(
                    itineraries = merged,
                    previousCursor = if (earlier) page.previousCursor else loaded.previousCursor,
                    nextCursor = if (earlier) loaded.nextCursor else page.nextCursor,
                )
            } catch (e: MotisException) {
                _results.value = loaded.copy(pageFailed = true)
            }
        }
    }

    fun select(itinerary: Itinerary) {
        _selected.value = itinerary
        loadCommunes(itinerary)
    }

    /** Demande au serveur la commune de chaque arrêt du trajet, l'une après l'autre. Sans réponse, rien ne s'affiche. */
    private fun loadCommunes(itinerary: Itinerary) {
        communeJob?.cancel()
        val legs = detailLegs(itinerary)
        val points = (legs.map { it.from } + listOfNotNull(legs.lastOrNull()?.to)).distinctBy(Formats::pointKey)
        communeJob = viewModelScope.launch {
            for (point in points) {
                val key = Formats.pointKey(point)
                if (key in _communes.value) continue
                val commune = try {
                    motis.communeAt(point)
                } catch (_: MotisException) {
                    null
                } ?: continue
                _communes.value = _communes.value + (key to commune)
            }
        }
    }

    /** Ajoute ou retire le trajet affiché des favoris. Renvoie vrai s'il est maintenant favori. */
    fun toggleFavorite(itinerary: Itinerary): Boolean? {
        val request = _request.value ?: return null
        val start = Formats.localDateTime(itinerary.scheduledStart)
        return store.toggleFavoriteTrip(
            FavoriteTrip(request.from, request.to, request.modes, start.hour * 60 + start.minute),
        )
    }
}
