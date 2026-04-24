package com.vasyl.survivalai.feature.maps

import com.vasyl.survivalai.core.data.preferences.AppPreferences
import org.junit.Assert.assertEquals
import org.junit.Test

class MapsTrackingModeTest {

    @Test
    fun `active navigation target forces navigation tracking mode`() {
        val mode = resolveMapsTrackingMode(
            preferences = AppPreferences(
                activeNavigationTargetId = 42L,
                followGpsOnMaps = false,
                backtrackEnabled = false,
            ),
            navigationSelectionOverride = null,
        )

        assertEquals(GpsTrackingMode.Navigation, mode)
    }

    @Test
    fun `navigation override forces navigation tracking mode`() {
        val mode = resolveMapsTrackingMode(
            preferences = AppPreferences(
                activeNavigationTargetId = null,
                followGpsOnMaps = false,
                backtrackEnabled = false,
            ),
            navigationSelectionOverride = MapPlaceSelection(
                title = "Dropped pin",
                subtitle = "Manual target",
                latitude = 49.2827,
                longitude = -123.1207,
                source = MapPlaceSource.DroppedPin,
                capturedAtEpochMillis = 1_710_000_000_000,
            ),
        )

        assertEquals(GpsTrackingMode.Navigation, mode)
    }

    @Test
    fun `follow gps or backtrack uses follow tracking mode`() {
        val followMode = resolveMapsTrackingMode(
            preferences = AppPreferences(
                followGpsOnMaps = true,
                backtrackEnabled = false,
            ),
            navigationSelectionOverride = null,
        )
        val backtrackMode = resolveMapsTrackingMode(
            preferences = AppPreferences(
                followGpsOnMaps = false,
                backtrackEnabled = true,
            ),
            navigationSelectionOverride = null,
        )

        assertEquals(GpsTrackingMode.Follow, followMode)
        assertEquals(GpsTrackingMode.Follow, backtrackMode)
    }

    @Test
    fun `idle map falls back to passive tracking mode`() {
        val mode = resolveMapsTrackingMode(
            preferences = AppPreferences(
                followGpsOnMaps = false,
                backtrackEnabled = false,
            ),
            navigationSelectionOverride = null,
        )

        assertEquals(GpsTrackingMode.Passive, mode)
    }
}
