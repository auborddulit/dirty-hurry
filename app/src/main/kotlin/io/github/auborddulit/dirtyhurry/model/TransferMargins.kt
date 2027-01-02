// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.model

/** Marge voulue aux correspondances, choisie dans « Options de trajet ». */
enum class TransferComfort { TIGHT, NORMAL, RELAXED }

/**
 * Un trajet du serveur, et les autres passages qu'il propose pour ses étapes en transport. [alternatives] : par rang
 * de l'étape dans le trajet, les suites d'étapes (marche, véhicule, marche) qui peuvent la remplacer.
 */
data class PlannedTrip(val itinerary: Itinerary, val alternatives: Map<Int, List<List<Leg>>> = emptyMap())

/**
 * Marges aux correspondances. Le serveur ne connaît qu'un minimum commun à toutes ; la marge voulue dépend du
 * véhicule qu'on va prendre, et se règle donc ici, en prenant un passage plus tôt parmi ceux du serveur.
 */
object TransferMargins {
    /** Minimum demandé au serveur pour toutes les correspondances, en minutes. */
    const val FLOOR_MINUTES = 3

    /** Pour gagner de la marge, on ne fait pas partir plus tôt que cela. */
    private const val MAX_ADVANCE_SECONDS = 20 * 60L

    private const val MAX_CHAINS = 500

    /** Identifiant d'un trajet recomposé : il ne doit pas se confondre avec celui du trajet d'origine. */
    private const val ID_PREFIX = "marge|"

    /** Marge voulue, en minutes, entre l'arrivée de [from] et le départ de [to]. */
    fun wantedMinutes(from: VehicleKind, to: VehicleKind, comfort: TransferComfort): Int {
        val (tight, normal, relaxed) = when (to) {
            VehicleKind.TRAIN -> if (from == VehicleKind.TRAIN) Triple(5, 8, 12) else Triple(5, 10, 15)
            VehicleKind.COACH -> Triple(3, 5, 10)
            else -> Triple(3, 3, 5)
        }
        return when (comfort) {
            TransferComfort.TIGHT -> tight
            TransferComfort.NORMAL -> normal
            TransferComfort.RELAXED -> relaxed
        }
    }

    /** Un véhicule possible pour une étape, avec les bouts à pied qui l'entourent. */
    private class Option(val before: List<Leg>, val vehicle: Leg, val after: List<Leg>, val original: Boolean)

    /**
     * Le même trajet avec, si possible, la marge voulue à chaque correspondance. Le dernier véhicule ne change pas :
     * on n'arrive jamais plus tard. Le départ n'est avancé ni avant [earliest], ni de plus de vingt minutes. Sans
     * passage qui convienne, le trajet d'origine est rendu : il est gardé, avec son étiquette « Correspondance courte ».
     */
    fun adjust(trip: PlannedTrip, comfort: TransferComfort, earliest: Long): Itinerary {
        val origin = trip.itinerary
        val slots = options(trip)
        if (slots.size < 2 || missing(slots.map { it.first() }, comfort) == 0L) return origin

        val limit = maxOf(earliest, origin.start - MAX_ADVANCE_SECONDS)
        // Le départ d'origine reste toujours permis, même s'il précède la limite (page « plus tôt »).
        fun allowed(option: Option) = option.original || (option.before.firstOrNull() ?: option.vehicle).start >= limit

        val order = compareBy<List<Option>> { missing(it, comfort) }
            .thenByDescending { startOf(it) }
            .thenBy { chain -> chain.count { !it.original } }
        var chains = slots.first().filter(::allowed).map { listOf(it) }
        slots.drop(1).forEachIndexed { index, slot ->
            val choices = if (index == slots.size - 2) slot.filter { it.original } else slot
            chains = chains.flatMap { chain -> choices.filter { connector(chain.last(), it) != null }.map { chain + it } }
            // Un trajet à très nombreuses correspondances ferait exploser les combinaisons : on garde les meilleures.
            if (chains.size > MAX_CHAINS) chains = chains.sortedWith(order).take(MAX_CHAINS)
        }
        val best = chains.minWithOrNull(order) ?: return origin
        return if (best.all { it.original }) origin else build(origin, best)
    }

    /**
     * Recompose le trajet [wanted] à partir de [trip] : mêmes véhicules, aux heures du moment. Rien si l'un d'eux n'y
     * est pas. Un trajet passé par [adjust] n'est plus celui que le serveur propose de lui-même.
     */
    fun rebuild(trip: PlannedTrip, wanted: Itinerary): Itinerary? {
        val keys = wanted.legs.filter { it.isTransit }.map(TripSignature::vehicle)
        val slots = options(trip)
        if (keys.isEmpty() || slots.size != keys.size) return null
        val chain = slots.zip(keys) { slot, key -> slot.firstOrNull { TripSignature.vehicle(it.vehicle) == key } ?: return null }
        if (chain.zipWithNext().any { (a, b) -> connector(a, b) == null }) return null
        return if (chain.all { it.original }) trip.itinerary else build(trip.itinerary, chain)
    }

    /** Pour chaque véhicule du trajet, dans l'ordre : lui-même d'abord, puis les passages qui peuvent le remplacer. */
    private fun options(trip: PlannedTrip): List<List<Option>> {
        val legs = trip.itinerary.legs
        val ranks = legs.indices.filter { legs[it].isTransit }
        return ranks.mapIndexed { i, rank ->
            val previous = ranks.getOrNull(i - 1)
            val next = ranks.getOrNull(i + 1)
            val own = Option(
                before = legs.subList((previous ?: -1) + 1, rank),
                vehicle = legs[rank],
                after = legs.subList(rank + 1, next ?: legs.size),
                original = true,
            )
            // Quand on reste à bord d'un véhicule qui change de numéro, les deux étapes vont ensemble : on n'y touche pas.
            val chained = legs[rank].stayOnBoard || (next != null && legs[next].stayOnBoard)
            val others = if (chained) emptyList() else trip.alternatives[rank].orEmpty().mapNotNull(::alternative)
            listOf(own) + others
        }
    }

    private fun alternative(legs: List<Leg>): Option? {
        val vehicle = legs.singleOrNull { it.isTransit } ?: return null
        if (vehicle.status?.kind == StatusKind.CANCELLED) return null
        val rank = legs.indexOf(vehicle)
        return Option(legs.subList(0, rank), vehicle, legs.subList(rank + 1, legs.size), original = false)
    }

    /** Le chemin à pied de [a] à [b], calé sur l'arrivée de [a]. Rien si les deux ne s'enchaînent pas. */
    private fun connector(a: Option, b: Option): List<Leg>? {
        if (a.original && b.original) return a.after
        // Chaque passage de remplacement est relié à ses voisins d'origine : deux remplacements de suite ne
        // s'enchaînent que si l'un des deux garde l'arrêt d'origine.
        val walk = when {
            b.original -> a.after
            a.original -> b.before
            joins(a.after, a.vehicle, b.vehicle) -> a.after
            joins(b.before, a.vehicle, b.vehicle) -> b.before
            else -> return null
        }
        var at = a.vehicle.end
        var scheduledAt = a.vehicle.scheduledEnd
        val timed = walk.map { leg ->
            val length = leg.durationSeconds
            leg.copy(start = at, scheduledStart = scheduledAt, end = at + length, scheduledEnd = scheduledAt + length)
                .also { at += length; scheduledAt += length }
        }
        return timed.takeIf { at <= b.vehicle.start }
    }

    private fun joins(walk: List<Leg>, a: Leg, b: Leg): Boolean =
        if (walk.isEmpty()) a.to == b.from else walk.first().from == a.to && walk.last().to == b.from

    /** Secondes qui manquent, en tout, pour avoir la marge voulue à chaque correspondance. */
    private fun missing(chain: List<Option>, comfort: TransferComfort): Long = chain.zipWithNext().sumOf { (a, b) ->
        val wanted = wantedMinutes(a.vehicle.kind, b.vehicle.kind, comfort) * 60L
        if (b.vehicle.stayOnBoard) 0L else maxOf(0L, wanted - (b.vehicle.start - a.vehicle.end))
    }

    private fun startOf(chain: List<Option>): Long = chain.first().let { (it.before.firstOrNull() ?: it.vehicle).start }

    private fun build(origin: Itinerary, chain: List<Option>): Itinerary {
        val legs = buildList {
            addAll(chain.first().before)
            chain.forEachIndexed { i, option ->
                add(option.vehicle)
                val next = chain.getOrNull(i + 1)
                addAll(if (next == null) option.after else connector(option, next).orEmpty())
            }
        }
        val made = origin.copy(start = legs.first().start, end = legs.last().end, legs = legs)
        return made.copy(id = ID_PREFIX + TripSignature.of(made))
    }
}
