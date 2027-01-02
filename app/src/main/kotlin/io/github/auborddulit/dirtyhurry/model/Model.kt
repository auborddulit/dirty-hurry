// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.model

import kotlinx.serialization.Serializable

/** Type de véhicule, tel qu'il est nommé à l'écran. COACH désigne un car interurbain. */
enum class VehicleKind { TRAIN, COACH, BUS, TRAM, METRO, FERRY, WALK, BIKE, OTHER }

/** Filtres proposés à l'écran de recherche. La voiture n'en fait pas partie, et c'est voulu. */
enum class ModeFilter {
    /** Trains à grande vitesse (TGV, Ouigo). */
    HIGH_SPEED,

    /** Trains grandes lignes (Intercités, trains de nuit). */
    INTERCITY,

    /** Trains régionaux (TER) et de banlieue. */
    REGIONAL,
    COACH,
    METRO,
    TRAM,
    BUS,
    BIKE,

    /** Ancien filtre « Train », gardé pour relire les favoris d'avant : vaut les trois sortes de trains. */
    TRAIN,

    /** Ancien filtre « Tram et bus », gardé pour relire les favoris d'avant : vaut métro, tram et bus. */
    URBAN,
    ;

    companion object {
        val TRAINS = listOf(HIGH_SPEED, INTERCITY, REGIONAL)
        val OTHER_TRANSIT = listOf(COACH, METRO, TRAM, BUS)

        /** Tous les transports en commun ; c'est le choix de départ. Le vélo se coche à part. */
        val ALL_TRANSIT: Set<ModeFilter> = (TRAINS + OTHER_TRANSIT).toSet()

        /** Remplace les anciens filtres par ceux d'aujourd'hui. */
        fun normalize(filters: Set<ModeFilter>): Set<ModeFilter> = filters.flatMapTo(LinkedHashSet()) {
            when (it) {
                TRAIN -> TRAINS
                URBAN -> listOf(METRO, TRAM, BUS)
                else -> listOf(it)
            }
        }
    }
}

/** Lieu choisi par l'utilisateur : un arrêt (avec identifiant) ou une adresse (coordonnées seules). */
@Serializable
data class Place(
    val name: String,
    val id: String? = null,
    val lat: Double,
    val lon: Double,
    val area: String? = null,
    val isStop: Boolean = true,
    /** Vrai pour « Ma position » : les coordonnées sont relues au moment de chaque recherche. */
    val here: Boolean = false,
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
    /** Voie ou quai annoncé, quand le réseau le publie. */
    val track: String? = null,
)

data class StopBoard(
    val stopName: String,
    val departures: List<Departure>,
    val alerts: List<String>,
)

@Serializable
data class GeoPoint(val lat: Double, val lon: Double)

/** Passage à un arrêt traversé sans y descendre. */
@Serializable
data class StopPass(val name: String, val time: Long, val point: GeoPoint? = null)

@Serializable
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
    /** Identifiant du véhicule, pour retrouver le même trajet lors d'une mise à jour. */
    val tripId: String? = null,
    /** Voie ou quai de montée et de descente, quand le réseau les publie. */
    val fromTrack: String? = null,
    val toTrack: String? = null,
    /** Identifiants des arrêts de montée et de descente, et de la ligne : servent à demander les départs suivants. */
    val fromStopId: String? = null,
    val toStopId: String? = null,
    val routeId: String? = null,
    /** Numéro du train, quand le serveur le donne (« 876414 »). */
    val trainNumber: String? = null,
    /** Vrai quand on reste à bord : le véhicule change seulement de numéro de ligne. */
    val stayOnBoard: Boolean = false,
) {
    val isTransit: Boolean get() = kind != VehicleKind.WALK && kind != VehicleKind.BIKE
    val durationSeconds: Long get() = end - start
}

/** Trajet proposé. Il peut être enregistré tel quel dans un trajet favori. */
@Serializable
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
    /** Arrêt par lequel le trajet doit passer. Le serveur n'accepte qu'un arrêt, pas une adresse. */
    val via: Place? = null,
    /** Marge voulue aux correspondances. Rien : les trajets du serveur tels quels (mise à jour d'un trajet connu). */
    val comfort: TransferComfort? = null,
)

/** Les options d'une recherche : modes, préférence et marge aux correspondances. */
data class TripOptions(
    val modes: Set<ModeFilter> = ModeFilter.ALL_TRANSIT,
    val preference: TripPreference = TripPreference.FASTEST,
    val comfort: TransferComfort = TransferComfort.NORMAL,
) {
    fun toggled(mode: ModeFilter): TripOptions = copy(modes = if (mode in modes) modes - mode else modes + mode)
}

/** Ce que l'utilisateur préfère dans un trajet. Sert à étiqueter et à mettre en avant, pas à filtrer. */
enum class TripPreference { FASTEST, FEWEST_TRANSFERS, LEAST_WALKING }

data class PlanResult(
    val itineraries: List<Itinerary>,
    val previousCursor: String?,
    val nextCursor: String?,
    /** Vrai si, faute d'arrêt proche d'une adresse, la recherche a accepté une longue marche. */
    val longWalk: Boolean = false,
)

/** Arrêt proche, avec sa distance à vol d'oiseau et ses lignes quand elles sont connues. */
data class NearbyStop(
    val place: Place,
    val distanceMeters: Int,
    val lines: List<Line>? = null,
)
