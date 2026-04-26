package com.vasyl.survivalai.feature.onboarding

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.google.gson.Gson
import com.vasyl.survivalai.core.common.model.HardwareProfile
import com.vasyl.survivalai.core.common.model.HardwareTier
import com.vasyl.survivalai.core.common.model.MapSourceOptionSummary
import com.vasyl.survivalai.core.common.model.ModelSetupStatus
import com.vasyl.survivalai.core.common.model.OfflineMapCatalogState
import com.vasyl.survivalai.core.common.model.PackCategory
import com.vasyl.survivalai.core.common.model.PackStoreDeliveryMode
import com.vasyl.survivalai.core.common.model.PackStoreSummary
import com.vasyl.survivalai.core.common.model.PackSummary
import com.vasyl.survivalai.core.data.preferences.AppPreferencesRepository
import com.vasyl.survivalai.core.data.repository.AgentRepository
import com.vasyl.survivalai.core.data.repository.PacksRepository
import com.vasyl.survivalai.core.data.repository.MapPackLifecycleManager
import com.vasyl.survivalai.core.network.repository.PackageStoreRepository
import com.vasyl.survivalai.core.storage.DeviceCapabilityAnalyzer
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.Locale
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val preferencesRepository: AppPreferencesRepository,
    private val packsRepository: PacksRepository,
    private val agentRepository: AgentRepository,
    private val mapPackLifecycleManager: MapPackLifecycleManager,
    private val packageStoreRepository: PackageStoreRepository,
    private val deviceCapabilityAnalyzer: DeviceCapabilityAnalyzer,
) : ViewModel() {

    private val workManager: WorkManager = WorkManager.getInstance(appContext)
    private val gson = Gson()

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    private val workSnapshots = MutableStateFlow<Map<String, PackProvisionSnapshot>>(emptyMap())
    private val workObserverJobs = mutableMapOf<String, Job>()

    private var beginAllJob: Job? = null

    private var hardwareProfile: HardwareProfile? = null
    private var hasHardwareProfile = false

    private var installedPacks: List<PackSummary> = emptyList()
    private var mapCatalogState: OfflineMapCatalogState = OfflineMapCatalogState()

    private var catalogPacks: List<PackStoreSummary> = emptyList()
    private var mapSourceOptions: List<MapSourceOptionSummary> = emptyList()

    private val itemAssignments = mutableMapOf<ProvisioningItemId, PackStoreSummary>()
    private val itemOverrides = mutableMapOf<ProvisioningItemId, ProvisioningOverride>()
    private var resolvedMapLabel = "Canada Boundary"

    private var blockingError: String? = null
    private var nonBlockingMessage: String? = null

    init {
        observeInstalledState()
        viewModelScope.launch {
            runCatching {
                preferencesRepository.setOnboardingComplete(false)
            }
        }
        beginAll(force = false)
    }

    fun beginAll(force: Boolean) {
        if (!force && beginAllJob?.isActive == true) return
        beginAllJob = viewModelScope.launch {
            if (force) {
                itemOverrides.clear()
                itemAssignments.clear()
                resolvedMapLabel = "Canada Boundary"
                syncWorkObservers(emptySet())
            }
            blockingError = null
            nonBlockingMessage = null
            pushState()

            val assessedHardware = runCatching { deviceCapabilityAnalyzer.analyze() }
            assessedHardware.onSuccess { profile ->
                hardwareProfile = profile
                hasHardwareProfile = true
            }.onFailure { throwable ->
                hasHardwareProfile = false
                hardwareProfile = null
                blockingError = throwable.message ?: "Device capability assessment failed."
            }

            val catalogResult = runCatching { packageStoreRepository.fetchCatalog() }
            if (catalogResult.isFailure) {
            catalogPacks = emptyList()
            mapSourceOptions = emptyList()
            blockingError = catalogResult.exceptionOrNull()?.message ?: "Package catalog refresh failed."
            applyDeferredModelAndVision()
            itemAssignments.remove(ProvisioningItemId.MapBoundaryOverlay)
            itemOverrides[ProvisioningItemId.MapBoundaryOverlay] = ProvisioningOverride(
                status = ProvisioningItemStatus.Failed,
                message = "Map source catalog unavailable.",
                required = true,
                retryAvailable = true,
            )
            syncWorkObservers(currentObservedPackIds())
            pushState()
            return@launch
        }

            catalogPacks = catalogResult.getOrThrow()
            loadMapSourceOptions(catalogPacks)
            configureModelProvisioning(force = force)
            configureVisionProvisioning(force = force)
            configureMapProvisioning(force = force)
            pushState()
        }
    }

    fun retryProvisioningItem(itemId: ProvisioningItemId) {
        val assignedPack = itemAssignments[itemId]
        if (assignedPack != null) {
            itemOverrides.remove(itemId)
            enqueueProvisionWork(pack = assignedPack, replace = true)
            pushState()
            return
        }

        when (itemId) {
            ProvisioningItemId.MapBoundaryOverlay -> {
                viewModelScope.launch {
                    configureMapProvisioning(force = true)
                    pushState()
                }
            }

            ProvisioningItemId.CoreAiModel,
            ProvisioningItemId.VisionPack,
            -> beginAll(force = true)
        }
    }

    fun onContinue() {
        val state = _uiState.value
        if (!state.allRequiredComplete) return
        viewModelScope.launch {
            runCatching {
                finalizeProvisionedAgentSetup()
                preferencesRepository.setOnboardingComplete(true)
            }.onFailure { throwable ->
                nonBlockingMessage = throwable.message ?: "Unable to complete onboarding."
                pushState()
            }
        }
    }

    private suspend fun finalizeProvisionedAgentSetup() {
        val coreModelPack = itemAssignments[ProvisioningItemId.CoreAiModel]
            ?.let { assignedPack -> installedPacks.firstOrNull { it.id == assignedPack.id } }
            ?.takeIf { it.localPath.isNotBlank() && File(it.localPath).exists() }
        if (coreModelPack != null) {
            agentRepository.seedDefaultAgent()
            packsRepository.updatePackSetupStatus(coreModelPack.id, ModelSetupStatus.Configured)
        }

        val visionPack = itemAssignments[ProvisioningItemId.VisionPack]
            ?.let { assignedPack -> installedPacks.firstOrNull { it.id == assignedPack.id } }
            ?.takeIf { it.localPath.isNotBlank() && File(it.localPath).exists() }
        if (visionPack != null) {
            preferencesRepository.setSelectedVisionSupportPackId(visionPack.id)
            packsRepository.updatePackSetupStatus(visionPack.id, ModelSetupStatus.Configured)
        }
    }

    private suspend fun loadMapSourceOptions(packs: List<PackStoreSummary>) {
        val mapSourcePack = packs.firstOrNull { pack ->
            pack.category == PackCategory.Maps &&
                pack.deliveryMode == PackStoreDeliveryMode.ExternalCatalog
        }
        if (mapSourcePack == null) {
            mapSourceOptions = emptyList()
            itemOverrides[ProvisioningItemId.MapBoundaryOverlay] = ProvisioningOverride(
                status = ProvisioningItemStatus.Failed,
                message = "Map source catalog unavailable.",
                required = true,
                retryAvailable = true,
            )
            return
        }

        val optionsResult = runCatching {
            packageStoreRepository.fetchMapSourceOptions(mapSourcePack.id)
        }
        optionsResult.onSuccess { options ->
            mapSourceOptions = options
        }.onFailure { throwable ->
            mapSourceOptions = emptyList()
            itemOverrides[ProvisioningItemId.MapBoundaryOverlay] = ProvisioningOverride(
                status = ProvisioningItemStatus.Failed,
                message = throwable.message ?: "Map source catalog unavailable.",
                required = true,
                retryAvailable = true,
            )
        }
    }

    private fun configureModelProvisioning(force: Boolean) {
        val modelSupportedByHardware = hardwareProfile
            ?.supportedModels
            ?.any { spec -> spec.family == com.vasyl.survivalai.core.common.model.SupportedModelFamily.Chat }
            ?: true
        val selectedModel = selectRecommendedModelPack(
            hardwareProfile = hardwareProfile.takeIf { hasHardwareProfile },
            storePacks = catalogPacks,
        )
        if (selectedModel == null) {
            itemAssignments.remove(ProvisioningItemId.CoreAiModel)
            itemOverrides[ProvisioningItemId.CoreAiModel] = if (!modelSupportedByHardware) {
                ProvisioningOverride(
                    status = ProvisioningItemStatus.Deferred,
                    message = "Deferred — model pending",
                    required = false,
                    retryAvailable = false,
                )
            } else {
                ProvisioningOverride(
                    status = ProvisioningItemStatus.Failed,
                    message = "No compatible downloadable model pack is available.",
                    required = true,
                    retryAvailable = true,
                )
            }
            syncWorkObservers(currentObservedPackIds())
            return
        }

        itemAssignments[ProvisioningItemId.CoreAiModel] = selectedModel
        itemOverrides.remove(ProvisioningItemId.CoreAiModel)
        enqueueProvisionWork(pack = selectedModel, replace = force)
    }

    private fun configureVisionProvisioning(force: Boolean) {
        val selectedVision = selectVisionSupportPack(
            hardwareProfile = hardwareProfile.takeIf { hasHardwareProfile },
            storePacks = catalogPacks,
        )
        if (selectedVision == null) {
            itemAssignments.remove(ProvisioningItemId.VisionPack)
            itemOverrides[ProvisioningItemId.VisionPack] = ProvisioningOverride(
                status = ProvisioningItemStatus.Deferred,
                message = "Deferred — vision support pending",
                required = false,
                retryAvailable = false,
            )
            syncWorkObservers(currentObservedPackIds())
            return
        }

        itemAssignments[ProvisioningItemId.VisionPack] = selectedVision
        itemOverrides.remove(ProvisioningItemId.VisionPack)
        enqueueProvisionWork(pack = selectedVision, replace = force)
    }

    private suspend fun configureMapProvisioning(force: Boolean) {
        if (mapSourceOptions.isEmpty()) {
            itemAssignments.remove(ProvisioningItemId.MapBoundaryOverlay)
            if (itemOverrides[ProvisioningItemId.MapBoundaryOverlay] == null) {
                itemOverrides[ProvisioningItemId.MapBoundaryOverlay] = ProvisioningOverride(
                    status = ProvisioningItemStatus.Failed,
                    message = "Map source catalog unavailable.",
                    required = true,
                    retryAvailable = true,
                )
            }
            syncWorkObservers(currentObservedPackIds())
            return
        }

        val locationFix = if (hasLocationPermission(appContext)) {
            acquireLocationFixWithRetry()
        } else {
            null
        }

        val selectedMap = resolveMapPackRecommendations(
            options = mapSourceOptions,
            fix = locationFix,
            fallbackRegion = resolveDefaultMapFallbackRegion(),
        ).firstOrNull()

        if (selectedMap == null) {
            setMapSkipped(message = "Skipped (no map match)")
            return
        }

        resolvedMapLabel = selectedMap.title.ifBlank { "Canada Boundary" }
        itemAssignments[ProvisioningItemId.MapBoundaryOverlay] = selectedMap
        itemOverrides.remove(ProvisioningItemId.MapBoundaryOverlay)
        enqueueProvisionWork(pack = selectedMap, replace = force)
    }

    private fun applyDeferredModelAndVision() {
        itemAssignments.remove(ProvisioningItemId.CoreAiModel)
        itemAssignments.remove(ProvisioningItemId.VisionPack)
        itemOverrides[ProvisioningItemId.CoreAiModel] = ProvisioningOverride(
            status = ProvisioningItemStatus.Deferred,
            message = "Deferred — model pending",
            required = false,
            retryAvailable = false,
        )
        itemOverrides[ProvisioningItemId.VisionPack] = ProvisioningOverride(
            status = ProvisioningItemStatus.Deferred,
            message = "Deferred — vision support pending",
            required = false,
            retryAvailable = false,
        )
        syncWorkObservers(currentObservedPackIds())
    }

    private fun setMapSkipped(message: String) {
        itemAssignments.remove(ProvisioningItemId.MapBoundaryOverlay)
        itemOverrides[ProvisioningItemId.MapBoundaryOverlay] = ProvisioningOverride(
            status = ProvisioningItemStatus.Skipped,
            message = message,
            required = true,
            retryAvailable = false,
        )
        syncWorkObservers(currentObservedPackIds())
    }

    private fun enqueueProvisionWork(pack: PackStoreSummary, replace: Boolean) {
        if (isPackInstalledLocally(pack.id) || isMapPackRenderable(pack.id)) {
            workSnapshots.update { snapshots ->
                snapshots + (pack.id to PackProvisionSnapshot(stage = PackProvisionStage.Ready))
            }
            pushState()
            return
        }

        val request = OneTimeWorkRequestBuilder<OnboardingPackProvisionWorker>()
            .setInputData(
                workDataOf(
                    KEY_PACK_JSON to gson.toJson(pack),
                ),
            )
            .build()

        val workName = onboardingProvisionWorkName(pack.id)
        workManager.enqueueUniqueWork(
            workName,
            if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
            request,
        )
        syncWorkObservers(currentObservedPackIds())
    }

    private fun currentObservedPackIds(): Set<String> = itemAssignments.values.map { pack -> pack.id }.toSet()

    private fun syncWorkObservers(packIds: Set<String>) {
        val stalePackIds = workObserverJobs.keys - packIds
        stalePackIds.forEach { stalePackId ->
            workObserverJobs.remove(stalePackId)?.cancel()
            workSnapshots.update { snapshots -> snapshots - stalePackId }
        }
        packIds.forEach(::ensureWorkObserver)
    }

    private fun ensureWorkObserver(packId: String) {
        if (workObserverJobs.containsKey(packId)) return
        workObserverJobs[packId] = viewModelScope.launch {
            while (isActive) {
                val infos = withContext(Dispatchers.IO) {
                    runCatching {
                        workManager.getWorkInfosForUniqueWork(onboardingProvisionWorkName(packId)).get()
                    }.getOrDefault(emptyList())
                }
                val info = infos.firstOrNull()
                val snapshot = info.toPackProvisionSnapshot()
                workSnapshots.update { snapshots ->
                    snapshots + (packId to snapshot)
                }
                if (snapshot.stage == PackProvisionStage.Failed && !snapshot.message.isNullOrBlank()) {
                    nonBlockingMessage = snapshot.message
                }
                pushState()
                delay(750)
            }
        }
    }

    private fun WorkInfo?.toPackProvisionSnapshot(): PackProvisionSnapshot = when {
        this == null -> PackProvisionSnapshot(stage = PackProvisionStage.Waiting)
        state == WorkInfo.State.SUCCEEDED -> {
            outputData.toPackProvisionSnapshot().copy(stage = PackProvisionStage.Ready)
        }

        state == WorkInfo.State.FAILED || state == WorkInfo.State.CANCELLED -> {
            val payload = outputData.toPackProvisionSnapshot()
            payload.copy(stage = PackProvisionStage.Failed)
        }

        state == WorkInfo.State.RUNNING -> progress.toPackProvisionSnapshot()
        else -> PackProvisionSnapshot(stage = PackProvisionStage.Waiting)
    }

    private fun observeInstalledState() {
        viewModelScope.launch {
            packsRepository.observePacks().collectLatest { packs ->
                installedPacks = packs
                pushState()
            }
        }
        viewModelScope.launch {
            mapPackLifecycleManager.observeCatalogState().collectLatest { catalogState ->
                mapCatalogState = catalogState
                pushState()
            }
        }
    }

    private fun pushState() {
        val modelItem = buildDownloadItem(
            id = ProvisioningItemId.CoreAiModel,
            defaultTitle = "Core AI Model",
            override = itemOverrides[ProvisioningItemId.CoreAiModel],
            assignedPack = itemAssignments[ProvisioningItemId.CoreAiModel],
            completeCheck = { pack -> isPackInstalledLocally(pack.id) },
            completeMessage = "✓ Done",
        )

        val visionItem = buildDownloadItem(
            id = ProvisioningItemId.VisionPack,
            defaultTitle = "Vision Pack",
            override = itemOverrides[ProvisioningItemId.VisionPack],
            assignedPack = itemAssignments[ProvisioningItemId.VisionPack],
            completeCheck = { pack -> isPackInstalledLocally(pack.id) },
            completeMessage = "✓ Done",
            isRequired = false,
        )
        val mapItem = buildDownloadItem(
            id = ProvisioningItemId.MapBoundaryOverlay,
            defaultTitle = resolvedMapLabel,
            override = itemOverrides[ProvisioningItemId.MapBoundaryOverlay],
            assignedPack = itemAssignments[ProvisioningItemId.MapBoundaryOverlay],
            completeCheck = { pack -> isMapPackRenderable(pack.id) },
            completeMessage = "✓ Done",
        )

        val downloads = listOf(modelItem, visionItem, mapItem)
        val allRequiredComplete = allRequiredProvisioningItemsComplete(downloads)
        _uiState.value = OnboardingUiState(
            deviceInfo = hardwareProfile
                ?.takeIf { hasHardwareProfile }
                ?.toDeviceInfo(),
            downloads = downloads,
            allRequiredComplete = allRequiredComplete,
            blockingError = blockingError,
            nonBlockingMessage = nonBlockingMessage,
        )
    }

    private fun buildDownloadItem(
        id: ProvisioningItemId,
        defaultTitle: String,
        override: ProvisioningOverride?,
        assignedPack: PackStoreSummary?,
        completeCheck: (PackStoreSummary) -> Boolean,
        completeMessage: String,
        isRequired: Boolean = true,
    ): ProvisioningItemUiModel {
        if (override != null) {
            return ProvisioningItemUiModel(
                id = id,
                title = defaultTitle,
                status = override.status,
                progress = if (override.status == ProvisioningItemStatus.Complete) 1f else 0f,
                detailMessage = override.message,
                isRequired = override.required,
                retryAvailable = override.retryAvailable,
            )
        }

        if (assignedPack == null) {
            return ProvisioningItemUiModel(
                id = id,
                title = defaultTitle,
                status = ProvisioningItemStatus.Pending,
                progress = 0f,
                detailMessage = "Queued",
                isRequired = isRequired,
                retryAvailable = false,
            )
        }

        if (completeCheck(assignedPack)) {
            return ProvisioningItemUiModel(
                id = id,
                title = defaultTitle,
                status = ProvisioningItemStatus.Complete,
                progress = 1f,
                downloadedBytes = assignedPack.sizeBytes.takeIf { it > 0L },
                totalBytes = assignedPack.sizeBytes.takeIf { it > 0L },
                detailMessage = completeMessage,
                isRequired = isRequired,
                retryAvailable = false,
            )
        }

        val snapshot = resolvePackProvisionSnapshot(assignedPack.id)
        val status = provisioningStatusFromPackStage(snapshot.stage)
        return ProvisioningItemUiModel(
            id = id,
            title = defaultTitle,
            status = status,
            progress = snapshot.progress,
            downloadedBytes = snapshot.downloadedBytes,
            totalBytes = snapshot.totalBytes ?: assignedPack.sizeBytes.takeIf { it > 0L },
            detailMessage = snapshot.message,
            isRequired = isRequired,
            retryAvailable = status == ProvisioningItemStatus.Failed,
        )
    }

    private fun resolvePackProvisionSnapshot(packId: String): PackProvisionSnapshot {
        if (isPackInstalledLocally(packId) || isMapPackRenderable(packId)) {
            return PackProvisionSnapshot(stage = PackProvisionStage.Ready)
        }
        return workSnapshots.value[packId] ?: PackProvisionSnapshot(stage = PackProvisionStage.Waiting)
    }

    private fun isPackInstalledLocally(packId: String): Boolean = installedPacks.any { pack ->
        pack.id == packId && pack.localPath.isNotBlank() && File(pack.localPath).exists()
    }

    private fun isMapPackRenderable(packId: String): Boolean = mapCatalogState.packs.any { packState ->
        packState.pack.id == packId && packState.descriptor.isPrimaryMapRenderable
    }

    private fun resolveDefaultMapFallbackRegion(): String? {
        val groupLabels = mapSourceOptions
            .map { it.groupLabel.trim() }
            .filter { it.isNotBlank() }
            .distinct()
        if (groupLabels.isEmpty()) return null

        val preferredGroups = listOf(
            "Canada",
            "United States",
            "Germany",
            "France",
            "Ukraine",
            "Japan",
        )
        preferredGroups.firstOrNull { preferred ->
            groupLabels.any { label -> label.equals(preferred, ignoreCase = true) }
        }?.let { return it }

        return groupLabels.firstOrNull { label ->
            label.contains("Canada", ignoreCase = true) || label.contains("United States", ignoreCase = true)
        } ?: groupLabels.firstOrNull()
    }

    private suspend fun acquireLocationFixWithRetry(): LocationFix? {
        val firstAttempt = resolveLocationFixWithTimeout(timeoutMillis = 5_000L)
        if (firstAttempt != null) return firstAttempt
        delay(1_250L)
        return resolveLocationFixWithTimeout(timeoutMillis = 5_000L)
    }

    @SuppressLint("MissingPermission")
    private suspend fun resolveLocationFixWithTimeout(timeoutMillis: Long): LocationFix? = withTimeoutOrNull(timeoutMillis) {
        val locationManager = appContext.getSystemService(LocationManager::class.java)
            ?: return@withTimeoutOrNull null

        val hasFinePermission = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

        val providerPreference = buildList {
            if (hasFinePermission) add(LocationManager.GPS_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.PASSIVE_PROVIDER)
        }

        val lastKnown = providerPreference.mapNotNull { provider ->
            runCatching { locationManager.getLastKnownLocation(provider) }.getOrNull()
        }.maxByOrNull { location -> location.time }

        if (lastKnown != null) {
            return@withTimeoutOrNull buildLocationFix(
                context = appContext,
                location = lastKnown,
                forcedCoarse = !hasFinePermission,
            )
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return@withTimeoutOrNull null
        }

        val provider = providerPreference.firstOrNull { providerName ->
            runCatching { locationManager.isProviderEnabled(providerName) }.getOrDefault(false)
        } ?: return@withTimeoutOrNull null

        suspendCancellableCoroutine { continuation ->
            runCatching {
                locationManager.getCurrentLocation(
                    provider,
                    null,
                    ContextCompat.getMainExecutor(appContext),
                ) { location ->
                    if (!continuation.isActive) return@getCurrentLocation
                    continuation.resume(
                        location?.let {
                            buildLocationFix(
                                context = appContext,
                                location = it,
                                forcedCoarse = !hasFinePermission,
                            )
                        },
                    )
                }
            }.onFailure {
                if (continuation.isActive) {
                    continuation.resume(null)
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun buildLocationFix(
        context: Context,
        location: Location,
        forcedCoarse: Boolean,
    ): LocationFix {
        val geocoderCountry = runCatching {
            if (!Geocoder.isPresent()) return@runCatching null
            Geocoder(context, Locale.getDefault())
                .getFromLocation(location.latitude, location.longitude, 1)
                ?.firstOrNull()
        }.getOrNull()

        val isCoarse = forcedCoarse || location.provider == LocationManager.NETWORK_PROVIDER

        return LocationFix(
            latitude = location.latitude,
            longitude = location.longitude,
            countryCode = geocoderCountry?.countryCode,
            countryName = geocoderCountry?.countryName,
            adminArea = geocoderCountry?.adminArea,
            usedCoarseLocation = isCoarse,
        )
    }
}

private data class ProvisioningOverride(
    val status: ProvisioningItemStatus,
    val message: String? = null,
    val required: Boolean,
    val retryAvailable: Boolean,
)

private fun hasLocationPermission(context: Context): Boolean {
    val fineGranted = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED
    val coarseGranted = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_COARSE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED
    return fineGranted || coarseGranted
}

private fun HardwareProfile.toDeviceInfo(): DeviceInfo {
    val dataStat = runCatching {
        StatFs(Environment.getDataDirectory().absolutePath)
    }.getOrNull()
    val totalStorageGb = dataStat?.totalBytes?.toGigabytes() ?: freeStorageGb
    val normalizedAbi = primaryAbi.ifBlank {
        Build.SUPPORTED_ABIS.firstOrNull().orEmpty()
    }
    return DeviceInfo(
        totalRamGb = totalRamGb,
        availableRamGb = availableRamGb,
        usedRamGb = (totalRamGb - availableRamGb).coerceAtLeast(0.0),
        freeStorageGb = freeStorageGb,
        totalStorageGb = totalStorageGb,
        cpuCores = cpuCores,
        primaryAbi = normalizedAbi,
        acceleratorLabel = acceleratorLabel,
        tierLabel = when (tier) {
            HardwareTier.Field -> "FIELD TIER"
            HardwareTier.Expedition -> "STANDARD"
            HardwareTier.Command -> "HIGH-END"
        },
    )
}

private fun Long.toGigabytes(): Double = this / 1024.0 / 1024.0 / 1024.0

