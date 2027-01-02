// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.data

import android.content.Context
import android.content.SharedPreferences
import io.github.auborddulit.kit.Accent
import io.github.auborddulit.kit.ModeTheme
import io.github.auborddulit.dirtyhurry.model.Departure
import io.github.auborddulit.dirtyhurry.model.LineChoice
import io.github.auborddulit.dirtyhurry.model.ModeFilter
import io.github.auborddulit.dirtyhurry.model.Place
import io.github.auborddulit.dirtyhurry.model.RealtimeStatus
import io.github.auborddulit.dirtyhurry.model.TransferComfort
import io.github.auborddulit.dirtyhurry.model.TripOptions
import io.github.auborddulit.dirtyhurry.model.TripPreference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json

enum class LanguageChoice { SYSTEM, FRENCH, ENGLISH }

/**
 * Thème et accent enregistrés avant le kit graphisme (version 0.1.x et avant) : relus et convertis.
 * Ocre devient Genêt et Prune devient Grenat ; Sauge, Terracotta, Ardoise et Argile deviennent « Système ».
 * Une valeur inconnue donne « Système », sans jamais faire perdre le reste des réglages.
 */
object OldSettings {
    fun accent(saved: String): Accent = when (saved) {
        "OCRE" -> Accent.GENET
        "PRUNE" -> Accent.GRENAT
        else -> Accent.depuisCle(saved)
    }

    fun theme(saved: String): ModeTheme = when (saved) {
        "LIGHT" -> ModeTheme.CLAIR
        "DARK" -> ModeTheme.SOMBRE
        "SYSTEM" -> ModeTheme.SYSTEME
        else -> ModeTheme.depuisCle(saved)
    }
}

/** L'accent est enregistré par sa clé du kit (« genet »), qui ne change jamais. Une clé de l'ancienne palette est convertie à la lecture. */
object AccentSerializer : KSerializer<Accent> {
    override val descriptor = PrimitiveSerialDescriptor("dirtyhurry.Accent", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: Accent) = encoder.encodeString(value.cle)
    override fun deserialize(decoder: Decoder): Accent = OldSettings.accent(decoder.decodeString())
}

/** Le thème est enregistré par sa clé du kit (« systeme », « clair », « sombre »). */
object ThemeSerializer : KSerializer<ModeTheme> {
    override val descriptor = PrimitiveSerialDescriptor("dirtyhurry.ModeTheme", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: ModeTheme) = encoder.encodeString(value.cle)
    override fun deserialize(decoder: Decoder): ModeTheme = OldSettings.theme(decoder.decodeString())
}

@Serializable
data class Settings(
    /** Genêt par défaut, et non « Système » comme dans le guide du kit : c'est le jaune de Dirty Hurry (Ocre avant). */
    @Serializable(with = AccentSerializer::class) val accent: Accent = Accent.GENET,
    @Serializable(with = ThemeSerializer::class) val theme: ModeTheme = ModeTheme.SYSTEME,
    val language: LanguageChoice = LanguageChoice.SYSTEM,
    val notifications: Boolean = false,
    /** Vrai dès que l'utilisateur a répondu une fois à la demande de position. */
    val locationAsked: Boolean = false,
    /** Options de trajet générales (modes, préférence, marge) : chaque nouvelle recherche en part. Voir [tripOptions]. */
    val modes: Set<ModeFilter> = ModeFilter.ALL_TRANSIT,
    val preference: TripPreference = TripPreference.FASTEST,
    val transferComfort: TransferComfort = TransferComfort.NORMAL,
) {
    val tripOptions: TripOptions get() = TripOptions(ModeFilter.normalize(modes), preference, transferComfort)

    fun with(options: TripOptions): Settings =
        copy(modes = options.modes, preference = options.preference, transferComfort = options.comfort)
}

/** Clé d'une recherche enregistrée (récente) : départ, arrivée et, s'il y en a une, l'étape « Passer par ». */
fun tripKey(from: Place, to: Place, via: Place? = null): String =
    from.key + ">" + to.key + (via?.let { ">" + it.key } ?: "")

/** Lieu enregistré sous un nom choisi par l'utilisateur (« Maison », « Chez Mamie »). */
@Serializable
data class SavedPlace(val name: String, val place: Place) {
    val key: String get() = place.key
}

@Serializable
data class RecentSearch(val from: Place, val to: Place, val via: Place? = null) {
    val key: String get() = tripKey(from, to, via)
}

/**
 * Derniers horaires connus des arrêts favoris, gardés pour l'affichage hors connexion.
 * Les trajets favoris gardent eux-mêmes leur dernier état (voir FavoriteTrip).
 */
@Serializable
data class HomeCache(
    val updatedAt: Long = 0,
    val stops: Map<String, List<Departure>> = emptyMap(),
)

/** Ce qui a déjà été signalé par notification, pour ne prévenir qu'une fois par changement. */
@Serializable
data class NotifiedEntry(val status: RealtimeStatus, val at: Long)

/**
 * Données gardées sur le téléphone : réglages, favoris, recherches récentes.
 * Rien ne quitte l'appareil.
 */
class Store(
    context: Context,
    /** Heure actuelle, en secondes depuis 1970. Remplaçable dans les essais. */
    private val clock: () -> Long = { System.currentTimeMillis() / 1000 },
) {
    private val prefs: SharedPreferences = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    private val json = lenientJson

    private val _settings = MutableStateFlow(read(KEY_SETTINGS) ?: Settings())
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    init {
        // Réglages d'avant le kit graphisme (« SAUGE », « LIGHT ») : on les réécrit avec les clés du kit.
        val saved = prefs.getString(KEY_SETTINGS, null)
        if (saved != null && saved != json.encodeToString(_settings.value)) {
            write(KEY_SETTINGS, _settings.value)
        }
    }

    init {
        // Trajets favoris d'avant le ticket n° 46 (une recherche et une heure habituelle) : ils ne disent pas quel
        // trajet précis garder, ils sont donc supprimés. Les arrêts, lieux, récents et réglages ne changent pas.
        if (prefs.contains(KEY_OLD_FAV_TRIPS)) prefs.edit().remove(KEY_OLD_FAV_TRIPS).apply()
    }

    // Les trajets passés depuis plus de deux jours disparaissent dès l'ouverture.
    private val _favoriteTrips = MutableStateFlow(
        read<List<FavoriteTrip>>(KEY_FAV_TRIPS).orEmpty().filterNot { FavoriteTrips.isExpired(it, clock()) },
    )

    /** Trajets favoris, dans l'ordre où ils ont été enregistrés (l'accueil les classe lui-même). */
    val favoriteTrips: StateFlow<List<FavoriteTrip>> = _favoriteTrips.asStateFlow()

    private val _favoriteStops = MutableStateFlow(read<List<Place>>(KEY_FAV_STOPS).orEmpty())
    val favoriteStops: StateFlow<List<Place>> = _favoriteStops.asStateFlow()

    private val _hiddenLines = MutableStateFlow(read<Map<String, List<LineChoice>>>(KEY_HIDDEN_LINES).orEmpty())

    /** Pour chaque arrêt favori (par sa clé), les lignes et directions décochées. Absent : tout est affiché. */
    val hiddenLines: StateFlow<Map<String, List<LineChoice>>> = _hiddenLines.asStateFlow()

    private val _recents = MutableStateFlow(read<List<RecentSearch>>(KEY_RECENTS).orEmpty())
    val recents: StateFlow<List<RecentSearch>> = _recents.asStateFlow()

    fun updateSettings(change: (Settings) -> Settings) {
        _settings.update(change)
        write(KEY_SETTINGS, _settings.value)
    }

    private val _savedPlaces = MutableStateFlow(read<List<SavedPlace>>(KEY_PLACES).orEmpty())

    /** Lieux nommés par l'utilisateur, dans l'ordre où ils ont été enregistrés. */
    val savedPlaces: StateFlow<List<SavedPlace>> = _savedPlaces.asStateFlow()

    /** Enregistre le lieu sous ce nom, ou le renomme s'il l'était déjà. */
    fun savePlace(name: String, place: Place) {
        val saved = SavedPlace(name.trim(), place.copy(here = false))
        _savedPlaces.update { list ->
            if (list.any { it.key == saved.key }) list.map { if (it.key == saved.key) saved else it } else list + saved
        }
        write(KEY_PLACES, _savedPlaces.value)
    }

    fun removePlace(key: String) {
        _savedPlaces.update { list -> list.filterNot { it.key == key } }
        write(KEY_PLACES, _savedPlaces.value)
    }

    /** Remet un lieu à la place qu'il occupait, pour annuler une suppression. */
    fun insertPlace(saved: SavedPlace, index: Int) {
        _savedPlaces.update { list ->
            val others = list.filterNot { it.key == saved.key }
            others.take(index) + saved + others.drop(index)
        }
        write(KEY_PLACES, _savedPlaces.value)
    }

    /** Ajoute le trajet s'il n'y est pas, le retire sinon. Renvoie vrai s'il est maintenant favori. */
    fun toggleFavoriteTrip(trip: FavoriteTrip): Boolean {
        val existed = _favoriteTrips.value.any { it.key == trip.key }
        _favoriteTrips.update { list -> if (existed) list.filterNot { it.key == trip.key } else list + trip }
        write(KEY_FAV_TRIPS, _favoriteTrips.value)
        return !existed
    }

    fun toggleFavoriteStop(stop: Place): Boolean {
        val existed = _favoriteStops.value.any { it.key == stop.key }
        _favoriteStops.update { list -> if (existed) list.filterNot { it.key == stop.key } else list + stop }
        write(KEY_FAV_STOPS, _favoriteStops.value)
        if (existed) setHiddenLines(stop.key, emptyList())
        return !existed
    }

    /** Remplace le trajet favori de clé [key] par sa version à jour. Rien s'il a été retiré entre-temps. */
    fun updateFavoriteTrip(key: String, change: (FavoriteTrip) -> FavoriteTrip) {
        if (_favoriteTrips.value.none { it.key == key }) return
        _favoriteTrips.update { list -> list.map { if (it.key == key) change(it) else it }.distinctBy { it.key } }
        write(KEY_FAV_TRIPS, _favoriteTrips.value)
    }

    /** Retire les trajets arrivés depuis plus de deux jours. */
    fun pruneFavoriteTrips(now: Long = clock()) {
        if (_favoriteTrips.value.none { FavoriteTrips.isExpired(it, now) }) return
        _favoriteTrips.update { list -> list.filterNot { FavoriteTrips.isExpired(it, now) } }
        write(KEY_FAV_TRIPS, _favoriteTrips.value)
    }

    fun removeFavoriteTrip(key: String) {
        _favoriteTrips.update { list -> list.filterNot { it.key == key } }
        write(KEY_FAV_TRIPS, _favoriteTrips.value)
    }

    /** Remet un trajet à la place qu'il occupait, pour annuler une suppression. */
    fun insertFavoriteTrip(trip: FavoriteTrip, index: Int) {
        _favoriteTrips.update { list ->
            val others = list.filterNot { it.key == trip.key }
            others.take(index) + trip + others.drop(index)
        }
        write(KEY_FAV_TRIPS, _favoriteTrips.value)
    }

    fun removeFavoriteStop(key: String) {
        _favoriteStops.update { list -> list.filterNot { it.key == key } }
        write(KEY_FAV_STOPS, _favoriteStops.value)
        setHiddenLines(key, emptyList())
    }

    fun insertFavoriteStop(stop: Place, index: Int, hidden: List<LineChoice>) {
        _favoriteStops.update { list ->
            val others = list.filterNot { it.key == stop.key }
            others.take(index) + stop + others.drop(index)
        }
        write(KEY_FAV_STOPS, _favoriteStops.value)
        setHiddenLines(stop.key, hidden)
    }

    fun setHiddenLines(stopKey: String, hidden: List<LineChoice>) {
        _hiddenLines.update { map -> if (hidden.isEmpty()) map - stopKey else map + (stopKey to hidden) }
        write(KEY_HIDDEN_LINES, _hiddenLines.value)
    }

    fun addRecent(search: RecentSearch) {
        _recents.update { list -> (listOf(search) + list.filterNot { it.key == search.key }).take(MAX_RECENTS) }
        write(KEY_RECENTS, _recents.value)
    }

    var homeCache: HomeCache
        get() = read(KEY_HOME_CACHE) ?: HomeCache()
        set(value) = write(KEY_HOME_CACHE, value)

    var notified: Map<String, NotifiedEntry>
        get() = read(KEY_NOTIFIED) ?: emptyMap()
        set(value) = write(KEY_NOTIFIED, value)

    private inline fun <reified T> read(key: String): T? =
        prefs.getString(key, null)?.let { runCatching { json.decodeFromString<T>(it) }.getOrNull() }

    private inline fun <reified T> write(key: String, value: T) {
        prefs.edit().putString(key, json.encodeToString(value)).apply()
    }

    companion object {
        private const val FILE = "dirtyhurry"
        private const val KEY_SETTINGS = "settings"
        /** Trajets favoris datés (depuis le ticket n° 46). */
        private const val KEY_FAV_TRIPS = "saved_trips"

        /** Anciens trajets favoris (une recherche et une heure habituelle), supprimés à l'ouverture. */
        private const val KEY_OLD_FAV_TRIPS = "favorite_trips"
        private const val KEY_FAV_STOPS = "favorite_stops"
        private const val KEY_HIDDEN_LINES = "hidden_lines"
        private const val KEY_RECENTS = "recents"
        private const val KEY_PLACES = "saved_places"
        private const val KEY_HOME_CACHE = "home_cache"
        private const val KEY_NOTIFIED = "notified"
        private const val MAX_RECENTS = 5
        private val lenientJson = Json { ignoreUnknownKeys = true; coerceInputValues = true }

        /** Lecture directe de la langue choisie, avant même la création de l'application. */
        fun languageOf(context: Context): LanguageChoice {
            val raw = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY_SETTINGS, null)
            return raw?.let {
                runCatching { lenientJson.decodeFromString<Settings>(it).language }.getOrNull()
            } ?: LanguageChoice.SYSTEM
        }
    }
}
