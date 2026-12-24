// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import io.github.auborddulit.dirtyhurry.model.GeoPoint
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume

/** Position du téléphone par le service de localisation d'Android, sans Google Play Services. */
object Locator {
    private const val FRESH_NANOS = 2 * 60 * 1_000_000_000L

    /** Pour suivre un trajet en cours, une position de plus de trente secondes est trop vieille. */
    const val LIVE_NANOS = 30 * 1_000_000_000L
    private const val TIMEOUT_MS = 20_000L
    private val PREFERRED = listOf("fused", LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    fun isEnabled(context: Context): Boolean =
        LocationManagerCompat.isLocationEnabled(context.getSystemService(LocationManager::class.java))

    /**
     * Dernière position que le téléphone connaît déjà, sans rien demander ni rien allumer.
     * Rien si l'autorisation de position n'a pas été donnée.
     */
    @SuppressLint("MissingPermission")
    fun lastKnown(context: Context): GeoPoint? {
        if (!hasPermission(context)) return null
        val manager = context.getSystemService(LocationManager::class.java) ?: return null
        return runCatching { manager.allProviders }.getOrDefault(emptyList())
            .mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.elapsedRealtimeNanos }
            ?.toPoint()
    }

    /** Renvoie la position actuelle, ou null si le téléphone n'a pas pu la donner à temps. */
    @SuppressLint("MissingPermission")
    suspend fun current(context: Context, maxAgeNanos: Long = FRESH_NANOS): GeoPoint? {
        if (!hasPermission(context)) return null
        val manager = context.getSystemService(LocationManager::class.java)
        val providers = PREFERRED.filter { name ->
            runCatching { manager.allProviders.contains(name) && manager.isProviderEnabled(name) }.getOrDefault(false)
        }
        if (providers.isEmpty()) return null

        val lastKnown = providers.mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.elapsedRealtimeNanos }
        if (lastKnown != null && SystemClock.elapsedRealtimeNanos() - lastKnown.elapsedRealtimeNanos < maxAgeNanos) {
            return lastKnown.toPoint()
        }

        val fresh: Location? = withTimeoutOrNull(TIMEOUT_MS) {
            suspendCancellableCoroutine { continuation ->
                val signal = CancellationSignal()
                val remaining = AtomicInteger(providers.size)
                continuation.invokeOnCancellation { signal.cancel() }
                providers.forEach { provider ->
                    LocationManagerCompat.getCurrentLocation(
                        manager, provider, signal, ContextCompat.getMainExecutor(context),
                    ) { location ->
                        val last = remaining.decrementAndGet() == 0
                        if (continuation.isActive && (location != null || last)) {
                            continuation.resume(location)
                            if (location != null) signal.cancel()
                        }
                    }
                }
            }
        }
        return (fresh ?: lastKnown)?.toPoint()
    }

    private fun Location.toPoint() = GeoPoint(latitude, longitude)
}
