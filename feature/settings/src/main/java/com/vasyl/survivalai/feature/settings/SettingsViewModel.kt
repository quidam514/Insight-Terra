@file:Suppress("LongParameterList", "LargeClass", "ReturnCount")

package com.vasyl.survivalai.feature.settings

import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vasyl.survivalai.core.common.model.AgentPersonaPreset
import com.vasyl.survivalai.core.common.model.AgentSummary
import com.vasyl.survivalai.core.common.model.ChatMode
import com.vasyl.survivalai.core.common.model.LlmRuntimeSettings
import com.vasyl.survivalai.core.common.model.ModelSetupStatus
import com.vasyl.survivalai.core.common.model.OfflineMapCatalogState
import com.vasyl.survivalai.core.common.model.PackCategory
import com.vasyl.survivalai.core.common.model.PackUploadType
import com.vasyl.survivalai.core.common.model.PackSummary
import com.vasyl.survivalai.core.common.model.PlantAssetInstallState
import com.vasyl.survivalai.core.common.model.PlantFeatureAssetDescriptor
import com.vasyl.survivalai.core.common.model.normalized
import com.vasyl.survivalai.core.common.model.toReadableSize
import com.vasyl.survivalai.core.data.db.entity.VaultDocumentEntity
import com.vasyl.survivalai.core.data.db.dao.MeshPathPointDao
import com.vasyl.survivalai.core.data.preferences.AppPreferences
import com.vasyl.survivalai.core.data.preferences.AppPreferencesRepository
import com.vasyl.survivalai.core.data.plant.PlantIdAssetManager
import com.vasyl.survivalai.core.data.repository.AgentRepository
import com.vasyl.survivalai.core.data.repository.MapPackLifecycleManager
import com.vasyl.survivalai.core.data.repository.PacksRepository
import com.vasyl.survivalai.core.data.repository.VaultRepository
import com.vasyl.survivalai.core.llm.ModelPreflightReport
import com.vasyl.survivalai.core.llm.ModelPreflightService
import com.vasyl.survivalai.core.llm.ModelSmokeTestResult
import com.vasyl.survivalai.core.llm.ModelSmokeTestService
import com.vasyl.survivalai.core.network.repository.PackageStoreRepository
import com.vasyl.survivalai.core.storage.DeviceCapabilityAnalyzer
import com.vasyl.survivalai.core.storage.StorageManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch

const val settingsRoute = "settings"

data class SettingsUiState(
    val releaseVersion: String = "",
    val preferences: AppPreferences = AppPreferences(),
    val agents: List<AgentSummary> = emptyList(),
    val allPacks: List<PackSummary> = emptyList(),
    val vaultDocuments: List<VaultDocumentEntity> = emptyList(),
    val visionSupportPacks: List<PackSummary> = emptyList(),
    val mapPacks: List<PackSummary> = emptyList(),
    val selectedAgentId: String? = null,
    val activeAgentName: String = "",
    val activeAgentPackFileName: String = "",
    val agentName: String = "",
    val personaPreset: AgentPersonaPreset = AgentPersonaPreset.Survivalist,
    val personaDetails: String = "",
    val customInstructions: String = "",
    val selectedPackName: String = "",
    val selectedPackFileName: String = "",
    val selectedVisionSupportPackId: String? = null,
    val selectedVisionSupportPackName: String = "",
    val selectedVisionSupportPackFileName: String = "",
    val selectedVisionSupportPackLocalPath: String = "",
    val selectedMapPackName: String = "",
    val mapCatalog: OfflineMapCatalogState = OfflineMapCatalogState(),
    val plantAssetDescriptor: PlantFeatureAssetDescriptor? = null,
    val plantInstallProgress: Float = 0f,
    val plantInstallLabel: String? = null,
    val activeModelPreflight: ModelPreflightReport? = null,
    val checkingActiveModel: Boolean = true,
    val activeModelSmokeTest: ModelSmokeTestResult? = null,
    val runningModelSmokeTest: Boolean = false,
    val storageUsageBytes: Long = 0L,
    val message: String? = null,
)

@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesRepository: AppPreferencesRepository,
    private val packsRepository: PacksRepository,
    private val vaultRepository: VaultRepository,
    private val mapPackLifecycleManager: MapPackLifecycleManager,
    private val agentRepository: AgentRepository,
    private val plantIdAssetManager: PlantIdAssetManager,
    private val modelPreflightService: ModelPreflightService,
    private val modelSmokeTestService: ModelSmokeTestService,
    private val storageManager: StorageManager,
    private val meshPathPointDao: MeshPathPointDao,
    private val deviceCapabilityAnalyzer: DeviceCapabilityAnalyzer,
    private val packageStoreRepository: PackageStoreRepository,
) : ViewModel() {
    private val selectedAgentId = MutableStateFlow<String?>(null)
    private val agentName = MutableStateFlow("")
    private val personaPreset = MutableStateFlow(AgentPersonaPreset.Survivalist)
    private val personaDetails = MutableStateFlow("")
    private val customInstructions = MutableStateFlow("")
    private val message = MutableStateFlow<String?>(null)
    private val modelPreflightRefreshToken = MutableStateFlow(0)
    private val activeModelSmokeTest = MutableStateFlow<ModelSmokeTestResult?>(null)
    private val runningModelSmokeTest = MutableStateFlow(false)
    private val plantAssetDescriptor = MutableStateFlow<PlantFeatureAssetDescriptor?>(null)
    private val plantInstallProgress = MutableStateFlow(0f)
    private val plantInstallLabel = MutableStateFlow<String?>(null)
    private val releaseVersion = resolveReleaseVersion(context)

    private data class SettingsFormState(
        val selectedAgentId: String?,
        val agentName: String,
        val personaPreset: AgentPersonaPreset,
        val personaDetails: String,
        val customInstructions: String,
    )

    private val formState = combine(
        selectedAgentId,
        agentName,
        personaPreset,
        personaDetails,
        customInstructions,
    ) { selectedAgentId, agentName, personaPreset, personaDetails, customInstructions ->
        SettingsFormState(
            selectedAgentId = selectedAgentId,
            agentName = agentName,
            personaPreset = personaPreset,
            personaDetails = personaDetails,
            customInstructions = customInstructions,
        )
    }

    private data class ActiveModelPreflightState(
        val report: ModelPreflightReport? = null,
        val isLoading: Boolean = true,
    )

    private val activeModelPreflightState = combine(
        agentRepository.observeActiveAgent(),
        modelPreflightRefreshToken,
    ) { activeAgent, _ -> activeAgent }
        .transformLatest { activeAgent ->
            emit(ActiveModelPreflightState(isLoading = true))
            val report = activeAgent?.let {
                modelPreflightService.inspect(
                    modelPath = it.packLocalPath,
                    modelFileName = it.packFileName,
                )
            } ?: modelPreflightService.noActiveAgentReport()
            emit(
                ActiveModelPreflightState(
                    report = report,
                    isLoading = false,
                ),
            )
        }

    private data class SettingsAuxState(
        val formState: SettingsFormState,
        val activeModelPreflightState: ActiveModelPreflightState,
        val activeModelSmokeTest: ModelSmokeTestResult?,
        val runningModelSmokeTest: Boolean,
        val plantAssetDescriptor: PlantFeatureAssetDescriptor?,
        val plantInstallProgress: Float,
        val plantInstallLabel: String?,
        val message: String?,
    )

    private data class RuntimeDiagnosticsState(
        val activeModelPreflightState: ActiveModelPreflightState,
        val activeModelSmokeTest: ModelSmokeTestResult?,
        val runningModelSmokeTest: Boolean,
    )

    private val runtimeDiagnosticsState = combine(
        activeModelPreflightState,
        activeModelSmokeTest,
        runningModelSmokeTest,
    ) { activeModelPreflightState, activeModelSmokeTest, runningModelSmokeTest ->
        RuntimeDiagnosticsState(
            activeModelPreflightState = activeModelPreflightState,
            activeModelSmokeTest = activeModelSmokeTest,
            runningModelSmokeTest = runningModelSmokeTest,
        )
    }

    private data class PlantInstallUiState(
        val plantAssetDescriptor: PlantFeatureAssetDescriptor?,
        val plantInstallProgress: Float,
        val plantInstallLabel: String?,
    )

    private val plantInstallUiState = combine(
        plantAssetDescriptor,
        plantInstallProgress,
        plantInstallLabel,
    ) { plantAssetDescriptor, plantInstallProgress, plantInstallLabel ->
        PlantInstallUiState(
            plantAssetDescriptor = plantAssetDescriptor,
            plantInstallProgress = plantInstallProgress,
            plantInstallLabel = plantInstallLabel,
        )
    }

    private val settingsAuxState = combine(
        formState,
        runtimeDiagnosticsState,
        plantInstallUiState,
        message,
    ) { formState, runtimeDiagnosticsState, plantInstallUiState, message ->
        SettingsAuxState(
            formState = formState,
            activeModelPreflightState = runtimeDiagnosticsState.activeModelPreflightState,
            activeModelSmokeTest = runtimeDiagnosticsState.activeModelSmokeTest,
            runningModelSmokeTest = runtimeDiagnosticsState.runningModelSmokeTest,
            plantAssetDescriptor = plantInstallUiState.plantAssetDescriptor,
            plantInstallProgress = plantInstallUiState.plantInstallProgress,
            plantInstallLabel = plantInstallUiState.plantInstallLabel,
            message = message,
        )
    }

    private data class SettingsRepositoryState(
        val preferences: AppPreferences,
        val agents: List<AgentSummary>,
        val allPacks: List<PackSummary>,
        val supportPacks: List<PackSummary>,
        val vaultDocuments: List<VaultDocumentEntity>,
    )

    private val settingsRepositoryState = combine(
        preferencesRepository.observePreferences(),
        agentRepository.observeAgents(),
        packsRepository.observePacks(),
        packsRepository.observeVisionSupportPacks(),
        vaultRepository.observeDocuments(),
    ) { preferences, agents, allPacks, supportPacks, vaultDocuments ->
        SettingsRepositoryState(
            preferences = preferences,
            agents = agents,
            allPacks = allPacks,
            supportPacks = supportPacks,
            vaultDocuments = vaultDocuments,
        )
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepositoryState,
        settingsAuxState,
        mapPackLifecycleManager.observeCatalogState(),
    ) { repositoryState, auxState, mapCatalog ->
        buildSettingsUiState(
            releaseVersion = releaseVersion,
            preferences = repositoryState.preferences,
            agents = repositoryState.agents,
            allPacks = repositoryState.allPacks,
            vaultDocuments = repositoryState.vaultDocuments,
            supportPacks = repositoryState.supportPacks,
            mapCatalog = mapCatalog,
            selectedAgentId = auxState.formState.selectedAgentId,
            agentName = auxState.formState.agentName,
            personaPreset = auxState.formState.personaPreset,
            personaDetails = auxState.formState.personaDetails,
            customInstructions = auxState.formState.customInstructions,
            plantAssetDescriptor = auxState.plantAssetDescriptor,
            plantInstallProgress = auxState.plantInstallProgress,
            plantInstallLabel = auxState.plantInstallLabel,
            activeModelPreflight = auxState.activeModelPreflightState.report,
            checkingActiveModel = auxState.activeModelPreflightState.isLoading,
            activeModelSmokeTest = auxState.activeModelSmokeTest,
            runningModelSmokeTest = auxState.runningModelSmokeTest,
            message = auxState.message,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    val summaryState: StateFlow<SettingsSummaryState> = uiState
        .map { state ->
            SettingsSummaryState(
                activeModelName = state.activeAgentPackFileName.ifBlank { "No model" },
                activeVisionModel = state.selectedVisionSupportPackFileName.ifBlank { null },
                activeMapName = state.selectedMapPackName.ifBlank { "Built-in basic map" },
                packageCounts = SettingsPackageCounts(
                    models = state.allPacks.count { it.category == PackCategory.Llm },
                    maps = state.allPacks.count { it.category == PackCategory.Maps },
                    knowledgePacks = state.allPacks.count { it.category == PackCategory.KnowledgeVault } + state.vaultDocuments.size,
                ),
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsSummaryState())

    /** Read lazily: the capability check and catalog status are only needed once the Details row is open. */
    val deviceDetails: StateFlow<SettingsDeviceDetails> = packageStoreRepository.sourceStatus
        .map { source ->
            val hardware = runCatching { deviceCapabilityAnalyzer.analyze() }.getOrNull()
            SettingsDeviceDetails(
                tier = hardware?.tier?.label.orEmpty(),
                abi = hardware?.primaryAbi.orEmpty(),
                cpuCores = hardware?.cpuCores ?: 0,
                catalogSource = listOf(source.mode.label, source.configuredBaseUrl.ifBlank { "unset" })
                    .joinToString(" | "),
            )
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsDeviceDetails())

    init {
        viewModelScope.launch {
            packsRepository.seedDefaultsIfEmpty()
            preferencesRepository.setMeshProfile()
            agentRepository.seedDefaultAgent()
            mapPackLifecycleManager.reconcileSelection()
            plantAssetDescriptor.value = runCatching { plantIdAssetManager.bundledDescriptor() }.getOrNull()
            val activeAgent = agentRepository.observeActiveAgent().first() ?: return@launch
            hydrateFromAgent(activeAgent)
        }
    }

    fun selectAgent(agent: AgentSummary) {
        hydrateFromAgent(agent)
        selectedAgentId.value = agent.id
    }

    fun updateAgentName(value: String) {
        agentName.value = value
    }

    fun selectPersonaPreset(value: AgentPersonaPreset) {
        personaPreset.value = value
        if (personaDetails.value.isBlank()) {
            personaDetails.value = value.summary
        }
    }

    fun updatePersonaDetails(value: String) {
        personaDetails.value = value
    }

    fun updateCustomInstructions(value: String) {
        customInstructions.value = value
    }

    fun saveSelectedAgent() {
        val agentId = selectedAgentId.value ?: return
        viewModelScope.launch {
            agentRepository.updateAgent(
                agentId = agentId,
                name = agentName.value.trim().ifBlank { "Custom Agent" },
                personaPreset = personaPreset.value,
                personaDetails = personaDetails.value.trim().ifBlank { personaPreset.value.summary },
                customInstructions = customInstructions.value.trim(),
            )
            message.value = "Agent updated."
        }
    }

    fun activateAgent(agentId: String) {
        viewModelScope.launch {
            agentRepository.setActiveAgent(agentId)
            val activeAgent = agentRepository.observeActiveAgent().first() ?: return@launch
            hydrateFromAgent(activeAgent)
            message.value = "Active agent switched."
        }
    }

    fun setActiveModel(packId: String) {
        viewModelScope.launch {
            val targetAgent = uiState.value.agents.firstOrNull { it.id == uiState.value.selectedAgentId }
                ?: uiState.value.agents.firstOrNull { it.isActive }
            if (targetAgent == null) {
                message.value = "No agent is available to bind the selected model."
                return@launch
            }
            agentRepository.updateAgentPack(targetAgent.id, packId)
            agentRepository.setActiveAgent(targetAgent.id)
            val activeAgent = agentRepository.observeActiveAgent().first()
            if (activeAgent != null) {
                hydrateFromAgent(activeAgent)
            }
            message.value = "Active model updated."
        }
    }

    fun selectVisionSupportModel(packId: String) {
        viewModelScope.launch {
            preferencesRepository.setSelectedVisionSupportPackId(packId)
            packsRepository.updatePackSetupStatus(packId, ModelSetupStatus.Configured)
            message.value = "Vision replacement model updated."
        }
    }

    fun clearVisionSupportModel() {
        viewModelScope.launch {
            preferencesRepository.setSelectedVisionSupportPackId("")
            message.value = "Vision replacement model cleared."
        }
    }

    fun selectMapPack(packId: String) {
        viewModelScope.launch {
            message.value = mapPackLifecycleManager.activatePack(packId).message
        }
    }

    fun clearMapPack() {
        viewModelScope.launch {
            message.value = mapPackLifecycleManager.clearActivePack().message
        }
    }

    fun importAgentModel(uri: Uri) {
        viewModelScope.launch {
            val result = packsRepository.importPack(PackUploadType.Llm, uri)
            if (!result.isSuccess) {
                message.value = result.errorMessage
                return@launch
            }
            agentRepository.seedDefaultAgent()
            val activeAgent = agentRepository.observeActiveAgent().first()
            if (activeAgent != null) {
                hydrateFromAgent(activeAgent)
            }
            message.value = result.successMessage ?: "Model imported."
        }
    }

    fun importKnowledgeAsset(uri: Uri) {
        viewModelScope.launch {
            val packImport = packsRepository.importPack(PackUploadType.KnowledgeVault, uri)
            if (packImport.isSuccess) {
                message.value = packImport.successMessage ?: "Knowledge pack imported."
                return@launch
            }

            if (packImport.errorMessage?.startsWith("Expected") != true) {
                message.value = packImport.errorMessage
                return@launch
            }

            val error = vaultRepository.importDocument(uri, tags = listOf("Settings", "Knowledge"))
            message.value = if (error.isBlank()) {
                "Knowledge document imported."
            } else {
                error
            }
        }
    }

    fun importMapPack(uri: Uri) {
        viewModelScope.launch {
            val result = packsRepository.importPack(PackUploadType.Maps, uri)
            message.value = if (result.isSuccess) {
                result.successMessage ?: "Map package imported."
            } else {
                result.errorMessage
            }
        }
    }

    fun removePack(packId: String) {
        val pack = uiState.value.allPacks.firstOrNull { it.id == packId } ?: return
        viewModelScope.launch {
            val result = packsRepository.removePack(packId)
            if (result.isNotBlank()) {
                message.value = result
                return@launch
            }
            if (uiState.value.preferences.selectedVisionSupportPackId == packId) {
                preferencesRepository.setSelectedVisionSupportPackId("")
            }
            if (uiState.value.preferences.selectedMapPackId == packId) {
                mapPackLifecycleManager.reconcileSelection()
            }
            if (pack.category == PackCategory.Llm) {
                agentRepository.onPackRemoved(packId)
            }
            message.value = "${pack.title} removed from local storage."
        }
    }

    fun removeKnowledgeDocument(documentId: String) {
        viewModelScope.launch {
            val error = vaultRepository.removeDocument(documentId)
            message.value = if (error.isBlank()) {
                "Knowledge document removed."
            } else {
                error
            }
        }
    }

    fun saveAgentConfiguration(
        targetAgentId: String,
        updatedName: String,
        updatedPersonaDetails: String,
        updatedInstructions: String,
        temperatureInput: String,
        topKInput: String,
        topPInput: String,
        minPInput: String,
        repetitionPenaltyInput: String,
        maxOutputTokensInput: String,
        contextSizeOverrideInput: String,
        threadCountInput: String,
        chatTemplateOverride: String,
        useMmap: Boolean,
        useMlock: Boolean,
        onSaved: () -> Unit,
    ) {
        viewModelScope.launch {
            selectedAgentId.value = targetAgentId
            agentName.value = updatedName
            personaDetails.value = updatedPersonaDetails
            customInstructions.value = updatedInstructions
            val runtimeSettings = parseLlmRuntimeSettings(
                temperatureInput = temperatureInput,
                topKInput = topKInput,
                topPInput = topPInput,
                minPInput = minPInput,
                repetitionPenaltyInput = repetitionPenaltyInput,
                maxOutputTokensInput = maxOutputTokensInput,
                contextSizeOverrideInput = contextSizeOverrideInput,
                threadCountInput = threadCountInput,
                chatTemplateOverride = chatTemplateOverride,
                useMmap = useMmap,
                useMlock = useMlock,
            ) ?: return@launch

            agentRepository.updateAgent(
                agentId = targetAgentId,
                name = updatedName.trim().ifBlank { "Custom Agent" },
                personaPreset = personaPreset.value,
                personaDetails = updatedPersonaDetails.trim().ifBlank { personaPreset.value.summary },
                customInstructions = updatedInstructions.trim(),
            )
            preferencesRepository.setLlmRuntimeSettings(runtimeSettings)
            message.value = "Agent and runtime settings updated."
            onSaved()
        }
    }

    fun saveMapsSettings(
        locationContextEnabled: Boolean,
        backtrackingEnabled: Boolean,
        selectedMapPackId: String?,
    ) {
        viewModelScope.launch {
            preferencesRepository.setLocationContextEnabled(locationContextEnabled)
            preferencesRepository.setBacktrackEnabled(backtrackingEnabled)
            val activationResult = if (selectedMapPackId.isNullOrBlank()) {
                mapPackLifecycleManager.clearActivePack()
            } else {
                mapPackLifecycleManager.activatePack(selectedMapPackId)
            }
            message.value = activationResult.message ?: "Map settings saved."
        }
    }

    fun clearMessage() {
        message.value = null
    }

    fun selectLastChatMode(mode: ChatMode) {
        viewModelScope.launch {
            preferencesRepository.setLastChatMode(mode.label)
            message.value = "Default chat mode updated."
        }
    }

    fun saveLlmRuntimeSettings(
        temperatureInput: String,
        topKInput: String,
        topPInput: String,
        minPInput: String,
        repetitionPenaltyInput: String,
        maxOutputTokensInput: String,
        contextSizeOverrideInput: String,
        threadCountInput: String,
        chatTemplateOverride: String,
    ) {
        viewModelScope.launch {
            val currentSettings = uiState.value.preferences.llmRuntime
            val runtimeSettings = parseLlmRuntimeSettings(
                temperatureInput = temperatureInput,
                topKInput = topKInput,
                topPInput = topPInput,
                minPInput = minPInput,
                repetitionPenaltyInput = repetitionPenaltyInput,
                maxOutputTokensInput = maxOutputTokensInput,
                contextSizeOverrideInput = contextSizeOverrideInput,
                threadCountInput = threadCountInput,
                chatTemplateOverride = chatTemplateOverride,
                useMmap = currentSettings.useMmap,
                useMlock = currentSettings.useMlock,
            ) ?: return@launch

            preferencesRepository.setLlmRuntimeSettings(runtimeSettings)
            message.value = "Local runtime settings updated."
        }
    }

    fun toggleLlmUseMmap() {
        viewModelScope.launch {
            val currentSettings = uiState.value.preferences.llmRuntime
            preferencesRepository.setLlmRuntimeSettings(
                currentSettings.copy(useMmap = !currentSettings.useMmap).normalized(),
            )
            message.value = if (!currentSettings.useMmap) {
                "Model mmap loading enabled."
            } else {
                "Model mmap loading disabled."
            }
        }
    }

    fun toggleLlmUseMlock() {
        viewModelScope.launch {
            val currentSettings = uiState.value.preferences.llmRuntime
            preferencesRepository.setLlmRuntimeSettings(
                currentSettings.copy(useMlock = !currentSettings.useMlock).normalized(),
            )
            message.value = if (!currentSettings.useMlock) {
                "Model memory locking enabled."
            } else {
                "Model memory locking disabled."
            }
        }
    }

    fun resetLlmRuntimeSettings() {
        viewModelScope.launch {
            preferencesRepository.setLlmRuntimeSettings(LlmRuntimeSettings())
            message.value = "Runtime settings reset to GGUF and auto defaults."
        }
    }

    fun toggleLocationContextEnabled() {
        viewModelScope.launch {
            val enabled = !uiState.value.preferences.locationContextEnabled
            preferencesRepository.setLocationContextEnabled(enabled)
            message.value = if (enabled) {
                "Location context enabled."
            } else {
                "Location context disabled."
            }
        }
    }

    fun setRetrievalContextEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setRetrievalContextEnabled(enabled)
            message.value = if (enabled) {
                "Knowledge Vault context enabled."
            } else {
                "Knowledge Vault context disabled."
            }
        }
    }

    fun toggleBacktrackEnabled() {
        viewModelScope.launch {
            val enabled = !uiState.value.preferences.backtrackEnabled
            preferencesRepository.setBacktrackEnabled(enabled)
            message.value = if (enabled) {
                "Return-path backtracking enabled."
            } else {
                "Return-path backtracking disabled."
            }
        }
    }

    fun updateMeshUsername(value: String) {
        viewModelScope.launch {
            runCatching { preferencesRepository.setMeshProfile(displayName = value) }
                .onSuccess { message.value = "Insight Mesh username updated." }
                .onFailure { message.value = it.message ?: "Insight Mesh username is invalid." }
        }
    }

    fun toggleMeshLocationSharingEnabled() {
        viewModelScope.launch {
            val enabled = !uiState.value.preferences.meshLocationSharingEnabled
            preferencesRepository.setMeshProfile(locationSharingEnabled = enabled)
            message.value = if (enabled) {
                "Insight Mesh location sharing enabled."
            } else {
                "Insight Mesh location sharing disabled."
            }
        }
    }

    fun toggleMeshPathTrackingEnabled() {
        viewModelScope.launch {
            val enabled = !uiState.value.preferences.meshPathTrackingEnabled
            preferencesRepository.setMeshProfile(pathTrackingEnabled = enabled)
            message.value = if (enabled) {
                "Insight Mesh path tracking enabled."
            } else {
                "Insight Mesh path tracking disabled."
            }
        }
    }

    fun resetMeshCurrentPath() {
        viewModelScope.launch {
            val peerId = uiState.value.preferences.meshLocalPeerId
            if (peerId.isNotBlank()) {
                meshPathPointDao.clearPeer(peerId)
            }
            message.value = "Insight Mesh current path reset."
        }
    }

    fun installPlantIdAssets() {
        viewModelScope.launch {
            preferencesRepository.setPlantIdEnabled(true)
            preferencesRepository.setPlantIdToolEnabled(true)
            plantInstallProgress.value = 0f
            plantInstallLabel.value = "Preparing Insight Plant ID offline data."
            message.value = null
            val installMessage = plantIdAssetManager.installBundledAssets { progress, label ->
                plantInstallProgress.value = progress
                plantInstallLabel.value = label
            }
            if (installMessage.isNotBlank()) {
                plantInstallLabel.value = "Insight Plant ID offline data install failed."
                message.value = installMessage
                return@launch
            }
            plantInstallProgress.value = 1f
            plantInstallLabel.value = "Insight Plant ID ready."
            message.value = "Insight Plant ID offline data is installed and available in chat."
        }
    }

    fun togglePlantIdEnabled() {
        viewModelScope.launch {
            val enabled = !uiState.value.preferences.plantIdEnabled
            preferencesRepository.setPlantIdEnabled(enabled)
            if (!enabled) {
                preferencesRepository.setPlantIdToolEnabled(false)
            }
            message.value = if (enabled) {
                "Insight Plant ID is enabled for chat workflows."
            } else {
                "Insight Plant ID is disabled."
            }
        }
    }

    fun togglePlantIdToolEnabled() {
        viewModelScope.launch {
            val preferences = uiState.value.preferences
            if (preferences.plantIdInstallState != PlantAssetInstallState.Ready) {
                message.value = "Install Insight Plant ID offline data before using this tool."
                return@launch
            }
            if (!preferences.plantIdEnabled) {
                preferencesRepository.setPlantIdEnabled(true)
            }
            val enabled = !preferences.plantIdToolEnabled
            preferencesRepository.setPlantIdToolEnabled(enabled)
            message.value = if (enabled) {
                "Insight Plant ID is armed for qualifying image attachments."
            } else {
                "Insight Plant ID is disarmed."
            }
        }
    }

    fun removePlantIdAssets() {
        viewModelScope.launch {
            val removalMessage = plantIdAssetManager.removeInstalledAssets()
            if (removalMessage.isNotBlank()) {
                message.value = removalMessage
                return@launch
            }
            preferencesRepository.setPlantIdEnabled(false)
            preferencesRepository.setPlantIdToolEnabled(false)
            plantInstallProgress.value = 0f
            plantInstallLabel.value = null
            message.value = "Insight Plant ID offline data removed."
        }
    }

    fun refreshModelPreflight() {
        modelPreflightRefreshToken.value += 1
    }

    fun runModelSmokeTest() {
        viewModelScope.launch {
            val activeAgent = agentRepository.observeActiveAgent().first()
            if (activeAgent == null) {
                message.value = "No active agent is configured."
                return@launch
            }

            runningModelSmokeTest.value = true
            val systemSections = listOfNotNull(
                agentRepository.buildActiveAgentPromptBlock().takeIf { it.isNotBlank() },
            )
            val result = runCatching {
                modelSmokeTestService.run(
                    agent = activeAgent,
                    systemSections = systemSections,
                    runtimeSettings = uiState.value.preferences.llmRuntime,
                )
            }.getOrElse { throwable ->
                ModelSmokeTestResult(
                    success = false,
                    summary = throwable.message ?: "Smoke test failed before the model returned output.",
                )
            }
            activeModelSmokeTest.value = result
            runningModelSmokeTest.value = false
            message.value = result.summary
        }
    }

    fun exportDiagnostics() {
        viewModelScope.launch {
            val generatedAt = System.currentTimeMillis()
            val diagnosticsFile = storageManager.diagnosticsDirectory()
                .resolve("insight-terra-diagnostics-$generatedAt.txt")
            val content = buildDiagnosticsReport(
                state = uiState.value,
                generatedAtEpochMillis = generatedAt,
            )
            runCatching {
                diagnosticsFile.writeText(content)
            }.onSuccess {
                message.value = "Diagnostics exported to ${diagnosticsFile.absolutePath}"
            }.onFailure { throwable ->
                message.value = throwable.message ?: "Diagnostics export failed."
            }
        }
    }

    private fun hydrateFromAgent(agent: AgentSummary) {
        selectedAgentId.value = agent.id
        agentName.value = agent.name
        personaPreset.value = agent.personaPreset
        personaDetails.value = agent.personaDetails
        customInstructions.value = agent.customInstructions
    }

    private fun parseOptionalPositiveInt(value: String): Int? = value.trim()
        .takeIf(String::isNotBlank)
        ?.toIntOrNull()
        ?.takeIf { it > 0 }

    private fun parseLlmRuntimeSettings(
        temperatureInput: String,
        topKInput: String,
        topPInput: String,
        minPInput: String,
        repetitionPenaltyInput: String,
        maxOutputTokensInput: String,
        contextSizeOverrideInput: String,
        threadCountInput: String,
        chatTemplateOverride: String,
        useMmap: Boolean,
        useMlock: Boolean,
    ): LlmRuntimeSettings? {
        val temperature = temperatureInput.trim().toFloatOrNull()
        if (temperature == null) {
            message.value = "Temperature must be a number between 0.0 and 2.0."
            return null
        }
        val topK = parseOptionalPositiveInt(topKInput)
        if (topKInput.isNotBlank() && topK == null) {
            message.value = "top-k must be a whole number."
            return null
        }
        val topP = topPInput.trim().toFloatOrNull()
        if (topP == null) {
            message.value = "top-p must be a number between 0.0 and 1.0."
            return null
        }
        val minP = minPInput.trim().toFloatOrNull()
        if (minP == null) {
            message.value = "min-p must be a number between 0.0 and 1.0."
            return null
        }
        val repetitionPenalty = repetitionPenaltyInput.trim().toFloatOrNull()
        if (repetitionPenalty == null) {
            message.value = "Repetition penalty must be a number between 1.0 and 2.0."
            return null
        }
        val maxOutputTokens = parseOptionalPositiveInt(maxOutputTokensInput)
        if (maxOutputTokensInput.isNotBlank() && maxOutputTokens == null) {
            message.value = "Max output tokens must be a whole number."
            return null
        }
        val contextSizeOverride = parseOptionalPositiveInt(contextSizeOverrideInput)
        if (contextSizeOverrideInput.isNotBlank() && contextSizeOverride == null) {
            message.value = "Context window override must be a whole number."
            return null
        }
        val threadCount = parseOptionalPositiveInt(threadCountInput)
        if (threadCountInput.isNotBlank() && threadCount == null) {
            message.value = "Thread count must be a whole number."
            return null
        }

        return LlmRuntimeSettings(
            temperature = temperature,
            topK = topK ?: com.vasyl.survivalai.core.common.model.defaultLlmTopK,
            topP = topP,
            minP = minP,
            repetitionPenalty = repetitionPenalty,
            maxOutputTokens = maxOutputTokens
                ?: com.vasyl.survivalai.core.common.model.defaultLlmMaxOutputTokens,
            contextSizeOverride = contextSizeOverride,
            threadCount = threadCount,
            chatTemplateOverride = chatTemplateOverride,
            useMmap = useMmap,
            useMlock = useMlock,
        ).normalized()
    }
}

 

internal fun buildDiagnosticsReport(
    state: SettingsUiState,
    generatedAtEpochMillis: Long,
): String = buildString {
    appendLine("INSIGHT TERRA diagnostics")
    appendLine("Generated: ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.MEDIUM).format(Date(generatedAtEpochMillis))}")
    appendLine("Release: ${state.releaseVersion}")
    appendLine()
    appendLine("Preferences")
    appendLine("  Onboarding complete: ${state.preferences.onboardingComplete}")
    appendLine("  Last chat mode: ${state.preferences.lastChatMode}")
    appendLine("  Location context: ${state.preferences.locationContextEnabled}")
    appendLine("  Retrieval context: ${state.preferences.retrievalContextEnabled}")
    appendLine("  Backtrack enabled: ${state.preferences.backtrackEnabled}")
    appendLine("  Selected onboarding map pack: ${state.preferences.selectedMapPackId.ifBlank { "None" }}")
    appendLine("  Selected vision replacement pack: ${state.selectedVisionSupportPackFileName.ifBlank { "None" }}")
    appendLine("  Runtime temperature: ${formatRuntimeFloat(state.preferences.llmRuntime.temperature)}")
    appendLine("  Runtime top-k: ${state.preferences.llmRuntime.topK}")
    appendLine("  Runtime top-p: ${formatRuntimeFloat(state.preferences.llmRuntime.topP)}")
    appendLine("  Runtime min-p: ${formatRuntimeFloat(state.preferences.llmRuntime.minP)}")
    appendLine("  Runtime repetition penalty: ${formatRuntimeFloat(state.preferences.llmRuntime.repetitionPenalty)}")
    appendLine("  Runtime max output tokens: ${state.preferences.llmRuntime.maxOutputTokens}")
    appendLine("  Runtime context override: ${state.preferences.llmRuntime.contextSizeOverride ?: "Auto"}")
    appendLine("  Runtime thread override: ${state.preferences.llmRuntime.threadCount ?: "Auto"}")
    appendLine("  Runtime mmap: ${state.preferences.llmRuntime.useMmap}")
    appendLine("  Runtime mlock: ${state.preferences.llmRuntime.useMlock}")
    appendLine()
    appendLine("Agent")
    appendLine("  Active agent: ${state.activeAgentName.ifBlank { "None" }}")
    appendLine("  Active GGUF: ${state.activeAgentPackFileName.ifBlank { "None" }}")
    appendLine("  Selected agent editor target: ${state.agentName.ifBlank { "None" }}")
    appendLine("  Persona preset: ${state.personaPreset.label}")
    appendLine("  Persona details: ${redactedPresence(state.personaDetails)}")
    appendLine("  Custom instructions: ${redactedPresence(state.customInstructions)}")
    appendLine()
    appendLine("Plant ID")
    appendLine("  Feature enabled: ${state.preferences.plantIdEnabled}")
    appendLine("  Tool armed: ${state.preferences.plantIdToolEnabled}")
    appendLine("  Install state: ${state.preferences.plantIdInstallState.label}")
    appendLine("  Asset version: ${state.preferences.plantIdAssetVersion.ifBlank { "Unknown" }}")
    appendLine("  Asset checksum: ${state.preferences.plantIdAssetChecksum.ifBlank { "Unknown" }}")
    appendLine("  Source channel: ${state.preferences.plantIdAssetSourceChannel.ifBlank { "Unknown" }}")
    appendLine("  Progress: ${(state.plantInstallProgress * 100f).toInt()}%")
    appendLine("  Status label: ${state.plantInstallLabel ?: "None"}")
    appendLine()
    appendLine("Runtime")
    appendLine("  Preflight status: ${state.activeModelPreflight?.status?.label ?: "Unknown"}")
    appendLine("  Preflight summary: ${state.activeModelPreflight?.summary ?: "None"}")
    appendLine("  Runtime summary: ${state.activeModelPreflight?.runtimeSummary ?: "Unknown"}")
    appendLine("  Prompt profile: ${state.activeModelPreflight?.profile?.label ?: "Unknown"}")
    appendLine("  Metadata model name: ${state.activeModelPreflight?.metadata?.modelName ?: "Unknown"}")
    appendLine("  Metadata architecture: ${state.activeModelPreflight?.metadata?.architecture ?: "Unknown"}")
    appendLine("  Effective context window: ${describeRuntimeContextWindow(state.preferences.llmRuntime, state.activeModelPreflight)}")
    appendLine("  Template source: ${describeRuntimeTemplateSource(state.preferences.llmRuntime, state.activeModelPreflight)}")
    appendLine("  Smoke test: ${state.activeModelSmokeTest?.summary ?: "Not run"}")
    appendLine("  Smoke test success: ${state.activeModelSmokeTest?.success ?: false}")
    appendLine()
    appendLine("Catalog")
    appendLine("  Installed agents: ${state.agents.size}")
    appendLine("  Available vision replacement packs: ${state.visionSupportPacks.size}")
    appendLine("  Selected override pack: ${state.selectedVisionSupportPackName.ifBlank { "None" }}")
}

internal fun resolveSelectedVisionSupportPack(
    supportPacks: List<PackSummary>,
    selectedPackId: String,
): PackSummary? {
    if (selectedPackId.isBlank()) {
        return null
    }
    return supportPacks.firstOrNull { it.id == selectedPackId }
}

internal fun formatRuntimeFloat(value: Float): String = String.format(Locale.US, "%.2f", value)

internal fun describeRuntimeContextWindow(
    runtimeSettings: LlmRuntimeSettings,
    preflight: ModelPreflightReport?,
): String = runtimeSettings.contextSizeOverride?.let { "$it tokens (override)" }
    ?: preflight?.metadata?.contextSize?.let { "$it tokens (GGUF)" }
    ?: "Auto"

internal fun describeRuntimeTemplateSource(
    runtimeSettings: LlmRuntimeSettings,
    preflight: ModelPreflightReport?,
): String = when {
    runtimeSettings.chatTemplateOverride.isNotBlank() -> "Settings override"
    !preflight?.metadata?.chatTemplate.isNullOrBlank() -> "Embedded GGUF chat template"
    preflight?.metadataAvailable == true -> "INSIGHT TERRA prompt profile"
    else -> "Filename fallback prompt profile"
}

internal fun redactedPresence(value: String): String = if (value.isBlank()) "None" else "Present (redacted)"

internal fun buildSettingsUiState(
    releaseVersion: String,
    preferences: AppPreferences,
    agents: List<AgentSummary>,
    allPacks: List<PackSummary>,
    vaultDocuments: List<VaultDocumentEntity> = emptyList(),
    supportPacks: List<PackSummary>,
    mapCatalog: OfflineMapCatalogState,
    selectedAgentId: String?,
    agentName: String,
    personaPreset: AgentPersonaPreset,
    personaDetails: String,
    customInstructions: String,
    plantAssetDescriptor: PlantFeatureAssetDescriptor?,
    plantInstallProgress: Float,
    plantInstallLabel: String?,
    activeModelPreflight: ModelPreflightReport?,
    checkingActiveModel: Boolean,
    activeModelSmokeTest: ModelSmokeTestResult?,
    runningModelSmokeTest: Boolean,
    message: String?,
): SettingsUiState {
    val selectedAgent = agents.firstOrNull { it.id == selectedAgentId }
        ?: agents.firstOrNull { it.isActive }
    val activeAgent = agents.firstOrNull { it.isActive }
    val selectedSupportPack = resolveSelectedVisionSupportPack(
        supportPacks = supportPacks,
        selectedPackId = preferences.selectedVisionSupportPackId,
    )
    val mapPacks = mapCatalog.packs.map { it.pack }
    val selectedMapPack = mapCatalog.activePack?.pack

    return SettingsUiState(
        releaseVersion = releaseVersion,
        preferences = preferences,
        agents = agents,
        allPacks = allPacks,
        vaultDocuments = vaultDocuments,
        visionSupportPacks = supportPacks,
        mapPacks = mapPacks,
        selectedAgentId = selectedAgent?.id,
        activeAgentName = activeAgent?.name.orEmpty(),
        activeAgentPackFileName = activeAgent?.packFileName.orEmpty(),
        agentName = agentName,
        personaPreset = personaPreset,
        personaDetails = personaDetails,
        customInstructions = customInstructions,
        selectedPackName = selectedAgent?.packName.orEmpty(),
        selectedPackFileName = selectedAgent?.packFileName.orEmpty(),
        selectedVisionSupportPackId = selectedSupportPack?.id,
        selectedVisionSupportPackName = selectedSupportPack?.title.orEmpty(),
        selectedVisionSupportPackFileName = selectedSupportPack?.fileName.orEmpty(),
        selectedVisionSupportPackLocalPath = selectedSupportPack?.localPath.orEmpty(),
        selectedMapPackName = selectedMapPack?.title.orEmpty(),
        mapCatalog = mapCatalog,
        plantAssetDescriptor = plantAssetDescriptor,
        plantInstallProgress = plantInstallProgress,
        plantInstallLabel = plantInstallLabel,
        activeModelPreflight = activeModelPreflight,
        checkingActiveModel = checkingActiveModel,
        activeModelSmokeTest = activeModelSmokeTest,
        runningModelSmokeTest = runningModelSmokeTest,
        storageUsageBytes = allPacks.sumOf { it.sizeBytes },
        message = message,
    )
}

private fun resolveReleaseVersion(context: Context): String = runCatching {
    @Suppress("DEPRECATION")
    val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
    val versionName = packageInfo.versionName.orEmpty().ifBlank { "unknown" }
    val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        packageInfo.longVersionCode
    } else {
        @Suppress("DEPRECATION")
        packageInfo.versionCode.toLong()
    }
    "v$versionName ($versionCode)"
}.getOrDefault("vunknown")
