package com.vasyl.survivalai.core.data.preferences

import com.vasyl.survivalai.core.common.model.DraftChatAttachment
import com.vasyl.survivalai.core.common.model.LlmRuntimeSettings
import com.vasyl.survivalai.core.common.model.PlantAssetInstallState
import com.vasyl.survivalai.core.common.model.SavedMapViewport
import kotlinx.coroutines.flow.Flow

data class AppPreferences(
    val onboardingComplete: Boolean = false,
    val lastChatMode: String = "Auto",
    val locationContextEnabled: Boolean = true,
    val retrievalContextEnabled: Boolean = true,
    val agentName: String = "INSIGHT TERRA",
    val agentPersona: String = "Field-ready offline survival intelligence agent focused on grounded, practical guidance.",
    val agentCustomInstructions: String = "",
    val selectedVisionSupportPackId: String = "",
    val selectedMapPackId: String = "",
    val plantIdEnabled: Boolean = false,
    val plantIdToolEnabled: Boolean = false,
    val plantIdInstallState: PlantAssetInstallState = PlantAssetInstallState.NotInstalled,
    val plantIdAssetVersion: String = "",
    val plantIdAssetChecksum: String = "",
    val plantIdAssetSourceChannel: String = "",
    val plantIdInstalledAt: Long? = null,
    val plantIdLastVerifiedAt: Long? = null,
    val activeNavigationTargetId: Long? = null,
    val backtrackEnabled: Boolean = false,
    val savedMapViewport: SavedMapViewport? = null,
    val followGpsOnMaps: Boolean = true,
    val headingUpOnMaps: Boolean = true,
    val showGridOnMaps: Boolean = true,
    val mapLabelLocaleCode: String = "device",
    val activeChatSessionId: Long? = null,
    val chatDraftInput: String = "",
    val chatDraftAttachments: List<DraftChatAttachment> = emptyList(),
    val meshLocalPeerId: String = "",
    val meshDisplayName: String = "",
    val meshScanningEnabled: Boolean = true,
    val meshDiscoverableEnabled: Boolean = true,
    val meshLocationSharingEnabled: Boolean = false,
    val meshPathTrackingEnabled: Boolean = false,
    val meshRetentionDays: Int = 30,
    val llmRuntime: LlmRuntimeSettings = LlmRuntimeSettings(),
)

data class LegacyAgentConfiguration(
    val name: String,
    val persona: String,
    val customInstructions: String,
)

interface AppPreferencesRepository {
    fun observePreferences(): Flow<AppPreferences>
    suspend fun setOnboardingComplete(complete: Boolean)
    suspend fun setLastChatMode(mode: String)
    suspend fun setLocationContextEnabled(enabled: Boolean)
    suspend fun setRetrievalContextEnabled(enabled: Boolean)
    suspend fun consumeLegacyAgentConfiguration(): LegacyAgentConfiguration?
    suspend fun setSelectedVisionSupportPackId(packId: String)
    suspend fun setSelectedMapPackId(packId: String)
    suspend fun setPlantIdEnabled(enabled: Boolean)
    suspend fun setPlantIdToolEnabled(enabled: Boolean)
    suspend fun setPlantIdAssetState(
        installState: PlantAssetInstallState,
        assetVersion: String,
        checksum: String,
        sourceChannel: String,
        installedAt: Long?,
        lastVerifiedAt: Long?,
    )
    suspend fun clearPlantIdAssetState()
    suspend fun setActiveNavigationTargetId(locationId: Long?)
    suspend fun setBacktrackEnabled(enabled: Boolean)
    suspend fun setSavedMapViewport(viewport: SavedMapViewport?)
    suspend fun setFollowGpsOnMaps(enabled: Boolean)
    suspend fun setHeadingUpOnMaps(enabled: Boolean)
    suspend fun setShowGridOnMaps(enabled: Boolean)
    suspend fun setMapLabelLocaleCode(code: String)
    suspend fun setMeshProfile(
        localPeerId: String? = null,
        displayName: String? = null,
        scanningEnabled: Boolean? = null,
        discoverableEnabled: Boolean? = null,
        locationSharingEnabled: Boolean? = null,
        pathTrackingEnabled: Boolean? = null,
        retentionDays: Int? = null,
    ) = Unit
    suspend fun setLlmRuntimeSettings(settings: LlmRuntimeSettings)
    suspend fun setChatDraftState(
        activeSessionId: Long?,
        draftInput: String,
        draftAttachments: List<DraftChatAttachment>,
    )
}
