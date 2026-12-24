// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.model

import java.net.URLDecoder
import java.text.Normalizer
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeParseException

/**
 * Recherche demandée par une autre application (The French Tchou), avec une gare
 * (`dirtyhurry://itineraire?gare=…&heure=…&sens=…`) ou deux (`…?de=…&a=…&heure=…&sens=…`).
 * Ce format est convenu avec l'autre application. L'ancien lien, `padpermi://itineraire…`, est lu de la même façon.
 */
data class SearchLink(
    /** Nom de la gare de départ, tel que l'autre application le connaît. Rien : à choisir par l'utilisateur. */
    val from: String?,
    /** Nom de la gare d'arrivée. Rien : à choisir par l'utilisateur. */
    val to: String?,
    /** Heure d'Occitanie (Europe/Paris). */
    val dateTime: LocalDateTime,
    /** Vrai : arriver à la gare avant cette heure. Faux : partir de la gare à cette heure. */
    val arriveBy: Boolean,
)

/** Arrêt proposé pour une gare demandée par un lien, avec ce qu'il faut pour juger s'il est le bon. */
data class StationCandidate(val place: Place, val rail: Boolean)

object SearchLinks {
    const val SCHEME = "dirtyhurry"

    /** Ancien nom de l'app, accepté le temps de la transition (ticket n° 84). Le manifeste le déclare aussi. */
    const val OLD_SCHEME = "padpermi"
    const val HOST = "itineraire"

    private val PREFIXES = listOf("$SCHEME://$HOST", "$OLD_SCHEME://$HOST")
    private const val MAX_NAME = 120

    /** Distance sous laquelle deux arrêts de même nom sont la même gare, vue par deux sources de données. */
    private const val SAME_STATION_METERS = 1000.0

    /** Écart le plus grand admis entre la date du lien et aujourd'hui, avant comme après. */
    private const val MAX_YEARS_AWAY = 1L

    /**
     * Lit un lien. Rend rien s'il est incomplet ou illisible, ou si sa date est à plus d'un an d'[today] :
     * l'app s'ouvre alors sur l'accueil. Deux gares de même nom (comparées par [normalize]) ne gardent que
     * le départ : l'arrivée reste à choisir.
     */
    fun parse(uri: String?, today: LocalDate = LocalDate.now(Formats.ZONE)): SearchLink? {
        if (uri == null) return null
        val prefix = PREFIXES.firstOrNull { uri.startsWith(it, ignoreCase = true) } ?: return null
        val rest = uri.substring(prefix.length)
        if (rest.isNotEmpty() && rest[0] != '?' && !rest.startsWith("/?")) return null
        val query = rest.substringAfter('?', "").substringBefore('#')
        val params = query.split('&').mapNotNull { part ->
            val key = part.substringBefore('=')
            val value = part.substringAfter('=', "")
            try {
                URLDecoder.decode(key, "UTF-8") to URLDecoder.decode(value, "UTF-8")
            } catch (e: IllegalArgumentException) {
                null
            }
        }.toMap()
        fun name(key: String): String? =
            params[key]?.replace(Regex("\\s+"), " ")?.trim()?.takeIf { it.length in 2..MAX_NAME }
        val dateTime = try {
            LocalDateTime.parse(params["heure"].orEmpty().trim())
        } catch (e: DateTimeParseException) {
            return null
        }
        val day = dateTime.toLocalDate()
        if (day.isBefore(today.minusYears(MAX_YEARS_AWAY)) || day.isAfter(today.plusYears(MAX_YEARS_AWAY))) return null
        val arriveBy = when (params["sens"]?.trim()?.lowercase()) {
            "arriver" -> true
            "partir" -> false
            else -> return null
        }
        // Deux gares (`de` et `a`) : il faut les deux. Sinon une seule (`gare`), rangée selon le sens.
        if (params.containsKey("de") || params.containsKey("a")) {
            val from = name("de") ?: return null
            val to = name("a") ?: return null
            return SearchLink(from, to.takeIf { normalize(it) != normalize(from) }, dateTime, arriveBy)
        }
        val station = name("gare") ?: return null
        return if (arriveBy) SearchLink(null, station, dateTime, true) else SearchLink(station, null, dateTime, false)
    }

    /** Nom ramené à l'essentiel : sans majuscules, accents ni tirets, « St » et « Ste » écrits en entier. */
    fun normalize(name: String): String =
        Normalizer.normalize(name, Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
            .split(' ')
            .joinToString(" ") { word ->
                when (word) {
                    "st" -> "saint"
                    "ste" -> "sainte"
                    else -> word
                }
            }

    /**
     * La gare que le lien désigne sans doute possible : un arrêt de même nom où des trains s'arrêtent.
     * Deux arrêts de même nom au même endroit comptent pour un. Dans tous les autres cas, rien :
     * c'est à l'utilisateur de choisir dans la liste.
     */
    fun obvious(station: String, candidates: List<StationCandidate>): Place? {
        val wanted = normalize(station)
        val same = candidates.filter { it.rail && normalize(it.place.name) == wanted }.map { it.place }
        val first = same.firstOrNull() ?: return null
        val oneStation = same.all {
            Formats.distanceMeters(GeoPoint(first.lat, first.lon), GeoPoint(it.lat, it.lon)) <= SAME_STATION_METERS
        }
        return first.takeIf { oneStation }
    }
}
