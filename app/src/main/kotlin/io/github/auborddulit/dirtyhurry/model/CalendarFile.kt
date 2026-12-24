// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.model

import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** Un rendez-vous du fichier calendrier. Les heures sont en secondes depuis 1970 (UTC). */
data class CalendarEvent(
    val uid: String,
    val start: Long,
    val end: Long,
    val title: String,
    val location: String,
    val description: String,
)

/**
 * Fabrique un fichier calendrier (format iCalendar, extension .ics) que l'application d'agenda du téléphone
 * sait ouvrir. Aucune autorisation n'est nécessaire : l'app ne touche pas elle-même à l'agenda.
 */
object CalendarFile {
    private val STAMP = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC)

    private fun stamp(epochSeconds: Long): String = STAMP.format(Instant.ofEpochSecond(epochSeconds))

    /** Protège les caractères qui ont un sens dans le format. */
    fun escape(text: String): String = text
        .replace("\\", "\\\\")
        .replace(";", "\\;")
        .replace(",", "\\,")
        .replace("\r\n", "\\n")
        .replace("\n", "\\n")

    /** Le format demande des lignes d'au plus 75 octets ; la suite d'une ligne commence par une espace. */
    fun fold(line: String): String {
        val out = StringBuilder()
        var bytes = 0
        var index = 0
        while (index < line.length) {
            val codePoint = line.codePointAt(index)
            val char = String(Character.toChars(codePoint))
            val size = char.toByteArray(Charsets.UTF_8).size
            if (bytes + size > 75) {
                out.append("\r\n ")
                bytes = 1
            }
            out.append(char)
            bytes += size
            index += Character.charCount(codePoint)
        }
        return out.toString()
    }

    fun build(events: List<CalendarEvent>, createdAt: Long): String {
        val lines = buildList {
            add("BEGIN:VCALENDAR")
            add("VERSION:2.0")
            add("PRODID:-//auborddulit//Dirty Hurry//FR")
            add("CALSCALE:GREGORIAN")
            add("METHOD:PUBLISH")
            events.forEach { event ->
                add("BEGIN:VEVENT")
                add("UID:" + escape(event.uid))
                add("DTSTAMP:" + stamp(createdAt))
                add("DTSTART:" + stamp(event.start))
                add("DTEND:" + stamp(maxOf(event.end, event.start + 60)))
                add("SUMMARY:" + escape(event.title))
                if (event.location.isNotBlank()) add("LOCATION:" + escape(event.location))
                if (event.description.isNotBlank()) add("DESCRIPTION:" + escape(event.description))
                // Un trajet n'empêche pas d'être joint : l'agenda ne marque pas ce temps comme occupé.
                add("TRANSP:TRANSPARENT")
                add("END:VEVENT")
            }
            add("END:VCALENDAR")
        }
        return lines.joinToString("\r\n", postfix = "\r\n") { fold(it) }
    }
}
