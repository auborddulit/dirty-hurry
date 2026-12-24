// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.ui.favoris

import androidx.lifecycle.ViewModel
import io.github.auborddulit.dirtyhurry.data.FavoriteTrip
import io.github.auborddulit.dirtyhurry.data.FavoriteTrips
import io.github.auborddulit.dirtyhurry.data.HomeCache
import io.github.auborddulit.dirtyhurry.data.SavedPlace
import io.github.auborddulit.dirtyhurry.data.Store
import io.github.auborddulit.dirtyhurry.model.Departure
import io.github.auborddulit.dirtyhurry.model.Itinerary
import io.github.auborddulit.dirtyhurry.model.LineChoice
import io.github.auborddulit.dirtyhurry.model.LineChoices
import io.github.auborddulit.dirtyhurry.model.Place
import io.github.auborddulit.dirtyhurry.motis.MotisClient
import io.github.auborddulit.dirtyhurry.motis.MotisException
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
class HomeViewModel(
    private val store: Store,
    private val motis: MotisClient,
    /** Heure actuelle, en secondes depuis 1970. Remplaçable dans les essais. */
    private val clock: () -> Long = { System.currentTimeMillis() / 1000 },
) : ViewModel() {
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

    /**
     * [withTrips] : les trajets demandent un calcul complet, on les rafraîchit moins souvent que les arrêts.
     * Un trajet favori déjà arrivé n'est plus jamais demandé au serveur.
     */
    suspend fun refresh(withTrips: Boolean) {
        val now = clock()
        store.pruneFavoriteTrips(now)
        val stops = store.favoriteStops.value
        val trips = if (withTrips) store.favoriteTrips.value.filterNot { it.isPast(now) } else emptyList()
        if (stops.none { it.id != null } && trips.isEmpty()) return
        _state.update { it.copy(refreshing = true) }
        val previous = _state.value.cache
        try {
            val stopBoards = HashMap<String, List<Departure>>()
            val tripUpdates = ArrayList<Pair<String, Itinerary?>>()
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
                asked++
                try {
                    // Rien trouvé : le serveur ne propose plus ce trajet ; il garde ses heures enregistrées.
                    tripUpdates += trip.key to FavoriteTrips.findAgain(motis, trip)
                } catch (e: MotisException.Offline) {
                    throw e
                } catch (e: MotisException.Unreachable) {
                    throw e
                } catch (e: MotisException) {
                    // Ce trajet seul est en erreur : il garde son dernier état connu.
                    failed++
                }
            }
            if (asked > 0 && failed == asked) {
                // Rien n'a répondu : on garde l'affichage tel quel et on le dit.
                _state.update { it.copy(offline = false, serverError = true) }
            } else {
                for ((key, fresh) in tripUpdates) {
                    store.updateFavoriteTrip(key) { trip ->
                        if (fresh == null) trip.copy(gone = true, updatedAt = now)
                        else trip.copy(itinerary = fresh, gone = false, updatedAt = now)
                    }
                }
                // Sans arrêt demandé, les derniers horaires des arrêts restent ceux d'avant.
                val cache = HomeCache(updatedAt = now, stops = if (stops.any { it.id != null }) stopBoards else previous.stops)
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

    private companion object {
        const val FILTERED_COUNT = 40
        /** Assez loin pour voir passer les lignes peu fréquentes ; la fenêtre ne s'ouvre qu'à la demande. */
        const val CHOICES_COUNT = 200
    }
}
