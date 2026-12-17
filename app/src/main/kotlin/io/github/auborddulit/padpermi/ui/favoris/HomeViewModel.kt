// Padpermi — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.padpermi.ui.favoris

import androidx.lifecycle.ViewModel
import io.github.auborddulit.padpermi.data.FavoriteTrip
import io.github.auborddulit.padpermi.data.HomeCache
import io.github.auborddulit.padpermi.data.SavedPlace
import io.github.auborddulit.padpermi.data.Store
import io.github.auborddulit.padpermi.data.TripSnapshot
import io.github.auborddulit.padpermi.model.Delays
import io.github.auborddulit.padpermi.model.Departure
import io.github.auborddulit.padpermi.model.LineChoice
import io.github.auborddulit.padpermi.model.LineChoices
import io.github.auborddulit.padpermi.model.Place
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
    val hiddenLines = store.hiddenLines
    val savedPlaces = store.savedPlaces

    /** Supprime le lieu enregistré et renvoie de quoi annuler. */
    fun removePlace(saved: SavedPlace): () -> Unit {
        val index = store.savedPlaces.value.indexOfFirst { it.key == saved.key }.coerceAtLeast(0)
        store.removePlace(saved.key)
        return { store.insertPlace(saved, index) }
    }

    fun renamePlace(saved: SavedPlace, name: String) = store.savePlace(name, saved.place)

    /** Supprime le trajet et renvoie de quoi annuler. */
    fun removeTrip(trip: FavoriteTrip): () -> Unit {
        val index = store.favoriteTrips.value.indexOfFirst { it.key == trip.key }.coerceAtLeast(0)
        store.removeFavoriteTrip(trip.key)
        return { store.insertFavoriteTrip(trip, index) }
    }

    /** Supprime l'arrêt (et son choix de lignes) et renvoie de quoi annuler. */
    fun removeStop(stop: Place): () -> Unit {
        val index = store.favoriteStops.value.indexOfFirst { it.key == stop.key }.coerceAtLeast(0)
        val hidden = store.hiddenLines.value[stop.key].orEmpty()
        store.removeFavoriteStop(stop.key)
        return { store.insertFavoriteStop(stop, index, hidden) }
    }

    /** Lignes et directions qu'on peut cocher pour cet arrêt. Lève une [MotisException] si le serveur n'a pas répondu. */
    suspend fun lineChoices(stop: Place): List<LineChoice> {
        val id = stop.id ?: return emptyList()
        val hidden = store.hiddenLines.value[stop.key].orEmpty()
        return LineChoices.available(motis.departures(id, stop.name, count = CHOICES_COUNT).departures, hidden)
    }

    fun setHiddenLines(stop: Place, hidden: List<LineChoice>) = store.setHiddenLines(stop.key, hidden)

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
            val tripStates = HashMap<String, TripSnapshot?>()
            var asked = 0
            var failed = 0
            for (stop in stops) {
                val id = stop.id ?: continue
                asked++
                try {
                    // Avec des lignes décochées, il faut regarder plus loin pour trouver deux départs à montrer.
                    val hidden = store.hiddenLines.value[stop.key].orEmpty()
                    val board = motis.departures(id, stop.name, count = if (hidden.isEmpty()) 6 else FILTERED_COUNT)
                    stopBoards[stop.key] = LineChoices.visible(board.departures, hidden)
                        .filter { it.time >= now - 60 }.take(2)
                } catch (e: MotisException.Offline) {
                    throw e
                } catch (e: MotisException.Unreachable) {
                    // Le serveur ne répond pas : inutile d'attendre le délai pour chaque favori.
                    throw e
                } catch (e: MotisException) {
                    // Cet arrêt seul est en erreur : il garde ses derniers horaires connus.
                    failed++
                    previous.stops[stop.key]?.let { stopBoards[stop.key] = it }
                }
            }
            for (trip in trips) {
                // « Aucun départ trouvé » est gardé comme une absence (clé présente, valeur nulle) :
                // seule une clé absente veut dire « jamais demandé ».
                val asKnown = previous.trips.containsKey(trip.key)
                val known = previous.trips[trip.key]
                if (asKnown && !withTrips && (known == null || known.start >= now)) {
                    tripStates[trip.key] = known
                    continue
                }
                asked++
                try {
                    tripStates[trip.key] = nextDeparture(trip, now)
                } catch (e: MotisException.Offline) {
                    throw e
                } catch (e: MotisException.Unreachable) {
                    // Le serveur ne répond pas : inutile d'attendre le délai pour chaque favori.
                    throw e
                } catch (e: MotisException) {
                    failed++
                    if (asKnown) tripStates[trip.key] = known
                }
            }
            if (asked > 0 && failed == asked) {
                // Rien n'a répondu : on garde l'affichage tel quel et on le dit.
                _state.update { it.copy(offline = false, serverError = true) }
            } else {
                val cache = HomeCache(updatedAt = now, stops = stopBoards, trips = tripStates)
                store.homeCache = cache
                _state.value = HomeState(cache = cache)
            }
        } catch (e: MotisException.Offline) {
            _state.update { it.copy(offline = true, serverError = false) }
        } catch (e: MotisException.Unreachable) {
            _state.update { it.copy(offline = false, serverError = true) }
        } finally {
            // Aussi quand la tâche est annulée : l'indicateur ne reste pas allumé.
            _state.update { it.copy(refreshing = false) }
        }
    }

    private suspend fun nextDeparture(trip: FavoriteTrip, now: Long): TripSnapshot? {
        val result = motis.plan(PlanRequest(trip.from, trip.to, now, arriveBy = false, modes = trip.modes, via = trip.via))
        val next = result.itineraries.firstOrNull { it.legs.any { leg -> leg.isTransit } }
            ?: result.itineraries.firstOrNull()
            ?: return null
        return TripSnapshot(next.start, next.end, Delays.itineraryStatus(next.legs))
    }

    private companion object {
        const val FILTERED_COUNT = 40
        /** Assez loin pour voir passer les lignes peu fréquentes ; la fenêtre ne s'ouvre qu'à la demande. */
        const val CHOICES_COUNT = 200
    }
}
