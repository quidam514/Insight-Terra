package com.vasyl.survivalai.app.home

import com.vasyl.survivalai.core.common.model.GpsTelemetry
import com.vasyl.survivalai.core.common.model.LocationSnapshot
import com.vasyl.survivalai.core.common.model.OfflineMapCatalogState
import com.vasyl.survivalai.core.common.model.OfflineMapPackLifecycleStatus
import com.vasyl.survivalai.core.common.model.OfflineMapPackState
import com.vasyl.survivalai.core.common.model.OfflineMapValidationDescriptor
import com.vasyl.survivalai.core.common.model.PackCategory
import com.vasyl.survivalai.core.common.model.PackSource
import com.vasyl.survivalai.core.common.model.PackStatus
import com.vasyl.survivalai.core.common.model.PackSummary
import com.vasyl.survivalai.core.common.model.PlantAssetInstallState
import com.vasyl.survivalai.core.common.model.PlantAssetStatus
import com.vasyl.survivalai.core.data.repository.ChatSessionHistoryItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeDashboardLogicTest {

    @Test
    fun `gps state reports no fix when permission is missing`() {
        val gps = deriveGpsState(
            HomeSnapshot(
                nowMillis = NOW,
                elapsedRealtimeMillis = 60_000L,
                telemetry = GpsTelemetry(
                    permissionGranted = false,
                    precisePermissionGranted = false,
                    providerEnabled = false,
                ),
            ),
        )

        assertEquals(GpsSignalStrength.NONE, gps.signalStrength)
        assertEquals("No location", gps.lockLabel)
        assertEquals("Updated -- ago", gps.fixAgeLabel)
    }

    @Test
    fun `gps state reports strong lock for fresh accurate fix`() {
        val fixTime = NOW - 30_000L
        val gps = deriveGpsState(
            HomeSnapshot(
                nowMillis = NOW,
                elapsedRealtimeMillis = 60_000L,
                telemetry = GpsTelemetry(
                    permissionGranted = true,
                    precisePermissionGranted = true,
                    providerEnabled = true,
                    trackingActive = true,
                    satellitesUsed = 6,
                ),
                currentLocation = LocationSnapshot(
                    latitude = 45.5017,
                    longitude = -73.5673,
                    accuracyMeters = 8f,
                    capturedAtEpochMillis = fixTime,
                ),
            ),
        )

        assertEquals(GpsSignalStrength.STRONG, gps.signalStrength)
        assertEquals("Strong signal", gps.lockLabel)
        assertEquals(3, gps.bars)
        assertTrue(gps.coordinateLabel.contains("45.5017"))
    }

    @Test
    fun `readiness summary counts critical items`() {
        val items = buildReadinessItems(
            HomeSnapshot(
                nowMillis = NOW,
                elapsedRealtimeMillis = 60_000L,
            ),
        )

        val summary = buildReadinessSummary(items)

        assertEquals(ReadinessStatus.MISSING, summary.status)
        assertTrue(summary.label.contains("critical"))
    }

    @Test
    fun `readiness items map to expected statuses in healthy state`() {
        val readiness = buildReadinessItems(
            HomeSnapshot(
                nowMillis = NOW,
                elapsedRealtimeMillis = 60_000L,
                model = HomeModelSnapshot(
                    agentName = "INSIGHT TERRA",
                    ready = true,
                    summary = "Local runtime available.",
                ),
                mapCatalog = OfflineMapCatalogState(
                    activePackId = "ontario",
                    packs = listOf(activeMapPack()),
                ),
                knowledgePackCount = 1,
                installedPackCount = 4,
                vaultDocumentCount = 3,
                visionSupportConfigured = true,
                plantAssetStatus = PlantAssetStatus(
                    enabled = true,
                    toolEnabled = true,
                    installState = PlantAssetInstallState.Ready,
                    assetVersion = "1",
                    checksum = "abc",
                    sourceChannel = "bundled",
                    installedAt = NOW - 1_000L,
                    lastVerifiedAt = NOW,
                ),
                freeStorageBytes = 9_000_000_000L,
                totalStorageBytes = 12_000_000_000L,
            ),
        )

        assertEquals(ReadinessStatus.READY, readiness.first { it.id == "ai_model" }.status)
        assertEquals(ReadinessStatus.READY, readiness.first { it.id == "maps" }.status)
        assertEquals(ReadinessStatus.READY, readiness.first { it.id == "library" }.status)
        assertEquals(ReadinessStatus.READY, readiness.first { it.id == "vault" }.status)
    }

    @Test
    fun `installed knowledge package satisfies vault readiness`() {
        val readiness = buildReadinessItems(
            HomeSnapshot(
                nowMillis = NOW,
                elapsedRealtimeMillis = 60_000L,
                knowledgePackCount = 1,
                vaultDocumentCount = 0,
            ),
        )

        assertEquals(ReadinessStatus.READY, readiness.first { it.id == "vault" }.status)
    }

    @Test
    fun `home ui state builds compact dashboard fields`() {
        val uiState = buildHomeUiState(
            HomeSnapshot(
                nowMillis = NOW,
                elapsedRealtimeMillis = 3_600_000L,
                battery = HomeBatterySnapshot(levelPercent = 72, charging = false, available = true),
                batterySparkline = listOf(80, 78, 76, 74, 73, 72),
                model = HomeModelSnapshot(
                    agentName = "INSIGHT TERRA",
                    ready = true,
                ),
                mapCatalog = OfflineMapCatalogState(
                    activePackId = "ontario",
                    packs = listOf(activeMapPack()),
                ),
                knowledgePackCount = 2,
                vaultDocumentCount = 1,
                installedPackCount = 5,
                sessions = listOf(
                    ChatSessionHistoryItem(
                        id = 336L,
                        title = "River crossing",
                        createdAt = NOW - 600_000L,
                        updatedAt = NOW - 120_000L,
                        lastMessagePreview = "Check alternate camp positions.",
                        lastMessageTimestamp = NOW - 120_000L,
                        messageCount = 9,
                    ),
                ),
                freeStorageBytes = 8_000_000_000L,
                totalStorageBytes = 10_000_000_000L,
            ),
        )

        assertEquals("72", uiState.batteryPct.toString())
        assertEquals(6, uiState.batterySparkline.size)
        assertFalse(uiState.agentSetupRequired)
        assertEquals("INSIGHT TERRA Companion", uiState.agentName)
        assertNotNull(uiState.recentSession)
        assertEquals(3, uiState.knowledgeSourceCount)
        assertEquals(
            listOf(HomeAction.NewChat, HomeAction.OpenMaps, HomeAction.OpenCatalog, HomeAction.OpenLibrary),
            uiState.quickActions.map { it.action },
        )
    }

    @Test
    fun `quick actions exclude field session even when recent session exists`() {
        val withoutSession = buildQuickActions(
            HomeSnapshot(
                nowMillis = NOW,
                elapsedRealtimeMillis = 60_000L,
            ),
        )
        assertFalse(withoutSession.any { it.action == HomeAction.ResumeChat })

        val withSession = buildQuickActions(
            HomeSnapshot(
                nowMillis = NOW,
                elapsedRealtimeMillis = 60_000L,
                sessions = listOf(
                    ChatSessionHistoryItem(
                        id = 7L,
                        title = "Route brief",
                        createdAt = NOW - 120_000L,
                        updatedAt = NOW - 30_000L,
                        lastMessagePreview = "Check the alternate route.",
                        lastMessageTimestamp = NOW - 30_000L,
                        messageCount = 6,
                    ),
                ),
            ),
        )

        assertFalse(withSession.any { it.action == HomeAction.ResumeChat })
    }

    @Test
    fun `quick actions match redesigned dashboard action set`() {
        val actions = buildQuickActions(
            HomeSnapshot(
                nowMillis = NOW,
                elapsedRealtimeMillis = 60_000L,
                mapCatalog = OfflineMapCatalogState(
                    activePackId = "toronto",
                    packs = listOf(activeMapPack().copy(pack = activeMapPack().pack.copy(title = "Toronto Street Detail"))),
                ),
            ),
        )

        assertEquals(listOf("Assistant", "Maps", "Store", "Library"), actions.map { it.label })
        assertEquals(
            listOf(HomeAction.NewChat, HomeAction.OpenMaps, HomeAction.OpenCatalog, HomeAction.OpenLibrary),
            actions.map { it.action },
        )
        assertTrue(actions.single { it.action == HomeAction.OpenMaps }.active)
    }

    @Test
    fun `home state labels avoid blocked template wording`() {
        val state = buildHomeUiState(
            HomeSnapshot(
                nowMillis = NOW,
                elapsedRealtimeMillis = 60_000L,
                sessions = listOf(
                    ChatSessionHistoryItem(
                        id = 7L,
                        title = "Route brief",
                        createdAt = NOW - 120_000L,
                        updatedAt = NOW - 30_000L,
                        lastMessagePreview = "Check the alternate route.",
                        lastMessageTimestamp = NOW - 30_000L,
                        messageCount = 6,
                    ),
                ),
            ),
        )

        val text = buildString {
            state.agentName?.let(::append)
            state.recentSession?.label?.let(::append)
            state.quickActions.forEach { append(it.label) }
            state.fieldReadinessItems.forEach { append(it.label).append(it.detail.orEmpty()) }
        }.lowercase()
        listOf("mission", "field session", "provisioning", "tactical", "command", "operation", "deployment", "runtime", "inference", "engine", "backend", "diagnostics").forEach { blocked ->
            assertFalse("Unexpected blocked term: $blocked", text.contains(blocked))
        }
    }

    @Test
    fun `map quick action keeps generic label even when active map is available`() {
        val actions = buildQuickActions(
            HomeSnapshot(
                nowMillis = NOW,
                elapsedRealtimeMillis = 60_000L,
                mapCatalog = OfflineMapCatalogState(
                    activePackId = "bc-terrain",
                    packs = listOf(activeMapPack().copy(pack = activeMapPack().pack.copy(title = "BC Terrain"))),
                ),
            ),
        )

        assertEquals("Maps", actions.single { it.action == HomeAction.OpenMaps }.label)
    }

    @Test
    fun `storage used ratio clamps into valid range`() {
        assertEquals(0f, deriveStorageUsedRatio(null, 10L), 0.001f)
        assertEquals(0f, deriveStorageUsedRatio(20L, 10L), 0.001f)
        assertEquals(0.5f, deriveStorageUsedRatio(50L, 100L), 0.001f)
    }

    private fun activeMapPack(): OfflineMapPackState = OfflineMapPackState(
        pack = PackSummary(
            id = "ontario",
            title = "Ontario",
            fileName = "ontario.mbtiles",
            category = PackCategory.Maps,
            status = PackStatus.Installed,
            sizeBytes = 1_000_000L,
            source = PackSource.PackageStore,
            description = "Ontario offline region",
            formatSpec = "MBTiles",
            hardwareFit = "Storage bound",
            tags = listOf("Canada"),
            localPath = "/packs/ontario.mbtiles",
        ),
        descriptor = OfflineMapValidationDescriptor(isRenderable = true),
        lifecycleStatus = OfflineMapPackLifecycleStatus.Active,
    )

    companion object {
        private const val NOW = 1_777_777_700_000L
    }
}
