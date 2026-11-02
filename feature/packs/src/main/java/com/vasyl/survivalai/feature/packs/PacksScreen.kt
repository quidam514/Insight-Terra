package com.vasyl.survivalai.feature.packs

import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Public
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vasyl.survivalai.core.common.model.AgentPersonaPreset
import com.vasyl.survivalai.core.common.model.AgentSummary
import com.vasyl.survivalai.core.common.model.CompatibleModelFile
import com.vasyl.survivalai.core.common.model.CompatibleModelSummary
import com.vasyl.survivalai.core.common.model.GeneratedMapDownloadJob
import com.vasyl.survivalai.core.common.model.HardwareProfile
import com.vasyl.survivalai.core.common.model.KnowledgeVaultSourceOptionSummary
import com.vasyl.survivalai.core.common.model.MapSourceOptionSummary
import com.vasyl.survivalai.core.common.model.ModelModality
import com.vasyl.survivalai.core.common.model.ModelSetupStatus
import com.vasyl.survivalai.core.common.model.ModelSizeTier
import com.vasyl.survivalai.core.common.model.OfflineMapCatalogState
import com.vasyl.survivalai.core.common.model.PackCategory
import com.vasyl.survivalai.core.common.model.PackSource
import com.vasyl.survivalai.core.common.model.PackStoreDeliveryMode
import com.vasyl.survivalai.core.common.model.PackStoreSummary
import com.vasyl.survivalai.core.common.model.PackSummary
import com.vasyl.survivalai.core.common.model.PackUploadType
import com.vasyl.survivalai.core.common.model.toGeneratedMapDownloadJob
import com.vasyl.survivalai.core.common.model.toPackStoreSummary
import com.vasyl.survivalai.core.common.model.toPackStoreSummary as toKnowledgeVaultPackStoreSummary
import com.vasyl.survivalai.core.common.model.toReadableSize
import com.vasyl.survivalai.core.common.model.toReadableStat
import com.vasyl.survivalai.core.data.preferences.AppPreferencesRepository
import com.vasyl.survivalai.core.data.models.HuggingFaceModelRepository
import com.vasyl.survivalai.core.data.repository.AgentRepository
import com.vasyl.survivalai.core.data.repository.MapPackLifecycleManager
import com.vasyl.survivalai.core.data.repository.PacksRepository
import com.vasyl.survivalai.core.network.repository.PackageStoreFallbackScope
import com.vasyl.survivalai.core.network.repository.PackageStoreRepository
import com.vasyl.survivalai.core.network.repository.PackageStoreSourceMode
import com.vasyl.survivalai.core.network.repository.PackageStoreSourceStatus
import com.vasyl.survivalai.core.ui.components.terraScreenBrush
import com.vasyl.survivalai.core.ui.components.buttons.GhostButton
import com.vasyl.survivalai.core.ui.components.inputs.AppTextField
import com.vasyl.survivalai.core.storage.DeviceCapabilityAnalyzer
import com.vasyl.survivalai.core.ui.components.buttons.PrimaryButton
import com.vasyl.survivalai.core.ui.theme.LocalSpacing
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

const val packsRoute = "packs"
const val insightStoreRoute = "insight-store"
private const val packsViewModelTag = "PacksViewModel"

data class PacksUiState(
    val packs: List<PackSummary> = emptyList(),
    val mapCatalog: OfflineMapCatalogState = OfflineMapCatalogState(),
    val storePacks: List<PackStoreSummary> = emptyList(),
    val packageStoreSourceStatus: PackageStoreSourceStatus? = null,
    val compatibleModels: List<CompatibleModelSummary> = emptyList(),
    val defaultCompatibleModels: List<CompatibleModelSummary> = emptyList(),
    val compatibleModelQuery: String = "",
    val agents: List<AgentSummary> = emptyList(),
    val hardwareProfile: HardwareProfile? = null,
    val loadingStoreCatalog: Boolean = false,
    val loadingCompatibleModels: Boolean = false,
    val compatibleModelDetail: CompatibleModelDetailState? = null,
    val postInstallSetup: PostInstallSetupState? = null,
    val mapSourceSelector: MapSourceSelectorState? = null,
    val knowledgeVaultSourceSelector: KnowledgeVaultSourceSelectorState? = null,
    val generatedMapJobs: List<GeneratedMapDownloadJob> = emptyList(),
    val downloadingPackIds: Set<String> = emptySet(),
    val downloadProgressByPackId: Map<String, Float> = emptyMap(),
    val removingPackIds: Set<String> = emptySet(),
    val message: String? = null,
)

data class MapSourceSelectorState(
    val sourcePack: PackStoreSummary,
    val options: List<MapSourceOptionSummary> = emptyList(),
    val selectedGroupLabel: String? = null,
    val selectedOptionId: String? = null,
    val loading: Boolean = false,
)

data class KnowledgeVaultSourceSelectorState(
    val sourcePack: PackStoreSummary,
    val options: List<KnowledgeVaultSourceOptionSummary> = emptyList(),
    val selectedOptionId: String? = null,
    val loading: Boolean = false,
)

private enum class LlmCatalogSource(val label: String) {
    Published("Published"),
    HuggingFace("Hugging Face"),
}

internal enum class ModelAccessFilter(val label: String) {
    Public("Downloadable"),
}

internal enum class ModelSortOption(val label: String) {
    Recommended("Recommended"),
    Smallest("Smallest"),
    Largest("Largest"),
    Popular("Most popular"),
    Recent("Most recent"),
}

data class CompatibleModelDetailState(
    val model: CompatibleModelSummary,
    val selectedFileId: String = model.compatibleFiles.first().id,
)

data class PostInstallSetupState(
    val packId: String,
    val modelTitle: String,
    val modelFamily: String,
    val modality: ModelModality,
    val recommendationReason: String,
    val fromBenchmarkRecommendation: Boolean,
)

@HiltViewModel
class PacksViewModel @Inject constructor(
    private val packsRepository: PacksRepository,
    private val agentRepository: AgentRepository,
    private val preferencesRepository: AppPreferencesRepository,
    private val mapPackLifecycleManager: MapPackLifecycleManager,
    private val packageStoreRepository: PackageStoreRepository,
    private val huggingFaceModelRepository: HuggingFaceModelRepository,
    private val deviceCapabilityAnalyzer: DeviceCapabilityAnalyzer,
) : ViewModel() {
    private val hardwareProfile = MutableStateFlow<HardwareProfile?>(null)
    private val storePacks = MutableStateFlow<List<PackStoreSummary>>(emptyList())
    private val loadingStoreCatalog = MutableStateFlow(false)
    private val compatibleModels = MutableStateFlow<List<CompatibleModelSummary>>(emptyList())
    private val defaultCompatibleModels = MutableStateFlow<List<CompatibleModelSummary>>(emptyList())
    private val compatibleModelQuery = MutableStateFlow("")
    private val loadingCompatibleModels = MutableStateFlow(false)
    private val compatibleModelDetail = MutableStateFlow<CompatibleModelDetailState?>(null)
    private val postInstallSetup = MutableStateFlow<PostInstallSetupState?>(null)
    private val mapSourceSelector = MutableStateFlow<MapSourceSelectorState?>(null)
    private val knowledgeVaultSourceSelector = MutableStateFlow<KnowledgeVaultSourceSelectorState?>(null)
    private val generatedMapJobs = MutableStateFlow<List<GeneratedMapDownloadJob>>(emptyList())
    private val downloadingPackIds = MutableStateFlow<Set<String>>(emptySet())
    private val downloadProgressByPackId = MutableStateFlow<Map<String, Float>>(emptyMap())
    private val removingPackIds = MutableStateFlow<Set<String>>(emptySet())
    private val message = MutableStateFlow<String?>(null)
    private val activeDownloadJobs = mutableMapOf<String, kotlinx.coroutines.Job>()

    private data class PackStoreUiState(
        val storePacks: List<PackStoreSummary>,
        val packageStoreSourceStatus: PackageStoreSourceStatus,
        val loadingStoreCatalog: Boolean,
        val compatibleModels: List<CompatibleModelSummary>,
        val defaultCompatibleModels: List<CompatibleModelSummary>,
        val compatibleModelQuery: String,
        val loadingCompatibleModels: Boolean,
        val compatibleModelDetail: CompatibleModelDetailState?,
        val postInstallSetup: PostInstallSetupState?,
        val mapSourceSelector: MapSourceSelectorState?,
        val knowledgeVaultSourceSelector: KnowledgeVaultSourceSelectorState?,
        val generatedMapJobs: List<GeneratedMapDownloadJob>,
        val downloadingPackIds: Set<String>,
        val downloadProgressByPackId: Map<String, Float>,
        val removingPackIds: Set<String>,
        val message: String?,
    )

    private data class CompatibleCatalogState(
        val compatibleModels: List<CompatibleModelSummary>,
        val defaultCompatibleModels: List<CompatibleModelSummary>,
        val loadingCompatibleModels: Boolean,
        val compatibleModelDetail: CompatibleModelDetailState?,
    )

    private val compatibleCatalogState = combine(
        compatibleModels,
        defaultCompatibleModels,
        loadingCompatibleModels,
        compatibleModelDetail,
    ) { compatibleModels, defaultCompatibleModels, loadingCompatibleModels, compatibleModelDetail ->
        CompatibleCatalogState(
            compatibleModels = compatibleModels,
            defaultCompatibleModels = defaultCompatibleModels,
            loadingCompatibleModels = loadingCompatibleModels,
            compatibleModelDetail = compatibleModelDetail,
        )
    }

    private val remoteCatalogState = combine(
        storePacks,
        packageStoreRepository.sourceStatus,
        loadingStoreCatalog,
        compatibleCatalogState,
    ) { storePacks, packageStoreSourceStatus, loadingStoreCatalog, compatibleCatalogState ->
        RemoteCatalogState(
            storePacks = storePacks,
            packageStoreSourceStatus = packageStoreSourceStatus,
            loadingStoreCatalog = loadingStoreCatalog,
            compatibleModels = compatibleCatalogState.compatibleModels,
            defaultCompatibleModels = compatibleCatalogState.defaultCompatibleModels,
            loadingCompatibleModels = compatibleCatalogState.loadingCompatibleModels,
            compatibleModelDetail = compatibleCatalogState.compatibleModelDetail,
        )
    }

    private data class RemoteCatalogState(
        val storePacks: List<PackStoreSummary>,
        val packageStoreSourceStatus: PackageStoreSourceStatus,
        val loadingStoreCatalog: Boolean,
        val compatibleModels: List<CompatibleModelSummary>,
        val defaultCompatibleModels: List<CompatibleModelSummary>,
        val loadingCompatibleModels: Boolean,
        val compatibleModelDetail: CompatibleModelDetailState?,
    )

    private val selectionState = combine(
        postInstallSetup,
        mapSourceSelector,
        knowledgeVaultSourceSelector,
        generatedMapJobs,
    ) { postInstallSetup, mapSourceSelector, knowledgeVaultSourceSelector, generatedMapJobs ->
        SelectionState(
            postInstallSetup = postInstallSetup,
            mapSourceSelector = mapSourceSelector,
            knowledgeVaultSourceSelector = knowledgeVaultSourceSelector,
            generatedMapJobs = generatedMapJobs,
        )
    }

    private data class SelectionState(
        val postInstallSetup: PostInstallSetupState?,
        val mapSourceSelector: MapSourceSelectorState?,
        val knowledgeVaultSourceSelector: KnowledgeVaultSourceSelectorState?,
        val generatedMapJobs: List<GeneratedMapDownloadJob>,
    )

    private data class TransferState(
        val compatibleModelQuery: String,
        val downloadingPackIds: Set<String>,
        val downloadProgressByPackId: Map<String, Float>,
        val removingPackIds: Set<String>,
        val message: String?,
    )

    private val basePackStoreUiState = combine(remoteCatalogState, selectionState) { remoteCatalogState, selectionState ->
        PackStoreUiState(
            storePacks = remoteCatalogState.storePacks,
            packageStoreSourceStatus = remoteCatalogState.packageStoreSourceStatus,
            loadingStoreCatalog = remoteCatalogState.loadingStoreCatalog,
            compatibleModels = remoteCatalogState.compatibleModels,
            defaultCompatibleModels = remoteCatalogState.defaultCompatibleModels,
            compatibleModelQuery = "",
            loadingCompatibleModels = remoteCatalogState.loadingCompatibleModels,
            compatibleModelDetail = remoteCatalogState.compatibleModelDetail,
            postInstallSetup = selectionState.postInstallSetup,
            mapSourceSelector = selectionState.mapSourceSelector,
            knowledgeVaultSourceSelector = selectionState.knowledgeVaultSourceSelector,
            generatedMapJobs = selectionState.generatedMapJobs,
            downloadingPackIds = emptySet(),
            downloadProgressByPackId = emptyMap(),
            removingPackIds = emptySet(),
            message = null,
        )
    }

    private val transferState = combine(
        compatibleModelQuery,
        downloadingPackIds,
        downloadProgressByPackId,
        removingPackIds,
        message,
    ) { compatibleModelQuery, downloadingPackIds, downloadProgressByPackId, removingPackIds, message ->
        TransferState(
            compatibleModelQuery = compatibleModelQuery,
            downloadingPackIds = downloadingPackIds,
            downloadProgressByPackId = downloadProgressByPackId,
            removingPackIds = removingPackIds,
            message = message,
        )
    }

    private val packStoreUiState = combine(
        basePackStoreUiState,
        transferState,
    ) { baseState, transferState ->
        baseState.copy(
            compatibleModelQuery = transferState.compatibleModelQuery,
            downloadingPackIds = transferState.downloadingPackIds,
            downloadProgressByPackId = transferState.downloadProgressByPackId,
            removingPackIds = transferState.removingPackIds,
            message = transferState.message,
        )
    }

    val uiState: StateFlow<PacksUiState> = combine(
        packsRepository.observePacks(),
        agentRepository.observeAgents(),
        hardwareProfile,
        packStoreUiState,
        mapPackLifecycleManager.observeCatalogState(),
    ) { packs, agents, hardware, packStoreUiState, mapCatalog ->
        PacksUiState(
            packs = packs,
            mapCatalog = mapCatalog,
            storePacks = packStoreUiState.storePacks,
            packageStoreSourceStatus = packStoreUiState.packageStoreSourceStatus,
            compatibleModels = packStoreUiState.compatibleModels,
            defaultCompatibleModels = packStoreUiState.defaultCompatibleModels,
            compatibleModelQuery = packStoreUiState.compatibleModelQuery,
            agents = agents,
            hardwareProfile = hardware,
            loadingStoreCatalog = packStoreUiState.loadingStoreCatalog,
            loadingCompatibleModels = packStoreUiState.loadingCompatibleModels,
            compatibleModelDetail = packStoreUiState.compatibleModelDetail,
            postInstallSetup = packStoreUiState.postInstallSetup,
            mapSourceSelector = packStoreUiState.mapSourceSelector,
            knowledgeVaultSourceSelector = packStoreUiState.knowledgeVaultSourceSelector,
            generatedMapJobs = packStoreUiState.generatedMapJobs,
            downloadingPackIds = packStoreUiState.downloadingPackIds,
            downloadProgressByPackId = packStoreUiState.downloadProgressByPackId,
            removingPackIds = packStoreUiState.removingPackIds,
            message = packStoreUiState.message,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PacksUiState())

    init {
        viewModelScope.launch {
            packsRepository.seedDefaultsIfEmpty()
            agentRepository.seedDefaultAgent()
            refreshHardware()
            refreshStoreCatalog()
            refreshCompatibleModelCatalog(forceRefresh = true)
        }
    }

    fun refreshHardware() {
        hardwareProfile.value = deviceCapabilityAnalyzer.analyze()
        if (compatibleModels.value.isNotEmpty()) {
            refreshCompatibleModelCatalog(forceRefresh = false)
        }
    }

    fun refreshCompatibleModelCatalog(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            val profile = hardwareProfile.value ?: deviceCapabilityAnalyzer.analyze().also {
                hardwareProfile.value = it
            }
            loadingCompatibleModels.value = true
            runCatching {
                val activeQuery = compatibleModelQuery.value.trim()
                val baselineCatalog = if (forceRefresh || defaultCompatibleModels.value.isEmpty()) {
                    runCatching {
                        huggingFaceModelRepository.fetchCompatibleCatalog(
                            hardwareProfile = profile,
                            forceRefresh = forceRefresh,
                        )
                    }.onSuccess { defaultCompatibleModels.value = it }
                        .getOrElse { throwable ->
                            if (activeQuery.isBlank()) {
                                throw throwable
                            }
                            defaultCompatibleModels.value
                        }
                } else {
                    defaultCompatibleModels.value
                }
                if (activeQuery.isBlank()) {
                    baselineCatalog
                } else {
                    huggingFaceModelRepository.searchCompatibleCatalog(
                        hardwareProfile = profile,
                        query = activeQuery,
                        forceRefresh = forceRefresh,
                    )
                }
            }.onSuccess { catalog ->
                compatibleModels.value = catalog
            }.onFailure { throwable ->
                message.value = throwable.message ?: "Compatible Hugging Face model refresh failed."
            }
            loadingCompatibleModels.value = false
        }
    }

    fun updateCompatibleModelQuery(value: String) {
        compatibleModelQuery.value = value
    }

    fun clearCompatibleModelQuery() {
        compatibleModelQuery.value = ""
        refreshCompatibleModelCatalog(forceRefresh = true)
    }

    fun searchCompatibleModelCatalog() {
        refreshCompatibleModelCatalog(forceRefresh = true)
    }

    fun clearMessage() {
        message.value = null
    }

    fun refreshStoreCatalog() {
        viewModelScope.launch {
            loadingStoreCatalog.value = true
            runCatching {
                packageStoreRepository.fetchCatalog()
            }.onSuccess { catalog ->
                storePacks.value = catalog
            }.onFailure { throwable ->
                message.value = throwable.message ?: "INSIGHT TERRA Package Store refresh failed."
            }
            loadingStoreCatalog.value = false
        }
    }

    fun importPack(type: PackUploadType, uri: Uri) {
        viewModelScope.launch {
            val result = packsRepository.importPack(type, uri)
            message.value = if (result.isSuccess) {
                result.successMessage ?: "${type.label} copied into local app storage."
            } else {
                result.errorMessage
            }
        }
    }

    fun createAgent(
        packId: String,
        name: String,
        personaPreset: AgentPersonaPreset,
        personaDetails: String,
        customInstructions: String,
    ) {
        viewModelScope.launch {
            agentRepository.createAgent(
                packId = packId,
                name = name,
                personaPreset = personaPreset,
                personaDetails = personaDetails,
                customInstructions = customInstructions,
            )
            packsRepository.updatePackSetupStatus(packId, ModelSetupStatus.Configured)
            postInstallSetup.value = null
            message.value = "Custom agent created and activated."
        }
    }

    fun openCompatibleModelDetail(repoId: String) {
        compatibleModels.value.firstOrNull { it.repoId == repoId }?.let { model ->
            compatibleModelDetail.value = CompatibleModelDetailState(model = model)
        }
    }

    fun dismissCompatibleModelDetail() {
        compatibleModelDetail.value = null
    }

    fun selectCompatibleModelFile(fileId: String) {
        val detail = compatibleModelDetail.value ?: return
        if (detail.model.compatibleFiles.none { it.id == fileId }) return
        compatibleModelDetail.value = detail.copy(selectedFileId = fileId)
    }

    fun dismissPostInstallSetup() {
        val packId = postInstallSetup.value?.packId
        postInstallSetup.value = null
        if (packId != null) {
            viewModelScope.launch {
                packsRepository.updatePackSetupStatus(packId, ModelSetupStatus.Skipped)
            }
        }
    }

    fun useVisionSupportPack(packId: String) {
        viewModelScope.launch {
            preferencesRepository.setSelectedVisionSupportPackId(packId)
            packsRepository.updatePackSetupStatus(packId, ModelSetupStatus.Configured)
            postInstallSetup.value = null
            message.value = "Shared vision support model updated."
        }
    }

    fun downloadCompatibleModelSelectedFile(fromBenchmarkRecommendation: Boolean = false) {
        val detail = compatibleModelDetail.value ?: return
        val selectedFile = detail.model.compatibleFiles.firstOrNull { it.id == detail.selectedFileId } ?: return
        val pack = selectedFile.toPackStoreSummary(detail.model)
        if (!ensureSufficientStorageForDownload(pack, detail.model.displayName)) {
            return
        }
        downloadAndInstallPack(
            pack = pack,
            source = PackSource.HuggingFace,
            remoteRepoId = detail.model.repoId,
            modality = detail.model.modality,
            fitTier = detail.model.fitTier,
            recommendationReason = detail.model.recommendationReason,
            sourceRevision = "main",
            modelFamily = detail.model.modelFamily,
            quantization = selectedFile.quantization,
            benchmarkRecommended = fromBenchmarkRecommendation,
            onInstalled = {
                compatibleModelDetail.value = null
                postInstallSetup.value = detail.model.toPostInstallSetupState(
                    selectedFile = selectedFile,
                    fromBenchmarkRecommendation = fromBenchmarkRecommendation,
                )
                if (detail.model.modality == ModelModality.Text) {
                    "${detail.model.displayName} downloaded. Set up a persona to make it your active assistant."
                } else {
                    "${detail.model.displayName} downloaded. Choose whether to use it as the shared vision support stack."
                }
            },
        )
    }

    fun cancelDownload(packId: String) {
        // Keep the owner registered until its coroutine reaches identity-checked cleanup.
        // This prevents cancellation from leaving the progress state stuck and blocks a
        // retry while the cancelled request may still be unwinding blocking I/O.
        activeDownloadJobs[packId]?.cancel()
    }

    fun downloadStorePack(packId: String) {
        val pack = storePacks.value.firstOrNull { it.id == packId } ?: return
        downloadAndInstallPack(
            pack = pack,
            onInstalled = {
                agentRepository.seedDefaultAgent()
                "${pack.title} downloaded from Package Store."
            },
        )
    }

    fun openMapSourceSelector(packId: String) {
        val sourcePack = storePacks.value.firstOrNull {
            it.id == packId &&
                it.deliveryMode == PackStoreDeliveryMode.ExternalCatalog &&
                it.category == PackCategory.Maps
        } ?: return
        viewModelScope.launch {
            mapSourceSelector.value = MapSourceSelectorState(
                sourcePack = sourcePack,
                loading = true,
            )
            runCatching {
                packageStoreRepository.fetchMapSourceOptions(packId)
            }.onSuccess { options ->
                val initialGroupLabel = options.map(MapSourceOptionSummary::groupLabel).distinct().firstOrNull()
                mapSourceSelector.value = MapSourceSelectorState(
                    sourcePack = sourcePack,
                    options = options,
                    selectedGroupLabel = initialGroupLabel,
                    selectedOptionId = initialGroupLabel?.let { options.firstOptionIdForGroup(it) },
                    loading = false,
                )
                if (options.isEmpty()) {
                    message.value = "No downloadable map options are currently published for ${sourcePack.title}."
                }
            }.onFailure { throwable ->
                mapSourceSelector.value = null
                message.value = throwable.message ?: "Map source options could not be loaded."
            }
        }
    }

    fun dismissMapSourceSelector() {
        mapSourceSelector.value = null
    }

    fun selectMapSourceGroup(groupLabel: String) {
        val selector = mapSourceSelector.value ?: return
        if (selector.options.none { it.groupLabel == groupLabel }) return
        mapSourceSelector.value = selector.copy(
            selectedGroupLabel = groupLabel,
            selectedOptionId = selector.options.firstOptionIdForGroup(groupLabel),
        )
    }

    fun openKnowledgeVaultSourceSelector(packId: String) {
        val sourcePack = storePacks.value.firstOrNull {
            it.id == packId &&
                it.deliveryMode == PackStoreDeliveryMode.ExternalCatalog &&
                it.category == PackCategory.KnowledgeVault
        } ?: return
        viewModelScope.launch {
            knowledgeVaultSourceSelector.value = KnowledgeVaultSourceSelectorState(
                sourcePack = sourcePack,
                loading = true,
            )
            runCatching {
                packageStoreRepository.fetchKnowledgeVaultSourceOptions(packId)
            }.onSuccess { options ->
                knowledgeVaultSourceSelector.value = KnowledgeVaultSourceSelectorState(
                    sourcePack = sourcePack,
                    options = options,
                    selectedOptionId = options.firstOrNull()?.id,
                    loading = false,
                )
                if (options.isEmpty()) {
                    message.value = "No downloadable Wikipedia ZIM options are currently published for ${sourcePack.title}."
                }
            }.onFailure { throwable ->
                knowledgeVaultSourceSelector.value = null
                message.value = throwable.message ?: "Knowledge Vault source options could not be loaded."
            }
        }
    }

    fun dismissKnowledgeVaultSourceSelector() {
        knowledgeVaultSourceSelector.value = null
    }

    fun selectKnowledgeVaultSourceOption(optionId: String) {
        val selector = knowledgeVaultSourceSelector.value ?: return
        if (selector.options.none { it.id == optionId }) return
        knowledgeVaultSourceSelector.value = selector.copy(selectedOptionId = optionId)
    }

    fun downloadSelectedKnowledgeVaultSource() {
        val selector = knowledgeVaultSourceSelector.value ?: return
        val selectedOption = selector.options.firstOrNull { it.id == selector.selectedOptionId } ?: return
        val generatedPack = selectedOption.toKnowledgeVaultPackStoreSummary()
        downloadAndInstallPack(
            pack = generatedPack,
            onInstalled = {
                knowledgeVaultSourceSelector.value = null
                "${selectedOption.title} downloaded into the local Knowledge Vault."
            },
        )
    }

    fun selectMapSourceOption(optionId: String) {
        val selector = mapSourceSelector.value ?: return
        val option = selector.options.firstOrNull { it.id == optionId } ?: return
        mapSourceSelector.value = selector.copy(
            selectedGroupLabel = option.groupLabel,
            selectedOptionId = optionId,
        )
    }

    fun createMapDownloadJob() {
        val selector = mapSourceSelector.value ?: return
        val selectedOption = selector.options.firstOrNull { it.id == selector.selectedOptionId } ?: return
        val job = selectedOption.toGeneratedMapDownloadJob()
        generatedMapJobs.value = (generatedMapJobs.value.filterNot { it.packId == job.packId } + job)
            .sortedBy(GeneratedMapDownloadJob::title)
        mapSourceSelector.value = null
        message.value = "${job.title} is ready as a downloadable boundary-overlay job."
    }

    fun dismissGeneratedMapJob(packId: String) {
        if (packId in downloadingPackIds.value || activeDownloadJobs.containsKey(packId)) {
            message.value = "Cancel the active map download before dismissing this generated job."
            return
        }
        generatedMapJobs.value = generatedMapJobs.value.filterNot { it.packId == packId }
    }

    fun downloadGeneratedMapJob(packId: String) {
        val job = generatedMapJobs.value.firstOrNull { it.packId == packId } ?: return
        val generatedPack = job.toPackStoreSummary()
        downloadAndInstallPack(
            pack = generatedPack,
            onInstalled = {
                "${job.title} downloaded and installed as a local boundary-overlay package."
            },
        )
    }

    private fun downloadAndInstallPack(
        pack: PackStoreSummary,
        source: PackSource = PackSource.PackageStore,
        remoteRepoId: String = "",
        modality: ModelModality? = null,
        fitTier: com.vasyl.survivalai.core.common.model.ModelFitTier? = null,
        recommendationReason: String = "",
        sourceRevision: String = "",
        modelFamily: String = "",
        quantization: String = "",
        benchmarkRecommended: Boolean = false,
        onInstalled: suspend () -> String,
    ) {
        // A pack can be requested more than once before the first coroutine reaches its
        // first suspension (for example, from a double tap). Keep the first request as
        // the owner of this pack until it completes or is cancelled.
        if (!canStartPackDownload(activeDownloadJobs[pack.id])) return

        // Register before starting so even a fast-failing request owns cleanup correctly.
        val job = viewModelScope.launch(start = kotlinx.coroutines.CoroutineStart.LAZY) {
            if (!ensureSufficientStorageForDownload(pack, pack.title)) {
                return@launch
            }
            downloadingPackIds.value = downloadingPackIds.value + pack.id
            downloadProgressByPackId.value = downloadProgressByPackId.value + (pack.id to indeterminateDownloadProgress)
            val result = runCatching {
                val downloadedFile = packageStoreRepository.downloadToCache(pack) { downloadedBytes, totalBytes ->
                    val progress = downloadProgressFraction(downloadedBytes, totalBytes)
                    downloadProgressByPackId.value = downloadProgressByPackId.value + (pack.id to progress)
                }
                try {
                    packsRepository.installPackageStorePack(
                        pack = pack,
                        downloadedFile = downloadedFile,
                        source = source,
                        remoteRepoId = remoteRepoId,
                        modality = modality,
                        fitTier = fitTier,
                        recommendationReason = recommendationReason,
                        sourceRevision = sourceRevision,
                        modelFamily = modelFamily,
                        quantization = quantization,
                        benchmarkRecommended = benchmarkRecommended,
                    )
                } finally {
                    downloadedFile.deleteDownloadedPayload()
                }
            }
            // A cancelled/finished request must not remove a newer retry's job entry.
            if (activeDownloadJobs[pack.id] === coroutineContext[kotlinx.coroutines.Job]) {
                downloadingPackIds.value = downloadingPackIds.value - pack.id
                downloadProgressByPackId.value = downloadProgressByPackId.value - pack.id
                activeDownloadJobs.remove(pack.id)
            }

            result.onSuccess { installResult ->
                if (installResult.isSuccess) {
                    message.value = installResult.successMessage ?: onInstalled()
                } else {
                    message.value = installResult.errorMessage
                }
            }.onFailure { throwable ->
                Log.e(
                    packsViewModelTag,
                    "Package download/install failed for ${pack.id} (${pack.title}).",
                    throwable,
                )
                message.value = if (throwable is kotlinx.coroutines.CancellationException) {
                    "Download cancelled."
                } else {
                    throwable.message ?: "Package download failed."
                }
            }
        }
        activeDownloadJobs[pack.id] = job
        job.start()
    }

    fun removeLocalPack(packId: String) {
        val pack = uiState.value.packs.firstOrNull { it.id == packId } ?: return
        viewModelScope.launch {
            removingPackIds.value = removingPackIds.value + packId
            try {
                val preferences = preferencesRepository.observePreferences().first()
                val removalMessage = packsRepository.removePack(packId)
                if (removalMessage.isNotBlank()) {
                    message.value = removalMessage
                    return@launch
                }

                if (preferences.selectedVisionSupportPackId == packId) {
                    preferencesRepository.setSelectedVisionSupportPackId("")
                }
                if (preferences.selectedMapPackId == packId) {
                    mapPackLifecycleManager.reconcileSelection()
                }

                val removedAgents = if (pack.category == PackCategory.Llm) {
                    agentRepository.onPackRemoved(packId)
                } else {
                    0
                }

                message.value = buildString {
                    append("${pack.title} removed from local storage.")
                    if (removedAgents > 0) {
                        append(' ')
                        append("$removedAgents agent configuration(s) using that model were removed.")
                    }
                }
            } catch (throwable: Throwable) {
                message.value = throwable.message ?: "Package was removed, but cleanup of dependent settings failed."
            } finally {
                removingPackIds.value = removingPackIds.value - packId
            }
        }
    }

    private fun ensureSufficientStorageForDownload(pack: PackStoreSummary, title: String): Boolean {
        val requiredBytes = estimatedRequiredAppBytes(pack)
        if (requiredBytes <= 0L || hasSufficientStorage(requiredBytes)) {
            return true
        }
        message.value = "Not enough free app storage is currently available to stage and install $title. Need about ${requiredBytes.toReadableSize()} free."
        return false
    }

    private fun hasSufficientStorage(requiredBytes: Long): Boolean {
        val freeStorageBytes = (hardwareProfile.value?.freeStorageGb ?: return true) * 1024.0 * 1024.0 * 1024.0
        return freeStorageBytes >= requiredBytes.toDouble()
    }
}

private fun File.deleteDownloadedPayload() {
    if (!exists()) return
    if (isDirectory) {
        deleteRecursively()
    } else {
        delete()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PacksScreen(viewModel: PacksViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsState()
    val spacing = LocalSpacing.current
    val context = LocalContext.current
    var selectedCategory by rememberSaveable { mutableStateOf(PackCategory.Llm) }
    var uploadSheetOpen by remember { mutableStateOf(false) }
    var builderSheetOpen by remember { mutableStateOf(false) }
    var pendingUploadType by remember { mutableStateOf(PackUploadType.Llm) }
    var builderName by rememberSaveable { mutableStateOf("") }
    var builderPersonaPreset by rememberSaveable { mutableStateOf(AgentPersonaPreset.Survivalist) }
    var builderPersonaDetails by rememberSaveable { mutableStateOf(AgentPersonaPreset.Survivalist.summary) }
    var builderInstructions by rememberSaveable { mutableStateOf("") }
    val sharedSupportPacks = uiState.packs.filter(::isVisionSupportPack)
    val llmPacks = uiState.packs.filter { pack ->
        pack.category == PackCategory.Llm && !isVisionSupportPack(pack)
    }
    var selectedBuilderPackId by rememberSaveable { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        } catch (_: SecurityException) {
        }
        viewModel.importPack(pendingUploadType, uri)
    }

    if (uploadSheetOpen) {
        ModalBottomSheet(onDismissRequest = { uploadSheetOpen = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.lg, vertical = spacing.md),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                Text(
                    text = "Select upload target",
                    style = MaterialTheme.typography.headlineSmall,
                )
                PackUploadType.entries.forEach { type ->
                    PackUploadRow(
                        type = type,
                        onClick = {
                            pendingUploadType = type
                            uploadSheetOpen = false
                            picker.launch(arrayOf("*/*"))
                        },
                    )
                }
            }
        }
    }

    if (builderSheetOpen) {
        ModalBottomSheet(onDismissRequest = { builderSheetOpen = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.lg, vertical = spacing.md),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                Text(
                    text = "Agent Builder",
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    text = "Select a base instruct GGUF pack, name the agent, choose a persona, and add any custom instruction prompt. Vision support stays behind the active instruct agent, and the shared support model can be changed later in Settings.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                sharedSupportPacks.forEach { supportPack ->
                    PackCard(
                        title = "Shared Support Model",
                        subtitle = supportPack.description,
                        metadata = "${supportPack.fileName} | ${supportPack.status.label} | ${supportPack.sizeBytes.toReadableSize()}",
                        footer = "This support stack is never selected as a base agent. Vision requests are routed through the active instruct agent.\nLocal path ${supportPack.localPath}",
                    )
                }
                llmPacks.forEach { pack ->
                    CategoryPill(
                        label = pack.title,
                        selected = selectedBuilderPackId == pack.id,
                        onClick = { selectedBuilderPackId = pack.id },
                    )
                }
                AppTextField(
                    value = builderName,
                    onValueChange = { builderName = it },
                    label = "Agent name",
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Text(
                    text = "Persona preset",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    AgentPersonaPreset.entries.forEach { preset ->
                        CategoryPill(
                            modifier = Modifier.weight(1f),
                            label = preset.label,
                            selected = builderPersonaPreset == preset,
                            onClick = {
                                builderPersonaPreset = preset
                                if (builderPersonaDetails.isBlank() || builderPersonaDetails == builderPersonaPreset.summary) {
                                    builderPersonaDetails = preset.summary
                                }
                            },
                        )
                    }
                }
                AppTextField(
                    value = builderPersonaDetails,
                    onValueChange = { builderPersonaDetails = it },
                    label = "Persona details",
                    modifier = Modifier.fillMaxWidth(),
                )
                AppTextField(
                    value = builderInstructions,
                    onValueChange = { builderInstructions = it },
                    label = "Custom instruction prompt",
                    modifier = Modifier.fillMaxWidth(),
                )
                PrimaryButton(
                    text = "Create Agent",
                    onClick = {
                        val packId = selectedBuilderPackId ?: llmPacks.firstOrNull()?.id ?: return@PrimaryButton
                        viewModel.createAgent(
                            packId = packId,
                            name = builderName.trim().ifBlank { "Custom Agent" },
                            personaPreset = builderPersonaPreset,
                            personaDetails = builderPersonaDetails.trim().ifBlank { builderPersonaPreset.summary },
                            customInstructions = builderInstructions.trim(),
                        )
                        builderSheetOpen = false
                        builderName = ""
                        builderPersonaPreset = AgentPersonaPreset.Survivalist
                        builderPersonaDetails = AgentPersonaPreset.Survivalist.summary
                        builderInstructions = ""
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(terraScreenBrush())
            .padding(spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        PackCard(
            title = "Local package manager",
            subtitle = "Manage offline models, knowledge packs, and map assets already stored on this device.",
            metadata = buildString {
                append("${uiState.packs.size} local package(s)")
                append(" | ")
                append("${uiState.agents.size} saved agent profile(s)")
            },
        )

        HardwareTelemetry(
            hardwareProfile = uiState.hardwareProfile,
            onRefresh = viewModel::refreshHardware,
        )

        Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
            PackCategory.entries.forEach { category ->
                CategoryPill(
                    modifier = Modifier.weight(1f),
                    label = category.label,
                    selected = selectedCategory == category,
                    onClick = { selectedCategory = category },
                )
            }
        }

        uiState.message?.let { message ->
            InsightMessageCard(
                message = message,
                onDismiss = viewModel::clearMessage,
            )
        }

        PrimaryButton(
            text = "Import Local Package",
            onClick = { uploadSheetOpen = true },
            modifier = Modifier.fillMaxWidth(),
        )

        LazyColumn(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            val packs = if (selectedCategory == PackCategory.Maps) {
                uiState.mapCatalog.packs.map { it.pack }
            } else {
                uiState.packs.filter { it.category == selectedCategory }
            }
            item {
                PackCard(
                    title = when (selectedCategory) {
                        PackCategory.Llm -> "Local model containers"
                        PackCategory.KnowledgeVault -> "Local knowledge containers"
                        PackCategory.Maps -> "Local map containers"
                    },
                    subtitle = "Installed or imported packages available for offline use on this device.",
                    metadata = if (packs.isEmpty()) {
                        "Nothing installed in this section yet."
                    } else {
                        "${packs.size} package(s) available locally."
                    },
                )
            }
            if (packs.isEmpty()) {
                item {
                    PackCard(
                        title = selectedCategory.label,
                        subtitle = "No local packages are registered here yet. Use the catalog or import a local file.",
                        metadata = "Expected import: ${
                            when (selectedCategory) {
                                PackCategory.Llm -> ".gguf"
                                PackCategory.KnowledgeVault -> ".zim"
                                PackCategory.Maps -> "custom map package"
                            }
                        }",
                    )
                }
            } else {
                items(packs) { pack ->
                    val mapPackState = if (selectedCategory == PackCategory.Maps) {
                        uiState.mapCatalog.packs.firstOrNull { it.pack.id == pack.id }
                    } else {
                        null
                    }
                    PackCard(
                        title = pack.title,
                        subtitle = pack.description,
                        metadata = if (mapPackState != null) {
                            "${pack.fileName} | ${mapPackState.lifecycleStatus.label} | ${pack.sizeBytes.toReadableSize()} | ${pack.formatSpec}"
                        } else {
                            "${pack.fileName} | ${pack.status.label} | ${pack.sizeBytes.toReadableSize()} | ${pack.formatSpec}"
                        },
                        footer = buildString {
                            append("Source ${pack.source.label} | Fit ${pack.hardwareFit}")
                            if (mapPackState != null) {
                                append("\nValidation: ")
                                append(
                                    mapPackState.descriptor.validationErrors.firstOrNull()
                                        ?: mapPackState.descriptor.validationWarnings.firstOrNull()
                                        ?: "render-ready",
                                )
                            }
                            append("\nLocal path ${pack.localPath}")
                        },
                        actionText = if (pack.id in uiState.removingPackIds) "Removing Local Package" else "Remove Local Package",
                        actionEnabled = pack.id !in uiState.removingPackIds,
                        onAction = { viewModel.removeLocalPack(pack.id) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InsightStoreScreen(viewModel: PacksViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsState()
    val spacing = LocalSpacing.current
    val context = LocalContext.current
    var selectedCategory by rememberSaveable { mutableStateOf(PackCategory.Llm) }
    var llmCatalogSource by rememberSaveable { mutableStateOf(LlmCatalogSource.Published) }
    var selectedPublishedChatPackId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedPublishedVisionPackId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedModelModality by rememberSaveable { mutableStateOf(ModelModality.Text) }
    var selectedFamily by rememberSaveable { mutableStateOf("All") }
    var selectedSizeTier by rememberSaveable { mutableStateOf("All") }
    var selectedQuantization by rememberSaveable { mutableStateOf("All") }
    var selectedLicense by rememberSaveable { mutableStateOf("All") }
    var accessFilter by rememberSaveable { mutableStateOf(ModelAccessFilter.Public) }
    var recommendedOnly by rememberSaveable { mutableStateOf(false) }
    var installedOnly by rememberSaveable { mutableStateOf(false) }
    var selectedSort by rememberSaveable { mutableStateOf(ModelSortOption.Recommended) }
    var pendingCatalogUploadType by rememberSaveable { mutableStateOf(PackUploadType.KnowledgeVault) }
    val benchmarkCatalog = uiState.defaultCompatibleModels.ifEmpty { uiState.compatibleModels }
    val compatibleModels = uiState.compatibleModels.applyFilters(
        searchQuery = "",
        modality = selectedModelModality,
        family = selectedFamily,
        sizeTier = selectedSizeTier,
        quantization = selectedQuantization,
        license = selectedLicense,
        accessFilter = accessFilter,
        recommendedOnly = recommendedOnly,
        installedOnly = installedOnly,
        installedPacks = uiState.packs,
    ).sortedFor(selectedSort)
    val alternativeCompatibleModels = deriveAlternativeCompatibleModels(
        searchQuery = uiState.compatibleModelQuery,
        fallbackCatalog = uiState.defaultCompatibleModels,
        modality = selectedModelModality,
        family = selectedFamily,
        sizeTier = selectedSizeTier,
        quantization = selectedQuantization,
        license = selectedLicense,
        accessFilter = accessFilter,
        recommendedOnly = recommendedOnly,
        installedOnly = installedOnly,
        installedPacks = uiState.packs,
        sort = selectedSort,
    )
    val benchmarkTextModels = benchmarkCatalog
        .filter { it.modality == ModelModality.Text }
        .sortedFor(ModelSortOption.Recommended)
        .take(3)
    val benchmarkVisionModels = benchmarkCatalog
        .filter { it.modality == ModelModality.Vision }
        .sortedFor(ModelSortOption.Recommended)
        .take(3)
    val publishedChatStorePacks = uiState.storePacks
        .filter {
            it.category == PackCategory.Llm &&
                it.deliveryMode == PackStoreDeliveryMode.DirectDownload &&
                !isVisionSupportPack(it)
        }
        .sortedBy { it.sizeBytes }
    val publishedVisionSupportPacks = uiState.storePacks
        .filter {
            it.category == PackCategory.Llm &&
                it.deliveryMode == PackStoreDeliveryMode.DirectDownload &&
                isVisionSupportPack(it)
        }
        .sortedBy { it.sizeBytes }
    val knowledgeVaultCatalogPacks = uiState.storePacks.filter { it.category == PackCategory.KnowledgeVault }
    val mapCatalogPacks = uiState.storePacks.filter { it.category == PackCategory.Maps }
    val selectedPublishedChatPack = publishedChatStorePacks.firstOrNull { it.id == selectedPublishedChatPackId }
        ?: publishedChatStorePacks.firstOrNull()
    val selectedPublishedVisionPack = publishedVisionSupportPacks.firstOrNull { it.id == selectedPublishedVisionPackId }
        ?: publishedVisionSupportPacks.firstOrNull()

    val catalogPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        } catch (_: SecurityException) {
        }
        viewModel.importPack(pendingCatalogUploadType, uri)
    }

    uiState.mapSourceSelector?.let { selector ->
        ModalBottomSheet(onDismissRequest = viewModel::dismissMapSourceSelector) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.lg, vertical = spacing.md),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                Text(
                    text = "Map Source Selector",
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    text = "For North America, choose Canada or United States and then download the full country or a specific province/state boundary overlay. Outside North America, downloads are published as country overlays. These installs render administrative boundaries on the offline tactical grid, not full road-by-road basemaps.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                PackCard(
                    title = selector.sourcePack.title,
                    subtitle = selector.sourcePack.description,
                    metadata = "${selector.sourcePack.providerLabel} | ${selector.options.size} downloadable option(s)",
                )
                when {
                    selector.loading -> {
                        PackCard(
                            title = "Loading source regions",
                            subtitle = "The store is fetching published country and province/state presets for this upstream provider.",
                            metadata = "Please wait...",
                        )
                    }

                    selector.options.isEmpty() -> {
                        PackCard(
                            title = "No options published",
                            subtitle = "No downloadable presets are currently configured for this map source.",
                        metadata = "Add region presets in the INSIGHT TERRA Package Store catalog and refresh this source.",
                        )
                    }

                    else -> {
                        val groupedOptions = selector.options.groupOptionsForSelector()
                        CatalogDropdownCard(
                            title = "Country or region",
                            helperText = "Pick the first map source region before choosing the exact download scope.",
                            selectedLabel = selector.selectedGroupLabel ?: "Choose country or region",
                            options = groupedOptions.map { group ->
                                group.label to "${group.label} | ${group.summary}"
                            },
                            onSelect = viewModel::selectMapSourceGroup,
                        )

                        selector.selectedGroupLabel?.let { groupLabel ->
                            val selectedGroup = groupedOptions.firstOrNull { it.label == groupLabel }
                            val groupOptions = selector.options.filter { it.groupLabel == groupLabel }
                            if (selectedGroup != null && groupOptions.isNotEmpty()) {
                                val selectedOption = groupOptions.firstOrNull { it.id == selector.selectedOptionId }
                                CatalogDropdownCard(
                                    title = if (selectedGroup.hasSubdivisions) {
                                        "Download scope"
                                    } else {
                                        "Country package"
                                    },
                                    helperText = if (selectedGroup.hasSubdivisions) {
                                        "Choose the full country package or a province or state overlay."
                                    } else {
                                        "A single country overlay is available for this source."
                                    },
                                    selectedLabel = selectedOption?.let(::mapSourceOptionDropdownLabel)
                                        ?: "Choose download scope",
                                    options = groupOptions.map { option ->
                                        option.id to mapSourceOptionDropdownLabel(option)
                                    },
                                    onSelect = viewModel::selectMapSourceOption,
                                )
                            }
                        }

                        val selectedOption = selector.options.firstOrNull { it.id == selector.selectedOptionId }
                        selectedOption?.let { option ->
                            PackCard(
                                title = "Selected Download Job",
                                subtitle = option.title,
                                metadata = "${option.fileName} | ${formatStoreSize(option.sizeBytes)} | ${option.formatSpec}",
                                footer = buildString {
                                    append("Provider ${option.providerLabel} | Region ${option.regionLabel}")
                                    if (option.warning.isNotBlank()) {
                                        append("\n")
                                        append(option.warning)
                                    }
                                },
                                actionText = "Create Download Job",
                                onAction = viewModel::createMapDownloadJob,
                            )
                        }
                    }
                }
            }
        }
    }

    uiState.knowledgeVaultSourceSelector?.let { selector ->
        ModalBottomSheet(onDismissRequest = viewModel::dismissKnowledgeVaultSourceSelector) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.lg, vertical = spacing.md),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                Text(
                    text = "Wikipedia ZIM Catalog",
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    text = "Browse the current English Wikipedia archive builds sourced from Wikimedia dumps. Downloading one installs the selected `.zim` archive into the local Knowledge Vault after header validation.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                PackCard(
                    title = selector.sourcePack.title,
                    subtitle = selector.sourcePack.description,
                    metadata = "${selector.sourcePack.providerLabel} | ${selector.options.size} downloadable option(s)",
                )
                when {
                    selector.loading -> {
                        PackCard(
                            title = "Loading Wikipedia packages",
                            subtitle = "The store is fetching the current English Wikipedia `.zim` catalog from Wikimedia dumps.",
                            metadata = "Please wait...",
                        )
                    }

                    selector.options.isEmpty() -> {
                        PackCard(
                            title = "No ZIM options published",
                            subtitle = "No downloadable Wikipedia packages are currently available from the upstream catalog.",
                            metadata = selector.sourcePack.sourceUrl,
                        )
                    }

                    else -> {
                        val selectedOption = selector.options.firstOrNull { it.id == selector.selectedOptionId }
                        CatalogDropdownCard(
                            title = "Available ZIM archives",
                            helperText = "Choose among all published `.zim` variants before download.",
                            selectedLabel = selectedOption?.let(::knowledgeVaultOptionDropdownLabel)
                                ?: "Select a `.zim` archive",
                            options = selector.options.map { option ->
                                option.id to knowledgeVaultOptionDropdownLabel(option)
                            },
                            onSelect = viewModel::selectKnowledgeVaultSourceOption,
                        )

                        selectedOption?.let { option ->
                            PackCard(
                                title = "Selected Wikipedia Package",
                                subtitle = option.title,
                                metadata = "${option.fileName} | ${formatStoreSize(option.sizeBytes)} | ${option.formatSpec}",
                                progress = uiState.downloadProgressByPackId[option.generatedPackId],
                                footer = buildString {
                                    append("Provider ${option.providerLabel} | Language ${option.languageLabel} | Variant ${option.variantLabel}")
                                    if (option.warning.isNotBlank()) {
                                        append("\n")
                                        append(option.warning)
                                    }
                                },
                                actionText = if (option.generatedPackId in uiState.downloadingPackIds) {
                                    "Downloading"
                                } else {
                                    "Download ZIM Package"
                                },
                                actionEnabled = option.generatedPackId !in uiState.downloadingPackIds &&
                                    uiState.packs.none { it.id == option.generatedPackId },
                                onAction = viewModel::downloadSelectedKnowledgeVaultSource,
                            )
                        }
                    }
                }
            }
        }
    }

    uiState.compatibleModelDetail?.let { detail ->
        val selectedFile = detail.model.compatibleFiles.firstOrNull { it.id == detail.selectedFileId }
        ModalBottomSheet(onDismissRequest = viewModel::dismissCompatibleModelDetail) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.lg, vertical = spacing.md),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                Text(
                    text = detail.model.displayName,
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    text = "${detail.model.author} | ${detail.model.modality.label} | ${detail.model.license.ifBlank { "License unavailable" }}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Text(
                    text = detail.model.summary,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                PackCard(
                    title = detail.model.recommendationBadge,
                    subtitle = detail.model.recommendationReason,
                    metadata = "${detail.model.sizeTier.label} | RAM ${detail.model.estimatedRamGb.toReadableStat()} | Storage ${detail.model.estimatedStorageGb.toReadableStat()}",
                    footer = detail.model.usageNotes,
                )
                Text(
                    text = "Compatible files",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                detail.model.compatibleFiles.forEach { file ->
                    CompatibleModelFileCard(
                        file = file,
                        selected = file.id == detail.selectedFileId,
                        onClick = { viewModel.selectCompatibleModelFile(file.id) },
                    )
                }
                selectedFile?.let { file ->
                    val installedPack = uiState.packs.firstOrNull { it.id == file.generatedPackId }
                    PackCard(
                        title = "Download summary",
                        subtitle = "${file.fileName} | ${file.quantization}",
                        metadata = "${file.totalDownloadSizeBytes.toReadableSize()} total | Repo ${detail.model.repoId}",
                        progress = uiState.downloadProgressByPackId[file.generatedPackId],
                        footer = buildString {
                            append("Popularity ${detail.model.downloads} downloads / ${detail.model.likes} likes")
                            installedPack?.let {
                                append("\nInstalled state: ${it.status.label}")
                            }
                        },
                        actionText = when {
                            file.generatedPackId in uiState.downloadingPackIds -> "Downloading"
                            installedPack != null -> "Installed"
                            else -> "Download Compatible Model"
                        },
                        actionEnabled = file.generatedPackId !in uiState.downloadingPackIds && installedPack == null,
                        onAction = { viewModel.downloadCompatibleModelSelectedFile() },
                    )
                }
            }
        }
    }

    uiState.postInstallSetup?.let { setup ->
        var setupName by rememberSaveable(setup.packId) { mutableStateOf(setup.modelFamily.ifBlank { setup.modelTitle }) }
        var setupPreset by rememberSaveable(setup.packId) { mutableStateOf(AgentPersonaPreset.Survivalist) }
        var setupDetails by rememberSaveable(setup.packId) { mutableStateOf(AgentPersonaPreset.Survivalist.summary) }
        var setupInstructions by rememberSaveable(setup.packId) { mutableStateOf("") }
        ModalBottomSheet(onDismissRequest = viewModel::dismissPostInstallSetup) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.lg, vertical = spacing.md),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                Text(
                    text = if (setup.modality == ModelModality.Text) "Set up persona" else "Use for vision",
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    text = if (setup.modality == ModelModality.Text) {
                        "${setup.modelTitle} is installed locally. Configure it as an active assistant now, or skip and return later."
                    } else {
                        "${setup.modelTitle} is installed locally. Set it as the shared vision support stack now, or skip and configure later."
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                PackCard(
                    title = setup.modelFamily,
                    subtitle = setup.recommendationReason,
                    metadata = if (setup.fromBenchmarkRecommendation) {
                        "Installed from benchmark recommendation"
                    } else {
                        setup.modality.label
                    },
                )
                if (setup.modality == ModelModality.Text) {
                    AppTextField(
                        value = setupName,
                        onValueChange = { setupName = it },
                        label = "Agent name",
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                    Text(
                        text = "Persona preset",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                        AgentPersonaPreset.entries.forEach { preset ->
                            CategoryPill(
                                modifier = Modifier.weight(1f),
                                label = preset.label,
                                selected = setupPreset == preset,
                                onClick = {
                                    setupPreset = preset
                                    if (setupDetails.isBlank() || setupDetails == setupPreset.summary) {
                                        setupDetails = preset.summary
                                    }
                                },
                            )
                        }
                    }
                    AppTextField(
                        value = setupDetails,
                        onValueChange = { setupDetails = it },
                        label = "Persona details",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    AppTextField(
                        value = setupInstructions,
                        onValueChange = { setupInstructions = it },
                        label = "Custom instruction prompt",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    PrimaryButton(
                        text = "Create Active Agent",
                        onClick = {
                            viewModel.createAgent(
                                packId = setup.packId,
                                name = setupName.trim().ifBlank { setup.modelTitle },
                                personaPreset = setupPreset,
                                personaDetails = setupDetails.trim().ifBlank { setupPreset.summary },
                                customInstructions = setupInstructions.trim(),
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    PrimaryButton(
                        text = "Use as Shared Vision Support",
                        onClick = { viewModel.useVisionSupportPack(setup.packId) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                PrimaryButton(
                    text = "Configure Later",
                    onClick = viewModel::dismissPostInstallSetup,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(terraScreenBrush())
            .padding(spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        PackCard(
            title = "Catalog",
            subtitle = "Browse downloadable models, knowledge packs, and maps in one compact phone-first catalog.",
            metadata = buildString {
                append("${uiState.storePacks.size} published package(s)")
                if (uiState.loadingStoreCatalog) {
                    append(" | Refreshing")
                }
            },
        )

        uiState.packageStoreSourceStatus?.let { sourceStatus ->
            val sourceOverview = buildPackageStoreSourceOverview(
                sourceStatus = sourceStatus,
                packageCount = uiState.storePacks.size,
                loading = uiState.loadingStoreCatalog,
            )
            PackCard(
                title = sourceOverview.title,
                subtitle = sourceOverview.subtitle,
                metadata = sourceOverview.metadata,
                footer = sourceOverview.footer,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
            PackCategory.entries.forEach { category ->
                CategoryPill(
                    modifier = Modifier.weight(1f),
                    label = category.label,
                    selected = selectedCategory == category,
                    onClick = { selectedCategory = category },
                )
            }
        }

        uiState.message?.let { message ->
            InsightMessageCard(
                message = message,
                onDismiss = viewModel::clearMessage,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
            PrimaryButton(
                text = if (uiState.loadingStoreCatalog) "Refreshing Catalog" else "Refresh Catalog",
                onClick = viewModel::refreshStoreCatalog,
                modifier = Modifier.weight(1f),
                enabled = !uiState.loadingStoreCatalog,
            )
            if (selectedCategory == PackCategory.KnowledgeVault) {
                GhostButton(
                    text = "Upload .zim",
                    onClick = {
                        pendingCatalogUploadType = PackUploadType.KnowledgeVault
                        catalogPicker.launch(arrayOf("*/*"))
                    },
                    modifier = Modifier.weight(1f),
                )
            } else if (selectedCategory == PackCategory.Maps) {
                GhostButton(
                    text = "Upload map",
                    onClick = {
                        pendingCatalogUploadType = PackUploadType.Maps
                        catalogPicker.launch(arrayOf("*/*"))
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (selectedCategory == PackCategory.Llm) {
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                LlmCatalogSource.entries.forEach { source ->
                    CategoryPill(
                        modifier = Modifier.weight(1f),
                        label = source.label,
                        selected = llmCatalogSource == source,
                        onClick = { llmCatalogSource = source },
                    )
                }
            }
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
            val storePacks = uiState.storePacks.filter { it.category == selectedCategory }
            item {
                when {
                    selectedCategory == PackCategory.Llm && llmCatalogSource == LlmCatalogSource.Published -> {
                        PackCard(
                            title = "Model lanes",
                            subtitle = "Choose a primary chat model or a separate shared vision support model. The two lanes stay split below so text agents and image-support stacks do not blur together.",
                            metadata = "${publishedChatStorePacks.size} chat model(s) | ${publishedVisionSupportPacks.size} vision support model(s)",
                            footer = buildString {
                                publishedChatStorePacks.take(3).takeIf { it.isNotEmpty() }?.let { packs ->
                                    append("Chat quick picks: ")
                                    append(packs.joinToString { it.title })
                                }
                                publishedVisionSupportPacks.take(3).takeIf { it.isNotEmpty() }?.let { packs ->
                                    if (isNotBlank()) append('\n')
                                    append("Vision quick picks: ")
                                    append(packs.joinToString { it.title })
                                }
                            }.ifBlank { null },
                        )
                    }

                    selectedCategory == PackCategory.Llm && llmCatalogSource == LlmCatalogSource.HuggingFace -> {
                        PackCard(
                            title = "Compatibility-ranked search",
                            subtitle = "Browse alternative text and vision repos filtered to what this device can realistically download and run.",
                            metadata = "${compatibleModels.size} currently visible result(s) | ${benchmarkCatalog.size} benchmarked compatible model(s)",
                            footer = buildString {
                                benchmarkTextModels.takeIf { it.isNotEmpty() }?.let { models ->
                                    append("Text quick picks: ")
                                    append(models.joinToString { it.displayName })
                                }
                                benchmarkVisionModels.takeIf { it.isNotEmpty() }?.let { models ->
                                    if (isNotBlank()) append('\n')
                                    append("Vision quick picks: ")
                                    append(models.joinToString { it.displayName })
                                }
                            }.ifBlank { null },
                        )
                    }

                    selectedCategory == PackCategory.KnowledgeVault -> {
                        PackCard(
                            title = "Knowledge Vault lanes",
                            subtitle = "Published sources open a second-step selector so users can choose among multiple `.zim` archives before any download starts.",
                            metadata = "${knowledgeVaultCatalogPacks.size} source catalog(s) | ${uiState.packs.count { it.category == PackCategory.KnowledgeVault }} installed knowledge pack(s)",
                            footer = "The Wikipedia source exposes mini, medicine, and larger archive variants when those builds are published.",
                        )
                    }

                    selectedCategory == PackCategory.Maps -> {
                        PackCard(
                            title = "Offline map lanes",
                            subtitle = "Use direct published packages for fixed overlays or open an external catalog to choose country versus province or state scope before creating a download job.",
                            metadata = "${mapCatalogPacks.size} published map source(s) | ${uiState.generatedMapJobs.size} generated job(s)",
                            footer = "North America catalogs expose province and state splits; other regions stay published as country overlays.",
                        )
                    }
                }
            }
            val renderPackageStoreCard: @Composable (PackStoreSummary) -> Unit = { storePack ->
                val isDirectDownload = storePack.deliveryMode == PackStoreDeliveryMode.DirectDownload
                PackageStoreCard(
                    pack = storePack,
                    installed = isDirectDownload && uiState.packs.any { it.id == storePack.id },
                    downloading = isDirectDownload && storePack.id in uiState.downloadingPackIds,
                    downloadProgress = if (isDirectDownload) uiState.downloadProgressByPackId[storePack.id] else null,
                    actionText = when {
                        storePack.deliveryMode == PackStoreDeliveryMode.ExternalCatalog &&
                            storePack.category == PackCategory.Maps -> "Build Download Job"
                        storePack.deliveryMode == PackStoreDeliveryMode.ExternalCatalog &&
                            storePack.category == PackCategory.KnowledgeVault -> "Browse ZIM Catalog"
                        uiState.packs.any { it.id == storePack.id } -> "Installed"
                        storePack.id in uiState.downloadingPackIds -> "Downloading"
                        else -> "Download from Package Store"
                    },
                    actionEnabled = when (storePack.deliveryMode) {
                        PackStoreDeliveryMode.DirectDownload ->
                            storePack.id !in uiState.downloadingPackIds && uiState.packs.none { it.id == storePack.id }
                        PackStoreDeliveryMode.ExternalCatalog -> true
                    },
                    onPrimaryAction = {
                        when (storePack.deliveryMode) {
                            PackStoreDeliveryMode.DirectDownload -> viewModel.downloadStorePack(storePack.id)
                            PackStoreDeliveryMode.ExternalCatalog -> when (storePack.category) {
                                PackCategory.Maps -> viewModel.openMapSourceSelector(storePack.id)
                                PackCategory.KnowledgeVault -> viewModel.openKnowledgeVaultSourceSelector(storePack.id)
                                PackCategory.Llm -> Unit
                            }
                        }
                    },
                )
            }
            if (selectedCategory == PackCategory.Maps && uiState.generatedMapJobs.isNotEmpty()) {
                item {
                    PackCard(
                        title = "Maps",
                        subtitle = "Country and province/state boundary overlays prepared from the remote source catalog.",
                        metadata = "${uiState.generatedMapJobs.size} generated job(s) ready.",
                    )
                }
                items(uiState.generatedMapJobs, key = { it.packId }) { job ->
                    GeneratedMapJobCard(
                        job = job,
                        installed = uiState.packs.any { it.id == job.packId },
                        downloading = job.packId in uiState.downloadingPackIds,
                        downloadProgress = uiState.downloadProgressByPackId[job.packId] ?: 0f,
                        onDownload = { viewModel.downloadGeneratedMapJob(job.packId) },
                        onCancelDownload = { viewModel.cancelDownload(job.packId) },
                        onDismiss = { viewModel.dismissGeneratedMapJob(job.packId) },
                    )
                }
            }
            if (selectedCategory == PackCategory.Llm && llmCatalogSource == LlmCatalogSource.HuggingFace) {
                item {
                    PackCard(
                        title = "Available models",
                        subtitle = "Curated from Hugging Face and filtered to models this app can realistically install and use.",
                        metadata = if (uiState.loadingCompatibleModels) {
                            "Refreshing compatible model catalog..."
                        } else if (uiState.compatibleModelQuery.isNotBlank()) {
                            "${uiState.compatibleModels.size} compatible result(s) for \"${uiState.compatibleModelQuery}\"."
                        } else {
                            "${uiState.compatibleModels.size} compatible model repo(s) available."
                        },
                        actionText = if (uiState.loadingCompatibleModels) "Refreshing Models" else "Refresh Models",
                        actionEnabled = !uiState.loadingCompatibleModels,
                        onAction = { viewModel.refreshCompatibleModelCatalog(forceRefresh = true) },
                    )
                }
                item {
                    HardwareBenchmarkCard(
                        hardwareProfile = uiState.hardwareProfile,
                        textModels = benchmarkTextModels,
                        visionModels = benchmarkVisionModels,
                        onOpenModel = viewModel::openCompatibleModelDetail,
                    )
                }
                item {
                    AppTextField(
                        value = uiState.compatibleModelQuery,
                        onValueChange = viewModel::updateCompatibleModelQuery,
                        label = "Search compatible models",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                        PrimaryButton(
                            text = "Search Compatible Models",
                            onClick = viewModel::searchCompatibleModelCatalog,
                            modifier = Modifier.weight(1f),
                            enabled = !uiState.loadingCompatibleModels,
                        )
                        PrimaryButton(
                            text = "Reset Search",
                            onClick = viewModel::clearCompatibleModelQuery,
                            modifier = Modifier.weight(1f),
                            enabled = !uiState.loadingCompatibleModels,
                        )
                    }
                }
                item {
                    ModelFilterSection(
                        selectedModality = selectedModelModality,
                        onSelectModality = { selectedModelModality = it },
                        selectedFamily = selectedFamily,
                        onSelectFamily = { selectedFamily = it },
                        familyOptions = listOf("All") + uiState.compatibleModels
                            .map(CompatibleModelSummary::modelFamily)
                            .distinct()
                            .sorted(),
                        selectedSizeTier = selectedSizeTier,
                        onSelectSizeTier = { selectedSizeTier = it },
                        sizeOptions = listOf("All") + ModelSizeTier.entries.map(ModelSizeTier::label),
                        selectedQuantization = selectedQuantization,
                        onSelectQuantization = { selectedQuantization = it },
                        quantizationOptions = listOf("All") + uiState.compatibleModels
                            .flatMap { model -> model.compatibleFiles.map(CompatibleModelFile::quantization) }
                            .distinct()
                            .sorted(),
                        selectedLicense = selectedLicense,
                        onSelectLicense = { selectedLicense = it },
                        licenseOptions = listOf("All") + uiState.compatibleModels
                            .map(CompatibleModelSummary::license)
                            .filter(String::isNotBlank)
                            .distinct()
                            .sorted(),
                        recommendedOnly = recommendedOnly,
                        onToggleRecommended = { recommendedOnly = !recommendedOnly },
                        installedOnly = installedOnly,
                        onToggleInstalled = { installedOnly = !installedOnly },
                        selectedSort = selectedSort,
                        onSelectSort = { selectedSort = it },
                    )
                }
                if (!uiState.loadingCompatibleModels && compatibleModels.isEmpty()) {
                    item {
                        PackCard(
                            title = "No compatible models found for this search",
                            subtitle = "Broaden the query or reset one of the compatibility filters.",
                            metadata = if (uiState.compatibleModelQuery.isBlank()) {
                                "No compatible models survived the current filter combination."
                            } else {
                                "Hugging Face search returned no models that survive INSIGHT TERRA compatibility filtering."
                            },
                        )
                    }
                    if (uiState.compatibleModelQuery.isNotBlank() && alternativeCompatibleModels.isNotEmpty()) {
                        item {
                            PackCard(
                                title = "Broader compatible alternatives",
                                subtitle = alternativeCompatibleModels.take(3).joinToString("\n") { model ->
                                    "${model.displayName} | ${model.recommendationBadge}"
                                },
                                metadata = "Top compatible fallback recommendations from the default compatible catalog.",
                            )
                        }
                    }
                } else {
                    items(compatibleModels, key = { it.repoId }) { model ->
                        CompatibleModelCard(
                            model = model,
                            installedPacks = uiState.packs,
                            downloadingPackIds = uiState.downloadingPackIds,
                            downloadProgressByPackId = uiState.downloadProgressByPackId,
                            onOpenDetail = { viewModel.openCompatibleModelDetail(model.repoId) },
                            onCancelDownload = viewModel::cancelDownload,
                        )
                    }
                }
            } else if (!uiState.loadingStoreCatalog && storePacks.isEmpty()) {
                item {
                    PackCard(
                        title = selectedCategory.label,
                        subtitle = "No remote packages are published in this section yet.",
                        metadata = "Publish packages to the INSIGHT TERRA Package Store catalog and refresh this view.",
                    )
                }
            } else if (selectedCategory == PackCategory.Llm && llmCatalogSource == LlmCatalogSource.Published) {
                item {
                    PackCard(
                        title = "Published agent catalog",
                        subtitle = "Chat models and vision support models are split below so the default assistant stack and optional image stack stay easy to compare.",
                        metadata = "${publishedChatStorePacks.size} chat model(s) | ${publishedVisionSupportPacks.size} vision support model(s)",
                    )
                }
                if (publishedChatStorePacks.isNotEmpty()) {
                    item {
                        CatalogDropdownCard(
                            title = "Alternative chat models",
                            helperText = "Browse nano, mini, and small published chat models without rendering the full catalog at once.",
                            selectedLabel = selectedPublishedChatPack?.let(::publishedPackDropdownLabel)
                                ?: "No published chat models",
                            options = publishedChatStorePacks.map { pack ->
                                pack.id to publishedPackDropdownLabel(pack)
                            },
                            onSelect = { selectedPublishedChatPackId = it },
                        )
                    }
                    selectedPublishedChatPack?.let { storePack ->
                        item {
                            renderPackageStoreCard(storePack)
                        }
                    }
                }
                if (publishedVisionSupportPacks.isNotEmpty()) {
                    item {
                        CatalogDropdownCard(
                            title = "Alternative vision support",
                            helperText = "Choose among mini, nano, and small image-support stacks. SmolVLM stays the default first pick when it is published.",
                            selectedLabel = selectedPublishedVisionPack?.let(::publishedPackDropdownLabel)
                                ?: "No published vision support models",
                            options = publishedVisionSupportPacks.map { pack ->
                                pack.id to publishedPackDropdownLabel(pack)
                            },
                            onSelect = { selectedPublishedVisionPackId = it },
                        )
                    }
                    selectedPublishedVisionPack?.let { storePack ->
                        item {
                            renderPackageStoreCard(storePack)
                        }
                    }
                }
            } else if (selectedCategory == PackCategory.KnowledgeVault) {
                val sortedKnowledgeVaultPacks = storePacks.sortedWith(
                    compareByDescending<PackStoreSummary> { isWikipediaCatalogPack(it) }
                        .thenBy { it.title },
                )
                item {
                    PackCard(
                        title = "Knowledge Vault sources",
                        subtitle = "Choose among multiple `.zim` archives from published source catalogs. The Wikipedia source opens a selector with the available mini, medicine, and other archive variants before download.",
                        metadata = "${sortedKnowledgeVaultPacks.size} catalog source(s) available.",
                    )
                }
                items(sortedKnowledgeVaultPacks) { storePack ->
                    renderPackageStoreCard(storePack)
                }
            } else {
                items(storePacks) { storePack ->
                    renderPackageStoreCard(storePack)
                }
            }
        }
    }
}

internal data class ProvisioningReviewSummary(
    val readinessLabel: String,
    val metadataLine: String,
    val manifestLines: List<String>,
    val statusLines: List<String>,
    val nextStep: String,
)

internal data class PackageStoreSourceOverview(
    val title: String,
    val subtitle: String,
    val metadata: String,
    val footer: String,
)

internal fun buildPackageStoreSourceOverview(
    sourceStatus: PackageStoreSourceStatus,
    packageCount: Int,
    loading: Boolean,
): PackageStoreSourceOverview {
    val baseUrlLabel = sourceStatus.configuredBaseUrl.ifBlank { "unset" }
    return PackageStoreSourceOverview(
        title = "Catalog Source Link",
        subtitle = sourceStatus.operatorSummary,
        metadata = buildString {
            append(sourceStatus.mode.label)
            append(" | Base ")
            append(baseUrlLabel)
            append(" | ")
            append(if (loading) "Refreshing catalog..." else "$packageCount package(s) staged")
        },
        footer = when (sourceStatus.mode) {
            PackageStoreSourceMode.LiveRemote -> {
                buildString {
                    append(sourceStatus.detail)
                    append("\nOperators can expect live upstream refreshes and remote download URL resolution.")
                    sourceStatus.fallbackScopes.takeIf { it.isNotEmpty() }?.let { scopes ->
                        append("\nEmbedded fallback is currently serving ")
                        append(scopes.joinToString { it.label })
                        append('.')
                    }
                }
            }

            PackageStoreSourceMode.EmbeddedConfigured -> {
                "${sourceStatus.detail}\nThis build is intentionally operating without a live Package Store backend."
            }

            PackageStoreSourceMode.EmbeddedRecovered -> {
                buildString {
                    append(sourceStatus.detail)
                    append("\nThe operator can continue provisioning from embedded manifests while remote infrastructure is unavailable.")
                    sourceStatus.fallbackScopes
                        .minus(PackageStoreFallbackScope.Catalog)
                        .takeIf { it.isNotEmpty() }
                        ?.let { scopes ->
                            append("\nEmbedded fallback is also serving ")
                            append(scopes.joinToString { it.label })
                            append('.')
                        }
                }
            }
        },
    )
}

internal fun buildProvisioningReviewSummary(
    hardwareProfile: HardwareProfile?,
    installedPacks: List<PackSummary>,
): ProvisioningReviewSummary {
    if (hardwareProfile == null) {
        return ProvisioningReviewSummary(
            readinessLabel = "SCANNING",
            metadataLine = "Preparing device telemetry and local asset manifest.",
            manifestLines = listOf("No hardware snapshot yet."),
            statusLines = listOf("Waiting for RAM, storage, ABI, and local capability analysis."),
            nextStep = "Refresh device review once hardware telemetry is available.",
        )
    }

    val installedAgentPacks = installedPacks.filter { it.category == PackCategory.Llm }
    val textAgentCount = installedAgentPacks.count { it.modality != ModelModality.Vision }
    val visionSupportCount = installedAgentPacks.count { pack ->
        pack.modality == ModelModality.Vision || isVisionSupportPack(pack)
    }
    val mapPackCount = installedPacks.count { it.category == PackCategory.Maps }
    val knowledgePackCount = installedPacks.count { it.category == PackCategory.KnowledgeVault }
    val readyCategoryCount = listOf(textAgentCount > 0, mapPackCount > 0, knowledgePackCount > 0).count { it }
    val readinessLabel = when {
        readyCategoryCount == 3 -> "READY"
        readyCategoryCount > 0 -> "PARTIAL"
        else -> "STAGING"
    }

    return ProvisioningReviewSummary(
        readinessLabel = readinessLabel,
        metadataLine = "${installedPacks.size} local asset(s) | ${hardwareProfile.tier.label.uppercase()} tier | ${readyCategoryCount}/3 mission domains online",
        manifestLines = listOf(
            "Agents: $textAgentCount text-ready, $visionSupportCount vision-support package(s).",
            "Maps: $mapPackCount local terrain or overlay package(s).",
            "Knowledge: $knowledgePackCount offline vault package(s).",
        ),
        statusLines = listOf(
            "ABI ${hardwareProfile.primaryAbi} | ${hardwareProfile.cpuCores} CPU core(s).",
            "RAM ${hardwareProfile.availableRamGb.toReadableStat()} available of ${hardwareProfile.totalRamGb.toReadableStat()}.",
            "Storage ${hardwareProfile.freeStorageGb.toReadableStat()} free | Compute ${hardwareProfile.acceleratorLabel}.",
        ),
        nextStep = when {
            textAgentCount == 0 -> "Provision a compatible text model first to unlock the local chat stack."
            mapPackCount == 0 -> "Add at least one map package so navigation can move beyond the fallback tactical grid."
            knowledgePackCount == 0 -> "Install a knowledge vault package to complete the offline reference stack."
            else -> "Provisioning manifest is balanced across chat, maps, and knowledge workflows."
        },
    )
}

@Composable
private fun HardwareTelemetry(
    hardwareProfile: HardwareProfile?,
    onRefresh: () -> Unit,
) {
    val spacing = LocalSpacing.current

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Text(
                text = "PACKAGE MANAGER",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            if (hardwareProfile == null) {
                Text(text = "Scanning device telemetry...", style = MaterialTheme.typography.bodyLarge)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.md)) {
                    TelemetryCell(
                        modifier = Modifier.weight(1f),
                        label = "DEVICE STATUS",
                        value = hardwareProfile.tier.label.uppercase(),
                    )
                    TelemetryCell(
                        modifier = Modifier.weight(1f),
                        label = "STORAGE LINK",
                        value = hardwareProfile.freeStorageGb.toReadableStat(),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.md)) {
                    TelemetryCell(
                        modifier = Modifier.weight(1f),
                        label = "COMPUTE CORE",
                        value = "${hardwareProfile.cpuCores} CORE",
                    )
                    TelemetryCell(
                        modifier = Modifier.weight(1f),
                        label = "ABI",
                        value = hardwareProfile.primaryAbi,
                    )
                }
            }
            PrimaryButton(
                text = "Refresh Capability Check",
                onClick = onRefresh,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ProvisioningReviewCard(
    hardwareProfile: HardwareProfile?,
    installedPacks: List<PackSummary>,
    onRefreshHardware: () -> Unit,
) {
    val summary = buildProvisioningReviewSummary(
        hardwareProfile = hardwareProfile,
        installedPacks = installedPacks,
    )
    PackCard(
        title = "Review and provision",
        subtitle = "Cross-check the local manifest against the live hardware snapshot before pushing more packages onto the device.",
        metadata = "${summary.readinessLabel} | ${summary.metadataLine}",
        footer = buildString {
            appendLine("Asset manifest")
            summary.manifestLines.forEach(::appendLine)
            appendLine()
            appendLine("System status")
            summary.statusLines.forEach(::appendLine)
            appendLine()
            append(summary.nextStep)
        }.trim(),
        actionText = "Refresh Device Review",
        onAction = onRefreshHardware,
    )
}

@Composable
private fun TelemetryCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .background(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                shape = RoundedCornerShape(18.dp),
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Black,
        )
    }
}

@Composable
private fun CategoryPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .background(
                color = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                shape = RoundedCornerShape(18.dp),
            )
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 12.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PackUploadRow(
    type: PackUploadType,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(20.dp),
            )
            .clickable(onClick = onClick)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(text = type.label, style = MaterialTheme.typography.titleLarge)
        Text(
            text = type.description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CatalogDropdownCard(
    title: String,
    helperText: String,
    selectedLabel: String,
    options: List<Pair<String, String>>,
    onSelect: (String) -> Unit,
) {
    val spacing = LocalSpacing.current
    var expanded by rememberSaveable(title) { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = helperText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Box(modifier = Modifier.fillMaxWidth()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expanded = true },
                ) {
                    Text(
                        text = selectedLabel,
                        modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.md),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                ) {
                    options.forEach { (id, label) ->
                        DropdownMenuItem(
                            text = { Text(text = label) },
                            onClick = {
                                expanded = false
                                onSelect(id)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PackCard(
    title: String,
    subtitle: String,
    metadata: String,
    footer: String? = null,
    progress: Float? = null,
    actionText: String? = null,
    actionEnabled: Boolean = true,
    onAction: (() -> Unit)? = null,
) {
    val spacing = LocalSpacing.current

    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        shape = RoundedCornerShape(18.dp),
    ) {
        Box(
            modifier = Modifier.background(
                brush = Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.58f),
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
                    ),
                ),
            ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(spacing.md),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                Text(text = title, style = MaterialTheme.typography.titleLarge)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = metadata,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
                footer?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                progress?.let { activeProgress ->
                    DownloadProgressStrip(progress = activeProgress)
                }
                if (!actionText.isNullOrBlank() && onAction != null) {
                    PrimaryButton(
                        text = actionText,
                        onClick = onAction,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = actionEnabled,
                    )
                }
            }
        }
    }
}

@Composable
private fun PackageStoreCard(
    pack: PackStoreSummary,
    installed: Boolean,
    downloading: Boolean,
    downloadProgress: Float? = null,
    actionText: String,
    actionEnabled: Boolean,
    onPrimaryAction: () -> Unit,
) {
    val spacing = LocalSpacing.current
    val wikipediaTile = isWikipediaCatalogPack(pack)
    val categoryIcon = packageStoreIcon(pack)

    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        shape = RoundedCornerShape(22.dp),
    ) {
        Box(
            modifier = Modifier.background(
                brush = Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.64f),
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
                    ),
                ),
            ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(spacing.lg),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.md)) {
                    if (wikipediaTile) {
                        Image(
                            painter = painterResource(id = R.drawable.wikipedia_logo),
                            contentDescription = "Wikipedia logo",
                            modifier = Modifier.size(44.dp),
                            contentScale = ContentScale.Fit,
                        )
                    } else {
                        Icon(
                            imageVector = categoryIcon,
                            contentDescription = pack.category.label,
                            modifier = Modifier.size(24.dp),
                            tint = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        Text(
                            text = pack.category.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(text = pack.title, style = MaterialTheme.typography.headlineSmall)
                        if (wikipediaTile) {
                            Text(
                                text = "Wikipedia catalog",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                    }
                }
                Text(
                    text = pack.description,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "${pack.fileName} | ${formatStoreSize(pack.sizeBytes)} | ${pack.formatSpec}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Text(
                    text = "Provider ${pack.providerLabel} | Fit ${pack.hardwareFit} | Tags ${pack.tags.joinToString()}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (downloading) {
                    DownloadProgressStrip(progress = downloadProgress ?: 0f)
                }
                PrimaryButton(
                    text = if (installed && pack.deliveryMode == PackStoreDeliveryMode.DirectDownload) {
                        "Installed"
                    } else if (downloading && pack.deliveryMode == PackStoreDeliveryMode.DirectDownload) {
                        "Downloading"
                    } else {
                        actionText
                    },
                    onClick = onPrimaryAction,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = actionEnabled,
                )
            }
        }
    }
}

@Composable
private fun DownloadProgressStrip(progress: Float) {
    val indeterminate = progress < 0f
    val clampedProgress = progress.coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = if (indeterminate) "Downloading..." else "Download ${(clampedProgress * 100f).toInt()}%",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.secondary,
        )
        if (indeterminate) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(999.dp)),
            )
        } else {
            LinearProgressIndicator(
                progress = { clampedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(999.dp)),
            )
        }
    }
}

@Composable
private fun GeneratedMapJobCard(
    job: GeneratedMapDownloadJob,
    installed: Boolean,
    downloading: Boolean,
    downloadProgress: Float,
    onDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onDismiss: () -> Unit,
) {
    PackCard(
        title = job.title,
        subtitle = job.description,
        metadata = "${job.fileName} | ${formatStoreSize(job.sizeBytes)} | ${job.formatSpec}",
        footer = buildString {
            append("Provider ${job.providerLabel} | Tags ${job.tags.joinToString()}")
            if (job.warning.isNotBlank()) {
                append("\n")
                append(job.warning)
            }
        },
        actionText = when {
            installed -> "Installed Locally"
            downloading -> "Downloading"
            else -> "Download Boundary Overlay"
        },
        progress = if (downloading) downloadProgress else null,
        actionEnabled = !installed && !downloading,
        onAction = onDownload,
    )
    Text(
        text = if (downloading) "Cancel Download" else "Dismiss Job",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.secondary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = LocalSpacing.current.md)
            .clickable(onClick = if (downloading) onCancelDownload else onDismiss),
    )
}

@Composable
private fun MapSourceOptionCard(
    option: MapSourceOptionSummary,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val spacing = LocalSpacing.current

    Surface(
        color = if (selected) {
            MaterialTheme.colorScheme.surface
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        },
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            Text(text = option.title, style = MaterialTheme.typography.titleLarge)
            Text(
                text = "${option.regionLabel} | ${formatStoreSize(option.sizeBytes)} | ${option.formatSpec}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
            )
            Text(
                text = option.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (option.warning.isNotBlank()) {
                Text(
                    text = option.warning,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

internal data class MapSourceGroupSummary(
    val label: String,
    val summary: String,
    val hasSubdivisions: Boolean,
)

internal fun List<MapSourceOptionSummary>.groupOptionsForSelector(): List<MapSourceGroupSummary> = groupBy(
    MapSourceOptionSummary::groupLabel,
).map { (groupLabel, options) ->
    val provinceCount = options.count { it.regionLabel == "Province" }
    val stateCount = options.count { it.regionLabel == "State" }
    val summary = when {
        provinceCount > 0 -> "Full country plus $provinceCount province and territory downloads."
        stateCount > 0 -> "Full country plus $stateCount state downloads."
        else -> "Single full-country download."
    }
    MapSourceGroupSummary(
        label = groupLabel,
        summary = summary,
        hasSubdivisions = provinceCount > 0 || stateCount > 0,
    )
}

internal fun List<MapSourceOptionSummary>.firstOptionIdForGroup(groupLabel: String): String? = firstOrNull {
    it.groupLabel == groupLabel
}?.id

internal fun publishedPackDropdownLabel(pack: PackStoreSummary): String = buildString {
    append(storePackSizeLaneLabel(pack))
    append(" | ")
    append(pack.title)
    append(" | ")
    append(formatStoreSize(pack.sizeBytes))
}

internal fun mapSourceOptionDropdownLabel(option: MapSourceOptionSummary): String = buildString {
    append(option.title)
    append(" | ")
    append(option.regionLabel)
    append(" | ")
    append(formatStoreSize(option.sizeBytes))
}

internal fun knowledgeVaultOptionDropdownLabel(option: KnowledgeVaultSourceOptionSummary): String = buildString {
    append(option.groupLabel)
    append(" | ")
    append(option.title)
    append(" | ")
    append(formatStoreSize(option.sizeBytes))
}

@Composable
private fun MapSourceGroupCard(
    label: String,
    summary: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val spacing = LocalSpacing.current

    Surface(
        color = if (selected) {
            MaterialTheme.colorScheme.surface
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        },
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            Text(text = label, style = MaterialTheme.typography.titleLarge)
            Text(
                text = summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun KnowledgeVaultSourceOptionCard(
    option: KnowledgeVaultSourceOptionSummary,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val spacing = LocalSpacing.current

    Surface(
        color = if (selected) {
            MaterialTheme.colorScheme.surface
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        },
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(spacing.md),
            horizontalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Image(
                painter = painterResource(id = R.drawable.wikipedia_logo),
                contentDescription = "Wikipedia logo",
                modifier = Modifier.size(36.dp),
                contentScale = ContentScale.Fit,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                Text(text = option.title, style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "${option.languageLabel} | ${formatStoreSize(option.sizeBytes)} | ${option.formatSpec}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Text(
                    text = option.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (option.warning.isNotBlank()) {
                    Text(
                        text = option.warning,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun InsightMessageCard(
    message: String,
    onDismiss: () -> Unit,
) {
    val spacing = LocalSpacing.current

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Text(text = message, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = "Dismiss",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.clickable(onClick = onDismiss),
            )
        }
    }
}

private fun formatStoreSize(sizeBytes: Long): String = if (sizeBytes > 0L) {
    sizeBytes.toReadableSize()
} else {
    "Upstream size"
}

internal fun storePackSizeLaneLabel(pack: PackStoreSummary): String {
    val normalized = buildString {
        append(pack.title.lowercase())
        append(' ')
        append(pack.fileName.lowercase())
        append(' ')
        append(pack.tags.joinToString(" ").lowercase())
    }
    return when {
        "nano" in normalized || pack.sizeBytes in 1L..900_000_000L -> "Nano"
        "mini" in normalized || pack.sizeBytes in 900_000_001L..2_200_000_000L -> "Mini"
        "small" in normalized || pack.sizeBytes in 2_200_000_001L..4_500_000_000L -> "Small"
        else -> "Expanded"
    }
}

private fun isVisionSupportPack(pack: PackSummary): Boolean {
    val normalizedTags = pack.tags.joinToString(",").lowercase()
    return pack.category == PackCategory.Llm && (
        pack.fileName.contains("smolvlm", ignoreCase = true) ||
            pack.fileName.contains("vision", ignoreCase = true) ||
            pack.fileName.contains("vlm", ignoreCase = true) ||
            pack.title.contains("smolvlm", ignoreCase = true) ||
            pack.title.contains("vision", ignoreCase = true) ||
            normalizedTags.contains("vision") ||
            normalizedTags.contains("support")
        )
}

private fun isVisionSupportPack(pack: PackStoreSummary): Boolean {
    val normalizedTags = pack.tags.joinToString(",").lowercase()
    return pack.category == PackCategory.Llm && (
        pack.fileName.contains("smolvlm", ignoreCase = true) ||
            pack.fileName.contains("vision", ignoreCase = true) ||
            pack.fileName.contains("vlm", ignoreCase = true) ||
            pack.title.contains("smolvlm", ignoreCase = true) ||
            pack.title.contains("vision", ignoreCase = true) ||
            normalizedTags.contains("vision") ||
            normalizedTags.contains("support")
        )
}

private fun isWikipediaCatalogPack(pack: PackStoreSummary): Boolean {
    return pack.category == PackCategory.KnowledgeVault &&
        (
            pack.id == "vault-wikipedia-catalog" ||
                pack.title.contains("wikipedia", ignoreCase = true) ||
                pack.tags.any { it.contains("wikipedia", ignoreCase = true) }
            )
}

private fun packageStoreIcon(pack: PackStoreSummary): ImageVector = when (pack.category) {
    PackCategory.Llm -> Icons.Outlined.Memory
    PackCategory.Maps -> Icons.Outlined.Map
    PackCategory.KnowledgeVault -> if (isWikipediaCatalogPack(pack)) {
        Icons.Outlined.Public
    } else {
        Icons.Outlined.FolderOpen
    }
}

@Composable
private fun HardwareBenchmarkCard(
    hardwareProfile: HardwareProfile?,
    textModels: List<CompatibleModelSummary>,
    visionModels: List<CompatibleModelSummary>,
    onOpenModel: (String) -> Unit,
) {
    if (hardwareProfile == null) {
        PackCard(
            title = "Hardware benchmark",
            subtitle = "Scanning device telemetry for model-fit recommendations.",
            metadata = "Preparing RAM and storage profile...",
        )
        return
    }

    PackCard(
        title = "Hardware benchmark",
        subtitle = "Capability output feeding Hugging Face model recommendation and ranking.",
        metadata = "${hardwareProfile.tier.label.uppercase()} | RAM ${hardwareProfile.totalRamGb.toReadableStat()} | Free storage ${hardwareProfile.freeStorageGb.toReadableStat()} | ABI ${hardwareProfile.primaryAbi}",
        footer = buildString {
            append("Recommended text models:\n")
            append(textModels.joinToString("\n") { "${it.displayName} | ${it.recommendationBadge}" })
            append("\n\nRecommended vision models:\n")
            append(visionModels.joinToString("\n") { "${it.displayName} | ${it.recommendationBadge}" })
        },
    )
    Row(horizontalArrangement = Arrangement.spacedBy(LocalSpacing.current.sm)) {
        textModels.firstOrNull()?.let { model ->
            PrimaryButton(
                text = "Open Text Recommendation",
                onClick = { onOpenModel(model.repoId) },
                modifier = Modifier.weight(1f),
            )
        }
        visionModels.firstOrNull()?.let { model ->
            PrimaryButton(
                text = "Open Vision Recommendation",
                onClick = { onOpenModel(model.repoId) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ModelFilterSection(
    selectedModality: ModelModality,
    onSelectModality: (ModelModality) -> Unit,
    selectedFamily: String,
    onSelectFamily: (String) -> Unit,
    familyOptions: List<String>,
    selectedSizeTier: String,
    onSelectSizeTier: (String) -> Unit,
    sizeOptions: List<String>,
    selectedQuantization: String,
    onSelectQuantization: (String) -> Unit,
    quantizationOptions: List<String>,
    selectedLicense: String,
    onSelectLicense: (String) -> Unit,
    licenseOptions: List<String>,
    recommendedOnly: Boolean,
    onToggleRecommended: () -> Unit,
    installedOnly: Boolean,
    onToggleInstalled: () -> Unit,
    selectedSort: ModelSortOption,
    onSelectSort: (ModelSortOption) -> Unit,
) {
    val spacing = LocalSpacing.current

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(22.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Text(
                text = "Compatible model filters",
                style = MaterialTheme.typography.titleLarge,
            )
            FilterPillRow(
                label = "Modality",
                options = ModelModality.entries.map(ModelModality::label),
                selected = selectedModality.label,
                onSelect = { label ->
                    ModelModality.entries.firstOrNull { it.label == label }?.let(onSelectModality)
                },
            )
            FilterPillRow(
                label = "Family",
                options = familyOptions,
                selected = selectedFamily,
                onSelect = onSelectFamily,
            )
            FilterPillRow(
                label = "Size tier",
                options = sizeOptions,
                selected = selectedSizeTier,
                onSelect = onSelectSizeTier,
            )
            FilterPillRow(
                label = "Quantization",
                options = quantizationOptions,
                selected = selectedQuantization,
                onSelect = onSelectQuantization,
            )
            FilterPillRow(
                label = "License",
                options = licenseOptions,
                selected = selectedLicense,
                onSelect = onSelectLicense,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                CategoryPill(
                    modifier = Modifier.weight(1f),
                    label = if (recommendedOnly) "Recommended only" else "All recommendations",
                    selected = recommendedOnly,
                    onClick = onToggleRecommended,
                )
                CategoryPill(
                    modifier = Modifier.weight(1f),
                    label = if (installedOnly) "Installed only" else "All install states",
                    selected = installedOnly,
                    onClick = onToggleInstalled,
                )
            }
            FilterPillRow(
                label = "Sort",
                options = ModelSortOption.entries.map(ModelSortOption::label),
                selected = selectedSort.label,
                onSelect = { label ->
                    ModelSortOption.entries.firstOrNull { it.label == label }?.let(onSelectSort)
                },
            )
        }
    }
}

@Composable
private fun FilterPillRow(
    label: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    val spacing = LocalSpacing.current

    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            options.forEach { option ->
                CategoryPill(
                    label = option,
                    selected = selected == option,
                    onClick = { onSelect(option) },
                )
            }
        }
    }
}

@Composable
private fun CompatibleModelCard(
    model: CompatibleModelSummary,
    installedPacks: List<PackSummary>,
    downloadingPackIds: Set<String>,
    downloadProgressByPackId: Map<String, Float>,
    onOpenDetail: () -> Unit,
    onCancelDownload: (String) -> Unit,
) {
    val installedPack = installedPacks.firstInstalledPackFor(model)
    val activeDownloadFile = model.compatibleFiles.firstOrNull { it.generatedPackId in downloadingPackIds }
    val activeDownloadProgress = activeDownloadFile?.let { downloadProgressByPackId[it.generatedPackId] ?: 0f } ?: 0f

    PackCard(
        title = model.displayName,
        subtitle = "${model.summary}\n${model.recommendationBadge}",
        metadata = "${model.author} | ${model.modality.label} | ${model.sizeTier.label} | ${model.estimatedStorageGb.toReadableStat()}",
        progress = activeDownloadFile?.let { activeDownloadProgress },
        footer = buildString {
            append("License ${model.license.ifBlank { "Unknown" }} | Popularity ${model.downloads} downloads / ${model.likes} likes")
            append("\nRuntime ${model.fitTier.label} | ${model.recommendationReason}")
            installedPack?.let { pack ->
                append("\nInstalled as ${pack.fileName}")
                if (pack.setupStatus != ModelSetupStatus.NotApplicable) {
                    append(" | Setup ${pack.setupStatus.label}")
                }
            }
            activeDownloadFile?.let {
                append("\n")
                append(downloadProgressLabel(activeDownloadProgress))
            }
        },
        actionText = when {
            activeDownloadFile != null -> "Cancel Download"
            else -> "View Details"
        },
        onAction = {
            if (activeDownloadFile != null) {
                onCancelDownload(activeDownloadFile.generatedPackId)
            } else {
                onOpenDetail()
            }
        },
    )
}

@Composable
private fun CompatibleModelFileCard(
    file: CompatibleModelFile,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val spacing = LocalSpacing.current

    Surface(
        color = if (selected) {
            MaterialTheme.colorScheme.surface
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        },
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            Text(text = file.fileName, style = MaterialTheme.typography.titleLarge)
            Text(
                text = "${file.quantization} | ${file.totalDownloadSizeBytes.toReadableSize()} total",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
            )
            if (file.auxiliaryParts.isNotEmpty()) {
                Text(
                    text = "Includes ${file.auxiliaryParts.joinToString { it.fileName }}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

internal fun List<PackSummary>.firstInstalledPackFor(model: CompatibleModelSummary): PackSummary? = firstOrNull { pack ->
    model.compatibleFiles.any { file -> file.generatedPackId == pack.id }
}

internal fun deriveAlternativeCompatibleModels(
    searchQuery: String,
    fallbackCatalog: List<CompatibleModelSummary>,
    modality: ModelModality,
    family: String,
    sizeTier: String,
    quantization: String,
    license: String,
    accessFilter: ModelAccessFilter,
    recommendedOnly: Boolean,
    installedOnly: Boolean,
    installedPacks: List<PackSummary>,
    sort: ModelSortOption,
): List<CompatibleModelSummary> {
    if (searchQuery.isBlank()) return emptyList()
    return fallbackCatalog.applyFilters(
        searchQuery = "",
        modality = modality,
        family = family,
        sizeTier = sizeTier,
        quantization = quantization,
        license = license,
        accessFilter = accessFilter,
        recommendedOnly = recommendedOnly,
        installedOnly = installedOnly,
        installedPacks = installedPacks,
    ).sortedFor(sort)
}

internal fun List<CompatibleModelSummary>.applyFilters(
    searchQuery: String,
    modality: ModelModality,
    family: String,
    sizeTier: String,
    quantization: String,
    license: String,
    accessFilter: ModelAccessFilter,
    recommendedOnly: Boolean,
    installedOnly: Boolean,
    installedPacks: List<PackSummary>,
): List<CompatibleModelSummary> = filter { model ->
    val matchesSearch = searchQuery.isBlank() || buildString {
        append(model.displayName).append(' ')
        append(model.author).append(' ')
        append(model.summary).append(' ')
        append(model.modelFamily).append(' ')
        append(model.tags.joinToString(" "))
    }.contains(searchQuery.trim(), ignoreCase = true)
    val matchesFamily = family == "All" || model.modelFamily == family
    val matchesSizeTier = sizeTier == "All" || model.sizeTier.label == sizeTier
    val matchesQuantization = quantization == "All" || model.compatibleFiles.any { it.quantization == quantization }
    val matchesLicense = license == "All" || model.license == license
    val matchesAccess = when (accessFilter) {
        ModelAccessFilter.Public -> !model.gated && !model.privateRepo
    }
    val matchesRecommended = !recommendedOnly || model.fitTier != com.vasyl.survivalai.core.common.model.ModelFitTier.HeavySupported
    val matchesInstalled = !installedOnly || installedPacks.firstInstalledPackFor(model) != null
    matchesSearch &&
        model.modality == modality &&
        matchesFamily &&
        matchesSizeTier &&
        matchesQuantization &&
        matchesLicense &&
        matchesAccess &&
        matchesRecommended &&
        matchesInstalled
}

internal fun List<CompatibleModelSummary>.sortedFor(sort: ModelSortOption): List<CompatibleModelSummary> = when (sort) {
    ModelSortOption.Recommended -> sortedWith(
        compareByDescending<CompatibleModelSummary> { it.recommendationScore }
            .thenBy { it.estimatedStorageGb },
    )
    ModelSortOption.Smallest -> sortedBy { it.compatibleFiles.minOfOrNull(CompatibleModelFile::totalDownloadSizeBytes) ?: Long.MAX_VALUE }
    ModelSortOption.Largest -> sortedByDescending { it.compatibleFiles.maxOfOrNull(CompatibleModelFile::totalDownloadSizeBytes) ?: 0L }
    ModelSortOption.Popular -> sortedByDescending { it.downloads }
    ModelSortOption.Recent -> sortedWith(compareBy<CompatibleModelSummary> { it.lastUpdatedTimestamp }.reversed())
}

internal fun CompatibleModelFile.toPackStoreSummary(model: CompatibleModelSummary): PackStoreSummary = PackStoreSummary(
    id = generatedPackId,
    title = model.displayName,
    fileName = fileName,
    category = PackCategory.Llm,
    sizeBytes = totalDownloadSizeBytes,
    description = model.summary,
    formatSpec = if (model.modality == ModelModality.Vision) {
        "GGUF + mmproj"
    } else {
        "GGUF"
    },
    hardwareFit = model.fitTier.label,
    tags = buildList {
        add("Hugging Face")
        add(model.modality.label)
        add(model.modelFamily)
        if (model.modality == ModelModality.Vision) {
            add("Support")
        } else {
            add("Agent")
        }
        add(quantization)
    },
    deliveryMode = PackStoreDeliveryMode.DirectDownload,
    providerLabel = "Hugging Face",
    sourceUrl = downloadUrl,
    downloadParts = if (auxiliaryParts.isEmpty()) {
        emptyList()
    } else {
        listOf(
            com.vasyl.survivalai.core.common.model.PackDownloadPart(
                fileName = fileName,
                downloadUrl = downloadUrl,
                sizeBytes = sizeBytes,
            ),
        ) + auxiliaryParts.map { part ->
            com.vasyl.survivalai.core.common.model.PackDownloadPart(
                fileName = part.fileName,
                downloadUrl = part.downloadUrl,
                sizeBytes = part.sizeBytes,
            )
        }
    },
)

internal const val indeterminateDownloadProgress = -1f

/** Returns whether a new request may become the active download for a pack. */
internal fun canStartPackDownload(activeJob: kotlinx.coroutines.Job?): Boolean =
    activeJob == null || activeJob.isCompleted

internal fun downloadProgressFraction(downloadedBytes: Long, totalBytes: Long?): Float =
    if (totalBytes != null && totalBytes > 0L) {
        (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
    } else {
        indeterminateDownloadProgress
    }

internal fun downloadProgressLabel(progress: Float): String =
    if (progress < 0f) {
        "Download in progress"
    } else {
        "Download progress ${(progress.coerceIn(0f, 1f) * 100f).toInt()}%"
    }

internal fun estimatedRequiredAppBytes(pack: PackStoreSummary): Long {
    val downloadBytes = when {
        pack.downloadParts.isNotEmpty() -> pack.downloadParts.sumOf { it.sizeBytes.coerceAtLeast(0L) }
        pack.sizeBytes > 0L -> pack.sizeBytes
        else -> 0L
    }
    if (downloadBytes <= 0L) return 0L
    return if (downloadBytes >= Long.MAX_VALUE / 2L) {
        Long.MAX_VALUE
    } else {
        downloadBytes * 2L
    }
}

internal fun CompatibleModelSummary.toPostInstallSetupState(
    selectedFile: CompatibleModelFile,
    fromBenchmarkRecommendation: Boolean,
): PostInstallSetupState = PostInstallSetupState(
    packId = selectedFile.generatedPackId,
    modelTitle = displayName,
    modelFamily = modelFamily,
    modality = modality,
    recommendationReason = recommendationReason,
    fromBenchmarkRecommendation = fromBenchmarkRecommendation,
)
