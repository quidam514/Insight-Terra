package com.vasyl.survivalai.core.data.repository

import android.util.Log
import com.vasyl.survivalai.core.common.model.OfflineMapActivationOutcome
import com.vasyl.survivalai.core.common.model.OfflineMapActivationResult
import com.vasyl.survivalai.core.common.model.OfflineMapCatalogState
import com.vasyl.survivalai.core.common.model.OfflineMapPackLifecycleStatus
import com.vasyl.survivalai.core.common.model.OfflineMapPackState
import com.vasyl.survivalai.core.common.model.PackCategory
import com.vasyl.survivalai.core.common.model.PackSource
import com.vasyl.survivalai.core.common.model.PackStatus
import com.vasyl.survivalai.core.common.model.PackSummary
import com.vasyl.survivalai.core.data.db.dao.PacksDao
import com.vasyl.survivalai.core.data.db.entity.PackEntity
import com.vasyl.survivalai.core.data.preferences.AppPreferencesRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

interface MapPackLifecycleManager {
    fun observeCatalogState(): Flow<OfflineMapCatalogState>

    suspend fun activatePack(packId: String): OfflineMapActivationResult

    suspend fun clearActivePack(): OfflineMapActivationResult

    suspend fun onPackInstalled(packId: String): OfflineMapActivationResult

    suspend fun onPackRemoved(packId: String): OfflineMapActivationResult

    suspend fun reportRuntimeFailure(packId: String, errors: List<String>): OfflineMapActivationResult

    suspend fun clearRuntimeFailure(packId: String)

    suspend fun resetRuntimeFailures()

    suspend fun reconcileSelection(): OfflineMapActivationResult
}

@Singleton
class DefaultMapPackLifecycleManager @Inject constructor(
    private val packsDao: PacksDao,
    private val preferencesRepository: AppPreferencesRepository,
    private val offlineMapPackInspector: OfflineMapPackInspector,
) : MapPackLifecycleManager {
    private val runtimeFailures = MutableStateFlow<Map<String, List<String>>>(emptyMap())

    override fun observeCatalogState(): Flow<OfflineMapCatalogState> = combine(
        packsDao.observeByCategory(PackCategory.Maps.name),
        preferencesRepository.observePreferences(),
        runtimeFailures,
    ) { mapPackEntities, preferences, runtimeFailures ->
        withContext(Dispatchers.IO) {
            buildCatalogState(
                mapPacks = mapPackEntities.map(PackEntity::toMapPackSummary),
                selectedPackId = preferences.selectedMapPackId,
                runtimeFailures = runtimeFailures,
            )
        }
    }

    override suspend fun activatePack(packId: String): OfflineMapActivationResult = withContext(Dispatchers.IO) {
        clearRuntimeFailureInternal(packId)
        val state = currentCatalogState()
        val packState = state.packs.firstOrNull { it.pack.id == packId }
            ?: return@withContext OfflineMapActivationResult(
                outcome = OfflineMapActivationOutcome.MissingPack,
                activePackId = state.activePackId,
                message = "The selected offline map is no longer available.",
            )
        if (!packState.descriptor.isPrimaryMapRenderable) {
            return@withContext OfflineMapActivationResult(
                outcome = OfflineMapActivationOutcome.InvalidPack,
                activePackId = state.activePackId,
                message = inactiveMapPackMessage(packState),
                packState = packState,
            )
        }
        if (state.activePackId == packId) {
            return@withContext OfflineMapActivationResult(
                outcome = OfflineMapActivationOutcome.AlreadyActive,
                activePackId = packId,
                message = "${packState.pack.title} is already the active offline map.",
                packState = packState.copy(lifecycleStatus = OfflineMapPackLifecycleStatus.Active),
            )
        }

        Log.i(TAG, "Activating offline map pack $packId")
        preferencesRepository.setSelectedMapPackId(packId)
        OfflineMapActivationResult(
            outcome = OfflineMapActivationOutcome.Activated,
            activePackId = packId,
            message = "${packState.pack.title} is now the active offline map.",
            packState = packState.copy(lifecycleStatus = OfflineMapPackLifecycleStatus.Active),
        )
    }

    override suspend fun clearActivePack(): OfflineMapActivationResult = withContext(Dispatchers.IO) {
        val state = currentCatalogState()
        if (state.selectedPackId.isBlank()) {
            return@withContext OfflineMapActivationResult(
                outcome = OfflineMapActivationOutcome.NoChange,
                activePackId = "",
                message = "The tactical grid is already active.",
            )
        }
        Log.i(TAG, "Clearing offline map selection ${state.selectedPackId}")
        preferencesRepository.setSelectedMapPackId("")
        OfflineMapActivationResult(
            outcome = OfflineMapActivationOutcome.Cleared,
            activePackId = "",
            message = "Reverted to the built-in tactical grid.",
        )
    }

    override suspend fun onPackInstalled(packId: String): OfflineMapActivationResult = withContext(Dispatchers.IO) {
        clearRuntimeFailureInternal(packId)
        val state = currentCatalogState()
        val installedPack = state.packs.firstOrNull { it.pack.id == packId }
            ?: return@withContext OfflineMapActivationResult(
                outcome = OfflineMapActivationOutcome.MissingPack,
                activePackId = state.activePackId,
                message = "Installed offline map could not be located after registration.",
            )
        if (!installedPack.descriptor.isRenderable || installedPack.descriptor.validationErrors.isNotEmpty()) {
            return@withContext OfflineMapActivationResult(
                outcome = OfflineMapActivationOutcome.InvalidPack,
                activePackId = state.activePackId,
                message = inactiveMapPackMessage(installedPack),
                packState = installedPack,
            )
        }

        if (!installedPack.descriptor.isPrimaryMapRenderable) {
            return@withContext OfflineMapActivationResult(
                outcome = OfflineMapActivationOutcome.AvailableNotActivated,
                activePackId = state.activePackId,
                message = inactiveMapPackMessage(installedPack),
                packState = installedPack,
            )
        }

        val activePack = state.packs.firstOrNull { it.pack.id == state.activePackId }
        val replacingBundledFallback =
            activePack?.pack?.source == PackSource.BundledDefault &&
                installedPack.pack.source != PackSource.BundledDefault

        if (state.activePackId.isBlank() || replacingBundledFallback) {
            Log.i(TAG, "Auto-activating first render-ready offline map pack $packId")
            preferencesRepository.setSelectedMapPackId(packId)
            return@withContext OfflineMapActivationResult(
                outcome = OfflineMapActivationOutcome.AutoActivated,
                activePackId = packId,
                message = if (replacingBundledFallback) {
                    "${installedPack.pack.title} replaced the bundled fallback as the active offline map."
                } else {
                    "${installedPack.pack.title} installed and activated as the active offline map."
                },
                packState = installedPack.copy(lifecycleStatus = OfflineMapPackLifecycleStatus.Active),
            )
        }

        OfflineMapActivationResult(
            outcome = OfflineMapActivationOutcome.AvailableNotActivated,
            activePackId = state.activePackId,
            message = "${installedPack.pack.title} installed and validated. The current active offline map was left unchanged.",
            packState = installedPack,
        )
    }

    override suspend fun onPackRemoved(packId: String): OfflineMapActivationResult = withContext(Dispatchers.IO) {
        clearRuntimeFailureInternal(packId)
        Log.i(TAG, "Offline map pack removed: $packId")
        reconcileSelection()
    }

    override suspend fun reportRuntimeFailure(
        packId: String,
        errors: List<String>,
    ): OfflineMapActivationResult = withContext(Dispatchers.IO) {
        val normalizedErrors = errors
            .map(String::trim)
            .filter(String::isNotBlank)
            .ifEmpty { listOf("The map renderer could not mount the selected offline pack.") }
        runtimeFailures.update { current ->
            if (current[packId] == normalizedErrors) current else current + (packId to normalizedErrors)
        }
        Log.w(TAG, "Runtime render validation failed for offline map $packId: ${normalizedErrors.joinToString()}")
        reconcileSelection()
    }

    override suspend fun clearRuntimeFailure(packId: String) = withContext(Dispatchers.IO) {
        clearRuntimeFailureInternal(packId)
    }

    override suspend fun resetRuntimeFailures() = withContext(Dispatchers.IO) {
        if (runtimeFailures.value.isNotEmpty()) {
            Log.i(TAG, "Clearing cached offline map runtime validation failures")
        }
        runtimeFailures.value = emptyMap()
    }

    override suspend fun reconcileSelection(): OfflineMapActivationResult = withContext(Dispatchers.IO) {
        pruneMissingRuntimeFailures()
        val state = currentCatalogState()
        if (state.selectedPackIssue == null) {
            if (state.selectedPackId.isBlank()) {
                val onlyRenderablePack = state.renderReadyPacks.singleOrNull()
                if (onlyRenderablePack != null) {
                    Log.i(TAG, "Auto-selecting single render-ready offline map ${onlyRenderablePack.pack.id}")
                    preferencesRepository.setSelectedMapPackId(onlyRenderablePack.pack.id)
                    return@withContext OfflineMapActivationResult(
                        outcome = OfflineMapActivationOutcome.AutoActivated,
                        activePackId = onlyRenderablePack.pack.id,
                        message = "${onlyRenderablePack.pack.title} is the only render-ready offline map and was activated automatically.",
                        packState = onlyRenderablePack.copy(lifecycleStatus = OfflineMapPackLifecycleStatus.Active),
                    )
                }
            }
            return@withContext OfflineMapActivationResult(
                outcome = OfflineMapActivationOutcome.NoChange,
                activePackId = state.activePackId,
            )
        }

        val onlyRenderablePack = state.renderReadyPacks.singleOrNull()
        if (onlyRenderablePack != null) {
            Log.w(
                TAG,
                "Replacing stale offline map selection ${state.selectedPackId} with ${onlyRenderablePack.pack.id}",
            )
            preferencesRepository.setSelectedMapPackId(onlyRenderablePack.pack.id)
            return@withContext OfflineMapActivationResult(
                outcome = OfflineMapActivationOutcome.AutoActivated,
                activePackId = onlyRenderablePack.pack.id,
                message = "${onlyRenderablePack.pack.title} was activated because the previous offline map selection was unavailable.",
                packState = onlyRenderablePack.copy(lifecycleStatus = OfflineMapPackLifecycleStatus.Active),
            )
        }

        Log.w(TAG, "Clearing stale offline map selection ${state.selectedPackId}: ${state.selectedPackIssue}")
        preferencesRepository.setSelectedMapPackId("")
        OfflineMapActivationResult(
            outcome = OfflineMapActivationOutcome.Cleared,
            activePackId = "",
            message = "The selected offline map is unavailable. The tactical grid is active until you choose another map.",
        )
    }

    private suspend fun currentCatalogState(): OfflineMapCatalogState {
        val preferences = preferencesRepository.observePreferences().first()
        val mapPacks = packsDao.getByCategory(PackCategory.Maps.name).map(PackEntity::toMapPackSummary)
        return buildCatalogState(mapPacks, preferences.selectedMapPackId, runtimeFailures.value)
    }

    private fun buildCatalogState(
        mapPacks: List<PackSummary>,
        selectedPackId: String,
        runtimeFailures: Map<String, List<String>>,
    ): OfflineMapCatalogState {
        val packStates = mapPacks.map { pack ->
            val inspectedDescriptor = offlineMapPackInspector.inspect(pack)
            val runtimeErrors = runtimeFailures[pack.id].orEmpty()
            val descriptor = if (runtimeErrors.isEmpty()) {
                inspectedDescriptor
            } else {
                inspectedDescriptor.copy(
                    isRenderable = false,
                    validationErrors = (inspectedDescriptor.validationErrors + runtimeErrors).distinct(),
                )
            }
            pack to descriptor
        }
        val selectedState = packStates.firstOrNull { it.first.id == selectedPackId }
        val selectedPackIssue = when {
            selectedPackId.isBlank() -> null
            selectedState == null -> "The selected offline map is no longer installed."
            selectedState.second.validationErrors.isNotEmpty() || !selectedState.second.isRenderable ->
                selectedState.second.validationErrors.firstOrNull()
                    ?: "The selected offline map is not render-ready."
            !selectedState.second.isPrimaryMapRenderable ->
                inactiveMapPackMessage(
                    OfflineMapPackState(
                        pack = selectedState.first,
                        descriptor = selectedState.second,
                        lifecycleStatus = OfflineMapPackLifecycleStatus.InvalidSelected,
                    ),
                )
            else -> null
        }
        val activePackId = selectedState
            ?.takeIf { it.second.isPrimaryMapRenderable }
            ?.first
            ?.id
            .orEmpty()
        val packEntries = packStates.map { (pack, descriptor) ->
            val lifecycleStatus = when {
                pack.id == activePackId -> OfflineMapPackLifecycleStatus.Active
                pack.id == selectedPackId && !descriptor.isPrimaryMapRenderable -> OfflineMapPackLifecycleStatus.InvalidSelected
                descriptor.isPrimaryMapRenderable -> OfflineMapPackLifecycleStatus.Available
                else -> OfflineMapPackLifecycleStatus.Invalid
            }
            OfflineMapPackState(
                pack = pack,
                descriptor = descriptor,
                lifecycleStatus = lifecycleStatus,
            )
        }
        return OfflineMapCatalogState(
            selectedPackId = selectedPackId,
            activePackId = activePackId,
            selectedPackIssue = selectedPackIssue,
            packs = packEntries,
        )
    }

    private suspend fun pruneMissingRuntimeFailures() {
        val installedPackIds = packsDao.getByCategory(PackCategory.Maps.name)
            .map(PackEntity::id)
            .toSet()
        runtimeFailures.update { current ->
            current.filterKeys(installedPackIds::contains)
        }
    }

    private fun clearRuntimeFailureInternal(packId: String) {
        runtimeFailures.update { current ->
            if (packId !in current) current else current - packId
        }
    }
}

private fun inactiveMapPackMessage(packState: OfflineMapPackState): String =
    when {
        packState.descriptor.validationErrors.isNotEmpty() ->
            packState.descriptor.validationErrors.first()
        packState.descriptor.tileSourceType == com.vasyl.survivalai.core.common.model.MapTileSourceType.GEOJSON_OVERLAY ->
            "${packState.pack.title} is an overlay-only GeoJSON pack and cannot be used as the active offline map."
        else ->
            "Map pack validation failed. Choose a render-ready pack or open Packages for repair."
    }

private fun PackEntity.toMapPackSummary(): PackSummary = PackSummary(
    id = id,
    title = title,
    fileName = fileName,
    category = PackCategory.valueOf(category),
    status = PackStatus.valueOf(status),
    sizeBytes = sizeBytes,
    source = PackSource.valueOf(source),
    description = description,
    formatSpec = formatSpec,
    hardwareFit = hardwareFit,
    tags = tags.split(',')
        .map(String::trim)
        .filter(String::isNotBlank),
    localPath = localPath,
)

private const val TAG = "MapPackLifecycle"
