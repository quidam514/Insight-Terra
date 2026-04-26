package com.vasyl.survivalai.feature.maps

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.GnssStatus
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.core.location.LocationListenerCompat
import com.vasyl.survivalai.core.common.model.GpsTelemetry
import com.vasyl.survivalai.core.common.model.LocationSnapshot
import com.vasyl.survivalai.core.common.model.isValidLocationSnapshot
import com.vasyl.survivalai.core.common.model.toLocationSnapshotOrNull
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

@Singleton
class OfflineGpsTracker @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val locationManager = context.getSystemService(LocationManager::class.java)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _telemetry = MutableStateFlow(buildIdleTelemetry())
    val telemetry: StateFlow<GpsTelemetry> = _telemetry.asStateFlow()

    private var trackingRequested = false
    private var callbacksRegistered = false
    private var trackingMode = GpsTrackingMode.Passive

    private val locationListener = LocationListenerCompat { location ->
        val snapshot = location.toSnapshot().takeIf(LocationSnapshot::isValidLocationSnapshot)
            ?: return@LocationListenerCompat
        _telemetry.update { current ->
            current.copy(
                latitude = snapshot.latitude,
                longitude = snapshot.longitude,
                accuracyMeters = location.accuracy.takeIf { location.hasAccuracy() },
                speedMetersPerSecond = location.speed.takeIf { location.hasSpeed() },
                bearingDegrees = location.bearing.takeIf { location.hasBearing() },
                altitudeMeters = snapshot.altitudeMeters,
                lastFixEpochMillis = snapshot.capturedAtEpochMillis,
                statusLabel = when {
                    current.satellitesUsed > 0 -> "GNSS lock acquired"
                    current.providerEnabled -> "GPS fix acquired"
                    else -> "GPS provider offline"
                },
            )
        }
    }

    private val gnssCallback = object : GnssStatus.Callback() {
        override fun onStarted() {
            _telemetry.update { current ->
                current.copy(statusLabel = if (current.providerEnabled) "Searching for satellites" else "GPS disabled")
            }
        }

        override fun onStopped() {
            val permissionMode = locationPermissionMode()
            _telemetry.update { current ->
                current.copy(
                    statusLabel = resolveGpsStatusLabel(
                        telemetry = current.copy(trackingActive = false),
                        permissionMode = permissionMode,
                    ),
                )
            }
        }

        override fun onSatelliteStatusChanged(status: GnssStatus) {
            val inView = status.satelliteCount
            val used = buildList {
                for (index in 0 until status.satelliteCount) {
                    if (status.usedInFix(index)) add(index)
                }
            }.size

            _telemetry.update { current ->
                val updated = current.copy(
                    satellitesInView = inView,
                    satellitesUsed = used,
                )
                updated.copy(
                    statusLabel = resolveGpsStatusLabel(
                        telemetry = updated,
                        permissionMode = locationPermissionMode(),
                    ),
                )
            }
        }
    }

    fun refreshState() {
        val permissionMode = locationPermissionMode()
        val providerEnabled = isGpsProviderEnabled()
        if (callbacksRegistered && (permissionMode != LocationPermissionMode.Precise || !providerEnabled)) {
            unregisterCallbacks()
        }
        _telemetry.update { current ->
            val availabilityRefreshed = current.copy(
                permissionGranted = permissionMode != LocationPermissionMode.None,
                precisePermissionGranted = permissionMode == LocationPermissionMode.Precise,
                providerEnabled = providerEnabled,
                trackingActive = callbacksRegistered,
            )
            val refreshed = if (
                shouldClearUnavailableLocationFix(
                    telemetry = availabilityRefreshed,
                    permissionMode = permissionMode,
                    providerEnabled = providerEnabled,
                )
            ) {
                availabilityRefreshed.clearLocationFix()
            } else {
                availabilityRefreshed
            }
            refreshed.copy(statusLabel = resolveGpsStatusLabel(refreshed, permissionMode))
        }
    }

    internal fun setTrackingMode(mode: GpsTrackingMode) {
        if (trackingMode == mode) return
        trackingMode = mode
        if (trackingRequested && callbacksRegistered) {
            restartTrackingWithCurrentPolicy()
        }
    }

    @SuppressLint("MissingPermission")
    fun startTracking() {
        trackingRequested = true
        refreshState()

        val permissionMode = locationPermissionMode()
        if (permissionMode == LocationPermissionMode.None) {
            refreshState()
            return
        }

        latestKnownLocation()?.let { location ->
            locationListener.onLocationChanged(location)
        }

        if (permissionMode != LocationPermissionMode.Precise) {
            refreshState()
            return
        }

        if (!isGpsProviderEnabled()) {
            refreshState()
            return
        }

        if (callbacksRegistered) {
            refreshState()
            return
        }

        registerCallbacks()
    }

    fun stopTracking() {
        if (!trackingRequested && !callbacksRegistered) {
            refreshState()
            return
        }

        trackingRequested = false
        unregisterCallbacks()
        refreshState()
    }

    fun currentSnapshotOrLastKnown(): LocationSnapshot? {
        refreshState()
        telemetry.value.toLocationSnapshotOrNull()?.let { return it }
        if (locationPermissionMode() != LocationPermissionMode.Precise || !isGpsProviderEnabled()) return null
        return latestKnownLocation()?.toSnapshot()
            ?.takeIf(LocationSnapshot::isValidLocationSnapshot)
    }

    @SuppressLint("MissingPermission")
    private fun latestKnownLocation(): Location? {
        val providers = lastKnownLocationProviders(locationPermissionMode())
        if (providers.isEmpty()) return null
        return providers.mapNotNull { provider ->
            runCatching { locationManager.getLastKnownLocation(provider) }.getOrNull()
        }.maxByOrNull { it.time }
    }

    private fun hasPreciseLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

    private fun hasApproximateLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

    private fun locationPermissionMode(): LocationPermissionMode = resolveLocationPermissionMode(
        preciseGranted = hasPreciseLocationPermission(),
        approximateGranted = hasApproximateLocationPermission(),
    )

    private fun isGpsProviderEnabled(): Boolean = runCatching {
        locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
    }.getOrDefault(false)

    private fun buildIdleTelemetry(): GpsTelemetry {
        val permissionMode = locationPermissionMode()
        val telemetry = GpsTelemetry(
            permissionGranted = permissionMode != LocationPermissionMode.None,
            precisePermissionGranted = permissionMode == LocationPermissionMode.Precise,
            providerEnabled = isGpsProviderEnabled(),
            trackingActive = callbacksRegistered,
            statusLabel = "",
        )
        return telemetry.copy(statusLabel = resolveGpsStatusLabel(telemetry, permissionMode))
    }

    private fun Location.toSnapshot(): LocationSnapshot = LocationSnapshot(
        latitude = latitude,
        longitude = longitude,
        accuracyMeters = accuracy.takeIf { hasAccuracy() },
        capturedAtEpochMillis = time.takeIf { it > 0L } ?: System.currentTimeMillis(),
        altitudeMeters = altitude.takeIf { hasAltitude() },
    )

    @SuppressLint("MissingPermission")
    private fun registerCallbacks() {
        val policy = resolveTrackingPolicy(trackingMode)
        locationManager.requestLocationUpdates(
            LocationManager.GPS_PROVIDER,
            policy.minUpdateIntervalMs,
            policy.minUpdateDistanceMeters,
            locationListener,
            Looper.getMainLooper(),
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            locationManager.registerGnssStatusCallback(
                ContextCompat.getMainExecutor(context),
                gnssCallback,
            )
        } else {
            locationManager.registerGnssStatusCallback(gnssCallback, mainHandler)
        }

        callbacksRegistered = true
        refreshState()
    }

    private fun restartTrackingWithCurrentPolicy() {
        unregisterCallbacks()
        startTracking()
    }

    private fun unregisterCallbacks() {
        if (!callbacksRegistered) return
        runCatching {
            locationManager.removeUpdates(locationListener)
        }
        runCatching {
            locationManager.unregisterGnssStatusCallback(gnssCallback)
        }
        callbacksRegistered = false
    }
}

internal enum class GpsTrackingMode {
    Passive,
    Follow,
    Navigation,
}

internal data class GpsTrackingPolicy(
    val minUpdateIntervalMs: Long,
    val minUpdateDistanceMeters: Float,
)

private const val PASSIVE_INTERVAL_MS = 4_000L
private const val PASSIVE_DISTANCE_METERS = 8f
private const val FOLLOW_INTERVAL_MS = 1_500L
private const val FOLLOW_DISTANCE_METERS = 3f
private const val NAVIGATION_INTERVAL_MS = 1_000L
private const val NAVIGATION_DISTANCE_METERS = 1f

internal fun resolveTrackingPolicy(mode: GpsTrackingMode): GpsTrackingPolicy = when (mode) {
    GpsTrackingMode.Passive -> GpsTrackingPolicy(
        minUpdateIntervalMs = PASSIVE_INTERVAL_MS,
        minUpdateDistanceMeters = PASSIVE_DISTANCE_METERS,
    )

    GpsTrackingMode.Follow -> GpsTrackingPolicy(
        minUpdateIntervalMs = FOLLOW_INTERVAL_MS,
        minUpdateDistanceMeters = FOLLOW_DISTANCE_METERS,
    )

    GpsTrackingMode.Navigation -> GpsTrackingPolicy(
        minUpdateIntervalMs = NAVIGATION_INTERVAL_MS,
        minUpdateDistanceMeters = NAVIGATION_DISTANCE_METERS,
    )
}

internal enum class LocationPermissionMode {
    None,
    Approximate,
    Precise,
}

internal fun resolveLocationPermissionMode(
    preciseGranted: Boolean,
    approximateGranted: Boolean,
): LocationPermissionMode = when {
    preciseGranted -> LocationPermissionMode.Precise
    approximateGranted -> LocationPermissionMode.Approximate
    else -> LocationPermissionMode.None
}

internal fun lastKnownLocationProviders(
    permissionMode: LocationPermissionMode,
): List<String> = when (permissionMode) {
    LocationPermissionMode.Precise -> listOf(
        LocationManager.GPS_PROVIDER,
        LocationManager.PASSIVE_PROVIDER,
        LocationManager.NETWORK_PROVIDER,
    )

    LocationPermissionMode.Approximate -> listOf(
        LocationManager.PASSIVE_PROVIDER,
        LocationManager.NETWORK_PROVIDER,
    )

    LocationPermissionMode.None -> emptyList()
}

internal fun resolveGpsStatusLabel(
    telemetry: GpsTelemetry,
    permissionMode: LocationPermissionMode,
): String = when {
    permissionMode == LocationPermissionMode.None -> "Location permission required"
    permissionMode != LocationPermissionMode.Precise -> "Precise location required for GNSS tracking"
    !telemetry.providerEnabled -> "Enable GPS to acquire an offline fix"
    telemetry.lastFixEpochMillis != null && telemetry.satellitesUsed > 0 -> "GNSS lock acquired"
    telemetry.lastFixEpochMillis != null -> "GPS fix acquired"
    telemetry.trackingActive && telemetry.satellitesInView > 0 -> "Tracking satellites"
    telemetry.trackingActive -> "Searching for satellites"
    else -> "GPS standby"
}

internal fun shouldClearUnavailableLocationFix(
    telemetry: GpsTelemetry,
    permissionMode: LocationPermissionMode,
    providerEnabled: Boolean,
): Boolean = telemetry.lastFixEpochMillis != null && (permissionMode != LocationPermissionMode.Precise || !providerEnabled)

private fun GpsTelemetry.clearLocationFix(): GpsTelemetry = copy(
    latitude = null,
    longitude = null,
    accuracyMeters = null,
    speedMetersPerSecond = null,
    bearingDegrees = null,
    altitudeMeters = null,
    lastFixEpochMillis = null,
    satellitesInView = 0,
    satellitesUsed = 0,
)
