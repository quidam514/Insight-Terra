package com.vasyl.survivalai.feature.chat

import android.os.Looper
import android.graphics.Bitmap
import com.vasyl.survivalai.core.common.model.ChatMode
import com.vasyl.survivalai.core.common.model.ChatMessageType
import com.vasyl.survivalai.core.common.model.DraftChatAttachment
import com.vasyl.survivalai.core.common.model.LlmRuntimeSettings
import com.vasyl.survivalai.core.common.model.LocationContextBlock
import com.vasyl.survivalai.core.common.model.PackCategory
import com.vasyl.survivalai.core.common.model.PackSource
import com.vasyl.survivalai.core.common.model.PackStatus
import com.vasyl.survivalai.core.common.model.PlantAssetInstallState
import com.vasyl.survivalai.core.common.model.PlantCandidate
import com.vasyl.survivalai.core.common.model.PlantRecognitionResult
import com.vasyl.survivalai.core.common.model.PlantConfidenceBand
import com.vasyl.survivalai.core.common.model.PlantInstalledAssetBundle
import com.vasyl.survivalai.core.common.model.SavedMapViewport
import com.vasyl.survivalai.core.common.model.VisionAnalysis
import com.vasyl.survivalai.core.data.db.dao.AgentsDao
import com.vasyl.survivalai.core.data.db.dao.ChatDao
import com.vasyl.survivalai.core.data.db.dao.ChatSessionListRow
import com.vasyl.survivalai.core.data.db.dao.PacksDao
import com.vasyl.survivalai.core.data.db.dao.VaultDao
import com.vasyl.survivalai.core.data.db.entity.AgentEntity
import com.vasyl.survivalai.core.data.db.entity.ChatMessageEntity
import com.vasyl.survivalai.core.data.db.entity.ChatSessionEntity
import com.vasyl.survivalai.core.data.db.entity.PackEntity
import com.vasyl.survivalai.core.data.db.entity.VaultDocumentEntity
import com.vasyl.survivalai.core.data.plant.PlantIdAssetManager
import com.vasyl.survivalai.core.data.preferences.AppPreferences
import com.vasyl.survivalai.core.data.preferences.AppPreferencesRepository
import com.vasyl.survivalai.core.data.preferences.LegacyAgentConfiguration
import com.vasyl.survivalai.core.data.repository.AgentRepository
import com.vasyl.survivalai.core.data.repository.ChatEntryRequestRepository
import com.vasyl.survivalai.core.data.repository.ChatRepository
import com.vasyl.survivalai.core.data.repository.SharedContextAttachmentRepository
import com.vasyl.survivalai.core.data.repository.VaultRepository
import com.vasyl.survivalai.core.llm.GgufPromptMetadataReader
import com.vasyl.survivalai.core.llm.LlamaEngine
import com.vasyl.survivalai.core.llm.ModelPreflightService
import com.vasyl.survivalai.core.llm.NativeRuntimeFailureReason
import com.vasyl.survivalai.core.llm.NativeRuntimeStatus
import com.vasyl.survivalai.core.llm.NativeRuntimeStatusProvider
import com.vasyl.survivalai.core.llm.PromptRequest
import com.vasyl.survivalai.core.llm.PromptTemplateLayer
import com.vasyl.survivalai.core.storage.DeviceCapabilityAnalyzer as StorageDeviceCapabilityAnalyzer
import com.vasyl.survivalai.core.storage.StorageManager
import com.vasyl.survivalai.core.storage.StorageMonitor
import com.vasyl.survivalai.core.vision.VisionAnalyzer
import com.vasyl.survivalai.core.vision.plant.PlantRecognitionService
import com.vasyl.survivalai.feature.chat.plant.PlantChatOrchestrator
import com.vasyl.survivalai.feature.maps.LocationContextProvider
import java.io.DataOutputStream
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [34])
class ChatViewModelSendIntegrationTest {

    @Test
    fun `send surfaces no-model failure and restores the prompt`() {
        runBlocking {
            val harness = createHarness()
            val viewModel = harness.createViewModel()
            val collectionJob = launch { viewModel.uiState.collect { } }

            awaitState(viewModel) { it.currentSessionId != null }
            viewModel.updateInput("Check the local model status")
            viewModel.sendMessage()

            val state = awaitState(viewModel) {
                it.message == "No AI model selected. Open Settings to choose a local model." &&
                    it.input == "Check the local model status"
            }

            assertEquals("Check the local model status", state.input)
            assertEquals("No AI model selected. Open Settings to choose a local model.", state.message)
            assertTrue(state.messages.isEmpty())

            collectionJob.cancel()
        }
    }

    @Test
    fun `send recovers after invalid gguf is replaced with a valid model`() {
        runBlocking {
            val harness = createHarness()
            val invalidModel = File.createTempFile("chat-invalid", ".gguf").apply {
                writeText("not-a-gguf")
            }
            harness.packsDao.upsert(
                packEntity(
                    id = "chat-pack",
                    localPath = invalidModel.absolutePath,
                    fileName = "chat-invalid.gguf",
                ),
            )

            val viewModel = harness.createViewModel()
            val collectionJob = launch { viewModel.uiState.collect { } }

            awaitState(viewModel) { it.currentSessionId != null && it.activeAgentId != null }
            awaitState(viewModel) { it.sendBlockedReason == "Configured model file is not a valid GGUF." }

            viewModel.updateInput("Check the local model status")
            viewModel.sendMessage()

            val failedState = awaitState(viewModel) {
                it.message == "Configured model file is not a valid GGUF." &&
                    it.input == "Check the local model status"
            }
            assertEquals("Configured model file is not a valid GGUF.", failedState.message)
            assertTrue(failedState.messages.isEmpty())

            val validModel = File.createTempFile("chat-valid", ".gguf")
            writeMinimalGguf(validModel)
            harness.packsDao.upsert(
                packEntity(
                    id = "chat-pack",
                    localPath = validModel.absolutePath,
                    fileName = "chat-valid.gguf",
                ),
            )

            awaitState(viewModel) { it.sendBlockedReason == null && it.activeAgentReady }
            viewModel.sendMessage()

            val recoveredState = awaitState(viewModel) {
                it.messages.size == 2 &&
                    it.messages.any { message -> message.role == "assistant" && message.content == "READY" } &&
                    it.input.isEmpty()
            }

            assertNull(recoveredState.message)
            assertEquals("READY", recoveredState.messages.last().content)
            assertEquals(ChatMessageType.Text, recoveredState.messages.last().messageType)

            collectionJob.cancel()
            invalidModel.delete()
            validModel.delete()
        }
    }

    @Test
    @Suppress("LongMethod")
    fun `send injects installed knowledge package and vault excerpts into the llm system prompt`() {
        runBlocking {
            val harness = createHarness()
            val validModel = File.createTempFile("chat-valid-rag", ".gguf")
            writeMinimalGguf(validModel)
            harness.packsDao.upsert(
                packEntity(
                    id = "chat-pack",
                    localPath = validModel.absolutePath,
                    fileName = "chat-valid.gguf",
                ),
            )
            harness.packsDao.upsert(
                PackEntity(
                    id = "knowledge-pack",
                    title = "Water Safety Manual",
                    fileName = "water-guide.zim",
                    category = PackCategory.KnowledgeVault.name,
                    status = PackStatus.Installed.name,
                    sizeBytes = 8_192L,
                    source = PackSource.PackageStore.name,
                    description = "Offline boiling guidance",
                    formatSpec = "ZIM",
                    hardwareFit = "Storage bound",
                    tags = "Water,Purification",
                    localPath = "/tmp/water-guide.zim",
                ),
            )
            harness.vaultDao.upsert(
                VaultDocumentEntity(
                    id = "vault-doc",
                    name = "boil-water.txt",
                    mimeType = "text/plain",
                    status = "RAG ready",
                    importedAt = 1_700_000_000_000L,
                    sizeBytes = 256L,
                    tags = "Water,Safety",
                    ragEnabled = true,
                    sourceUri = "file:///tmp/boil-water.txt",
                    localPath = "/tmp/boil-water.txt",
                    excerpt = "Boil water for at least one minute before drinking when contamination is possible.",
                ),
            )

            val viewModel = harness.createViewModel()
            val collectionJob = launch { viewModel.uiState.collect { } }

            awaitState(viewModel) { it.currentSessionId != null && it.activeAgentReady }
            viewModel.updateInput("How long should I boil river water before drinking it?")
            viewModel.sendMessage()

            awaitState(viewModel) {
                it.messages.size == 2 &&
                    it.messages.last().role == "assistant" &&
                    it.messages.last().content == "READY"
            }

            val request = harness.llamaEngine.requests.last()
            assertTrue(request.systemPrompt.contains("## Knowledge Vault Context"))
            assertTrue(request.systemPrompt.contains("Knowledge package: Water Safety Manual"))
            assertTrue(request.systemPrompt.contains("Vault source: boil-water.txt"))
            assertTrue(request.systemPrompt.contains("Boil water for at least one minute"))

            collectionJob.cancel()
            validModel.delete()
        }
    }

    @Test
    fun `send surfaces inference failure and recovers on the next successful attempt`() {
        runBlocking {
            val harness = createHarness()
            val validModel = File.createTempFile("chat-valid-runtime", ".gguf")
            writeMinimalGguf(validModel)
            harness.packsDao.upsert(
                packEntity(
                    id = "chat-pack",
                    localPath = validModel.absolutePath,
                    fileName = "chat-valid.gguf",
                ),
            )
            harness.llamaEngine.failureMessage = "Engine down."

            val viewModel = harness.createViewModel()
            val collectionJob = launch { viewModel.uiState.collect { } }

            awaitState(viewModel) { it.currentSessionId != null && it.activeAgentReady }
            viewModel.updateInput("Run a local status check")
            viewModel.sendMessage()

            val failedState = awaitState(viewModel) {
                it.message == "Engine down." &&
                    it.messages.isEmpty() &&
                    it.input == "Run a local status check"
            }
            assertEquals("Run a local status check", failedState.input)
            assertEquals("Engine down.", failedState.message)
            assertTrue(failedState.messages.isEmpty())

            harness.llamaEngine.failureMessage = null
            harness.llamaEngine.tokens = listOf("READY")
            viewModel.sendMessage()

            val recoveredState = awaitState(viewModel) {
                it.messages.size == 2 &&
                    it.messages.last().role == "assistant" &&
                    it.messages.last().content == "READY"
            }
            assertNull(recoveredState.message)
            assertEquals("READY", recoveredState.messages.last().content)

            collectionJob.cancel()
            validModel.delete()
        }
    }

    @Test
    fun `attachment only failure keeps queued attachments available for retry`() {
        runBlocking {
            val harness = createHarness()
            val validModel = File.createTempFile("chat-valid-attachment-failure", ".gguf")
            writeMinimalGguf(validModel)
            harness.packsDao.upsert(
                packEntity(
                    id = "chat-pack",
                    localPath = validModel.absolutePath,
                    fileName = "chat-valid.gguf",
                ),
            )
            harness.llamaEngine.failureMessage = "Engine down."

            val viewModel = harness.createViewModel()
            val collectionJob = launch { viewModel.uiState.collect { } }

            awaitState(viewModel) { it.currentSessionId != null && it.activeAgentReady }
            harness.attachmentsRepository.queueLocationAttachment(
                name = "Current location",
                contextSummary = "Location attachment from Agent\nlat=49.2827, lon=-123.1207",
            )
            awaitState(viewModel) { it.attachments.size == 1 }

            viewModel.sendMessage()

            val failedState = awaitState(viewModel) {
                it.message == "Engine down." &&
                    it.messages.isEmpty() &&
                    it.attachments.size == 1
            }

            assertEquals("Engine down.", failedState.message)
            assertTrue(failedState.input.isEmpty())
            assertEquals("Current location", failedState.attachments.single().name)
            assertEquals(1, harness.attachmentsRepository.observePendingAttachments().value.size)

            collectionJob.cancel()
            validModel.delete()
        }
    }

    @Test
    fun `stop generation preserves the partial reply and clears streaming state`() {
        runBlocking {
            val harness = createHarness()
            val validModel = File.createTempFile("chat-valid-stop", ".gguf")
            writeMinimalGguf(validModel)
            harness.packsDao.upsert(
                packEntity(
                    id = "chat-pack",
                    localPath = validModel.absolutePath,
                    fileName = "chat-valid.gguf",
                ),
            )
            harness.llamaEngine.tokens = listOf("PARTIAL")
            harness.llamaEngine.stallAfterTokens = true

            val viewModel = harness.createViewModel()
            val collectionJob = launch { viewModel.uiState.collect { } }

            awaitState(viewModel) { it.currentSessionId != null && it.activeAgentReady }
            viewModel.updateInput("Stop after the first token")
            viewModel.sendMessage()
            awaitState(viewModel) { it.isGenerating && it.streamingResponse == "PARTIAL" }

            viewModel.stopGeneration()

            val stoppedState = awaitState(viewModel) {
                !it.isGenerating &&
                    it.streamingResponse.isEmpty() &&
                    it.message == "Response stopped." &&
                    it.messages.size == 2 &&
                    it.messages.last().role == "assistant" &&
                    it.messages.last().content == "PARTIAL"
            }
            assertEquals("Response stopped.", stoppedState.message)
            assertEquals("PARTIAL", stoppedState.messages.last().content)

            collectionJob.cancel()
            validModel.delete()
        }
    }

    @Test
    fun `attachment only send builds the synthetic prompt and clears queued shared attachments`() {
        runBlocking {
            val harness = createHarness()
            val validModel = File.createTempFile("chat-valid-attachment", ".gguf")
            writeMinimalGguf(validModel)
            harness.packsDao.upsert(
                packEntity(
                    id = "chat-pack",
                    localPath = validModel.absolutePath,
                    fileName = "chat-valid.gguf",
                ),
            )

            val viewModel = harness.createViewModel()
            val collectionJob = launch { viewModel.uiState.collect { } }

            awaitState(viewModel) { it.currentSessionId != null && it.activeAgentReady }
            harness.attachmentsRepository.queueLocationAttachment(
                name = "Current location",
                contextSummary = "Location attachment from Agent\nlat=49.2827, lon=-123.1207",
            )
            awaitState(viewModel) { it.attachments.size == 1 }

            viewModel.sendMessage()

            val sentState = awaitState(viewModel) {
                it.messages.size == 2 &&
                    it.messages.first().role == "user" &&
                    it.messages.first().content.contains("[Attachment-driven prompt]") &&
                    it.messages.first().content.contains("Current location (Location)") &&
                    it.messages.last().role == "assistant" &&
                    it.messages.last().content == "READY" &&
                    it.attachments.isEmpty()
            }
            assertTrue(sentState.messages.first().content.contains("[Attachment-driven prompt]"))
            assertTrue(sentState.messages.first().content.contains("Current location (Location)"))
            assertTrue(harness.attachmentsRepository.observePendingAttachments().value.isEmpty())

            collectionJob.cancel()
            validModel.delete()
        }
    }

    @Test
    fun `vision capable active model routes image attachments through native multimodal request`() {
        runBlocking {
            val harness = createHarness()
            val modelDirectory = java.nio.file.Files.createTempDirectory("chat-vision").toFile()
            val validModel = File(modelDirectory, "qwen2.5-vl-field.gguf")
            val projector = File(modelDirectory, "mmproj-qwen2.5-vl-field.gguf")
            writeMinimalGguf(validModel)
            writeMinimalGguf(projector)
            harness.packsDao.upsert(
                PackEntity(
                    id = "chat-pack",
                    title = "Field Vision Agent",
                    fileName = "qwen2.5-vl-field.gguf",
                    category = PackCategory.Llm.name,
                    status = PackStatus.Installed.name,
                    sizeBytes = 4_096L,
                    source = PackSource.PackageStore.name,
                    description = "Local multimodal chat model",
                    formatSpec = "GGUF",
                    hardwareFit = "Android",
                    tags = "Chat,Vision",
                    localPath = validModel.absolutePath,
                ),
            )

            val viewModel = harness.createViewModel()
            val collectionJob = launch { viewModel.uiState.collect { } }

            awaitState(viewModel) { it.currentSessionId != null && it.activeAgentReady }
            viewModel.attachCapturedImage(Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888))
            awaitState(viewModel) { it.attachments.size == 1 }
            viewModel.updateInput("What do you see in this image?")
            viewModel.sendMessage()

            awaitState(viewModel) {
                it.messages.size == 2 &&
                    it.messages.last().role == "assistant" &&
                    it.messages.last().content == "READY"
            }

            val request = harness.llamaEngine.requests.last()
            assertTrue(request.useNativeVision)
            assertEquals(validModel.absolutePath, request.modelPath)
            assertEquals(projector.absolutePath, request.visionProjectorPath)
            assertEquals(1, request.imagePaths.size)
            assertTrue(request.imagePaths.single().endsWith(".jpg"))
            assertFalse(request.systemPrompt.contains("On-device vision:"))

            collectionJob.cancel()
            modelDirectory.deleteRecursively()
        }
    }

    @Test
    fun `retry message restores attachment backed turns from stored metadata`() {
        runBlocking {
            val harness = createHarness()
            val validModel = File.createTempFile("chat-valid-attachment-retry", ".gguf")
            writeMinimalGguf(validModel)
            harness.packsDao.upsert(
                packEntity(
                    id = "chat-pack",
                    localPath = validModel.absolutePath,
                    fileName = "chat-valid.gguf",
                ),
            )

            val viewModel = harness.createViewModel()
            val collectionJob = launch { viewModel.uiState.collect { } }

            awaitState(viewModel) { it.currentSessionId != null && it.activeAgentReady }
            harness.attachmentsRepository.queueLocationAttachment(
                name = "Current location",
                contextSummary = "Location attachment from Agent\nlat=49.2827, lon=-123.1207",
            )
            awaitState(viewModel) { it.attachments.size == 1 }

            viewModel.sendMessage()
            val firstResponseState = awaitState(viewModel) {
                it.messages.size == 2 &&
                    it.messages.last().role == "assistant" &&
                    it.attachments.isEmpty()
            }

            harness.llamaEngine.tokens = listOf("SECOND")
            viewModel.retryMessage(firstResponseState.messages.last().id)

            val retriedState = awaitState(viewModel) {
                it.messages.size == 2 &&
                    it.messages.first().role == "user" &&
                    it.messages.first().content.contains("[Attachment-driven prompt]") &&
                    it.messages.first().content.contains("Current location (Location)") &&
                    it.messages.last().role == "assistant" &&
                    it.messages.last().content == "SECOND"
            }

            assertEquals("SECOND", retriedState.messages.last().content)
            assertTrue(harness.attachmentsRepository.observePendingAttachments().value.isEmpty())

            collectionJob.cancel()
            validModel.delete()
        }
    }

    @Test
    fun `retry message rewinds the turn and regenerates from the prior user prompt`() {
        runBlocking {
            val harness = createHarness()
            val validModel = File.createTempFile("chat-valid-retry", ".gguf")
            writeMinimalGguf(validModel)
            harness.packsDao.upsert(
                packEntity(
                    id = "chat-pack",
                    localPath = validModel.absolutePath,
                    fileName = "chat-valid.gguf",
                ),
            )

            val viewModel = harness.createViewModel()
            val collectionJob = launch { viewModel.uiState.collect { } }

            awaitState(viewModel) { it.currentSessionId != null && it.activeAgentReady }
            viewModel.updateInput("Check the campsite")
            viewModel.sendMessage()
            val firstResponseState = awaitState(viewModel) {
                it.messages.size == 2 &&
                    it.messages.last().role == "assistant" &&
                    it.messages.last().content == "READY"
            }

            harness.llamaEngine.tokens = listOf("SECOND")
            viewModel.retryMessage(firstResponseState.messages.last().id)

            val retriedState = awaitState(viewModel) {
                it.messages.size == 2 &&
                    it.messages.first().role == "user" &&
                    it.messages.first().content == "Check the campsite" &&
                    it.messages.last().role == "assistant" &&
                    it.messages.last().content == "SECOND"
            }

            assertEquals("SECOND", retriedState.messages.last().content)
            collectionJob.cancel()
            validModel.delete()
        }
    }

    @Test
    fun `edit message rewinds the session and restores the original prompt to the composer`() {
        runBlocking {
            val harness = createHarness()
            val validModel = File.createTempFile("chat-valid-edit", ".gguf")
            writeMinimalGguf(validModel)
            harness.packsDao.upsert(
                packEntity(
                    id = "chat-pack",
                    localPath = validModel.absolutePath,
                    fileName = "chat-valid.gguf",
                ),
            )

            val viewModel = harness.createViewModel()
            val collectionJob = launch { viewModel.uiState.collect { } }

            awaitState(viewModel) { it.currentSessionId != null && it.activeAgentReady }
            viewModel.updateInput("Map the ridge line")
            viewModel.sendMessage()
            val sentState = awaitState(viewModel) {
                it.messages.size == 2 &&
                    it.messages.first().role == "user"
            }

            viewModel.editMessage(sentState.messages.first().id)

            val editedState = awaitState(viewModel) {
                it.messages.isEmpty() &&
                    it.input == "Map the ridge line" &&
                    it.message == "Prompt restored for editing."
            }

            assertEquals("Map the ridge line", editedState.input)
            collectionJob.cancel()
            validModel.delete()
        }
    }

    @Test
    fun `edit message restores attachment backed turns into the composer`() {
        runBlocking {
            val harness = createHarness()
            val validModel = File.createTempFile("chat-valid-edit-attachment", ".gguf")
            writeMinimalGguf(validModel)
            harness.packsDao.upsert(
                packEntity(
                    id = "chat-pack",
                    localPath = validModel.absolutePath,
                    fileName = "chat-valid.gguf",
                ),
            )

            val viewModel = harness.createViewModel()
            val collectionJob = launch { viewModel.uiState.collect { } }

            awaitState(viewModel) { it.currentSessionId != null && it.activeAgentReady }
            harness.attachmentsRepository.queueLocationAttachment(
                name = "Current location",
                contextSummary = "Location attachment from Agent\nlat=49.2827, lon=-123.1207",
            )
            awaitState(viewModel) { it.attachments.size == 1 }

            viewModel.sendMessage()
            val sentState = awaitState(viewModel) {
                it.messages.size == 2 &&
                    it.messages.first().role == "user" &&
                    it.attachments.isEmpty()
            }

            viewModel.editMessage(sentState.messages.first().id)

            val editedState = awaitState(viewModel) {
                it.messages.isEmpty() &&
                    it.input.isEmpty() &&
                    it.attachments.size == 1 &&
                    it.message == "Prompt and attachments restored for editing."
            }

            assertEquals("Current location", editedState.attachments.single().name)
            assertEquals(1, harness.attachmentsRepository.observePendingAttachments().value.size)

            collectionJob.cancel()
            validModel.delete()
        }
    }

    @Test
    fun `export preserves transcript and reports an unavailable share provider`() {
        runBlocking {
            val harness = createHarness()
            val validModel = File.createTempFile("chat-valid-export", ".gguf")
            writeMinimalGguf(validModel)
            harness.packsDao.upsert(
                packEntity(
                    id = "chat-pack",
                    localPath = validModel.absolutePath,
                    fileName = "chat-valid.gguf",
                ),
            )

            val viewModel = harness.createViewModel()
            val collectionJob = launch { viewModel.uiState.collect { } }

            awaitState(viewModel) { it.currentSessionId != null && it.activeAgentReady }
            viewModel.updateInput("Assess the ridgeline shelter options")
            viewModel.sendMessage()
            awaitState(viewModel) {
                it.messages.size == 2 &&
                    it.messages.last().role == "assistant"
            }

            viewModel.exportCurrentSession()

            val exportedState = awaitState(viewModel) {
                it.message?.startsWith("Transcript export failed.") == true
            }
            // Config.NONE deliberately has no FileProvider. A share failure must not
            // crash the ViewModel or discard the successfully written transcript.
            assertTrue(exportedState.message!!.contains("try again"))
            val exportFile = StorageManager(RuntimeEnvironment.getApplication())
                .chatExportsDirectory().listFiles().orEmpty()
                .first { it.readText().contains("Assess the ridgeline shelter options") }

            assertTrue(exportFile.exists())
            assertTrue(exportFile.readText().contains("Assess the ridgeline shelter options"))
            exportFile.delete()

            collectionJob.cancel()
            validModel.delete()
        }
    }

    @Test
    fun `delete from message truncates the selected turn and everything after it`() {
        runBlocking {
            val harness = createHarness()
            val validModel = File.createTempFile("chat-valid-delete", ".gguf")
            writeMinimalGguf(validModel)
            harness.packsDao.upsert(
                packEntity(
                    id = "chat-pack",
                    localPath = validModel.absolutePath,
                    fileName = "chat-valid.gguf",
                ),
            )

            val viewModel = harness.createViewModel()
            val collectionJob = launch { viewModel.uiState.collect { } }

            awaitState(viewModel) { it.currentSessionId != null && it.activeAgentReady }
            viewModel.updateInput("Check the campsite")
            viewModel.sendMessage()
            val sentState = awaitState(viewModel) {
                it.messages.size == 2 &&
                    it.messages.last().role == "assistant"
            }

            viewModel.deleteFromMessage(sentState.messages.last().id)

            val truncatedState = awaitState(viewModel) {
                it.messages.size == 1 &&
                    it.messages.single().role == "user" &&
                    it.messages.single().content == "Check the campsite" &&
                    it.message == "Removed this turn and everything after it."
            }

            assertEquals("Check the campsite", truncatedState.messages.single().content)
            assertEquals("Removed this turn and everything after it.", truncatedState.message)

            collectionJob.cancel()
            validModel.delete()
        }
    }

    @Test
    fun `recreated view model restores active session draft input and queued attachments`() {
        runBlocking {
            val harness = createHarness()
            val viewModel = harness.createViewModel()
            val firstCollectionJob = launch { viewModel.uiState.collect { } }

            val initialState = awaitState(viewModel) { it.currentSessionId != null }
            viewModel.startNewSession()
            val newSessionState = awaitState(viewModel) {
                it.currentSessionId != null && it.currentSessionId != initialState.currentSessionId
            }

            harness.attachmentsRepository.queueLocationAttachment(
                name = "Current location",
                contextSummary = "Location attachment from Agent\nlat=49.2827, lon=-123.1207",
            )
            awaitState(viewModel) { it.attachments.size == 1 }
            viewModel.updateInput("Resume this scouting draft")

            awaitPreferences(harness) { prefs ->
                prefs.activeChatSessionId == newSessionState.currentSessionId &&
                    prefs.chatDraftInput == "Resume this scouting draft" &&
                    prefs.chatDraftAttachments.size == 1
            }

            val restoredViewModel = harness.createViewModel()
            val restoredCollectionJob = launch { restoredViewModel.uiState.collect { } }

            val restoredState = awaitState(restoredViewModel) {
                it.currentSessionId == newSessionState.currentSessionId &&
                    it.input == "Resume this scouting draft" &&
                    it.attachments.size == 1 &&
                    it.attachments.single().typeLabel == "Location"
            }

            assertEquals(newSessionState.currentSessionId, restoredState.currentSessionId)
            assertEquals("Resume this scouting draft", restoredState.input)
            assertEquals("Current location", restoredState.attachments.single().name)

            restoredCollectionJob.cancel()
            firstCollectionJob.cancel()
        }
    }

    @Test
    fun `fresh chat startup keeps shared attachments queued before navigation from maps`() {
        runBlocking {
            val harness = createHarness()
            harness.attachmentsRepository.queueLocationAttachment(
                name = "Current location",
                contextSummary = "Location attachment from Maps\nlat=49.2827, lon=-123.1207",
            )

            val viewModel = harness.createViewModel()
            val collectionJob = launch { viewModel.uiState.collect { } }

            val state = awaitState(viewModel) {
                it.currentSessionId != null &&
                    it.attachments.size == 1 &&
                    it.attachments.single().name == "Current location"
            }

            assertEquals("Current location", state.attachments.single().name)
            assertEquals(1, harness.attachmentsRepository.observePendingAttachments().value.size)

            collectionJob.cancel()
        }
    }

    @Test
    fun `attach current location respects the location context setting`() {
        runBlocking {
            val harness = createHarness(
                preferences = AppPreferences(locationContextEnabled = false),
                locationContextProvider = object : LocationContextProvider {
                    override suspend fun buildLocationBlock(): LocationContextBlock? = LocationContextBlock(
                        title = "Location",
                        content = "AUTO_LOCATION_MARKER",
                    )
                },
            )
            val viewModel = harness.createViewModel()
            val collectionJob = launch { viewModel.uiState.collect { } }

            awaitState(viewModel) { it.currentSessionId != null }
            viewModel.attachCurrentLocation()

            val state = awaitState(viewModel) {
                it.message == "Enable Location Context in Settings before sharing your current fix."
            }

            assertTrue(state.attachments.isEmpty())
            assertTrue(harness.attachmentsRepository.observePendingAttachments().value.isEmpty())

            collectionJob.cancel()
        }
    }

    @Test
    fun `explicit location attachments suppress automatic location context injection`() {
        runBlocking {
            val harness = createHarness(
                preferences = AppPreferences(
                    lastChatMode = ChatMode.Location.label,
                    locationContextEnabled = true,
                ),
                locationContextProvider = object : LocationContextProvider {
                    override suspend fun buildLocationBlock(): LocationContextBlock? = LocationContextBlock(
                        title = "Location",
                        content = "AUTO_LOCATION_MARKER",
                    )
                },
            )
            val validModel = File.createTempFile("chat-valid-location-dedupe", ".gguf")
            writeMinimalGguf(validModel)
            harness.packsDao.upsert(
                packEntity(
                    id = "chat-pack",
                    localPath = validModel.absolutePath,
                    fileName = "chat-valid.gguf",
                ),
            )

            val viewModel = harness.createViewModel()
            val collectionJob = launch { viewModel.uiState.collect { } }

            awaitState(viewModel) { it.currentSessionId != null && it.activeAgentReady }
            harness.attachmentsRepository.queueLocationAttachment(
                name = "Current location",
                contextSummary = "Location attachment from Agent\nATTACHMENT_LOCATION_MARKER",
            )
            awaitState(viewModel) { it.attachments.size == 1 }
            viewModel.updateInput("Check the route")
            viewModel.sendMessage()

            awaitState(viewModel) {
                it.messages.size == 2 &&
                    it.messages.last().role == "assistant" &&
                    it.messages.last().content == "READY"
            }

            val request = harness.llamaEngine.requests.last()
            assertTrue(
                request.prompt.contains("ATTACHMENT_LOCATION_MARKER") ||
                    request.systemPrompt.contains("ATTACHMENT_LOCATION_MARKER"),
            )
            assertFalse(request.prompt.contains("AUTO_LOCATION_MARKER"))
            assertFalse(request.systemPrompt.contains("AUTO_LOCATION_MARKER"))

            collectionJob.cancel()
            validModel.delete()
        }
    }

    @Test
    fun `send forwards configured runtime settings and surfaces override context in ui state`() {
        runBlocking {
            val harness = createHarness(
                preferences = AppPreferences(
                    llmRuntime = LlmRuntimeSettings(
                        temperature = 0.61f,
                        minP = 0.11f,
                        contextSizeOverride = 2048,
                        threadCount = 3,
                        chatTemplateOverride = "{{ custom_template }}",
                        useMmap = false,
                        useMlock = true,
                    ),
                ),
            )
            val validModel = File.createTempFile("chat-valid-runtime-settings", ".gguf")
            writeMinimalGguf(validModel)
            harness.packsDao.upsert(
                packEntity(
                    id = "chat-pack",
                    localPath = validModel.absolutePath,
                    fileName = "chat-valid.gguf",
                ),
            )

            val viewModel = harness.createViewModel()
            val collectionJob = launch { viewModel.uiState.collect { } }

            val readyState = awaitState(viewModel) {
                it.currentSessionId != null &&
                    it.activeAgentReady &&
                    it.activeModelContextWindowTokens == 2048L &&
                    it.activeChatTemplateSource == "Settings override"
            }
            assertEquals(2048L, readyState.activeModelContextWindowTokens)

            viewModel.updateInput("Run with the configured runtime profile")
            viewModel.sendMessage()

            awaitState(viewModel) {
                it.messages.size == 2 &&
                    it.messages.last().role == "assistant" &&
                    it.messages.last().content == "READY"
            }

            val request = harness.llamaEngine.requests.last()
            assertEquals(0.61f, request.runtimeSettings.temperature)
            assertEquals(0.11f, request.runtimeSettings.minP)
            assertEquals(2048, request.runtimeSettings.contextSizeOverride)
            assertEquals(3, request.runtimeSettings.threadCount)
            assertEquals("{{ custom_template }}", request.runtimeSettings.chatTemplateOverride)
            assertEquals(false, request.runtimeSettings.useMmap)
            assertEquals(true, request.runtimeSettings.useMlock)

            collectionJob.cancel()
            validModel.delete()
        }
    }

    private fun createHarness(
        preferences: AppPreferences = AppPreferences(),
        locationContextProvider: LocationContextProvider = object : LocationContextProvider {
            override suspend fun buildLocationBlock(): LocationContextBlock? = null
        },
    ): ChatViewModelHarness {
        val context = RuntimeEnvironment.getApplication()
        val storageManager = StorageManager(context)
        storageManager.appStorageRoot().deleteRecursively()
        storageManager.appStorageRoot().mkdirs()

        val preferencesRepository = FakeAppPreferencesRepository(preferences)
        val chatDao = FakeChatDao()
        val agentsDao = FakeAgentsDao()
        val packsDao = FakePacksDao()
        val vaultDao = FakeVaultDao()
        val chatRepository = ChatRepository(chatDao)
        val agentRepository = AgentRepository(agentsDao, packsDao, preferencesRepository)
        val runtimeStatusProvider = object : NativeRuntimeStatusProvider {
            override fun currentStatus(): NativeRuntimeStatus = NativeRuntimeStatus(
                available = true,
                summary = "Native runtime ready.",
                failureReason = NativeRuntimeFailureReason.None,
            )
        }
        val promptTemplateLayer = PromptTemplateLayer(GgufPromptMetadataReader())
        val modelPreflightService = ModelPreflightService(
            ggufPromptMetadataReader = GgufPromptMetadataReader(),
            promptTemplateLayer = promptTemplateLayer,
            nativeRuntimeStatusProvider = runtimeStatusProvider,
        )
        val vaultRepository = VaultRepository(context, vaultDao, packsDao, storageManager)
        val plantIdAssetManager = PlantIdAssetManager(context, preferencesRepository, storageManager)
        val plantChatOrchestrator = PlantChatOrchestrator(
            chatRepository = chatRepository,
            plantIdAssetManager = plantIdAssetManager,
            plantRecognitionService = FakePlantRecognitionService(),
            visionAnalyzer = FakeVisionAnalyzer(),
        )
        val attachmentsRepository = SharedContextAttachmentRepository(storageManager)
        val deviceCapabilityAnalyzer = StorageDeviceCapabilityAnalyzer(
            context = context,
            storageMonitor = StorageMonitor(storageManager),
        )
        val llamaEngine = FakeLlamaEngine()

        return ChatViewModelHarness(
            attachmentsRepository = attachmentsRepository,
            llamaEngine = llamaEngine,
            packsDao = packsDao,
            vaultDao = vaultDao,
            preferencesRepository = preferencesRepository,
            createViewModel = {
                ChatViewModel(
                    context = context,
                    agentRepository = agentRepository,
                    chatRepository = chatRepository,
                    vaultRepository = vaultRepository,
                    llamaEngine = llamaEngine,
                    modelPreflightService = modelPreflightService,
                    promptTemplateLayer = promptTemplateLayer,
                    storageManager = storageManager,
                    deviceCapabilityAnalyzer = deviceCapabilityAnalyzer,
                    preferencesRepository = preferencesRepository,
                    locationContextProvider = locationContextProvider,
                    visionAnalyzer = FakeVisionAnalyzer(),
                    sharedContextAttachmentRepository = attachmentsRepository,
                    plantIdAssetManager = plantIdAssetManager,
                    plantChatOrchestrator = plantChatOrchestrator,
                    chatEntryRequestRepository = ChatEntryRequestRepository(),
                )
            },
        )
    }

    private suspend fun awaitState(
        viewModel: ChatViewModel,
        predicate: (ChatUiState) -> Boolean,
    ): ChatUiState {
        repeat(60) {
            shadowOf(Looper.getMainLooper()).idle()
            val state = viewModel.uiState.value
            if (predicate(state)) {
                return state
            }
            delay(50)
        }
        throw AssertionError("Timed out waiting for expected ChatUiState. Last state=${viewModel.uiState.value}")
    }

    private suspend fun awaitPreferences(
        harness: ChatViewModelHarness,
        predicate: (AppPreferences) -> Boolean,
    ): AppPreferences {
        repeat(60) {
            shadowOf(Looper.getMainLooper()).idle()
            val preferences = harness.preferencesRepository.snapshot()
            if (predicate(preferences)) {
                return preferences
            }
            delay(50)
        }
        throw AssertionError("Timed out waiting for expected AppPreferences. Last state=${harness.preferencesRepository.snapshot()}")
    }

    private fun packEntity(
        id: String,
        localPath: String,
        fileName: String,
    ): PackEntity = PackEntity(
        id = id,
        title = "Chat Pack",
        fileName = fileName,
        category = PackCategory.Llm.name,
        status = PackStatus.Installed.name,
        sizeBytes = 4_096L,
        source = PackSource.PackageStore.name,
        description = "Local chat model",
        formatSpec = "GGUF",
        hardwareFit = "Android",
        tags = "Chat",
        localPath = localPath,
    )

    private fun writeMinimalGguf(file: File) {
        DataOutputStream(file.outputStream()).use { output ->
            output.write(byteArrayOf(0x47, 0x47, 0x55, 0x46))
            output.writeInt(Integer.reverseBytes(3))
            output.writeLong(java.lang.Long.reverseBytes(0L))
            output.writeLong(java.lang.Long.reverseBytes(0L))
        }
    }
}

private data class ChatViewModelHarness(
    val attachmentsRepository: SharedContextAttachmentRepository,
    val llamaEngine: FakeLlamaEngine,
    val packsDao: FakePacksDao,
    val vaultDao: FakeVaultDao,
    val preferencesRepository: FakeAppPreferencesRepository,
    val createViewModel: () -> ChatViewModel,
)

private class FakeChatDao : ChatDao {
    private val sessions = MutableStateFlow<List<ChatSessionEntity>>(emptyList())
    private val messages = MutableStateFlow<List<ChatMessageEntity>>(emptyList())
    private var nextSessionId = 1L
    private var nextMessageId = 1L

    override suspend fun insertSession(session: ChatSessionEntity): Long {
        val resolved = session.copy(id = nextSessionId++)
        sessions.value = listOf(resolved) + sessions.value
        return resolved.id
    }

    override suspend fun insertMessage(message: ChatMessageEntity): Long {
        val resolved = message.copy(id = nextMessageId++)
        messages.value = messages.value + resolved
        return resolved.id
    }

    override fun observeMessages(sessionId: Long): Flow<List<ChatMessageEntity>> =
        messages.map { current ->
            current.filter { it.sessionId == sessionId }
                .sortedWith(compareBy(ChatMessageEntity::timestamp, ChatMessageEntity::id))
        }

    override suspend fun getMessages(sessionId: Long): List<ChatMessageEntity> =
        messages.value.filter { it.sessionId == sessionId }
            .sortedWith(compareBy(ChatMessageEntity::timestamp, ChatMessageEntity::id))

    override suspend fun latestSession(): ChatSessionEntity? =
        sessions.value.maxByOrNull(ChatSessionEntity::updatedAt)

    override fun observeSessions(): Flow<List<ChatSessionListRow>> = combineSessionRows()

    override suspend fun getSession(sessionId: Long): ChatSessionEntity? =
        sessions.value.firstOrNull { it.id == sessionId }

    override suspend fun updateSessionTitle(sessionId: Long, title: String) {
        sessions.value = sessions.value.map { session ->
            if (session.id == sessionId) session.copy(title = title) else session
        }
    }

    override suspend fun touchSession(sessionId: Long, updatedAt: Long) {
        sessions.value = sessions.value.map { session ->
            if (session.id == sessionId) session.copy(updatedAt = updatedAt) else session
        }
    }

    override suspend fun clearSessionMessages(sessionId: Long) {
        messages.value = messages.value.filterNot { it.sessionId == sessionId }
    }

    override suspend fun deleteMessagesFrom(sessionId: Long, fromMessageId: Long) {
        messages.value = messages.value.filterNot { it.sessionId == sessionId && it.id >= fromMessageId }
    }

    override suspend fun deleteSession(sessionId: Long) {
        sessions.value = sessions.value.filterNot { it.id == sessionId }
        messages.value = messages.value.filterNot { it.sessionId == sessionId }
    }

    private fun combineSessionRows(): Flow<List<ChatSessionListRow>> = sessions.map { currentSessions ->
        currentSessions.sortedByDescending(ChatSessionEntity::updatedAt).map { session ->
            val sessionMessages = messages.value
                .filter { it.sessionId == session.id }
                .sortedWith(compareByDescending<ChatMessageEntity> { it.timestamp }.thenByDescending { it.id })
            val latestMessage = sessionMessages.firstOrNull()
            ChatSessionListRow(
                id = session.id,
                title = session.title,
                createdAt = session.createdAt,
                updatedAt = session.updatedAt,
                lastMessagePreview = latestMessage?.content.orEmpty(),
                lastMessageTimestamp = latestMessage?.timestamp,
                messageCount = sessionMessages.size,
            )
        }
    }
}

private class FakeAgentsDao : AgentsDao {
    private val agents = MutableStateFlow<List<AgentEntity>>(emptyList())

    override suspend fun upsert(agent: AgentEntity) {
        agents.value = agents.value.filterNot { it.id == agent.id } + agent
    }

    override fun observeAll(): Flow<List<AgentEntity>> = agents.map { current -> current.sortedBy(AgentEntity::createdAt) }

    override fun observeActive(): Flow<AgentEntity?> = agents.map { current -> current.firstOrNull(AgentEntity::isActive) }

    override suspend fun getById(id: String): AgentEntity? = agents.value.firstOrNull { it.id == id }

    override suspend fun count(): Int = agents.value.size

    override suspend fun deleteById(id: String) {
        agents.value = agents.value.filterNot { it.id == id }
    }

    override suspend fun deleteByPackId(packId: String) {
        agents.value = agents.value.filterNot { it.packId == packId }
    }

    override suspend fun clearActive() {
        agents.value = agents.value.map { it.copy(isActive = false) }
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

private class FakeVaultDao : VaultDao {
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

private class FakeAppPreferencesRepository(
    initial: AppPreferences = AppPreferences(),
) : AppPreferencesRepository {
    private val preferences = MutableStateFlow(initial)

    fun snapshot(): AppPreferences = preferences.value

    override fun observePreferences(): Flow<AppPreferences> = preferences

    override suspend fun setOnboardingComplete(complete: Boolean) {
        preferences.value = preferences.value.copy(onboardingComplete = complete)
    }

    override suspend fun setLastChatMode(mode: String) {
        preferences.value = preferences.value.copy(lastChatMode = mode)
    }

    override suspend fun setLocationContextEnabled(enabled: Boolean) {
        preferences.value = preferences.value.copy(locationContextEnabled = enabled)
    }

    override suspend fun setRetrievalContextEnabled(enabled: Boolean) {
        preferences.value = preferences.value.copy(retrievalContextEnabled = enabled)
    }

    override suspend fun consumeLegacyAgentConfiguration(): LegacyAgentConfiguration? = null

    override suspend fun setSelectedVisionSupportPackId(packId: String) {
        preferences.value = preferences.value.copy(selectedVisionSupportPackId = packId)
    }

    override suspend fun setSelectedMapPackId(packId: String) {
        preferences.value = preferences.value.copy(selectedMapPackId = packId)
    }

    override suspend fun setPlantIdEnabled(enabled: Boolean) {
        preferences.value = preferences.value.copy(plantIdEnabled = enabled)
    }

    override suspend fun setPlantIdToolEnabled(enabled: Boolean) {
        preferences.value = preferences.value.copy(plantIdToolEnabled = enabled)
    }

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

    override suspend fun setActiveNavigationTargetId(locationId: Long?) {
        preferences.value = preferences.value.copy(activeNavigationTargetId = locationId)
    }

    override suspend fun setBacktrackEnabled(enabled: Boolean) {
        preferences.value = preferences.value.copy(backtrackEnabled = enabled)
    }

    override suspend fun setSavedMapViewport(viewport: SavedMapViewport?) {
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

private class FakeLlamaEngine : LlamaEngine {
    var failureMessage: String? = null
    var tokens: List<String> = listOf("READY")
    var stallAfterTokens: Boolean = false
    val requests = mutableListOf<PromptRequest>()

    override fun generate(request: PromptRequest): Flow<String> = flow {
        requests += request
        failureMessage?.let { message ->
            throw IllegalStateException(message)
        }
        for (token in tokens) {
            emit(token)
        }
        if (stallAfterTokens) {
            awaitCancellation()
        }
    }

    override fun cancelGeneration() = Unit
}

private class FakeVisionAnalyzer : VisionAnalyzer {
    override suspend fun analyze(
        subject: String,
        imagePath: String?,
    ): VisionAnalysis = VisionAnalysis(
        caption = subject,
        objects = emptyList(),
        extractedText = null,
    )
}

private class FakePlantRecognitionService : PlantRecognitionService {
    override suspend fun identify(
        imagePath: String,
        installedBundle: PlantInstalledAssetBundle,
    ): PlantRecognitionResult = PlantRecognitionResult(
        classifierVersion = "test",
        imageHash = "hash",
        topCandidate = PlantCandidate(
            label = "plant",
            displayName = "Plant",
            confidence = 0.9f,
        ),
        confidenceBand = PlantConfidenceBand.High,
        topCandidates = listOf(
            PlantCandidate(
                label = "plant",
                displayName = "Plant",
                confidence = 0.9f,
            ),
        ),
        classifierNotes = "Test result",
    )
}
