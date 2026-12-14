// Padpermi — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.padpermi.model

import kotlinx.serialization.Serializable

/** Type de véhicule, tel qu'il est nommé à l'écran. COACH désigne un car interurbain. */
enum class VehicleKind { TRAIN, COACH, BUS, TRAM, METRO, FERRY, WALK, BIKE, OTHER }

/** Filtres proposés à l'écran de recherche. La voiture n'en fait pas partie, et c'est voulu. */
enum class ModeFilter { TRAIN, COACH, URBAN, BIKE }

/** Lieu choisi par l'utilisateur : un arrêt (avec identifiant) ou une adresse (coordonnées seules). */
@Serializable
data class Place(
    val name: String,
    val id: String? = null,
    val lat: Double,
    val lon: Double,
    val area: String? = null,
    val isStop: Boolean = true,
) {
    /** Clé stable pour reconnaître un favori. */
    val key: String get() = id ?: "%.5f,%.5f".format(java.util.Locale.ROOT, lat, lon)
}

@Serializable
data class Line(
    val kind: VehicleKind,
    /** Numéro ou nom court : « 608 », « TER », « 1 ». Peut être vide. */
    val label: String,
    val network: String = "",
)

enum class StatusKind { ON_TIME, LATE, THEORETICAL, CANCELLED }

@Serializable
data class RealtimeStatus(val kind: StatusKind, val delayMinutes: Int = 0)

/** Un passage à un arrêt. Les heures sont en secondes depuis 1970 (UTC). */
@Serializable
data class Departure(
    val tripId: String,
    val time: Long,
    val scheduledTime: Long,
    val line: Line,
    val destination: String,
    val status: RealtimeStatus,
)

data class StopBoard(
    val stopName: String,
    val departures: List<Departure>,
    val alerts: List<String>,
)

data class GeoPoint(val lat: Double, val lon: Double)

/** Passage à un arrêt traversé sans y descendre. */
data class StopPass(val name: String, val time: Long)

data class Leg(
    val kind: VehicleKind,
    val line: Line?,
    val fromName: String,
    val toName: String,
    val from: GeoPoint,
    val to: GeoPoint,
    val start: Long,
    val scheduledStart: Long,
    val end: Long,
    val scheduledEnd: Long,
    val headsign: String,
    val status: RealtimeStatus?,
    val path: List<GeoPoint>,
    val alerts: List<String>,
    val distanceMeters: Int?,
    /** Arrêts traversés entre la montée et la descente, dans l'ordre. */
    val intermediateStops: List<StopPass> = emptyList(),
) {
    val isTransit: Boolean get() = kind != VehicleKind.WALK && kind != VehicleKind.BIKE
    val durationSeconds: Long get() = end - start
}

data class Itinerary(
    val id: String,
    val start: Long,
    val end: Long,
    val transfers: Int,
    val legs: List<Leg>,
) {
    val durationSeconds: Long get() = end - start
    val scheduledStart: Long get() = legs.firstOrNull()?.scheduledStart ?: start
    val scheduledEnd: Long get() = legs.lastOrNull()?.scheduledEnd ?: end
}

/** État résumé d'un trajet : la ligne nommée est celle qui pose problème. */
@Serializable
data class ItineraryStatus(val kind: StatusKind, val delayMinutes: Int = 0, val line: Line? = null)

data class PlanRequest(
    val from: Place,
    val to: Place,
    val time: Long,
    val arriveBy: Boolean,
    val modes: Set<ModeFilter>,
)

data class PlanResult(
    val itineraries: List<Itinerary>,
    val previousCursor: String?,
    val nextCursor: String?,
)

/** Arrêt proche, avec sa distance à vol d'oiseau et ses lignes quand elles sont connues. */
data class NearbyStop(
    val place: Place,
    val distanceMeters: Int,
    val lines: List<Line>? = null,
)
