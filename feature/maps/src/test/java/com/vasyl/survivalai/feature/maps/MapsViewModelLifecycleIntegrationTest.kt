package com.vasyl.survivalai.feature.maps

import android.os.Looper
import androidx.lifecycle.viewModelScope
import com.vasyl.survivalai.core.common.model.DraftChatAttachment
import com.vasyl.survivalai.core.common.model.LlmRuntimeSettings
import com.vasyl.survivalai.core.common.model.PackCategory
import com.vasyl.survivalai.core.common.model.MapSourceOptionSummary
import com.vasyl.survivalai.core.common.model.PackStoreDeliveryMode
import com.vasyl.survivalai.core.common.model.PackStoreSummary
import com.vasyl.survivalai.core.common.model.PackSource
import com.vasyl.survivalai.core.common.model.PackStatus
import com.vasyl.survivalai.core.data.db.dao.MapsDao
import com.vasyl.survivalai.core.data.db.dao.PacksDao
import com.vasyl.survivalai.core.data.db.entity.PackEntity
import com.vasyl.survivalai.core.data.db.entity.SavedLocationEntity
import com.vasyl.survivalai.core.data.preferences.AppPreferences
import com.vasyl.survivalai.core.data.preferences.AppPreferencesRepository
import com.vasyl.survivalai.core.data.preferences.LegacyAgentConfiguration
import com.vasyl.survivalai.core.data.repository.DefaultMapPackLifecycleManager
import com.vasyl.survivalai.core.data.repository.MapPackLifecycleManager
import com.vasyl.survivalai.core.data.repository.MapsRepository
import com.vasyl.survivalai.core.data.repository.OfflineMapPackInspector
import com.vasyl.survivalai.core.data.repository.PacksRepository
import com.vasyl.survivalai.core.data.repository.SharedContextAttachmentRepository
import com.vasyl.survivalai.core.storage.StorageManager
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [34])
class MapsViewModelLifecycleIntegrationTest {
    private val activeViewModels = mutableListOf<MapsViewModel>()

    @After
    fun tearDown() {
        activeViewModels.forEach { viewModel ->
            viewModel.viewModelScope.cancel()
        }
        activeViewModels.clear()
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun `install activation resolver and maps state converge on the new active pack`() {
        runBlocking {
            val harness = createHarness()
            val viewModel = harness.createViewModel()
            val collectionJob = launch { viewModel.uiState.collect { } }
            val mapFile = tempStyleBundle("maps-viewmodel-ready")

            harness.packsDao.upsert(mapEntity(id = "ready-pack", localPath = mapFile.absolutePath))
            val activationResult = harness.lifecycleManager.onPackInstalled("ready-pack")
            val state = awaitState(viewModel) {
                it.activeMapPackId == "ready-pack" &&
                    it.activePack?.packId == "ready-pack" &&
                    it.activePack?.isRenderable == true &&
                    it.renderState == MapRenderState.LoadingPack
            }

            assertEquals("ready-pack", activationResult.activePackId)
            assertEquals("ready-pack", harness.preferences.current.selectedMapPackId)
            assertEquals("ready-pack", state.activeMapPackId)
            assertTrue(state.renderableMapPackIds.contains("ready-pack"))
            assertTrue(state.selectedPackIssue == null)

            collectionJob.cancel()
            mapFile.deleteRecursively()
        }
    }

    @Test
    fun `invalid pack activation stays out of the active map state and surfaces an error`() {
        runBlocking {
            val harness = createHarness()
            val viewModel = harness.createViewModel()
            val collectionJob = launch { viewModel.uiState.collect { } }
            val brokenDirectory = Files.createTempDirectory("maps-viewmodel-invalid").toFile().apply {
                File(this, "style.json").writeText(
                    """
                    {
                      "version": 8,
                      "sources": {
                        "remote": {
                          "type": "vector",
                          "url": "https://example.com/tiles.json"
                        }
                      },
                      "layers": [
                        {
                          "id": "remote-lines",
                          "type": "line",
                          "source": "remote",
                          "source-layer": "terrain"
                        }
                      ]
                    }
                    """.trimIndent(),
                )
            }

            harness.packsDao.upsert(mapEntity(id = "broken-pack", localPath = brokenDirectory.absolutePath))
            viewModel.activateMapPack("broken-pack")
            val state = awaitState(viewModel) {
                it.renderState is MapRenderState.InvalidPack &&
                    (it.renderState as MapRenderState.InvalidPack).errors.first().contains("remote URL")
            }

            assertFalse(harness.preferences.current.selectedMapPackId == "broken-pack")
            assertFalse(state.activeMapPackId == "broken-pack")
            assertFalse(state.activePack?.packId == "broken-pack")
            assertFalse(state.renderableMapPackIds.contains("broken-pack"))
            assertTrue((state.renderState as MapRenderState.InvalidPack).errors.first().contains("remote URL"))

            collectionJob.cancel()
            brokenDirectory.deleteRecursively()
        }
    }

    @Test
    fun `renderer tile failures keep the active map selection`() {
        runBlocking {
            val harness = createHarness()
            val viewModel = harness.createViewModel()
            val collectionJob = launch { viewModel.uiState.collect { } }
            val mapFile = tempStyleBundle("maps-viewmodel-runtime-failure")

            harness.packsDao.upsert(mapEntity(id = "runtime-pack", localPath = mapFile.absolutePath))
            harness.lifecycleManager.onPackInstalled("runtime-pack")
            awaitState(viewModel) {
                it.activeMapPackId == "runtime-pack" &&
                    it.activePack?.packId == "runtime-pack"
            }

            viewModel.updateRenderState(
                MapRenderState.TileSourceFailed("Local sprite atlas could not be loaded."),
            )
            val state = awaitState(viewModel) {
                it.activeMapPackId == "runtime-pack" &&
                    it.activePack?.packId == "runtime-pack" &&
                    it.renderState is MapRenderState.TileSourceFailed
            }

            assertEquals("runtime-pack", harness.preferences.current.selectedMapPackId)
            assertTrue((state.renderState as MapRenderState.TileSourceFailed).message.contains("sprite atlas"))

            collectionJob.cancel()
            mapFile.deleteRecursively()
        }
    }

    @Test
    fun `transient renderer tile failures recover without clearing the active map selection`() {
        runBlocking {
            val harness = createHarness()
            val viewModel = harness.createViewModel()
            val collectionJob = launch { viewModel.uiState.collect { } }
            val mapFile = tempStyleBundle("maps-viewmodel-runtime-transient-failure")

            harness.packsDao.upsert(mapEntity(id = "runtime-pack", localPath = mapFile.absolutePath))
            harness.lifecycleManager.onPackInstalled("runtime-pack")
            val activeState = awaitState(viewModel) {
                it.activeMapPackId == "runtime-pack" &&
                    it.activePack?.packId == "runtime-pack"
            }
            val runtimePack = activeState.activePack ?: throw AssertionError("Expected runtime pack to be active")

            viewModel.updateRenderState(
                MapRenderState.TileSourceFailed("Local sprite atlas could not be loaded."),
            )
            delay(50)
            viewModel.updateRenderState(MapRenderState.Ready(runtimePack))

            val recoveredState = awaitState(viewModel) {
                it.activeMapPackId == "runtime-pack" &&
                    it.activePack?.packId == "runtime-pack" &&
                    (it.renderState as? MapRenderState.Ready)?.pack?.packId == "runtime-pack"
            }

            assertEquals("runtime-pack", harness.preferences.current.selectedMapPackId)
            assertEquals("runtime-pack", recoveredState.activeMapPackId)

            collectionJob.cancel()
            mapFile.deleteRecursively()
        }
    }

    @Test
    fun `overlay packs surface as supporting overlays without becoming the active map`() {
        runBlocking {
            val harness = createHarness()
            val viewModel = harness.createViewModel()
            val collectionJob = launch { viewModel.uiState.collect { } }
            val overlayFile = tempGeoJsonOverlay("maps-viewmodel-overlay")

            harness.packsDao.upsert(mapEntity(id = "overlay-pack", localPath = overlayFile.absolutePath))
            val state = awaitState(viewModel) {
                it.activeMapPackId == BUNDLED_FALLBACK_PACK_ID &&
                    it.activePack?.packId == BUNDLED_FALLBACK_PACK_ID &&
                    it.mapPacks.any { pack -> pack.id == "overlay-pack" } &&
                    it.supportingOverlayPacks.any { runtime -> runtime.packId == "overlay-pack" }
            }

            assertEquals(BUNDLED_FALLBACK_PACK_ID, state.activeMapPackId)
            assertEquals(BUNDLED_FALLBACK_PACK_ID, state.activePack?.packId)
            assertTrue(state.supportingOverlayPacks.any { runtime -> runtime.packId == "overlay-pack" })

            collectionJob.cancel()
            overlayFile.delete()
        }
    }

    @Test
    fun `heading up preference toggles through maps view model`() {
        runBlocking {
            val harness = createHarness()
            val viewModel = harness.createViewModel()
            val collectionJob = launch { viewModel.uiState.collect { } }

            val initialState = awaitState(viewModel) { it.headingUp }
            viewModel.setHeadingUp(false)
            val updatedState = awaitState(viewModel) { !it.headingUp }

            assertTrue(initialState.headingUp)
            assertFalse(updatedState.headingUp)
            assertFalse(harness.preferences.current.headingUpOnMaps)

            collectionJob.cancel()
        }
    }

    @Test
    fun `preference updates do not reset a ready map back to loading`() {
        runBlocking {
            val harness = createHarness()
            val viewModel = harness.createViewModel()
            val collectionJob = launch { viewModel.uiState.collect { } }
            val mapFile = tempStyleBundle("maps-viewmodel-stable")

            harness.packsDao.upsert(mapEntity(id = "stable-pack", localPath = mapFile.absolutePath))
            harness.lifecycleManager.onPackInstalled("stable-pack")
            val loadingState = awaitState(viewModel) {
                it.activeMapPackId == "stable-pack" &&
                    it.activePack?.packId == "stable-pack" &&
                    it.renderState == MapRenderState.LoadingPack
            }

            val readyState = MapRenderState.Ready(checkNotNull(loadingState.activePack))
            viewModel.updateRenderState(readyState)
            harness.preferences.setSavedMapViewport(
                com.vasyl.survivalai.core.common.model.SavedMapViewport(
                    centerLat = 45.5231,
                    centerLon = -122.6765,
                    zoom = 8.5,
                    bearing = 0.0,
                    pitch = 0.0,
                    packId = "stable-pack",
                ),
            )

            val stableState = awaitState(viewModel) {
                it.renderState is MapRenderState.Ready && it.currentViewport?.packId == "stable-pack"
            }

            assertEquals("stable-pack", stableState.activeMapPackId)
            assertTrue(stableState.renderState is MapRenderState.Ready)

            collectionJob.cancel()
            mapFile.deleteRecursively()
        }
    }

    @Test
    fun `grid toggle persists through preferences and ui state`() {
        runBlocking {
            val harness = createHarness()
            val viewModel = harness.createViewModel()
            val collectionJob = launch { viewModel.uiState.collect { } }

            assertTrue(viewModel.uiState.value.showGrid)

            viewModel.toggleGrid()
            val hiddenState = awaitState(viewModel) { !it.showGrid }
            assertFalse(hiddenState.showGrid)
            assertFalse(harness.preferences.current.showGridOnMaps)

            viewModel.toggleGrid()
            val restoredState = awaitState(viewModel) { it.showGrid }
            assertTrue(restoredState.showGrid)
            assertTrue(harness.preferences.current.showGridOnMaps)

            collectionJob.cancel()
        }
    }

    @Test
    fun `non saved navigation target restores after viewmodel recreation`() {
        runBlocking {
            val harness = createHarness()
            val firstViewModel = harness.createViewModel()
            val firstCollectionJob = launch { firstViewModel.uiState.collect { } }

            firstViewModel.selectDroppedPin(latitude = 49.2827, longitude = -123.1207)
            firstViewModel.startNavigationToSelectedPlace()
            awaitState(firstViewModel) { it.activeNavigationPlace?.title == "Dropped pin" }

            firstCollectionJob.cancel()

            val restoredViewModel = harness.createViewModel()
            val restoredCollectionJob = launch { restoredViewModel.uiState.collect { } }
            val restoredState = awaitState(restoredViewModel) {
                it.activeNavigationPlace?.title == "Dropped pin" &&
                    it.activeNavigationPlace?.latitude == 49.2827
            }

            assertEquals("Dropped pin", restoredState.activeNavigationPlace?.title)
            assertEquals(49.2827, restoredState.activeNavigationPlace?.latitude ?: 0.0, 0.0)
            assertEquals(-123.1207, restoredState.activeNavigationPlace?.longitude ?: 0.0, 0.0)

            restoredCollectionJob.cancel()
        }
    }

    @Test
    fun `archived trail can be listed reloaded and deleted`() {
        runBlocking {
            val harness = createHarness()
            val viewModel = harness.createViewModel()
            val collectionJob = launch { viewModel.uiState.collect { } }

            harness.mapsRepository.replaceBacktrackTrail(
                listOf(
                    com.vasyl.survivalai.core.common.model.LocationSnapshot(
                        latitude = 49.2827,
                        longitude = -123.1207,
                        accuracyMeters = 6.0f,
                        capturedAtEpochMillis = 1_000L,
                    ),
                    com.vasyl.survivalai.core.common.model.LocationSnapshot(
                        latitude = 49.2830,
                        longitude = -123.1210,
                        accuracyMeters = 6.5f,
                        capturedAtEpochMillis = 2_000L,
                    ),
                ),
            )
            awaitState(viewModel) { it.backtrackTrail.size == 2 }

            viewModel.archiveBacktrackTrail()
            val archivedState = awaitState(viewModel) { it.savedTracks.size == 1 }
            val trackId = archivedState.savedTracks.single().id

            viewModel.clearBacktrackTrail()
            awaitState(viewModel) { it.backtrackTrail.isEmpty() }

            viewModel.loadSavedTrack(trackId)
            val restoredTrail = awaitState(viewModel) {
                it.backtrackTrail.size == 2 && it.currentViewport != null && !it.followGps
            }
            assertEquals(2, restoredTrail.backtrackTrail.size)
            assertEquals(49.28285, restoredTrail.currentViewport?.centerLat ?: 0.0, 0.0001)
            assertEquals(-123.12085, restoredTrail.currentViewport?.centerLon ?: 0.0, 0.0001)

            viewModel.deleteSavedTrack(trackId)
            val deletedState = awaitState(viewModel) { it.savedTracks.isEmpty() }
            assertTrue(deletedState.savedTracks.isEmpty())

            collectionJob.cancel()
        }
    }

    @Test
    fun `saved track can be renamed from the maps workflow`() {
        runBlocking {
            val harness = createHarness()
            harness.mapsRepository.replaceBacktrackTrail(
                listOf(
                    com.vasyl.survivalai.core.common.model.LocationSnapshot(
                        latitude = 49.2827,
                        longitude = -123.1207,
                        accuracyMeters = 6.0f,
                        capturedAtEpochMillis = 1_000L,
                    ),
                    com.vasyl.survivalai.core.common.model.LocationSnapshot(
                        latitude = 49.2830,
                        longitude = -123.1210,
                        accuracyMeters = 6.5f,
                        capturedAtEpochMillis = 2_000L,
                    ),
                ),
            )
            val viewModel = harness.createViewModel()
            val collectionJob = launch { viewModel.uiState.collect { } }

            awaitState(viewModel) { it.backtrackTrail.size == 2 }
            viewModel.archiveBacktrackTrail()
            val archivedState = awaitState(viewModel) { it.savedTracks.size == 1 }
            val trackId = archivedState.savedTracks.single().id

            viewModel.beginSavedTrackEdit(trackId)
            awaitState(viewModel) { it.editingSavedTrackId == trackId }
            viewModel.updateSavedTrackDraftTitle("Renamed Patrol")
            viewModel.renameSavedTrack(trackId)

            val renamedState = awaitState(viewModel) {
                it.savedTracks.single().title == "Renamed Patrol" &&
                    it.editingSavedTrackId == null
            }
            assertEquals("Renamed Patrol", renamedState.savedTracks.single().title)

            collectionJob.cancel()
        }
    }

    @Test
    fun `active trail can be attached for chat`() {
        runBlocking {
            val harness = createHarness()
            harness.mapsRepository.replaceBacktrackTrail(
                listOf(
                    com.vasyl.survivalai.core.common.model.LocationSnapshot(
                        latitude = 49.2827,
                        longitude = -123.1207,
                        accuracyMeters = 6.0f,
                        capturedAtEpochMillis = 1_000L,
                    ),
                    com.vasyl.survivalai.core.common.model.LocationSnapshot(
                        latitude = 49.2830,
                        longitude = -123.1210,
                        accuracyMeters = 6.5f,
                        capturedAtEpochMillis = 2_000L,
                    ),
                ),
            )
            val viewModel = harness.createViewModel()
            val collectionJob = launch { viewModel.uiState.collect { } }

            awaitState(viewModel) { it.backtrackTrail.size == 2 }
            var openedChat = false
            viewModel.queueBacktrackTrailForChat { openedChat = true }

            val queuedState = awaitState(viewModel) { it.message == "Trail summary attached. Opening Assistant." }
            val attachment = harness.attachmentsRepository.observePendingAttachments().value.single()
            assertEquals("Trail summary", attachment.name)
            assertTrue(attachment.contextSummary.contains("Trail summary from Maps"))
            assertTrue(attachment.contextSummary.contains("Point count: 2"))
            assertTrue(queuedState.message?.contains("Trail summary attached") == true)
            assertTrue(openedChat)

            collectionJob.cancel()
        }
    }

    @Test
    fun `saved track can be attached for chat without loading it`() {
        runBlocking {
            val harness = createHarness()
            val savedTrack = harness.mapsRepository.saveTrack(
                title = "Ridge Patrol",
                points = listOf(
                    com.vasyl.survivalai.core.common.model.LocationSnapshot(
                        latitude = 49.2827,
                        longitude = -123.1207,
                        accuracyMeters = 6.0f,
                        capturedAtEpochMillis = 1_000L,
                    ),
                    com.vasyl.survivalai.core.common.model.LocationSnapshot(
                        latitude = 49.2830,
                        longitude = -123.1210,
                        accuracyMeters = 6.5f,
                        capturedAtEpochMillis = 2_000L,
                    ),
                ),
                sourceLabel = "Backtrack trail",
            )
            val viewModel = harness.createViewModel()
            val collectionJob = launch { viewModel.uiState.collect { } }

            awaitState(viewModel) { it.savedTracks.size == 1 }
            var openedChat = false
            viewModel.queueSavedTrackForChat(savedTrack.id) { openedChat = true }

            val queuedState = awaitState(viewModel) { it.message == "Ridge Patrol attached. Opening Assistant." }
            val attachment = harness.attachmentsRepository.observePendingAttachments().value.single()
            assertEquals("Trail Ridge Patrol", attachment.name)
            assertTrue(attachment.contextSummary.contains("Trail summary from Maps"))
            assertTrue(attachment.contextSummary.contains("Point count: 2"))
            assertTrue(queuedState.backtrackTrail.isEmpty())
            assertTrue(openedChat)

            collectionJob.cancel()
        }
    }

    @Test
    fun `active navigation brief can be attached for chat`() {
        runBlocking {
            val harness = createHarness()
            val viewModel = harness.createViewModel()
            val collectionJob = launch { viewModel.uiState.collect { } }

            viewModel.selectDroppedPin(latitude = 49.2827, longitude = -123.1207)
            viewModel.startNavigationToSelectedPlace()
            awaitState(viewModel) { it.activeNavigationPlace?.title == "Dropped pin" }

            var openedChat = false
            viewModel.queueActiveNavigationBriefForChat { openedChat = true }

            val queuedState = awaitState(viewModel) { it.message == "Navigation summary attached. Opening Assistant." }
            val attachment = harness.attachmentsRepository.observePendingAttachments().value.single()
            assertEquals("Navigation summary Dropped pin", attachment.name)
            assertTrue(attachment.contextSummary.contains("Navigation summary from Maps"))
            assertTrue(attachment.contextSummary.contains("Target: Dropped pin"))
            assertTrue(queuedState.activeNavigationPlace?.title == "Dropped pin")
            assertTrue(openedChat)

            collectionJob.cancel()
        }
    }

    @Test
    fun `tactical sector brief can be attached for chat`() {
        runBlocking {
            val harness = createHarness()
            val viewModel = harness.createViewModel()
            val collectionJob = launch { viewModel.uiState.collect { } }

            viewModel.selectDroppedPin(latitude = 49.2827, longitude = -123.1207)
            viewModel.startNavigationToSelectedPlace()
            awaitState(viewModel) { it.activeNavigationPlace?.title == "Dropped pin" }

            var openedChat = false
            viewModel.queueTacticalSectorForChat { openedChat = true }

            val queuedState = awaitState(viewModel) { it.message == "Map area summary attached. Opening Assistant." }
            val attachment = harness.attachmentsRepository.observePendingAttachments().value.single()
            assertEquals("Map area", attachment.name)
            assertTrue(attachment.contextSummary.contains("Map area summary from Maps"))
            assertTrue(attachment.contextSummary.contains("Target: Dropped pin"))
            assertTrue(queuedState.activeNavigationPlace?.title == "Dropped pin")
            assertTrue(openedChat)

            collectionJob.cancel()
        }
    }

    @Test
    fun `current location can be attached for chat`() {
        runBlocking {
            val harness = createHarness(
                locationContextProvider = object : LocationContextProvider {
                    override suspend fun buildLocationBlock() = com.vasyl.survivalai.core.common.model.LocationContextBlock(
                        title = "Location",
                        content = "CURRENT_LOCATION_MARKER",
                    )
                },
            )
            val viewModel = harness.createViewModel()
            val collectionJob = launch { viewModel.uiState.collect { } }

            var openedChat = false
            viewModel.queueCurrentLocationForChat { openedChat = true }

            val queuedState = awaitState(viewModel) {
                it.message == "Current coordinates attached. Opening Assistant for a location-aware prompt."
            }
            val attachment = harness.attachmentsRepository.observePendingAttachments().value.single()
            assertEquals("Current location", attachment.name)
            assertTrue(attachment.contextSummary.contains("Location attachment from Maps"))
            assertTrue(attachment.contextSummary.contains("CURRENT_LOCATION_MARKER"))
            assertTrue(openedChat)
            assertEquals(
                "Current coordinates attached. Opening Assistant for a location-aware prompt.",
                queuedState.message,
            )

            collectionJob.cancel()
        }
    }

    @Test
    fun `current location share respects the location context setting`() {
        runBlocking {
            val harness = createHarness(
                initialPreferences = AppPreferences(locationContextEnabled = false),
                locationContextProvider = object : LocationContextProvider {
                    override suspend fun buildLocationBlock() = com.vasyl.survivalai.core.common.model.LocationContextBlock(
                        title = "Location",
                        content = "CURRENT_LOCATION_MARKER",
                    )
                },
            )
            val viewModel = harness.createViewModel()
            val collectionJob = launch { viewModel.uiState.collect { } }

            var openedChat = false
            viewModel.queueCurrentLocationForChat { openedChat = true }

            val state = awaitState(viewModel) {
                it.message == "Enable Location Context in Settings before sharing your current fix."
            }
            assertTrue(harness.attachmentsRepository.observePendingAttachments().value.isEmpty())
            assertFalse(openedChat)
            assertEquals("Enable Location Context in Settings before sharing your current fix.", state.message)

            collectionJob.cancel()
        }
    }

    @Test
    fun `imported trail is archived and saved track export uses stored points`() {
        runBlocking {
            val harness = createHarness()
            harness.mapsInterchangeRepository.nextImportedTrackResult = MapTrackImportResult(
                tracks = listOf(
                    ImportedMapTrack(
                        title = "ridge loop",
                        points = listOf(
                            com.vasyl.survivalai.core.common.model.LocationSnapshot(
                                latitude = 49.25,
                                longitude = -123.10,
                                accuracyMeters = 5.0f,
                                capturedAtEpochMillis = 1_000L,
                            ),
                            com.vasyl.survivalai.core.common.model.LocationSnapshot(
                                latitude = 49.26,
                                longitude = -123.11,
                                accuracyMeters = 5.2f,
                                capturedAtEpochMillis = 2_000L,
                            ),
                        ),
                    ),
                ),
                sourceLabel = "ridge-loop.gpx",
            )
            val viewModel = harness.createViewModel()
            val collectionJob = launch { viewModel.uiState.collect { } }

            viewModel.importBacktrackTrail(android.net.Uri.parse("content://tracks/ridge-loop.gpx"))
            val importedState = awaitState(viewModel) {
                it.backtrackTrail.size == 2 && it.savedTracks.size == 1
            }
            val track = importedState.savedTracks.single()
            assertEquals("ridge loop", track.title)

            viewModel.exportSavedTrack(track.id, android.net.Uri.parse("content://exports/ridge-loop.gpx"))
            awaitState(viewModel) { harness.mapsInterchangeRepository.lastExportedTrackPointCount == 2 }
            assertEquals(2, harness.mapsInterchangeRepository.lastExportedTrackPointCount)

            collectionJob.cancel()
        }
    }

    @Test
    fun `multi track import loads the primary trail and archives every track`() {
        runBlocking {
            val harness = createHarness()
            harness.mapsInterchangeRepository.nextImportedTrackResult = MapTrackImportResult(
                tracks = listOf(
                    ImportedMapTrack(
                        title = "short loop",
                        points = listOf(
                            com.vasyl.survivalai.core.common.model.LocationSnapshot(
                                latitude = 49.25,
                                longitude = -123.10,
                                accuracyMeters = 5.0f,
                                capturedAtEpochMillis = 1_000L,
                            ),
                            com.vasyl.survivalai.core.common.model.LocationSnapshot(
                                latitude = 49.26,
                                longitude = -123.11,
                                accuracyMeters = 5.2f,
                                capturedAtEpochMillis = 2_000L,
                            ),
                        ),
                    ),
                    ImportedMapTrack(
                        title = "long loop",
                        points = listOf(
                            com.vasyl.survivalai.core.common.model.LocationSnapshot(
                                latitude = 49.27,
                                longitude = -123.12,
                                accuracyMeters = 5.0f,
                                capturedAtEpochMillis = 3_000L,
                            ),
                            com.vasyl.survivalai.core.common.model.LocationSnapshot(
                                latitude = 49.28,
                                longitude = -123.13,
                                accuracyMeters = 5.1f,
                                capturedAtEpochMillis = 4_000L,
                            ),
                            com.vasyl.survivalai.core.common.model.LocationSnapshot(
                                latitude = 49.29,
                                longitude = -123.14,
                                accuracyMeters = 5.2f,
                                capturedAtEpochMillis = 5_000L,
                            ),
                        ),
                    ),
                ),
                sourceLabel = "patrol-bundle.gpx",
            )
            val viewModel = harness.createViewModel()
            val collectionJob = launch { viewModel.uiState.collect { } }

            viewModel.importBacktrackTrail(android.net.Uri.parse("content://tracks/patrol-bundle.gpx"))
            val importedState = awaitState(viewModel) {
                it.backtrackTrail.size == 3 && it.savedTracks.size == 2
            }

            assertEquals("long loop", importedState.savedTracks.first().title)
            assertEquals("short loop", importedState.savedTracks.last().title)
            assertEquals(49.27, importedState.backtrackTrail.first().latitude, 0.0)
            assertTrue(importedState.message?.contains("Imported 2 track(s)") == true)

            collectionJob.cancel()
        }
    }

    @Test
    fun `saved place selection prefills form and updates bookmark`() {
        runBlocking {
            val harness = createHarness()
            harness.mapsRepository.saveLocation(
                title = "Old Cache",
                note = "Original note",
                category = "Caches",
                latitude = 49.2827,
                longitude = -123.1207,
                capturedAtEpochMillis = 1_000L,
            )
            val viewModel = harness.createViewModel()
            val collectionJob = launch { viewModel.uiState.collect { } }
            val initialState = awaitState(viewModel) { it.savedLocations.size == 1 }
            val locationId = initialState.savedLocations.single().id

            viewModel.selectSavedLocation(locationId)
            val selectedState = awaitState(viewModel) {
                it.selectedPlace?.id == locationId && it.waypointTitle == "Old Cache"
            }
            assertEquals("Original note", selectedState.waypointNote)
            assertEquals("Caches", selectedState.waypointCategory)

            viewModel.updateWaypointTitle("Updated Cache")
            viewModel.updateWaypointNote("Updated note")
            viewModel.updateWaypointCategory("Field Ops")
            viewModel.saveSelectedPlace()

            val updatedState = awaitState(viewModel) {
                it.savedLocations.single().title == "Updated Cache" &&
                    it.selectedPlace?.title == "Updated Cache"
            }
            assertEquals("Updated note", updatedState.savedLocations.single().note)
            assertEquals("Field Ops", updatedState.savedLocations.single().category)

            collectionJob.cancel()
        }
    }

    @Test
    fun `regional downloader refreshes installed option state and preserves selection`() {
        runBlocking {
            val harness = createHarness()
            val sourcePack = regionalPack(id = "regional-catalog", title = "Regional Catalog")
            harness.mapsRegionalCatalogRepository.catalog = RegionalMapCatalog(listOf(sourcePack))
            harness.mapsRegionalCatalogRepository.optionsBySource[sourcePack.id] = listOf(
                regionalOption(id = "ca-on", groupLabel = "Canada", regionLabel = "Ontario", description = "Available"),
                regionalOption(id = "ca-bc", groupLabel = "Canada", regionLabel = "British Columbia", description = "Available"),
            )
            harness.mapsRegionalCatalogRepository.installHandler = { option, onProgress ->
                onProgress(0.5f)
                harness.mapsRegionalCatalogRepository.optionsBySource[sourcePack.id] = listOf(
                    regionalOption(id = "ca-on", groupLabel = "Canada", regionLabel = "Ontario", description = "Available"),
                    regionalOption(
                        id = option.id,
                        groupLabel = "Canada",
                        regionLabel = "British Columbia",
                        description = "Downloaded",
                    ),
                )
                RegionalMapInstallResult(success = true, message = "Regional map installed.")
            }

            val viewModel = harness.createViewModel()
            val collectionJob = launch { viewModel.uiState.collect { } }

            viewModel.openRegionalMapDownloader()
            awaitState(viewModel) { it.regionalMapDownload?.options?.size == 2 }

            viewModel.selectRegionalMapGroup("Canada")
            viewModel.selectRegionalMapOption("ca-bc")
            viewModel.downloadSelectedRegionalMap()

            val refreshedState = awaitState(viewModel) {
                it.regionalMapDownload?.selectedGroupLabel == "Canada" &&
                    it.regionalMapDownload?.selectedOptionId == "ca-bc" &&
                    it.regionalMapDownload?.downloadingOptionId == null &&
                    it.regionalMapDownload?.options
                        ?.firstOrNull { option -> option.id == "ca-bc" }
                        ?.description
                        ?.contains("Downloaded") == true &&
                    it.message == "Regional map installed."
            }

            assertEquals(listOf(sourcePack.id, sourcePack.id), harness.mapsRegionalCatalogRepository.fetchOptionsCalls)
            assertEquals("Canada", refreshedState.regionalMapDownload?.selectedGroupLabel)
            assertEquals("ca-bc", refreshedState.regionalMapDownload?.selectedOptionId)

            collectionJob.cancel()
        }
    }

    private fun createHarness(
        initialPreferences: AppPreferences = AppPreferences(),
        locationContextProvider: LocationContextProvider = object : LocationContextProvider {
            override suspend fun buildLocationBlock() = null
        },
    ): MapsViewModelHarness {
        val context = RuntimeEnvironment.getApplication()
        val storageManager = StorageManager(context)
        storageManager.mapsDirectory().deleteRecursively()
        storageManager.mapsDirectory().mkdirs()
        val mapsDao = FakeMapsDao()
        val packsDao = FakePacksDao()
        val preferences = FakePreferencesRepository(initialPreferences)
        val lifecycleManager = DefaultMapPackLifecycleManager(
            packsDao = packsDao,
            preferencesRepository = preferences,
            offlineMapPackInspector = OfflineMapPackInspector(),
        )
        val mapsRepository = MapsRepository(mapsDao, storageManager)
        val packsRepository = PacksRepository(context, packsDao, storageManager, lifecycleManager)
        val attachmentsRepository = SharedContextAttachmentRepository(storageManager)
        val gpsTracker = OfflineGpsTracker(context)
        val mapsInterchangeRepository = FakeMapsInterchangeRepository()
        val mapsRegionalCatalogRepository = FakeMapsRegionalCatalogRepository()
        return MapsViewModelHarness(
            attachmentsRepository = attachmentsRepository,
            mapsInterchangeRepository = mapsInterchangeRepository,
            mapsRegionalCatalogRepository = mapsRegionalCatalogRepository,
            mapsRepository = mapsRepository,
            packsDao = packsDao,
            preferences = preferences,
            lifecycleManager = lifecycleManager,
            createViewModel = {
                MapsViewModel(
                    mapsRepository = mapsRepository,
                    mapsInterchangeRepository = mapsInterchangeRepository,
                    mapsRegionalCatalogRepository = mapsRegionalCatalogRepository,
                    packsRepository = packsRepository,
                    gpsTracker = gpsTracker,
                    preferencesRepository = preferences,
                    sharedContextAttachmentRepository = attachmentsRepository,
                    locationContextProvider = locationContextProvider,
                    mapPackLifecycleManager = lifecycleManager,
                    mapPackResolver = OfflineMapPackResolver(),
                ).also(activeViewModels::add)
            },
        )
    }

    private suspend fun awaitState(
        viewModel: MapsViewModel,
        predicate: (MapsUiState) -> Boolean,
    ): MapsUiState {
        repeat(40) {
            shadowOf(Looper.getMainLooper()).idle()
            val state = viewModel.uiState.value
            if (predicate(state)) {
                return state
            }
            delay(50)
        }
        throw AssertionError("Timed out waiting for expected MapsUiState. Last state=${viewModel.uiState.value}")
    }

    private companion object {
        const val BUNDLED_FALLBACK_PACK_ID = "default-map-street-detail-toronto"
    }

    private fun mapEntity(id: String, localPath: String): PackEntity = PackEntity(
        id = id,
        title = id,
        fileName = "$id.geojson",
        category = PackCategory.Maps.name,
        status = PackStatus.Installed.name,
        sizeBytes = 4_096L,
        source = PackSource.PackageStore.name,
        description = "Offline map pack",
        formatSpec = "GeoJSON",
        hardwareFit = "Storage bound",
        tags = "Maps",
        localPath = localPath,
    )

    private fun tempStyleBundle(name: String): File = Files.createTempDirectory(name).toFile().apply {
        File(this, "glyphs").mkdirs()
        File(this, "tiles").mkdirs()
        File(this, "sprites").mkdirs()
        File(this, "sprites/sprite.json").writeText("""{}""")
        File(this, "sprites/sprite.png").writeText("png")
        File(this, "style.json").writeText(
            """
            {
              "version": 8,
              "glyphs": "glyphs/{fontstack}/{range}.pbf",
              "sprite": "sprites/sprite",
              "sources": {
                "offline": {
                  "type": "vector",
                  "tiles": ["tiles/{z}/{x}/{y}.pbf"]
                }
              },
              "layers": [
                {
                  "id": "offline-lines",
                  "type": "line",
                  "source": "offline",
                  "source-layer": "terrain"
                }
              ]
            }
            """.trimIndent(),
        )
    }

    private fun tempGeoJsonOverlay(name: String): File = File.createTempFile(name, ".geojson").apply {
        writeText(
            """
            {
              "type": "FeatureCollection",
              "features": [
                {
                  "type": "Feature",
                  "properties": {
                    "name": "Canada"
                  },
                  "geometry": {
                    "type": "Polygon",
                    "coordinates": [
                      [
                        [-141.0, 41.7],
                        [-52.6, 41.7],
                        [-52.6, 83.1],
                        [-141.0, 83.1],
                        [-141.0, 41.7]
                      ]
                    ]
                  }
                }
              ]
            }
            """.trimIndent(),
        )
    }
}

private data class MapsViewModelHarness(
    val attachmentsRepository: SharedContextAttachmentRepository,
    val mapsInterchangeRepository: FakeMapsInterchangeRepository,
    val mapsRegionalCatalogRepository: FakeMapsRegionalCatalogRepository,
    val mapsRepository: MapsRepository,
    val packsDao: FakePacksDao,
    val preferences: FakePreferencesRepository,
    val lifecycleManager: MapPackLifecycleManager,
    val createViewModel: () -> MapsViewModel,
)

private class FakeMapsDao : MapsDao {
    private val locations = MutableStateFlow<List<SavedLocationEntity>>(emptyList())
    private var nextId = 1L

    override suspend fun insert(location: SavedLocationEntity): Long {
        val resolvedLocation = if (location.id == 0L) {
            location.copy(id = nextId++)
        } else {
            location
        }
        locations.value = listOf(resolvedLocation) + locations.value
        return resolvedLocation.id
    }

    override fun observeAll(): Flow<List<SavedLocationEntity>> = locations

    override suspend fun updateLocation(
        locationId: Long,
        title: String,
        note: String,
        category: String,
    ) {
        locations.value = locations.value.map { location ->
            if (location.id == locationId) {
                location.copy(
                    title = title,
                    note = note,
                    category = category,
                )
            } else {
                location
            }
        }
    }

    override suspend fun deleteById(locationId: Long) {
        locations.value = locations.value.filterNot { it.id == locationId }
    }
}

private class FakePacksDao : PacksDao {
    private val packs = MutableStateFlow<List<PackEntity>>(emptyList())

    override suspend fun upsertAll(packs: List<PackEntity>) {
        this.packs.value = packs
    }

    override suspend fun upsert(pack: PackEntity) {
        packs.value = packs.value.filterNot { it.id == pack.id } + pack
    }

    override fun observeAll(): Flow<List<PackEntity>> = packs

    override fun observeByCategory(category: String): Flow<List<PackEntity>> =
        packs.map { current -> current.filter { it.category == category }.sortedBy(PackEntity::title) }

    override suspend fun count(): Int = packs.value.size

    override suspend fun getById(id: String): PackEntity? = packs.value.firstOrNull { it.id == id }

    override suspend fun getByCategory(category: String): List<PackEntity> =
        packs.value.filter { it.category == category }.sortedBy(PackEntity::title)

    override suspend fun deleteById(id: String) {
        packs.value = packs.value.filterNot { it.id == id }
    }
}

private class FakePreferencesRepository(
    initial: AppPreferences = AppPreferences(),
) : AppPreferencesRepository {
    private val preferences = MutableStateFlow(initial)

    val current: AppPreferences
        get() = preferences.value

    override fun observePreferences(): Flow<AppPreferences> = preferences

    override suspend fun setOnboardingComplete(complete: Boolean) = Unit

    override suspend fun setLastChatMode(mode: String) = Unit

    override suspend fun setLocationContextEnabled(enabled: Boolean) {
        preferences.value = preferences.value.copy(locationContextEnabled = enabled)
    }

    override suspend fun setRetrievalContextEnabled(enabled: Boolean) {
        preferences.value = preferences.value.copy(retrievalContextEnabled = enabled)
    }

    override suspend fun consumeLegacyAgentConfiguration(): LegacyAgentConfiguration? = null

    override suspend fun setSelectedVisionSupportPackId(packId: String) = Unit

    override suspend fun setSelectedMapPackId(packId: String) {
        preferences.value = preferences.value.copy(selectedMapPackId = packId)
    }

    override suspend fun setPlantIdEnabled(enabled: Boolean) = Unit

    override suspend fun setPlantIdToolEnabled(enabled: Boolean) = Unit

    override suspend fun setPlantIdAssetState(
        installState: com.vasyl.survivalai.core.common.model.PlantAssetInstallState,
        assetVersion: String,
        checksum: String,
        sourceChannel: String,
        installedAt: Long?,
        lastVerifiedAt: Long?,
    ) = Unit

    override suspend fun clearPlantIdAssetState() = Unit

    override suspend fun setActiveNavigationTargetId(locationId: Long?) {
        preferences.value = preferences.value.copy(activeNavigationTargetId = locationId)
    }

    override suspend fun setBacktrackEnabled(enabled: Boolean) {
        preferences.value = preferences.value.copy(backtrackEnabled = enabled)
    }

    override suspend fun setSavedMapViewport(viewport: com.vasyl.survivalai.core.common.model.SavedMapViewport?) {
        preferences.value = preferences.value.copy(savedMapViewport = viewport)
    }

    override suspend fun setFollowGpsOnMaps(enabled: Boolean) {
        preferences.value = preferences.value.copy(followGpsOnMaps = enabled)
    }

    override suspend fun setHeadingUpOnMaps(enabled: Boolean) {
        preferences.value = preferences.value.copy(headingUpOnMaps = enabled)
    }

    override suspend fun setMapLabelLocaleCode(code: String) {
        preferences.value = preferences.value.copy(mapLabelLocaleCode = code)
    }

    override suspend fun setShowGridOnMaps(enabled: Boolean) {
        preferences.value = preferences.value.copy(showGridOnMaps = enabled)
    }

    override suspend fun setLlmRuntimeSettings(settings: LlmRuntimeSettings) {
        preferences.value = preferences.value.copy(llmRuntime = settings)
    }

    override suspend fun setChatDraftState(
        activeSessionId: Long?,
        draftInput: String,
        draftAttachments: List<DraftChatAttachment>,
    ) {
        preferences.value = preferences.value.copy(
            activeChatSessionId = activeSessionId,
            chatDraftInput = draftInput,
            chatDraftAttachments = draftAttachments,
        )
    }
}

private class FakeMapsInterchangeRepository : MapsInterchangeRepository {
    var nextImportedTrackResult: MapTrackImportResult =
        MapTrackImportResult(tracks = emptyList(), sourceLabel = "test")
    var lastExportedTrackPointCount: Int = 0

    override suspend fun importPlaces(uri: android.net.Uri): MapImportResult =
        MapImportResult(places = emptyList(), sourceLabel = uri.lastPathSegment ?: "test")

    override suspend fun exportPlaces(
        uri: android.net.Uri,
        places: List<com.vasyl.survivalai.core.common.model.SavedLocationSummary>,
    ): MapExportResult = MapExportResult(
        exportedCount = places.size,
        destinationLabel = uri.lastPathSegment ?: "test",
    )

    override suspend fun importTrack(uri: android.net.Uri): MapTrackImportResult = nextImportedTrackResult

    override suspend fun exportTrack(
        uri: android.net.Uri,
        points: List<com.vasyl.survivalai.core.common.model.LocationSnapshot>,
    ): MapExportResult {
        lastExportedTrackPointCount = points.size
        return MapExportResult(
            exportedCount = points.size,
            destinationLabel = uri.lastPathSegment ?: "test",
        )
    }
}

private class FakeMapsRegionalCatalogRepository : MapsRegionalCatalogRepository {
    var catalog: RegionalMapCatalog = RegionalMapCatalog(emptyList())
    val optionsBySource = linkedMapOf<String, List<MapSourceOptionSummary>>()
    val fetchOptionsCalls = mutableListOf<String>()
    var installHandler: suspend (MapSourceOptionSummary, (Float?) -> Unit) -> RegionalMapInstallResult =
        { _, _ ->
            RegionalMapInstallResult(success = true, message = "installed")
        }

    override suspend fun fetchCatalog(): RegionalMapCatalog = catalog

    override suspend fun fetchOptions(sourcePackId: String): List<MapSourceOptionSummary> {
        fetchOptionsCalls += sourcePackId
        return optionsBySource[sourcePackId].orEmpty()
    }

    override suspend fun installOption(
        option: MapSourceOptionSummary,
        onProgress: (Float?) -> Unit,
    ): RegionalMapInstallResult = installHandler(option, onProgress)
}

private fun regionalPack(
    id: String,
    title: String,
): PackStoreSummary = PackStoreSummary(
    id = id,
    title = title,
    fileName = "$id.catalog",
    category = PackCategory.Maps,
    sizeBytes = 0L,
    description = "Regional test source",
    formatSpec = "Catalog",
    hardwareFit = "All",
    tags = listOf("test"),
    deliveryMode = PackStoreDeliveryMode.ExternalCatalog,
    providerLabel = "Test",
    sourceUrl = "test://$id",
)

private fun regionalOption(
    id: String,
    groupLabel: String,
    regionLabel: String,
    description: String,
): MapSourceOptionSummary = MapSourceOptionSummary(
    id = id,
    generatedPackId = id,
    sourcePackId = "regional-catalog",
    title = id,
    regionLabel = regionLabel,
    groupLabel = groupLabel,
    fileName = "$id.mwm",
    sizeBytes = 1024L,
    description = description,
    formatSpec = "Regional map pack",
    providerLabel = "Package store",
    downloadUrl = id,
    sourceUrl = id,
    tags = listOf("maplibre-native"),
    warning = "",
)
