// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.ui.itineraire

import io.github.auborddulit.dirtyhurry.model.NextDeparture
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.auborddulit.dirtyhurry.ui.detail.detailLegs
import io.github.auborddulit.dirtyhurry.data.FavoriteTrip
import io.github.auborddulit.dirtyhurry.data.FavoriteTrips
import io.github.auborddulit.dirtyhurry.data.RecentSearch
import io.github.auborddulit.dirtyhurry.data.SavedPlace
import io.github.auborddulit.dirtyhurry.data.Store
import io.github.auborddulit.dirtyhurry.model.GeoPoint
import io.github.auborddulit.dirtyhurry.model.TransferComfort
import io.github.auborddulit.dirtyhurry.model.TripPreference
import io.github.auborddulit.dirtyhurry.model.TripProgress
import io.github.auborddulit.dirtyhurry.model.TripSignature
import io.github.auborddulit.dirtyhurry.model.Formats
import io.github.auborddulit.dirtyhurry.model.Itinerary
import io.github.auborddulit.dirtyhurry.model.ModeFilter
import io.github.auborddulit.dirtyhurry.model.Place
import io.github.auborddulit.dirtyhurry.model.SearchLink
import io.github.auborddulit.dirtyhurry.model.SearchLinks
import io.github.auborddulit.dirtyhurry.model.PlanRequest
import io.github.auborddulit.dirtyhurry.motis.MotisClient
import io.github.auborddulit.dirtyhurry.motis.ErrorCause
import io.github.auborddulit.dirtyhurry.motis.MotisException
import io.github.auborddulit.dirtyhurry.motis.errorCause
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

enum class Field { FROM, TO, VIA }

/** Issue d'une mise à jour du trajet ouvert. */
enum class RefreshOutcome { UPDATED, GONE, FAILED }

data class SearchForm(
    val fromText: String = "",
    val from: Place? = null,
    val toText: String = "",
    val to: Place? = null,
    val arriveBy: Boolean = false,
    /** Heure choisie, à l'heure d'Occitanie. Null : maintenant. */
    val dateTime: LocalDateTime? = null,
    val modes: Set<ModeFilter> = ModeFilter.ALL_TRANSIT,
    /** Vrai quand le champ « Passer par » est affiché. */
    val viaOpen: Boolean = false,
    val viaText: String = "",
    val via: Place? = null,
) {
    fun text(field: Field): String = when (field) {
        Field.FROM -> fromText
        Field.TO -> toText
        Field.VIA -> viaText
    }

    fun place(field: Field): Place? = when (field) {
        Field.FROM -> from
        Field.TO -> to
        Field.VIA -> via
    }

    fun with(field: Field, text: String, place: Place?): SearchForm = when (field) {
        Field.FROM -> copy(fromText = text, from = place)
        Field.TO -> copy(toText = text, to = place)
        Field.VIA -> copy(viaText = text, via = place)
    }
}

data class Suggestions(
    val field: Field? = null,
    val loading: Boolean = false,
    val places: List<Place> = emptyList(),
    val failed: Boolean = false,
    val cause: ErrorCause = ErrorCause.SERVER,
)

sealed interface ResultsState {
    data object Idle : ResultsState
    data object Loading : ResultsState

    /** « Ma position » est demandée, mais le téléphone n'a pas pu la donner. */
    data object NoPosition : ResultsState
    data class Failed(val cause: ErrorCause) : ResultsState
    data class Loaded(
        val itineraries: List<Itinerary>,
        val previousCursor: String?,
        val nextCursor: String?,
        /** Vrai si ces trajets ont été trouvés en acceptant une longue marche (adresse sans arrêt proche). */
        val longWalk: Boolean = false,
        val loadingEarlier: Boolean = false,
        val loadingLater: Boolean = false,
        /** La dernière page « plus tôt » ou « plus tard » n'a pas pu venir. */
        val pageError: PageError? = null,
    ) : ResultsState
}

/** Page « plus tôt » ([earlier]) ou « plus tard » restée sans réponse, et pourquoi. */
data class PageError(val cause: ErrorCause, val earlier: Boolean)

/** Recherche d'itinéraire, partagée par les écrans Recherche, Trajets proposés, Détail et Carte du trajet. */
/** Départs suivants d'une étape : en cours de demande, reçus, ou sans réponse du serveur. */
sealed interface NextState {
    data object Loading : NextState
    data class Loaded(val departures: List<NextDeparture>) : NextState
    data object Failed : NextState
}

class TripSearchViewModel(
    private val store: Store,
    private val motis: MotisClient,
    /** Position actuelle du téléphone, ou rien s'il ne la donne pas (autorisation refusée, localisation éteinte). */
    private val locate: suspend () -> GeoPoint? = { null },
    /** Heure actuelle, en secondes depuis 1970. Remplaçable dans les essais. */
    private val clock: () -> Long = { System.currentTimeMillis() / 1000 },
) : ViewModel() {
    private val _form = MutableStateFlow(SearchForm(modes = ModeFilter.normalize(store.settings.value.modes)))
    val form: StateFlow<SearchForm> = _form.asStateFlow()

    private val _fromLink = MutableStateFlow(false)

    /** Vrai tant qu'une recherche demandée par une autre application attend son second lieu : elle part dès qu'il est choisi. */
    val fromLink: StateFlow<Boolean> = _fromLink.asStateFlow()

    private val _linkPast = MutableStateFlow<LocalDateTime?>(null)

    /**
     * Quand le lien reçu donne une heure déjà passée : l'heure qu'il est alors (Europe/Paris), pour le dire à l'écran.
     * Tant qu'elle est là, la recherche ne part pas seule. Rien : l'heure est à venir, ou l'utilisateur l'a changée.
     */
    val linkPast: StateFlow<LocalDateTime?> = _linkPast.asStateFlow()

    private val _linkUnknown = MutableStateFlow<Set<Field>>(emptySet())

    /** Gares du lien que le serveur ne connaît pas du tout. Chacune sort de cette liste dès que son champ est modifié. */
    val linkUnknown: StateFlow<Set<Field>> = _linkUnknown.asStateFlow()

    private val _suggestions = MutableStateFlow(Suggestions())
    val suggestions: StateFlow<Suggestions> = _suggestions.asStateFlow()

    private val _results = MutableStateFlow<ResultsState>(ResultsState.Idle)
    val results: StateFlow<ResultsState> = _results.asStateFlow()

    private val _request = MutableStateFlow<PlanRequest?>(null)
    val request: StateFlow<PlanRequest?> = _request.asStateFlow()

    private val _selected = MutableStateFlow<Itinerary?>(null)
    val selected: StateFlow<Itinerary?> = _selected.asStateFlow()

    private val _nextDepartures = MutableStateFlow<Map<Int, NextState>>(emptyMap())

    /** Départs suivants demandés pour le trajet affiché, par rang de l'étape dans le détail. */
    val nextDepartures: StateFlow<Map<Int, NextState>> = _nextDepartures.asStateFlow()

    private val _communes = MutableStateFlow<Map<String, String>>(emptyMap())

    /** Communes des arrêts du trajet affiché, par clé de point (voir Formats.pointKey). */
    val communes: StateFlow<Map<String, String>> = _communes.asStateFlow()
    private var communeJob: Job? = null

    val recents = store.recents
    val favoriteTrips = store.favoriteTrips
    val savedPlaces = store.savedPlaces
    val settings = store.settings

    private val _updatedAt = MutableStateFlow(0L)

    /** Heure de la dernière réponse du serveur pour les trajets affichés. */
    val updatedAt: StateFlow<Long> = _updatedAt.asStateFlow()

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    private val _position = MutableStateFlow<GeoPoint?>(null)

    /** Position lue pendant qu'un trajet en cours est à l'écran. Elle ne quitte pas le téléphone. */
    val position: StateFlow<GeoPoint?> = _position.asStateFlow()

    private class NoPositionException : Exception()

    private val _openedFavorite = MutableStateFlow<FavoriteTrip?>(null)

    /** Trajet favori ouvert depuis l'accueil, tel qu'il était enregistré ; rien pour un trajet de la liste. */
    val openedFavorite: StateFlow<FavoriteTrip?> = _openedFavorite.asStateFlow()

    /** Longue marche acceptée pour le trajet affiché : sa mise à jour doit faire de même. */
    private var selectedLongWalk = false

    private var suggestionJob: Job? = null
    private var searchJob: Job? = null

    /** Page « plus tôt / plus tard » en cours de demande : une nouvelle recherche l'annule. */
    private var pageJob: Job? = null

    fun onText(field: Field, text: String) {
        linkChoices = linkChoices - field
        _linkUnknown.update { it - field }
        _form.update { it.with(field, text, null) }
        suggestionJob?.cancel()
        if (text.trim().length < 2) {
            _suggestions.value = Suggestions(field)
            return
        }
        _suggestions.update { Suggestions(field, loading = true, places = if (it.field == field) it.places else emptyList()) }
        suggestionJob = viewModelScope.launch {
            delay(350)
            _suggestions.value = try {
                // « Passer par » n'accepte qu'un arrêt : le serveur ne sait pas passer par une adresse.
                Suggestions(field, places = motis.searchPlaces(text.trim(), stopsOnly = field == Field.VIA))
            } catch (e: MotisException) {
                Suggestions(field, failed = true, cause = e.errorCause)
            }
        }
    }

    /** La croix « Effacer » : le champ est vidé, comme si tout son texte avait été effacé au clavier. */
    fun clear(field: Field) {
        onText(field, "")
        onFocus(field)
    }

    fun onFocus(field: Field?) {
        if (_suggestions.value.field != field) {
            suggestionJob?.cancel()
            _suggestions.value = Suggestions(field)
        }
    }

    fun pick(field: Field, place: Place) {
        suggestionJob?.cancel()
        _form.update { it.with(field, place.name, place) }
        linkChoices = linkChoices - field
        _linkUnknown.update { it - field }
        // Lien à deux gares : après la première, la liste de la seconde si elle reste à choisir.
        _suggestions.value = nextLinkChoice()
    }

    /** Choisit « Ma position » : les coordonnées seront lues au moment de la recherche. */
    fun pickPosition(field: Field, name: String) =
        pick(field, Place(name = name, lat = 0.0, lon = 0.0, isStop = false, here = true))

    fun pickSaved(field: Field, saved: SavedPlace) = pick(field, saved.place.copy(name = saved.name))

    fun savePlace(name: String, place: Place) = store.savePlace(name, place)

    /** Retient que la question de la position a été posée, pour que l'écran Départs ne la repose pas à tort. */
    fun onPositionAsked() = store.updateSettings { it.copy(locationAsked = true) }

    fun setViaOpen(open: Boolean) {
        _form.update { if (open) it.copy(viaOpen = true) else it.copy(viaOpen = false, viaText = "", via = null) }
        if (!open && _suggestions.value.field == Field.VIA) _suggestions.value = Suggestions()
    }

    fun setPreference(preference: TripPreference) = store.updateSettings { it.copy(preference = preference) }

    fun setTransferComfort(comfort: TransferComfort) = store.updateSettings { it.copy(transferComfort = comfort) }

    fun swap() {
        _linkUnknown.update { unknown -> unknown.mapNotNull { if (it == Field.FROM) Field.TO else if (it == Field.TO) Field.FROM else it }.toSet() }
        _form.update { it.copy(fromText = it.toText, from = it.to, toText = it.fromText, to = it.from) }
    }

    fun setArriveBy(arriveBy: Boolean) = _form.update { it.copy(arriveBy = arriveBy) }

    /**
     * Change l'heure à la main. Si le lien avait une heure passée et que la nouvelle est à venir (ou « maintenant »),
     * l'avertissement disparaît ; la recherche, elle, ne part pas seule : c'est « Chercher » qui la lance.
     */
    fun setDateTime(dateTime: LocalDateTime?) {
        if (_linkPast.value != null && (dateTime == null || !isPast(dateTime))) {
            _linkPast.value = null
            _fromLink.value = false
            linkChoices = emptyMap()
        }
        _form.update { it.copy(dateTime = dateTime) }
    }

    /** « Partir maintenant » après un lien à l'heure passée : la recherche part dès que les deux lieux sont choisis. */
    fun departNow() {
        _linkPast.value = null
        _form.update { it.copy(arriveBy = false, dateTime = null) }
    }

    /** Vrai si cette heure est avant l'heure actuelle à Paris, d'une minute au moins. */
    private fun isPast(dateTime: LocalDateTime): Boolean =
        dateTime.isBefore(Formats.localDateTime(clock()).truncatedTo(ChronoUnit.MINUTES))

    fun toggleMode(mode: ModeFilter) {
        _form.update { it.copy(modes = if (mode in it.modes) it.modes - mode else it.modes + mode) }
        val modes = _form.value.modes
        store.updateSettings { it.copy(modes = modes) }
    }

    /** Vrai si le formulaire permet de lancer la recherche (un départ et une arrivée sont indiqués). */
    fun canSearch(): Boolean = with(_form.value) {
        (from != null || fromText.trim().length >= 2) && (to != null || toText.trim().length >= 2)
    }

    /** Un lieu choisi est gardé ; « Ma position » est relue ; un nom seulement tapé donne le premier résultat du serveur. */
    private suspend fun resolve(place: Place?, text: String, stopsOnly: Boolean = false): Place? = when {
        place == null -> motis.searchPlaces(text.trim(), stopsOnly).firstOrNull()
        place.here -> locate()?.let { place.copy(lat = it.lat, lon = it.lon) } ?: throw NoPositionException()
        else -> place
    }

    /** Arrêts proposés pour une gare d'un lien dont le nom laisse un doute, en attendant que son tour vienne. */
    private var linkChoices: Map<Field, List<Place>> = emptyMap()

    /**
     * Prépare la recherche demandée par une autre application : l'heure et le sens sont remplis, chaque gare est
     * cherchée parmi les arrêts. Trouvée sans doute possible, elle est choisie ; sinon la liste s'affiche.
     * Un lieu absent du lien reste à choisir par l'utilisateur. La recherche d'itinéraire ne part qu'une fois
     * les deux lieux choisis (voir [fromLink]).
     */
    fun openLink(link: SearchLink) {
        val names = listOfNotNull(link.from?.let { Field.FROM to it }, link.to?.let { Field.TO to it })
        searchJob?.cancel()
        pageJob?.cancel()
        suggestionJob?.cancel()
        linkChoices = emptyMap()
        _linkUnknown.value = emptySet()
        _linkPast.value = if (isPast(link.dateTime)) Formats.localDateTime(clock()) else null
        _form.update {
            SearchForm(
                modes = it.modes, arriveBy = link.arriveBy, dateTime = link.dateTime,
                fromText = link.from.orEmpty(), toText = link.to.orEmpty(),
            )
        }
        _fromLink.value = true
        _suggestions.value = Suggestions(names.first().first, loading = true)
        suggestionJob = viewModelScope.launch {
            val choices = mutableMapOf<Field, List<Place>>()
            val unknown = mutableSetOf<Field>()
            for ((field, name) in names) {
                try {
                    val candidates = motis.stationCandidates(name)
                    val station = SearchLinks.obvious(name, candidates)
                    if (candidates.isEmpty()) {
                        unknown += field
                    } else if (station != null) {
                        _form.update { it.with(field, station.name, station) }
                    } else {
                        choices[field] = candidates.map { it.place }
                    }
                } catch (e: MotisException) {
                    linkChoices = emptyMap()
                    _suggestions.value = Suggestions(field, failed = true, cause = e.errorCause)
                    return@launch
                }
            }
            linkChoices = choices
            _linkUnknown.value = unknown
            _suggestions.value = nextLinkChoice()
        }
    }

    /** La prochaine gare du lien à faire choisir, ou plus aucune liste. */
    private fun nextLinkChoice(): Suggestions {
        val form = _form.value
        val field = linkChoices.keys.firstOrNull { form.place(it) == null } ?: return Suggestions()
        return Suggestions(field, places = linkChoices.getValue(field))
    }

    fun search() {
        val form = _form.value
        _fromLink.value = false
        _linkPast.value = null
        _linkUnknown.value = emptySet()
        linkChoices = emptyMap()
        searchJob?.cancel()
        pageJob?.cancel()
        _selected.value = null
        _openedFavorite.value = null
        _results.value = ResultsState.Loading
        searchJob = viewModelScope.launch {
            try {
                val from = resolve(form.from, form.fromText)
                val to = resolve(form.to, form.toText)
                val wantsVia = form.viaOpen && (form.via != null || form.viaText.trim().length >= 2)
                val via = if (wantsVia) resolve(form.via, form.viaText, stopsOnly = true) else null
                if (from == null || to == null || (wantsVia && via == null)) {
                    _request.value = null
                    _results.value = ResultsState.Loaded(emptyList(), null, null)
                    return@launch
                }
                _form.update {
                    it.copy(from = from, fromText = from.name, to = to, toText = to.name, via = via, viaText = via?.name.orEmpty())
                }
                val time = form.dateTime?.let { Formats.epochSeconds(it) } ?: (System.currentTimeMillis() / 1000)
                val request = PlanRequest(
                    from, to, time, form.arriveBy, form.modes, via, comfort = store.settings.value.transferComfort,
                )
                _request.value = request
                // Une position n'est pas un lieu qu'on retrouve plus tard : pas de recherche récente.
                if (!from.here && !to.here) store.addRecent(RecentSearch(from, to, via))
                val result = motis.plan(request)
                _updatedAt.value = clock()
                _results.value = ResultsState.Loaded(
                    result.itineraries, result.previousCursor, result.nextCursor, longWalk = result.longWalk,
                )
            } catch (e: MotisException) {
                _results.value = ResultsState.Failed(e.errorCause)
            } catch (e: NoPositionException) {
                _request.value = null
                _results.value = ResultsState.NoPosition
            }
        }
    }

    /** Le même trajet dans l'autre sens, avec les mêmes réglages. */
    fun searchReturn() {
        swap()
        search()
    }

    fun openRecent(recent: RecentSearch) {
        _form.update {
            it.copy(
                fromText = recent.from.name, from = recent.from, toText = recent.to.name, to = recent.to,
                viaOpen = recent.via != null, viaText = recent.via?.name.orEmpty(), via = recent.via,
            )
        }
        search()
    }

    /**
     * Prépare un trajet vers un lieu enregistré. Avec [positionName] (l'autorisation de position est déjà donnée),
     * le départ est « Ma position » et la recherche part aussitôt : renvoie vrai. Sinon il reste à choisir le départ.
     */
    fun openPlace(saved: SavedPlace, positionName: String?): Boolean {
        val to = saved.place.copy(name = saved.name)
        _form.update {
            SearchForm(toText = to.name, to = to, modes = it.modes)
        }
        if (positionName == null) return false
        pickPosition(Field.FROM, positionName)
        search()
        return true
    }

    /**
     * Ouvre le détail d'un trajet favori tel qu'il a été enregistré, sans appel au serveur : il s'affiche donc aussi
     * sans connexion, avec l'heure de sa dernière mise à jour. Pour un trajet déjà passé, rien n'est demandé ensuite.
     */
    fun openSavedTrip(trip: FavoriteTrip) {
        searchJob?.cancel()
        pageJob?.cancel()
        communeJob?.cancel()
        _form.value = favoriteForm(trip)
        _request.value = trip.refreshRequest().copy(time = trip.itinerary.scheduledStart)
        selectedLongWalk = trip.longWalk
        _selected.value = trip.itinerary
        _nextDepartures.value = emptyMap()
        _updatedAt.value = trip.updatedAt
        _communes.value = _communes.value + trip.communes
        _openedFavorite.value = trip
        if (!trip.isPast(clock())) loadCommunes(trip.itinerary)
    }

    /**
     * « Chercher à nouveau » : la même recherche que celle du trajet favori (lieux, étape, modes), à partir de
     * maintenant. Depuis « Ma position », celle-ci est relue à ce moment-là.
     */
    fun searchAgain(trip: FavoriteTrip) {
        _form.value = favoriteForm(trip)
        search()
    }

    private fun favoriteForm(trip: FavoriteTrip) = SearchForm(
        fromText = trip.from.name, from = trip.from, toText = trip.to.name, to = trip.to,
        modes = ModeFilter.normalize(trip.modes),
        viaOpen = trip.via != null, viaText = trip.via?.name.orEmpty(), via = trip.via,
    )

    fun loadMore(earlier: Boolean) {
        val loaded = _results.value as? ResultsState.Loaded ?: return
        val request = _request.value ?: return
        val cursor = (if (earlier) loaded.previousCursor else loaded.nextCursor) ?: return
        if (loaded.loadingEarlier || loaded.loadingLater) return
        _results.value = loaded.copy(loadingEarlier = earlier, loadingLater = !earlier, pageError = null)
        pageJob = viewModelScope.launch {
            try {
                val page = motis.plan(request, pageCursor = cursor, longWalk = loaded.longWalk)
                // Une autre recherche est partie entre-temps : cette page appartient à l'ancienne, on l'oublie.
                if (_request.value !== request) return@launch
                val merged = (if (earlier) page.itineraries + loaded.itineraries else loaded.itineraries + page.itineraries)
                    .distinctBy { it.id }.sortedBy { it.start }
                _results.value = loaded.copy(
                    itineraries = merged,
                    previousCursor = if (earlier) page.previousCursor else loaded.previousCursor,
                    nextCursor = if (earlier) loaded.nextCursor else page.nextCursor,
                    // Après « Réessayer » réussi, le message de l'échec précédent ne doit plus cacher le bouton.
                    pageError = null,
                )
            } catch (e: MotisException) {
                if (_request.value === request) _results.value = loaded.copy(pageError = PageError(e.errorCause, earlier))
            }
        }
    }

    /**
     * Demande les départs suivants de l'étape [index] du détail. Un appel, seulement quand l'utilisateur le demande ;
     * la réponse est gardée tant que ce trajet reste affiché.
     */
    fun loadNextDepartures(index: Int) {
        val itinerary = _selected.value ?: return
        val leg = detailLegs(itinerary).getOrNull(index) ?: return
        val known = _nextDepartures.value[index]
        if (known is NextState.Loading || known is NextState.Loaded) return
        _nextDepartures.update { it + (index to NextState.Loading) }
        viewModelScope.launch {
            val state = try {
                NextState.Loaded(motis.nextDepartures(leg))
            } catch (e: MotisException) {
                NextState.Failed
            }
            // Entre-temps, l'utilisateur a pu ouvrir un autre trajet : sa réponse ne doit pas s'y afficher.
            if (_selected.value?.id == itinerary.id) _nextDepartures.update { it + (index to state) }
        }
    }

    /** Relance la recherche depuis l'arrêt de l'étape [index], à l'heure du départ [departure], vers la même arrivée. */
    fun searchFromLeg(index: Int, departure: NextDeparture) {
        val itinerary = _selected.value ?: return
        val leg = detailLegs(itinerary).getOrNull(index) ?: return
        val from = Place(name = leg.fromName, id = leg.fromStopId, lat = leg.from.lat, lon = leg.from.lon, isStop = true)
        _form.update {
            it.copy(
                from = from, fromText = from.name, arriveBy = false,
                dateTime = Formats.localDateTime(departure.scheduledStart),
                viaOpen = false, via = null, viaText = "",
            )
        }
        search()
    }

    fun select(itinerary: Itinerary) {
        _openedFavorite.value = null
        selectedLongWalk = (_results.value as? ResultsState.Loaded)?.longWalk ?: false
        _selected.value = itinerary
        _nextDepartures.value = emptyMap()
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

    /**
     * Le favori que deviendrait le trajet affiché : le trajet entier et la recherche d'origine. Rien s'il ne peut
     * pas l'être (trajet tout à pied depuis ou vers « Ma position » : il ne resterait aucun arrêt).
     */
    private fun favoriteOf(itinerary: Itinerary): FavoriteTrip? {
        _openedFavorite.value?.let { opened ->
            return opened.copy(itinerary = itinerary, updatedAt = _updatedAt.value, communes = opened.communes + _communes.value)
        }
        val request = _request.value ?: return null
        return FavoriteTrips.create(request, itinerary, selectedLongWalk, _communes.value, _updatedAt.value)
    }

    /** Vrai si le trajet affiché peut être mis en favori (depuis « Ma position » aussi : il commence alors à son arrêt). */
    fun canBeFavorite(itinerary: Itinerary): Boolean = favoriteOf(itinerary) != null

    /** Le favori enregistré qui correspond au trajet affiché, s'il y en a un. */
    fun savedFavorite(favorites: List<FavoriteTrip>, itinerary: Itinerary): FavoriteTrip? =
        favoriteOf(itinerary)?.key?.let { key -> favorites.firstOrNull { it.key == key } }

    /** Ajoute ou retire le trajet affiché des favoris. Renvoie vrai s'il est maintenant favori. */
    fun toggleFavorite(itinerary: Itinerary): Boolean? {
        val trip = favoriteOf(itinerary) ?: return null
        return store.toggleFavoriteTrip(trip)
    }

    /**
     * Redemande au serveur le trajet ouvert, pour ses retards et ses voies du moment. Le trajet est reconnu par ses
     * véhicules (voir [TripSignature]) ; s'il est en favori, le favori est mis à jour lui aussi.
     */
    suspend fun refreshSelected(): RefreshOutcome {
        val itinerary = _selected.value ?: return RefreshOutcome.FAILED
        val request = _request.value ?: return RefreshOutcome.FAILED
        if (_refreshing.value) return RefreshOutcome.FAILED
        val saved = savedFavorite(store.favoriteTrips.value, itinerary)
        _refreshing.value = true
        try {
            val opened = _openedFavorite.value
            val fresh = if (opened != null) {
                FavoriteTrips.findAgain(motis, opened.copy(itinerary = itinerary))
            } else {
                val wanted = TripSignature.of(itinerary)
                motis.plan(
                    request.copy(time = minOf(itinerary.scheduledStart, itinerary.start) - 120, arriveBy = false, comfort = null),
                    longWalk = selectedLongWalk,
                    wanted = itinerary,
                ).itineraries.firstOrNull { TripSignature.of(it) == wanted }
            }
            val now = clock()
            if (fresh == null) {
                if (saved != null) store.updateFavoriteTrip(saved.key) { it.copy(gone = true, updatedAt = now) }
                return RefreshOutcome.GONE
            }
            _selected.value = fresh
            _nextDepartures.value = emptyMap()
            _updatedAt.value = now
            if (saved != null) {
                store.updateFavoriteTrip(saved.key) { trip ->
                    val kept = FavoriteTrips.savable(fresh, trip.from.here, trip.to.here) ?: trip.itinerary
                    trip.copy(itinerary = kept, gone = false, updatedAt = now)
                }
            }
            val loaded = _results.value as? ResultsState.Loaded
            if (loaded != null && opened == null) {
                // Seul le trajet ouvert est remplacé ; un identifiant ne doit jamais figurer deux fois dans la liste.
                val itineraries = loaded.itineraries.map { if (it.id == itinerary.id) fresh else it }.distinctBy { it.id }
                _results.value = loaded.copy(itineraries = itineraries)
            }
            return RefreshOutcome.UPDATED
        } catch (e: MotisException) {
            return RefreshOutcome.FAILED
        } finally {
            _refreshing.value = false
        }
    }

    /**
     * Lit la position toutes les vingt secondes tant que l'écran qui l'appelle est affiché, et seulement autour
     * des heures du trajet. Elle sert à dire « Tu es ici » ; elle n'est envoyée nulle part.
     */
    suspend fun trackPosition() {
        while (true) {
            val itinerary = _selected.value
            _position.value =
                if (itinerary != null && TripProgress.isOngoing(itinerary, System.currentTimeMillis() / 1000)) locate() else null
            delay(POSITION_MILLIS)
        }
    }

    private companion object {
        const val POSITION_MILLIS = 20_000L
    }
}
