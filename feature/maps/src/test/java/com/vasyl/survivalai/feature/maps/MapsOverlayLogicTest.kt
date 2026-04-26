package com.vasyl.survivalai.feature.maps

import com.vasyl.survivalai.core.common.model.MapTileSourceType
import com.vasyl.survivalai.core.common.model.GeoBounds
import com.vasyl.survivalai.core.common.model.GpsTelemetry
import com.vasyl.survivalai.core.common.model.LocationSnapshot
import com.vasyl.survivalai.core.common.model.SavedMapViewport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point

class MapsOverlayLogicTest {
    @Test
    fun `blocking overlay stays hidden during transient renderer setup`() {
        assertFalse(shouldShowBlockingMapOverlay(MapRenderState.Uninitialized))
        assertFalse(shouldShowBlockingMapOverlay(MapRenderState.LoadingPack))
        assertFalse(shouldShowBlockingMapOverlay(MapRenderState.LoadingStyle))
        assertFalse(
            shouldShowBlockingMapOverlay(
                MapRenderState.Ready(
                    MapPackRuntime(
                        packId = "ontario",
                        displayName = "Ontario",
                        version = "2026.04",
                        storagePath = "/tmp/ontario.pmtiles",
                        stylePath = null,
                        tileSourceType = MapTileSourceType.GEOJSON_OVERLAY,
                        bounds = null,
                        center = null,
                        minZoom = null,
                        maxZoom = null,
                        isInstalled = true,
                        isActive = true,
                        isRenderable = true,
                        validationErrors = emptyList(),
                    ),
                ),
            ),
        )
    }

    @Test
    fun `blocking overlay remains for hard renderer failures`() {
        assertTrue(shouldShowBlockingMapOverlay(MapRenderState.NoPack("Missing pack")))
        assertTrue(shouldShowBlockingMapOverlay(MapRenderState.InvalidPack(listOf("Broken manifest"))))
        assertTrue(shouldShowBlockingMapOverlay(MapRenderState.StyleLoadFailed("Style missing")))
    }

    @Test
    fun `blocking overlay stays hidden when supporting overlays are mounted on grid`() {
        assertFalse(
            shouldShowBlockingMapOverlay(
                state = MapRenderState.NoPack("No offline basemap is active. Supporting overlays are mounted on the tactical grid."),
                hasSupportingOverlays = true,
            ),
        )
    }

    @Test
    fun `supporting overlay key changes when geometry changes with same feature count`() {
        val first = MapPackRuntime(
            packId = "overlay",
            displayName = "Overlay",
            version = "2026.04",
            storagePath = "/tmp/overlay.geojson",
            overlayPath = "/tmp/overlay.geojson",
            stylePath = null,
            tileSourceType = MapTileSourceType.GEOJSON_OVERLAY,
            bounds = null,
            center = null,
            minZoom = null,
            maxZoom = null,
            isInstalled = true,
            isActive = false,
            isRenderable = true,
            validationErrors = emptyList(),
            overlayFeatures = featureCollectionWithPoint(-79.0, 43.0),
        )
        val second = first.copy(overlayFeatures = featureCollectionWithPoint(-80.0, 44.0))

        assertNotEquals(listOf(first).supportingOverlayReloadKey(), listOf(second).supportingOverlayReloadKey())
    }

    @Test
    fun `approximate location opens app settings instead of permission prompt`() {
        val state = deriveMapLocationAccessState(
            GpsTelemetry(
                permissionGranted = true,
                precisePermissionGranted = false,
                providerEnabled = true,
            ),
        ) as MapLocationAccessState.Degraded

        assertEquals("Approximate location active", state.title)
        assertEquals("Open app settings", state.actionLabel)
        assertEquals(MapLocationAction.AppSettings, state.action)
    }

    @Test
    fun `locate control mirrors degraded location handling`() {
        val approximate = deriveMapLocateControl(
            telemetry = GpsTelemetry(
                permissionGranted = true,
                precisePermissionGranted = false,
                providerEnabled = true,
            ),
            followGps = false,
        )
        val missingPermission = deriveMapLocateControl(
            telemetry = GpsTelemetry(
                permissionGranted = false,
                precisePermissionGranted = false,
                providerEnabled = true,
            ),
            followGps = false,
        )
        val ready = deriveMapLocateControl(
            telemetry = GpsTelemetry(
                permissionGranted = true,
                precisePermissionGranted = true,
                providerEnabled = true,
            ),
            followGps = true,
        )

        assertEquals("Precise", approximate.label)
        assertEquals(MapLocateControlAction.AppSettings, approximate.action)
        assertEquals("Enable", missingPermission.label)
        assertEquals(MapLocateControlAction.PermissionPrompt, missingPermission.action)
        assertEquals("Following", ready.label)
        assertEquals(MapLocateControlAction.FollowGps, ready.action)
    }

    @Test
    fun `pipeline status differentiates validation activation and render stages`() {
        val status = buildMapPipelineStatus(
            MapsUiState(
                mapPacks = listOf(
                    com.vasyl.survivalai.core.common.model.PackSummary(
                        id = "ontario",
                        title = "Ontario",
                        fileName = "ontario.geojson",
                        category = com.vasyl.survivalai.core.common.model.PackCategory.Maps,
                        status = com.vasyl.survivalai.core.common.model.PackStatus.Installed,
                        sizeBytes = 1_024L,
                        source = com.vasyl.survivalai.core.common.model.PackSource.PackageStore,
                        description = "Offline overlay",
                        formatSpec = "GeoJSON",
                        hardwareFit = "Storage bound",
                        tags = emptyList(),
                        localPath = "/tmp/ontario.geojson",
                    ),
                ),
                activeMapPackId = "ontario",
                activePack = MapPackRuntime(
                    packId = "ontario",
                    displayName = "Ontario",
                    version = "2026.04",
                    storagePath = "/tmp/ontario.geojson",
                    stylePath = null,
                    tileSourceType = MapTileSourceType.GEOJSON_OVERLAY,
                    bounds = null,
                    center = null,
                    minZoom = null,
                    maxZoom = null,
                    isInstalled = true,
                    isActive = true,
                    isRenderable = true,
                    validationErrors = emptyList(),
                ),
                renderState = MapRenderState.Ready(
                    MapPackRuntime(
                        packId = "ontario",
                        displayName = "Ontario",
                        version = "2026.04",
                        storagePath = "/tmp/ontario.geojson",
                        stylePath = null,
                        tileSourceType = MapTileSourceType.GEOJSON_OVERLAY,
                        bounds = null,
                        center = null,
                        minZoom = null,
                        maxZoom = null,
                        isInstalled = true,
                        isActive = true,
                        isRenderable = true,
                        validationErrors = emptyList(),
                    ),
                ),
            ),
        )

        assertEquals("Installed", status.installLabel)
        assertEquals("Passed", status.validationLabel)
        assertEquals("Active", status.activationLabel)
        assertEquals("Ready", status.renderLabel)
    }

    @Test
    fun `pipeline status marks overlay only packs as supporting layers`() {
        val overlayPack = MapPackRuntime(
            packId = "ontario-overlay",
            displayName = "Ontario overlay",
            version = "2026.04",
            storagePath = "/tmp/ontario.geojson",
            stylePath = null,
            tileSourceType = MapTileSourceType.GEOJSON_OVERLAY,
            bounds = null,
            center = null,
            minZoom = null,
            maxZoom = null,
            isInstalled = true,
            isActive = false,
            isRenderable = true,
            validationErrors = emptyList(),
        )

        val status = buildMapPipelineStatus(
            MapsUiState(
                mapPacks = listOf(
                    com.vasyl.survivalai.core.common.model.PackSummary(
                        id = "ontario-overlay",
                        title = "Ontario overlay",
                        fileName = "ontario.geojson",
                        category = com.vasyl.survivalai.core.common.model.PackCategory.Maps,
                        status = com.vasyl.survivalai.core.common.model.PackStatus.Installed,
                        sizeBytes = 1_024L,
                        source = com.vasyl.survivalai.core.common.model.PackSource.PackageStore,
                        description = "Offline overlay",
                        formatSpec = "GeoJSON",
                        hardwareFit = "Storage bound",
                        tags = emptyList(),
                        localPath = "/tmp/ontario.geojson",
                    ),
                ),
                supportingOverlayPacks = listOf(overlayPack),
                renderState = MapRenderState.NoPack(
                    "No offline basemap is active. Supporting overlays are mounted on the tactical grid.",
                ),
            ),
        )

        assertEquals("1 overlay", status.installLabel)
        assertEquals("Overlay", status.validationLabel)
        assertEquals("Grid + overlay", status.activationLabel)
        assertEquals("Grid + overlay", status.renderLabel)
    }

    @Test
    fun `supporting overlay fallback prefers pack with bounds`() {
        val plainOverlay = MapPackRuntime(
            packId = "plain-overlay",
            displayName = "Plain overlay",
            version = "2026.04",
            storagePath = "/tmp/plain-overlay.geojson",
            stylePath = null,
            tileSourceType = MapTileSourceType.GEOJSON_OVERLAY,
            bounds = null,
            center = null,
            minZoom = null,
            maxZoom = null,
            isInstalled = true,
            isActive = false,
            isRenderable = true,
            validationErrors = emptyList(),
            overlayGeoJson = """{"type":"FeatureCollection","features":[]}""",
        )

        assertEquals(
            "ontario",
            preferredSupportingOverlayPack(
                listOf(plainOverlay, testOntarioPack()),
            )?.packId,
        )
    }

    @Test
    fun `overlay source prefers simplified features when available`() {
        val largeOverlay = MapPackRuntime(
            packId = "canada-overlay",
            displayName = "Canada",
            version = "2026.04",
            storagePath = "/tmp/canada-boundary-overlay.geojson",
            overlayPath = "/tmp/canada-boundary-overlay.geojson",
            stylePath = null,
            tileSourceType = MapTileSourceType.GEOJSON_OVERLAY,
            bounds = null,
            center = null,
            minZoom = null,
            maxZoom = null,
            isInstalled = true,
            isActive = false,
            isRenderable = true,
            validationErrors = emptyList(),
            overlayFeatures = org.maplibre.geojson.FeatureCollection.fromFeatures(
                listOf(
                    org.maplibre.geojson.Feature.fromGeometry(
                        org.maplibre.geojson.Polygon.fromLngLats(
                            listOf(
                                listOf(
                                    org.maplibre.geojson.Point.fromLngLat(-141.0, 41.0),
                                    org.maplibre.geojson.Point.fromLngLat(-52.0, 41.0),
                                    org.maplibre.geojson.Point.fromLngLat(-52.0, 83.0),
                                    org.maplibre.geojson.Point.fromLngLat(-141.0, 83.0),
                                    org.maplibre.geojson.Point.fromLngLat(-141.0, 41.0),
                                ),
                            ),
                        ),
                    ),
                ),
            ),
        )

        assertEquals(null, preferredOverlayFileSourcePath(listOf(largeOverlay)))
    }

    @Test
    fun `follow mode recenters only after meaningful movement or elapsed time`() {
        val previous = LocationSnapshot(
            latitude = 49.2827,
            longitude = -123.1207,
            accuracyMeters = 4.0f,
            capturedAtEpochMillis = 1_000L,
        )
        val tinyMove = LocationSnapshot(
            latitude = 49.28271,
            longitude = -123.12069,
            accuracyMeters = 4.0f,
            capturedAtEpochMillis = 5_000L,
        )
        val meaningfulMove = LocationSnapshot(
            latitude = 49.2834,
            longitude = -123.1215,
            accuracyMeters = 4.0f,
            capturedAtEpochMillis = 6_000L,
        )

        assertFalse(shouldRecenterOnGpsFix(previous, tinyMove))
        assertTrue(shouldRecenterOnGpsFix(previous, meaningfulMove))
    }

    @Test
    fun `follow mode recenters when persisted viewport is stale even without new movement`() {
        val liveFix = LocationSnapshot(
            latitude = 43.6532,
            longitude = -79.3832,
            accuracyMeters = 5.0f,
            capturedAtEpochMillis = 10_000L,
        )

        assertTrue(
            shouldRecenterFollowingViewport(
                previousFix = liveFix,
                candidateFix = liveFix,
                currentViewport = SavedMapViewport(
                    centerLat = 0.0,
                    centerLon = 0.0,
                    zoom = 3.6,
                    bearing = 0.0,
                    pitch = 0.0,
                    packId = "ontario",
                ),
                activePack = MapPackRuntime(
                    packId = "ontario",
                    displayName = "Ontario",
                    version = "2026.04",
                    storagePath = "/tmp/ontario.pmtiles",
                    stylePath = null,
                    tileSourceType = MapTileSourceType.PMTILES,
                    bounds = GeoBounds(
                        north = 56.9,
                        south = 41.6,
                        east = -74.3,
                        west = -95.2,
                    ),
                    center = null,
                    minZoom = null,
                    maxZoom = null,
                    isInstalled = true,
                    isActive = true,
                    isRenderable = true,
                    validationErrors = emptyList(),
                ),
            ),
        )
    }

    @Test
    fun `follow mode uses overlay operational zoom when seeding from stale viewport`() {
        assertEquals(
            4.5,
            resolveFollowViewportZoom(
                currentViewport = SavedMapViewport(
                    centerLat = 0.0,
                    centerLon = 0.0,
                    zoom = 0.63,
                    bearing = 0.0,
                    pitch = 0.0,
                    packId = "canada-overlay",
                ),
                activePack = null,
                hasSupportingOverlays = true,
                seedingFromLiveFix = true,
            ),
            0.01,
        )
    }

    @Test
    fun `overlay only follow mode preserves overview on first load`() {
        val overlayPack = MapPackRuntime(
            packId = "canada-overlay",
            displayName = "Canada",
            version = "2026.04",
            storagePath = "/tmp/canada-boundary-overlay.geojson",
            overlayPath = "/tmp/canada-boundary-overlay.geojson",
            stylePath = null,
            tileSourceType = MapTileSourceType.GEOJSON_OVERLAY,
            bounds = GeoBounds(
                north = 83.0,
                south = 41.0,
                east = -52.0,
                west = -141.0,
            ),
            center = null,
            minZoom = null,
            maxZoom = null,
            isInstalled = true,
            isActive = false,
            isRenderable = true,
            validationErrors = emptyList(),
        )

        assertTrue(
            shouldPreserveOverlayOverviewWhileFollowing(
                previousFix = null,
                liveFix = LocationSnapshot(
                    latitude = 43.6532,
                    longitude = -79.3832,
                    accuracyMeters = 5.0f,
                    capturedAtEpochMillis = 10_000L,
                ),
                currentViewport = SavedMapViewport(
                    centerLat = 62.0,
                    centerLon = -96.0,
                    zoom = 5.0,
                    bearing = 0.0,
                    pitch = 0.0,
                    packId = "canada-overlay",
                ),
                activePack = overlayPack,
                isOverlayOnlyMode = true,
            ),
        )
        assertFalse(
            shouldRecenterFollowingViewport(
                previousFix = null,
                candidateFix = LocationSnapshot(
                    latitude = 43.6532,
                    longitude = -79.3832,
                    accuracyMeters = 5.0f,
                    capturedAtEpochMillis = 10_000L,
                ),
                currentViewport = SavedMapViewport(
                    centerLat = 62.0,
                    centerLon = -96.0,
                    zoom = 5.0,
                    bearing = 0.0,
                    pitch = 0.0,
                    packId = "canada-overlay",
                ),
                activePack = overlayPack,
            ),
        )
    }

    @Test
    fun `overlay only follow mode preserves overview after subsequent gps updates`() {
        val overlayPack = MapPackRuntime(
            packId = "canada-overlay",
            displayName = "Canada",
            version = "2026.04",
            storagePath = "/tmp/canada-boundary-overlay.geojson",
            overlayPath = "/tmp/canada-boundary-overlay.geojson",
            stylePath = null,
            tileSourceType = MapTileSourceType.GEOJSON_OVERLAY,
            bounds = GeoBounds(
                north = 83.0,
                south = 41.0,
                east = -52.0,
                west = -141.0,
            ),
            center = null,
            minZoom = null,
            maxZoom = null,
            isInstalled = true,
            isActive = false,
            isRenderable = true,
            validationErrors = emptyList(),
        )

        assertTrue(
            shouldPreserveOverlayOverviewWhileFollowing(
                previousFix = LocationSnapshot(
                    latitude = 43.6532,
                    longitude = -79.3832,
                    accuracyMeters = 5.0f,
                    capturedAtEpochMillis = 10_000L,
                ),
                liveFix = LocationSnapshot(
                    latitude = 43.6540,
                    longitude = -79.3840,
                    accuracyMeters = 5.0f,
                    capturedAtEpochMillis = 15_000L,
                ),
                currentViewport = SavedMapViewport(
                    centerLat = 62.0,
                    centerLon = -96.0,
                    zoom = 5.0,
                    bearing = 0.0,
                    pitch = 0.0,
                    packId = "canada-overlay",
                ),
                activePack = overlayPack,
                isOverlayOnlyMode = true,
            ),
        )
        assertFalse(
            shouldRecenterFollowingViewport(
                previousFix = LocationSnapshot(
                    latitude = 43.6532,
                    longitude = -79.3832,
                    accuracyMeters = 5.0f,
                    capturedAtEpochMillis = 10_000L,
                ),
                candidateFix = LocationSnapshot(
                    latitude = 43.6540,
                    longitude = -79.3840,
                    accuracyMeters = 5.0f,
                    capturedAtEpochMillis = 15_000L,
                ),
                currentViewport = SavedMapViewport(
                    centerLat = 62.0,
                    centerLon = -96.0,
                    zoom = 5.0,
                    bearing = 0.0,
                    pitch = 0.0,
                    packId = "canada-overlay",
                ),
                activePack = overlayPack,
            ),
        )
    }

    @Test
    fun `overlay only follow mode restores pack overview instead of stale overlay viewport`() {
        val overlayPack = MapPackRuntime(
            packId = "canada-overlay",
            displayName = "Canada",
            version = "2026.04",
            storagePath = "/tmp/canada-boundary-overlay.geojson",
            overlayPath = "/tmp/canada-boundary-overlay.geojson",
            stylePath = null,
            tileSourceType = MapTileSourceType.GEOJSON_OVERLAY,
            bounds = GeoBounds(
                north = 83.0,
                south = 41.0,
                east = -52.0,
                west = -141.0,
            ),
            center = null,
            minZoom = null,
            maxZoom = null,
            isInstalled = true,
            isActive = false,
            isRenderable = true,
            validationErrors = emptyList(),
        )

        assertEquals(
            null,
            resolveFollowViewportRestoreTarget(
                currentViewport = SavedMapViewport(
                    centerLat = 43.6532,
                    centerLon = -79.3832,
                    zoom = 3.4,
                    bearing = 0.0,
                    pitch = 0.0,
                    packId = "canada-overlay",
                ),
                activePack = null,
                supportingOverlayPacks = listOf(overlayPack),
            ),
        )
    }

    @Test
    fun `overlay only viewport does not seed from live fix when same overlay remains visible`() {
        val overlayPack = MapPackRuntime(
            packId = "canada-overlay",
            displayName = "Canada",
            version = "2026.04",
            storagePath = "/tmp/canada-boundary-overlay.geojson",
            overlayPath = "/tmp/canada-boundary-overlay.geojson",
            stylePath = null,
            tileSourceType = MapTileSourceType.GEOJSON_OVERLAY,
            bounds = GeoBounds(
                north = 83.0,
                south = 41.0,
                east = -52.0,
                west = -141.0,
            ),
            center = null,
            minZoom = null,
            maxZoom = null,
            isInstalled = true,
            isActive = false,
            isRenderable = true,
            validationErrors = emptyList(),
        )

        assertFalse(
            shouldSeedManualViewportFromLiveFix(
                liveFix = LocationSnapshot(
                    latitude = 43.6532,
                    longitude = -79.3832,
                    accuracyMeters = 5.0f,
                    capturedAtEpochMillis = 10_000L,
                ),
                currentViewport = SavedMapViewport(
                    centerLat = 62.0,
                    centerLon = -96.0,
                    zoom = 5.0,
                    bearing = 0.0,
                    pitch = 0.0,
                    packId = "canada-overlay",
                ),
                activePack = overlayPack,
            ),
        )
    }

    @Test
    fun `manual viewport seeds from live fix when viewport is stale`() {
        val activePack = testOntarioPack()

        assertTrue(
            shouldSeedManualViewportFromLiveFix(
                liveFix = LocationSnapshot(
                    latitude = 43.6532,
                    longitude = -79.3832,
                    accuracyMeters = 5.0f,
                    capturedAtEpochMillis = 10_000L,
                ),
                currentViewport = SavedMapViewport(
                    centerLat = 49.2827,
                    centerLon = -123.1207,
                    zoom = 13.0,
                    bearing = 0.0,
                    pitch = 0.0,
                    packId = "ontario",
                ),
                activePack = activePack,
            ),
        )
    }

    @Test
    fun `manual viewport keeps nearby in bounds camera`() {
        val activePack = testOntarioPack()

        assertFalse(
            shouldSeedManualViewportFromLiveFix(
                liveFix = LocationSnapshot(
                    latitude = 43.6532,
                    longitude = -79.3832,
                    accuracyMeters = 5.0f,
                    capturedAtEpochMillis = 10_000L,
                ),
                currentViewport = SavedMapViewport(
                    centerLat = 43.6540,
                    centerLon = -79.3840,
                    zoom = 13.0,
                    bearing = 0.0,
                    pitch = 0.0,
                    packId = "ontario",
                ),
                activePack = activePack,
            ),
        )
    }

    @Test
    fun `follow camera bearing is navigation aware and normalized`() {
        assertEquals(
            275.0,
            requireNotNull(
                resolveFollowViewportBearing(
                    telemetry = GpsTelemetry(
                        bearingDegrees = -85f,
                        speedMetersPerSecond = 4.2f,
                    ),
                    headingUpEnabled = true,
                    hasNavigationTarget = true,
                ),
            ),
            0.01,
        )

        assertNull(
            resolveFollowViewportBearing(
                telemetry = GpsTelemetry(
                    bearingDegrees = 180f,
                    speedMetersPerSecond = 4.2f,
                ),
                headingUpEnabled = true,
                hasNavigationTarget = false,
            ),
        )

        assertNull(
            resolveFollowViewportBearing(
                telemetry = GpsTelemetry(
                    bearingDegrees = 180f,
                    speedMetersPerSecond = 4.2f,
                ),
                headingUpEnabled = false,
                hasNavigationTarget = true,
            ),
        )

        assertNull(
            resolveFollowViewportBearing(
                telemetry = GpsTelemetry(
                    bearingDegrees = 180f,
                    speedMetersPerSecond = 0.2f,
                ),
                headingUpEnabled = true,
                hasNavigationTarget = true,
            ),
        )
    }

    @Test
    fun `follow camera pitch enables navigation perspective only when heading is available`() {
        assertEquals(
            45.0,
            requireNotNull(
                resolveFollowViewportPitch(
                    hasNavigationTarget = true,
                    bearingDegrees = 312.0,
                ),
            ),
            0.01,
        )
        assertNull(
            resolveFollowViewportPitch(
                hasNavigationTarget = false,
                bearingDegrees = 312.0,
            ),
        )
        assertNull(
            resolveFollowViewportPitch(
                hasNavigationTarget = true,
                bearingDegrees = null,
            ),
        )
    }

    @Test
    fun `follow camera bearing smoothing blends short wrapped turns`() {
        assertEquals(
            0.5,
            requireNotNull(
                smoothFollowViewportBearing(
                    previousBearing = 350.0,
                    targetBearing = 20.0,
                ),
            ),
            0.01,
        )
    }

    @Test
    fun `follow camera bearing smoothing limits large turn deltas`() {
        assertEquals(
            352.0,
            requireNotNull(
                smoothFollowViewportBearing(
                    previousBearing = 10.0,
                    targetBearing = 300.0,
                ),
            ),
            0.01,
        )
        assertNull(
            smoothFollowViewportBearing(
                previousBearing = 25.0,
                targetBearing = null,
            ),
        )
    }

    @Test
    fun `compass ui reflects bearing and enabled state`() {
        val compass = buildMapsCompassUi(
            renderState = MapRenderState.Ready(testOntarioPack()),
            diagnostics = MapDiagnosticsUi(
                bearingLabel = "90°",
            ),
        )

        assertTrue(compass.visible)
        assertTrue(compass.enabled)
        assertEquals(-90f, compass.rotationDegrees, 0.01f)
    }

    @Test
    fun `compass ui parses ascii degree labels when numeric bearing is absent`() {
        val compass = buildMapsCompassUi(
            renderState = MapRenderState.Ready(testOntarioPack()),
            diagnostics = MapDiagnosticsUi(
                bearingLabel = "90 deg",
            ),
        )

        assertEquals(-90f, compass.rotationDegrees, 0.01f)
        assertEquals("90 deg", compass.caption)
    }

    @Test
    fun `bottom sheet ui prioritizes active route summary`() {
        val sheet = buildMapsBottomSheetUi(
            state = MapsUiState(
                telemetry = GpsTelemetry(
                    latitude = 43.6532,
                    longitude = -79.3832,
                    lastFixEpochMillis = 1_000L,
                ),
                activeNavigationPlace = MapPlaceSelection(
                    title = "Ridge cache",
                    subtitle = "Saved place",
                    latitude = 43.7,
                    longitude = -79.4,
                    source = MapPlaceSource.SavedLocation,
                ),
                routePreview = RoutePreviewUi(
                    mode = MapRouteMode.Drive,
                    distanceMeters = 12_500.0,
                    etaMinutes = 14,
                    bearingDegrees = 52.0,
                    sourceLabel = "Saved place",
                ),
                nativeRouteGuidance = NativeRouteGuidanceUi(
                    headline = "Proceed north on Bay St",
                    detail = "Continue for 800 m",
                ),
                followGps = true,
            ),
            activeMapLabel = "Ontario",
            pipelineStatus = MapPipelineStatusUi(
                installLabel = "Installed",
                validationLabel = "Passed",
                activationLabel = "Active",
                renderLabel = "Ready",
            ),
            navigationVector = null,
        )

        assertEquals("Ridge cache", sheet.title)
        assertEquals("Proceed north on Bay St", sheet.subtitle)
        assertTrue(sheet.facts.any { it.label == "Labels" && it.value == "Device" })
        assertTrue(sheet.navigation?.facts?.any { it.label == "Range" && it.value.contains("km") } == true)
        assertTrue(sheet.hasNavigationTarget)
        assertEquals("Navigating | 12.5 km | 14 min", sheet.statusLabel)
        assertTrue(sheet.navigation?.routeModes?.any { it.mode == MapRouteMode.Drive && it.selected } == true)
        assertEquals("Attach route", sheet.attachmentLabel)
    }

    @Test
    fun `bottom sheet ui exposes route setup for selected place`() {
        val sheet = buildMapsBottomSheetUi(
            state = MapsUiState(
                telemetry = GpsTelemetry(
                    latitude = 43.6532,
                    longitude = -79.3832,
                    lastFixEpochMillis = 1_000L,
                ),
                selectedPlace = MapPlaceSelection(
                    title = "Dropped pin",
                    subtitle = "Coordinates",
                    latitude = 43.6615,
                    longitude = -79.3728,
                    source = MapPlaceSource.DroppedPin,
                ),
                selectedRouteMode = MapRouteMode.Walk,
                routePreview = RoutePreviewUi(
                    mode = MapRouteMode.Walk,
                    distanceMeters = 1_250.0,
                    etaMinutes = 16,
                    bearingDegrees = 52.0,
                    sourceLabel = "Dropped pin",
                ),
            ),
            activeMapLabel = "Toronto Street Detail",
            pipelineStatus = MapPipelineStatusUi(
                installLabel = "Installed",
                validationLabel = "Passed",
                activationLabel = "Active",
                renderLabel = "Ready",
            ),
        )

        assertEquals("Route ready | 1.3 km | 16 min", sheet.statusLabel)
        assertTrue(sheet.navigation?.canAddStop == true)
        assertEquals("Clear place", sheet.navigation?.clearLabel)
        assertTrue(sheet.navigation?.routeModes?.any { it.mode == MapRouteMode.Walk && it.selected } == true)
        assertEquals("Attach place", sheet.attachmentLabel)
    }

    @Test
    fun `bottom sheet ui exposes current fix attachment action by default`() {
        val sheet = buildMapsBottomSheetUi(
            state = MapsUiState(),
            pipelineStatus = MapPipelineStatusUi(
                installLabel = "No pack",
                validationLabel = "Waiting",
                activationLabel = "Inactive",
                renderLabel = "Grid",
            ),
        )

        assertEquals("Attach fix", sheet.attachmentLabel)
    }

    @Test
    fun `bottom sheet ui reflects active replay state`() {
        val sheet = buildMapsBottomSheetUi(
            state = MapsUiState(
                activeNavigationPlace = MapPlaceSelection(
                    title = "Ridge cache",
                    latitude = 43.7,
                    longitude = -79.4,
                    source = MapPlaceSource.SavedLocation,
                ),
                navigationReplayUi = NavigationReplayUi(
                    label = "42%",
                    detailLabel = "Simulated fix | 700 m remaining",
                    progressFraction = 0.42f,
                ),
            ),
            pipelineStatus = MapPipelineStatusUi(
                installLabel = "Installed",
                validationLabel = "Passed",
                activationLabel = "Active",
                renderLabel = "Ready",
            ),
        )

        assertEquals("Simulating | 42%", sheet.statusLabel)
        assertTrue(sheet.navigation?.simulationActive == true)
        assertEquals("Simulated fix | 700 m remaining", sheet.navigation?.replayLabel)
    }

    private fun testOntarioPack() = MapPackRuntime(
        packId = "ontario",
        displayName = "Ontario",
        version = "2026.04",
        storagePath = "/tmp/ontario.pmtiles",
        stylePath = null,
        tileSourceType = MapTileSourceType.GEOJSON_OVERLAY,
        bounds = GeoBounds(
            north = 56.9,
            south = 41.6,
            east = -74.3,
            west = -95.2,
        ),
        center = null,
        minZoom = null,
        maxZoom = null,
        isInstalled = true,
        isActive = true,
        isRenderable = true,
        validationErrors = emptyList(),
    )

    private fun featureCollectionWithPoint(longitude: Double, latitude: Double): FeatureCollection =
        FeatureCollection.fromFeatures(listOf(Feature.fromGeometry(Point.fromLngLat(longitude, latitude))))
}
