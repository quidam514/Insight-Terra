package com.vasyl.survivalai.feature.maps

import com.vasyl.survivalai.core.common.model.GpsTelemetry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MapNavigationCoordinatorTest {
    @Test
    fun `buildRuntimeRouteSnapshot produces curved route and guidance`() {
        val snapshot = buildRuntimeRouteSnapshot(
            telemetry = GpsTelemetry(
                latitude = 43.6532,
                longitude = -79.3832,
                speedMetersPerSecond = 3.8f,
                altitudeMeters = 112.0,
            ),
            target = MapPlaceSelection(
                title = "Camp",
                latitude = 43.6615,
                longitude = -79.3728,
                source = MapPlaceSource.SavedLocation,
            ),
            routeMode = MapRouteMode.Walk,
        )

        assertTrue(snapshot.routePoints.size >= 4)
        assertFalse(snapshot.routeLine.features().isNullOrEmpty())
        assertFalse(snapshot.maneuverArrow.features().isNullOrEmpty())
        val guidance = requireNotNull(snapshot.guidance)
        assertTrue(guidance.headline.contains("Walk route"))
        assertTrue(guidance.detail.contains("Camp"))
        assertTrue(guidance.facts.any { it.label == "Progress" })
        assertTrue(guidance.maneuvers.size >= 2)
    }

    @Test
    fun `buildRuntimeRouteSnapshot degrades when no live fix exists`() {
        val snapshot = buildRuntimeRouteSnapshot(
            telemetry = GpsTelemetry(),
            target = MapPlaceSelection(
                title = "Fallback point",
                latitude = 43.7,
                longitude = -79.3,
                source = MapPlaceSource.DroppedPin,
            ),
            routeMode = MapRouteMode.Drive,
        )

        assertTrue(snapshot.routePoints.isEmpty())
        assertTrue(snapshot.guidance?.isError == true)
        assertTrue(snapshot.guidance?.detail?.contains("live GPS fix", ignoreCase = true) == true)
    }

    @Test
    fun `routeBounds spans generated route`() {
        val snapshot = buildRuntimeRouteSnapshot(
            telemetry = GpsTelemetry(latitude = 43.6532, longitude = -79.3832),
            target = MapPlaceSelection(
                title = "Observation point",
                latitude = 43.71,
                longitude = -79.22,
                source = MapPlaceSource.SearchResult,
            ),
            routeMode = MapRouteMode.Drive,
        )

        val bounds = routeBounds(snapshot.routePoints)

        assertNotNull(bounds)
        val routeBounds = requireNotNull(bounds)
        assertEquals(43.71, routeBounds.latitudeNorth, 0.02)
        assertTrue(routeBounds.longitudeEast > routeBounds.longitudeWest)
    }

    @Test
    fun `buildRuntimeRouteSnapshot includes waypoint maneuvers and alternatives`() {
        val snapshot = buildRuntimeRouteSnapshot(
            telemetry = GpsTelemetry(
                latitude = 43.6532,
                longitude = -79.3832,
                lastFixEpochMillis = 1_000L,
            ),
            target = MapPlaceSelection(
                title = "Base camp",
                latitude = 43.688,
                longitude = -79.32,
                source = MapPlaceSource.SearchResult,
            ),
            routeMode = MapRouteMode.Drive,
            waypoints = listOf(
                MapPlaceSelection(
                    title = "Supply cache",
                    latitude = 43.666,
                    longitude = -79.35,
                    source = MapPlaceSource.SavedLocation,
                ),
            ),
            selectedAlternativeIndex = 1,
        )

        assertEquals(3, snapshot.guidance?.alternatives?.size)
        assertTrue(snapshot.guidance?.alternatives?.get(1)?.isSelected == true)
        assertTrue(snapshot.guidance?.maneuvers?.any { it.instruction.contains("Supply cache") } == true)
        assertFalse(snapshot.alternativeRouteLines.features().isNullOrEmpty())
    }

    @Test
    fun `buildRuntimeRouteSnapshot snaps progress to route when live fix remains close`() {
        val snapshot = buildRuntimeRouteSnapshot(
            telemetry = GpsTelemetry(
                latitude = 43.65325,
                longitude = -79.38315,
                lastFixEpochMillis = 2_000L,
            ),
            target = MapPlaceSelection(
                title = "Field shelter",
                latitude = 43.6615,
                longitude = -79.3728,
                source = MapPlaceSource.DroppedPin,
            ),
            routeMode = MapRouteMode.Walk,
            navigationOrigin = com.vasyl.survivalai.core.common.model.LocationSnapshot(
                latitude = 43.6532,
                longitude = -79.3832,
                accuracyMeters = 5f,
                capturedAtEpochMillis = 1_000L,
            ),
        )

        assertNotNull(snapshot.snappedLocation)
        assertTrue(snapshot.guidance?.facts?.any { it.label == "Track" && it.value == "Snapped" } == true)
    }

    @Test
    fun `buildRuntimeRouteSnapshot flags reroute when live fix drifts away from route`() {
        val snapshot = buildRuntimeRouteSnapshot(
            telemetry = GpsTelemetry(
                latitude = 43.70,
                longitude = -79.45,
                lastFixEpochMillis = 5_000L,
            ),
            target = MapPlaceSelection(
                title = "Observation point",
                latitude = 43.71,
                longitude = -79.22,
                source = MapPlaceSource.SearchResult,
            ),
            routeMode = MapRouteMode.Drive,
            navigationOrigin = com.vasyl.survivalai.core.common.model.LocationSnapshot(
                latitude = 43.6532,
                longitude = -79.3832,
                accuracyMeters = 5f,
                capturedAtEpochMillis = 1_000L,
            ),
        )

        assertTrue(snapshot.guidance?.headline?.contains("Rerouted") == true)
        assertTrue(snapshot.guidance?.facts?.any { it.label == "Track" && it.value == "Off route" } == true)
    }
}
