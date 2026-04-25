package com.vasyl.survivalai.feature.maps

import com.vasyl.survivalai.core.common.model.GpsTelemetry
import com.vasyl.survivalai.core.common.model.PackCategory
import com.vasyl.survivalai.core.common.model.PackSource
import com.vasyl.survivalai.core.common.model.PackStatus
import com.vasyl.survivalai.core.common.model.PackSummary
import com.vasyl.survivalai.core.common.model.LocationSnapshot
import com.vasyl.survivalai.core.common.model.SavedLocationSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.maplibre.android.geometry.LatLng

class MapsAttachmentSummaryTest {
    @Test
    fun `broken selected pack resolves to an invalid render state`() {
        val renderState = resolveInitialMapRenderState(
            selectedPackIssue = "The selected offline map is no longer installed.",
            selectedPackErrors = emptyList(),
            attemptedPackErrors = emptyList(),
            activePack = null,
        )

        assertTrue(renderState is MapRenderState.InvalidPack)
        assertTrue((renderState as MapRenderState.InvalidPack).errors.single().contains("no longer installed"))
    }

    @Test
    fun `missing selection resolves to empty map state`() {
        val renderState = resolveInitialMapRenderState(
            selectedPackIssue = null,
            selectedPackErrors = emptyList(),
            attemptedPackErrors = emptyList(),
            activePack = null,
        )

        assertTrue(renderState is MapRenderState.NoPack)
        assertTrue((renderState as MapRenderState.NoPack).reason.contains("No offline map pack is active"))
    }

    @Test
    fun `render ready pack resolves to loading state while renderer mounts`() {
        val renderState = resolveInitialMapRenderState(
            selectedPackIssue = null,
            selectedPackErrors = emptyList(),
            attemptedPackErrors = emptyList(),
            activePack = MapPackRuntime(
                packId = "ridge-line",
                displayName = "ridge-line",
                version = "unknown",
                storagePath = "/tmp/ridge-line.geojson",
                stylePath = null,
                tileSourceType = com.vasyl.survivalai.core.common.model.MapTileSourceType.GEOJSON_OVERLAY,
                bounds = null,
                center = null,
                minZoom = null,
                maxZoom = null,
                isInstalled = true,
                isActive = true,
                isRenderable = true,
                validationErrors = emptyList(),
            ),
        )

        assertEquals(MapRenderState.LoadingPack, renderState)
    }

    @Test
    fun `failed activation keeps the maps screen in an invalid state until recovered`() {
        val renderState = resolveInitialMapRenderState(
            selectedPackIssue = null,
            selectedPackErrors = emptyList(),
            attemptedPackErrors = listOf("The selected map pack failed validation."),
            activePack = null,
        )

        assertTrue(renderState is MapRenderState.InvalidPack)
        assertTrue((renderState as MapRenderState.InvalidPack).errors.single().contains("failed validation"))
    }

    @Test
    fun `bootstrap loading does not override a ready renderer for the same active pack`() {
        val activePack = renderablePack("ridge-line")

        val reconciled = reconcileMapRenderState(
            currentState = MapRenderState.Ready(activePack),
            nextState = MapRenderState.LoadingPack,
            activePack = activePack,
        )

        assertTrue(reconciled is MapRenderState.Ready)
        assertEquals("ridge-line", (reconciled as MapRenderState.Ready).pack.packId)
    }

    @Test
    fun `bootstrap loading resets when the active pack changed`() {
        val currentPack = renderablePack("old-pack")
        val nextPack = renderablePack("new-pack")

        val reconciled = reconcileMapRenderState(
            currentState = MapRenderState.Ready(currentPack),
            nextState = MapRenderState.LoadingPack,
            activePack = nextPack,
        )

        assertEquals(MapRenderState.LoadingPack, reconciled)
    }

    @Test
    fun `bootstrap loading preserves an in-flight renderer state`() {
        val reconciled = reconcileMapRenderState(
            currentState = MapRenderState.LoadingStyle,
            nextState = MapRenderState.LoadingPack,
            activePack = renderablePack("ridge-line"),
        )

        assertEquals(MapRenderState.LoadingStyle, reconciled)
    }

    @Test
    fun `runtime failures clear only when renderer is ready for the same pack`() {
        val runtime = renderablePack("ridge-line")

        assertTrue(
            shouldClearRuntimeFailure(
                runtime = runtime,
                renderState = MapRenderState.Ready(runtime),
            ),
        )
        assertFalse(
            shouldClearRuntimeFailure(
                runtime = runtime,
                renderState = MapRenderState.LoadingPack,
            ),
        )
        assertFalse(
            shouldClearRuntimeFailure(
                runtime = runtime,
                renderState = MapRenderState.TileSourceFailed("Local sprite atlas could not be loaded."),
            ),
        )
        assertFalse(
            shouldClearRuntimeFailure(
                runtime = runtime,
                renderState = MapRenderState.Ready(renderablePack("fallback-grid")),
            ),
        )
    }

    @Test
    fun `navigation summary includes target telemetry and trail details`() {
        val summary = buildNavigationContextSummary(
            target = savedLocation(title = "Ridge Camp").toMapPlaceSelection(),
            telemetry = GpsTelemetry(
                statusLabel = "Tracking",
                latitude = 49.2801,
                longitude = -123.1171,
                accuracyMeters = 6.5f,
                lastFixEpochMillis = 1_710_000_000_000L,
            ),
            currentFix = LocationSnapshot(
                latitude = 49.2801,
                longitude = -123.1171,
                accuracyMeters = 6.5f,
                capturedAtEpochMillis = 1_710_000_000_000L,
            ),
            backtrackTrail = listOf(
                LocationSnapshot(49.2801, -123.1171, 6.5f, 1_710_000_000_000L),
                LocationSnapshot(49.2810, -123.1180, 7.0f, 1_710_000_120_000L),
            ),
            activeMapLabel = "BC Terrain Overlay",
            routeGuidance = NativeRouteGuidanceUi(
                headline = "Native route | 12 km | 18 min ETA",
                detail = "400 m | Turn right onto Cedar Road",
                secondaryDetail = "Then continue on Ridge Trail",
                facts = listOf(
                    NativeRouteFactUi(label = "Limit", value = "80 km/h"),
                    NativeRouteFactUi(label = "Ascent", value = "165 m"),
                ),
                maneuvers = listOf(
                    NativeRouteManeuverUi(
                        distanceLabel = "400 m",
                        instruction = "Turn right onto Cedar Road",
                        laneGuidance = "[Right]",
                    ),
                    NativeRouteManeuverUi(
                        distanceLabel = "1.2 km",
                        instruction = "Continue on Ridge Trail",
                    ),
                ),
            ),
        )

        assertTrue(summary.contains("Navigation brief from Maps"))
        assertTrue(summary.contains("Map source: BC Terrain Overlay"))
        assertTrue(summary.contains("Target: Ridge Camp"))
        assertTrue(summary.contains("Telemetry status: Tracking"))
        assertTrue(summary.contains("Route guidance: Native route | 12 km | 18 min ETA"))
        assertTrue(summary.contains("Primary instruction: 400 m | Turn right onto Cedar Road"))
        assertTrue(summary.contains("Next instruction: Then continue on Ridge Trail"))
        assertTrue(summary.contains("Limit: 80 km/h"))
        assertTrue(summary.contains("Ascent: 165 m"))
        assertTrue(summary.contains("Upcoming maneuvers:"))
        assertTrue(summary.contains("1. 400 m: Turn right onto Cedar Road"))
        assertTrue(summary.contains("Lanes: [Right]"))
        assertTrue(summary.contains("2. 1.2 km: Continue on Ridge Trail"))
        assertTrue(summary.contains("Live range:"))
        assertTrue(summary.contains("Live bearing:"))
        assertTrue(summary.contains("Backtrack: 2 point(s)"))
    }

    @Test
    fun `trail summary includes endpoints distance and live ranges`() {
        val summary = buildTrailContextSummary(
            trail = listOf(
                LocationSnapshot(49.2801, -123.1171, 6.5f, 1_710_000_000_000L),
                LocationSnapshot(49.2810, -123.1180, 7.0f, 1_710_000_120_000L),
            ),
            currentFix = LocationSnapshot(
                latitude = 49.2795,
                longitude = -123.1165,
                accuracyMeters = 5.5f,
                capturedAtEpochMillis = 1_710_000_180_000L,
            ),
            activeMapLabel = "BC Terrain Overlay",
        )

        assertTrue(summary.contains("Trail brief from Maps"))
        assertTrue(summary.contains("Map source: BC Terrain Overlay"))
        assertTrue(summary.contains("Point count: 2"))
        assertTrue(summary.contains("Trail distance:"))
        assertTrue(summary.contains("Start:"))
        assertTrue(summary.contains("End:"))
        assertTrue(summary.contains("Current to start:"))
        assertTrue(summary.contains("Current to end:"))
    }

    @Test
    fun `waypoint summary degrades cleanly without current fix`() {
        val summary = buildWaypointContextSummary(
            location = savedLocation(title = "Cache Site").toMapPlaceSelection(),
            currentFix = null,
        )

        assertTrue(summary.contains("Waypoint attachment from Maps"))
        assertTrue(summary.contains("Title: Cache Site"))
        assertTrue(summary.contains("Current range unavailable until a fix is acquired."))
    }

    @Test
    fun `map snapshot summary includes viewport selected point and route details`() {
        val activePack = renderablePack("ridge-line")

        val summary = buildMapSnapshotContextSummary(
            MapsUiState(
                telemetry = GpsTelemetry(
                    statusLabel = "Tracking",
                    latitude = 49.2801,
                    longitude = -123.1171,
                ),
                activePack = activePack,
                renderState = MapRenderState.Ready(activePack),
                diagnostics = MapDiagnosticsUi(
                    centerLabel = "49.28010, -123.11710",
                    zoomLabel = "13.50",
                    bearingLabel = "182°",
                    pitchLabel = "45°",
                ),
                navigationReplayUi = NavigationReplayUi(
                    label = "42%",
                    detailLabel = "Simulated fix | 1.4 km remaining",
                    progressFraction = 0.42f,
                ),
                selectedPlace = savedLocation(title = "Cache Site").toMapPlaceSelection(),
                activeNavigationPlace = savedLocation(title = "Ridge Camp").toMapPlaceSelection(),
                nativeRouteGuidance = NativeRouteGuidanceUi(
                    headline = "Drive route | 2.4 km | 6 min ETA",
                    detail = "Head south toward Ridge Camp",
                ),
                backtrackTrail = listOf(
                    LocationSnapshot(49.2801, -123.1171, 6.5f, 1_710_000_000_000L),
                    LocationSnapshot(49.2810, -123.1180, 7.0f, 1_710_000_120_000L),
                ),
            ),
        )

        assertTrue(summary.contains("Viewport: zoom 13.50 | bearing 182° | pitch 45°"))
        assertTrue(summary.contains("Replay: Simulated fix | 1.4 km remaining"))
        assertTrue(summary.contains("Selected point: Cache Site"))
        assertTrue(summary.contains("Active target: Ridge Camp"))
        assertTrue(summary.contains("Route: Drive route | 2.4 km | 6 min ETA"))
        assertTrue(summary.contains("Instruction: Head south toward Ridge Camp"))
    }

    @Test
    fun `map snapshot summary includes supporting overlay label on tactical grid`() {
        val summary = buildMapSnapshotContextSummary(
            MapsUiState(
                supportingOverlayPacks = listOf(renderablePack("Boundary Overlay")),
                renderState = MapRenderState.NoPack(
                    "No offline basemap is active. Supporting overlays are mounted on the tactical grid.",
                ),
                diagnostics = MapDiagnosticsUi(
                    centerLabel = "49.28010, -123.11710",
                    zoomLabel = "9.20",
                    bearingLabel = "0°",
                    pitchLabel = "0°",
                ),
            ),
        )

        assertTrue(summary.contains("Map source: Offline grid + Boundary Overlay"))
        assertTrue(summary.contains("Renderer: Grid + overlay"))
    }

    @Test
    fun `coordinate search parser accepts decimal pairs and rejects invalid ranges`() {
        val parsed = parseCoordinateSearchInput("45.5231, -122.6765")

        assertEquals(45.5231, parsed?.latitude ?: 0.0, 0.0001)
        assertEquals(-122.6765, parsed?.longitude ?: 0.0, 0.0001)
        assertNull(parseCoordinateSearchInput("91.0, 20.0"))
        assertNull(parseCoordinateSearchInput("45.0, -181.0"))
        assertNull(parseCoordinateSearchInput("not-a-coordinate"))
    }

    @Test
    fun `external map uri encodes labels with spaces and punctuation`() {
        val uri = buildExternalMapUriString(
            latitude = 45.5231,
            longitude = -122.6765,
            label = "Ridge cache #1 / water",
        )

        assertEquals("geo:0,0?q=45.5231,-122.6765(Ridge%20cache%20%231%20%2F%20water)", uri)
    }

    @Test
    fun `sector summary prefers manual center and active target when available`() {
        val summary = buildTacticalSectorSummary(
            telemetry = GpsTelemetry(
                statusLabel = "Tracking",
                latitude = 49.2801,
                longitude = -123.1171,
                accuracyMeters = 6.5f,
                altitudeMeters = 280.0,
            ),
            savedLocations = listOf(savedLocation(title = "Ridge Camp")),
            activeNavigationTarget = savedLocation(title = "Cache Site").toMapPlaceSelection(),
            manualCenter = LatLng(45.5231, -122.6765),
        )

        assertEquals("45.52310, -122.67650", summary.centerCoordinates)
        assertEquals("MANUAL SEARCH", summary.focusModeLabel)
        assertEquals("280 m", summary.altitudeLabel)
        assertTrue(summary.referenceTitle.contains("Cache Site"))
        assertTrue(summary.referenceBody.contains("Range"))
        assertTrue(summary.referenceBody.contains("Bearing"))
    }

    @Test
    fun `sector context summary includes map center and reference details`() {
        val contextSummary = buildTacticalSectorContextSummary(
            summary = TacticalSectorSummary(
                centerCoordinates = "45.52310, -122.67650",
                focusModeLabel = "MANUAL SEARCH",
                accuracyLabel = "6.5 m",
                altitudeLabel = "280 m",
                referenceTitle = "Target: Cache Site",
                referenceBody = "45.52000, -122.67000\nRange 720 m | Bearing 114°",
            ),
            activeMapLabel = "BC Terrain Overlay",
        )

        assertTrue(contextSummary.contains("Tactical sector brief from Maps"))
        assertTrue(contextSummary.contains("Map source: BC Terrain Overlay"))
        assertTrue(contextSummary.contains("Center: 45.52310, -122.67650"))
        assertTrue(contextSummary.contains("Focus mode: MANUAL SEARCH"))
        assertTrue(contextSummary.contains("Target: Cache Site"))
        assertTrue(contextSummary.contains("Range 720 m"))
    }

    private fun savedLocation(title: String): SavedLocationSummary = SavedLocationSummary(
        id = 7L,
        title = title,
        note = "Tree line above creek crossing",
        latitude = 49.2827,
        longitude = -123.1207,
        capturedAtEpochMillis = 1_710_000_300_000L,
    )

    private fun mapPack(id: String): PackSummary = PackSummary(
        id = id,
        title = id,
        fileName = "$id.geojson",
        category = PackCategory.Maps,
        status = PackStatus.Installed,
        sizeBytes = 4_096L,
        source = PackSource.UserImport,
        description = "Offline overlay",
        formatSpec = "GeoJSON",
        hardwareFit = "Storage bound",
        tags = listOf("Maps"),
        localPath = "/tmp/$id.geojson",
    )

    private fun renderablePack(id: String): MapPackRuntime = MapPackRuntime(
        packId = id,
        displayName = id,
        version = "unknown",
        storagePath = "/tmp/$id.geojson",
        stylePath = null,
        tileSourceType = com.vasyl.survivalai.core.common.model.MapTileSourceType.GEOJSON_OVERLAY,
        bounds = null,
        center = null,
        minZoom = null,
        maxZoom = null,
        isInstalled = true,
        isActive = true,
        isRenderable = true,
        validationErrors = emptyList(),
    )
}
