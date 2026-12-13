// Padpermi — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.padpermi.ui.favoris

import androidx.lifecycle.ViewModel
import io.github.auborddulit.padpermi.data.FavoriteTrip
import io.github.auborddulit.padpermi.data.HomeCache
import io.github.auborddulit.padpermi.data.Store
import io.github.auborddulit.padpermi.data.TripSnapshot
import io.github.auborddulit.padpermi.model.Delays
import io.github.auborddulit.padpermi.model.Departure
import io.github.auborddulit.padpermi.model.PlanRequest
import io.github.auborddulit.padpermi.motis.MotisClient
import io.github.auborddulit.padpermi.motis.MotisException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class HomeState(
    val cache: HomeCache = HomeCache(),
    val refreshing: Boolean = false,
    /** Dernière mise à jour impossible faute de réseau : on montre les derniers horaires connus. */
    val offline: Boolean = false,
    val serverError: Boolean = false,
)

/** État en direct des favoris, avec repli sur les derniers horaires connus. */
class HomeViewModel(private val store: Store, private val motis: MotisClient) : ViewModel() {
    private val _state = MutableStateFlow(HomeState(cache = store.homeCache))
    val state: StateFlow<HomeState> = _state.asStateFlow()

    val favoriteTrips = store.favoriteTrips
    val favoriteStops = store.favoriteStops

    /** [withTrips] : les trajets demandent un calcul complet, on les rafraîchit moins souvent que les arrêts. */
    suspend fun refresh(withTrips: Boolean) {
        val stops = store.favoriteStops.value
        val trips = store.favoriteTrips.value
        if (stops.isEmpty() && trips.isEmpty()) return
        _state.update { it.copy(refreshing = true) }
        val now = System.currentTimeMillis() / 1000
        val previous = _state.value.cache
        try {
            val stopBoards = HashMap<String, List<Departure>>()
            for (stop in stops) {
                val id = stop.id ?: continue
                stopBoards[stop.key] = motis.departures(id, stop.name, count = 6).departures
                    .filter { it.time >= now - 60 }.take(2)
            }
            val tripStates = HashMap<String, TripSnapshot?>()
            for (trip in trips) {
                val known = previous.trips[trip.key]
                tripStates[trip.key] =
                    if (withTrips || known == null || known.start < now) nextDeparture(trip, now) else known
            }
            val cache = HomeCache(updatedAt = now, stops = stopBoards, trips = tripStates)
            store.homeCache = cache
            _state.value = HomeState(cache = cache)
        } catch (e: MotisException.Offline) {
            _state.update { it.copy(refreshing = false, offline = true, serverError = false) }
        } catch (e: MotisException) {
            _state.update { it.copy(refreshing = false, offline = false, serverError = true) }
        }
    }

    private suspend fun nextDeparture(trip: FavoriteTrip, now: Long): TripSnapshot? {
        val result = motis.plan(PlanRequest(trip.from, trip.to, now, arriveBy = false, modes = trip.modes))
        val next = result.itineraries.firstOrNull { it.legs.any { leg -> leg.isTransit } }
            ?: result.itineraries.firstOrNull()
            ?: return null
        return TripSnapshot(next.start, next.end, Delays.itineraryStatus(next.legs))
    }
}
