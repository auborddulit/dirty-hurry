// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.data

import io.github.auborddulit.dirtyhurry.model.Formats
import io.github.auborddulit.dirtyhurry.model.Itinerary
import io.github.auborddulit.dirtyhurry.model.Leg
import io.github.auborddulit.dirtyhurry.model.ModeFilter
import io.github.auborddulit.dirtyhurry.model.Place
import io.github.auborddulit.dirtyhurry.model.PlanRequest
import io.github.auborddulit.dirtyhurry.model.RealtimeStatus
import io.github.auborddulit.dirtyhurry.model.StatusKind
import io.github.auborddulit.dirtyhurry.model.TripSignature
import io.github.auborddulit.dirtyhurry.motis.MotisClient
import io.github.auborddulit.dirtyhurry.motis.MotisException
import kotlinx.serialization.Serializable

/**
 * Trajet favori : un trajet précis, à une date précise (le car de 11:51 du mercredi 16), enregistré en entier.
 * Il ne se répète pas : une fois arrivé, il devient « Trajet passé », puis disparaît deux jours après.
 */
@Serializable
data class FavoriteTrip(
    /** Le trajet tel qu'il était à la dernière mise à jour : étapes, lignes, heures, arrêts, tracé. */
    val itinerary: Itinerary,
    /** Recherche d'origine, pour « Chercher à nouveau ». « Ma position » y est gardée sans ses coordonnées. */
    val from: Place,
    val to: Place,
    val via: Place? = null,
    val modes: Set<ModeFilter>,
    /** Vrai si le trajet a été trouvé en acceptant une longue marche : la mise à jour doit faire de même. */
    val longWalk: Boolean = false,
    /** Heure de la dernière réponse du serveur pour ce trajet, en secondes depuis 1970. */
    val updatedAt: Long,
    /** Vrai si, à la dernière mise à jour, le serveur ne proposait plus ce trajet. */
    val gone: Boolean = false,
    /** Communes déjà connues des arrêts du trajet (clé : Formats.pointKey), pour ne pas les redemander. */
    val communes: Map<String, String> = emptyMap(),
) {
    /** Identifie le trajet : ses véhicules et sa date (voir [favoriteTripKey]). */
    val key: String get() = favoriteTripKey(from, to, via, itinerary)

    /** Vrai une fois le trajet arrivé, d'après la dernière heure d'arrivée connue. */
    fun isPast(now: Long): Boolean = now >= itinerary.end

    /** Nom du départ affiché : depuis « Ma position », le trajet commence à son premier arrêt. */
    val fromName: String get() = if (from.here) itinerary.legs.first().fromName else from.name
    val toName: String get() = if (to.here) itinerary.legs.last().toName else to.name

    /**
     * La recherche à refaire pour retrouver ce trajet sur le serveur. « Ma position » n'est pas enregistrée :
     * elle est remplacée par le premier (ou le dernier) arrêt du trajet.
     */
    fun refreshRequest(): PlanRequest = PlanRequest(
        from = if (from.here) stopPlace(itinerary.legs.first(), departure = true) else from,
        to = if (to.here) stopPlace(itinerary.legs.last(), departure = false) else to,
        time = minOf(itinerary.scheduledStart, itinerary.start) - 120,
        arriveBy = false,
        modes = ModeFilter.normalize(modes),
        via = via,
    )
}

/**
 * Clé d'un trajet favori : sa date et ses véhicules (avec leurs heures prévues). Deux trajets entre les mêmes lieux
 * sont donc deux favoris. Un trajet sans aucun véhicule (tout à pied ou à vélo) n'a que ses lieux pour se distinguer :
 * ils sont ajoutés à sa clé.
 */
fun favoriteTripKey(from: Place, to: Place, via: Place?, itinerary: Itinerary): String {
    val base = Formats.localDate(itinerary.scheduledStart).toString() + "|" + TripSignature.of(itinerary)
    return if (itinerary.legs.any { it.isTransit }) base else base + "|" + tripKey(from, to, via)
}

private fun stopPlace(leg: Leg, departure: Boolean): Place = if (departure) {
    Place(name = leg.fromName, id = leg.fromStopId, lat = leg.from.lat, lon = leg.from.lon, isStop = true)
} else {
    Place(name = leg.toName, id = leg.toStopId, lat = leg.to.lat, lon = leg.to.lon, isStop = true)
}

/** Règles des trajets favoris, sans dépendance à l'écran. */
object FavoriteTrips {
    /** Un trajet passé disparaît seul deux jours après son arrivée. */
    const val KEEP_AFTER_ARRIVAL_SECONDS = 2 * 24 * 3600L

    /**
     * Le trajet à enregistrer pour cette recherche. Depuis ou vers « Ma position », les bouts à pied ou à vélo qui
     * la touchent sont retirés : la position n'est pas enregistrée, le trajet commence (ou finit) à son arrêt.
     * Rien s'il ne reste aucun arrêt (trajet tout à pied depuis « Ma position »).
     */
    fun savable(itinerary: Itinerary, fromHere: Boolean, toHere: Boolean): Itinerary? {
        var legs = itinerary.legs
        if (fromHere) legs = legs.dropWhile { !it.isTransit }
        if (toHere) legs = legs.dropLastWhile { !it.isTransit }
        if (legs.isEmpty()) return null
        if (legs.size == itinerary.legs.size) return itinerary
        val cut = itinerary.copy(start = legs.first().start, end = legs.last().end, legs = legs)
        // L'identifiant d'origine pourrait dériver des coordonnées de départ : on en fait un neuf.
        return cut.copy(id = "favori|" + TripSignature.of(cut))
    }

    /** « Ma position » sans ses coordonnées : elles seront relues à la prochaine recherche. */
    fun withoutPosition(place: Place): Place =
        if (place.here) Place(name = place.name, lat = 0.0, lon = 0.0, isStop = false, here = true) else place

    /**
     * Fabrique le favori du trajet [itinerary] trouvé par [request]. Rien si ce trajet ne peut pas être gardé
     * (voir [savable]). Seules les communes de ses arrêts sont gardées.
     */
    fun create(
        request: PlanRequest,
        itinerary: Itinerary,
        longWalk: Boolean,
        communes: Map<String, String>,
        updatedAt: Long,
    ): FavoriteTrip? {
        val saved = savable(itinerary, request.from.here, request.to.here) ?: return null
        val points = saved.legs.flatMap { listOf(it.from, it.to) }.map(Formats::pointKey).toSet()
        return FavoriteTrip(
            itinerary = saved,
            from = withoutPosition(request.from),
            to = withoutPosition(request.to),
            via = request.via,
            modes = request.modes,
            longWalk = longWalk,
            updatedAt = updatedAt,
            communes = communes.filterKeys { it in points },
        )
    }

    /**
     * Cherche à nouveau le trajet sur le serveur, reconnu par ses véhicules : le trajet à jour, ou rien si le serveur
     * ne le propose plus. Lève une MotisException si le serveur n'a pas répondu.
     */
    suspend fun findAgain(motis: MotisClient, trip: FavoriteTrip): Itinerary? {
        val wanted = TripSignature.of(trip.itinerary)
        return motis.plan(trip.refreshRequest(), longWalk = trip.longWalk, wanted = trip.itinerary).itineraries
            .mapNotNull { savable(it, trip.from.here, trip.to.here) }
            .firstOrNull { TripSignature.of(it) == wanted }
    }

    /**
     * Quand le serveur ne propose plus un trajet (véhicule supprimé, ou correspondance devenue impossible), demande
     * où en est chacun de ses véhicules. Une étape dont le serveur ne dit rien est rendue « théorique » : son ancien
     * état enregistré ne vaut plus.
     */
    suspend fun checkVehicles(motis: MotisClient, trip: FavoriteTrip): Itinerary {
        val saved = trip.itinerary
        val legs = saved.legs.map { leg ->
            if (!leg.isTransit) return@map leg
            val fresh = try {
                motis.legState(leg)
            } catch (e: MotisException.Server) {
                // Ce véhicule seul est introuvable : les autres sont tout de même demandés.
                null
            }
            fresh ?: leg.copy(
                start = leg.scheduledStart,
                end = leg.scheduledEnd,
                status = RealtimeStatus(StatusKind.THEORETICAL),
            )
        }
        val first = legs.firstOrNull { it.isTransit } ?: return saved
        val last = legs.last { it.isTransit }
        return saved.copy(
            start = saved.scheduledStart + maxOf(0, first.start - first.scheduledStart),
            end = saved.scheduledEnd + maxOf(0, last.end - last.scheduledEnd),
            legs = legs,
        )
    }

    /** Ordre de l'accueil : les trajets à venir par ordre de départ, puis les trajets passés. */
    fun ordered(trips: List<FavoriteTrip>, now: Long): List<FavoriteTrip> =
        trips.sortedWith(compareBy<FavoriteTrip>({ it.isPast(now) }, { it.itinerary.start }))

    /** Vrai si le trajet est arrivé depuis plus de deux jours. */
    fun isExpired(trip: FavoriteTrip, now: Long): Boolean = now - trip.itinerary.end >= KEEP_AFTER_ARRIVAL_SECONDS
}
