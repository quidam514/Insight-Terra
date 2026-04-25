package com.vasyl.survivalai.feature.maps

import com.vasyl.survivalai.core.common.model.DraftChatAttachment
import com.vasyl.survivalai.core.common.model.GpsTelemetry
import com.vasyl.survivalai.core.common.model.LlmRuntimeSettings
import com.vasyl.survivalai.core.common.model.LocationSnapshot
import com.vasyl.survivalai.core.common.model.RecentMapPlaceSummary
import com.vasyl.survivalai.core.common.model.SavedLocationSummary
import com.vasyl.survivalai.core.data.db.dao.MapsDao
import com.vasyl.survivalai.core.data.db.entity.SavedLocationEntity
import com.vasyl.survivalai.core.data.preferences.AppPreferences
import com.vasyl.survivalai.core.data.preferences.AppPreferencesRepository
import com.vasyl.survivalai.core.data.preferences.LegacyAgentConfiguration
import com.vasyl.survivalai.core.data.repository.MapsRepository
import com.vasyl.survivalai.core.storage.StorageManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [34])
class LocationContextProviderTest {

    @Test
    fun `location context includes saved track inventory`() {
        runBlocking {
            val context = RuntimeEnvironment.getApplication()
            val storageManager = StorageManager(context)
            storageManager.mapsDirectory().deleteRecursively()
            storageManager.mapsDirectory().mkdirs()

            val mapsRepository = MapsRepository(EmptyMapsDao(), storageManager)
            mapsRepository.saveTrack(
                title = "Patrol Loop",
                points = listOf(
                    LocationSnapshot(49.2827, -123.1207, 5.0f, 1_000L),
                    LocationSnapshot(49.2830, -123.1210, 5.2f, 2_000L),
                ),
                sourceLabel = "Backtrack trail",
            )

            val provider = DefaultLocationContextProvider(
                mapsRepository = mapsRepository,
                gpsTracker = OfflineGpsTracker(context),
                preferencesRepository = FakeAppPreferencesRepository(),
            )

            val block = provider.buildLocationBlock()

            assertTrue(block?.content?.contains("Saved tracks:") == true)
            assertTrue(block?.content?.contains("count=1") == true)
            assertTrue(block?.content?.contains("latest=Patrol Loop") == true)
        }
    }

    @Test
    fun `location context includes arbitrary navigation target override`() {
        runBlocking {
            val context = RuntimeEnvironment.getApplication()
            val storageManager = StorageManager(context)
            storageManager.mapsDirectory().deleteRecursively()
            storageManager.mapsDirectory().mkdirs()

            val mapsRepository = MapsRepository(EmptyMapsDao(), storageManager)
            mapsRepository.setNavigationOverride(
                RecentMapPlaceSummary(
                    title = "Dropped pin",
                    latitude = 49.2827,
                    longitude = -123.1207,
                    source = "DroppedPin",
                ),
            )

            val provider = DefaultLocationContextProvider(
                mapsRepository = mapsRepository,
                gpsTracker = OfflineGpsTracker(context),
                preferencesRepository = FakeAppPreferencesRepository(),
            )

            val block = provider.buildLocationBlock()

            assertTrue(block?.content?.contains("Active navigation target:") == true)
            assertTrue(block?.content?.contains("Dropped pin @ 49.2827, -123.1207") == true)
        }
    }

    @Test
    fun `location context is suppressed when disabled in preferences`() {
        runBlocking {
            val context = RuntimeEnvironment.getApplication()
            val storageManager = StorageManager(context)
            storageManager.mapsDirectory().deleteRecursively()
            storageManager.mapsDirectory().mkdirs()

            val mapsRepository = MapsRepository(EmptyMapsDao(), storageManager)
            val provider = DefaultLocationContextProvider(
                mapsRepository = mapsRepository,
                gpsTracker = OfflineGpsTracker(context),
                preferencesRepository = FakeAppPreferencesRepository(
                    initial = AppPreferences(locationContextEnabled = false),
                ),
            )

            assertNull(provider.buildLocationBlock())
        }
    }

    @Test
    fun `location context includes fix age and stale flag for current fix`() {
        val content = buildLocationContextContent(
            telemetry = GpsTelemetry(
                statusLabel = "GNSS lock acquired",
                satellitesUsed = 8,
                satellitesInView = 11,
            ),
            current = LocationSnapshot(
                latitude = 49.2827,
                longitude = -123.1207,
                accuracyMeters = 4.5f,
                capturedAtEpochMillis = 1_000L,
            ),
            nearest = null,
            activeTargetContext = null,
            backtrackTrail = emptyList(),
            savedTracks = emptyList(),
            backtrackEnabled = false,
            nowEpochMillis = 1_000L + STALE_LOCATION_CONTEXT_THRESHOLD_MILLIS + 1L,
        )

        assertTrue(content.contains("fixAgeMillis=${STALE_LOCATION_CONTEXT_THRESHOLD_MILLIS + 1L}"))
        assertTrue(content.contains("stale=true"))
    }

    @Test
    fun `location context does not call saved location nearest without current fix`() {
        val content = buildLocationContextContent(
            telemetry = GpsTelemetry(statusLabel = "Location permission not granted"),
            current = null,
            nearest = SavedLocationSummary(
                id = 1L,
                title = "Cache",
                note = "Water filter",
                category = "Supplies",
                latitude = 49.0,
                longitude = -123.0,
                capturedAtEpochMillis = 2_000L,
            ),
            activeTargetContext = null,
            backtrackTrail = emptyList(),
            savedTracks = emptyList(),
            backtrackEnabled = false,
            nowEpochMillis = 10_000L,
        )

        assertTrue(content.contains("Current fix unavailable."))
        assertTrue(!content.contains("Nearest saved note:"))
    }
}

private class EmptyMapsDao : MapsDao {
    private val locations = MutableStateFlow<List<SavedLocationEntity>>(emptyList())

    override suspend fun insert(location: SavedLocationEntity): Long = location.id

    override fun observeAll(): Flow<List<SavedLocationEntity>> = locations

    override suspend fun updateLocation(
        locationId: Long,
        title: String,
        note: String,
        category: String,
    ) = Unit

    override suspend fun deleteById(locationId: Long) = Unit
}

private class FakeAppPreferencesRepository(
    initial: AppPreferences = AppPreferences(),
) : AppPreferencesRepository {
    private val preferences = MutableStateFlow(initial)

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

    override suspend fun setSelectedMapPackId(packId: String) = Unit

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

    override suspend fun setActiveNavigationTargetId(locationId: Long?) = Unit

    override suspend fun setBacktrackEnabled(enabled: Boolean) = Unit

    override suspend fun setSavedMapViewport(viewport: com.vasyl.survivalai.core.common.model.SavedMapViewport?) = Unit

    override suspend fun setFollowGpsOnMaps(enabled: Boolean) = Unit

    override suspend fun setHeadingUpOnMaps(enabled: Boolean) = Unit

    override suspend fun setMapLabelLocaleCode(code: String) = Unit

    override suspend fun setShowGridOnMaps(enabled: Boolean) = Unit

    override suspend fun setLlmRuntimeSettings(settings: LlmRuntimeSettings) = Unit

    override suspend fun setChatDraftState(
        activeSessionId: Long?,
        draftInput: String,
        draftAttachments: List<DraftChatAttachment>,
    ) = Unit
}
