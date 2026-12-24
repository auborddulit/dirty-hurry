// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.ui.detail

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import androidx.core.content.FileProvider
import io.github.auborddulit.dirtyhurry.R
import io.github.auborddulit.dirtyhurry.model.CalendarEvent
import io.github.auborddulit.dirtyhurry.model.CalendarFile
import io.github.auborddulit.dirtyhurry.model.Formats
import io.github.auborddulit.dirtyhurry.model.Itinerary
import io.github.auborddulit.dirtyhurry.model.Leg
import io.github.auborddulit.dirtyhurry.model.VehicleKind
import io.github.auborddulit.dirtyhurry.ui.components.kindNameRes
import io.github.auborddulit.dirtyhurry.ui.components.lineName
import java.io.File
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Sortir un trajet de l'app : en texte à partager, ou en fichier pour l'agenda du téléphone. */
object TripExport {
    /** Doit correspondre à l'attribut « authorities » du fournisseur de fichiers, dans le manifeste. */
    private fun authority(context: Context): String = context.packageName + ".fichiers"

    private fun locale(context: Context): Locale = context.resources.configuration.locales[0]

    private fun duration(context: Context, seconds: Long): String {
        val (hours, minutes) = Formats.hoursAndMinutes(seconds)
        return if (hours > 0) context.getString(R.string.duration_hours_minutes, hours, minutes)
        else context.getString(R.string.duration_minutes, minutes)
    }

    /** « Lundi 14 déc. » */
    private fun day(context: Context, epochSeconds: Long): String =
        DateTimeFormatter.ofPattern("EEEE d MMM", locale(context)).format(Formats.localDate(epochSeconds))
            .replaceFirstChar { it.titlecase(locale(context)) }

    /** « Train TER », « Car 140 », « À pied ». */
    private fun legName(context: Context, leg: Leg): String =
        if (leg.isTransit) lineName(context, leg.line).ifBlank { context.getString(kindNameRes(leg.kind)) }
        else context.getString(kindNameRes(leg.kind))

    private fun track(context: Context, kind: VehicleKind, track: String): String = context.getString(
        if (kind == VehicleKind.TRAIN || kind == VehicleKind.METRO || kind == VehicleKind.TRAM) R.string.track_rail else R.string.track_road,
        track,
    )

    /** « Train TER · 12:05 Villefranche → 12:52 Perpignan », avec la voie quand elle est connue. */
    private fun legLine(context: Context, leg: Leg): String {
        val from = leg.fromTrack?.let { context.getString(R.string.export_stop_track, leg.fromName, track(context, leg.kind, it)) }
            ?: leg.fromName
        return context.getString(
            R.string.export_leg, legName(context, leg), Formats.hourMinute(leg.start), from, Formats.hourMinute(leg.end), leg.toName,
        )
    }

    /** Les étapes, une par ligne ; entre deux véhicules, la durée de la correspondance. */
    private fun legLines(context: Context, legs: List<Leg>, withTransfers: Boolean): List<String> = buildList {
        var previous: Leg? = null
        legs.forEach { leg ->
            val before = previous
            if (withTransfers && before != null) {
                val minutes = ((leg.start - before.end) / 60).toInt()
                if (minutes >= 1) add(context.getString(R.string.export_transfer, leg.fromName, minutes))
            }
            add(legLine(context, leg))
            previous = leg
        }
    }

    fun shareText(context: Context, itinerary: Itinerary, fromName: String, toName: String): String {
        val legs = detailLegs(itinerary)
        return buildList {
            add(context.getString(R.string.route_from_to, fromName, toName))
            add(
                context.getString(
                    R.string.export_when,
                    day(context, itinerary.start),
                    Formats.hourMinute(itinerary.start),
                    Formats.hourMinute(itinerary.end),
                    duration(context, itinerary.durationSeconds),
                ),
            )
            add("")
            addAll(legLines(context, legs, withTransfers = false))
            add("")
            add(context.getString(R.string.export_times_note))
            add(context.getString(R.string.export_sent_from))
        }.joinToString("\n")
    }

    /** Ouvre le choix de partage du téléphone, avec le trajet en texte. */
    fun share(context: Context, text: String) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        try {
            context.startActivity(Intent.createChooser(send, null))
        } catch (_: ActivityNotFoundException) {
            // Aucun moyen de partager sur ce téléphone : rien à faire.
        }
    }

    /**
     * Un rendez-vous par véhicule (ou un seul pour un trajet entièrement à pied ou à vélo). Chacun porte le
     * résumé du voyage entier, à la manière de The French Tchou : départ, arrivée, durée, puis les étapes.
     */
    fun calendarEvents(context: Context, itinerary: Itinerary, fromName: String, toName: String): List<CalendarEvent> {
        val vehicles = itinerary.legs.filter { it.isTransit }
        val route = context.getString(R.string.route_from_to, fromName, toName)
        val journey = buildList {
            add(context.getString(R.string.calendar_your_trip))
            add(route)
            add(context.getString(R.string.calendar_departure, day(context, itinerary.start).replaceFirstChar { it.lowercase() }, Formats.hourMinute(itinerary.start)))
            add(context.getString(R.string.calendar_arrival, Formats.hourMinute(itinerary.end)))
            add(context.getString(R.string.calendar_duration, duration(context, itinerary.durationSeconds)))
            add("")
            addAll(legLines(context, vehicles.ifEmpty { itinerary.legs }, withTransfers = true))
        }
        val id = Integer.toHexString((itinerary.id + itinerary.start).hashCode())
        if (vehicles.isEmpty()) {
            return listOf(CalendarEvent("dirtyhurry-$id@dirtyhurry", itinerary.start, itinerary.end, route, fromName, journey.joinToString("\n")))
        }
        return vehicles.mapIndexed { index, leg ->
            val head = buildList {
                if (vehicles.size > 1) add(context.getString(R.string.calendar_step, index + 1, vehicles.size))
                if (leg.headsign.isNotBlank()) add(context.getString(R.string.calendar_direction, leg.headsign))
                if (isNotEmpty()) add("")
            }
            CalendarEvent(
                uid = "dirtyhurry-$id-$index@dirtyhurry",
                start = leg.start,
                end = leg.end,
                title = context.getString(R.string.calendar_event_title, legName(context, leg), leg.fromName, leg.toName),
                location = leg.fromTrack?.let { context.getString(R.string.export_stop_track, leg.fromName, track(context, leg.kind, it)) }
                    ?: leg.fromName,
                description = (head + journey).joinToString("\n"),
            )
        }
    }

    /**
     * Ouvre l'agenda du téléphone sur un nouveau rendez-vous déjà rempli ; l'utilisateur n'a plus qu'à l'enregistrer.
     * Un rendez-vous à la fois : beaucoup d'agendas ne lisent que le premier d'un fichier qui en contient plusieurs.
     * Aucune autorisation n'est nécessaire. Sans agenda qui sache le faire, le rendez-vous part en fichier calendrier.
     * Renvoie faux si rien ne peut l'ouvrir.
     */
    fun addToCalendar(context: Context, event: CalendarEvent): Boolean {
        try {
            context.startActivity(insertIntent(event))
            return true
        } catch (_: ActivityNotFoundException) {
            // Pas d'agenda qui accepte un rendez-vous tout prêt : on essaie le fichier.
        }
        return openCalendarFile(context, event)
    }

    fun insertIntent(event: CalendarEvent): Intent = Intent(Intent.ACTION_INSERT)
        .setData(CalendarContract.Events.CONTENT_URI)
        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, event.start * 1000)
        .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, event.end * 1000)
        .putExtra(CalendarContract.Events.TITLE, event.title)
        .putExtra(CalendarContract.Events.EVENT_LOCATION, event.location)
        .putExtra(CalendarContract.Events.DESCRIPTION, event.description)

    /** Écrit un fichier calendrier d'un seul rendez-vous et le confie à une application qui sait l'ouvrir. */
    private fun openCalendarFile(context: Context, event: CalendarEvent): Boolean {
        val content = CalendarFile.build(listOf(event), System.currentTimeMillis() / 1000)
        val folder = File(context.cacheDir, "calendar").apply { mkdirs() }
        val file = File(folder, "trajet-dirtyhurry.ics").apply { writeText(content, Charsets.UTF_8) }
        val uri = FileProvider.getUriForFile(context, authority(context), file)
        val view = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "text/calendar").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try {
            context.startActivity(view)
            return true
        } catch (_: ActivityNotFoundException) {
            // Pas d'agenda qui sache l'ouvrir : on propose le fichier aux autres applications.
        }
        val send = Intent(Intent.ACTION_SEND).setType("text/calendar").putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return try {
            context.startActivity(Intent.createChooser(send, null))
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }
}
