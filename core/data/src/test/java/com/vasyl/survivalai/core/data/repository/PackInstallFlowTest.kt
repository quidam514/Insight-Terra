package com.vasyl.survivalai.core.data.repository

import com.vasyl.survivalai.core.common.model.OfflineMapActivationOutcome
import com.vasyl.survivalai.core.common.model.OfflineMapActivationResult
import com.vasyl.survivalai.core.common.model.OfflineMapCatalogState
import com.vasyl.survivalai.core.common.model.PackCategory
import com.vasyl.survivalai.core.common.model.PackSource
import com.vasyl.survivalai.core.common.model.PackStatus
import com.vasyl.survivalai.core.common.model.PackStoreDeliveryMode
import com.vasyl.survivalai.core.common.model.PackStoreSummary
import com.vasyl.survivalai.core.common.model.PlantAssetInstallState
import com.vasyl.survivalai.core.common.model.SavedMapViewport
import com.vasyl.survivalai.core.data.db.dao.PacksDao
import com.vasyl.survivalai.core.data.db.dao.VaultDao
import com.vasyl.survivalai.core.data.db.entity.PackEntity
import com.vasyl.survivalai.core.data.db.entity.VaultDocumentEntity
import com.vasyl.survivalai.core.storage.StorageManager
import java.io.DataOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class PackInstallFlowTest {

    @Test
    fun `package store gguf install copies payload and remove deletes it`() {
        runBlocking {
            val harness = createHarness()
            val downloadedFile = File.createTempFile("package-store-", ".gguf").apply(::writeMinimalGguf)
            val pack = packStoreSummary(
                id = "store-gguf-pack",
                title = "Scout Model",
                fileName = "scout-model.gguf",
                category = PackCategory.Llm,
                formatSpec = "GGUF",
                tags = listOf("Agent", "Scout"),
            )

            val installResult = harness.packsRepository.installPackageStorePack(pack, downloadedFile)

            assertTrue(installResult.isSuccess)
            val installedPack = harness.packsDao.getById(pack.id)
            assertNotNull(installedPack)
            assertEquals(PackStatus.Installed.name, installedPack?.status)
            assertEquals(PackSource.PackageStore.name, installedPack?.source)
            assertTrue(installedPack?.localPath?.isNotBlank() == true)
            assertTrue(installedPack?.localPath != downloadedFile.absolutePath)
            assertTrue(File(installedPack!!.localPath).exists())

            val removalMessage = harness.packsRepository.removePack(pack.id)

            assertEquals("", removalMessage)
            assertEquals(null, harness.packsDao.getById(pack.id))
            assertFalse(File(installedPack.localPath).exists())
            downloadedFile.delete()
        }
    }

    @Test
    fun `split zim package install is retrievable and remove deletes every part`() {
        runBlocking {
            val harness = createHarness()
            val downloadedDirectory = Files.createTempDirectory("package-store-zim").toFile()
            File(downloadedDirectory, "water-guide.zimaa").writeBytes(buildValidZimBytes(checksumPos = 176L))
            File(downloadedDirectory, "water-guide.zimab").writeBytes(ByteArray(96) { 1 })
            val pack = packStoreSummary(
                id = "store-kv-pack",
                title = "Water Safety Manual",
                fileName = "water-guide.zimaa",
                category = PackCategory.KnowledgeVault,
                formatSpec = "ZIM",
                tags = listOf("Water", "Purification"),
            )

            val installResult = harness.packsRepository.installPackageStorePack(pack, downloadedDirectory)

            assertTrue(installResult.isSuccess)
            val installedPack = harness.packsDao.getById(pack.id)
            assertNotNull(installedPack)
            val installedPrimaryArchive = File(installedPack!!.localPath)
            val installedSecondaryArchive = File(installedPrimaryArchive.parentFile, "water-guide.zimab")
            assertTrue(installedPrimaryArchive.exists())
            assertTrue(installedSecondaryArchive.exists())

            val ragContext = harness.vaultRepository.buildRagContext("water purification")

            assertTrue(ragContext.contains("Knowledge package: Water Safety Manual"))
            assertTrue(ragContext.contains("Package file: water-guide.zimaa"))
            assertTrue(ragContext.contains("Tags: Water, Purification"))
            assertFalse(ragContext.contains(installedPrimaryArchive.absolutePath))
            assertFalse(ragContext.contains(requireNotNull(installedPrimaryArchive.parent)))

            val removalMessage = harness.packsRepository.removePack(pack.id)

            assertEquals("", removalMessage)
            assertEquals(null, harness.packsDao.getById(pack.id))
            assertFalse(installedPrimaryArchive.exists())
            assertFalse(installedSecondaryArchive.exists())
            val installedPrimaryArchiveParent = requireNotNull(installedPrimaryArchive.parentFile)
            assertFalse(installedPrimaryArchiveParent.exists())
            downloadedDirectory.deleteRecursively()
        }
    }

    @Test
    fun `invalid package store gguf install leaves no registered pack or copied payload`() {
        runBlocking {
            val harness = createHarness()
            val downloadedFile = File.createTempFile("package-store-invalid-", ".gguf").apply {
                writeText("not-a-gguf")
            }
            val pack = packStoreSummary(
                id = "broken-gguf-pack",
                title = "Broken Model",
                fileName = "broken-model.gguf",
                category = PackCategory.Llm,
                formatSpec = "GGUF",
                tags = listOf("Agent"),
            )

            val installResult = harness.packsRepository.installPackageStorePack(pack, downloadedFile)

            assertFalse(installResult.isSuccess)
            assertTrue(installResult.errorMessage.orEmpty().isNotBlank())
            assertEquals(null, harness.packsDao.getById(pack.id))
            assertFalse(
                harness.storageManager.agentModelsDirectory()
                    .walkTopDown()
                    .any { file -> file.isFile && file.name == pack.fileName },
            )
            downloadedFile.delete()
        }
    }

    private fun createHarness(): PackInstallHarness {
        val context = RuntimeEnvironment.getApplication()
        val storageManager = StorageManager(context)
        storageManager.appStorageRoot().deleteRecursively()
        storageManager.appStorageRoot().mkdirs()

        val packsDao = PackInstallFakePacksDao()
        val vaultDao = PackInstallFakeVaultDao()
        val packsRepository = PacksRepository(
            context = context,
            packsDao = packsDao,
            storageManager = storageManager,
            mapPackLifecycleManager = PackInstallNoOpMapPackLifecycleManager(),
        )
        val vaultRepository = VaultRepository(
            context = context,
            vaultDao = vaultDao,
            packsDao = packsDao,
            storageManager = storageManager,
        )

        return PackInstallHarness(
            packsDao = packsDao,
            packsRepository = packsRepository,
            vaultRepository = vaultRepository,
            storageManager = storageManager,
        )
    }

    @Suppress("LongParameterList")
    private fun packStoreSummary(
        id: String,
        title: String,
        fileName: String,
        category: PackCategory,
        formatSpec: String,
        tags: List<String>,
    ): PackStoreSummary = PackStoreSummary(
        id = id,
        title = title,
        fileName = fileName,
        category = category,
        sizeBytes = 4_096L,
        description = "Package Store artifact",
        formatSpec = formatSpec,
        hardwareFit = "Android",
        tags = tags,
        deliveryMode = PackStoreDeliveryMode.DirectDownload,
        providerLabel = "Test Provider",
        sourceUrl = "https://example.invalid/$fileName",
        downloadUrl = "https://example.invalid/download/$fileName",
    )

    private fun writeMinimalGguf(file: File) {
        DataOutputStream(file.outputStream()).use { output ->
            output.write(byteArrayOf(0x47, 0x47, 0x55, 0x46))
            output.writeInt(Integer.reverseBytes(3))
            output.writeLong(java.lang.Long.reverseBytes(0L))
            output.writeLong(java.lang.Long.reverseBytes(0L))
        }
    }

    private fun buildValidZimBytes(checksumPos: Long = 80L): ByteArray {
        val bytes = ByteArray(96)
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        buffer.putInt(0, 72_173_914)
        buffer.putShort(4, 6)
        buffer.putShort(6, 1)
        buffer.putInt(24, 1)
        buffer.putLong(72, checksumPos)
        return bytes
    }
}

private data class PackInstallHarness(
    val packsDao: PackInstallFakePacksDao,
    val packsRepository: PacksRepository,
    val vaultRepository: VaultRepository,
    val storageManager: StorageManager,
)

private class PackInstallFakePacksDao : PacksDao {
    private val packs = MutableStateFlow<List<PackEntity>>(emptyList())

    override suspend fun upsertAll(packs: List<PackEntity>) {
        this.packs.value = packs
    }

    override suspend fun upsert(pack: PackEntity) {
        packs.value = packs.value.filterNot { it.id == pack.id } + pack
    }

    override fun observeAll(): Flow<List<PackEntity>> = packs.map { current -> current.sortedBy(PackEntity::title) }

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

private class PackInstallFakeVaultDao : VaultDao {
    private val documents = MutableStateFlow<List<VaultDocumentEntity>>(emptyList())

    override suspend fun upsert(document: VaultDocumentEntity) {
        documents.value = documents.value.filterNot { it.id == document.id } + document
    }

    override suspend fun deleteById(id: String) {
        documents.value = documents.value.filterNot { it.id == id }
    }

    override fun observeAll(): Flow<List<VaultDocumentEntity>> = documents

    override suspend fun getAllRagDocuments(): List<VaultDocumentEntity> =
        documents.value.filter(VaultDocumentEntity::ragEnabled).sortedByDescending(VaultDocumentEntity::importedAt)

    override suspend fun getLatestRagDocuments(limit: Int): List<VaultDocumentEntity> =
        getAllRagDocuments().take(limit)
}

private class PackInstallNoOpMapPackLifecycleManager : MapPackLifecycleManager {
    override fun observeCatalogState(): Flow<OfflineMapCatalogState> = flowOf(OfflineMapCatalogState())

    override suspend fun activatePack(packId: String): OfflineMapActivationResult = OfflineMapActivationResult(
        outcome = OfflineMapActivationOutcome.NoChange,
        activePackId = "",
    )

    override suspend fun clearActivePack(): OfflineMapActivationResult = OfflineMapActivationResult(
        outcome = OfflineMapActivationOutcome.NoChange,
        activePackId = "",
    )

    override suspend fun onPackInstalled(packId: String): OfflineMapActivationResult = OfflineMapActivationResult(
        outcome = OfflineMapActivationOutcome.NoChange,
        activePackId = "",
    )

    override suspend fun onPackRemoved(packId: String): OfflineMapActivationResult = OfflineMapActivationResult(
        outcome = OfflineMapActivationOutcome.NoChange,
        activePackId = "",
    )

    override suspend fun reportRuntimeFailure(packId: String, errors: List<String>): OfflineMapActivationResult =
        OfflineMapActivationResult(
            outcome = OfflineMapActivationOutcome.NoChange,
            activePackId = "",
        )

    override suspend fun clearRuntimeFailure(packId: String) = Unit

    override suspend fun resetRuntimeFailures() = Unit

    override suspend fun reconcileSelection(): OfflineMapActivationResult = OfflineMapActivationResult(
        outcome = OfflineMapActivationOutcome.NoChange,
        activePackId = "",
    )
}
