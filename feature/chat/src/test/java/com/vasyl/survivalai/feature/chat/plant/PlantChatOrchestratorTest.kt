package com.vasyl.survivalai.feature.chat.plant

import com.vasyl.survivalai.core.common.model.DraftChatAttachment
import com.vasyl.survivalai.core.common.model.LocalImageAttachment
import com.vasyl.survivalai.core.common.model.LlmRuntimeSettings
import com.vasyl.survivalai.core.common.model.PlantAssetInstallState
import com.vasyl.survivalai.core.common.model.PlantInstalledAssetBundle
import com.vasyl.survivalai.core.common.model.PlantRecognitionResult
import com.vasyl.survivalai.core.common.model.PlantCandidate
import com.vasyl.survivalai.core.common.model.PlantConfidenceBand
import com.vasyl.survivalai.core.common.model.PlantIdentificationCardData
import com.vasyl.survivalai.core.common.model.PlantRecognitionSource
import com.vasyl.survivalai.core.common.model.PlantWarningBadge
import com.vasyl.survivalai.core.common.model.ChatMessageType
import com.vasyl.survivalai.core.common.model.SavedMapViewport
import com.vasyl.survivalai.core.common.model.VisionAnalysis
import com.vasyl.survivalai.core.data.db.dao.ChatDao
import com.vasyl.survivalai.core.data.db.dao.ChatSessionListRow
import com.vasyl.survivalai.core.data.db.entity.ChatMessageEntity
import com.vasyl.survivalai.core.data.db.entity.ChatSessionEntity
import com.vasyl.survivalai.core.data.plant.PlantIdAssetManager
import com.vasyl.survivalai.core.data.preferences.AppPreferences
import com.vasyl.survivalai.core.data.preferences.AppPreferencesRepository
import com.vasyl.survivalai.core.data.preferences.LegacyAgentConfiguration
import com.vasyl.survivalai.core.data.repository.ChatRepository
import com.vasyl.survivalai.core.data.repository.toMetadataJson
import com.vasyl.survivalai.core.storage.StorageManager
import com.vasyl.survivalai.core.vision.VisionAnalyzer
import com.vasyl.survivalai.core.vision.plant.PlantRecognitionService
import java.io.File
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [34])
class PlantChatOrchestratorTest {

    @Test
    fun `plant-like image cues assets-required flow when offline classifier assets are missing`() {
        runBlocking {
            val context = RuntimeEnvironment.getApplication()
            val storageManager = StorageManager(context)
            storageManager.appStorageRoot().deleteRecursively()
            storageManager.appStorageRoot().mkdirs()

            val orchestrator = PlantChatOrchestrator(
                chatRepository = ChatRepository(EmptyChatDao()),
                plantIdAssetManager = PlantIdAssetManager(
                    context = context,
                    preferencesRepository = FakeAppPreferencesRepository(),
                    storageManager = storageManager,
                ),
                plantRecognitionService = FakePlantRecognitionService(),
                visionAnalyzer = FakeVisionAnalyzer(),
            )

            val result = orchestrator.prepare(
                sessionId = 1L,
                userMessageId = 10L,
                prompt = "what am I looking at?",
                imageAttachments = listOf(
                    LocalImageAttachment(
                        id = "attachment-1",
                        name = "wildflower.jpg",
                        localPath = "/tmp/wildflower.jpg",
                        contextSummary = """
                            Image attachment: wildflower.jpg
                            On-device vision summary: Likely a flowering plant with broad green leaves.
                            Detected objects: plant, leaf, flower
                        """.trimIndent(),
                    ),
                ),
                plantToolEnabled = false,
            )

            assertTrue(result is PlantToolPreparation.AssetsRequired)
            val assetsRequired = result as PlantToolPreparation.AssetsRequired
            assertEquals("wildflower.jpg", assetsRequired.cardData.sourceAttachmentName)
            assertTrue(assetsRequired.cardData.reason.contains("offline assets are required"))
            assertTrue(assetsRequired.assistantMessage.contains("offline assets are not installed yet"))
        }
    }

    @Test
    fun `plant prompt with installed assets returns recognized card and fused memory block`() {
        runBlocking {
            val context = RuntimeEnvironment.getApplication()
            val storageManager = StorageManager(context)
            storageManager.appStorageRoot().deleteRecursively()
            storageManager.appStorageRoot().mkdirs()
            val preferencesRepository = FakeAppPreferencesRepository()
            val plantIdAssetManager = PlantIdAssetManager(
                context = context,
                preferencesRepository = preferencesRepository,
                storageManager = storageManager,
            )
            val installError = plantIdAssetManager.installBundledAssets()
            assertEquals("", installError)

            val imageFile = tempImageFile(storageManager, "rose.jpg")
            val recognitionService = FakePlantRecognitionService()
            val visionAnalyzer = FakeVisionAnalyzer(
                caption = "Pink clustered blossoms with green serrated foliage.",
                objects = listOf("flower", "leaf"),
            )
            val orchestrator = PlantChatOrchestrator(
                chatRepository = ChatRepository(EmptyChatDao()),
                plantIdAssetManager = plantIdAssetManager,
                plantRecognitionService = recognitionService,
                visionAnalyzer = visionAnalyzer,
            )

            val result = orchestrator.prepare(
                sessionId = 1L,
                userMessageId = 10L,
                prompt = "what plant is this?",
                imageAttachments = listOf(
                    LocalImageAttachment(
                        id = "attachment-1",
                        name = "rose.jpg",
                        localPath = imageFile.absolutePath,
                        contextSummary = "Image attachment: rose.jpg",
                    ),
                ),
                plantToolEnabled = true,
            )

            assertTrue(result is PlantToolPreparation.Recognized)
            val recognized = result as PlantToolPreparation.Recognized
            assertEquals("Plant", recognized.cardData.topCandidateName)
            assertEquals(PlantRecognitionSource.Fused, recognized.cardData.resultSource)
            assertEquals("Pink clustered blossoms with green serrated foliage.", recognized.cardData.genericVisionCaption)
            assertEquals(listOf("flower", "leaf"), recognized.cardData.genericVisionObjects)
            assertTrue(recognized.memoryBlock.contains("## Plant Analysis Context"))
            assertEquals(1, recognitionService.identifyCallCount)
        }
    }

    @Test
    fun `matching prior scan reuses cached identification without rerunning classifier`() {
        runBlocking {
            val context = RuntimeEnvironment.getApplication()
            val storageManager = StorageManager(context)
            storageManager.appStorageRoot().deleteRecursively()
            storageManager.appStorageRoot().mkdirs()
            val preferencesRepository = FakeAppPreferencesRepository()
            val plantIdAssetManager = PlantIdAssetManager(
                context = context,
                preferencesRepository = preferencesRepository,
                storageManager = storageManager,
            )
            val installError = plantIdAssetManager.installBundledAssets()
            assertEquals("", installError)

            val imageFile = tempImageFile(storageManager, "cached-rose.jpg")
            val imageHash = sha256(imageFile)
            val priorCard = plantCard(
                scanId = "scan-prior",
                sourceMessageId = 7L,
                sourceAttachmentId = "attachment-prior",
                sourceAttachmentName = "cached-rose.jpg",
                sourceAttachmentPath = imageFile.absolutePath,
                imageHash = imageHash,
                requestedPrompt = "what plant is this?",
            )
            val recognitionService = FakePlantRecognitionService()
            val visionAnalyzer = FakeVisionAnalyzer()
            val orchestrator = PlantChatOrchestrator(
                chatRepository = ChatRepository(
                    EmptyChatDao(
                        messages = listOf(
                            ChatMessageEntity(
                                id = 7L,
                                sessionId = 1L,
                                role = "tool",
                                content = "Plant identification completed.",
                                messageType = ChatMessageType.PlantIdentificationCard.name,
                                metadataJson = priorCard.toMetadataJson(),
                                timestamp = 7L,
                            ),
                        ),
                    ),
                ),
                plantIdAssetManager = plantIdAssetManager,
                plantRecognitionService = recognitionService,
                visionAnalyzer = visionAnalyzer,
            )

            val result = orchestrator.prepare(
                sessionId = 1L,
                userMessageId = 11L,
                prompt = "what plant is this?",
                imageAttachments = listOf(
                    LocalImageAttachment(
                        id = "attachment-new",
                        name = "cached-rose.jpg",
                        localPath = imageFile.absolutePath,
                        contextSummary = "Image attachment: cached-rose.jpg",
                    ),
                ),
                plantToolEnabled = true,
            )

            assertTrue(result is PlantToolPreparation.Recognized)
            val recognized = result as PlantToolPreparation.Recognized
            assertEquals(imageHash, recognized.cardData.imageHash)
            assertEquals("attachment-new", recognized.cardData.sourceAttachmentId)
            assertEquals(11L, recognized.cardData.sourceMessageId)
            assertTrue(recognized.cardData.notes.contains("Reused cached result"))
            assertTrue(recognized.memoryBlock.contains("Recent Prior Scans:"))
            assertEquals(0, recognitionService.identifyCallCount)
            assertEquals(0, visionAnalyzer.analyzeCallCount)
            assertNotEquals("scan-prior", recognized.cardData.scanId)
        }
    }

    @Test
    fun `follow up without new image injects prior plant memory only`() {
        runBlocking {
            val priorCard = plantCard(
                scanId = "scan-1",
                sourceMessageId = 5L,
                sourceAttachmentId = "attachment-1",
                sourceAttachmentName = "rose.jpg",
                sourceAttachmentPath = "/tmp/rose.jpg",
                imageHash = "hash-1",
                requestedPrompt = "what plant is this?",
            )
            val recognitionService = FakePlantRecognitionService()
            val visionAnalyzer = FakeVisionAnalyzer()
            val orchestrator = PlantChatOrchestrator(
                chatRepository = ChatRepository(
                    EmptyChatDao(
                        messages = listOf(
                            ChatMessageEntity(
                                id = 5L,
                                sessionId = 1L,
                                role = "tool",
                                content = "Plant identification completed.",
                                messageType = ChatMessageType.PlantIdentificationCard.name,
                                metadataJson = priorCard.toMetadataJson(),
                                timestamp = 5L,
                            ),
                        ),
                    ),
                ),
                plantIdAssetManager = PlantIdAssetManager(
                    context = RuntimeEnvironment.getApplication(),
                    preferencesRepository = FakeAppPreferencesRepository(),
                    storageManager = StorageManager(RuntimeEnvironment.getApplication()),
                ),
                plantRecognitionService = recognitionService,
                visionAnalyzer = visionAnalyzer,
            )

            val result = orchestrator.prepare(
                sessionId = 1L,
                userMessageId = 12L,
                prompt = "which candidate is most likely?",
                imageAttachments = emptyList(),
                plantToolEnabled = false,
            )

            assertTrue(result is PlantToolPreparation.MemoryOnly)
            val memoryOnly = result as PlantToolPreparation.MemoryOnly
            assertTrue(memoryOnly.memoryBlock.contains("## Plant Analysis Context"))
            assertTrue(memoryOnly.memoryBlock.contains("Primary Candidate: Rose"))
            assertEquals(0, recognitionService.identifyCallCount)
            assertEquals(0, visionAnalyzer.analyzeCallCount)
        }
    }

    @Test
    fun `generic image prompt does not run plant classifier without plant cue`() {
        runBlocking {
            val context = RuntimeEnvironment.getApplication()
            val storageManager = StorageManager(context)
            storageManager.appStorageRoot().deleteRecursively()
            storageManager.appStorageRoot().mkdirs()
            val preferencesRepository = FakeAppPreferencesRepository()
            val plantIdAssetManager = PlantIdAssetManager(
                context = context,
                preferencesRepository = preferencesRepository,
                storageManager = storageManager,
            )
            val installError = plantIdAssetManager.installBundledAssets()
            assertEquals("", installError)

            val imageFile = tempImageFile(storageManager, "trailhead.jpg")
            val recognitionService = FakePlantRecognitionService()
            val visionAnalyzer = FakeVisionAnalyzer(
                caption = "A backpack beside a trail marker in rocky terrain.",
                objects = listOf("pack", "terrain", "marker"),
            )
            val orchestrator = PlantChatOrchestrator(
                chatRepository = ChatRepository(EmptyChatDao()),
                plantIdAssetManager = plantIdAssetManager,
                plantRecognitionService = recognitionService,
                visionAnalyzer = visionAnalyzer,
            )

            val result = orchestrator.prepare(
                sessionId = 1L,
                userMessageId = 10L,
                prompt = "describe this picture",
                imageAttachments = listOf(
                    LocalImageAttachment(
                        id = "attachment-1",
                        name = "trailhead.jpg",
                        localPath = imageFile.absolutePath,
                        contextSummary = "Image attachment: trailhead.jpg",
                    ),
                ),
                plantToolEnabled = false,
            )

            assertTrue(result is PlantToolPreparation.NotApplicable)
            assertEquals(0, recognitionService.identifyCallCount)
            assertEquals(0, visionAnalyzer.analyzeCallCount)
        }
    }

    @Test
    fun `existing attachment vision analysis is reused during plant recognition without rerunning analyzer`() {
        runBlocking {
            val context = RuntimeEnvironment.getApplication()
            val storageManager = StorageManager(context)
            storageManager.appStorageRoot().deleteRecursively()
            storageManager.appStorageRoot().mkdirs()
            val preferencesRepository = FakeAppPreferencesRepository()
            val plantIdAssetManager = PlantIdAssetManager(
                context = context,
                preferencesRepository = preferencesRepository,
                storageManager = storageManager,
            )
            val installError = plantIdAssetManager.installBundledAssets()
            assertEquals("", installError)

            val imageFile = tempImageFile(storageManager, "cached-vision-rose.jpg")
            val visionAnalyzer = FakeVisionAnalyzer(
                caption = "This should not be used",
                objects = listOf("unused"),
            )
            val orchestrator = PlantChatOrchestrator(
                chatRepository = ChatRepository(EmptyChatDao()),
                plantIdAssetManager = plantIdAssetManager,
                plantRecognitionService = FakePlantRecognitionService(),
                visionAnalyzer = visionAnalyzer,
            )

            val result = orchestrator.prepare(
                sessionId = 1L,
                userMessageId = 14L,
                prompt = "identify this plant",
                imageAttachments = listOf(
                    LocalImageAttachment(
                        id = "attachment-1",
                        name = "cached-vision-rose.jpg",
                        localPath = imageFile.absolutePath,
                        contextSummary = "Image attachment: cached-vision-rose.jpg",
                        visionAnalysis = VisionAnalysis(
                            caption = "Pink blossoms with serrated leaves.",
                            objects = listOf("flower", "leaf"),
                            extractedText = null,
                        ),
                    ),
                ),
                plantToolEnabled = true,
            )

            assertTrue(result is PlantToolPreparation.Recognized)
            val recognized = result as PlantToolPreparation.Recognized
            assertEquals("Pink blossoms with serrated leaves.", recognized.cardData.genericVisionCaption)
            assertEquals(listOf("flower", "leaf"), recognized.cardData.genericVisionObjects)
            assertEquals(0, visionAnalyzer.analyzeCallCount)
        }
    }

    @Test
    fun `classifier failure degrades to repairable local plant scan state instead of crashing`() {
        runBlocking {
            val context = RuntimeEnvironment.getApplication()
            val storageManager = StorageManager(context)
            storageManager.appStorageRoot().deleteRecursively()
            storageManager.appStorageRoot().mkdirs()
            val preferencesRepository = FakeAppPreferencesRepository()
            val plantIdAssetManager = PlantIdAssetManager(
                context = context,
                preferencesRepository = preferencesRepository,
                storageManager = storageManager,
            )
            val installError = plantIdAssetManager.installBundledAssets()
            assertEquals("", installError)

            val imageFile = tempImageFile(storageManager, "broken-rose.jpg")
            val orchestrator = PlantChatOrchestrator(
                chatRepository = ChatRepository(EmptyChatDao()),
                plantIdAssetManager = plantIdAssetManager,
                plantRecognitionService = ThrowingPlantRecognitionService(
                    IllegalStateException("Unable to decode image for Plant ID."),
                ),
                visionAnalyzer = FakeVisionAnalyzer(),
            )

            val result = orchestrator.prepare(
                sessionId = 1L,
                userMessageId = 10L,
                prompt = "what plant is this?",
                imageAttachments = listOf(
                    LocalImageAttachment(
                        id = "attachment-1",
                        name = "broken-rose.jpg",
                        localPath = imageFile.absolutePath,
                        contextSummary = "Image attachment: broken-rose.jpg",
                    ),
                ),
                plantToolEnabled = true,
            )

            assertTrue(result is PlantToolPreparation.AssetsRequired)
            val degraded = result as PlantToolPreparation.AssetsRequired
            assertTrue(degraded.cardData.reason.contains("could not complete locally"))
            assertTrue(degraded.assistantMessage.contains("Retry with another image or repair"))
        }
    }
}

private class EmptyChatDao(
    private val messages: List<ChatMessageEntity> = emptyList(),
) : ChatDao {
    override suspend fun insertSession(session: ChatSessionEntity): Long = 1L

    override suspend fun insertMessage(message: ChatMessageEntity): Long = 1L

    override fun observeMessages(sessionId: Long): Flow<List<ChatMessageEntity>> = MutableStateFlow(
        messages.filter { it.sessionId == sessionId },
    )

    override suspend fun getMessages(sessionId: Long): List<ChatMessageEntity> = messages.filter { it.sessionId == sessionId }

    override suspend fun latestSession(): ChatSessionEntity? = null

    override fun observeSessions(): Flow<List<ChatSessionListRow>> = MutableStateFlow(emptyList())

    override suspend fun getSession(sessionId: Long): ChatSessionEntity? = null

    override suspend fun updateSessionTitle(sessionId: Long, title: String) = Unit

    override suspend fun touchSession(sessionId: Long, updatedAt: Long) = Unit

    override suspend fun clearSessionMessages(sessionId: Long) = Unit

    override suspend fun deleteMessagesFrom(sessionId: Long, fromMessageId: Long) = Unit

    override suspend fun deleteSession(sessionId: Long) = Unit
}

private class FakeAppPreferencesRepository(
    initial: AppPreferences = AppPreferences(),
) : AppPreferencesRepository {
    private val preferences = MutableStateFlow(initial)

    override fun observePreferences(): Flow<AppPreferences> = preferences

    override suspend fun setOnboardingComplete(complete: Boolean) = Unit

    override suspend fun setLastChatMode(mode: String) = Unit

    override suspend fun setLocationContextEnabled(enabled: Boolean) = Unit

    override suspend fun setRetrievalContextEnabled(enabled: Boolean) = Unit

    override suspend fun consumeLegacyAgentConfiguration(): LegacyAgentConfiguration? = null

    override suspend fun setSelectedVisionSupportPackId(packId: String) = Unit

    override suspend fun setSelectedMapPackId(packId: String) = Unit

    override suspend fun setPlantIdEnabled(enabled: Boolean) = Unit

    override suspend fun setPlantIdToolEnabled(enabled: Boolean) = Unit

    override suspend fun setPlantIdAssetState(
        installState: PlantAssetInstallState,
        assetVersion: String,
        checksum: String,
        sourceChannel: String,
        installedAt: Long?,
        lastVerifiedAt: Long?,
    ) {
        preferences.value = preferences.value.copy(
            plantIdInstallState = installState,
            plantIdAssetVersion = assetVersion,
            plantIdAssetChecksum = checksum,
            plantIdAssetSourceChannel = sourceChannel,
            plantIdInstalledAt = installedAt,
            plantIdLastVerifiedAt = lastVerifiedAt,
        )
    }

    override suspend fun clearPlantIdAssetState() {
        preferences.value = preferences.value.copy(
            plantIdInstallState = PlantAssetInstallState.NotInstalled,
            plantIdAssetVersion = "",
            plantIdAssetChecksum = "",
            plantIdAssetSourceChannel = "",
            plantIdInstalledAt = null,
            plantIdLastVerifiedAt = null,
        )
    }

    override suspend fun setActiveNavigationTargetId(locationId: Long?) = Unit

    override suspend fun setBacktrackEnabled(enabled: Boolean) = Unit

    override suspend fun setSavedMapViewport(viewport: SavedMapViewport?) = Unit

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

private class FakeVisionAnalyzer(
    private val caption: String = "",
    private val objects: List<String> = emptyList(),
) : VisionAnalyzer {
    var analyzeCallCount: Int = 0
        private set

    override suspend fun analyze(
        subject: String,
        imagePath: String?,
    ): VisionAnalysis = VisionAnalysis(
        caption = caption.ifBlank { subject },
        objects = objects,
        extractedText = null,
    ).also {
        analyzeCallCount += 1
    }
}

private class FakePlantRecognitionService(
    private val result: PlantRecognitionResult = PlantRecognitionResult(
        classifierVersion = "test",
        imageHash = "hash",
        topCandidate = PlantCandidate(
            label = "plant",
            displayName = "Plant",
            confidence = 0.9f,
        ),
        topCandidates = listOf(
            PlantCandidate(
                label = "plant",
                displayName = "Plant",
                confidence = 0.9f,
            ),
        ),
        confidenceBand = PlantConfidenceBand.High,
        classifierNotes = "Test result",
    ),
) : PlantRecognitionService {
    var identifyCallCount: Int = 0
        private set

    override suspend fun identify(
        imagePath: String,
        installedBundle: PlantInstalledAssetBundle,
    ): PlantRecognitionResult = result.also {
        identifyCallCount += 1
    }
}

private class ThrowingPlantRecognitionService(
    private val throwable: Throwable,
) : PlantRecognitionService {
    override suspend fun identify(
        imagePath: String,
        installedBundle: PlantInstalledAssetBundle,
    ): PlantRecognitionResult {
        throw throwable
    }
}

private fun tempImageFile(
    storageManager: StorageManager,
    name: String,
): File = File(storageManager.appStorageRoot(), name).apply {
    parentFile?.mkdirs()
    writeText("test image bytes for $name")
}

private fun sha256(file: File): String {
    val digest = java.security.MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            digest.update(buffer, 0, read)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

private fun plantCard(
    scanId: String,
    sourceMessageId: Long,
    sourceAttachmentId: String,
    sourceAttachmentName: String,
    sourceAttachmentPath: String,
    imageHash: String,
    requestedPrompt: String,
): PlantIdentificationCardData = PlantIdentificationCardData(
    scanId = scanId,
    sourceMessageId = sourceMessageId,
    sourceAttachmentId = sourceAttachmentId,
    sourceAttachmentName = sourceAttachmentName,
    sourceAttachmentPath = sourceAttachmentPath,
    imageHash = imageHash,
    requestedPrompt = requestedPrompt,
    topCandidateName = "Rose",
    scientificName = "Rosa rubiginosa",
    confidence = 0.81f,
    confidenceBand = PlantConfidenceBand.High,
    topCandidates = listOf(
        PlantCandidate("rose", "Rose", 0.81f),
        PlantCandidate("peony", "Peony", 0.28f),
    ),
    notes = "Compare thorny stems, leaf arrangement, and clustered blossoms before treating this as certain.",
    habitatRegion = "",
    warningBadge = PlantWarningBadge.None,
    resultSource = PlantRecognitionSource.Fused,
    genericVisionCaption = "Pink clustered blossoms with green serrated foliage.",
    genericVisionObjects = listOf("flower", "leaf"),
    whyThisResult = "Classifier ranked Rose first at 81% confidence.",
    createdAtEpochMillis = 1_700_000_000_000L,
    classifierVersion = "plant-id-v1",
)
