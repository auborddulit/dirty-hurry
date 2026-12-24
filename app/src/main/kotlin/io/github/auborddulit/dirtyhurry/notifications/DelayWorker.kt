// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.notifications

import android.Manifest
import android.annotation.SuppressLint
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
import io.github.auborddulit.dirtyhurry.MainActivity
import io.github.auborddulit.dirtyhurry.DirtyHurryApp
import io.github.auborddulit.dirtyhurry.R
import io.github.auborddulit.dirtyhurry.data.FavoriteTrips
import io.github.auborddulit.dirtyhurry.data.LocaleHelper
import io.github.auborddulit.dirtyhurry.model.Delays
import io.github.auborddulit.dirtyhurry.model.Formats
import io.github.auborddulit.dirtyhurry.model.LineChoices
import io.github.auborddulit.dirtyhurry.model.RealtimeStatus
import io.github.auborddulit.dirtyhurry.model.StatusKind
import io.github.auborddulit.dirtyhurry.motis.MotisException
import io.github.auborddulit.dirtyhurry.ui.components.cancelledRes
import io.github.auborddulit.dirtyhurry.ui.components.lineName
import java.util.concurrent.TimeUnit

/** Met en route ou arrête la vérification périodique, selon le réglage. */
object DelayScheduler {
    private const val WORK_NAME = "dirtyhurry-delays"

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
        val app = applicationContext as DirtyHurryApp
        val store = app.store
        if (!store.settings.value.notifications) return Result.success()
        // Notifications bloquées par le téléphone : rien à demander au serveur, rien à noter comme envoyé.
        if (!canNotify()) return Result.success()
        val context = LocaleHelper.wrap(applicationContext)
        val now = System.currentTimeMillis() / 1000
        val candidates = ArrayList<DelayCheck.Candidate<AlertText>>()

        // Une erreur sur un favori n'empêche pas les alertes des autres : chacun est demandé à part, et ce qui n'a pas
        // répondu sera redemandé à la prochaine vérification.
        for (stop in store.favoriteStops.value) {
            val id = stop.id ?: continue
            // Seules les lignes et directions cochées pour cet arrêt donnent lieu à une alerte.
            val hidden = store.hiddenLines.value[stop.key].orEmpty()
            val board = try {
                // Depuis 30 minutes, pour les suppressions annoncées après l'heure prévue.
                app.motis.departures(
                    id, stop.name, count = if (hidden.isEmpty()) 10 else 30,
                    since = now - DelayCheck.CANCELLED_GRACE_SECONDS,
                    windowSeconds = DelayCheck.CANCELLED_GRACE_SECONDS + DelayCheck.LOOK_AHEAD_SECONDS,
                )
            } catch (e: MotisException) {
                continue
            }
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
                        context.getString(
                            cancelledRes(departure.line, R.string.notif_cancelled_title, R.string.notif_cancelled_title_feminine), line,
                        ),
                        context.getString(
                            R.string.notif_stop_cancelled_text, board.stopName,
                            Formats.hourMinute(departure.scheduledTime), departure.destination,
                        ),
                    )
                    else -> continue
                }
                candidates += DelayCheck.departureCandidate(
                    key = "stop|${stop.key}|${departure.tripId}|${departure.scheduledTime}",
                    scheduled = departure.scheduledTime,
                    actual = departure.time,
                    status = departure.status,
                    payload = text,
                )
            }
        }

        for (trip in store.favoriteTrips.value) {
            // Seulement ce trajet, le jour prévu, autour de ses heures.
            if (!DelayCheck.isTripToCheck(trip.itinerary, now)) continue
            val itinerary = try {
                // Plus proposé : on demande où en est chacun de ses véhicules.
                FavoriteTrips.findAgain(app.motis, trip) ?: FavoriteTrips.checkVehicles(app.motis, trip)
            } catch (e: MotisException) {
                continue
            }
            val status = Delays.itineraryStatus(itinerary.legs)
            val line = lineName(context, status.line)
            val title = context.getString(R.string.route_from_to, trip.fromName, trip.toName)
            val text = when (status.kind) {
                StatusKind.LATE -> context.getString(
                    R.string.notif_trip_late_text, line, status.delayMinutes, Formats.hourMinute(itinerary.start),
                )
                StatusKind.CANCELLED -> context.getString(
                    cancelledRes(status.line, R.string.notif_trip_cancelled_text, R.string.notif_trip_cancelled_text_feminine), line,
                )
                else -> continue
            }
            candidates += DelayCheck.tripCandidate(
                key = "trip|${trip.key}",
                saved = trip.itinerary,
                fresh = itinerary,
                status = RealtimeStatus(status.kind, status.delayMinutes),
                payload = AlertText(title, text),
            )
        }

        val decision = DelayCheck.decide(candidates, store.notified, now)
        store.notified = decision.remembered
        decision.alerts.forEach { notify(it.key, it.payload) }
        return Result.success()
    }

    /** Vrai si Android laisse passer les alertes : autorisation, réglage du téléphone et catégorie « Retards ». */
    private fun canNotify(): Boolean {
        val context = applicationContext
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        val manager = NotificationManagerCompat.from(context)
        return manager.areNotificationsEnabled() &&
            manager.getNotificationChannelCompat(CHANNEL)?.importance != NotificationManagerCompat.IMPORTANCE_NONE
    }

    // L'autorisation est vérifiée par canNotify() avant tout appel au serveur ; Android ferme l'app si on la retire.
    @SuppressLint("MissingPermission")
    private fun notify(key: String, alert: AlertText) {
        val context = applicationContext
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
