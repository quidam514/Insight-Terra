package com.vasyl.survivalai.feature.maps

import com.vasyl.survivalai.core.common.model.GpsTelemetry
import com.vasyl.survivalai.core.common.model.calculateNavigationVector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MapNavigationReplayTest {
    @Test
    fun `begin navigation replay seeds simulated telemetry from live fix`() {
        val replay = beginNavigationReplay(
            seedTelemetry = GpsTelemetry(
                permissionGranted = true,
                precisePermissionGranted = true,
                providerEnabled = true,
                latitude = 49.2801,
                longitude = -123.1171,
                accuracyMeters = 5.5f,
                statusLabel = "Tracking",
            ),
            target = target(),
            routeMode = MapRouteMode.Drive,
            startedAtEpochMillis = 1_710_000_000_000L,
        )

        assertNotNull(replay)
        assertEquals(49.2801, replay?.telemetry?.latitude ?: 0.0, 0.0001)
        assertEquals(-123.1171, replay?.telemetry?.longitude ?: 0.0, 0.0001)
        assertEquals(MapRouteMode.Drive.averageSpeedMetersPerSecond.toFloat(), replay?.telemetry?.speedMetersPerSecond ?: 0f)
        assertTrue(replay?.telemetry?.statusLabel.orEmpty().contains("Route simulation"))
    }

    @Test
    fun `advance navigation replay moves closer to target`() {
        val replay = beginNavigationReplay(
            seedTelemetry = GpsTelemetry(
                permissionGranted = true,
                precisePermissionGranted = true,
                providerEnabled = true,
                latitude = 49.2801,
                longitude = -123.1171,
                accuracyMeters = 5.5f,
                statusLabel = "Tracking",
            ),
            target = target(),
            routeMode = MapRouteMode.Cycle,
            startedAtEpochMillis = 1_710_000_000_000L,
        )!!

        val nextReplay = advanceNavigationReplay(
            state = replay,
            intervalMillis = 2_000L,
            updatedAtEpochMillis = 1_710_000_002_000L,
        )

        val initialDistance = calculateNavigationVector(
            latitudeA = replay.telemetry.latitude ?: 0.0,
            longitudeA = replay.telemetry.longitude ?: 0.0,
            latitudeB = replay.target.latitude,
            longitudeB = replay.target.longitude,
        ).distanceMeters
        val nextDistance = calculateNavigationVector(
            latitudeA = nextReplay.telemetry.latitude ?: 0.0,
            longitudeA = nextReplay.telemetry.longitude ?: 0.0,
            latitudeB = nextReplay.target.latitude,
            longitudeB = nextReplay.target.longitude,
        ).distanceMeters

        assertTrue(nextDistance < initialDistance)
        assertTrue(nextReplay.arrived.not())
        assertTrue(nextReplay.telemetry.statusLabel.contains("remaining"))
    }

    @Test
    fun `advance navigation replay snaps to target when arrival threshold is crossed`() {
        val replay = beginNavigationReplay(
            seedTelemetry = GpsTelemetry(
                permissionGranted = true,
                precisePermissionGranted = true,
                providerEnabled = true,
                latitude = 49.28268,
                longitude = -123.12068,
                accuracyMeters = 5.5f,
                statusLabel = "Tracking",
            ),
            target = target(),
            routeMode = MapRouteMode.Walk,
            startedAtEpochMillis = 1_710_000_000_000L,
        )!!

        val nextReplay = advanceNavigationReplay(
            state = replay,
            intervalMillis = 10_000L,
            updatedAtEpochMillis = 1_710_000_010_000L,
        )

        assertTrue(nextReplay.arrived)
        assertEquals(target().latitude, nextReplay.telemetry.latitude ?: 0.0, 0.0001)
        assertEquals(target().longitude, nextReplay.telemetry.longitude ?: 0.0, 0.0001)
        assertEquals("Arrived", nextReplay.toUi().label)
    }

    private fun target() = MapPlaceSelection(
        title = "Ridge Camp",
        latitude = 49.2827,
        longitude = -123.1207,
        source = MapPlaceSource.SavedLocation,
    )
}
