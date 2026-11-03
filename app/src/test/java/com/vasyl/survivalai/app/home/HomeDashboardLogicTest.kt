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
import com.vasyl.survivalai.core.data.repository.ChatSessionHistoryItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Test

class HomeDashboardLogicTest {

    @Test
    fun `gps state reports no fix when permission is missing`() {
        val gps = deriveGpsState(
            HomeSnapshot(
                nowMillis = NOW,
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
    fun `readiness summary reports missing items without internal wording`() {
        val items = buildReadinessItems(
            HomeSnapshot(
                nowMillis = NOW,
            ),
        )

        val summary = buildReadinessSummary(items)

        assertEquals(ReadinessStatus.MISSING, summary.status)
        assertFalse(summary.label.lowercase().contains("critical"))
    }

    @Test
    fun `readiness items map to expected statuses in healthy state`() {
        val readiness = buildReadinessItems(
            HomeSnapshot(
                nowMillis = NOW,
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
                vaultDocumentCount = 3,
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

        assertEquals(HomeContentState.Ready, uiState.contentState)
        assertFalse(uiState.agentSetupRequired)
        assertEquals("INSIGHT TERRA Companion", uiState.agentName)
        assertNotNull(uiState.recentSession)
        assertEquals(3, uiState.knowledgeSourceCount)
        assertEquals("Ontario", uiState.activeMapName)
    }

    @Test
    fun `home state labels avoid blocked template wording`() {
        val state = buildHomeUiState(
            HomeSnapshot(
                nowMillis = NOW,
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
            state.attention?.let { append(it.text).append(it.actionLabel) }
            state.fieldReadinessItems.forEach { append(it.label).append(it.detail.orEmpty()) }
        }.lowercase()
        listOf("mission", "field session", "provisioning", "tactical", "command", "operation", "deployment", "runtime", "inference", "engine", "backend", "diagnostics").forEach { blocked ->
            assertFalse("Unexpected blocked term: $blocked", text.contains(blocked))
        }
    }

    @Test
    fun `content state is loading before anything has emitted`() {
        assertEquals(HomeContentState.Loading, homeContentStateFor(hasEmitted = false, failed = false, elapsedMillis = 0L))
    }

    @Test
    fun `content state is ready once real content has emitted`() {
        assertEquals(HomeContentState.Ready, homeContentStateFor(hasEmitted = true, failed = false, elapsedMillis = 50L))
    }

    @Test
    fun `content state is failed when the upstream failed`() {
        assertEquals(HomeContentState.Failed, homeContentStateFor(hasEmitted = false, failed = true, elapsedMillis = 5L))
    }

    @Test
    fun `content state is failed when nothing emitted before the timeout`() {
        assertEquals(
            HomeContentState.Loading,
            homeContentStateFor(hasEmitted = false, failed = false, elapsedMillis = HomeLoadTimeoutMillis - 1),
        )
        assertEquals(
            HomeContentState.Failed,
            homeContentStateFor(hasEmitted = false, failed = false, elapsedMillis = HomeLoadTimeoutMillis),
        )
        assertEquals(10_000L, HomeLoadTimeoutMillis)
    }

    @Test
    fun `default ui state is loading and carries no attention`() {
        val state = HomeUiState()
        assertEquals(HomeContentState.Loading, state.contentState)
        assertEquals(null, state.attention)
    }

    @Test
    fun `built ui state is ready`() {
        assertEquals(HomeContentState.Ready, buildHomeUiState(HomeSnapshot(nowMillis = NOW)).contentState)
    }

    @Test
    fun `attention names the first item that needs setup and links to its action`() {
        val state = buildHomeUiState(
            HomeSnapshot(
                nowMillis = NOW,
                model = HomeModelSnapshot(agentName = "INSIGHT TERRA", ready = false),
                knowledgePackCount = 1,
                mapCatalog = OfflineMapCatalogState(activePackId = "ontario", packs = listOf(activeMapPack())),
                freeStorageBytes = 9_000_000_000L,
                totalStorageBytes = 12_000_000_000L,
            ),
        )

        val attention = state.attention
        assertNotNull(attention)
        assertTrue(attention!!.text.contains("Assistant"))
        assertEquals(HomeAction.OpenSettings, attention.action)
        assertFalse(attention.text.lowercase().contains("critical"))
    }

    @Test
    fun `attention mentions how many more items need attention`() {
        val state = buildHomeUiState(HomeSnapshot(nowMillis = NOW))
        val attention = state.attention!!
        assertTrue(attention.text.contains("more"))
    }

    @Test
    fun `attention is absent when everything is ready`() {
        val state = buildHomeUiState(
            HomeSnapshot(
                nowMillis = NOW,
                model = HomeModelSnapshot(agentName = "INSIGHT TERRA", ready = true),
                mapCatalog = OfflineMapCatalogState(activePackId = "ontario", packs = listOf(activeMapPack())),
                knowledgePackCount = 1,
                vaultDocumentCount = 1,
                freeStorageBytes = 9_000_000_000L,
                totalStorageBytes = 12_000_000_000L,
            ),
        )
        assertEquals(null, state.attention)
    }

    @Test
    fun `load flow stays loading then emits the real content`() = runTest {
        val content = buildHomeUiState(HomeSnapshot(nowMillis = NOW))
        val emitted = homeLoadFlow(flowOf(content), timeoutMillis = 5_000L).toList()
        assertEquals(listOf(HomeContentState.Loading, HomeContentState.Ready), emitted.map { it.contentState })
    }

    @Test
    fun `load flow turns an upstream failure into failed without crashing`() = runTest {
        val emitted = homeLoadFlow(flow<HomeUiState> { throw IllegalStateException("boom") }, timeoutMillis = 5_000L).toList()
        assertEquals(listOf(HomeContentState.Loading, HomeContentState.Failed), emitted.map { it.contentState })
    }

    @Test
    fun `load flow times out when upstream never emits`() = runTest {
        val emitted = homeLoadFlow(flow<HomeUiState> { awaitCancellation() }, timeoutMillis = 10_000L).take(2).toList()
        assertEquals(listOf(HomeContentState.Loading, HomeContentState.Failed), emitted.map { it.contentState })
        assertEquals(10_000L, currentTime)
    }

    @Test
    fun `load flow fails when upstream completes without ever emitting`() = runTest {
        val emitted = homeLoadFlow(emptyFlow(), timeoutMillis = 10_000L).toList()
        assertEquals(listOf(HomeContentState.Loading, HomeContentState.Failed), emitted.map { it.contentState })
        assertEquals(0L, currentTime)
    }

    @Test
    fun `late emission replaces a timeout failure with ready`() = runTest {
        val content = buildHomeUiState(HomeSnapshot(nowMillis = NOW))
        val upstream = flow {
            delay(15_000L)
            emit(content)
        }
        val emitted = homeLoadFlow(upstream, timeoutMillis = 10_000L).toList()
        assertEquals(
            listOf(HomeContentState.Loading, HomeContentState.Failed, HomeContentState.Ready),
            emitted.map { it.contentState },
        )
    }

    @Test
    fun `load flow does not time out once content arrived`() = runTest {
        val content = buildHomeUiState(HomeSnapshot(nowMillis = NOW))
        val upstream = flow {
            emit(content)
            delay(30_000L)
        }
        val emitted = homeLoadFlow(upstream, timeoutMillis = 10_000L).toList()
        assertEquals(listOf(HomeContentState.Loading, HomeContentState.Ready), emitted.map { it.contentState })
    }

    @Test
    fun `load flow keeps previous content instead of flashing loading on restart`() = runTest {
        val previous = buildHomeUiState(HomeSnapshot(nowMillis = NOW))
        val emitted = homeLoadFlow(
            flow<HomeUiState> { awaitCancellation() },
            timeoutMillis = 10_000L,
            previous = previous,
        ).take(1).toList()
        assertEquals(listOf(HomeContentState.Ready), emitted.map { it.contentState })
        // Never times out into Failed while content is already on screen.
        val later = withTimeoutOrNull(60_000L) {
            homeLoadFlow(flow<HomeUiState> { awaitCancellation() }, 10_000L, previous).take(2).toList()
        }
        assertEquals(null, later)
    }

    @Test
    fun `pending model check is not reported as a missing assistant`() {
        val state = buildHomeUiState(
            HomeSnapshot(
                nowMillis = NOW,
                model = HomeModelSnapshot(agentName = "INSIGHT TERRA", checking = true),
                mapCatalog = OfflineMapCatalogState(activePackId = "ontario", packs = listOf(activeMapPack())),
                knowledgePackCount = 1,
                vaultDocumentCount = 1,
                freeStorageBytes = 9_000_000_000L,
                totalStorageBytes = 12_000_000_000L,
            ),
        )
        assertEquals(ReadinessStatus.CHECKING, state.fieldReadinessItems.first { it.id == "ai_model" }.status)
        assertEquals(null, state.attention)
    }

    @Test
    fun `storage used ratio clamps into valid range`() {
        assertEquals(0f, deriveStorageUsedRatio(null, 10L), 0.001f)
        assertEquals(0f, deriveStorageUsedRatio(20L, 10L), 0.001f)
        assertEquals(0.5f, deriveStorageUsedRatio(50L, 100L), 0.001f)
    }

    @Test
    fun `nearly full storage is almost full and opens the library, not missing or the store`() {
        val storage = buildReadinessItems(
            HomeSnapshot(nowMillis = NOW, freeStorageBytes = 15L, totalStorageBytes = 100L),
        ).first { it.id == "storage" }

        assertEquals(ReadinessStatus.PARTIAL, storage.status)
        assertEquals("Almost full", storage.badgeLabel)
        assertEquals(HomeAction.OpenLibrary, storage.action)
    }

    @Test
    fun `storage under the shared threshold has no badge override`() {
        val storage = buildReadinessItems(
            HomeSnapshot(nowMillis = NOW, freeStorageBytes = 50L, totalStorageBytes = 100L),
        ).first { it.id == "storage" }

        assertEquals(null, storage.badgeLabel)
        assertEquals(HomeAction.OpenCatalog, storage.action)
    }

    @Test
    fun `storage warning threshold is shared and switches just above it`() {
        assertEquals(0.8f, STORAGE_ALMOST_FULL_RATIO, 0.0001f)
        assertTrue(isStorageAlmostFull(0.81f))
        assertFalse(isStorageAlmostFull(0.8f))
        assertFalse(isStorageAlmostFull(null))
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
