// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.motis

import io.github.auborddulit.dirtyhurry.model.NextDepartures
import io.github.auborddulit.dirtyhurry.model.NextDeparture
import io.github.auborddulit.dirtyhurry.model.Leg
import io.github.auborddulit.dirtyhurry.model.GeoPoint
import io.github.auborddulit.dirtyhurry.model.Itinerary
import io.github.auborddulit.dirtyhurry.model.Line
import io.github.auborddulit.dirtyhurry.model.ModeFilter
import io.github.auborddulit.dirtyhurry.model.Place
import io.github.auborddulit.dirtyhurry.model.StationCandidate
import io.github.auborddulit.dirtyhurry.model.PlanRequest
import io.github.auborddulit.dirtyhurry.model.PlanResult
import io.github.auborddulit.dirtyhurry.model.StopBoard
import io.github.auborddulit.dirtyhurry.model.TransferMargins
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.NoRouteToHostException
import java.net.SocketException
import java.net.UnknownHostException
import java.time.Instant
import java.util.concurrent.TimeUnit

/** Erreurs présentées à l'utilisateur : pas de réseau, serveur en difficulté, ou date hors des horaires connus. */
sealed class MotisException(message: String, cause: Throwable? = null) : Exception(message, cause) {
    /** Le téléphone n'a pas de réseau : le nom du serveur ne se résout pas, ou aucune route ne sort. */
    class Offline(cause: Throwable) : MotisException("offline", cause)

    /** Le téléphone a du réseau, mais le serveur ne répond pas (refus, délai dépassé, coupure). */
    class Unreachable(cause: Throwable) : MotisException("unreachable", cause)
    class Server(val code: Int) : MotisException("server $code")

    /** La date demandée sort des horaires chargés par le serveur (erreur 400, vue à un an de date). */
    class OutsideTimetable : MotisException("outside timetable")
    class Format(cause: Throwable) : MotisException("format", cause)
}

/** Ce que l'écran dit d'une erreur. */
enum class ErrorCause { OFFLINE, SERVER, NO_TIMETABLE }

val MotisException.errorCause: ErrorCause
    get() = when (this) {
        is MotisException.Offline -> ErrorCause.OFFLINE
        is MotisException.OutsideTimetable -> ErrorCause.NO_TIMETABLE
        else -> ErrorCause.SERVER
    }

/**
 * Accès au serveur de calcul MOTIS. Chemins et paramètres suivent la version 6 des appels
 * (openapi.yaml de motis-project/motis, lue le 13 décembre 2026).
 */
class MotisClient(
    private val userAgent: String,
    private val baseUrl: String = MotisConfig.BASE_URL,
    private val language: () -> String = { "fr" },
    /** Dernière position connue du téléphone, pour classer les suggestions. Elle n'est jamais envoyée par la recherche. */
    private val near: () -> GeoPoint? = { null },
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .build(),
    /** Heure actuelle, en secondes depuis 1970. Remplaçable dans les essais. */
    private val clock: () -> Long = { System.currentTimeMillis() / 1000 },
) {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
    }

    /** Cherche un arrêt (ou, si [stopsOnly] est faux, aussi un lieu ou une adresse). */
    suspend fun searchPlaces(text: String, stopsOnly: Boolean): List<Place> {
        val url = url("/api/v1/geocode") {
            addQueryParameter("text", text)
            addQueryParameter("language", language())
            if (stopsOnly) addQueryParameter("type", "STOP")
            addQueryParameter("place", MotisConfig.BIAS_PLACE)
            addQueryParameter("placeBias", "2")
        }
        val matches = decode<List<MatchDto>>(get(url))
        return MotisMapper.suggestions(matches, near()).map(MotisMapper::place).filter { it.name.isNotBlank() }.distinctBy { it.key }
    }

    /**
     * Arrêts qui portent le nom d'une gare demandée par une autre application,
     * avec pour chacun l'indication que des trains s'y arrêtent.
     */
    suspend fun stationCandidates(name: String): List<StationCandidate> {
        val url = url("/api/v1/geocode") {
            addQueryParameter("text", name)
            addQueryParameter("language", language())
            addQueryParameter("type", "STOP")
            addQueryParameter("place", MotisConfig.BIAS_PLACE)
            addQueryParameter("placeBias", "2")
        }
        return MotisMapper.suggestions(decode<List<MatchDto>>(get(url)), near())
            .map { StationCandidate(MotisMapper.place(it), MotisMapper.hasTrains(it)) }
            .filter { it.place.name.isNotBlank() }
            .distinctBy { it.place.key }
    }

    /** Nom de la commune où se trouve un point, ou rien si le serveur ne la connaît pas. */
    suspend fun communeAt(point: GeoPoint): String? {
        val url = url("/api/v1/reverse-geocode") {
            addQueryParameter("place", "${point.lat},${point.lon}")
            addQueryParameter("numResults", "1")
            addQueryParameter("language", language())
        }
        return MotisMapper.commune(decode<List<MatchDto>>(get(url)))
    }

    /** Arrêts dans un carré de [halfSpanDegrees] autour d'une position. */
    suspend fun stopsAround(center: GeoPoint, halfSpanDegrees: Double): List<Place> {
        val url = url("/api/v6/map/stops") {
            addQueryParameter("min", "${center.lat - halfSpanDegrees},${center.lon + halfSpanDegrees * 1.4}")
            addQueryParameter("max", "${center.lat + halfSpanDegrees},${center.lon - halfSpanDegrees * 1.4}")
            addQueryParameter("grouped", "true")
            addQueryParameter("language", language())
        }
        return decode<List<PlaceDto>>(get(url)).map(MotisMapper::place).filter { it.id != null }.distinctBy { it.id }
    }

    /** Lignes qui desservent un arrêt. */
    suspend fun stopLines(stopId: String): List<Line> {
        val url = url("/api/v6/stop") {
            addQueryParameter("stopId", stopId)
            addQueryParameter("language", language())
        }
        return MotisMapper.lines(decode<StopDto>(get(url)))
    }

    /**
     * Prochains départs d'un arrêt, avec retards, suppressions et perturbations. Avec [since] et [windowSeconds],
     * le serveur rend aussi tous les passages à partir de cette heure-là et pendant cette durée.
     */
    suspend fun departures(
        stopId: String,
        stopName: String,
        count: Int = 30,
        since: Long? = null,
        windowSeconds: Long? = null,
    ): StopBoard {
        val url = url("/api/v6/stoptimes") {
            addQueryParameter("stopId", stopId)
            addQueryParameter("n", count.toString())
            if (since != null) addQueryParameter("time", Instant.ofEpochSecond(since).toString())
            if (windowSeconds != null) addQueryParameter("window", windowSeconds.toString())
            addQueryParameter("language", language())
        }
        return MotisMapper.stopBoard(decode<StopTimesDto>(get(url)), stopName)
    }

    /**
     * Calcul d'itinéraire. [pageCursor] sert à demander les trajets plus tôt ou plus tard.
     *
     * Quand le départ ou l'arrivée est une adresse et que rien ne ressort, c'est le plus souvent qu'aucun arrêt
     * n'est à un quart d'heure de marche : la recherche est alors refaite en acceptant une longue marche
     * ([longWalk]). Pour les pages suivantes, repasser le [PlanResult.longWalk] de la première réponse.
     *
     * Avec une marge voulue ([PlanRequest.comfort]), les correspondances trop courtes sont élargies par un passage
     * plus tôt (voir [TransferMargins]). Pour mettre à jour un trajet connu, le passer dans [wanted], sans marge : s'il
     * a été recomposé ainsi, il est retrouvé parmi les autres passages et ajouté aux trajets rendus.
     */
    suspend fun plan(
        request: PlanRequest,
        pageCursor: String? = null,
        maxItineraries: Int? = null,
        longWalk: Boolean = false,
        wanted: Itinerary? = null,
    ): PlanResult {
        val result = planOnce(request, pageCursor, maxItineraries, longWalk, wanted)
        val hasAddress = request.from.id == null || request.to.id == null
        if (longWalk || pageCursor != null || !hasAddress || result.itineraries.isNotEmpty()) return result
        val wider = planOnce(request, null, maxItineraries, longWalk = true, wanted)
        return if (wider.itineraries.isEmpty()) result else wider
    }

    private suspend fun planOnce(
        request: PlanRequest,
        pageCursor: String?,
        maxItineraries: Int?,
        longWalk: Boolean,
        wanted: Itinerary?,
    ): PlanResult {
        val comfort = request.comfort
        // « Passer par » : un autre passage pourrait ne pas desservir l'arrêt demandé, on ne change donc rien.
        val otherRuns = when {
            request.via != null -> 0
            comfort != null -> MotisConfig.LEG_ALTERNATIVES
            wanted != null && wanted.legs.count { it.isTransit } > 1 -> MotisConfig.LEG_ALTERNATIVES_REFRESH
            else -> 0
        }
        val bike = ModeFilter.BIKE in request.modes
        val street = if (bike) "WALK,BIKE" else "WALK"
        val url = url("/api/v6/plan") {
            addQueryParameter("fromPlace", request.from.id ?: "${request.from.lat},${request.from.lon}")
            addQueryParameter("toPlace", request.to.id ?: "${request.to.lat},${request.to.lon}")
            addQueryParameter("time", Instant.ofEpochSecond(request.time).toString())
            request.via?.id?.let { addQueryParameter("via", it) }
            addQueryParameter("arriveBy", request.arriveBy.toString())
            addQueryParameter("transitModes", MotisMapper.transitModes(request.modes).joinToString(","))
            addQueryParameter("directModes", street)
            addQueryParameter("preTransitModes", street)
            addQueryParameter("postTransitModes", street)
            if (comfort != null) addQueryParameter("minTransferTime", TransferMargins.FLOOR_MINUTES.toString())
            if (otherRuns > 0) addQueryParameter("numLegAlternatives", otherRuns.toString())
            if (longWalk) {
                addQueryParameter("maxPreTransitTime", MotisConfig.LONG_WALK_SECONDS.toString())
                addQueryParameter("maxPostTransitTime", MotisConfig.LONG_WALK_SECONDS.toString())
                addQueryParameter("maxDirectTime", MotisConfig.LONG_WALK_SECONDS.toString())
            }
            addQueryParameter("language", language())
            if (maxItineraries != null) addQueryParameter("maxItineraries", maxItineraries.toString())
            if (pageCursor != null) addQueryParameter("pageCursor", pageCursor)
        }
        val dto = decode<PlanDto>(get(url))
        val trips = (dto.direct + dto.itineraries).mapNotNull { MotisMapper.plannedTrip(it, request.modes) }
        val found = trips.map { trip ->
            if (comfort == null || request.via != null) trip.itinerary else TransferMargins.adjust(trip, comfort, earliestStart(request, trip.itinerary))
        }
        val rebuilt = if (wanted == null) emptyList() else trips.mapNotNull { TransferMargins.rebuild(it, wanted) }
        val itineraries = (found + rebuilt)
            .map { MotisMapper.withEndpointNames(it, request.from.name, request.to.name) }
            .filter { MotisMapper.respectsFilters(it, request.modes) }
            .distinctBy { it.id }
            .sortedBy { it.start }
        return PlanResult(
            itineraries = itineraries,
            previousCursor = dto.previousPageCursor.takeIf { it.isNotBlank() },
            nextCursor = dto.nextPageCursor.takeIf { it.isNotBlank() },
            longWalk = longWalk,
        )
    }

    /**
     * Heure avant laquelle un trajet ne doit pas être avancé : celle de la recherche en mode « Partir », et jamais
     * avant maintenant. Une limite que le trajet du serveur dépasse déjà (page « plus tôt ») ne compte pas.
     */
    private fun earliestStart(request: PlanRequest, itinerary: Itinerary): Long =
        listOfNotNull(request.time.takeIf { !request.arriveBy }, clock()).filter { it <= itinerary.start }.maxOrNull() ?: 0

    /**
     * Départs suivants de la même ligne entre les deux arrêts de [leg] : un seul appel, à ne faire que sur demande.
     * On demande des trajets directs d'arrêt à arrêt plutôt que le tableau des départs : sur une même ligne et dans
     * un même sens, certains véhicules s'arrêtent avant (un car 608 sur deux ne va pas jusqu'au Vigan), et l'on
     * obtient au passage l'heure d'arrivée, qui dit si la correspondance suivante tient encore.
     */
    suspend fun nextDepartures(leg: Leg, count: Int = 2): List<NextDeparture> {
        val from = leg.fromStopId ?: return emptyList()
        val to = leg.toStopId ?: return emptyList()
        val url = url("/api/v6/plan") {
            addQueryParameter("fromPlace", from)
            addQueryParameter("toPlace", to)
            addQueryParameter("time", Instant.ofEpochSecond(leg.scheduledStart).toString())
            addQueryParameter("maxTransfers", "0")
            addQueryParameter("directModes", "")
            // Le premier trajet rendu est celui qu'on connaît déjà ; une marge couvre les autres lignes directes.
            addQueryParameter("numItineraries", (count + 3).toString())
            addQueryParameter("language", language())
        }
        val dto = decode<PlanDto>(get(url))
        return NextDepartures.pick(leg, dto.itineraries.mapNotNull(MotisMapper::itinerary), count)
    }

    /**
     * Où en est le véhicule de [leg] entre ses deux arrêts : heures du moment et suppression. Rien si le véhicule
     * n'est pas identifié ou ne passe plus par ces arrêts.
     */
    suspend fun legState(leg: Leg): Leg? {
        val tripId = leg.tripId ?: return null
        val url = url("/api/v6/trip") {
            addQueryParameter("tripId", tripId)
            addQueryParameter("detailedLegs", "false")
            addQueryParameter("language", language())
        }
        return MotisMapper.legState(decode<ItineraryDto>(get(url)), leg)
    }

    /** Parcours complet d'un véhicule (tous ses arrêts et son tracé). */
    suspend fun trip(tripId: String): Itinerary? {
        val url = url("/api/v6/trip") {
            addQueryParameter("tripId", tripId)
            addQueryParameter("language", language())
        }
        return MotisMapper.itinerary(decode<ItineraryDto>(get(url)))
    }

    private fun url(path: String, build: HttpUrl.Builder.() -> Unit): HttpUrl =
        (baseUrl.trimEnd('/') + path).toHttpUrl().newBuilder().apply(build).build()

    private suspend fun get(url: HttpUrl): String = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(url).header("User-Agent", userAgent).header("Accept", "application/json").build()
        try {
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val body = runCatching { response.body?.string() }.getOrNull().orEmpty()
                    if (response.code == 400 && OUTSIDE_TIMETABLE in body) throw MotisException.OutsideTimetable()
                    throw MotisException.Server(response.code)
                }
                response.body?.string() ?: throw MotisException.Server(response.code)
            }
        } catch (e: IOException) {
            throw if (noNetwork(e)) MotisException.Offline(e) else MotisException.Unreachable(e)
        }
    }

    /**
     * Sans réseau, Android ne résout aucun nom (UnknownHostException) ou ne trouve aucune route.
     * Tout autre échec (refus, délai dépassé, coupure) vient du serveur ou du chemin jusqu'à lui.
     * On lit l'erreur plutôt que l'état du réseau du téléphone, ce qui demanderait une autorisation de plus.
     */
    private fun noNetwork(e: IOException): Boolean = generateSequence<Throwable>(e) { it.cause }.any {
        it is UnknownHostException || it is NoRouteToHostException ||
            (it is SocketException && it.message.orEmpty().let { m -> "ENETUNREACH" in m || "Network is unreachable" in m })
    }

    private inline fun <reified T> decode(body: String): T = try {
        json.decodeFromString<T>(body)
    } catch (e: SerializationException) {
        throw MotisException.Format(e)
    } catch (e: IllegalArgumentException) {
        throw MotisException.Format(e)
    }

    private companion object {
        /** Morceau du message d'erreur du serveur (champ `error`) pour une date hors de ses horaires. */
        const val OUTSIDE_TIMETABLE = "outside of loaded timetable window"
    }
}
