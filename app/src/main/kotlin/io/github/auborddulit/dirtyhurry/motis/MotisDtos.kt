// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.motis

import kotlinx.serialization.Serializable

// Formes des réponses MOTIS, d'après openapi.yaml du dépôt motis-project/motis (version 6 des appels).
// Seuls les champs utilisés par Dirty Hurry sont déclarés ; les autres sont ignorés à la lecture.

@Serializable
internal data class AreaDto(
    val name: String = "",
    val default: Boolean = false,
    val adminLevel: Double? = null,
)

@Serializable
internal data class MatchDto(
    val type: String = "",
    val name: String = "",
    val id: String = "",
    val lat: Double = 0.0,
    val lon: Double = 0.0,
    val areas: List<AreaDto> = emptyList(),
    /** Modes de transport qui desservent l'arrêt. */
    val modes: List<String> = emptyList(),
)

@Serializable
internal data class AlertDto(
    val headerText: String = "",
    val descriptionText: String = "",
)

@Serializable
internal data class PlaceDto(
    val name: String = "",
    val stopId: String? = null,
    val parentId: String? = null,
    val lat: Double = 0.0,
    val lon: Double = 0.0,
    val arrival: String? = null,
    val departure: String? = null,
    val scheduledArrival: String? = null,
    val scheduledDeparture: String? = null,
    val cancelled: Boolean = false,
    val alerts: List<AlertDto> = emptyList(),
    val track: String? = null,
)

@Serializable
internal data class StopTimeDto(
    val place: PlaceDto = PlaceDto(),
    val mode: String = "",
    val realTime: Boolean = false,
    val headsign: String = "",
    val tripTo: PlaceDto? = null,
    val agencyName: String = "",
    val routeId: String = "",
    val routeShortName: String = "",
    val displayName: String = "",
    val tripId: String = "",
    val cancelled: Boolean = false,
    val tripCancelled: Boolean = false,
)

@Serializable
internal data class StopTimesDto(
    val stopTimes: List<StopTimeDto> = emptyList(),
    val place: PlaceDto? = null,
)

@Serializable
internal data class PolylineDto(
    val points: String = "",
    val precision: Int = 6,
)

@Serializable
internal data class LegDto(
    val mode: String = "",
    val from: PlaceDto = PlaceDto(),
    val to: PlaceDto = PlaceDto(),
    val startTime: String = "",
    val endTime: String = "",
    val scheduledStartTime: String = "",
    val scheduledEndTime: String = "",
    val realTime: Boolean = false,
    val headsign: String? = null,
    val agencyName: String? = null,
    val routeId: String? = null,
    val routeShortName: String? = null,
    val displayName: String? = null,
    val tripId: String? = null,
    val tripShortName: String? = null,
    val interlineWithPreviousLeg: Boolean = false,
    val cancelled: Boolean = false,
    val legGeometry: PolylineDto = PolylineDto(),
    val alerts: List<AlertDto> = emptyList(),
    val distance: Double? = null,
    val intermediateStops: List<PlaceDto> = emptyList(),
    /** Autres passages qui peuvent remplacer cette étape : chacun est une suite marche, véhicule, marche. */
    val alternatives: List<List<LegDto>> = emptyList(),
)

@Serializable
internal data class ItineraryDto(
    val startTime: String = "",
    val endTime: String = "",
    val transfers: Int = 0,
    val id: String = "",
    val legs: List<LegDto> = emptyList(),
)

@Serializable
internal data class PlanDto(
    val direct: List<ItineraryDto> = emptyList(),
    val itineraries: List<ItineraryDto> = emptyList(),
    val previousPageCursor: String = "",
    val nextPageCursor: String = "",
)

@Serializable
internal data class RouteDto(
    val routeId: String = "",
    val routeShortName: String = "",
    val mode: String = "",
    val agencyName: String = "",
)

@Serializable
internal data class StopDto(
    val place: PlaceDto = PlaceDto(),
    val routes: List<RouteDto> = emptyList(),
)
