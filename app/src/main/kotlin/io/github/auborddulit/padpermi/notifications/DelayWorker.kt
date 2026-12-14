// Padpermi — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.padpermi.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.auborddulit.padpermi.MainActivity
import io.github.auborddulit.padpermi.PadpermiApp
import io.github.auborddulit.padpermi.R
import io.github.auborddulit.padpermi.data.LocaleHelper
import io.github.auborddulit.padpermi.model.Delays
import io.github.auborddulit.padpermi.model.Formats
import io.github.auborddulit.padpermi.model.LineChoices
import io.github.auborddulit.padpermi.model.PlanRequest
import io.github.auborddulit.padpermi.model.RealtimeStatus
import io.github.auborddulit.padpermi.model.StatusKind
import io.github.auborddulit.padpermi.motis.MotisException
import io.github.auborddulit.padpermi.ui.components.lineName
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/** Met en route ou arrête la vérification périodique, selon le réglage. */
object DelayScheduler {
    private const val WORK_NAME = "padpermi-delays"

    fun sync(context: Context, enabled: Boolean) {
        val manager = WorkManager.getInstance(context)
        if (!enabled) {
            manager.cancelUniqueWork(WORK_NAME)
            return
        }
        // 15 minutes : c'est le plus court intervalle qu'Android autorise.
        val request = PeriodicWorkRequestBuilder<DelayWorker>(15, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        manager.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }
}

/** Texte d'une alerte, déjà traduit. */
private data class AlertText(val title: String, val text: String)

/**
 * Vérifie l'état des favoris en arrière-plan et prévient en cas de retard d'au moins 5 minutes
 * ou de suppression. L'app le fait elle-même : il n'y a pas de serveur de notifications.
 */
class DelayWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as PadpermiApp
        val store = app.store
        if (!store.settings.value.notifications) return Result.success()
        val context = LocaleHelper.wrap(applicationContext)
        val now = System.currentTimeMillis() / 1000
        val candidates = ArrayList<DelayCheck.Candidate<AlertText>>()

        try {
            for (stop in store.favoriteStops.value) {
                val id = stop.id ?: continue
                // Seules les lignes et directions cochées pour cet arrêt donnent lieu à une alerte.
                val hidden = store.hiddenLines.value[stop.key].orEmpty()
                val board = app.motis.departures(id, stop.name, count = if (hidden.isEmpty()) 10 else 30)
                for (departure in LineChoices.visible(board.departures, hidden)) {
                    val line = lineName(context, departure.line)
                    val text = when (departure.status.kind) {
                        StatusKind.LATE -> AlertText(
                            context.getString(R.string.notif_late_title, line, departure.status.delayMinutes),
                            context.getString(
                                R.string.notif_stop_late_text, board.stopName,
                                Formats.hourMinute(departure.time), Formats.hourMinute(departure.scheduledTime),
                                departure.destination,
                            ),
                        )
                        StatusKind.CANCELLED -> AlertText(
                            context.getString(R.string.notif_cancelled_title, line),
                            context.getString(
                                R.string.notif_stop_cancelled_text, board.stopName,
                                Formats.hourMinute(departure.scheduledTime), departure.destination,
                            ),
                        )
                        else -> continue
                    }
                    candidates += DelayCheck.Candidate(
                        key = "stop|${stop.key}|${departure.tripId}|${departure.scheduledTime}",
                        departure = departure.scheduledTime,
                        status = departure.status,
                        payload = text,
                    )
                }
            }

            val nowLocal = Formats.localDateTime(now)
            val nowMinutes = nowLocal.hour * 60 + nowLocal.minute
            for (trip in store.favoriteTrips.value) {
                if (!DelayCheck.isInTripWindow(trip.usualDepartureMinutes, nowMinutes)) continue
                val result = app.motis.plan(PlanRequest(trip.from, trip.to, now, arriveBy = false, modes = trip.modes, via = trip.via))
                // Parmi les trajets proposés, on suit celui qui part le plus près de l'heure habituelle.
                val itinerary = result.itineraries.minByOrNull { itinerary ->
                    val start = Formats.localDateTime(itinerary.scheduledStart)
                    abs(start.hour * 60 + start.minute - trip.usualDepartureMinutes)
                } ?: continue
                val status = Delays.itineraryStatus(itinerary.legs)
                val line = lineName(context, status.line)
                val title = context.getString(R.string.route_from_to, trip.from.name, trip.to.name)
                val text = when (status.kind) {
                    StatusKind.LATE -> context.getString(
                        R.string.notif_trip_late_text, line, status.delayMinutes, Formats.hourMinute(itinerary.start),
                    )
                    StatusKind.CANCELLED -> context.getString(R.string.notif_trip_cancelled_text, line)
                    else -> continue
                }
                candidates += DelayCheck.Candidate(
                    key = "trip|${trip.key}|${itinerary.scheduledStart}",
                    departure = itinerary.scheduledStart,
                    status = RealtimeStatus(status.kind, status.delayMinutes),
                    payload = AlertText(title, text),
                )
            }
        } catch (e: MotisException) {
            // Pas de réseau ou serveur indisponible : on réessaiera à la prochaine vérification.
        }

        val decision = DelayCheck.decide(candidates, store.notified, now)
        store.notified = decision.remembered
        decision.alerts.forEach { notify(it.key, it.payload) }
        return Result.success()
    }

    private fun notify(key: String, alert: AlertText) {
        val context = applicationContext
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val localized = LocaleHelper.wrap(context)
        val manager = NotificationManagerCompat.from(context)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL, localized.getString(R.string.notif_channel_name), NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { description = localized.getString(R.string.notif_channel_description) },
        )
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(alert.title)
            .setContentText(alert.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(alert.text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        manager.notify(key.hashCode(), notification)
    }

    private companion object {
        const val CHANNEL = "delays"
    }
}
