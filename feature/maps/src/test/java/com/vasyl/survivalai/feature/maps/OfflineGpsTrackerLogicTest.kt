package com.vasyl.survivalai.feature.maps

import android.location.LocationManager
import com.vasyl.survivalai.core.common.model.GpsTelemetry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineGpsTrackerLogicTest {

    @Test
    fun `approximate permission mode excludes gps provider from last known lookup`() {
        val providers = lastKnownLocationProviders(LocationPermissionMode.Approximate)

        assertEquals(
            listOf(LocationManager.PASSIVE_PROVIDER, LocationManager.NETWORK_PROVIDER),
            providers,
        )
        assertFalse(providers.contains(LocationManager.GPS_PROVIDER))
    }

    @Test
    fun `precise permission mode prefers gps provider for last known lookup`() {
        val providers = lastKnownLocationProviders(LocationPermissionMode.Precise)

        assertEquals(LocationManager.GPS_PROVIDER, providers.first())
        assertTrue(providers.contains(LocationManager.NETWORK_PROVIDER))
    }

    @Test
    fun `resolve location permission mode prefers precise access when available`() {
        assertEquals(
            LocationPermissionMode.Precise,
            resolveLocationPermissionMode(preciseGranted = true, approximateGranted = true),
        )
        assertEquals(
            LocationPermissionMode.Approximate,
            resolveLocationPermissionMode(preciseGranted = false, approximateGranted = true),
        )
        assertEquals(
            LocationPermissionMode.None,
            resolveLocationPermissionMode(preciseGranted = false, approximateGranted = false),
        )
    }

    @Test
    fun `tracking policy tightens update cadence for follow and navigation modes`() {
        val passive = resolveTrackingPolicy(GpsTrackingMode.Passive)
        val follow = resolveTrackingPolicy(GpsTrackingMode.Follow)
        val navigation = resolveTrackingPolicy(GpsTrackingMode.Navigation)

        assertEquals(4_000L, passive.minUpdateIntervalMs)
        assertEquals(8f, passive.minUpdateDistanceMeters)
        assertEquals(1_500L, follow.minUpdateIntervalMs)
        assertEquals(3f, follow.minUpdateDistanceMeters)
        assertEquals(1_000L, navigation.minUpdateIntervalMs)
        assertEquals(1f, navigation.minUpdateDistanceMeters)
    }

    @Test
    fun `gps status label tells user when only approximate access is granted`() {
        val label = resolveGpsStatusLabel(
            telemetry = GpsTelemetry(
                permissionGranted = true,
                precisePermissionGranted = false,
                providerEnabled = true,
                trackingActive = false,
            ),
            permissionMode = LocationPermissionMode.Approximate,
        )

        assertEquals("Precise location required for GNSS tracking", label)
    }

    @Test
    fun `gps status label distinguishes disabled services from permission issues`() {
        val label = resolveGpsStatusLabel(
            telemetry = GpsTelemetry(
                permissionGranted = true,
                precisePermissionGranted = true,
                providerEnabled = false,
                trackingActive = false,
            ),
            permissionMode = LocationPermissionMode.Precise,
        )

        assertEquals("Enable GPS to acquire an offline fix", label)
    }

    @Test
    fun `unavailable precise location state clears stale live fix`() {
        val staleTelemetry = GpsTelemetry(
            permissionGranted = true,
            precisePermissionGranted = true,
            providerEnabled = true,
            latitude = 49.2827,
            longitude = -123.1207,
            lastFixEpochMillis = 1_000L,
        )

        assertTrue(
            shouldClearUnavailableLocationFix(
                telemetry = staleTelemetry,
                permissionMode = LocationPermissionMode.None,
                providerEnabled = true,
            ),
        )
        assertTrue(
            shouldClearUnavailableLocationFix(
                telemetry = staleTelemetry,
                permissionMode = LocationPermissionMode.Precise,
                providerEnabled = false,
            ),
        )
        assertTrue(
            shouldClearUnavailableLocationFix(
                telemetry = staleTelemetry,
                permissionMode = LocationPermissionMode.Approximate,
                providerEnabled = true,
            ),
        )
    }
}
