package com.vasyl.survivalai.feature.settings

import com.vasyl.survivalai.core.common.model.AgentPersonaPreset
import com.vasyl.survivalai.core.common.model.AgentSummary
import com.vasyl.survivalai.core.common.model.LlmRuntimeSettings
import com.vasyl.survivalai.core.common.model.ModelSetupStatus
import com.vasyl.survivalai.core.common.model.OfflineMapCatalogState
import com.vasyl.survivalai.core.common.model.OfflineMapPackLifecycleStatus
import com.vasyl.survivalai.core.common.model.OfflineMapPackState
import com.vasyl.survivalai.core.common.model.OfflineMapValidationDescriptor
import com.vasyl.survivalai.core.common.model.PackCategory
import com.vasyl.survivalai.core.common.model.PackSource
import com.vasyl.survivalai.core.common.model.PackStatus
import com.vasyl.survivalai.core.common.model.PackSummary
import com.vasyl.survivalai.core.common.model.PlantAssetInstallState
import com.vasyl.survivalai.core.data.preferences.AppPreferences
import com.vasyl.survivalai.core.llm.GgufPromptMetadata
import com.vasyl.survivalai.core.llm.ModelPreflightReport
import com.vasyl.survivalai.core.llm.ModelPreflightStatus
import com.vasyl.survivalai.core.llm.ModelSmokeTestResult
import com.vasyl.survivalai.core.llm.PromptTemplateProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsScreenLogicTest {
    @Test
    fun `diagnostics report includes session defaults and runtime details`() {
        val report = buildDiagnosticsReport(
            state = SettingsUiState(
                releaseVersion = "v1.2.3 (7)",
                preferences = AppPreferences(
                    onboardingComplete = true,
                    lastChatMode = "Location",
                    locationContextEnabled = false,
                    selectedMapPackId = "maps-canada",
                    plantIdEnabled = true,
                    plantIdToolEnabled = true,
                    plantIdInstallState = PlantAssetInstallState.Ready,
                    plantIdAssetVersion = "2026.04",
                    plantIdAssetChecksum = "abc123",
                    plantIdAssetSourceChannel = "bundled",
                    backtrackEnabled = true,
                    llmRuntime = LlmRuntimeSettings(
                        temperature = 0.45f,
                        topK = 64,
                        topP = 0.9f,
                        minP = 0.15f,
                        repetitionPenalty = 1.12f,
                        maxOutputTokens = 768,
                        contextSizeOverride = 6144,
                        threadCount = 5,
                        useMmap = false,
                        useMlock = true,
                    ),
                ),
                activeAgentName = "INSIGHT TERRA Companion",
                activeAgentPackFileName = "insight-terra-companion-q4.gguf",
                agentName = "Field Scout",
                personaPreset = AgentPersonaPreset.Strategist,
                personaDetails = "Guide the operator with map-backed decisions.",
                customInstructions = "Prefer conservative movement plans.",
                selectedVisionSupportPackName = "SmolVLM Vision Support",
                selectedVisionSupportPackFileName = "smolvlm-256m-q8.gguf",
                visionSupportPacks = listOf(visionPack("vision-1")),
                plantInstallProgress = 1f,
                plantInstallLabel = "Installed",
                activeModelPreflight = ModelPreflightReport(
                    status = ModelPreflightStatus.Ready,
                    summary = "Model is ready.",
                    modelFileName = "insight-terra-companion-q4.gguf",
                    modelPath = "/models/insight-terra-companion-q4.gguf",
                    profile = PromptTemplateProfile.Qwen2,
                    metadata = GgufPromptMetadata(
                        architecture = "qwen2",
                        modelName = "Insight Terra Companion",
                    ),
                    metadataAvailable = true,
                    runtimeAvailable = true,
                    runtimeSummary = "Native runtime ready.",
                ),
                activeModelSmokeTest = ModelSmokeTestResult(
                    success = true,
                    summary = "Smoke test passed.",
                    responsePreview = "READY",
                ),
            ),
            generatedAtEpochMillis = 0L,
        )

        assertTrue(report.contains("INSIGHT TERRA diagnostics"))
        assertTrue(report.contains("Last chat mode: Location"))
        assertTrue(report.contains("Location context: false"))
        assertTrue(report.contains("Backtrack enabled: true"))
        assertTrue(report.contains("Selected onboarding map pack: maps-canada"))
        assertTrue(report.contains("Selected vision replacement pack: smolvlm-256m-q8.gguf"))
        assertTrue(report.contains("Retrieval context: true"))
        assertTrue(report.contains("Runtime temperature: 0.45"))
        assertTrue(report.contains("Runtime top-k: 64"))
        assertTrue(report.contains("Runtime top-p: 0.90"))
        assertTrue(report.contains("Runtime repetition penalty: 1.12"))
        assertTrue(report.contains("Runtime max output tokens: 768"))
        assertTrue(report.contains("Runtime context override: 6144"))
        assertTrue(report.contains("Runtime thread override: 5"))
        assertTrue(report.contains("Runtime mmap: false"))
        assertTrue(report.contains("Runtime mlock: true"))
        assertTrue(report.contains("Active agent: INSIGHT TERRA Companion"))
        assertTrue(report.contains("Persona preset: Researcher"))
        assertFalse(report.contains("Guide the operator with map-backed decisions."))
        assertFalse(report.contains("Prefer conservative movement plans."))
        assertTrue(report.contains("Persona details: Present (redacted)"))
        assertTrue(report.contains("Custom instructions: Present (redacted)"))
        assertTrue(report.contains("Install state: Ready"))
        assertTrue(report.contains("Prompt profile: Qwen2"))
        assertTrue(report.contains("Metadata architecture: qwen2"))
        assertTrue(report.contains("Effective context window: 6144 tokens (override)"))
        assertTrue(report.contains("Template source: INSIGHT TERRA prompt profile"))
        assertTrue(report.contains("Smoke test success: true"))
        assertTrue(report.contains("Available vision replacement packs: 1"))
    }

    @Test
    fun `runtime description prefers explicit overrides over GGUF metadata`() {
        val preflight = ModelPreflightReport(
            status = ModelPreflightStatus.Ready,
            summary = "Ready",
            metadata = GgufPromptMetadata(
                architecture = "qwen2",
                contextSize = 8192,
                chatTemplate = "{{ embedded }}",
            ),
            metadataAvailable = true,
        )

        assertEquals(
            "4096 tokens (override)",
            describeRuntimeContextWindow(
                runtimeSettings = LlmRuntimeSettings(contextSizeOverride = 4096),
                preflight = preflight,
            ),
        )
        assertEquals(
            "Settings override",
            describeRuntimeTemplateSource(
                runtimeSettings = LlmRuntimeSettings(chatTemplateOverride = "{{ custom }}"),
                preflight = preflight,
            ),
        )
    }

    @Test
    fun `resolve selected vision support pack returns matching pack`() {
        val pack = visionPack(id = "vision-1")

        val result = resolveSelectedVisionSupportPack(
            supportPacks = listOf(pack),
            selectedPackId = "vision-1",
        )

        assertEquals(pack, result)
    }

    @Test
    fun `resolve selected vision support pack returns null for blank or unknown id`() {
        val supportPacks = listOf(visionPack(id = "vision-1"))

        assertNull(resolveSelectedVisionSupportPack(supportPacks, ""))
        assertNull(resolveSelectedVisionSupportPack(supportPacks, "missing"))
    }

    @Test
    fun `settings ui state prefers explicitly selected agent for editable pack details`() {
        val activeAgent = agent(
            id = "agent-active",
            name = "Active Agent",
            packName = "Primary Pack",
            packFileName = "primary.gguf",
            isActive = true,
        )
        val editingAgent = agent(
            id = "agent-editing",
            name = "Editing Agent",
            packName = "Scout Pack",
            packFileName = "scout.gguf",
            isActive = false,
        )

        val state = buildSettingsUiState(
            releaseVersion = "v1.0.0 (1)",
            preferences = AppPreferences(),
            agents = listOf(activeAgent, editingAgent),
            allPacks = listOf(visionPack("vision-1")),
            supportPacks = emptyList(),
            mapCatalog = OfflineMapCatalogState(),
            selectedAgentId = "agent-editing",
            agentName = "Field Scout",
            personaPreset = AgentPersonaPreset.Scout,
            personaDetails = "Fast reconnaissance",
            customInstructions = "Keep it brief.",
            plantAssetDescriptor = null,
            plantInstallProgress = 0f,
            plantInstallLabel = null,
            activeModelPreflight = null,
            checkingActiveModel = false,
            activeModelSmokeTest = null,
            runningModelSmokeTest = false,
            message = null,
        )

        assertEquals("agent-editing", state.selectedAgentId)
        assertEquals("Active Agent", state.activeAgentName)
        assertEquals("primary.gguf", state.activeAgentPackFileName)
        assertEquals("Scout Pack", state.selectedPackName)
        assertEquals("scout.gguf", state.selectedPackFileName)
    }

    @Test
    fun `settings ui state falls back to active agent and aggregates map support and storage state`() {
        val activeAgent = agent(
            id = "agent-active",
            name = "Active Agent",
            packName = "Primary Pack",
            packFileName = "primary.gguf",
            isActive = true,
        )
        val supportPack = visionPack(id = "vision-1")
        val mapPack = mapPack(id = "maps-canada", title = "Canada North")
        val preferences = AppPreferences(selectedVisionSupportPackId = "vision-1")
        val mapCatalog = OfflineMapCatalogState(
            packs = listOf(
                OfflineMapPackState(
                    pack = mapPack,
                    descriptor = OfflineMapValidationDescriptor(isRenderable = true),
                    lifecycleStatus = OfflineMapPackLifecycleStatus.Active,
                ),
            ),
        )

        val state = buildSettingsUiState(
            releaseVersion = "v1.0.0 (1)",
            preferences = preferences,
            agents = listOf(activeAgent),
            allPacks = listOf(supportPack, mapPack),
            supportPacks = listOf(supportPack),
            mapCatalog = mapCatalog,
            selectedAgentId = "missing-agent",
            agentName = "Field Scout",
            personaPreset = AgentPersonaPreset.Scout,
            personaDetails = "Fast reconnaissance",
            customInstructions = "Keep it brief.",
            plantAssetDescriptor = null,
            plantInstallProgress = 0.25f,
            plantInstallLabel = "Installing",
            activeModelPreflight = null,
            checkingActiveModel = true,
            activeModelSmokeTest = null,
            runningModelSmokeTest = false,
            message = "Working",
        )

        assertEquals("agent-active", state.selectedAgentId)
        assertEquals("vision-1", state.selectedVisionSupportPackId)
        assertEquals("SmolVLM Vision Support", state.selectedVisionSupportPackName)
        assertEquals("Canada North", state.selectedMapPackName)
        assertEquals(1, state.mapPacks.size)
        assertEquals(256L + 2_048L, state.storageUsageBytes)
    }

    @Test
    fun `map settings only expose primary renderable map packs for activation`() {
        val primaryPack = mapPack(id = "maps-primary", title = "Primary Base Map")
        val overlayPack = mapPack(id = "maps-overlay", title = "Boundary Overlay")
        val invalidPack = mapPack(id = "maps-invalid", title = "Invalid Map")
        val catalog = OfflineMapCatalogState(
            packs = listOf(
                OfflineMapPackState(
                    pack = primaryPack,
                    descriptor = OfflineMapValidationDescriptor(
                        isRenderable = true,
                    ),
                    lifecycleStatus = OfflineMapPackLifecycleStatus.Available,
                ),
                OfflineMapPackState(
                    pack = overlayPack,
                    descriptor = OfflineMapValidationDescriptor(
                        isRenderable = true,
                        tileSourceType = com.vasyl.survivalai.core.common.model.MapTileSourceType.GEOJSON_OVERLAY,
                    ),
                    lifecycleStatus = OfflineMapPackLifecycleStatus.Available,
                ),
                OfflineMapPackState(
                    pack = invalidPack,
                    descriptor = OfflineMapValidationDescriptor(
                        isRenderable = false,
                        validationErrors = listOf("Missing local tiles"),
                    ),
                    lifecycleStatus = OfflineMapPackLifecycleStatus.Invalid,
                ),
            ),
        )

        val selectable = selectablePrimaryMapPacks(catalog)

        assertEquals(listOf("maps-primary"), selectable.map { it.pack.id })
    }

    @Test
    fun `map settings reject non render ready map selection`() {
        val selectable = listOf(
            OfflineMapPackState(
                pack = mapPack(id = "maps-primary", title = "Primary Base Map"),
                descriptor = OfflineMapValidationDescriptor(isRenderable = true),
                lifecycleStatus = OfflineMapPackLifecycleStatus.Available,
            ),
        )

        assertTrue(isValidSelectedPrimaryMapPack("", selectable))
        assertTrue(isValidSelectedPrimaryMapPack("maps-primary", selectable))
        assertFalse(isValidSelectedPrimaryMapPack("maps-overlay", selectable))
    }

    private fun visionPack(id: String): PackSummary = PackSummary(
        id = id,
        title = "SmolVLM Vision Support",
        fileName = "smolvlm-256m-q8.gguf",
        category = PackCategory.Llm,
        status = PackStatus.Available,
        sizeBytes = 256L,
        source = PackSource.PackageStore,
        description = "Shared support model",
        formatSpec = "GGUF",
        hardwareFit = "Android",
        tags = listOf("vision", "support"),
        localPath = "/packs/$id.gguf",
        setupStatus = ModelSetupStatus.Configured,
    )

    private fun mapPack(id: String, title: String): PackSummary = PackSummary(
        id = id,
        title = title,
        fileName = "$id.geojson",
        category = PackCategory.Maps,
        status = PackStatus.Installed,
        sizeBytes = 2_048L,
        source = PackSource.PackageStore,
        description = "Offline map pack",
        formatSpec = "GeoJSON",
        hardwareFit = "Storage bound",
        tags = listOf("maps"),
        localPath = "/packs/$id.geojson",
    )

    private fun agent(
        id: String,
        name: String,
        packName: String,
        packFileName: String,
        isActive: Boolean,
    ): AgentSummary = AgentSummary(
        id = id,
        name = name,
        packId = "$id-pack",
        packName = packName,
        packFileName = packFileName,
        packLocalPath = "/packs/$packFileName",
        supportModelPackId = null,
        supportModelName = "",
        supportModelFileName = "",
        supportModelLocalPath = "",
        supportsVision = false,
        personaPreset = AgentPersonaPreset.Survivalist,
        personaDetails = "Grounded guidance",
        customInstructions = "",
        isActive = isActive,
    )
}
