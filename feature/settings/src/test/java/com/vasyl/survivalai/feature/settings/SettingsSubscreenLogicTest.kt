package com.vasyl.survivalai.feature.settings

import com.vasyl.survivalai.core.common.model.PlantAssetInstallState
import com.vasyl.survivalai.core.common.model.OfflineMapCatalogState
import com.vasyl.survivalai.core.common.model.OfflineMapPackLifecycleStatus
import com.vasyl.survivalai.core.common.model.OfflineMapPackState
import com.vasyl.survivalai.core.common.model.OfflineMapValidationDescriptor
import com.vasyl.survivalai.core.common.model.MapTileSourceType
import com.vasyl.survivalai.core.common.model.PackCategory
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
    fun `plant id action model exposes install and remove states`() {
        assertEquals(
            PlantIdActionModel(
                label = "Install offline assets",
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
                label = "Remove offline assets",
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
}
