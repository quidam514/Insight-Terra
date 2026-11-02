package com.vasyl.survivalai.feature.settings

import com.vasyl.survivalai.core.common.model.PlantAssetInstallState
import com.vasyl.survivalai.core.common.model.OfflineMapCatalogState
import com.vasyl.survivalai.core.common.model.OfflineMapPackLifecycleStatus
import com.vasyl.survivalai.core.common.model.OfflineMapPackState
import com.vasyl.survivalai.core.common.model.OfflineMapValidationDescriptor
import com.vasyl.survivalai.core.common.model.MapTileSourceType
import com.vasyl.survivalai.core.common.model.PackCategory
import com.vasyl.survivalai.core.common.model.PackUploadType
import com.vasyl.survivalai.core.common.model.PackStoreDeliveryMode
import com.vasyl.survivalai.core.common.model.PackStoreSummary
import com.vasyl.survivalai.core.common.model.PackSource
import com.vasyl.survivalai.core.common.model.PackStatus
import com.vasyl.survivalai.core.common.model.PackSummary
import com.vasyl.survivalai.core.data.preferences.AppPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSubscreenLogicTest {
    @Test
    fun `settings package actions keep local packs and insight store routes separate`() {
        val events = mutableListOf<String>()

        val actions = settingsPackageActions(onOpenPackageStore = { events += "store" })

        actions.mainPackages()
        actions.agentPackageStore()

        assertEquals(listOf("store", "store"), events)
    }

    @Test
    fun `package store upload actions expose and route every upload type`() {
        val actions = settingsPackageUploadActions()

        assertEquals(PackUploadType.entries, actions.map(SettingsPackageUploadAction::type))
        assertEquals(SettingsPackageUploadTarget.AgentModel, actions.first { it.type == PackUploadType.Llm }.target)
        assertEquals(SettingsPackageUploadTarget.KnowledgeAsset, actions.first { it.type == PackUploadType.KnowledgeVault }.target)
        assertEquals(SettingsPackageUploadTarget.MapPack, actions.first { it.type == PackUploadType.Maps }.target)
    }

    @Test
    fun `package store llm fallback separates agent and vision packs`() {
        val agentPack = storeLlmPack(
            id = "agent-qwen",
            title = "Qwen Agent",
            fileName = "qwen-agent.gguf",
            tags = listOf("Agent", "Chat"),
        )
        val visionPack = storeLlmPack(
            id = "agent-smolvlm-vision-support",
            title = "SmolVLM-500M Vision Support",
            fileName = "SmolVLM-500M-Instruct-Q8_0.gguf",
            tags = listOf("Vision", "Support", "Shared"),
        )

        val storePacks = listOf(agentPack, visionPack)

        assertEquals(listOf(agentPack), packageStoreAgentModelPacks(storePacks))
        assertEquals(listOf(visionPack), packageStoreVisionModelPacks(storePacks))
    }

    @Test
    fun `package store list keys remain unique when a store pack is installed`() {
        val packId = "agent-insight-survival-companion-q4"

        val keys = listOf(
            localPackListKey(packId),
            storePackListKey(packId),
        )

        assertEquals(keys.distinct(), keys)
    }

    @Test
    fun `package store map catalogs open source selector instead of direct download`() {
        val mapCatalog = storePack(
            id = "maps-geofabrik-regional-extracts",
            title = "Country / Province / State Boundary Overlays",
            category = PackCategory.Maps,
            deliveryMode = PackStoreDeliveryMode.ExternalCatalog,
        )

        assertEquals(SettingsStorePackAction.OpenMapSourceSelector, settingsStorePackActionFor(mapCatalog))
    }

    @Test
    fun `package store map catalogs are labeled as overlay catalogs`() {
        val mapCatalog = storePack(
            id = "maps-geofabrik-regional-extracts",
            title = "Country / Province / State Boundary Overlays",
            category = PackCategory.Maps,
            deliveryMode = PackStoreDeliveryMode.ExternalCatalog,
        )

        assertEquals("Overlay catalog", settingsMapStorePackTypeLabel(mapCatalog))
    }

    @Test
    fun `plant id action model exposes install and remove states`() {
        assertEquals(
            PlantIdActionModel(
                label = "Install offline data",
                enabled = true,
                destructive = false,
            ),
            plantIdActionModel(
                AppPreferences(
                    plantIdInstallState = PlantAssetInstallState.NotInstalled,
                ),
            ),
        )
        assertEquals(
            PlantIdActionModel(
                label = "Remove offline data",
                enabled = true,
                destructive = true,
            ),
            plantIdActionModel(
                AppPreferences(
                    plantIdInstallState = PlantAssetInstallState.Ready,
                ),
            ),
        )
    }

    @Test
    fun `role preset labels do not expose unsupported custom option`() {
        assertTrue(agentRolePresetLabels().isNotEmpty())
        assertTrue("Custom" !in agentRolePresetLabels())
    }

    @Test
    fun `estimateParamsLabel formats integer and decimal billion sizes`() {
        assertEquals("7B", estimateParamsLabel("Qwen2-7B-Instruct"))
        assertEquals("3.8B", estimateParamsLabel("Model 3.8b q4"))
    }

    @Test
    fun `estimateParamsLabel returns empty when model size is not encoded`() {
        assertEquals("", estimateParamsLabel("smol-model"))
    }

    @Test
    fun `selectablePrimaryMapPacks keeps only primary renderable packs`() {
        val primaryPack = mapPackState(id = "primary", primaryRenderable = true)
        val overlayPack = mapPackState(id = "overlay", primaryRenderable = false)

        val selectable = selectablePrimaryMapPacks(
            OfflineMapCatalogState(
                packs = listOf(primaryPack, overlayPack),
            ),
        )

        assertEquals(1, selectable.size)
        assertEquals("primary", selectable.first().pack.id)
        assertTrue(isValidSelectedPrimaryMapPack("", selectable))
        assertTrue(isValidSelectedPrimaryMapPack("primary", selectable))
        assertTrue(!isValidSelectedPrimaryMapPack("overlay", selectable))
    }

    @Test
    fun `detail rows describe the device and catalog source and skip blank values`() {
        val rows = settingsDetailRows(
            SettingsDeviceDetails(
                tier = "Field",
                abi = "arm64-v8a",
                cpuCores = 8,
                catalogSource = "Embedded Fallback | offline.invalid",
            ),
        )
        assertEquals(
            listOf(
                "Device tier" to "Field",
                "Processor" to "arm64-v8a, 8 cores",
                "Catalog source" to "Embedded Fallback | offline.invalid",
            ),
            rows,
        )
        assertTrue(settingsDetailRows(SettingsDeviceDetails()).isEmpty())
        assertEquals("1 core", settingsDetailRows(SettingsDeviceDetails(cpuCores = 1)).single().second)
    }

    private fun mapPackState(id: String, primaryRenderable: Boolean): OfflineMapPackState = OfflineMapPackState(
        pack = PackSummary(
            id = id,
            title = id,
            fileName = "$id.json",
            category = PackCategory.Maps,
            status = PackStatus.Installed,
            sizeBytes = 1024,
            source = PackSource.PackageStore,
            description = "Map",
            formatSpec = "GeoJSON",
            hardwareFit = "Storage",
            tags = emptyList(),
            localPath = "/maps/$id.json",
        ),
        descriptor = OfflineMapValidationDescriptor(
            isRenderable = true,
            tileSourceType = if (primaryRenderable) {
                MapTileSourceType.MBTILES
            } else {
                MapTileSourceType.GEOJSON_OVERLAY
            },
        ),
        lifecycleStatus = OfflineMapPackLifecycleStatus.Available,
    )

    private fun storeLlmPack(
        id: String,
        title: String,
        fileName: String,
        tags: List<String>,
    ): PackStoreSummary = PackStoreSummary(
        id = id,
        title = title,
        fileName = fileName,
        category = PackCategory.Llm,
        sizeBytes = 1024L,
        description = title,
        formatSpec = "GGUF",
        hardwareFit = "Storage bound",
        tags = tags,
        deliveryMode = PackStoreDeliveryMode.DirectDownload,
        providerLabel = "Package Store",
        sourceUrl = "https://example.test/$fileName",
    )

    private fun storePack(
        id: String,
        title: String,
        category: PackCategory,
        deliveryMode: PackStoreDeliveryMode,
    ): PackStoreSummary = PackStoreSummary(
        id = id,
        title = title,
        fileName = "$id.package",
        category = category,
        sizeBytes = 0L,
        description = title,
        formatSpec = "Catalog",
        hardwareFit = "Storage bound",
        tags = emptyList(),
        deliveryMode = deliveryMode,
        providerLabel = "Package Store",
        sourceUrl = "https://example.test/$id",
    )
}
