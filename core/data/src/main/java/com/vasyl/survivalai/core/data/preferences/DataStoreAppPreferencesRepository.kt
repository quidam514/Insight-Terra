package com.vasyl.survivalai.core.data.preferences

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.vasyl.survivalai.core.common.model.DraftChatAttachment
import com.vasyl.survivalai.core.common.model.LlmRuntimeSettings
import com.vasyl.survivalai.core.common.model.PlantAssetInstallState
import com.vasyl.survivalai.core.common.model.SavedMapViewport
import com.vasyl.survivalai.core.common.model.VisionAnalysis
import com.vasyl.survivalai.core.common.model.normalized
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

@Singleton
class DataStoreAppPreferencesRepository @Inject constructor(
    @ApplicationContext context: Context,
) : AppPreferencesRepository {
    private val dataStore = PreferenceDataStoreFactory.create(
        // A corrupt file would otherwise fail every write and leave the user stuck; start fresh instead.
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        produceFile = { context.preferencesDataStoreFile("survival_preferences.preferences_pb") },
    )

    override fun observePreferences(): Flow<AppPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val localPeerId = prefs[MeshLocalPeerIdKey].orEmpty()
            AppPreferences(
                onboardingComplete = prefs[OnboardingCompleteKey] ?: false,
                lastChatMode = prefs[LastChatModeKey] ?: "Auto",
                locationContextEnabled = prefs[LocationContextEnabledKey] ?: true,
                retrievalContextEnabled = prefs[RetrievalContextEnabledKey] ?: true,
                agentName = prefs[AgentNameKey] ?: "INSIGHT TERRA",
                agentPersona = prefs[AgentPersonaKey]
                    ?: "Offline assistant focused on grounded, practical guidance.",
                agentCustomInstructions = prefs[AgentCustomInstructionsKey] ?: "",
                selectedVisionSupportPackId = prefs[SelectedVisionSupportPackIdKey] ?: "",
                selectedMapPackId = prefs[SelectedMapPackIdKey] ?: "",
                plantIdEnabled = prefs[PlantIdEnabledKey] ?: false,
                plantIdToolEnabled = prefs[PlantIdToolEnabledKey] ?: false,
                plantIdInstallState = prefs[PlantIdInstallStateKey]
                    ?.let(PlantAssetInstallState::valueOf)
                    ?: PlantAssetInstallState.NotInstalled,
                plantIdAssetVersion = prefs[PlantIdAssetVersionKey] ?: "",
                plantIdAssetChecksum = prefs[PlantIdAssetChecksumKey] ?: "",
                plantIdAssetSourceChannel = prefs[PlantIdAssetSourceChannelKey] ?: "",
                plantIdInstalledAt = prefs[PlantIdInstalledAtKey],
                plantIdLastVerifiedAt = prefs[PlantIdLastVerifiedAtKey],
                activeNavigationTargetId = prefs[ActiveNavigationTargetIdKey],
                backtrackEnabled = prefs[BacktrackEnabledKey] ?: false,
                savedMapViewport = buildSavedMapViewport(prefs),
                followGpsOnMaps = prefs[FollowGpsOnMapsKey] ?: true,
                headingUpOnMaps = prefs[HeadingUpOnMapsKey] ?: true,
                showGridOnMaps = prefs[ShowGridOnMapsKey] ?: true,
                mapLabelLocaleCode = prefs[MapLabelLocaleCodeKey] ?: "device",
                activeChatSessionId = prefs[ActiveChatSessionIdKey],
                chatDraftInput = prefs[ChatDraftInputKey] ?: "",
                chatDraftAttachments = (prefs[ChatDraftAttachmentsKey] ?: "").toDraftChatAttachments(),
                meshLocalPeerId = localPeerId,
                meshDisplayName = prefs[MeshDisplayNameKey]?.takeIf(String::isNotBlank)
                    ?: defaultMeshUsername(localPeerId),
                meshScanningEnabled = prefs[MeshScanningEnabledKey] ?: true,
                meshDiscoverableEnabled = prefs[MeshDiscoverableEnabledKey] ?: true,
                meshLocationSharingEnabled = prefs[MeshLocationSharingEnabledKey] ?: false,
                meshPathTrackingEnabled = prefs[MeshPathTrackingEnabledKey] ?: false,
                meshRetentionDays = prefs[MeshRetentionDaysKey] ?: 30,
                llmRuntime = buildLlmRuntimeSettings(prefs),
            )
        }

    override suspend fun setOnboardingComplete(complete: Boolean) {
        dataStore.edit { prefs ->
            prefs[OnboardingCompleteKey] = complete
        }
    }

    override suspend fun setLastChatMode(mode: String) {
        dataStore.edit { prefs ->
            prefs[LastChatModeKey] = mode
        }
    }

    override suspend fun setLocationContextEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[LocationContextEnabledKey] = enabled
        }
    }

    override suspend fun setRetrievalContextEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[RetrievalContextEnabledKey] = enabled
        }
    }

    override suspend fun consumeLegacyAgentConfiguration(): LegacyAgentConfiguration? {
        val snapshot = dataStore.data.first()
        val hasLegacyConfiguration = snapshot.contains(AgentNameKey) ||
            snapshot.contains(AgentPersonaKey) ||
            snapshot.contains(AgentCustomInstructionsKey)
        if (!hasLegacyConfiguration) {
            return null
        }
        val configuration = LegacyAgentConfiguration(
            name = snapshot[AgentNameKey] ?: "INSIGHT TERRA",
            persona = snapshot[AgentPersonaKey]
                ?: "Offline assistant focused on grounded, practical guidance.",
            customInstructions = snapshot[AgentCustomInstructionsKey] ?: "",
        )
        dataStore.edit { prefs ->
            prefs.remove(AgentNameKey)
            prefs.remove(AgentPersonaKey)
            prefs.remove(AgentCustomInstructionsKey)
        }
        return configuration
    }

    override suspend fun setSelectedVisionSupportPackId(packId: String) {
        dataStore.edit { prefs ->
            prefs[SelectedVisionSupportPackIdKey] = packId
        }
    }

    override suspend fun setSelectedMapPackId(packId: String) {
        dataStore.edit { prefs ->
            prefs[SelectedMapPackIdKey] = packId
        }
    }

    override suspend fun setPlantIdEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[PlantIdEnabledKey] = enabled
        }
    }

    override suspend fun setPlantIdToolEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[PlantIdToolEnabledKey] = enabled
        }
    }

    override suspend fun setPlantIdAssetState(
        installState: PlantAssetInstallState,
        assetVersion: String,
        checksum: String,
        sourceChannel: String,
        installedAt: Long?,
        lastVerifiedAt: Long?,
    ) {
        dataStore.edit { prefs ->
            prefs[PlantIdInstallStateKey] = installState.name
            prefs[PlantIdAssetVersionKey] = assetVersion
            prefs[PlantIdAssetChecksumKey] = checksum
            prefs[PlantIdAssetSourceChannelKey] = sourceChannel
            if (installedAt == null) {
                prefs.remove(PlantIdInstalledAtKey)
            } else {
                prefs[PlantIdInstalledAtKey] = installedAt
            }
            if (lastVerifiedAt == null) {
                prefs.remove(PlantIdLastVerifiedAtKey)
            } else {
                prefs[PlantIdLastVerifiedAtKey] = lastVerifiedAt
            }
        }
    }

    override suspend fun clearPlantIdAssetState() {
        dataStore.edit { prefs ->
            prefs[PlantIdInstallStateKey] = PlantAssetInstallState.NotInstalled.name
            prefs.remove(PlantIdAssetVersionKey)
            prefs.remove(PlantIdAssetChecksumKey)
            prefs.remove(PlantIdAssetSourceChannelKey)
            prefs.remove(PlantIdInstalledAtKey)
            prefs.remove(PlantIdLastVerifiedAtKey)
        }
    }

    override suspend fun setActiveNavigationTargetId(locationId: Long?) {
        dataStore.edit { prefs ->
            if (locationId == null) {
                prefs.remove(ActiveNavigationTargetIdKey)
            } else {
                prefs[ActiveNavigationTargetIdKey] = locationId
            }
        }
    }

    override suspend fun setBacktrackEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[BacktrackEnabledKey] = enabled
        }
    }

    override suspend fun setSavedMapViewport(viewport: SavedMapViewport?) {
        dataStore.edit { prefs ->
            if (viewport == null) {
                prefs.remove(MapViewportCenterLatKey)
                prefs.remove(MapViewportCenterLonKey)
                prefs.remove(MapViewportZoomKey)
                prefs.remove(MapViewportBearingKey)
                prefs.remove(MapViewportPitchKey)
                prefs.remove(MapViewportPackIdKey)
            } else {
                prefs[MapViewportCenterLatKey] = viewport.centerLat.toString()
                prefs[MapViewportCenterLonKey] = viewport.centerLon.toString()
                prefs[MapViewportZoomKey] = viewport.zoom.toString()
                prefs[MapViewportBearingKey] = viewport.bearing.toString()
                prefs[MapViewportPitchKey] = viewport.pitch.toString()
                val packId = viewport.packId
                if (packId.isNullOrBlank()) {
                    prefs.remove(MapViewportPackIdKey)
                } else {
                    prefs[MapViewportPackIdKey] = packId
                }
            }
        }
    }

    override suspend fun setFollowGpsOnMaps(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[FollowGpsOnMapsKey] = enabled
        }
    }

    override suspend fun setHeadingUpOnMaps(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[HeadingUpOnMapsKey] = enabled
        }
    }

    override suspend fun setShowGridOnMaps(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[ShowGridOnMapsKey] = enabled
        }
    }

    override suspend fun setMapLabelLocaleCode(code: String) {
        dataStore.edit { prefs ->
            prefs[MapLabelLocaleCodeKey] = code
        }
    }

    override suspend fun setMeshProfile(
        localPeerId: String?,
        displayName: String?,
        scanningEnabled: Boolean?,
        discoverableEnabled: Boolean?,
        locationSharingEnabled: Boolean?,
        pathTrackingEnabled: Boolean?,
        retentionDays: Int?,
    ) {
        dataStore.edit { prefs ->
            var resolvedPeerId = prefs[MeshLocalPeerIdKey]
            when {
                localPeerId == null && !prefs.contains(MeshLocalPeerIdKey) -> {
                    resolvedPeerId = UUID.randomUUID().toString()
                    prefs[MeshLocalPeerIdKey] = resolvedPeerId
                }
                localPeerId != null -> {
                    resolvedPeerId = localPeerId
                    prefs[MeshLocalPeerIdKey] = localPeerId
                }
            }
            if (displayName != null) {
                prefs[MeshDisplayNameKey] = normalizeMeshUsername(displayName).getOrThrow()
            } else if ((prefs[MeshDisplayNameKey] ?: "").isBlank()) {
                prefs[MeshDisplayNameKey] = defaultMeshUsername(resolvedPeerId.orEmpty())
            }
            if (scanningEnabled != null) {
                prefs[MeshScanningEnabledKey] = scanningEnabled
            }
            if (discoverableEnabled != null) {
                prefs[MeshDiscoverableEnabledKey] = discoverableEnabled
            }
            if (locationSharingEnabled != null) {
                prefs[MeshLocationSharingEnabledKey] = locationSharingEnabled
            }
            if (pathTrackingEnabled != null) {
                prefs[MeshPathTrackingEnabledKey] = pathTrackingEnabled
            }
            if (retentionDays != null) {
                prefs[MeshRetentionDaysKey] = retentionDays
            }
        }
    }

    override suspend fun setLlmRuntimeSettings(settings: LlmRuntimeSettings) {
        val normalizedSettings = settings.normalized()
        dataStore.edit { prefs ->
            prefs[LlmTemperatureKey] = normalizedSettings.temperature.toString()
            prefs[LlmTopKKey] = normalizedSettings.topK
            prefs[LlmTopPKey] = normalizedSettings.topP.toString()
            prefs[LlmMinPKey] = normalizedSettings.minP.toString()
            prefs[LlmRepetitionPenaltyKey] = normalizedSettings.repetitionPenalty.toString()
            prefs[LlmMaxOutputTokensKey] = normalizedSettings.maxOutputTokens
            val contextSizeOverride = normalizedSettings.contextSizeOverride
            if (contextSizeOverride == null) {
                prefs.remove(LlmContextSizeOverrideKey)
            } else {
                prefs[LlmContextSizeOverrideKey] = contextSizeOverride
            }
            val threadCount = normalizedSettings.threadCount
            if (threadCount == null) {
                prefs.remove(LlmThreadCountKey)
            } else {
                prefs[LlmThreadCountKey] = threadCount
            }
            if (normalizedSettings.chatTemplateOverride.isBlank()) {
                prefs.remove(LlmChatTemplateOverrideKey)
            } else {
                prefs[LlmChatTemplateOverrideKey] = normalizedSettings.chatTemplateOverride
            }
            prefs[LlmUseMmapKey] = normalizedSettings.useMmap
            prefs[LlmUseMlockKey] = normalizedSettings.useMlock
        }
    }

    override suspend fun setChatDraftState(
        activeSessionId: Long?,
        draftInput: String,
        draftAttachments: List<DraftChatAttachment>,
    ) {
        dataStore.edit { prefs ->
            if (activeSessionId == null) {
                prefs.remove(ActiveChatSessionIdKey)
            } else {
                prefs[ActiveChatSessionIdKey] = activeSessionId
            }
            if (draftInput.isBlank()) {
                prefs.remove(ChatDraftInputKey)
            } else {
                prefs[ChatDraftInputKey] = draftInput
            }
            if (draftAttachments.isEmpty()) {
                prefs.remove(ChatDraftAttachmentsKey)
            } else {
                prefs[ChatDraftAttachmentsKey] = draftAttachments.toJsonString()
            }
        }
    }

    private fun buildSavedMapViewport(
        prefs: androidx.datastore.preferences.core.Preferences,
    ): SavedMapViewport? {
        val lat = prefs[MapViewportCenterLatKey]?.toDoubleOrNull() ?: return null
        val lon = prefs[MapViewportCenterLonKey]?.toDoubleOrNull() ?: return null
        val zoom = prefs[MapViewportZoomKey]?.toDoubleOrNull() ?: return null
        val bearing = prefs[MapViewportBearingKey]?.toDoubleOrNull() ?: return null
        val pitch = prefs[MapViewportPitchKey]?.toDoubleOrNull() ?: return null
        return SavedMapViewport(
            centerLat = lat,
            centerLon = lon,
            zoom = zoom,
            bearing = bearing,
            pitch = pitch,
            packId = prefs[MapViewportPackIdKey],
        )
    }

    private fun buildLlmRuntimeSettings(
        prefs: androidx.datastore.preferences.core.Preferences,
    ): LlmRuntimeSettings = LlmRuntimeSettings(
        temperature = prefs[LlmTemperatureKey]?.toFloatOrNull()
            ?: com.vasyl.survivalai.core.common.model.defaultLlmTemperature,
        topK = prefs[LlmTopKKey] ?: com.vasyl.survivalai.core.common.model.defaultLlmTopK,
        topP = prefs[LlmTopPKey]?.toFloatOrNull()
            ?: com.vasyl.survivalai.core.common.model.defaultLlmTopP,
        minP = prefs[LlmMinPKey]?.toFloatOrNull()
            ?: com.vasyl.survivalai.core.common.model.defaultLlmMinP,
        repetitionPenalty = prefs[LlmRepetitionPenaltyKey]?.toFloatOrNull()
            ?: com.vasyl.survivalai.core.common.model.defaultLlmRepetitionPenalty,
        maxOutputTokens = prefs[LlmMaxOutputTokensKey]
            ?: com.vasyl.survivalai.core.common.model.defaultLlmMaxOutputTokens,
        contextSizeOverride = prefs[LlmContextSizeOverrideKey],
        threadCount = prefs[LlmThreadCountKey],
        chatTemplateOverride = prefs[LlmChatTemplateOverrideKey].orEmpty(),
        useMmap = prefs[LlmUseMmapKey] ?: true,
        useMlock = prefs[LlmUseMlockKey] ?: false,
    ).normalized()

    private companion object {
        val OnboardingCompleteKey = booleanPreferencesKey("onboarding_complete")
        val LastChatModeKey = stringPreferencesKey("last_chat_mode")
        val LocationContextEnabledKey = booleanPreferencesKey("location_context_enabled")
        val RetrievalContextEnabledKey = booleanPreferencesKey("retrieval_context_enabled")
        val AgentNameKey = stringPreferencesKey("agent_name")
        val AgentPersonaKey = stringPreferencesKey("agent_persona")
        val AgentCustomInstructionsKey = stringPreferencesKey("agent_custom_instructions")
        val SelectedVisionSupportPackIdKey = stringPreferencesKey("selected_vision_support_pack_id")
        val SelectedMapPackIdKey = stringPreferencesKey("selected_map_pack_id")
        val PlantIdEnabledKey = booleanPreferencesKey("plant_id_enabled")
        val PlantIdToolEnabledKey = booleanPreferencesKey("plant_id_tool_enabled")
        val PlantIdInstallStateKey = stringPreferencesKey("plant_id_install_state")
        val PlantIdAssetVersionKey = stringPreferencesKey("plant_id_asset_version")
        val PlantIdAssetChecksumKey = stringPreferencesKey("plant_id_asset_checksum")
        val PlantIdAssetSourceChannelKey = stringPreferencesKey("plant_id_asset_source_channel")
        val PlantIdInstalledAtKey = longPreferencesKey("plant_id_installed_at")
        val PlantIdLastVerifiedAtKey = longPreferencesKey("plant_id_last_verified_at")
        val ActiveNavigationTargetIdKey = longPreferencesKey("active_navigation_target_id")
        val BacktrackEnabledKey = booleanPreferencesKey("backtrack_enabled")
        val MapViewportCenterLatKey = stringPreferencesKey("map_viewport_center_lat")
        val MapViewportCenterLonKey = stringPreferencesKey("map_viewport_center_lon")
        val MapViewportZoomKey = stringPreferencesKey("map_viewport_zoom")
        val MapViewportBearingKey = stringPreferencesKey("map_viewport_bearing")
        val MapViewportPitchKey = stringPreferencesKey("map_viewport_pitch")
        val MapViewportPackIdKey = stringPreferencesKey("map_viewport_pack_id")
        val FollowGpsOnMapsKey = booleanPreferencesKey("follow_gps_on_maps")
        val HeadingUpOnMapsKey = booleanPreferencesKey("heading_up_on_maps")
        val ShowGridOnMapsKey = booleanPreferencesKey("show_grid_on_maps")
        val MapLabelLocaleCodeKey = stringPreferencesKey("map_label_locale_code")
        val ActiveChatSessionIdKey = longPreferencesKey("active_chat_session_id")
        val ChatDraftInputKey = stringPreferencesKey("chat_draft_input")
        val MeshLocalPeerIdKey = stringPreferencesKey("mesh_local_peer_id")
        val MeshDisplayNameKey = stringPreferencesKey("mesh_display_name")
        val MeshScanningEnabledKey = booleanPreferencesKey("mesh_scanning_enabled")
        val MeshDiscoverableEnabledKey = booleanPreferencesKey("mesh_discoverable_enabled")
        val MeshLocationSharingEnabledKey = booleanPreferencesKey("mesh_location_sharing_enabled")
        val MeshPathTrackingEnabledKey = booleanPreferencesKey("mesh_path_tracking_enabled")
        val MeshRetentionDaysKey = intPreferencesKey("mesh_retention_days")
        val ChatDraftAttachmentsKey = stringPreferencesKey("chat_draft_attachments")
        val LlmTemperatureKey = stringPreferencesKey("llm_temperature")
        val LlmTopKKey = intPreferencesKey("llm_top_k")
        val LlmTopPKey = stringPreferencesKey("llm_top_p")
        val LlmMinPKey = stringPreferencesKey("llm_min_p")
        val LlmRepetitionPenaltyKey = stringPreferencesKey("llm_repetition_penalty")
        val LlmMaxOutputTokensKey = intPreferencesKey("llm_max_output_tokens")
        val LlmContextSizeOverrideKey = intPreferencesKey("llm_context_size_override")
        val LlmThreadCountKey = intPreferencesKey("llm_thread_count")
        val LlmChatTemplateOverrideKey = stringPreferencesKey("llm_chat_template_override")
        val LlmUseMmapKey = booleanPreferencesKey("llm_use_mmap")
        val LlmUseMlockKey = booleanPreferencesKey("llm_use_mlock")
    }
}

private fun List<DraftChatAttachment>.toJsonString(): String = JsonArray().apply {
    for (attachment in this@toJsonString) {
        add(
            JsonObject().apply {
                addProperty("id", attachment.id)
                addProperty("name", attachment.name)
                addProperty("typeLabel", attachment.typeLabel)
                addProperty("contextSummary", attachment.contextSummary)
                addProperty("localPath", attachment.localPath)
                addProperty("promptSummary", attachment.promptSummary)
                attachment.visionAnalysis?.let { vision ->
                    add(
                        "visionAnalysis",
                        JsonObject().apply {
                            addProperty("caption", vision.caption)
                            add("objects", JsonArray().apply { vision.objects.forEach(::add) })
                            addProperty("extractedText", vision.extractedText)
                        },
                    )
                }
            },
        )
    }
}.toString()

private fun String.toDraftChatAttachments(): List<DraftChatAttachment> = runCatching {
    if (isBlank()) return emptyList()
    JsonParser.parseString(this).asJsonArray.mapNotNull { element ->
        val item = element.takeIf { it.isJsonObject }?.asJsonObject ?: return@mapNotNull null
        DraftChatAttachment(
            id = item.stringOrEmpty("id"),
            name = item.stringOrEmpty("name"),
            typeLabel = item.stringOrEmpty("typeLabel"),
            contextSummary = item.stringOrEmpty("contextSummary"),
            localPath = item.stringOrEmpty("localPath"),
            promptSummary = item.stringOrEmpty("promptSummary"),
            visionAnalysis = item.visionAnalysisOrNull("visionAnalysis"),
        )
    }
}.getOrDefault(emptyList())

private fun JsonObject.stringOrEmpty(name: String): String = get(name)
    ?.takeUnless { it.isJsonNull }
    ?.asString
    .orEmpty()

private fun JsonObject.visionAnalysisOrNull(name: String): VisionAnalysis? {
    val item = get(name)?.takeIf { it.isJsonObject }?.asJsonObject ?: return null
    return VisionAnalysis(
        caption = item.stringOrEmpty("caption"),
        objects = item.stringList("objects"),
        extractedText = item.stringOrEmpty("extractedText").ifBlank { null },
    )
}

private fun JsonObject.stringList(name: String): List<String> = get(name)
    ?.takeIf { it.isJsonArray }
    ?.asJsonArray
    ?.mapNotNull { element ->
        element.takeUnless { it.isJsonNull }?.asString?.takeIf(String::isNotBlank)
    }
    .orEmpty()
