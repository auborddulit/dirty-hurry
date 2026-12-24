// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.model

/** Étiquettes « Le plus rapide », « Moins de correspondances », « Moins de marche » des trajets proposés. */
object TripLabels {

    fun walkSeconds(itinerary: Itinerary): Long =
        itinerary.legs.filter { it.kind == VehicleKind.WALK }.sumOf { it.durationSeconds }

    /** Plus le nombre est petit, mieux le trajet répond à la préférence. Les durées sont comparées à la minute. */
    private fun score(preference: TripPreference, itinerary: Itinerary): Long = when (preference) {
        TripPreference.FASTEST -> Formats.hoursAndMinutes(itinerary.durationSeconds).let { it.first * 60L + it.second }
        TripPreference.FEWEST_TRANSFERS -> itinerary.transfers.toLong()
        TripPreference.LEAST_WALKING -> Formats.hoursAndMinutes(walkSeconds(itinerary)).let { it.first * 60L + it.second }
    }

    /**
     * Pour chaque trajet (par identifiant), les étiquettes qu'il gagne. Une étiquette n'est donnée que si elle
     * distingue vraiment un trajet : pas d'étiquette quand tous sont à égalité. En cas d'égalité entre les
     * meilleurs, c'est le premier de la liste qui la porte.
     */
    fun labels(itineraries: List<Itinerary>): Map<String, List<TripPreference>> {
        if (itineraries.size < 2) return emptyMap()
        val result = LinkedHashMap<String, MutableList<TripPreference>>()
        for (preference in TripPreference.entries) {
            val scores = itineraries.map { score(preference, it) }
            val best = scores.min()
            if (best == scores.max()) continue
            val winner = itineraries[scores.indexOf(best)]
            result.getOrPut(winner.id) { mutableListOf() }.add(preference)
        }
        return result
    }

    /**
     * Étiquettes à écrire sur chaque carte. Le trajet conseillé (voir [preferred]) porte toujours, en premier,
     * l'étiquette de la préférence choisie, même à égalité ou seul dans la liste ; les autres étiquettes suivent
     * la règle de [labels].
     */
    fun forCards(itineraries: List<Itinerary>, preference: TripPreference): Map<String, List<TripLabel>> {
        val result = LinkedHashMap<String, List<TripLabel>>()
        labels(itineraries).forEach { (id, won) -> result[id] = won.map { TripLabel(it, recommended = false) } }
        val preferred = preferred(itineraries, preference) ?: return result
        result[preferred] = listOf(TripLabel(preference, recommended = true)) +
            result[preferred].orEmpty().filter { it.preference != preference }
        return result
    }

    /** Le trajet à mettre en avant : le meilleur selon la préférence, le premier en cas d'égalité. */
    fun preferred(itineraries: List<Itinerary>, preference: TripPreference): String? =
        itineraries.minByOrNull { score(preference, it) }?.id
}

/** Une étiquette d'une carte de trajet ; [recommended] : celle de la préférence, sur le trajet conseillé. */
data class TripLabel(val preference: TripPreference, val recommended: Boolean)
