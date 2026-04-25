package com.vasyl.survivalai.feature.onboarding

import com.vasyl.survivalai.core.common.model.HardwareProfile
import com.vasyl.survivalai.core.common.model.HardwareTier
import com.vasyl.survivalai.core.common.model.MapSourceOptionSummary
import com.vasyl.survivalai.core.common.model.PackCategory
import com.vasyl.survivalai.core.common.model.PackStoreDeliveryMode
import com.vasyl.survivalai.core.common.model.PackStoreSummary
import com.vasyl.survivalai.core.common.model.ModelModality
import com.vasyl.survivalai.core.common.model.SupportedModelFamily
import com.vasyl.survivalai.core.common.model.SupportedModelSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingProvisioningLogicTest {

    @Test
    fun `recommended model selection chooses best compatible published pack`() {
        val profile = profile(
            supportedModels = listOf(
                supportedModel(title = "1B Class GGUF", recommended = false),
                supportedModel(title = "INSIGHT TERRA Companion Q4", recommended = true),
            ),
        )
        val selected = selectRecommendedModelPack(
            hardwareProfile = profile,
            storePacks = listOf(
                modelPack(id = "chat-1b", title = "Companion Lite 1B", fileName = "companion-1b.gguf"),
                modelPack(
                    id = "chat-q4",
                    title = "INSIGHT TERRA Companion Q4",
                    fileName = "qwen2.5-0.5b-instruct-q4.gguf",
                ),
            ),
        )

        assertEquals("chat-q4", selected?.id)
    }

    @Test
    fun `recommended model falls back to next compatible pack when preferred unavailable`() {
        val profile = profile(
            supportedModels = listOf(
                supportedModel(title = "3B Class GGUF", recommended = true),
                supportedModel(title = "1B Class GGUF", recommended = false),
            ),
        )

        val selected = selectRecommendedModelPack(
            hardwareProfile = profile,
            storePacks = listOf(
                modelPack(id = "chat-1b", title = "Companion Lite 1B", fileName = "companion-1b.gguf"),
            ),
        )

        assertEquals("chat-1b", selected?.id)
    }

    @Test
    fun `recommended model is deferred when hardware has no compatible chat support`() {
        val profile = profile(
            supportedModels = listOf(
                supportedModel(
                    title = "SmolVLM-256M",
                    recommended = true,
                    family = SupportedModelFamily.VisionSupport,
                ),
            ),
        )

        val selected = selectRecommendedModelPack(
            hardwareProfile = profile,
            storePacks = listOf(
                modelPack(
                    id = "chat-q4",
                    title = "INSIGHT TERRA Companion Q4",
                    fileName = "qwen2.5-0.5b-instruct-q4.gguf",
                ),
            ),
        )

        assertEquals(null, selected)
    }

    @Test
    fun `vision support selection chooses best compatible vision pack`() {
        val profile = profile(
            supportedModels = listOf(
                supportedModel(
                    title = "SmolVLM-256M",
                    recommended = true,
                    family = SupportedModelFamily.VisionSupport,
                ),
            ),
        )

        val selected = selectVisionSupportPack(
            hardwareProfile = profile,
            storePacks = listOf(
                modelPack(id = "chat-q4", title = "INSIGHT TERRA Companion Q4", fileName = "chat.gguf"),
                modelPack(
                    id = "vision-smolvlm",
                    title = "SmolVLM-256M Vision Pack",
                    fileName = "smolvlm-256m-q8.gguf",
                    tags = listOf("Vision", "Support"),
                ),
            ),
        )

        assertEquals("vision-smolvlm", selected?.id)
    }

    @Test
    fun `onboarding package install metadata classifies text and vision model modalities`() {
        assertEquals(
            ModelModality.Text,
            resolveOnboardingModelModality(
                modelPack(id = "chat-q4", title = "INSIGHT TERRA Companion Q4", fileName = "chat.gguf"),
            ),
        )
        assertEquals(
            ModelModality.Vision,
            resolveOnboardingModelModality(
                modelPack(
                    id = "vision-smolvlm",
                    title = "SmolVLM-256M Vision Pack",
                    fileName = "smolvlm-256m-q8.gguf",
                    tags = listOf("Vision", "Support"),
                ),
            ),
        )
        assertEquals(
            null,
            resolveOnboardingModelModality(
                modelPack(
                    id = "map",
                    title = "Map",
                    fileName = "map.geojson",
                    category = PackCategory.Maps,
                ),
            ),
        )
    }

    @Test
    fun `gps-based map resolution chooses country package when available`() {
        val maps = resolveMapPackRecommendations(
            options = listOf(
                mapOption(
                    id = "ca-country",
                    generatedPackId = "maps-boundary-overlay-canada",
                    title = "Canada",
                    groupLabel = "Canada",
                    regionLabel = "Full Country",
                ),
                mapOption(
                    id = "us-country",
                    generatedPackId = "maps-boundary-overlay-united-states",
                    title = "United States",
                    groupLabel = "United States",
                    regionLabel = "Full Country",
                ),
            ),
            fix = LocationFix(
                latitude = 43.651,
                longitude = -79.347,
                countryName = "Canada",
                adminArea = "Ontario",
            ),
            fallbackRegion = null,
        )

        assertEquals(listOf("maps-boundary-overlay-canada"), maps.map(PackStoreSummary::id))
    }

    @Test
    fun `gps-based map resolution chooses state or province package when supported`() {
        val maps = resolveMapPackRecommendations(
            options = listOf(
                mapOption(
                    id = "us-country",
                    generatedPackId = "maps-boundary-overlay-united-states",
                    title = "United States",
                    groupLabel = "United States",
                    regionLabel = "Full Country",
                ),
                mapOption(
                    id = "us-california",
                    generatedPackId = "maps-boundary-overlay-california",
                    title = "California",
                    groupLabel = "United States",
                    regionLabel = "State",
                ),
            ),
            fix = LocationFix(
                latitude = 37.77,
                longitude = -122.41,
                countryName = "United States",
                adminArea = "California",
            ),
            fallbackRegion = null,
        )

        assertEquals(listOf("maps-boundary-overlay-california"), maps.map(PackStoreSummary::id))
    }

    @Test
    fun `fallback region selection resolves deterministic map package when permission denied`() {
        val maps = resolveMapPackRecommendations(
            options = listOf(
                mapOption(
                    id = "ca-country",
                    generatedPackId = "maps-boundary-overlay-canada",
                    title = "Canada",
                    groupLabel = "Canada",
                    regionLabel = "Full Country",
                ),
                mapOption(
                    id = "us-country",
                    generatedPackId = "maps-boundary-overlay-united-states",
                    title = "United States",
                    groupLabel = "United States",
                    regionLabel = "Full Country",
                ),
            ),
            fix = null,
            fallbackRegion = "Canada",
        )

        assertEquals(listOf("maps-boundary-overlay-canada"), maps.map(PackStoreSummary::id))
    }

    @Test
    fun `continue remains disabled while required downloads are still active`() {
        val complete = allRequiredProvisioningItemsComplete(
            listOf(
                item(
                    id = ProvisioningItemId.CoreAiModel,
                    status = ProvisioningItemStatus.Complete,
                ),
                item(
                    id = ProvisioningItemId.VisionPack,
                    status = ProvisioningItemStatus.Deferred,
                ),
                item(
                    id = ProvisioningItemId.MapBoundaryOverlay,
                    status = ProvisioningItemStatus.Downloading,
                ),
            ),
        )

        assertFalse(complete)
    }

    @Test
    fun `continue becomes enabled when required items are complete and deferred rows are ignored`() {
        val complete = allRequiredProvisioningItemsComplete(
            listOf(
                item(
                    id = ProvisioningItemId.CoreAiModel,
                    status = ProvisioningItemStatus.Complete,
                ),
                item(
                    id = ProvisioningItemId.VisionPack,
                    status = ProvisioningItemStatus.Deferred,
                ),
                item(
                    id = ProvisioningItemId.MapBoundaryOverlay,
                    status = ProvisioningItemStatus.Skipped,
                ),
            ),
        )

        assertTrue(complete)
    }

    @Test
    fun `continue remains disabled when a required item fails`() {
        val complete = allRequiredProvisioningItemsComplete(
            listOf(
                item(
                    id = ProvisioningItemId.CoreAiModel,
                    status = ProvisioningItemStatus.Complete,
                ),
                item(
                    id = ProvisioningItemId.VisionPack,
                    status = ProvisioningItemStatus.Deferred,
                ),
                item(
                    id = ProvisioningItemId.MapBoundaryOverlay,
                    status = ProvisioningItemStatus.Failed,
                ),
            ),
        )

        assertFalse(complete)
    }

    @Test
    fun `ram gauge is warning for current low-memory emulator tier`() {
        assertEquals(GaugeSeverity.Warning, ramGaugeSeverity(availableRamGb = 1.9))
    }

    @Test
    fun `storage gauge is warning for current emulator free space`() {
        assertEquals(GaugeSeverity.Warning, storageGaugeSeverity(freeStorageGb = 3.0))
    }

    @Test
    fun `provisioning summary reports running while any item is downloading`() {
        val summary = provisioningSummaryState(
            listOf(
                item(
                    id = ProvisioningItemId.CoreAiModel,
                    status = ProvisioningItemStatus.Deferred,
                ),
                item(
                    id = ProvisioningItemId.VisionPack,
                    status = ProvisioningItemStatus.Deferred,
                ),
                item(
                    id = ProvisioningItemId.MapBoundaryOverlay,
                    status = ProvisioningItemStatus.Downloading,
                ),
            ),
        )

        assertEquals(ProvisioningSummaryState.Running, summary)
    }

    @Test
    fun `provisioning summary reports complete when required work is complete or skipped`() {
        val summary = provisioningSummaryState(
            listOf(
                item(
                    id = ProvisioningItemId.CoreAiModel,
                    status = ProvisioningItemStatus.Deferred,
                ),
                item(
                    id = ProvisioningItemId.VisionPack,
                    status = ProvisioningItemStatus.Deferred,
                ),
                item(
                    id = ProvisioningItemId.MapBoundaryOverlay,
                    status = ProvisioningItemStatus.Skipped,
                ),
            ),
        )

        assertEquals(ProvisioningSummaryState.Complete, summary)
    }

    private fun profile(
        supportedModels: List<SupportedModelSpec>,
    ): HardwareProfile = HardwareProfile(
        totalRamGb = 8.0,
        availableRamGb = 6.0,
        freeStorageGb = 12.0,
        cpuCores = 8,
        primaryAbi = "arm64-v8a",
        acceleratorLabel = "ARM64 / NNAPI",
        tier = HardwareTier.Expedition,
        supportedModels = supportedModels,
        recommendedChatModel = supportedModels.firstOrNull { model -> model.family == SupportedModelFamily.Chat },
        recommendedVisionSupportModel = null,
    )

    private fun supportedModel(
        title: String,
        recommended: Boolean,
        family: SupportedModelFamily = SupportedModelFamily.Chat,
    ): SupportedModelSpec = SupportedModelSpec(
        title = title,
        family = family,
        role = "Chat",
        quantization = "GGUF Q4",
        sizeBytes = 1_000_000,
        minRamGb = 4.0,
        minFreeStorageGb = 2.0,
        contextWindow = 4096,
        recommended = recommended,
        notes = "Test",
    )

    private fun modelPack(
        id: String,
        title: String,
        fileName: String,
        tags: List<String> = listOf("Agent", "Chat"),
        category: PackCategory = PackCategory.Llm,
    ): PackStoreSummary = PackStoreSummary(
        id = id,
        title = title,
        fileName = fileName,
        category = category,
        sizeBytes = 1024,
        description = title,
        formatSpec = "GGUF",
        hardwareFit = "Android",
        tags = tags,
        deliveryMode = PackStoreDeliveryMode.DirectDownload,
        providerLabel = "Test",
        sourceUrl = "https://example.com/$id",
    )

    private fun item(
        id: ProvisioningItemId,
        status: ProvisioningItemStatus,
    ): ProvisioningItemUiModel = ProvisioningItemUiModel(
        id = id,
        title = id.name,
        status = status,
        progress = 0f,
    )

    private fun mapOption(
        id: String,
        generatedPackId: String,
        title: String,
        groupLabel: String,
        regionLabel: String,
    ): MapSourceOptionSummary = MapSourceOptionSummary(
        id = id,
        generatedPackId = generatedPackId,
        sourcePackId = "maps-geofabrik-regional-extracts",
        title = title,
        regionLabel = regionLabel,
        groupLabel = groupLabel,
        fileName = "$id.geojson",
        sizeBytes = 0,
        description = title,
        formatSpec = "GeoJSON",
        providerLabel = "Test",
        downloadUrl = "https://example.com/$id",
        sourceUrl = "https://example.com/$id",
        tags = listOf("Maps"),
        warning = "",
    )
}
