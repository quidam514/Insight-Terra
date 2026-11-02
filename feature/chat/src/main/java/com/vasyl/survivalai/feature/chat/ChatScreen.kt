@file:Suppress("LongMethod", "CyclomaticComplexMethod", "MaxLineLength")

package com.vasyl.survivalai.feature.chat

import android.graphics.BitmapFactory
import android.graphics.Bitmap
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vasyl.survivalai.core.common.model.AgentSummary
import com.vasyl.survivalai.core.common.model.ChatMessageType
import com.vasyl.survivalai.core.common.model.ChatMode
import com.vasyl.survivalai.core.common.model.DraftChatAttachment
import com.vasyl.survivalai.core.common.model.HardwareProfile
import com.vasyl.survivalai.core.common.model.LocalImageAttachment
import com.vasyl.survivalai.core.common.model.LlmRuntimeSettings
import com.vasyl.survivalai.core.common.model.PlantAssetInstallState
import com.vasyl.survivalai.core.common.model.PlantAssetStatus
import com.vasyl.survivalai.core.common.model.PlantAssetsRequiredCardData
import com.vasyl.survivalai.core.common.model.PlantConfidenceBand
import com.vasyl.survivalai.core.common.model.PlantIdentificationCardData
import com.vasyl.survivalai.core.common.model.PlantWarningBadge
import com.vasyl.survivalai.core.common.model.SharedContextAttachment
import com.vasyl.survivalai.core.common.model.SharedContextAttachmentType
import com.vasyl.survivalai.core.common.model.toReadableSize
import com.vasyl.survivalai.core.data.plant.PlantIdAssetManager
import com.vasyl.survivalai.core.data.preferences.AppPreferences
import com.vasyl.survivalai.core.data.preferences.AppPreferencesRepository
import com.vasyl.survivalai.core.data.repository.AgentRepository
import com.vasyl.survivalai.core.data.repository.ChatEntryAction
import com.vasyl.survivalai.core.data.repository.ChatEntryRequestRepository
import com.vasyl.survivalai.core.data.repository.ChatMessage
import com.vasyl.survivalai.core.data.repository.ChatRepository
import com.vasyl.survivalai.core.data.repository.ChatSessionHistoryItem
import com.vasyl.survivalai.core.data.repository.DEFAULT_CHAT_SESSION_TITLE_PREFIX
import com.vasyl.survivalai.core.data.repository.isDefaultChatSessionTitle
import com.vasyl.survivalai.core.data.repository.SharedContextAttachmentRepository
import com.vasyl.survivalai.core.data.repository.VaultRepository
import com.vasyl.survivalai.core.data.repository.toChatMessageMetadataJson
import com.vasyl.survivalai.core.data.repository.toMetadataJson
import com.vasyl.survivalai.core.llm.LlamaEngine
import com.vasyl.survivalai.core.llm.ModelPreflightReport
import com.vasyl.survivalai.core.llm.ModelPreflightService
import com.vasyl.survivalai.core.llm.ModelPreflightStatus
import com.vasyl.survivalai.core.llm.PromptTemplateLayer
import com.vasyl.survivalai.core.llm.PromptRequest
import com.vasyl.survivalai.core.storage.DeviceCapabilityAnalyzer
import com.vasyl.survivalai.core.storage.StorageManager
import com.vasyl.survivalai.core.ui.components.buttons.PrimaryButton
import com.vasyl.survivalai.core.ui.components.cards.FeatureCard
import com.vasyl.survivalai.core.ui.components.PulsingStatusDot
import com.vasyl.survivalai.core.ui.components.ShimmerOverlay
import com.vasyl.survivalai.core.ui.components.TerraScreenBackground
import com.vasyl.survivalai.core.ui.components.terraAccentTealBrush
import com.vasyl.survivalai.core.ui.theme.DmMonoFamily
import com.vasyl.survivalai.core.ui.theme.LocalSpacing
import com.vasyl.survivalai.core.ui.theme.OutfitFamily
import com.vasyl.survivalai.core.ui.theme.TerraAccentDim
import com.vasyl.survivalai.core.ui.theme.TerraAccentRing
import com.vasyl.survivalai.core.ui.theme.TerraBase
import com.vasyl.survivalai.core.ui.theme.TerraBorder
import com.vasyl.survivalai.core.ui.theme.TerraDangerDim
import com.vasyl.survivalai.core.ui.theme.TerraDangerRing
import com.vasyl.survivalai.core.ui.theme.TerraOnAccent
import com.vasyl.survivalai.core.ui.theme.TerraSurface
import com.vasyl.survivalai.core.ui.theme.TerraSurface2
import com.vasyl.survivalai.core.ui.theme.TerraTextMuted
import com.vasyl.survivalai.core.ui.theme.TerraTextPrimary
import com.vasyl.survivalai.core.ui.theme.TerraTextSecondary
import com.vasyl.survivalai.core.vision.VisionAnalyzer
import com.vasyl.survivalai.feature.chat.plant.PlantChatOrchestrator
import com.vasyl.survivalai.feature.chat.plant.PlantToolPreparation
import com.vasyl.survivalai.feature.maps.LocationContextProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

const val chatRoute = "chat"
internal const val chatComposerTag = "chat_composer"
internal const val chatComposerAttachButtonTag = "chat_composer_attach"
internal const val chatComposerInputTag = "chat_composer_input"
internal const val chatComposerSendButtonTag = "chat_composer_send"

enum class ChatEngineState {
    Unavailable,
    Unknown,
    Checking,
    MissingModel,
    Downloading,
    Installing,
    Loading,
    Ready,
    Generating,
    Failed,
    Incompatible,
    Cancelled,
}

data class ChatMessageUi(
    val id: Long,
    val role: String,
    val content: String,
    val messageType: ChatMessageType,
    val timestamp: Long,
    val draftAttachments: List<DraftChatAttachment> = emptyList(),
    val plantIdentificationCard: PlantIdentificationCardData? = null,
    val plantAssetsRequiredCard: PlantAssetsRequiredCardData? = null,
)

data class ChatAttachmentUi(
    val id: String,
    val name: String,
    val typeLabel: String,
    val contextSummary: String,
    val localPath: String,
    val promptSummary: String = "",
    val visionAnalysis: com.vasyl.survivalai.core.common.model.VisionAnalysis? = null,
)

data class ChatUiState(
    val currentSessionId: Long? = null,
    val messages: List<ChatMessageUi> = emptyList(),
    val currentSessionTitle: String = "",
    val sessions: List<ChatSessionHistoryItem> = emptyList(),
    val agents: List<AgentSummary> = emptyList(),
    val activeAgentId: String? = null,
    val activeAgentName: String = "",
    val activeAgentPack: String = "",
    val engineState: ChatEngineState = ChatEngineState.Unknown,
    val activeAgentReady: Boolean = false,
    val activeAgentStatus: String = "No AI model selected.",
    val activeSupportModel: String = "",
    val activePromptProfile: String = "",
    val activeModelContextWindowTokens: Long? = null,
    val activeMaxOutputTokens: Int = LlmRuntimeSettings().maxOutputTokens,
    val activeUsesEmbeddedChatTemplate: Boolean = false,
    val activeChatTemplateSource: String = "",
    val input: String = "",
    val streamingResponse: String = "",
    val isGenerating: Boolean = false,
    val attachments: List<ChatAttachmentUi> = emptyList(),
    val plantToolEnabled: Boolean = false,
    val plantAssetStatus: PlantAssetStatus = PlantAssetStatus(
        enabled = false,
        toolEnabled = false,
        installState = PlantAssetInstallState.NotInstalled,
        assetVersion = "",
        checksum = "",
        sourceChannel = "",
        installedAt = null,
        lastVerifiedAt = null,
    ),
    val plantInstallProgress: Float = 0f,
    val plantInstallLabel: String? = null,
    val sendBlockedReason: String? = null,
    val pendingEntryAction: ChatEntryAction? = null,
    val message: String? = null,
)

@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val agentRepository: AgentRepository,
    private val chatRepository: ChatRepository,
    private val vaultRepository: VaultRepository,
    private val llamaEngine: LlamaEngine,
    private val modelPreflightService: ModelPreflightService,
    private val promptTemplateLayer: PromptTemplateLayer,
    private val storageManager: StorageManager,
    private val deviceCapabilityAnalyzer: DeviceCapabilityAnalyzer,
    private val preferencesRepository: AppPreferencesRepository,
    private val locationContextProvider: LocationContextProvider,
    private val visionAnalyzer: VisionAnalyzer,
    private val sharedContextAttachmentRepository: SharedContextAttachmentRepository,
    private val plantIdAssetManager: PlantIdAssetManager,
    private val plantChatOrchestrator: PlantChatOrchestrator,
    private val chatEntryRequestRepository: ChatEntryRequestRepository,
) : ViewModel() {
    private val sessionId = MutableStateFlow<Long?>(null)
    private val hardwareProfile by lazy(LazyThreadSafetyMode.NONE) {
        runCatching { deviceCapabilityAnalyzer.analyze() }.getOrNull()
    }
    private val currentSessionTitle = MutableStateFlow("")
    private val input = MutableStateFlow("")
    private val mode = MutableStateFlow(ChatMode.Auto)
    private val streaming = MutableStateFlow("")
    private val attachments = MutableStateFlow<List<ChatAttachmentUi>>(emptyList())
    private val plantInstallProgress = MutableStateFlow(0f)
    private val plantInstallLabel = MutableStateFlow<String?>(null)
    private val statusMessage = MutableStateFlow<String?>(null)
    private val isGenerating = MutableStateFlow(false)
    private var pendingPlantRequest: PendingPlantRequest? = null
    private var generationJob: Job? = null

    private data class BaseFormState(
        val input: String,
        val mode: ChatMode,
        val streaming: String,
        val attachments: List<ChatAttachmentUi>,
        val statusMessage: String?,
    )

    private val baseFormState = combine(
        input,
        mode,
        streaming,
        attachments,
        statusMessage,
    ) { input, mode, streaming, attachments, statusMessage ->
        BaseFormState(
            input = input,
            mode = mode,
            streaming = streaming,
            attachments = attachments,
            statusMessage = statusMessage,
        )
    }

    private val formState = combine(
        baseFormState,
        plantInstallProgress,
        plantInstallLabel,
    ) { baseFormState, plantInstallProgress, plantInstallLabel ->
        ChatFormState(
            input = baseFormState.input,
            mode = baseFormState.mode,
            streaming = baseFormState.streaming,
            attachments = baseFormState.attachments,
            plantInstallProgress = plantInstallProgress,
            plantInstallLabel = plantInstallLabel,
            statusMessage = baseFormState.statusMessage,
        )
    }

    private val messages = sessionId.filterNotNull()
        .flatMapLatest(chatRepository::observeMessages)
        .map { entities ->
            entities.map {
                ChatMessageUi(
                    id = it.id,
                    role = it.role,
                    content = it.content,
                    messageType = it.messageType,
                    timestamp = it.timestamp,
                    draftAttachments = it.draftAttachments,
                    plantIdentificationCard = it.plantIdentificationCard,
                    plantAssetsRequiredCard = it.plantAssetsRequiredCard,
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private data class BaseUiState(
        val currentSessionId: Long?,
        val messages: List<ChatMessageUi>,
        val currentSessionTitle: String,
        val sessions: List<ChatSessionHistoryItem>,
        val agents: List<AgentSummary>,
        val activeAgent: AgentSummary?,
        val formState: ChatFormState,
        val sharedAttachments: List<SharedContextAttachment>,
        val preferences: AppPreferences,
    )

    private data class SessionDisplayState(
        val messages: List<ChatMessageUi>,
        val currentSessionTitle: String,
    )

    private data class CatalogState(
        val sessions: List<ChatSessionHistoryItem>,
        val agents: List<AgentSummary>,
        val activeAgent: AgentSummary?,
        val formState: ChatFormState,
        val sharedAttachments: List<SharedContextAttachment>,
        val preferences: AppPreferences,
    )

    private val sessionDisplayState = combine(
        messages,
        currentSessionTitle,
    ) { messages, currentSessionTitle ->
        SessionDisplayState(
            messages = messages,
            currentSessionTitle = currentSessionTitle,
        )
    }

    private val catalogIdentityState = combine(
        chatRepository.observeSessions(),
        agentRepository.observeAgents(),
        agentRepository.observeActiveAgent(),
    ) { sessions, agents, activeAgent ->
        Triple(sessions, agents, activeAgent)
    }

    private val catalogState = combine(
        catalogIdentityState,
        formState,
        sharedContextAttachmentRepository.observePendingAttachments(),
        preferencesRepository.observePreferences(),
    ) { catalogIdentityState, formState, sharedAttachments, preferences ->
        CatalogState(
            sessions = catalogIdentityState.first,
            agents = catalogIdentityState.second,
            activeAgent = catalogIdentityState.third,
            formState = formState,
            sharedAttachments = sharedAttachments,
            preferences = preferences,
        )
    }

    private val baseUiState = combine(
        sessionId,
        sessionDisplayState,
        catalogState,
    ) { sessionId, sessionDisplayState, catalogState ->
        BaseUiState(
            currentSessionId = sessionId,
            messages = sessionDisplayState.messages,
            currentSessionTitle = sessionDisplayState.currentSessionTitle,
            sessions = catalogState.sessions,
            agents = catalogState.agents,
            activeAgent = catalogState.activeAgent,
            formState = catalogState.formState,
            sharedAttachments = catalogState.sharedAttachments,
            preferences = catalogState.preferences,
        )
    }

    private data class ActiveAgentStatusState(
        val hasActiveAgent: Boolean,
        val state: ChatEngineState,
        val message: String,
        val report: ModelPreflightReport? = null,
        val isChecking: Boolean = false,
    ) {
        val ready: Boolean
            get() = state == ChatEngineState.Ready
    }

    private val activeAgentStatus = agentRepository.observeActiveAgent()
        .transformLatest { activeAgent ->
            if (activeAgent == null) {
                emit(
                    ActiveAgentStatusState(
                        hasActiveAgent = false,
                        state = resolveChatEngineState(
                            hasActiveAgent = false,
                            isChecking = false,
                            report = null,
                        ),
                        message = "No AI model selected. Open Settings to choose a local model.",
                        isChecking = false,
                    ),
                )
                return@transformLatest
            }

            emit(
                ActiveAgentStatusState(
                    hasActiveAgent = true,
                    state = resolveChatEngineState(
                        hasActiveAgent = true,
                        isChecking = true,
                        report = null,
                    ),
                    message = "Checking ${activeAgent.name}...",
                    isChecking = true,
                ),
            )
            val report = runCatching {
                modelPreflightService.inspect(
                    modelPath = activeAgent.packLocalPath,
                    modelFileName = activeAgent.packFileName,
                )
            }.getOrElse { throwable ->
                ModelPreflightReport(
                    status = ModelPreflightStatus.NativeLoadFailure,
                    summary = userVisibleChatFailureMessage(
                        throwable.message ?: "Local model readiness check failed.",
                    ),
                    modelFileName = activeAgent.packFileName,
                    modelPath = activeAgent.packLocalPath,
                )
            }
            emit(
                ActiveAgentStatusState(
                    hasActiveAgent = true,
                    state = resolveChatEngineState(
                        hasActiveAgent = true,
                        isChecking = false,
                        report = report,
                    ),
                    message = report.summary,
                    report = report,
                    isChecking = false,
                ),
            )
        }

    val uiState: StateFlow<ChatUiState> = combine(
        baseUiState,
        activeAgentStatus,
        isGenerating,
        plantIdAssetManager.observeStatus(),
        chatEntryRequestRepository.observePendingAction(),
    ) { baseUiState, activeAgentStatus, isGenerating, plantAssetStatus, pendingEntryAction ->
        val activeAgent = baseUiState.activeAgent
        val supportModel = activeAgent?.let { agent ->
            agent.supportModelFileName.ifBlank { agent.supportModelName }
        }.orEmpty()
        val effectiveAttachments = buildPendingChatAttachments(
            localAttachments = baseUiState.formState.attachments,
            sharedAttachments = baseUiState.sharedAttachments,
        )
        val activeChatTemplateSource = resolveChatTemplateSource(
            runtimeSettings = baseUiState.preferences.llmRuntime,
            report = activeAgentStatus.report,
        )
        ChatUiState(
            currentSessionId = baseUiState.currentSessionId,
            messages = baseUiState.messages,
            currentSessionTitle = baseUiState.currentSessionTitle,
            sessions = baseUiState.sessions,
            agents = baseUiState.agents,
            activeAgentId = activeAgent?.id,
            activeAgentName = activeAgent?.name.orEmpty(),
            activeAgentPack = activeAgent?.packFileName.orEmpty(),
            engineState = if (isGenerating) ChatEngineState.Generating else activeAgentStatus.state,
            activeAgentReady = activeAgentStatus.ready,
            activeAgentStatus = activeAgentStatus.message,
            activeSupportModel = supportModel,
            activePromptProfile = activeAgentStatus.report?.profile?.label.orEmpty(),
            activeModelContextWindowTokens = resolveEffectiveModelContextSize(
                modelContextSize = activeAgentStatus.report?.metadata?.contextSize,
                runtimeSettings = baseUiState.preferences.llmRuntime,
            ),
            activeMaxOutputTokens = baseUiState.preferences.llmRuntime.maxOutputTokens,
            activeUsesEmbeddedChatTemplate = activeChatTemplateSource == CHAT_TEMPLATE_SOURCE_EMBEDDED,
            activeChatTemplateSource = activeChatTemplateSource,
            input = baseUiState.formState.input,
            streamingResponse = baseUiState.formState.streaming,
            isGenerating = isGenerating,
            attachments = effectiveAttachments,
            plantToolEnabled = plantAssetStatus.toolEnabled,
            plantAssetStatus = plantAssetStatus,
            plantInstallProgress = baseUiState.formState.plantInstallProgress,
            plantInstallLabel = baseUiState.formState.plantInstallLabel,
            sendBlockedReason = resolveChatSendBlockedReason(
                hasActiveAgent = activeAgentStatus.hasActiveAgent,
                isChecking = activeAgentStatus.isChecking,
                report = activeAgentStatus.report,
            ),
            pendingEntryAction = pendingEntryAction,
            message = baseUiState.formState.statusMessage,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ChatUiState())

    init {
        viewModelScope.launch {
            agentRepository.seedDefaultAgent()
            val preferences = preferencesRepository.observePreferences().first()
            mode.value = preferences.lastChatMode.toChatModeOrDefault()
            restoreChatRecoveryState(preferences)
            loadSession(resolveRestoredSessionId(preferences.activeChatSessionId))
            startChatRecoveryPersistence()
        }
    }

    fun updateInput(value: String) {
        input.value = value
    }

    fun activateAgent(agentId: String) {
        viewModelScope.launch {
            agentRepository.setActiveAgent(agentId)
            statusMessage.value = "Active agent switched in chat."
        }
    }

    fun togglePlantTool() {
        viewModelScope.launch {
            val current = plantIdAssetManager.observeStatus().first()
            val nextEnabled = !current.toolEnabled
            preferencesRepository.setPlantIdEnabled(nextEnabled || current.enabled)
            preferencesRepository.setPlantIdToolEnabled(nextEnabled)
            statusMessage.value = when {
                nextEnabled && current.installState == PlantAssetInstallState.Ready ->
                    "Insight Plant ID is armed for the next image-based prompt."
                nextEnabled ->
                    "Insight Plant ID is armed, but offline assets still need to be installed."
                else -> "Insight Plant ID is disabled for chat."
            }
        }
    }

    fun installPlantIdAssets() {
        viewModelScope.launch {
            preferencesRepository.setPlantIdEnabled(true)
            plantInstallProgress.value = 0f
            plantInstallLabel.value = "Preparing Insight Plant ID offline assets."
            statusMessage.value = null
            val installMessage = plantIdAssetManager.installBundledAssets { progress, label ->
                plantInstallProgress.value = progress
                plantInstallLabel.value = label
            }
            if (installMessage.isNotBlank()) {
                statusMessage.value = installMessage
                plantInstallLabel.value = "Insight Plant ID asset install failed."
                return@launch
            }
            plantInstallProgress.value = 1f
            statusMessage.value = "Insight Plant ID offline assets are installed and ready."
            resumePendingPlantRequestIfPresent()
            plantInstallLabel.value = null
        }
    }

    fun attachImages(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val newAttachments = mutableListOf<ChatAttachmentUi>()
            uris.forEach { uri ->
                buildImageAttachment(uri)?.let(newAttachments::add)
            }
            if (newAttachments.isEmpty()) {
                statusMessage.value = "No image attachments were prepared."
                return@launch
            }
            attachments.update { current -> current + newAttachments }
            statusMessage.value = "${newAttachments.size} image attachment(s) saved to Uploads/Pictures."
        }
    }

    fun attachFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val newAttachments = mutableListOf<ChatAttachmentUi>()
            uris.forEach { uri ->
                buildFileAttachment(uri)?.let(newAttachments::add)
            }
            if (newAttachments.isEmpty()) {
                statusMessage.value = "No file attachments were prepared."
                return@launch
            }
            attachments.update { current -> current + newAttachments }
            statusMessage.value = "${newAttachments.size} file attachment(s) saved to Uploads/Documents and indexed for RAG when text is available."
        }
    }

    fun attachCapturedImage(bitmap: Bitmap?) {
        if (bitmap == null) {
            statusMessage.value = "Camera capture returned no image."
            return
        }
        viewModelScope.launch {
            val newAttachment = buildCapturedImageAttachment(bitmap)
            if (newAttachment == null) {
                statusMessage.value = "Unable to prepare the captured image."
                return@launch
            }
            attachments.update { current -> current + newAttachment }
            statusMessage.value = "Captured image saved to Uploads/Pictures."
        }
    }

    fun clearAttachments() {
        attachments.value = emptyList()
        sharedContextAttachmentRepository.clearPendingAttachments()
    }

    fun removeAttachment(attachmentId: String) {
        val removedLocalAttachment = attachments.value.any { it.id == attachmentId }
        attachments.update { current -> current.filterNot { it.id == attachmentId } }
        if (!removedLocalAttachment) {
            sharedContextAttachmentRepository.removePendingAttachment(attachmentId)
        }
        statusMessage.value = "Attachment removed from the uplink buffer."
    }

    fun dismissMessage() {
        statusMessage.value = null
    }

    fun seedComposerWithMessage(content: String) {
        input.value = content
        statusMessage.value = "Message moved into the composer."
    }

    fun consumePendingEntryAction() {
        chatEntryRequestRepository.clear()
    }

    fun stopGeneration() {
        stopActiveGeneration()
    }

    fun startNewSession() {
        viewModelScope.launch {
            stopActiveGenerationAndAwait()
            val createdSessionId = chatRepository.createSession()
            resetTransientState()
            statusMessage.value = "Started a new chat."
            loadSession(createdSessionId)
        }
    }

    fun openSession(sessionId: Long) {
        viewModelScope.launch {
            if (this@ChatViewModel.sessionId.value == sessionId) {
                statusMessage.value = "Already viewing this session."
                return@launch
            }
            stopActiveGenerationAndAwait()
            resetTransientState()
            loadSession(sessionId)
            statusMessage.value = "Session opened."
        }
    }

    fun clearCurrentSession() {
        val currentSession = sessionId.value ?: return
        viewModelScope.launch {
            stopActiveGenerationAndAwait()
            chatRepository.clearSession(currentSession)
            resetTransientState()
            statusMessage.value = "Current session cleared."
            loadSession(currentSession)
        }
    }

    fun deleteSession(sessionId: Long) {
        viewModelScope.launch {
            val deletingCurrent = this@ChatViewModel.sessionId.value == sessionId
            if (deletingCurrent) {
                stopActiveGenerationAndAwait()
            }
            chatRepository.deleteSession(sessionId)
            if (deletingCurrent) {
                val replacementSessionId = chatRepository.observeSessions()
                    .first()
                    .firstOrNull()
                    ?.id
                    ?: chatRepository.createSession()
                resetTransientState()
                loadSession(replacementSessionId)
            }
            statusMessage.value = "Session removed."
        }
    }

    fun renameSession(sessionId: Long, title: String) {
        val normalizedTitle = title.trim().replace(Regex("\\s+"), " ").take(64)
        if (normalizedTitle.isBlank()) {
            statusMessage.value = "Enter a session title before saving."
            return
        }
        viewModelScope.launch {
            chatRepository.renameSession(sessionId, normalizedTitle)
            if (this@ChatViewModel.sessionId.value == sessionId) {
                currentSessionTitle.value = normalizedTitle
            }
            statusMessage.value = "Session renamed."
        }
    }

    fun editMessage(messageId: Long) {
        viewModelScope.launch {
            val currentSession = sessionId.value ?: return@launch
            stopActiveGenerationAndAwait()
            val sessionMessages = chatRepository.getMessages(currentSession)
            val editTarget = resolveEditablePromptTarget(
                messages = sessionMessages.map(::toActionCandidate),
                selectedMessageId = messageId,
            )
            if (editTarget == null) {
                statusMessage.value = "Edit is only available for user turns that can be restored."
                return@launch
            }
            val restoredAttachments = resolveRestorableActionAttachments(editTarget) ?: run {
                statusMessage.value = "Some original attachments are no longer available for editing."
                return@launch
            }
            chatRepository.deleteMessagesFrom(currentSession, editTarget.sourceMessageId)
            resetTransientState()
            restorePendingAttachments(restoredAttachments)
            input.value = editTarget.prompt
            statusMessage.value = if (restoredAttachments.isEmpty()) {
                "Prompt restored for editing."
            } else {
                "Prompt and attachments restored for editing."
            }
        }
    }

    fun retryMessage(messageId: Long) {
        viewModelScope.launch {
            val currentSession = sessionId.value ?: return@launch
            stopActiveGenerationAndAwait()
            val sessionMessages = chatRepository.getMessages(currentSession)
            val retryTarget = resolveRetryPromptTarget(
                messages = sessionMessages.map(::toActionCandidate),
                selectedMessageId = messageId,
            )
            if (retryTarget == null) {
                statusMessage.value = "Retry is only available for turns that can be restored."
                return@launch
            }
            val restoredAttachments = resolveRestorableActionAttachments(retryTarget) ?: run {
                statusMessage.value = "Some original attachments are no longer available for retry."
                return@launch
            }
            chatRepository.deleteMessagesFrom(currentSession, retryTarget.sourceMessageId)
            resetTransientState()
            submitMessage(
                prompt = retryTarget.prompt,
                pendingAttachments = restoredAttachments,
                restoreInputOnFailure = true,
            )
        }
    }

    fun deleteFromMessage(messageId: Long) {
        viewModelScope.launch {
            val currentSession = sessionId.value ?: return@launch
            stopActiveGenerationAndAwait()
            val sessionMessages = chatRepository.getMessages(currentSession)
            if (sessionMessages.none { it.id == messageId }) {
                statusMessage.value = "This message is no longer available."
                return@launch
            }
            chatRepository.deleteMessagesFrom(currentSession, messageId)
            resetTransientState()
            statusMessage.value = "Removed this turn and everything after it."
        }
    }

    @Suppress("TooGenericExceptionCaught") // Surface storage and Android share-handler failures in the UI.
    fun exportCurrentSession() {
        val currentSession = sessionId.value ?: return
        viewModelScope.launch {
            statusMessage.value = "Preparing transcript export."
            val session = chatRepository.getSessionSummary(currentSession)
            if (session == null) {
                statusMessage.value = "No active chat session is available to export."
                return@launch
            }
            try {
                val exportFile = withContext(Dispatchers.IO) {
                    val fileName = buildChatExportFileName(session)
                    val exportFile = File(storageManager.chatExportsDirectory(), fileName)
                    val transcript = buildChatTranscriptExport(
                        session = session,
                        messages = chatRepository.getMessages(currentSession),
                    )
                    exportFile.writeText(transcript)
                    exportFile
                }
                shareChatTranscript(context, exportFile)
                statusMessage.value = "Transcript ready to share or save."
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                android.util.Log.e("ChatExport", "Transcript export failed.", error)
                statusMessage.value = "Transcript export failed. Check available storage and try again."
            }
        }
    }

    fun sendMessage() {
        val sendRequest = resolveChatSendRequest(
            isGenerationActive = generationJob?.isActive == true,
            input = input.value,
            localAttachments = attachments.value,
            sharedAttachments = sharedContextAttachmentRepository.observePendingAttachments().value,
            currentSessionId = sessionId.value,
        ) ?: return

        submitMessage(
            prompt = sendRequest.prompt,
            pendingAttachments = sendRequest.pendingAttachments,
            restoreInputOnFailure = true,
            currentSessionOverride = sendRequest.currentSessionId,
        )
    }

    private fun submitMessage(
        prompt: String,
        pendingAttachments: List<ChatAttachmentUi>,
        restoreInputOnFailure: Boolean,
        currentSessionOverride: Long? = null,
    ) {
        if (generationJob?.isActive == true) return
        val currentSession = currentSessionOverride ?: sessionId.value ?: return
        input.value = ""
        generationJob = viewModelScope.launch {
            isGenerating.value = true
            streaming.value = ""
            statusMessage.value = null
            var userMessageId: Long? = null
            try {
                val activeAgent = agentRepository.observeActiveAgent().first()
                if (activeAgent == null) {
                    applyChatSendFailure(
                        prompt = prompt.takeIf { restoreInputOnFailure }.orEmpty(),
                        pendingAttachments = pendingAttachments.takeIf { restoreInputOnFailure }.orEmpty(),
                        failureMessage = "No AI model selected. Open Settings to choose a local model.",
                    )
                    return@launch
                }
                val modelPreflight = modelPreflightService.inspect(
                    modelPath = activeAgent.packLocalPath,
                    modelFileName = activeAgent.packFileName,
                )
                if (!modelPreflight.ready) {
                    applyChatSendFailure(
                        prompt = prompt.takeIf { restoreInputOnFailure }.orEmpty(),
                        pendingAttachments = pendingAttachments.takeIf { restoreInputOnFailure }.orEmpty(),
                        failureMessage = modelPreflight.summary,
                    )
                    return@launch
                }

                val messageBody = buildUserMessageBody(prompt, pendingAttachments)
                maybePromoteSessionTitle(currentSession, prompt, pendingAttachments)
                val userMessageMetadata = if (pendingAttachments.isNotEmpty()) {
                    pendingAttachments.map(::toDraftChatAttachment).toChatMessageMetadataJson()
                } else {
                    ""
                }
                userMessageId = chatRepository.appendMessage(
                    sessionId = currentSession,
                    role = "user",
                    content = messageBody,
                    metadataJson = userMessageMetadata,
                )
                val currentPlantStatus = plantIdAssetManager.observeStatus().first()
                val localImageAttachments = pendingAttachments
                    .filter { it.typeLabel == "Image" && it.localPath.isNotBlank() }
                    .map {
                        LocalImageAttachment(
                            id = it.id,
                            name = it.name,
                            localPath = it.localPath,
                            contextSummary = it.contextSummary,
                            visionAnalysis = it.visionAnalysis,
                        )
                    }
                val plantPreparation = plantChatOrchestrator.prepare(
                    sessionId = currentSession,
                    userMessageId = userMessageId,
                    prompt = prompt,
                    imageAttachments = localImageAttachments,
                    plantToolEnabled = currentPlantStatus.toolEnabled,
                )
                val plantMemoryBlock = when (plantPreparation) {
                    PlantToolPreparation.NotApplicable -> ""
                    is PlantToolPreparation.MemoryOnly -> plantPreparation.memoryBlock
                    is PlantToolPreparation.AssetsRequired -> {
                        pendingPlantRequest = PendingPlantRequest(
                            sessionId = currentSession,
                            userMessageId = userMessageId,
                            prompt = prompt,
                            imageAttachments = localImageAttachments,
                        )
                        chatRepository.appendMessage(
                            sessionId = currentSession,
                            role = "tool",
                            content = "Insight Plant ID offline assets required.",
                            messageType = ChatMessageType.PlantAssetsRequired,
                            metadataJson = plantPreparation.cardData.toMetadataJson(),
                        )
                        chatRepository.appendMessage(currentSession, "assistant", plantPreparation.assistantMessage)
                        attachments.value = emptyList()
                        sharedContextAttachmentRepository.clearPendingAttachments()
                        statusMessage.value = "Insight Plant ID offline assets are required before this scan can run."
                        return@launch
                    }
                    is PlantToolPreparation.Recognized -> {
                        chatRepository.appendMessage(
                            sessionId = currentSession,
                            role = "tool",
                            content = "Plant identification completed.",
                            messageType = ChatMessageType.PlantIdentificationCard,
                            metadataJson = plantPreparation.cardData.toMetadataJson(),
                        )
                        plantPreparation.memoryBlock
                    }
                }

                val preferences = preferencesRepository.observePreferences().first()
                val runtimeSettings = preferences.llmRuntime
                val useNativeVision = shouldUseNativeVision(activeAgent, pendingAttachments)
                val runtimeModel = runCatching {
                    selectRuntimeModel(activeAgent, useNativeVision)
                }.getOrElse { error ->
                    statusMessage.value = error.message ?: "Vision model setup is incomplete."
                    return@launch
                }
                val promptAttachments = preparePromptAttachmentsForModel(
                    attachments = pendingAttachments,
                    useNativeVision = useNativeVision,
                )
                val resolvedLocationBlock = if (
                    shouldIncludeAutomaticLocationContext(
                        mode = mode.value,
                        locationContextEnabled = preferences.locationContextEnabled,
                        attachments = promptAttachments,
                    )
                ) {
                    locationContextProvider.buildLocationBlock()?.content.orEmpty()
                } else {
                    ""
                }
                val contextBudget = deriveChatContextBudget(
                    hardwareProfile = hardwareProfile,
                    modelContextSize = resolveEffectiveModelContextSize(
                        modelContextSize = modelPreflight.metadata?.contextSize,
                        runtimeSettings = runtimeSettings,
                    ),
                )
                val sessionMessages = chatRepository.getMessages(currentSession)
                val conversationExclusions = buildChatConversationExclusions(
                    messages = sessionMessages,
                    excludedMessageIds = setOf(userMessageId),
                    plantContextIncluded = plantMemoryBlock.isNotBlank(),
                )
                val conversationContext = buildChatConversationContext(
                    messages = sessionMessages,
                    excludedMessageIds = conversationExclusions,
                    maxMessages = contextBudget.maxMessages,
                    maxCharacters = contextBudget.maxCharacters,
                )
                val activeArtifact = resolveChatActiveArtifact(
                    prompt = prompt,
                    attachments = promptAttachments,
                    messages = sessionMessages,
                )
                val ragLookupPrompt = buildConversationAwareRagQuery(
                    prompt = prompt,
                    conversationContext = conversationContext,
                    activeArtifactSummary = activeArtifactSearchHint(activeArtifact),
                    maxContextCharacters = contextBudget.ragContextCharacters,
                )
                val vaultContext = if (shouldIncludeRetrievalContext(preferences.retrievalContextEnabled, ragLookupPrompt)) {
                    vaultRepository.buildRagContext(ragLookupPrompt)
                } else {
                    ""
                }
                val contextEnvelope = buildChatContextEnvelope(
                    moduleLabel = "Agent",
                    mode = mode.value,
                    prompt = prompt,
                    conversationContext = conversationContext,
                    activeArtifact = activeArtifact,
                    attachments = promptAttachments,
                    plantContext = plantMemoryBlock,
                    locationContext = resolvedLocationBlock,
                    vaultContext = vaultContext,
                )
                val conversationAwarePrompt = buildConversationAwareUserPrompt(
                    prompt = prompt,
                    conversationContext = conversationContext,
                    contextEnvelope = contextEnvelope,
                )

                val systemSections = buildChatSystemSections(
                    envelope = contextEnvelope,
                    activeAgentPromptBlock = agentRepository.buildActiveAgentPromptBlock(),
                )

                val compiledPrompt = promptTemplateLayer.compile(
                    modelPath = runtimeModel.modelPath,
                    modelFileName = runtimeModel.modelFileName,
                    agentName = activeAgent.name,
                    systemSections = systemSections,
                    userPrompt = conversationAwarePrompt,
                )

                val responseBuilder = StringBuilder()
                try {
                    llamaEngine.generate(
                        PromptRequest(
                            modelPath = runtimeModel.modelPath,
                            prompt = compiledPrompt.userPrompt,
                            systemPrompt = compiledPrompt.systemPrompt,
                            imagePaths = if (useNativeVision) {
                                pendingAttachments
                                    .filter { it.typeLabel == "Image" && it.localPath.isNotBlank() }
                                    .map(ChatAttachmentUi::localPath)
                            } else {
                                emptyList()
                            },
                            useNativeVision = useNativeVision,
                            visionProjectorPath = runtimeModel.projectorPath,
                            runtimeSettings = runtimeSettings,
                        ),
                    ).collect { token ->
                        responseBuilder.append(token)
                        streaming.value = visibleAssistantResponse(responseBuilder.toString())
                    }
                } catch (cancellation: CancellationException) {
                    withContext(NonCancellable) {
                        val partialReply = visibleAssistantResponse(responseBuilder.toString())
                        if (partialReply.isNotBlank()) {
                            chatRepository.appendMessage(currentSession, "assistant", partialReply)
                        }
                    }
                    streaming.value = ""
                    attachments.value = emptyList()
                    sharedContextAttachmentRepository.clearPendingAttachments()
                    pendingPlantRequest = null
                    statusMessage.value = "Response stopped."
                    throw cancellation
                }

                streaming.value = ""
                val assistantReply = visibleAssistantResponse(responseBuilder.toString())
                if (assistantReply.isNotBlank()) {
                    chatRepository.appendMessage(currentSession, "assistant", assistantReply)
                }
                attachments.value = emptyList()
                sharedContextAttachmentRepository.clearPendingAttachments()
                pendingPlantRequest = null
                statusMessage.value = null
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (throwable: Throwable) {
                streaming.value = ""
                userMessageId?.let { persistedUserMessageId ->
                    chatRepository.deleteMessagesFrom(currentSession, persistedUserMessageId)
                }
                pendingPlantRequest = null
                applyChatSendFailure(
                    prompt = prompt.takeIf { restoreInputOnFailure }.orEmpty(),
                    pendingAttachments = pendingAttachments.takeIf { restoreInputOnFailure }.orEmpty(),
                    failureMessage = throwable.message ?: "Local inference failed.",
                )
            } finally {
                isGenerating.value = false
                generationJob = null
            }
        }
    }

    private fun applyChatSendFailure(
        prompt: String,
        pendingAttachments: List<ChatAttachmentUi>,
        failureMessage: String,
    ) {
        val failureState = buildChatSendFailureState(
            prompt = prompt,
            failureMessage = failureMessage,
        )
        statusMessage.value = failureState.statusMessage
        input.value = failureState.restoredInput
        restorePendingAttachments(pendingAttachments)
    }

    fun attachCurrentLocation() {
        viewModelScope.launch {
            val preferences = preferencesRepository.observePreferences().first()
            if (!preferences.locationContextEnabled) {
                statusMessage.value = "Enable Location Context in Settings before sharing your current fix."
                return@launch
            }
            val locationBlock = locationContextProvider.buildLocationBlock()
            if (locationBlock == null) {
                statusMessage.value = "No current or last-known location context is available."
                return@launch
            }
            sharedContextAttachmentRepository.queueLocationAttachment(
                name = "Current location",
                contextSummary = buildString {
                    append("Location attachment from Agent")
                    append('\n')
                    append(locationBlock.content)
                },
            )
            statusMessage.value = "Current location attached for the next prompt."
        }
    }

    private suspend fun loadSession(targetSessionId: Long) {
        val summary = chatRepository.getSessionSummary(targetSessionId)
        currentSessionTitle.value = summary?.title ?: DEFAULT_CHAT_SESSION_TITLE_PREFIX
        sessionId.value = targetSessionId
    }

    private suspend fun resolveRestoredSessionId(candidateSessionId: Long?): Long {
        if (candidateSessionId != null && chatRepository.getSessionSummary(candidateSessionId) != null) {
            return candidateSessionId
        }
        return chatRepository.getOrCreateLatestSession()
    }

    private fun restoreChatRecoveryState(preferences: AppPreferences) {
        val recoverableAttachments = preferences.chatDraftAttachments.filter(::isRecoverableDraftAttachment)
        val restoredSharedAttachments = recoverableAttachments.mapNotNull(::toSharedContextAttachmentOrNull)
        sharedContextAttachmentRepository.mergePendingAttachments(restoredSharedAttachments)
        attachments.value = recoverableAttachments
            .filterNot(::isSharedDraftAttachment)
            .map(::toChatAttachmentUi)
        input.value = preferences.chatDraftInput
        if (
            preferences.chatDraftAttachments.isNotEmpty() &&
            recoverableAttachments.size != preferences.chatDraftAttachments.size
        ) {
            statusMessage.value = "Some draft attachments could not be restored."
        }
    }

    private fun restorePendingAttachments(pendingAttachments: List<ChatAttachmentUi>) {
        val restoredSharedAttachments = pendingAttachments.mapNotNull(::toSharedContextAttachmentOrNull)
        sharedContextAttachmentRepository.replacePendingAttachments(restoredSharedAttachments)
        attachments.value = pendingAttachments.filterNot { attachment ->
            resolveSharedContextAttachmentType(attachment.typeLabel) != null
        }
    }

    private fun resolveRestorableActionAttachments(target: ChatPromptActionTarget): List<ChatAttachmentUi>? {
        if (target.attachments.any { !isRecoverableDraftAttachment(it) }) {
            return null
        }
        return target.attachments.map(::toChatAttachmentUi)
    }

    private fun startChatRecoveryPersistence() {
        viewModelScope.launch {
            combine(
                sessionId,
                input,
                attachments,
                sharedContextAttachmentRepository.observePendingAttachments(),
            ) { activeSessionId, draftInput, localAttachments, sharedAttachments ->
                ChatRecoveryState(
                    activeSessionId = activeSessionId,
                    draftInput = draftInput,
                    draftAttachments = (
                        localAttachments.map(::toDraftChatAttachment) +
                            sharedAttachments.map(::toDraftChatAttachment)
                        ).distinctBy(DraftChatAttachment::id),
                )
            }.distinctUntilChanged()
                .collect { recoveryState ->
                    preferencesRepository.setChatDraftState(
                        activeSessionId = recoveryState.activeSessionId,
                        draftInput = recoveryState.draftInput,
                        draftAttachments = recoveryState.draftAttachments,
                    )
                }
        }
    }

    private fun stopActiveGeneration() {
        llamaEngine.cancelGeneration()
        generationJob?.cancel()
    }

    private suspend fun stopActiveGenerationAndAwait() {
        val activeJob = generationJob ?: return
        llamaEngine.cancelGeneration()
        activeJob.cancelAndJoin()
    }

    private fun resetTransientState() {
        input.value = ""
        streaming.value = ""
        attachments.value = emptyList()
        sharedContextAttachmentRepository.clearPendingAttachments()
        pendingPlantRequest = null
    }

    private suspend fun maybePromoteSessionTitle(
        targetSessionId: Long,
        prompt: String,
        attachments: List<ChatAttachmentUi>,
    ) {
        val existingTitle = currentSessionTitle.value.trim()
        if (!isDefaultChatSessionTitle(existingTitle)) return
        val candidateTitle = buildChatSessionTitleFromPrompt(
            prompt = prompt,
            attachments = attachments,
        ) ?: return
        if (candidateTitle == existingTitle) return
        chatRepository.renameSession(targetSessionId, candidateTitle)
        if (sessionId.value == targetSessionId) {
            currentSessionTitle.value = candidateTitle
        }
    }

    private suspend fun resumePendingPlantRequestIfPresent() {
        val pending = pendingPlantRequest ?: return
        val activeAgent = agentRepository.observeActiveAgent().first() ?: return
        if (activeAgent.packLocalPath.isBlank()) {
            statusMessage.value = "Insight Plant ID assets are ready, but the active agent is not install-ready."
            return
        }
        val modelPreflight = modelPreflightService.inspect(
            modelPath = activeAgent.packLocalPath,
            modelFileName = activeAgent.packFileName,
        )
        if (!modelPreflight.ready) {
            statusMessage.value = modelPreflight.summary
            return
        }
        val plantPreparation = plantChatOrchestrator.prepare(
            sessionId = pending.sessionId,
            userMessageId = pending.userMessageId,
            prompt = pending.prompt,
            imageAttachments = pending.imageAttachments,
            plantToolEnabled = true,
        )
        if (plantPreparation !is PlantToolPreparation.Recognized) {
            return
        }
        val preferences = preferencesRepository.observePreferences().first()
        val runtimeSettings = preferences.llmRuntime
        chatRepository.appendMessage(
            sessionId = pending.sessionId,
            role = "tool",
            content = "Plant identification completed after offline asset install.",
            messageType = ChatMessageType.PlantIdentificationCard,
            metadataJson = plantPreparation.cardData.toMetadataJson(),
        )
        val contextBudget = deriveChatContextBudget(
            hardwareProfile = hardwareProfile,
            modelContextSize = resolveEffectiveModelContextSize(
                modelContextSize = modelPreflight.metadata?.contextSize,
                runtimeSettings = runtimeSettings,
            ),
        )
        val sessionMessages = chatRepository.getMessages(pending.sessionId)
        val conversationExclusions = buildChatConversationExclusions(
            messages = sessionMessages,
            excludedMessageIds = setOf(pending.userMessageId),
            plantContextIncluded = plantPreparation.memoryBlock.isNotBlank(),
        )
        val conversationContext = buildChatConversationContext(
            messages = sessionMessages,
            excludedMessageIds = conversationExclusions,
            maxMessages = contextBudget.maxMessages,
            maxCharacters = contextBudget.maxCharacters,
        )
        val pendingAttachments = pending.imageAttachments.map { image ->
            ChatAttachmentUi(
                id = image.id,
                name = image.name,
                typeLabel = "Image",
                contextSummary = image.contextSummary,
                localPath = image.localPath,
                promptSummary = image.visionAnalysis?.let { analysis ->
                    summarizeImageAttachment(
                        caption = analysis.caption,
                        objects = analysis.objects,
                        extractedText = analysis.extractedText,
                    )
                } ?: summarizeAttachmentPrompt(
                    name = image.name,
                    typeLabel = "Image",
                    contextSummary = image.contextSummary,
                ),
                visionAnalysis = image.visionAnalysis,
            )
        }
        val useNativeVision = shouldUseNativeVision(activeAgent, pendingAttachments)
        val runtimeModel = runCatching {
            selectRuntimeModel(activeAgent, useNativeVision)
        }.getOrElse { error ->
            streaming.value = ""
            statusMessage.value = error.message ?: "Vision model setup is incomplete."
            return
        }
        val promptAttachments = preparePromptAttachmentsForModel(
            attachments = pendingAttachments,
            useNativeVision = useNativeVision,
        )
        val resolvedLocationBlock = if (
            shouldIncludeAutomaticLocationContext(
                mode = mode.value,
                locationContextEnabled = preferences.locationContextEnabled,
                attachments = promptAttachments,
            )
        ) {
            locationContextProvider.buildLocationBlock()?.content.orEmpty()
        } else {
            ""
        }
        val activeArtifact = resolveChatActiveArtifact(
            prompt = pending.prompt,
            attachments = promptAttachments,
            messages = sessionMessages,
        )
        val ragLookupPrompt = buildConversationAwareRagQuery(
            prompt = pending.prompt,
            conversationContext = conversationContext,
            activeArtifactSummary = activeArtifactSearchHint(activeArtifact),
            maxContextCharacters = contextBudget.ragContextCharacters,
        )
        val vaultContext = if (shouldIncludeRetrievalContext(preferences.retrievalContextEnabled, ragLookupPrompt)) {
            vaultRepository.buildRagContext(ragLookupPrompt)
        } else {
            ""
        }
        val contextEnvelope = buildChatContextEnvelope(
            moduleLabel = "Agent",
            mode = mode.value,
            prompt = pending.prompt,
            conversationContext = conversationContext,
            activeArtifact = activeArtifact,
            attachments = promptAttachments,
            plantContext = plantPreparation.memoryBlock,
            locationContext = resolvedLocationBlock,
            vaultContext = vaultContext,
        )
        val conversationAwarePrompt = buildConversationAwareUserPrompt(
            prompt = pending.prompt,
            conversationContext = conversationContext,
            contextEnvelope = contextEnvelope,
        )
        val compiledPrompt = promptTemplateLayer.compile(
            modelPath = runtimeModel.modelPath,
            modelFileName = runtimeModel.modelFileName,
            agentName = activeAgent.name,
            systemSections = buildChatSystemSections(
                envelope = contextEnvelope,
                activeAgentPromptBlock = agentRepository.buildActiveAgentPromptBlock(),
            ),
            userPrompt = conversationAwarePrompt,
        )
        val responseBuilder = StringBuilder()
        runCatching {
            llamaEngine.generate(
                PromptRequest(
                    modelPath = runtimeModel.modelPath,
                    prompt = compiledPrompt.userPrompt,
                    systemPrompt = compiledPrompt.systemPrompt,
                    imagePaths = if (useNativeVision) {
                        pendingAttachments
                            .filter { it.typeLabel == "Image" && it.localPath.isNotBlank() }
                            .map(ChatAttachmentUi::localPath)
                    } else {
                        emptyList()
                    },
                    useNativeVision = useNativeVision,
                    visionProjectorPath = runtimeModel.projectorPath,
                    runtimeSettings = runtimeSettings,
                ),
            ).collect { token ->
                responseBuilder.append(token)
                streaming.value = visibleAssistantResponse(responseBuilder.toString())
            }
        }.onFailure { throwable ->
            streaming.value = ""
            statusMessage.value = throwable.message ?: "Local inference failed after Insight Plant ID install."
            return
        }
        streaming.value = ""
        visibleAssistantResponse(responseBuilder.toString())
            .takeIf(String::isNotBlank)
            ?.let { assistantReply ->
                chatRepository.appendMessage(pending.sessionId, "assistant", assistantReply)
            }
        pendingPlantRequest = null
    }

    private suspend fun buildImageAttachment(uri: Uri): ChatAttachmentUi? {
        val metadata = resolveMetadata(uri)
        val localFile = copyAttachmentToDirectory(uri, metadata.name, storageManager.uploadsPicturesDirectory()) ?: return null
        val analysis = visionAnalyzer.analyze(
            subject = metadata.name.substringBeforeLast('.').replace('_', ' ').ifBlank { metadata.name },
            imagePath = localFile.absolutePath,
        )
        return ChatAttachmentUi(
            id = UUID.randomUUID().toString(),
            name = metadata.name,
            typeLabel = "Image",
            contextSummary = buildString {
                append("Image attachment: ").append(metadata.name)
                metadata.sizeBytes?.let { append(" | ").append(it.toReadableSize()) }
                append('\n')
                append("Saved locally: ").append(localFile.absolutePath)
                append('\n')
                append("On-device vision summary: ").append(analysis.caption)
                if (analysis.objects.isNotEmpty()) {
                    append('\n')
                    append("Visual tags: ").append(analysis.objects.joinToString())
                }
                analysis.extractedText?.takeIf { it.isNotBlank() }?.let {
                    append('\n')
                    append("Extracted text: ").append(it.take(400))
                }
            },
            localPath = localFile.absolutePath,
            promptSummary = summarizeImageAttachment(
                caption = analysis.caption,
                objects = analysis.objects,
                extractedText = analysis.extractedText,
            ),
            visionAnalysis = analysis,
        )
    }

    private suspend fun buildCapturedImageAttachment(bitmap: Bitmap): ChatAttachmentUi? {
        val fileName = "captured-${System.currentTimeMillis()}.jpg"
        val destination = uniqueDestinationFile(storageManager.uploadsPicturesDirectory(), fileName)
        destination.outputStream().use { output ->
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 95, output)) {
                return null
            }
        }
        val analysis = visionAnalyzer.analyze(
            subject = "captured image",
            imagePath = destination.absolutePath,
        )
        return ChatAttachmentUi(
            id = UUID.randomUUID().toString(),
            name = destination.name,
            typeLabel = "Image",
            contextSummary = buildString {
                append("Image attachment: ").append(destination.name)
                append(" | ").append(destination.length().toReadableSize())
                append('\n')
                append("Saved locally: ").append(destination.absolutePath)
                append('\n')
                append("On-device vision summary: ").append(analysis.caption)
                if (analysis.objects.isNotEmpty()) {
                    append('\n')
                    append("Visual tags: ").append(analysis.objects.joinToString())
                }
            },
            localPath = destination.absolutePath,
            promptSummary = summarizeImageAttachment(
                caption = analysis.caption,
                objects = analysis.objects,
                extractedText = analysis.extractedText,
            ),
            visionAnalysis = analysis,
        )
    }

    private suspend fun buildFileAttachment(uri: Uri): ChatAttachmentUi? {
        val document = vaultRepository.ingestChatDocument(uri) ?: return null
        return ChatAttachmentUi(
            id = UUID.randomUUID().toString(),
            name = document.fileName,
            typeLabel = "File",
            contextSummary = buildString {
                append("File attachment: ").append(document.fileName)
                document.mimeType.takeIf { it.isNotBlank() }?.let { append(" | ").append(it) }
                append(" | ").append(document.sizeBytes.toReadableSize())
                append('\n')
                append("Saved locally: ").append(document.localPath)
                append('\n')
                if (document.ragIndexed) {
                    append("RAG status: Indexed from chat upload.")
                } else {
                    append("RAG status: Archived locally without text indexing.")
                }
                if (document.excerpt.isNotBlank()) {
                    append('\n')
                    append("Excerpt: ").append(document.excerpt.take(800))
                } else {
                    append('\n')
                    append("Metadata-only file context. The file is saved locally in Uploads/Documents.")
                }
            },
            localPath = document.localPath,
            promptSummary = summarizeFileAttachment(
                fileName = document.fileName,
                excerpt = document.excerpt,
                ragIndexed = document.ragIndexed,
            ),
        )
    }

    private fun buildUserMessageBody(
        prompt: String,
        pendingAttachments: List<ChatAttachmentUi>,
    ): String = buildString {
        append(prompt.ifBlank { "[Attachment-driven prompt]" })
        if (pendingAttachments.isNotEmpty()) {
            append("\n\nAttachments:")
            pendingAttachments.forEach { attachment ->
                append("\n- ").append(attachment.name).append(" (").append(attachment.typeLabel).append(')')
                attachment.promptSummary.takeIf { it.isNotBlank() }?.let { summary ->
                    append(": ").append(summary)
                }
            }
        }
    }

    private fun resolveMetadata(uri: Uri): AttachmentMetadata {
        val resolver = context.contentResolver
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
            ?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (cursor.moveToFirst()) {
                    val name = if (nameIndex >= 0) cursor.getString(nameIndex) else null
                    val sizeBytes = if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) cursor.getLong(sizeIndex) else null
                    if (!name.isNullOrBlank()) {
                        return AttachmentMetadata(
                            name = name,
                            sizeBytes = sizeBytes,
                            mimeType = resolver.getType(uri),
                        )
                    }
                }
            }
        return AttachmentMetadata(
            name = uri.lastPathSegment?.substringAfterLast('/') ?: "attachment",
            sizeBytes = null,
            mimeType = resolver.getType(uri),
        )
    }

    private fun copyAttachmentToDirectory(uri: Uri, fileName: String, directory: File): File? {
        val destination = uniqueDestinationFile(directory, sanitizeFileName(fileName))
        context.contentResolver.openInputStream(uri)?.use { input ->
            destination.outputStream().use { output ->
                input.copyTo(output)
            }
        } ?: return null
        return destination
    }

    private fun uniqueDestinationFile(directory: File, fileName: String): File {
        val baseName = fileName.substringBeforeLast('.', fileName)
        val extension = fileName.substringAfterLast('.', "")
        var candidate = File(directory, fileName)
        var index = 1
        while (candidate.exists()) {
            val resolvedName = if (extension.isBlank()) {
                "$baseName-$index"
            } else {
                "$baseName-$index.$extension"
            }
            candidate = File(directory, resolvedName)
            index += 1
        }
        return candidate
    }

    private fun sanitizeFileName(fileName: String): String =
        fileName.replace(Regex("[^A-Za-z0-9._ -]"), "_")

    private fun toChatAttachmentUi(attachment: SharedContextAttachment): ChatAttachmentUi = ChatAttachmentUi(
        id = attachment.id,
        name = attachment.name,
        typeLabel = attachment.type.label,
        contextSummary = attachment.contextSummary,
        localPath = attachment.localPath,
        promptSummary = summarizeAttachmentPrompt(
            name = attachment.name,
            typeLabel = attachment.type.label,
            contextSummary = attachment.contextSummary,
        ),
    )

    private fun toChatAttachmentUi(attachment: DraftChatAttachment): ChatAttachmentUi = ChatAttachmentUi(
        id = attachment.id,
        name = attachment.name,
        typeLabel = attachment.typeLabel,
        contextSummary = attachment.contextSummary,
        localPath = attachment.localPath,
        promptSummary = attachment.promptSummary,
        visionAnalysis = attachment.visionAnalysis,
    )

    private fun toDraftChatAttachment(attachment: ChatAttachmentUi): DraftChatAttachment = DraftChatAttachment(
        id = attachment.id,
        name = attachment.name,
        typeLabel = attachment.typeLabel,
        contextSummary = attachment.contextSummary,
        localPath = attachment.localPath,
        promptSummary = attachment.promptSummary,
        visionAnalysis = attachment.visionAnalysis,
    )

    private fun toDraftChatAttachment(attachment: SharedContextAttachment): DraftChatAttachment = DraftChatAttachment(
        id = attachment.id,
        name = attachment.name,
        typeLabel = attachment.type.label,
        contextSummary = attachment.contextSummary,
        localPath = attachment.localPath,
        promptSummary = summarizeAttachmentPrompt(
            name = attachment.name,
            typeLabel = attachment.type.label,
            contextSummary = attachment.contextSummary,
        ),
        visionAnalysis = null,
    )

    private fun toSharedContextAttachmentOrNull(attachment: DraftChatAttachment): SharedContextAttachment? {
        val type = resolveSharedContextAttachmentType(attachment.typeLabel) ?: return null
        return SharedContextAttachment(
            id = attachment.id,
            name = attachment.name,
            type = type,
            contextSummary = attachment.contextSummary,
            localPath = attachment.localPath,
            createdAtEpochMillis = System.currentTimeMillis(),
        )
    }

    private fun toSharedContextAttachmentOrNull(attachment: ChatAttachmentUi): SharedContextAttachment? {
        val type = resolveSharedContextAttachmentType(attachment.typeLabel) ?: return null
        return SharedContextAttachment(
            id = attachment.id,
            name = attachment.name,
            type = type,
            contextSummary = attachment.contextSummary,
            localPath = attachment.localPath,
            createdAtEpochMillis = System.currentTimeMillis(),
        )
    }

    private fun isSharedDraftAttachment(attachment: DraftChatAttachment): Boolean =
        resolveSharedContextAttachmentType(attachment.typeLabel) != null

    private fun isRecoverableDraftAttachment(attachment: DraftChatAttachment): Boolean =
        attachment.localPath.isBlank() || File(attachment.localPath).exists()

    private fun resolveSharedContextAttachmentType(typeLabel: String): SharedContextAttachmentType? =
        SharedContextAttachmentType.entries.firstOrNull { it.label == typeLabel }

    private fun toActionCandidate(message: ChatMessage): ChatMessageActionCandidate = ChatMessageActionCandidate(
        id = message.id,
        role = message.role,
        content = message.content,
        messageType = message.messageType,
        draftAttachments = message.draftAttachments,
    )

    private data class ChatFormState(
        val input: String,
        val mode: ChatMode,
        val streaming: String,
        val attachments: List<ChatAttachmentUi>,
        val plantInstallProgress: Float,
        val plantInstallLabel: String?,
        val statusMessage: String?,
    )

    private data class AttachmentMetadata(
        val name: String,
        val sizeBytes: Long?,
        val mimeType: String?,
    )

    private data class PendingPlantRequest(
        val sessionId: Long,
        val userMessageId: Long,
        val prompt: String,
        val imageAttachments: List<LocalImageAttachment>,
    )

    private data class ChatRecoveryState(
        val activeSessionId: Long?,
        val draftInput: String,
        val draftAttachments: List<DraftChatAttachment>,
    )

    override fun onCleared() {
        stopActiveGeneration()
        super.onCleared()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    viewModel: ChatViewModel = hiltViewModel(),
    onOpenSettings: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()
    val clipboard = androidx.compose.ui.platform.LocalClipboard.current
    val spacing = LocalSpacing.current
    val context = LocalContext.current
    val threadListState = rememberLazyListState()
    var historyOpen by rememberSaveable { mutableStateOf(false) }
    var clearSessionDialogOpen by rememberSaveable { mutableStateOf(false) }
    var sessionPendingDeletion by rememberSaveable { mutableStateOf<Long?>(null) }
    var sessionPendingRename by rememberSaveable { mutableStateOf<Long?>(null) }
    var selectedMessageId by rememberSaveable { mutableStateOf<Long?>(null) }
    val threadItemCount = remember(
        uiState.activeAgentReady,
        uiState.attachments.size,
        uiState.messages.size,
        uiState.streamingResponse,
        uiState.message,
        uiState.plantInstallLabel,
        uiState.plantAssetStatus.installState,
    ) {
        calculateChatThreadItemCount(uiState)
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        persistReadPermissions(context, uris)
        viewModel.attachImages(uris)
    }
    val fileMimeTypes = remember {
        arrayOf(
            "text/*",
            "text/plain",
            "text/markdown",
            "text/csv",
            "application/json",
            "application/pdf",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        )
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        persistReadPermissions(context, uris)
        viewModel.attachFiles(uris)
    }
    val cameraCapture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
        viewModel.attachCapturedImage(bitmap)
    }

    LaunchedEffect(
        uiState.messages.lastOrNull()?.id,
        uiState.streamingResponse.isNotBlank(),
        uiState.attachments.size,
        uiState.message,
        threadItemCount,
    ) {
        if (threadItemCount > 0) {
            threadListState.scrollToItem(threadItemCount - 1)
        }
    }

    LaunchedEffect(uiState.pendingEntryAction) {
        when (resolveChatEntryActionEffect(uiState.pendingEntryAction)) {
            ChatEntryActionEffect.StartNewSession -> viewModel.startNewSession()
            ChatEntryActionEffect.LaunchFilePicker -> filePicker.launch(fileMimeTypes)
            ChatEntryActionEffect.LaunchImagePicker -> imagePicker.launch(arrayOf("image/*"))
            ChatEntryActionEffect.AttachLocation -> viewModel.attachCurrentLocation()
            ChatEntryActionEffect.None -> Unit
        }
        if (uiState.pendingEntryAction != null) {
            viewModel.consumePendingEntryAction()
        }
    }

    if (historyOpen) {
        ModalBottomSheet(onDismissRequest = { historyOpen = false }) {
            ChatHistorySheet(
                currentSessionId = uiState.currentSessionId,
                sessions = uiState.sessions,
                onOpenSession = { sessionId ->
                    historyOpen = false
                    viewModel.openSession(sessionId)
                },
                onRenameSession = { sessionPendingRename = it },
                onDeleteSession = { sessionPendingDeletion = it },
            )
        }
    }

    if (clearSessionDialogOpen) {
        AlertDialog(
            onDismissRequest = { clearSessionDialogOpen = false },
            title = { Text("Clear current session") },
            text = { Text("This removes messages from the active session only. Previous sessions stay available in history.") },
            confirmButton = {
                PrimaryButton(
                    text = "Clear session",
                    onClick = {
                        clearSessionDialogOpen = false
                        viewModel.clearCurrentSession()
                    },
                )
            },
            dismissButton = {
                Surface(
                    color = Color.Transparent,
                    modifier = Modifier.clickable { clearSessionDialogOpen = false },
                ) {
                    Text(
                        text = "Cancel",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
        )
    }

    sessionPendingDeletion?.let { sessionToDelete ->
        AlertDialog(
            onDismissRequest = { sessionPendingDeletion = null },
            title = { Text("Delete session") },
            text = { Text("This deletes the selected session and its stored transcript.") },
            confirmButton = {
                PrimaryButton(
                    text = "Delete session",
                    onClick = {
                        sessionPendingDeletion = null
                        viewModel.deleteSession(sessionToDelete)
                    },
                )
            },
            dismissButton = {
                Surface(
                    color = Color.Transparent,
                    modifier = Modifier.clickable { sessionPendingDeletion = null },
                ) {
                    Text(
                        text = "Cancel",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
        )
    }

    sessionPendingRename?.let { sessionToRename ->
        val existingTitle = remember(sessionToRename, uiState.sessions) {
            uiState.sessions.firstOrNull { it.id == sessionToRename }?.title.orEmpty()
        }
        var draftTitle by rememberSaveable(sessionToRename) { mutableStateOf(existingTitle) }
        AlertDialog(
            onDismissRequest = { sessionPendingRename = null },
            title = { Text("Rename session") },
            text = {
                TextField(
                    value = draftTitle,
                    onValueChange = { draftTitle = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Session title") },
                )
            },
            confirmButton = {
                Text(
                    text = "Save",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable {
                        sessionPendingRename = null
                        viewModel.renameSession(sessionToRename, draftTitle)
                    },
                )
            },
            dismissButton = {
                Text(
                    text = "Cancel",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clickable { sessionPendingRename = null },
                )
            },
        )
    }

    TerraScreenBackground {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                CompactChatComposer(
                    input = uiState.input,
                    attachments = uiState.attachments,
                    onValueChange = viewModel::updateInput,
                    onSend = viewModel::sendMessage,
                    onStop = viewModel::stopGeneration,
                    onRemoveAttachment = viewModel::removeAttachment,
                    sendEnabled = canSubmitChatMessage(
                        isGenerating = uiState.isGenerating,
                        sendBlockedReason = uiState.sendBlockedReason,
                        input = uiState.input,
                        attachmentCount = uiState.attachments.size,
                    ),
                    isGenerating = uiState.isGenerating,
                    statusMessage = uiState.message,
                    onDismissStatus = viewModel::dismissMessage,
                    onUploadPicture = { imagePicker.launch(arrayOf("image/*")) },
                    onCapturePhoto = { cameraCapture.launch(null) },
                    onUploadFile = {
                        filePicker.launch(fileMimeTypes)
                    },
                    onShareLocation = viewModel::attachCurrentLocation,
                    sendBlockedReason = uiState.sendBlockedReason,
                )
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = spacing.md, vertical = spacing.sm),
            ) {
            ChatSessionToolbar(
                currentSessionTitle = uiState.currentSessionTitle,
                sessionCount = uiState.sessions.size,
                onOpenHistory = { historyOpen = true },
                onStartNewSession = viewModel::startNewSession,
                onExportCurrentSession = viewModel::exportCurrentSession,
                onClearCurrentSession = { clearSessionDialogOpen = true },
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                state = threadListState,
                contentPadding = PaddingValues(bottom = spacing.md),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                if (!uiState.activeAgentReady) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                            FeatureCard(
                                title = when (uiState.engineState) {
                                    ChatEngineState.MissingModel -> "Model missing"
                                    ChatEngineState.Checking -> "Checking model"
                                    ChatEngineState.Downloading -> "Downloading model"
                                    ChatEngineState.Installing -> "Installing model"
                                    ChatEngineState.Loading -> "Model loading"
                                    ChatEngineState.Generating -> "Generating"
                                    ChatEngineState.Failed -> "Model error"
                                    ChatEngineState.Incompatible -> "Incompatible model"
                                    ChatEngineState.Cancelled -> "Generation stopped"
                                    ChatEngineState.Unavailable -> "Model unavailable"
                                    ChatEngineState.Unknown -> "Model status"
                                    ChatEngineState.Ready -> "Model ready"
                                },
                                summary = uiState.activeAgentStatus.ifBlank {
                                    "Choose a local model in Settings to start chatting."
                                },
                            )
                            PrimaryButton(
                                text = "Open Settings",
                                onClick = onOpenSettings,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
                if (uiState.messages.isEmpty() && uiState.streamingResponse.isBlank()) {
                    item {
                        FeatureCard(
                            title = "Ready when you are",
                            summary = buildString {
                                append("Ask a question or attach a photo, file, or live location.")
                                append("\nModel: ").append(uiState.activeAgentPack.ifBlank { "Not selected" })
                                uiState.activeModelContextWindowTokens?.let {
                                    append("\nContext window: ").append(it).append(" tokens")
                                }
                                append("\nMax output: ").append(uiState.activeMaxOutputTokens).append(" tokens")
                                uiState.activePromptProfile.takeIf { it.isNotBlank() }?.let {
                                    append("\nPrompt profile: ").append(it)
                                }
                                uiState.activeChatTemplateSource.takeIf { it.isNotBlank() }?.let {
                                    append("\nTemplate source: ").append(it)
                                }
                                if (uiState.activeSupportModel.isNotBlank()) {
                                    append("\nVision override: ").append(uiState.activeSupportModel)
                                }
                            },
                        )
                    }
                }
                items(uiState.messages, key = { it.id }) { message ->
                    when (message.messageType) {
                        ChatMessageType.PlantIdentificationCard -> {
                            message.plantIdentificationCard?.let { card ->
                                PlantIdentificationMessageCard(card = card)
                            }
                        }
                        ChatMessageType.PlantAssetsRequired -> {
                            message.plantAssetsRequiredCard?.let { card ->
                                PlantAssetsRequiredMessageCard(
                                    card = card,
                                    installState = uiState.plantAssetStatus.installState,
                                    installProgress = uiState.plantInstallProgress,
                                    onInstall = viewModel::installPlantIdAssets,
                                )
                            }
                        }
                        ChatMessageType.Text -> {
                            ChatTextMessageCard(
                                message = message,
                                onOpenActions = { selectedMessageId = message.id },
                            )
                        }
                    }
                }
                if (uiState.isGenerating || uiState.streamingResponse.isNotBlank()) {
                    item {
                        if (uiState.streamingResponse.isBlank()) {
                            ArcSpinnerBubble()
                        } else {
                            StreamingAssistantBubble(content = uiState.streamingResponse)
                        }
                    }
                }
            }
        }
    }
    }

    selectedMessageId?.let { targetMessageId ->
        val selectedMessage = uiState.messages.firstOrNull { it.id == targetMessageId }
        val actionCandidates = remember(uiState.messages) {
            uiState.messages.map { message ->
                ChatMessageActionCandidate(
                    id = message.id,
                    role = message.role,
                    content = message.content,
                    messageType = message.messageType,
                    draftAttachments = message.draftAttachments,
                )
            }
        }
        val editTarget = remember(actionCandidates, targetMessageId) {
            resolveEditablePromptTarget(actionCandidates, targetMessageId)
        }
        val retryTarget = remember(actionCandidates, targetMessageId) {
            resolveRetryPromptTarget(actionCandidates, targetMessageId)
        }
        if (selectedMessage != null) {
            val cleanedMessageContent = remember(selectedMessage.content) {
                messageContentForExternalUse(selectedMessage.content)
            }
            ModalBottomSheet(onDismissRequest = { selectedMessageId = null }) {
                ChatMessageActionsSheet(
                    message = selectedMessage,
                    canEdit = editTarget != null,
                    canRetry = retryTarget != null,
                    onCopy = {
                        clipboard.nativeClipboard.setPrimaryClip(
                            android.content.ClipData.newPlainText("Message", cleanedMessageContent),
                        )
                        selectedMessageId = null
                        android.widget.Toast.makeText(context, "Message copied.", android.widget.Toast.LENGTH_SHORT).show()
                    },
                    onShare = {
                        selectedMessageId = null
                        shareChatMessage(context, selectedMessage, cleanedMessageContent)
                    },
                    onUseAsPrompt = {
                        val prompt = extractEditablePromptFromMessageBody(cleanedMessageContent)
                            ?: cleanedMessageContent
                        selectedMessageId = null
                        viewModel.seedComposerWithMessage(prompt)
                    },
                    onEdit = {
                        selectedMessageId = null
                        viewModel.editMessage(targetMessageId)
                    },
                    onRetry = {
                        selectedMessageId = null
                        viewModel.retryMessage(targetMessageId)
                    },
                    onDeleteFromHere = {
                        selectedMessageId = null
                        viewModel.deleteFromMessage(targetMessageId)
                    },
                )
            }
        }
    }
}

@Composable
private fun ArcSpinnerBubble() {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        Surface(
            modifier = Modifier.size(width = 64.dp, height = 40.dp),
            color = TerraSurface,
            shape = RoundedCornerShape(topStart = 4.dp, topEnd = 14.dp, bottomEnd = 14.dp, bottomStart = 14.dp),
            border = BorderStroke(1.dp, TerraBorder),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            Box(contentAlignment = Alignment.Center) {
                val transition = rememberInfiniteTransition(label = "arc_spinner")
                val rotation by transition.animateFloat(
                    initialValue = 0f,
                    targetValue = 360f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 800, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart,
                    ),
                    label = "arc_spinner_rotation",
                )
                val accentColor = MaterialTheme.colorScheme.primary
                Canvas(
                    modifier = Modifier
                        .size(24.dp)
                        .graphicsLayer { rotationZ = rotation },
                ) {
                    drawCircle(
                        color = TerraBorder,
                        radius = 9.dp.toPx(),
                        style = Stroke(width = 2.dp.toPx()),
                    )
                    drawArc(
                        color = accentColor,
                        startAngle = -90f,
                        sweepAngle = 205f,
                        useCenter = false,
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                    )
                    drawCircle(
                        color = accentColor.copy(alpha = 0.6f),
                        radius = 1.8.dp.toPx(),
                    )
                }
            }
        }
    }
}

@Composable
private fun StreamingAssistantBubble(content: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        Surface(
            color = TerraSurface,
            shape = RoundedCornerShape(topStart = 4.dp, topEnd = 14.dp, bottomEnd = 14.dp, bottomStart = 14.dp),
            border = BorderStroke(1.dp, TerraBorder),
            modifier = Modifier.widthIn(max = 560.dp),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Assistant",
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = OutfitFamily,
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = content,
                        color = TerraTextPrimary,
                        fontSize = 12.sp,
                        lineHeight = 19.sp,
                        fontWeight = FontWeight.Normal,
                        fontFamily = OutfitFamily,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Box(
                        modifier = Modifier
                            .padding(start = 3.dp, bottom = 2.dp)
                            .size(width = 2.dp, height = 14.dp)
                            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(1.dp)),
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatTextMessageCard(
    message: ChatMessageUi,
    onOpenActions: () -> Unit,
) {
    val spacing = LocalSpacing.current
    val isUser = message.role == "user"
    val roleLabel = when (message.role) {
        "user" -> "You"
        "tool" -> "Tool"
        else -> "Assistant"
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            color = if (isUser) {
                TerraAccentDim
            } else {
                TerraSurface
            },
            shape = if (isUser) {
                RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomEnd = 4.dp, bottomStart = 14.dp)
            } else {
                RoundedCornerShape(topStart = 4.dp, topEnd = 14.dp, bottomEnd = 14.dp, bottomStart = 14.dp)
            },
            border = BorderStroke(1.dp, if (isUser) TerraAccentRing else TerraBorder),
            modifier = Modifier.widthIn(max = 560.dp),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        color = if (isUser) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.36f)
                        },
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Text(
                            text = roleLabel,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = OutfitFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.sp,
                            ),
                            color = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                        Text(
                            text = formatChatHistoryTimestamp(message.timestamp),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = DmMonoFamily,
                                fontSize = 11.sp,
                            ),
                            color = TerraTextMuted,
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.36f),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.clickable(onClick = onOpenActions),
                        ) {
                            Text(
                                text = "Actions",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
                ChatMarkdownText(
                    markdown = message.content,
                    textColor = TerraTextPrimary,
                )
            }
        }
    }
}

internal fun calculateChatThreadItemCount(uiState: ChatUiState): Int {
    var count = 0
    if (!uiState.activeAgentReady) count += 1
    if (uiState.messages.isEmpty() && uiState.streamingResponse.isBlank()) count += 1
    count += uiState.messages.size
    if (uiState.isGenerating || uiState.streamingResponse.isNotBlank()) count += 1
    return count
}

@Composable
internal fun CompactChatComposer(
    input: String,
    attachments: List<ChatAttachmentUi>,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onRemoveAttachment: (String) -> Unit,
    sendEnabled: Boolean,
    isGenerating: Boolean,
    statusMessage: String?,
    onDismissStatus: () -> Unit,
    onUploadPicture: () -> Unit,
    onCapturePhoto: () -> Unit,
    onUploadFile: () -> Unit,
    onShareLocation: () -> Unit,
    sendBlockedReason: String?,
) {
    val spacing = LocalSpacing.current
    var attachmentMenuExpanded by rememberSaveable { mutableStateOf(false) }

    Surface(
        color = Color(0xE012161E),
        border = BorderStroke(1.dp, TerraBorder.copy(alpha = 0.72f)),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .testTag(chatComposerTag),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.md, vertical = spacing.sm),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            if (attachments.isNotEmpty()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    attachments.forEach { attachment ->
                        Surface(
                            color = TerraSurface2,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, TerraBorder),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = attachment.typeLabel.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = OutfitFamily, fontSize = 11.sp),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = attachment.name,
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = OutfitFamily, fontSize = 11.sp),
                                        color = TerraTextSecondary,
                                    )
                                    Text(
                                        text = "Remove",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.clickable { onRemoveAttachment(attachment.id) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            statusMessage?.let { message ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.36f),
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = message,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Dismiss",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(start = spacing.sm)
                                .clickable(onClick = onDismissStatus),
                        )
                    }
                }
            }

            if (!isGenerating && sendBlockedReason != null && statusMessage == null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text(
                        text = sendBlockedReason,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalAlignment = Alignment.Bottom,
            ) {
                Box(modifier = Modifier.wrapContentWidth()) {
                    Surface(
                        color = TerraAccentDim,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, TerraAccentRing),
                        modifier = Modifier
                            .testTag(chatComposerAttachButtonTag)
                            .clickable { attachmentMenuExpanded = true },
                    ) {
                        Box(
                            modifier = Modifier
                                .width(42.dp)
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "+",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = attachmentMenuExpanded,
                        onDismissRequest = { attachmentMenuExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("Attach image") },
                            onClick = {
                                attachmentMenuExpanded = false
                                onUploadPicture()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Take photo") },
                            onClick = {
                                attachmentMenuExpanded = false
                                onCapturePhoto()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Attach file") },
                            onClick = {
                                attachmentMenuExpanded = false
                                onUploadFile()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Share location") },
                            onClick = {
                                attachmentMenuExpanded = false
                                onShareLocation()
                            },
                        )
                    }
                }

                TextField(
                    value = input,
                    onValueChange = onValueChange,
                    modifier = Modifier
                        .align(Alignment.Bottom)
                        .weight(1f)
                        .widthIn(min = 0.dp)
                        .heightIn(min = 56.dp, max = 116.dp)
                        .testTag(chatComposerInputTag),
                    enabled = true,
                    placeholder = { Text("Message") },
                    minLines = 1,
                    maxLines = 3,
                    shape = RoundedCornerShape(22.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color(0x0AFFFFFF),
                        unfocusedContainerColor = Color(0x0AFFFFFF),
                        disabledContainerColor = TerraSurface2.copy(alpha = 0.5f),
                        focusedTextColor = TerraTextPrimary,
                        unfocusedTextColor = TerraTextPrimary,
                        focusedPlaceholderColor = TerraTextMuted,
                        unfocusedPlaceholderColor = TerraTextMuted,
                        cursorColor = MaterialTheme.colorScheme.primary,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent,
                    ),
                )

                Surface(
                    color = if (isGenerating || sendEnabled) {
                        if (isGenerating) TerraDangerDim else Color.Transparent
                    } else {
                        Color.Transparent
                    },
                    shape = RoundedCornerShape(20.dp),
                    border = if (isGenerating) BorderStroke(1.dp, TerraDangerRing) else null,
                    modifier = Modifier
                        .align(Alignment.Bottom)
                        .size(width = 68.dp, height = 48.dp)
                        .testTag(chatComposerSendButtonTag)
                        .clickable(enabled = isGenerating || sendEnabled) {
                            if (isGenerating) onStop() else onSend()
                        },
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                if (sendEnabled && !isGenerating) terraAccentTealBrush() else Brush.linearGradient(
                                    listOf(Color.Transparent, Color.Transparent),
                                ),
                                RoundedCornerShape(20.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (sendEnabled && !isGenerating) {
                            ShimmerOverlay(modifier = Modifier.fillMaxSize())
                        }
                        Text(
                            text = if (isGenerating) "Stop" else "Send",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isGenerating || sendEnabled) {
                                if (isGenerating) MaterialTheme.colorScheme.error else TerraOnAccent
                            } else {
                                TerraTextMuted
                            },
                        )
                    }
                }
            }
        }
    }
}

internal fun canSubmitChatMessage(
    isGenerating: Boolean,
    sendBlockedReason: String?,
    input: String,
    attachmentCount: Int,
): Boolean = !isGenerating && sendBlockedReason == null && (input.isNotBlank() || attachmentCount > 0)

internal fun shouldIncludeAutomaticLocationContext(
    mode: ChatMode,
    locationContextEnabled: Boolean,
    attachments: List<ChatAttachmentUi>,
): Boolean = when {
    !locationContextEnabled -> false
    mode !in setOf(ChatMode.Location, ChatMode.Hybrid, ChatMode.Auto) -> false
    attachments.any { it.typeLabel == SharedContextAttachmentType.Location.label } -> false
    else -> true
}

internal fun shouldIncludeRetrievalContext(
    retrievalContextEnabled: Boolean,
    lookupQuery: String,
): Boolean = retrievalContextEnabled && lookupQuery.isNotBlank()

internal fun resolveChatEngineState(
    hasActiveAgent: Boolean,
    isChecking: Boolean,
    report: ModelPreflightReport?,
): ChatEngineState = when {
    !hasActiveAgent -> ChatEngineState.MissingModel
    isChecking -> ChatEngineState.Checking
    report == null -> ChatEngineState.Unknown
    report.ready -> ChatEngineState.Ready
    report.status == ModelPreflightStatus.ModelMissing || report.status == ModelPreflightStatus.NoModelConfigured ->
        ChatEngineState.MissingModel
    report.status == ModelPreflightStatus.UnsupportedAbi -> ChatEngineState.Incompatible
    report.status == ModelPreflightStatus.RuntimeMissing || report.status == ModelPreflightStatus.NativeLoadFailure ->
        ChatEngineState.Unavailable
    else -> ChatEngineState.Failed
}

internal fun resolveChatSendBlockedReason(
    hasActiveAgent: Boolean,
    isChecking: Boolean,
    report: ModelPreflightReport?,
): String? = when {
    !hasActiveAgent -> "Select or install a local model in Settings before sending messages."
    isChecking -> "Checking local runtime and selected model."
    report == null -> "Checking local runtime and selected model."
    report.ready -> null
    else -> report.summary
}

internal data class ChatSendFailureState(
    val restoredInput: String,
    val statusMessage: String,
)

internal fun buildChatSendFailureState(
    prompt: String,
    failureMessage: String,
): ChatSendFailureState = ChatSendFailureState(
    restoredInput = prompt,
    statusMessage = userVisibleChatFailureMessage(failureMessage),
)

internal fun userVisibleChatFailureMessage(message: String): String {
    val sanitized = WINDOWS_SENSITIVE_FILE_PATH_REGEX
        .replace(message, "[local file]")
        .replace(UNIX_SENSITIVE_FILE_PATH_REGEX, "[local file]")
        .replace(WINDOWS_ABSOLUTE_PATH_REGEX, "[local file]")
        .replace(UNIX_ABSOLUTE_PATH_REGEX, "[local file]")
        .replace(Regex("\\s+"), " ")
        .trim()
    return sanitized.ifBlank { "Local inference failed." }
}

internal data class ChatContextBudget(
    val maxMessages: Int,
    val maxCharacters: Int,
    val ragContextCharacters: Int,
)

private const val CHAT_TEMPLATE_SOURCE_OVERRIDE = "Settings override"
private const val CHAT_TEMPLATE_SOURCE_EMBEDDED = "Embedded GGUF chat template"
private const val CHAT_TEMPLATE_SOURCE_PROFILE = "INSIGHT TERRA prompt profile"
private const val CHAT_TEMPLATE_SOURCE_FALLBACK = "Filename fallback prompt profile"

internal fun deriveChatContextBudget(
    hardwareProfile: HardwareProfile?,
    modelContextSize: Long? = null,
): ChatContextBudget {
    val baseBudget = when {
        hardwareProfile == null -> ChatContextBudget(
            maxMessages = 16,
            maxCharacters = 6_000,
            ragContextCharacters = 1_600,
        )

        hardwareProfile.totalRamGb >= 12.0 -> ChatContextBudget(
            maxMessages = 28,
            maxCharacters = 12_000,
            ragContextCharacters = 3_200,
        )

        hardwareProfile.totalRamGb >= 8.0 -> ChatContextBudget(
            maxMessages = 22,
            maxCharacters = 9_000,
            ragContextCharacters = 2_400,
        )

        hardwareProfile.totalRamGb >= 6.0 -> ChatContextBudget(
            maxMessages = 18,
            maxCharacters = 7_200,
            ragContextCharacters = 1_900,
        )

        else -> ChatContextBudget(
            maxMessages = 12,
            maxCharacters = 4_800,
            ragContextCharacters = 1_200,
        )
    }
    val contextScale = when {
        modelContextSize == null -> 1.0
        modelContextSize >= 16_384L -> 1.25
        modelContextSize >= 8_192L -> 1.1
        modelContextSize >= 4_096L -> 1.0
        modelContextSize >= 3_072L -> 0.85
        modelContextSize >= 2_048L -> 0.7
        else -> 0.5
    }
    return if (contextScale == 1.0) {
        baseBudget
    } else {
        ChatContextBudget(
            maxMessages = (baseBudget.maxMessages * contextScale).toInt().coerceAtLeast(8),
            maxCharacters = (baseBudget.maxCharacters * contextScale).toInt().coerceAtLeast(2_400),
            ragContextCharacters = (baseBudget.ragContextCharacters * contextScale).toInt().coerceAtLeast(800),
        )
    }
}

internal fun resolveEffectiveModelContextSize(
    modelContextSize: Long?,
    runtimeSettings: LlmRuntimeSettings,
): Long? = runtimeSettings.contextSizeOverride?.toLong() ?: modelContextSize

internal fun resolveChatTemplateSource(
    runtimeSettings: LlmRuntimeSettings,
    report: ModelPreflightReport?,
): String = when {
    runtimeSettings.chatTemplateOverride.isNotBlank() -> CHAT_TEMPLATE_SOURCE_OVERRIDE
    !report?.metadata?.chatTemplate.isNullOrBlank() -> CHAT_TEMPLATE_SOURCE_EMBEDDED
    report?.metadataAvailable == true -> CHAT_TEMPLATE_SOURCE_PROFILE
    else -> CHAT_TEMPLATE_SOURCE_FALLBACK
}

internal fun buildChatConversationExclusions(
    messages: List<ChatMessage>,
    excludedMessageIds: Set<Long> = emptySet(),
    plantContextIncluded: Boolean = false,
): Set<Long> = buildSet {
    addAll(excludedMessageIds)
    if (plantContextIncluded) {
        messages.filter { it.messageType == ChatMessageType.PlantIdentificationCard }
            .mapTo(this, ChatMessage::id)
    }
}

internal fun buildChatConversationContext(
    messages: List<ChatMessage>,
    excludedMessageIds: Set<Long> = emptySet(),
    maxMessages: Int = 16,
    maxCharacters: Int = 6_000,
): String {
    val summaries = messages
        .filterNot { it.id in excludedMessageIds }
        .mapNotNull(::summarizeChatMessageForPrompt)
    if (summaries.isEmpty()) return ""

    val selected = ArrayDeque<String>()
    var totalCharacters = 0
    for (summary in summaries.asReversed()) {
        if (selected.size >= maxMessages) break
        if (selected.isNotEmpty() && totalCharacters + summary.length > maxCharacters) break
        selected.addFirst(summary)
        totalCharacters += summary.length
    }
    if (selected.isEmpty()) return ""

    return buildString {
        appendLine("## Recent Conversation")
        appendLine("Carry forward established facts, unresolved asks, and prior conclusions from these turns unless the user corrects them.")
        selected.forEach { entry ->
            appendLine()
            appendLine(entry)
        }
    }.trim()
}

internal fun buildConversationAwareUserPrompt(
    prompt: String,
    conversationContext: String,
    contextEnvelope: ChatContextEnvelope? = null,
): String {
    val normalizedPrompt = prompt.trim()
        .ifBlank { "Use the available offline context and explain the current result with grounded, practical guidance." }
    val normalizedConversation = conversationContext.trim()
    val artifactDirective = buildArtifactAwarePromptDirective(contextEnvelope?.activeArtifact)
    if (normalizedConversation.isBlank() && artifactDirective.isBlank()) return normalizedPrompt

    return buildString {
        if (normalizedConversation.isNotBlank()) {
            appendLine(normalizedConversation)
            appendLine()
        }
        if (artifactDirective.isNotBlank()) {
            appendLine(artifactDirective)
            appendLine()
        }
        appendLine("## Latest User Request")
        append(normalizedPrompt)
    }.trim()
}

internal fun buildConversationAwareRagQuery(
    prompt: String,
    conversationContext: String,
    activeArtifactSummary: String = "",
    maxContextCharacters: Int = 1_600,
): String {
    val normalizedPrompt = prompt.trim()
    val normalizedConversation = conversationContext.trim()
        .replace(Regex("\\s+"), " ")
        .take(maxContextCharacters)
    val normalizedArtifactSummary = activeArtifactSummary.trim()
        .replace(Regex("\\s+"), " ")
        .take(maxContextCharacters / 2)
    if (normalizedConversation.isBlank() && normalizedArtifactSummary.isBlank()) return normalizedPrompt

    return buildString {
        append(normalizedPrompt)
        if (normalizedArtifactSummary.isNotBlank()) {
            append("\n\nActive artifact context: ")
            append(normalizedArtifactSummary)
        }
        if (normalizedConversation.isNotBlank()) {
            append("\n\nRecent conversation context: ")
            append(normalizedConversation)
        }
    }.trim()
}

internal fun shouldUseNativeVision(
    activeAgent: AgentSummary?,
    attachments: List<ChatAttachmentUi>,
): Boolean = activeAgent?.supportsVision == true &&
    attachments.any { it.typeLabel == "Image" && it.localPath.isNotBlank() }

internal fun resolveVisionProjectorPath(activeAgent: AgentSummary?): String? {
    val supportModelPath = activeAgent?.supportModelLocalPath
        ?.takeIf { it.isNotBlank() }
    if (supportModelPath != null) {
        resolveVisionProjectorPath(supportModelPath)?.let { return it }
    }

    val nativeModelPath = activeAgent?.packLocalPath
        ?.takeIf { activeAgent.nativeVisionSupport && it.isNotBlank() }
    return nativeModelPath?.let(::resolveVisionProjectorPath)
}

internal fun preparePromptAttachmentsForModel(
    attachments: List<ChatAttachmentUi>,
    useNativeVision: Boolean,
): List<ChatAttachmentUi> {
    if (!useNativeVision) return attachments
    return attachments.map { attachment ->
        if (attachment.typeLabel != "Image") {
            attachment
        } else {
            attachment.copy(
                promptSummary = "",
                visionAnalysis = null,
                contextSummary = buildNativeVisionAttachmentContextSummary(attachment),
            )
        }
    }
}

private fun buildNativeVisionAttachmentContextSummary(attachment: ChatAttachmentUi): String = buildString {
    append("Image attachment: ").append(attachment.name)
    append('\n')
    append("Saved locally: ").append(attachment.localPath)
    append('\n')
    append("Native vision routing: the active model will inspect this original image directly.")
}

internal fun summarizeImageAttachment(
    caption: String,
    objects: List<String>,
    extractedText: String?,
): String = buildString {
    caption.takeIf { it.isNotBlank() }?.let {
        append("Vision: ").append(it.trim())
    }
    objects.takeIf { it.isNotEmpty() }?.let { detectedObjects ->
        if (isNotBlank()) append(" ")
        append("Visual tags: ").append(detectedObjects.joinToString())
    }
    extractedText?.takeIf { it.isNotBlank() }?.let {
        if (isNotBlank()) append(" ")
        append("Text: ").append(it.replace(Regex("\\s+"), " ").take(180))
    }
}.trim()

internal fun summarizeFileAttachment(
    fileName: String,
    excerpt: String,
    ragIndexed: Boolean,
): String = buildString {
    append(if (ragIndexed) "Indexed for offline retrieval." else "Archived locally without text indexing.")
    excerpt.takeIf { it.isNotBlank() }?.let {
        append(" Excerpt from ")
        append(fileName)
        append(": ")
        append(it.replace(Regex("\\s+"), " ").take(220))
    }
}.trim()

internal fun summarizeAttachmentPrompt(
    name: String,
    typeLabel: String,
    contextSummary: String,
): String {
    val normalized = contextSummary
        .lineSequence()
        .drop(1)
        .map(String::trim)
        .filter(String::isNotBlank)
        .joinToString(" ")
        .replace(Regex("\\s+"), " ")
        .take(220)
    if (normalized.isNotBlank()) return normalized
    return "$typeLabel attachment: $name"
}

internal fun visibleAssistantResponse(rawResponse: String): String {
    val withoutCompletedThinking = THINKING_BLOCK_REGEX.replace(rawResponse, "")
    val openThinkingIndex = withoutCompletedThinking.indexOf("<think>", ignoreCase = true)
    val visiblePrefix = if (openThinkingIndex >= 0) {
        withoutCompletedThinking.substring(0, openThinkingIndex)
    } else {
        withoutCompletedThinking
    }
    return visiblePrefix.trim()
}

private fun summarizeChatMessageForPrompt(message: ChatMessage): String? {
    val normalizedContent = message.content.trim()
        .replace(Regex("\\s+"), " ")
        .take(420)
        .ifBlank { "[No text content]" }
    return when (message.messageType) {
        ChatMessageType.Text -> {
            val roleLabel = message.role.replaceFirstChar { char ->
                if (char.isLowerCase()) char.titlecase(Locale.US) else char.toString()
            }
            "$roleLabel: $normalizedContent"
        }

        ChatMessageType.PlantIdentificationCard -> {
            val card = message.plantIdentificationCard ?: return null
            buildString {
                append("Tool [Insight Plant ID]: ")
                append(card.topCandidateName.ifBlank { "Unknown plant" })
                card.scientificName.takeIf { it.isNotBlank() }?.let { scientificName ->
                    append(" (").append(scientificName).append(')')
                }
                append(" | ")
                append(card.confidenceBand.label)
                append(" (").append((card.confidence * 100f).toInt()).append("%)")
                card.topCandidates.drop(1).take(2)
                    .takeIf { it.isNotEmpty() }
                    ?.let { alternatives ->
                        append(" | Alternatives: ")
                        append(alternatives.joinToString { "${it.displayName} ${(it.confidence * 100f).toInt()}%" })
                    }
                card.notes.takeIf { it.isNotBlank() }?.let { notes ->
                    append(" | Notes: ")
                    append(notes.replace(Regex("\\s+"), " ").take(220))
                }
            }
        }

        ChatMessageType.PlantAssetsRequired -> {
            val card = message.plantAssetsRequiredCard ?: return null
            "Tool [Insight Plant ID]: Offline assets required for ${card.sourceAttachmentName.ifBlank { "attached image" }}. Reason: ${card.reason.replace(Regex("\\s+"), " ").take(220)}"
        }
    }
}

private val THINKING_BLOCK_REGEX = Regex(
    pattern = "<think>.*?</think>",
    options = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
)
private val WINDOWS_SENSITIVE_FILE_PATH_REGEX = Regex(
    pattern = """[A-Za-z]:\\.*?\.(?:gguf|bin|onnx|litertlm|zim|zip|json|txt|jpg|jpeg|png)""",
    options = setOf(RegexOption.IGNORE_CASE),
)
private val UNIX_SENSITIVE_FILE_PATH_REGEX = Regex(
    pattern = """(?<![:\w])/(?:data|storage|sdcard|mnt|tmp|var|home|Users).*?\.(?:gguf|bin|onnx|litertlm|zim|zip|json|txt|jpg|jpeg|png)""",
    options = setOf(RegexOption.IGNORE_CASE),
)
private val WINDOWS_ABSOLUTE_PATH_REGEX = Regex("""[A-Za-z]:\\[^\s]+""")
private val UNIX_ABSOLUTE_PATH_REGEX = Regex("""(?<![:\w])/(?:data|storage|sdcard|mnt|tmp|var|home|Users)[^\s]+""")

private fun String.toChatModeOrDefault(): ChatMode = ChatMode.entries.firstOrNull { it.label == this } ?: ChatMode.Auto

@Composable
private fun PlantIdentificationMessageCard(card: PlantIdentificationCardData) {
    val spacing = LocalSpacing.current
    val previewBitmap = remember(card.sourceAttachmentPath) {
        card.sourceAttachmentPath.takeIf { it.isNotBlank() }?.let { path ->
            runCatching { BitmapFactory.decodeFile(path) }.getOrNull()
        }
    }
    var expanded by rememberSaveable(card.scanId) { mutableStateOf(false) }
    val alternativeCandidates = remember(card.topCandidates) { card.topCandidates.drop(1).take(3) }
    val statusTags = remember(card.resultSource, card.warningBadge) {
        buildList {
            add(card.resultSource.label)
            if (card.warningBadge != PlantWarningBadge.None) {
                add(card.warningBadge.label)
            }
        }
    }
    val observedTraits = remember(card.genericVisionCaption, card.genericVisionObjects, card.whyThisResult) {
        buildList {
            card.genericVisionCaption.takeIf { it.isNotBlank() }?.let(::add)
            addAll(card.genericVisionObjects.take(4))
            card.whyThisResult.substringAfter("Generic vision context:", missingDelimiterValue = "")
                .trim()
                .takeIf { it.isNotBlank() }
                ?.let(::add)
        }.distinct()
    }
    val cautionText = remember(card.confidenceBand, card.warningBadge) {
        when {
            card.warningBadge.label == "Safety caution" ->
                "Do not use this scan alone for edible, medicinal, toxicity, or pet-safety decisions."
            card.confidenceBand.label == "Low confidence" ->
                "Verify leaf shape, stem structure, bloom pattern, and habitat before relying on this ID."
            else -> ""
        }
    }
    val summaryText = remember(card.whyThisResult, card.notes, observedTraits) {
        card.whyThisResult.takeIf { it.isNotBlank() }
            ?: card.notes.takeIf { it.isNotBlank() }
            ?: observedTraits.firstOrNull()
            ?: "Plant analysis is available for this scan."
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp),
        ) {
            if (previewBitmap != null) {
                Image(
                    bitmap = previewBitmap.asImageBitmap(),
                    contentDescription = card.sourceAttachmentName,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.24f),
                                MaterialTheme.colorScheme.surface,
                            ),
                        ),
                    ),
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = spacing.lg, vertical = spacing.md),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                Text(
                    text = "INSIGHT PLANT ID",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = card.topCandidateName.ifBlank { "Unknown plant" },
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        card.scientificName.takeIf { it.isNotBlank() }?.let { scientificName ->
                            Text(
                                text = scientificName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    PlantStatusChip(
                        text = "${(card.confidence * 100f).toInt()}% Match",
                        emphasized = card.confidenceBand != PlantConfidenceBand.Low,
                    )
                }
            }
        }

        Column(
            modifier = Modifier.padding(start = spacing.lg, end = spacing.lg, bottom = spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                PlantStatusChip(
                    text = card.confidenceBand.label,
                    emphasized = card.confidenceBand != PlantConfidenceBand.Low,
                )
                statusTags.forEach { tag ->
                    PlantTagChip(text = tag)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                PlantMetricChip(
                    label = "Confidence",
                    value = "${(card.confidence * 100f).toInt()}%",
                    modifier = Modifier.weight(1f),
                )
                PlantMetricChip(
                    label = "Source",
                    value = card.resultSource.label,
                    modifier = Modifier.weight(1f),
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f),
                shape = RoundedCornerShape(18.dp),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.md),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Plant note",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    Text(
                        text = summaryText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (alternativeCandidates.isNotEmpty()) {
                PlantSection(
                    title = "Alternatives",
                    body = alternativeCandidates.joinToString("\n") { candidate ->
                        "${candidate.displayName} ${(candidate.confidence * 100f).toInt()}%"
                    },
                )
            }

            if (observedTraits.isNotEmpty()) {
                PlantSection(
                    title = "Observed traits",
                    body = observedTraits.joinToString("\n") { trait -> "- $trait" },
                )
            }

            PlantSection(
                title = "Guidance",
                body = card.notes.ifBlank { "Use the observed traits and alternatives to verify this identification yourself." },
            )

            if (cautionText.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.62f),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text(
                        text = cautionText,
                        modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.sm),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }

            Text(
                text = if (expanded) "Hide details" else "Show details",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clickable { expanded = !expanded },
            )
            if (expanded) {
                PlantSection(
                    title = "Technical details",
                    body = buildString {
                        append("Classifier version: ").append(card.classifierVersion.ifBlank { "Unknown" })
                        append("\nScan time: ").append(formatChatExportTimestamp(card.createdAtEpochMillis))
                        append("\nWarning: ").append(card.warningBadge.label)
                        if (card.topCandidates.isNotEmpty()) {
                            append("\nTop candidates:")
                            card.topCandidates.take(4).forEach { candidate ->
                                append("\n- ")
                                append(candidate.displayName)
                                append(" | ")
                                append((candidate.confidence * 100f).toInt())
                                append("%")
                            }
                        }
                        if (card.whyThisResult.isNotBlank()) {
                            append("\nWhy this result: ").append(card.whyThisResult)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun PlantSection(
    title: String,
    body: String,
) {
    if (body.isBlank()) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.secondary,
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun PlantStatusChip(
    text: String,
    emphasized: Boolean,
) {
    Surface(
        color = if (emphasized) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
        } else {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
        },
        shape = RoundedCornerShape(999.dp),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelSmall,
            color = if (emphasized) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun PlantMetricChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun PlantTagChip(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
        shape = RoundedCornerShape(12.dp),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PlantAssetsRequiredMessageCard(
    card: PlantAssetsRequiredCardData,
    installState: PlantAssetInstallState,
    installProgress: Float,
    onInstall: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "INSIGHT PLANT ID",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(text = "Insight Plant ID Offline Assets Required", style = MaterialTheme.typography.titleLarge)
            Text(
                text = card.reason,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = "Requested for ${card.sourceAttachmentName}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.secondary,
        )
        if (installState == PlantAssetInstallState.Installing) {
            Text(
                text = "${(installProgress * 100f).toInt()}% complete",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        PrimaryButton(
            text = when (installState) {
                PlantAssetInstallState.NotInstalled -> "Install Insight Plant ID Offline Assets"
                PlantAssetInstallState.Installing -> "Installing Insight Plant ID Assets"
                PlantAssetInstallState.Ready -> "Insight Plant ID Ready"
                PlantAssetInstallState.Failed -> "Retry Insight Plant ID Install"
            },
            onClick = onInstall,
            modifier = Modifier.fillMaxWidth(),
            enabled = installState != PlantAssetInstallState.Installing && installState != PlantAssetInstallState.Ready,
        )
    }
}

private fun persistReadPermissions(context: Context, uris: List<Uri>) {
    uris.forEach { uri ->
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        } catch (_: SecurityException) {
        }
    }
}
