// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.ui.components

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.auborddulit.dirtyhurry.R
import io.github.auborddulit.dirtyhurry.model.Formats
import io.github.auborddulit.dirtyhurry.model.ItineraryStatus
import io.github.auborddulit.dirtyhurry.model.Line
import io.github.auborddulit.dirtyhurry.model.RealtimeStatus
import io.github.auborddulit.dirtyhurry.model.StatusKind
import io.github.auborddulit.dirtyhurry.model.VehicleKind
import java.time.format.DateTimeFormatter
import java.util.Locale

// Fabrication des phrases affichées, à partir des ressources de traduction.

fun kindNameRes(kind: VehicleKind): Int = when (kind) {
    VehicleKind.TRAIN -> R.string.kind_train
    VehicleKind.COACH -> R.string.kind_coach
    VehicleKind.BUS -> R.string.kind_bus
    VehicleKind.TRAM -> R.string.kind_tram
    VehicleKind.METRO -> R.string.kind_metro
    VehicleKind.FERRY -> R.string.kind_ferry
    VehicleKind.WALK -> R.string.kind_walk
    VehicleKind.BIKE -> R.string.kind_bike
    VehicleKind.OTHER -> R.string.kind_other
}

/** « Car 608 », « Train TER », « Tram 1 ». Version utilisable hors de l'interface (notifications). */
fun lineName(context: Context, line: Line?): String {
    if (line == null) return ""
    val kind = context.getString(kindNameRes(line.kind))
    return if (line.label.isBlank()) kind else context.getString(R.string.line_named, kind, line.label)
}

/**
 * L'accord de « supprimé » avec le nom du véhicule : seule « Ligne », le nom donné à un mode inconnu, est féminin.
 * [masculine] et [feminine] sont les deux formes de la même phrase.
 */
fun cancelledRes(line: Line?, masculine: Int, feminine: Int): Int =
    if (line?.kind == VehicleKind.OTHER) feminine else masculine

@Composable
fun kindName(kind: VehicleKind): String = stringResource(kindNameRes(kind))

@Composable
fun lineName(line: Line?): String {
    if (line == null) return ""
    val kind = kindName(line.kind)
    return if (line.label.isBlank()) kind else stringResource(R.string.line_named, kind, line.label)
}

/** « Car 608, Train TER, À pied » : une énumération, surtout pour le lecteur d'écran. */
@Composable
fun commaList(parts: List<String>): String {
    var text = parts.firstOrNull().orEmpty()
    for (part in parts.drop(1)) text = stringResource(R.string.joined_with_comma, text, part)
    return text
}

/** Compte à rebours d'un départ : « dans 12 min », ou « maintenant » à moins d'une minute. */
@Composable
fun countdownText(minutes: Int): String =
    if (minutes <= 0) stringResource(R.string.departure_now) else stringResource(R.string.departure_in_minutes, minutes)

/** Le même, avec l'heure, pour le lecteur d'écran : « dans 12 min, à 11:51 » ou « maintenant, à 11:51 ». */
@Composable
fun countdownSpoken(minutes: Int, epochSeconds: Long): String {
    val time = Formats.hourMinute(epochSeconds)
    return if (minutes <= 0) stringResource(R.string.a11y_departure_now, time)
    else stringResource(R.string.a11y_departure_in_minutes, minutes, time)
}

@Composable
fun durationText(seconds: Long): String {
    val (hours, minutes) = Formats.hoursAndMinutes(seconds)
    return if (hours > 0) stringResource(R.string.duration_hours_minutes, hours, minutes)
    else stringResource(R.string.duration_minutes, minutes)
}

@Composable
fun transfersText(transfers: Int): String =
    if (transfers <= 0) stringResource(R.string.transfers_none)
    else pluralStringResource(R.plurals.transfers, transfers, transfers)

@Composable
fun statusText(status: RealtimeStatus): String = when (status.kind) {
    StatusKind.ON_TIME -> stringResource(R.string.status_on_time)
    StatusKind.LATE -> stringResource(R.string.status_late_short, status.delayMinutes)
    StatusKind.THEORETICAL -> stringResource(R.string.status_theoretical)
    StatusKind.CANCELLED -> stringResource(R.string.status_cancelled)
}

/** Version lue par le lecteur d'écran : « en retard de 6 min » plutôt que « +6 min ». */
@Composable
fun statusSpoken(status: RealtimeStatus): String = when (status.kind) {
    StatusKind.LATE -> stringResource(R.string.status_late_spoken, status.delayMinutes)
    else -> statusText(status)
}

@Composable
fun itineraryStatusText(status: ItineraryStatus): String = when (status.kind) {
    StatusKind.ON_TIME -> stringResource(R.string.status_on_time)
    StatusKind.THEORETICAL -> stringResource(R.string.status_theoretical_long)
    StatusKind.LATE -> stringResource(R.string.trip_line_late, lineName(status.line), status.delayMinutes)
    StatusKind.CANCELLED -> stringResource(
        cancelledRes(status.line, R.string.trip_line_cancelled, R.string.trip_line_cancelled_feminine), lineName(status.line),
    )
}

@Composable
fun appLocale(): Locale = LocalConfiguration.current.locales[0]

/** « Aujourd'hui », « Demain » ou « lun. 14 déc. ». */
@Composable
fun dayText(epochSeconds: Long, now: Long): String =
    when (Formats.dayOffset(epochSeconds, now)) {
        0 -> stringResource(R.string.day_today)
        1 -> stringResource(R.string.day_tomorrow)
        else -> DateTimeFormatter.ofPattern("EEE d MMM", appLocale()).format(Formats.localDate(epochSeconds))
    }

/** « 310 m » ou « 2,1 km ». */
@Composable
fun distanceText(distanceMeters: Int): String {
    val d = Formats.displayDistance(distanceMeters)
    return if (d.kilometers) {
        stringResource(R.string.distance_km, String.format(appLocale(), "%.1f", d.value))
    } else {
        stringResource(R.string.distance_m, d.value.toInt())
    }
}

/** « Voie 2 » pour ce qui roule sur rails, « Quai 7 » pour les cars et les bus. */
@Composable
fun trackText(kind: VehicleKind, track: String): String = stringResource(
    if (kind == VehicleKind.TRAIN || kind == VehicleKind.METRO || kind == VehicleKind.TRAM) R.string.track_rail else R.string.track_road,
    track,
)

fun preferenceLabelRes(preference: io.github.auborddulit.dirtyhurry.model.TripPreference): Int = when (preference) {
    io.github.auborddulit.dirtyhurry.model.TripPreference.FASTEST -> R.string.label_fastest
    io.github.auborddulit.dirtyhurry.model.TripPreference.FEWEST_TRANSFERS -> R.string.label_fewest_transfers
    io.github.auborddulit.dirtyhurry.model.TripPreference.LEAST_WALKING -> R.string.label_least_walking
}

/** Pictogramme d'un mode de transport, pour la frise du détail. */
fun kindIcon(kind: VehicleKind): androidx.compose.ui.graphics.vector.ImageVector = when (kind) {
    VehicleKind.WALK -> AppIcons.Walk
    VehicleKind.BIKE -> AppIcons.Bike
    VehicleKind.TRAIN, VehicleKind.METRO -> AppIcons.Train
    VehicleKind.TRAM -> AppIcons.Tram
    VehicleKind.COACH, VehicleKind.BUS -> AppIcons.Bus
    VehicleKind.FERRY, VehicleKind.OTHER -> AppIcons.Route
}

/** « 120 m · 2 min à pied » ou « 2,1 km · 9 min à vélo ». */
@Composable
fun approachText(distanceMeters: Int): String {
    val d = Formats.displayDistance(distanceMeters)
    val distance = if (d.kilometers) {
        stringResource(R.string.distance_km, String.format(appLocale(), "%.1f", d.value))
    } else {
        stringResource(R.string.distance_m, d.value.toInt())
    }
    val approach = Formats.approach(distanceMeters)
    val travel = stringResource(
        if (approach.byBike) R.string.approach_bike else R.string.approach_walk,
        approach.minutes,
    )
    return stringResource(R.string.joined_with_dot, distance, travel)
}

/**
 * Jour d'un trajet : « Aujourd'hui · mer. 16 déc. », « Demain · jeu. 17 déc. », « Hier · mar. 15 déc. » ou « Ven. 18 déc. ».
 * Le même texte sur la carte d'un trajet favori et dans le détail d'un trajet.
 */
@Composable
fun tripDayText(epochSeconds: Long, now: Long): String {
    val date = DateTimeFormatter.ofPattern("EEE d MMM", appLocale()).format(Formats.localDate(epochSeconds))
    val day = when (Formats.dayOffset(epochSeconds, now)) {
        0 -> R.string.day_today
        1 -> R.string.day_tomorrow
        -1 -> R.string.day_yesterday
        else -> null
    }
    return if (day == null) date.replaceFirstChar { it.titlecase(appLocale()) }
    else stringResource(R.string.joined_with_dot, stringResource(day), date)
}

/** Le jour en toutes lettres, pour le lecteur d'écran : « Aujourd'hui, mercredi 16 décembre ». */
@Composable
fun tripDaySpoken(epochSeconds: Long, now: Long): String {
    val date = DateTimeFormatter.ofPattern("EEEE d MMMM", appLocale()).format(Formats.localDate(epochSeconds))
    val day = when (Formats.dayOffset(epochSeconds, now)) {
        0 -> R.string.day_today
        1 -> R.string.day_tomorrow
        -1 -> R.string.day_yesterday
        else -> null
    }
    return if (day == null) date.replaceFirstChar { it.titlecase(appLocale()) }
    else stringResource(R.string.a11y_day_date, stringResource(day), date)
}
