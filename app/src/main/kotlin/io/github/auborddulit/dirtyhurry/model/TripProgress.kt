// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.model

import kotlin.math.cos
import kotlin.math.hypot

/**
 * Où se trouve l'utilisateur sur son trajet.
 * [afterStop] : dernier arrêt dépassé sur l'étape ; [atStop] : arrêt où il se tient, s'il en est tout près ;
 * [fraction] : part de l'étape déjà parcourue, de 0 à 1.
 */
data class TripPosition(val legIndex: Int, val afterStop: String?, val atStop: String?, val fraction: Float)

/** Place une position sur le tracé d'un trajet. Le calcul se fait sur le téléphone. */
object TripProgress {
    /** Au-delà de cette distance du tracé, on considère que l'utilisateur n'est pas sur le trajet. */
    const val MAX_OFF_ROUTE_METERS = 400.0
    const val AT_STOP_METERS = 150.0

    /** Le suivi n'a de sens qu'autour des heures du trajet : d'une demi-heure avant le départ à dix minutes après l'arrivée. */
    fun isOngoing(itinerary: Itinerary, now: Long): Boolean =
        now >= itinerary.start - 30 * 60 && now <= itinerary.end + 10 * 60

    private class Projection(val distance: Double, val along: Double, val total: Double)

    /** Projette [p] sur la ligne brisée [points] ; distances en mètres, sur un plan local (suffisant à cette échelle). */
    private fun project(points: List<GeoPoint>, p: GeoPoint): Projection {
        val kx = 111_320.0 * cos(Math.toRadians(p.lat))
        val ky = 110_540.0
        fun x(g: GeoPoint) = (g.lon - p.lon) * kx
        fun y(g: GeoPoint) = (g.lat - p.lat) * ky
        var best = Double.MAX_VALUE
        var bestAlong = 0.0
        var walked = 0.0
        if (points.size == 1) return Projection(hypot(x(points[0]), y(points[0])), 0.0, 0.0)
        for (i in 0 until points.size - 1) {
            val ax = x(points[i]); val ay = y(points[i])
            val bx = x(points[i + 1]); val by = y(points[i + 1])
            val dx = bx - ax; val dy = by - ay
            val length = hypot(dx, dy)
            val t = if (length == 0.0) 0.0 else ((-ax * dx - ay * dy) / (length * length)).coerceIn(0.0, 1.0)
            val distance = hypot(ax + t * dx, ay + t * dy)
            if (distance < best) {
                best = distance
                bestAlong = walked + t * length
            }
            walked += length
        }
        return Projection(best, bestAlong, walked)
    }

    fun locate(legs: List<Leg>, position: GeoPoint): TripPosition? {
        var bestIndex = -1
        var best: Projection? = null
        legs.forEachIndexed { index, leg ->
            val projection = project(leg.path.ifEmpty { listOf(leg.from, leg.to) }, position)
            if (best == null || projection.distance < best!!.distance) {
                best = projection
                bestIndex = index
            }
        }
        val found = best ?: return null
        if (found.distance > MAX_OFF_ROUTE_METERS) return null
        val leg = legs[bestIndex]
        val path = leg.path.ifEmpty { listOf(leg.from, leg.to) }
        val stops = buildList {
            add(leg.fromName to leg.from)
            leg.intermediateStops.forEach { stop -> stop.point?.let { add(stop.name to it) } }
            add(leg.toName to leg.to)
        }
        val atStop = stops.map { it.first to Formats.distanceMeters(it.second, position) }
            .filter { it.second <= AT_STOP_METERS }
            .minByOrNull { it.second }?.first
        // Le dernier arrêt dépassé, sans compter celui où l'on descend.
        val afterStop = stops.dropLast(1).lastOrNull { project(path, it.second).along <= found.along + 1.0 }?.first
        val fraction = if (found.total <= 0.0) 0f else (found.along / found.total).toFloat().coerceIn(0f, 1f)
        return TripPosition(bestIndex, afterStop, atStop, fraction)
    }
}
