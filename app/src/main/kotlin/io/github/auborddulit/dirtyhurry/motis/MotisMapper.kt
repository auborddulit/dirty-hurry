// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.motis

import io.github.auborddulit.dirtyhurry.model.Delays
import io.github.auborddulit.dirtyhurry.model.Departure
import io.github.auborddulit.dirtyhurry.model.Formats
import io.github.auborddulit.dirtyhurry.model.GeoPoint
import io.github.auborddulit.dirtyhurry.model.Itinerary
import io.github.auborddulit.dirtyhurry.model.Leg
import io.github.auborddulit.dirtyhurry.model.Line
import io.github.auborddulit.dirtyhurry.model.ModeFilter
import io.github.auborddulit.dirtyhurry.model.Place
import io.github.auborddulit.dirtyhurry.model.PlannedTrip
import io.github.auborddulit.dirtyhurry.model.StopBoard
import io.github.auborddulit.dirtyhurry.model.StopPass
import io.github.auborddulit.dirtyhurry.model.VehicleKind
import java.time.Instant

/** Traduit les réponses MOTIS en objets de l'app. Aucun autre fichier ne connaît le format du serveur. */
internal object MotisMapper {

    private val RAIL_MODES = setOf(
        "RAIL", "HIGHSPEED_RAIL", "LONG_DISTANCE", "NIGHT_RAIL", "REGIONAL_FAST_RAIL", "REGIONAL_RAIL", "SUBURBAN",
    )

    /** Les cars liO sont déclarés comme des bus : on les reconnaît à leur jeu de données. */
    private const val LIO_FEED_PREFIX = "fr-reseau-lio"

    fun kindOf(mode: String, routeId: String?): VehicleKind = when (mode) {
        "WALK" -> VehicleKind.WALK
        "BIKE", "RENTAL" -> VehicleKind.BIKE
        "TRAM", "CABLE_CAR" -> VehicleKind.TRAM
        "SUBWAY", "METRO" -> VehicleKind.METRO
        "FERRY" -> VehicleKind.FERRY
        "COACH" -> VehicleKind.COACH
        "BUS" -> if (routeId.orEmpty().startsWith(LIO_FEED_PREFIX)) VehicleKind.COACH else VehicleKind.BUS
        in RAIL_MODES -> VehicleKind.TRAIN
        else -> VehicleKind.OTHER
    }

    /** Modes MOTIS à demander pour un jeu de filtres. Vide : aucun transport en commun. */
    fun transitModes(filters: Set<ModeFilter>): List<String> {
        val chosen = ModeFilter.normalize(filters)
        val modes = LinkedHashSet<String>()
        if (ModeFilter.HIGH_SPEED in chosen) modes += "HIGHSPEED_RAIL"
        if (ModeFilter.INTERCITY in chosen) modes += listOf("LONG_DISTANCE", "NIGHT_RAIL")
        if (ModeFilter.REGIONAL in chosen) modes += listOf("REGIONAL_RAIL", "SUBURBAN")
        // Les cars liO sont rangés en « BUS » par le serveur : il faut demander les deux.
        if (ModeFilter.COACH in chosen) modes += listOf("COACH", "BUS")
        if (ModeFilter.METRO in chosen) modes += "SUBWAY"
        if (ModeFilter.TRAM in chosen) modes += "TRAM"
        // Funiculaires, téléphériques, bateaux et navettes suivent le réglage « Bus ».
        if (ModeFilter.BUS in chosen) modes += listOf("BUS", "FUNICULAR", "AERIAL_LIFT", "FERRY", "OTHER")
        return modes.toList()
    }

    /** MOTIS ne distingue pas car et bus urbain : on retire après coup les trajets qui ne respectent pas les filtres. */
    fun respectsFilters(itinerary: Itinerary, filters: Set<ModeFilter>): Boolean = respectsFilters(itinerary.legs, filters)

    private fun respectsFilters(legs: List<Leg>, filters: Set<ModeFilter>): Boolean {
        val chosen = ModeFilter.normalize(filters)
        return legs.none { leg ->
            (leg.kind == VehicleKind.COACH && ModeFilter.COACH !in chosen) ||
                (leg.kind == VehicleKind.BUS && ModeFilter.BUS !in chosen)
        }
    }

    fun line(mode: String, routeId: String?, routeShortName: String?, displayName: String?, agencyName: String?): Line {
        val kind = kindOf(mode, routeId)
        val short = routeShortName.orEmpty().trim()
        val display = displayName.orEmpty().trim()
        val label = when {
            // Pour un train, « TER 877654 » devient « TER » : le numéro de circulation n'aide pas le voyageur.
            kind == VehicleKind.TRAIN -> display.substringBefore(' ').ifBlank { short }
            short.isNotBlank() -> short
            else -> display
        }
        return Line(kind, label, agencyName.orEmpty().trim())
    }

    fun time(iso: String?): Long? = iso?.takeIf { it.isNotBlank() }?.let {
        runCatching { Instant.parse(it).epochSecond }.getOrNull()
    }

    /** Vrai si le lieu est en France (niveau administratif 2 = pays). */
    fun inCountry(match: MatchDto): Boolean = match.areas.any { area ->
        area.adminLevel?.toInt() == 2 && area.name.equals(MotisConfig.COUNTRY, ignoreCase = true)
    }

    /**
     * Suggestions de recherche : la France seulement, puis du plus proche au plus lointain de [near].
     * Le classement se fait ici, sur le téléphone : la position n'est pas envoyée au serveur.
     * Sans position connue, l'ordre du serveur est gardé.
     */
    fun suggestions(matches: List<MatchDto>, near: GeoPoint?): List<MatchDto> {
        val french = matches.filter(::inCountry)
        return if (near == null) french else french.sortedBy { Formats.distanceMeters(near, GeoPoint(it.lat, it.lon)) }
    }

    /** Vrai si des trains s'arrêtent à cet arrêt. */
    fun hasTrains(match: MatchDto): Boolean = match.modes.any { it in RAIL_MODES }

    fun place(match: MatchDto): Place = Place(
        name = match.name,
        id = match.id.takeIf { match.type == "STOP" && it.isNotBlank() },
        lat = match.lat,
        lon = match.lon,
        area = match.areas.firstOrNull { it.default }?.name,
        isStop = match.type == "STOP",
    )

    /** Commune d'un lieu : la zone que le serveur marque comme zone par défaut. */
    fun commune(matches: List<MatchDto>): String? =
        matches.firstNotNullOfOrNull { match -> match.areas.firstOrNull { it.default }?.name?.takeIf { it.isNotBlank() } }

    fun place(dto: PlaceDto): Place = Place(name = dto.name, id = dto.stopId, lat = dto.lat, lon = dto.lon)

    fun stopBoard(dto: StopTimesDto, fallbackName: String): StopBoard {
        val departures = dto.stopTimes.mapNotNull { st ->
            val actual = time(st.place.departure) ?: time(st.place.arrival) ?: return@mapNotNull null
            val scheduled = time(st.place.scheduledDeparture) ?: time(st.place.scheduledArrival) ?: actual
            Departure(
                tripId = st.tripId,
                time = actual,
                scheduledTime = scheduled,
                line = line(st.mode, st.routeId, st.routeShortName, st.displayName, st.agencyName),
                destination = st.headsign.ifBlank { st.tripTo?.name.orEmpty() },
                status = Delays.status(st.realTime, st.cancelled || st.tripCancelled || st.place.cancelled, actual, scheduled),
                track = st.place.track?.trim()?.takeIf { it.isNotEmpty() },
            )
        }.distinctBy { Triple(it.tripId, it.scheduledTime, it.line.label) }
        val alerts = dto.stopTimes.flatMap { it.place.alerts }.map(::alertText).filter { it.isNotBlank() }.distinct()
        return StopBoard(dto.place?.name?.takeIf { it.isNotBlank() } ?: fallbackName, departures, alerts)
    }

    private fun alertText(alert: AlertDto): String = alert.headerText.trim().ifBlank { alert.descriptionText.trim() }

    fun lines(dto: StopDto): List<Line> = dto.routes
        .map { line(it.mode, it.routeId, it.routeShortName, it.routeShortName, it.agencyName) }
        .filter { it.label.isNotBlank() }
        .distinctBy { it.kind to it.label }

    fun itinerary(dto: ItineraryDto): Itinerary? {
        val legs = dto.legs.mapNotNull(::leg)
        if (legs.isEmpty()) return null
        return Itinerary(
            id = dto.id.ifBlank { "${dto.startTime}|${dto.endTime}|${dto.legs.joinToString { it.tripId.orEmpty() }}" },
            start = time(dto.startTime) ?: legs.first().start,
            end = time(dto.endTime) ?: legs.last().end,
            transfers = dto.transfers,
            legs = legs,
        )
    }

    /** Le trajet, avec les autres passages de ses étapes qui respectent les filtres de modes. */
    fun plannedTrip(dto: ItineraryDto, filters: Set<ModeFilter>): PlannedTrip? {
        val itinerary = itinerary(dto) ?: return null
        // Même tri que dans [itinerary], pour que les rangs se correspondent.
        val alternatives = dto.legs.filter { leg(it) != null }.withIndex()
            .filter { it.value.alternatives.isNotEmpty() }
            .associate { (rank, step) ->
                rank to step.alternatives.map { it.mapNotNull(::leg) }.filter { respectsFilters(it, filters) }
            }
        return PlannedTrip(itinerary, alternatives)
    }

    /**
     * Retrouve, dans le parcours complet d'un véhicule, les arrêts de montée et de descente de [leg] (même arrêt,
     * même heure prévue) et rend l'étape avec ses heures et son état du moment.
     */
    fun legState(dto: ItineraryDto, leg: Leg): Leg? {
        for (run in dto.legs) {
            val stops = listOf(run.from) + run.intermediateStops + run.to
            val boarding = stops.firstOrNull {
                (it.stopId == leg.fromStopId || it.name == leg.fromName) && time(it.scheduledDeparture) == leg.scheduledStart
            } ?: continue
            val alighting = stops.firstOrNull {
                (it.stopId == leg.toStopId || it.name == leg.toName) && time(it.scheduledArrival) == leg.scheduledEnd
            } ?: continue
            val start = time(boarding.departure) ?: leg.scheduledStart
            val cancelled = run.cancelled || boarding.cancelled || alighting.cancelled
            return leg.copy(
                start = start,
                end = time(alighting.arrival) ?: leg.scheduledEnd,
                status = Delays.status(run.realTime, cancelled, start, leg.scheduledStart),
            )
        }
        return null
    }

    /** Quand le départ ou l'arrivée est une adresse, MOTIS la nomme « START » ou « END » : on remet son vrai nom. */
    fun withEndpointNames(itinerary: Itinerary, fromName: String, toName: String): Itinerary {
        if (itinerary.legs.isEmpty()) return itinerary
        val legs = itinerary.legs.toMutableList()
        if (legs.first().fromName == "START") legs[0] = legs.first().copy(fromName = fromName)
        if (legs.last().toName == "END") legs[legs.lastIndex] = legs.last().copy(toName = toName)
        return itinerary.copy(legs = legs)
    }

    /** Numéro d'un train, tel qu'on le donne au guichet. Les autres réseaux y mettent des codes internes : ignorés. */
    private fun trainNumber(kind: VehicleKind, tripShortName: String?): String? {
        if (kind != VehicleKind.TRAIN) return null
        return tripShortName?.trim()?.takeIf { name -> name.isNotEmpty() && name.all { it.isDigit() } }
    }

    private fun leg(dto: LegDto): Leg? {
        val start = time(dto.startTime) ?: return null
        val end = time(dto.endTime) ?: return null
        val scheduledStart = time(dto.scheduledStartTime) ?: start
        val scheduledEnd = time(dto.scheduledEndTime) ?: end
        val kind = kindOf(dto.mode, dto.routeId)
        val transit = kind != VehicleKind.WALK && kind != VehicleKind.BIKE
        return Leg(
            kind = kind,
            line = if (transit) line(dto.mode, dto.routeId, dto.routeShortName, dto.displayName, dto.agencyName) else null,
            fromName = dto.from.name,
            toName = dto.to.name,
            from = GeoPoint(dto.from.lat, dto.from.lon),
            to = GeoPoint(dto.to.lat, dto.to.lon),
            start = start,
            scheduledStart = scheduledStart,
            end = end,
            scheduledEnd = scheduledEnd,
            headsign = dto.headsign.orEmpty(),
            status = if (transit) Delays.status(dto.realTime, dto.cancelled, start, scheduledStart) else null,
            path = Polyline.decode(dto.legGeometry.points, dto.legGeometry.precision),
            alerts = dto.alerts.map(::alertText).filter { it.isNotBlank() }.distinct(),
            distanceMeters = dto.distance?.toInt(),
            intermediateStops = dto.intermediateStops.mapNotNull { stop ->
                val passage = time(stop.arrival) ?: time(stop.departure) ?: return@mapNotNull null
                stop.name.takeIf { it.isNotBlank() }?.let { StopPass(it, passage, GeoPoint(stop.lat, stop.lon)) }
            },
            tripId = dto.tripId?.takeIf { it.isNotBlank() },
            fromTrack = if (transit) dto.from.track?.trim()?.takeIf { it.isNotEmpty() } else null,
            toTrack = if (transit) dto.to.track?.trim()?.takeIf { it.isNotEmpty() } else null,
            fromStopId = if (transit) dto.from.stopId?.takeIf { it.isNotBlank() } else null,
            toStopId = if (transit) dto.to.stopId?.takeIf { it.isNotBlank() } else null,
            routeId = if (transit) dto.routeId?.takeIf { it.isNotBlank() } else null,
            trainNumber = trainNumber(kind, dto.tripShortName),
            stayOnBoard = transit && dto.interlineWithPreviousLeg,
        )
    }
}
