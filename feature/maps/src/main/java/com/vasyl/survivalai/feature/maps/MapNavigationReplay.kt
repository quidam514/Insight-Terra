package com.vasyl.survivalai.feature.maps

import com.vasyl.survivalai.core.common.model.GpsTelemetry
import com.vasyl.survivalai.core.common.model.calculateNavigationVector
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

internal data class NavigationReplayState(
    val target: MapPlaceSelection,
    val routeMode: MapRouteMode,
    val telemetry: GpsTelemetry,
    val initialDistanceMeters: Double,
    val arrived: Boolean = false,
)

data class NavigationReplayUi(
    val label: String,
    val detailLabel: String,
    val progressFraction: Float,
)

internal fun beginNavigationReplay(
    seedTelemetry: GpsTelemetry,
    target: MapPlaceSelection,
    routeMode: MapRouteMode,
    startedAtEpochMillis: Long = System.currentTimeMillis(),
): NavigationReplayState? {
    val latitude = seedTelemetry.latitude ?: return null
    val longitude = seedTelemetry.longitude ?: return null
    val vector = calculateNavigationVector(
        latitudeA = latitude,
        longitudeA = longitude,
        latitudeB = target.latitude,
        longitudeB = target.longitude,
    )
    val initialDistance = vector.distanceMeters.coerceAtLeast(0.0)
    val arrived = initialDistance <= NAVIGATION_REPLAY_ARRIVAL_THRESHOLD_METERS
    val replayTelemetry = seedTelemetry.copy(
        latitude = if (arrived) target.latitude else latitude,
        longitude = if (arrived) target.longitude else longitude,
        accuracyMeters = seedTelemetry.accuracyMeters ?: DEFAULT_REPLAY_ACCURACY_METERS,
        speedMetersPerSecond = if (arrived) 0f else routeMode.averageSpeedMetersPerSecond.toFloat(),
        bearingDegrees = vector.bearingDegrees.toFloat(),
        lastFixEpochMillis = startedAtEpochMillis,
        statusLabel = replayStatusLabel(
            remainingDistanceMeters = if (arrived) 0.0 else initialDistance,
            arrived = arrived,
        ),
    )
    return NavigationReplayState(
        target = target,
        routeMode = routeMode,
        telemetry = replayTelemetry,
        initialDistanceMeters = initialDistance,
        arrived = arrived,
    )
}

internal fun advanceNavigationReplay(
    state: NavigationReplayState,
    intervalMillis: Long = NAVIGATION_REPLAY_STEP_INTERVAL_MS,
    updatedAtEpochMillis: Long = System.currentTimeMillis(),
): NavigationReplayState {
    if (state.arrived) {
        return state.copy(
            telemetry = state.telemetry.copy(
                speedMetersPerSecond = 0f,
                lastFixEpochMillis = updatedAtEpochMillis,
                statusLabel = replayStatusLabel(remainingDistanceMeters = 0.0, arrived = true),
            ),
        )
    }
    val latitude = state.telemetry.latitude ?: return state.copy(arrived = true)
    val longitude = state.telemetry.longitude ?: return state.copy(arrived = true)
    val vector = calculateNavigationVector(
        latitudeA = latitude,
        longitudeA = longitude,
        latitudeB = state.target.latitude,
        longitudeB = state.target.longitude,
    )
    val remainingDistance = vector.distanceMeters.coerceAtLeast(0.0)
    val stepMeters = (state.routeMode.averageSpeedMetersPerSecond * intervalMillis / 1_000.0)
        .coerceAtLeast(MINIMUM_REPLAY_STEP_METERS)

    if (remainingDistance <= NAVIGATION_REPLAY_ARRIVAL_THRESHOLD_METERS || stepMeters >= remainingDistance) {
        return state.copy(
            telemetry = state.telemetry.copy(
                latitude = state.target.latitude,
                longitude = state.target.longitude,
                speedMetersPerSecond = 0f,
                bearingDegrees = vector.bearingDegrees.toFloat(),
                lastFixEpochMillis = updatedAtEpochMillis,
                statusLabel = replayStatusLabel(remainingDistanceMeters = 0.0, arrived = true),
            ),
            arrived = true,
        )
    }

    val nextLocation = moveCoordinate(
        latitude = latitude,
        longitude = longitude,
        bearingDegrees = vector.bearingDegrees,
        distanceMeters = stepMeters,
    )
    val updatedVector = calculateNavigationVector(
        latitudeA = nextLocation.first,
        longitudeA = nextLocation.second,
        latitudeB = state.target.latitude,
        longitudeB = state.target.longitude,
    )
    return state.copy(
        telemetry = state.telemetry.copy(
            latitude = nextLocation.first,
            longitude = nextLocation.second,
            accuracyMeters = state.telemetry.accuracyMeters ?: DEFAULT_REPLAY_ACCURACY_METERS,
            speedMetersPerSecond = state.routeMode.averageSpeedMetersPerSecond.toFloat(),
            bearingDegrees = updatedVector.bearingDegrees.toFloat(),
            lastFixEpochMillis = updatedAtEpochMillis,
            statusLabel = replayStatusLabel(
                remainingDistanceMeters = updatedVector.distanceMeters.coerceAtLeast(0.0),
                arrived = false,
            ),
        ),
    )
}

internal fun NavigationReplayState.toUi(): NavigationReplayUi {
    val latitude = telemetry.latitude
    val longitude = telemetry.longitude
    val remainingDistance = if (latitude != null && longitude != null) {
        calculateNavigationVector(
            latitudeA = latitude,
            longitudeA = longitude,
            latitudeB = target.latitude,
            longitudeB = target.longitude,
        ).distanceMeters.coerceAtLeast(0.0)
    } else {
        initialDistanceMeters
    }
    val progressFraction = if (initialDistanceMeters <= NAVIGATION_REPLAY_ARRIVAL_THRESHOLD_METERS) {
        1f
    } else {
        (1.0 - (remainingDistance / initialDistanceMeters))
            .coerceIn(0.0, 1.0)
            .toFloat()
    }
    return NavigationReplayUi(
        label = if (arrived) "Arrived" else "${(progressFraction * 100).roundToInt()}%",
        detailLabel = if (arrived) {
            "Route simulation arrived at ${target.title}"
        } else {
            "Simulated fix | ${formatReplayDistance(remainingDistance)} remaining"
        },
        progressFraction = progressFraction,
    )
}

private fun replayStatusLabel(
    remainingDistanceMeters: Double,
    arrived: Boolean,
): String = if (arrived) {
    "Route simulation arrived"
} else {
    "Route simulation | ${formatReplayDistance(remainingDistanceMeters)} remaining"
}

private fun formatReplayDistance(distanceMeters: Double): String = when {
    distanceMeters >= 1_000.0 -> String.format(java.util.Locale.US, "%.1f km", distanceMeters / 1_000.0)
    else -> "${distanceMeters.roundToInt().coerceAtLeast(1)} m"
}

private fun moveCoordinate(
    latitude: Double,
    longitude: Double,
    bearingDegrees: Double,
    distanceMeters: Double,
): Pair<Double, Double> {
    val angularDistance = distanceMeters / EARTH_RADIUS_METERS
    val bearingRadians = Math.toRadians(bearingDegrees)
    val latitudeRadians = Math.toRadians(latitude)
    val longitudeRadians = Math.toRadians(longitude)

    val nextLatitude = asin(
        sin(latitudeRadians) * cos(angularDistance) +
            cos(latitudeRadians) * sin(angularDistance) * cos(bearingRadians),
    )
    val nextLongitude = longitudeRadians + atan2(
        sin(bearingRadians) * sin(angularDistance) * cos(latitudeRadians),
        cos(angularDistance) - sin(latitudeRadians) * sin(nextLatitude),
    )

    val normalizedLongitude = ((nextLongitude + (3 * PI)) % (2 * PI)) - PI
    return Math.toDegrees(nextLatitude) to Math.toDegrees(normalizedLongitude)
}

internal const val NAVIGATION_REPLAY_STEP_INTERVAL_MS = 1_000L
private const val EARTH_RADIUS_METERS = 6_371_000.0
private const val NAVIGATION_REPLAY_ARRIVAL_THRESHOLD_METERS = 18.0
private const val MINIMUM_REPLAY_STEP_METERS = 2.0
private const val DEFAULT_REPLAY_ACCURACY_METERS = 4f
