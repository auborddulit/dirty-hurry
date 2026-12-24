// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.model

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Calculs d'affichage sans dépendance à Android, pour pouvoir les tester. */
object Formats {

    /** Les horaires sont affichés à l'heure d'Occitanie, quel que soit le réglage du téléphone. */
    val ZONE: ZoneId = ZoneId.of("Europe/Paris")

    private val HOUR_MINUTE = DateTimeFormatter.ofPattern("HH:mm")

    fun hourMinute(epochSeconds: Long, zone: ZoneId = ZONE): String =
        HOUR_MINUTE.format(Instant.ofEpochSecond(epochSeconds).atZone(zone))

    fun localDate(epochSeconds: Long, zone: ZoneId = ZONE): LocalDate =
        Instant.ofEpochSecond(epochSeconds).atZone(zone).toLocalDate()

    fun localDateTime(epochSeconds: Long, zone: ZoneId = ZONE): LocalDateTime =
        Instant.ofEpochSecond(epochSeconds).atZone(zone).toLocalDateTime()

    fun epochSeconds(dateTime: LocalDateTime, zone: ZoneId = ZONE): Long =
        dateTime.atZone(zone).toEpochSecond()

    /** 0 = aujourd'hui, 1 = demain, etc. */
    fun dayOffset(epochSeconds: Long, nowEpochSeconds: Long, zone: ZoneId = ZONE): Int =
        (localDate(epochSeconds, zone).toEpochDay() - localDate(nowEpochSeconds, zone).toEpochDay()).toInt()

    /**
     * Minutes restantes avant un départ, quand il a lieu dans moins d'une heure ; rien au-delà.
     * Un départ passé depuis moins d'une minute compte pour 0.
     */
    fun minutesUntil(epochSeconds: Long, nowEpochSeconds: Long): Int? {
        val seconds = epochSeconds - nowEpochSeconds
        if (seconds < -60 || seconds >= 3600) return null
        return (seconds.coerceAtLeast(0) / 60).toInt()
    }

    /** Durée arrondie à la minute, séparée en heures et minutes. */
    fun hoursAndMinutes(seconds: Long): Pair<Int, Int> {
        val total = ((seconds.coerceAtLeast(0)) / 60.0).roundToInt()
        return total / 60 to total % 60
    }

    /** Distance à vol d'oiseau en mètres (formule de haversine). */
    fun distanceMeters(a: GeoPoint, b: GeoPoint): Int {
        val r = 6_371_000.0
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLon = Math.toRadians(b.lon - a.lon)
        val h = sin(dLat / 2).pow(2) + cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(dLon / 2).pow(2)
        return (2 * r * asin(sqrt(h))).roundToInt()
    }

    /** Au-delà de cette distance, l'estimation est donnée à vélo plutôt qu'à pied. */
    const val BIKE_FROM_METERS = 1500

    data class Approach(val byBike: Boolean, val minutes: Int)

    /** Estimation simple : 80 m par minute à pied, 250 m par minute à vélo. */
    fun approach(distanceMeters: Int): Approach {
        val byBike = distanceMeters >= BIKE_FROM_METERS
        val perMinute = if (byBike) 250.0 else 80.0
        return Approach(byBike, (distanceMeters / perMinute).roundToInt().coerceAtLeast(1))
    }

    /** Distance arrondie pour l'affichage : mètres à la dizaine, puis kilomètres à une décimale. */
    data class DisplayDistance(val kilometers: Boolean, val value: Double)

    /** Clé d'un point, pour retrouver sa commune déjà demandée au serveur. */
    fun pointKey(point: GeoPoint): String = "%.4f,%.4f".format(java.util.Locale.ROOT, point.lat, point.lon)

    private fun plain(text: String): String =
        java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .lowercase(java.util.Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()

    /** La commune à écrire après un nom d'arrêt, ou rien si le nom la contient déjà (« LE VIGAN - Gaujac »). */
    fun communeToShow(stopName: String, commune: String?): String? {
        if (commune.isNullOrBlank()) return null
        return commune.takeUnless { " ${plain(stopName)} ".contains(" ${plain(commune)} ") }
    }

    fun displayDistance(distanceMeters: Int): DisplayDistance =
        if (distanceMeters < 1000) {
            DisplayDistance(false, ((distanceMeters / 10.0).roundToInt() * 10).toDouble())
        } else {
            DisplayDistance(true, (distanceMeters / 100.0).roundToInt() / 10.0)
        }
}
