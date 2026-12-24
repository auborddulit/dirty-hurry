// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Déplacement des réponses d'exemple vers un autre jour, et heures attendues par le serveur (ticket n° 80).
 * Tout se compte à l'heure de Paris : les essais donnent le même résultat en hiver comme en été.
 */
internal object ReponsesExemple {
    private val PARIS = ZoneId.of("Europe/Paris")

    /** Jour d'enregistrement des réponses d'exemple, à l'heure d'hiver. */
    private val ENREGISTREES_LE = LocalDate.of(2026, 12, 14)

    /** Une heure universelle (« 2026-12-14T10:51:00Z »), ou une date seule suivie d'un « T » (dans les adresses web). */
    private val HORODATAGE = Regex("""(\d{4}-\d{2}-\d{2})T(\d{2}:\d{2}:\d{2}Z)?""")

    /**
     * Déplace [body] pour que le 14 décembre 2026 tombe au [jour], en gardant les mêmes heures à Paris :
     * un départ enregistré à 11:51 reste à 11:51, même si le [jour] est à l'heure d'été.
     */
    fun deplacer(body: String, jour: LocalDate): String {
        val ecart = ChronoUnit.DAYS.between(ENREGISTREES_LE, jour)
        return HORODATAGE.replace(body) { match ->
            val (date, heure) = match.destructured
            if (heure.isEmpty()) {
                LocalDate.parse(date).plusDays(ecart).toString() + "T"
            } else {
                Instant.parse(match.value).atZone(PARIS).plusDays(ecart).toInstant().toString()
            }
        }
    }

    /** L'heure universelle que l'app doit envoyer au serveur pour [heure]:[minute] à Paris, le [jour]. */
    fun heureUniverselle(jour: LocalDate, heure: Int, minute: Int): String =
        jour.atTime(heure, minute).atZone(PARIS).toInstant().toString()
}
