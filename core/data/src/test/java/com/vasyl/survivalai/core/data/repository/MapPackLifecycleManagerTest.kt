package com.vasyl.survivalai.core.data.repository

import com.vasyl.survivalai.core.common.model.DraftChatAttachment
import com.vasyl.survivalai.core.common.model.LlmRuntimeSettings
import com.vasyl.survivalai.core.common.model.OfflineMapActivationOutcome
import com.vasyl.survivalai.core.common.model.PackCategory
import com.vasyl.survivalai.core.data.db.dao.PacksDao
import com.vasyl.survivalai.core.data.db.entity.PackEntity
import com.vasyl.survivalai.core.data.preferences.AppPreferences
import com.vasyl.survivalai.core.data.preferences.AppPreferencesRepository
import com.vasyl.survivalai.core.data.preferences.LegacyAgentConfiguration
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MapPackLifecycleManagerTest {

    @Test
    fun `first primary map install auto activates the map pack`() {
        runBlocking {
            val packsDao = FakePacksDao()
            val preferences = FakePreferencesRepository()
            val manager = DefaultMapPackLifecycleManager(
                packsDao = packsDao,
                preferencesRepository = preferences,
                offlineMapPackInspector = OfflineMapPackInspector(),
            )
            val mapFile = tempStyleBundle("first-pack")
            packsDao.upsert(mapEntity(id = "first-pack", localPath = mapFile.absolutePath))

            val result = manager.onPackInstalled("first-pack")

            assertEquals(OfflineMapActivationOutcome.AutoActivated, result.outcome)
            assertEquals("first-pack", preferences.current.selectedMapPackId)
            mapFile.deleteRecursively()
        }
    }

    @Test
    fun `overlay only install does not become the active map`() {
        runBlocking {
            val packsDao = FakePacksDao()
            val preferences = FakePreferencesRepository()
            val manager = DefaultMapPackLifecycleManager(
                packsDao = packsDao,
                preferencesRepository = preferences,
                offlineMapPackInspector = OfflineMapPackInspector(),
            )
            val overlayFile = tempGeoJson("overlay-pack")
            packsDao.upsert(mapEntity(id = "overlay-pack", localPath = overlayFile.absolutePath))

            val result = manager.onPackInstalled("overlay-pack")

            assertEquals(OfflineMapActivationOutcome.AvailableNotActivated, result.outcome)
            assertEquals("", preferences.current.selectedMapPackId)
            assertTrue(result.message?.contains("overlay-only GeoJSON") == true)
            overlayFile.delete()
        }
    }

    @Test
    fun `additional primary map install does not replace the active map`() {
        runBlocking {
            val packsDao = FakePacksDao()
            val preferences = FakePreferencesRepository(
                AppPreferences(selectedMapPackId = "active-pack"),
            )
            val manager = DefaultMapPackLifecycleManager(
                packsDao = packsDao,
                preferencesRepository = preferences,
                offlineMapPackInspector = OfflineMapPackInspector(),
            )
            val activeFile = tempStyleBundle("active-pack")
            val secondaryFile = tempStyleBundle("secondary-pack")
            packsDao.upsert(mapEntity(id = "active-pack", localPath = activeFile.absolutePath))
            packsDao.upsert(mapEntity(id = "secondary-pack", localPath = secondaryFile.absolutePath))

            val result = manager.onPackInstalled("secondary-pack")

            assertEquals(OfflineMapActivationOutcome.AvailableNotActivated, result.outcome)
            assertEquals("active-pack", preferences.current.selectedMapPackId)
            activeFile.deleteRecursively()
            secondaryFile.deleteRecursively()
        }
    }

    @Test
    fun `invalid install never becomes active`() {
        runBlocking {
            val packsDao = FakePacksDao()
            val preferences = FakePreferencesRepository()
            val manager = DefaultMapPackLifecycleManager(
                packsDao = packsDao,
                preferencesRepository = preferences,
                offlineMapPackInspector = OfflineMapPackInspector(),
            )
            val invalidDirectory = tempInvalidRemoteStyle("broken-pack")
            packsDao.upsert(mapEntity(id = "broken-pack", localPath = invalidDirectory.absolutePath))

            val result = manager.onPackInstalled("broken-pack")

            assertEquals(OfflineMapActivationOutcome.InvalidPack, result.outcome)
            assertEquals("", preferences.current.selectedMapPackId)
            invalidDirectory.deleteRecursively()
        }
    }

    @Test
    fun `reconcile auto selects the only primary map pack when selection is missing`() {
        runBlocking {
            val packsDao = FakePacksDao()
            val preferences = FakePreferencesRepository(
                AppPreferences(selectedMapPackId = "missing-pack"),
            )
            val manager = DefaultMapPackLifecycleManager(
                packsDao = packsDao,
                preferencesRepository = preferences,
                offlineMapPackInspector = OfflineMapPackInspector(),
            )
            val validFile = tempStyleBundle("available-pack")
            packsDao.upsert(mapEntity(id = "available-pack", localPath = validFile.absolutePath))

            val result = manager.reconcileSelection()

            assertEquals(OfflineMapActivationOutcome.AutoActivated, result.outcome)
            assertEquals("available-pack", preferences.current.selectedMapPackId)
            validFile.deleteRecursively()
        }
    }

    @Test
    fun `reconcile clears invalid selection when only overlays remain`() {
        runBlocking {
            val packsDao = FakePacksDao()
            val preferences = FakePreferencesRepository(
                AppPreferences(selectedMapPackId = "broken-pack"),
            )
            val manager = DefaultMapPackLifecycleManager(
                packsDao = packsDao,
                preferencesRepository = preferences,
                offlineMapPackInspector = OfflineMapPackInspector(),
            )
            val brokenDirectory = tempInvalidRemoteStyle("broken-pack")
            val overlayFile = tempGeoJson("overlay-only")
            packsDao.upsert(mapEntity(id = "broken-pack", localPath = brokenDirectory.absolutePath))
            packsDao.upsert(mapEntity(id = "overlay-only", localPath = overlayFile.absolutePath))

            val result = manager.reconcileSelection()

            assertEquals(OfflineMapActivationOutcome.Cleared, result.outcome)
            assertEquals("", preferences.current.selectedMapPackId)
            brokenDirectory.deleteRecursively()
            overlayFile.delete()
        }
    }

    @Test
    fun `reconcile clears invalid selection when several primary alternatives exist`() {
        runBlocking {
            val packsDao = FakePacksDao()
            val preferences = FakePreferencesRepository(
                AppPreferences(selectedMapPackId = "broken-pack"),
            )
            val manager = DefaultMapPackLifecycleManager(
                packsDao = packsDao,
                preferencesRepository = preferences,
                offlineMapPackInspector = OfflineMapPackInspector(),
            )
            val brokenDirectory = tempInvalidRemoteStyle("broken-pack")
            val firstValid = tempStyleBundle("first-valid")
            val secondValid = tempStyleBundle("second-valid")
            packsDao.upsert(mapEntity(id = "broken-pack", localPath = brokenDirectory.absolutePath))
            packsDao.upsert(mapEntity(id = "first-valid", localPath = firstValid.absolutePath))
            packsDao.upsert(mapEntity(id = "second-valid", localPath = secondValid.absolutePath))

            val result = manager.reconcileSelection()

            assertEquals(OfflineMapActivationOutcome.Cleared, result.outcome)
            assertEquals("", preferences.current.selectedMapPackId)
            assertTrue(result.message?.contains("tactical grid") == true)
            brokenDirectory.deleteRecursively()
            firstValid.deleteRecursively()
            secondValid.deleteRecursively()
        }
    }

    @Test
    fun `runtime render failure invalidates the active pack and clears selection`() {
        runBlocking {
            val packsDao = FakePacksDao()
            val preferences = FakePreferencesRepository(
                AppPreferences(selectedMapPackId = "runtime-pack"),
            )
            val manager = DefaultMapPackLifecycleManager(
                packsDao = packsDao,
                preferencesRepository = preferences,
                offlineMapPackInspector = OfflineMapPackInspector(),
            )
            val validFile = tempStyleBundle("runtime-pack")
            packsDao.upsert(mapEntity(id = "runtime-pack", localPath = validFile.absolutePath))

            val result = manager.reportRuntimeFailure(
                packId = "runtime-pack",
                errors = listOf("GeoJSON overlay could not be parsed by the map renderer."),
            )

            assertEquals(OfflineMapActivationOutcome.Cleared, result.outcome)
            assertEquals("", preferences.current.selectedMapPackId)
            validFile.deleteRecursively()
        }
    }

    @Test
    fun `removing the active map clears stale selection immediately`() {
        runBlocking {
            val packsDao = FakePacksDao()
            val preferences = FakePreferencesRepository(
                AppPreferences(selectedMapPackId = "active-pack"),
            )
            val manager = DefaultMapPackLifecycleManager(
                packsDao = packsDao,
                preferencesRepository = preferences,
                offlineMapPackInspector = OfflineMapPackInspector(),
            )
            val activeFile = tempStyleBundle("active-pack")
            packsDao.upsert(mapEntity(id = "active-pack", localPath = activeFile.absolutePath))
            packsDao.deleteById("active-pack")

            val result = manager.onPackRemoved("active-pack")

            assertEquals(OfflineMapActivationOutcome.Cleared, result.outcome)
            assertEquals("", preferences.current.selectedMapPackId)
            activeFile.deleteRecursively()
        }
    }

    private fun tempGeoJson(name: String): File = File.createTempFile(name, ".geojson").apply {
        writeText("""{"type":"FeatureCollection","features":[]}""")
    }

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

    private fun tempInvalidRemoteStyle(name: String): File = Files.createTempDirectory(name).toFile().apply {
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

    private fun mapEntity(id: String, localPath: String): PackEntity = PackEntity(
        id = id,
        title = id,
        fileName = "$id.geojson",
        category = PackCategory.Maps.name,
        status = com.vasyl.survivalai.core.common.model.PackStatus.Installed.name,
        sizeBytes = 4_096L,
        source = com.vasyl.survivalai.core.common.model.PackSource.PackageStore.name,
        description = "Offline map pack",
        formatSpec = "GeoJSON",
        hardwareFit = "Storage bound",
        tags = "Maps",
        localPath = localPath,
    )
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

    override suspend fun setLocationContextEnabled(enabled: Boolean) = Unit

    override suspend fun setRetrievalContextEnabled(enabled: Boolean) = Unit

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

    override suspend fun setActiveNavigationTargetId(locationId: Long?) = Unit

    override suspend fun setBacktrackEnabled(enabled: Boolean) = Unit

    override suspend fun setSavedMapViewport(viewport: com.vasyl.survivalai.core.common.model.SavedMapViewport?) = Unit

    override suspend fun setFollowGpsOnMaps(enabled: Boolean) = Unit

    override suspend fun setHeadingUpOnMaps(enabled: Boolean) = Unit

    override suspend fun setShowGridOnMaps(enabled: Boolean) = Unit

    override suspend fun setMapLabelLocaleCode(code: String) {
        preferences.value = preferences.value.copy(mapLabelLocaleCode = code)
    }

    override suspend fun setLlmRuntimeSettings(settings: LlmRuntimeSettings) = Unit

    override suspend fun setChatDraftState(
        activeSessionId: Long?,
        draftInput: String,
        draftAttachments: List<DraftChatAttachment>,
    ) = Unit
}
