package com.vasyl.survivalai.feature.packs

import com.vasyl.survivalai.core.common.model.CompatibleModelFile
import com.vasyl.survivalai.core.common.model.CompatibleModelDownloadPart
import com.vasyl.survivalai.core.common.model.CompatibleModelSummary
import com.vasyl.survivalai.core.common.model.GeneratedMapDownloadJob
import com.vasyl.survivalai.core.common.model.HardwareProfile
import com.vasyl.survivalai.core.common.model.HardwareTier
import com.vasyl.survivalai.core.common.model.KnowledgeVaultSourceOptionSummary
import com.vasyl.survivalai.core.common.model.MapSourceOptionSummary
import com.vasyl.survivalai.core.common.model.ModelFitTier
import com.vasyl.survivalai.core.common.model.ModelModality
import com.vasyl.survivalai.core.common.model.ModelSetupStatus
import com.vasyl.survivalai.core.common.model.ModelSizeTier
import com.vasyl.survivalai.core.common.model.PackCategory
import com.vasyl.survivalai.core.common.model.PackStoreDeliveryMode
import com.vasyl.survivalai.core.common.model.PackStoreSummary
import com.vasyl.survivalai.core.common.model.PackSource
import com.vasyl.survivalai.core.common.model.PackStatus
import com.vasyl.survivalai.core.common.model.PackSummary
import com.vasyl.survivalai.core.common.model.toPackStoreSummary
import com.vasyl.survivalai.core.network.repository.PackageStoreFallbackScope
import com.vasyl.survivalai.core.network.repository.PackageStoreSourceMode
import com.vasyl.survivalai.core.network.repository.PackageStoreSourceStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompatibleModelCatalogUiLogicTest {
    @Test
    fun `filters keep text and vision catalogs separate`() {
        val models = listOf(
            compatibleModel(repoId = "Qwen/Qwen2.5-0.5B-Instruct-GGUF", modality = ModelModality.Text),
            compatibleModel(repoId = "ggml-org/SmolVLM-500M-Instruct-GGUF", modality = ModelModality.Vision),
        )

        val textResults = models.applyFilters(
            searchQuery = "",
            modality = ModelModality.Text,
            family = "All",
            sizeTier = "All",
            quantization = "All",
            license = "All",
            accessFilter = ModelAccessFilter.Public,
            recommendedOnly = false,
            installedOnly = false,
            installedPacks = emptyList(),
        )
        val visionResults = models.applyFilters(
            searchQuery = "",
            modality = ModelModality.Vision,
            family = "All",
            sizeTier = "All",
            quantization = "All",
            license = "All",
            accessFilter = ModelAccessFilter.Public,
            recommendedOnly = false,
            installedOnly = false,
            installedPacks = emptyList(),
        )

        assertEquals(1, textResults.size)
        assertEquals(ModelModality.Text, textResults.first().modality)
        assertEquals(1, visionResults.size)
        assertEquals(ModelModality.Vision, visionResults.first().modality)
    }

    @Test
    fun `installed only filter returns installed compatible models`() {
        val model = compatibleModel(repoId = "Qwen/Qwen2.5-0.5B-Instruct-GGUF", modality = ModelModality.Text)
        val installedPack = PackSummary(
            id = model.compatibleFiles.first().generatedPackId,
            title = "Installed",
            fileName = "model.gguf",
            category = PackCategory.Llm,
            status = PackStatus.Installed,
            sizeBytes = 100L,
            source = PackSource.HuggingFace,
            description = "",
            formatSpec = "GGUF",
            hardwareFit = "Best fit",
            tags = listOf("Hugging Face"),
            localPath = "/tmp/model.gguf",
            remoteRepoId = model.repoId,
            modality = ModelModality.Text,
            fitTier = ModelFitTier.BestFit,
            setupStatus = ModelSetupStatus.Pending,
            recommendationReason = "Best balance for your RAM and storage.",
        )

        val results = listOf(model).applyFilters(
            searchQuery = "",
            modality = ModelModality.Text,
            family = "All",
            sizeTier = "All",
            quantization = "All",
            license = "All",
            accessFilter = ModelAccessFilter.Public,
            recommendedOnly = false,
            installedOnly = true,
            installedPacks = listOf(installedPack),
        )

        assertEquals(1, results.size)
        assertTrue(listOf(installedPack).firstInstalledPackFor(model) != null)
    }

    @Test
    fun `gated and private models stay hidden from downloadable catalog`() {
        val publicModel = compatibleModel(
            repoId = "Qwen/Qwen2.5-0.5B-Instruct-GGUF",
            modality = ModelModality.Text,
        )
        val gatedModel = compatibleModel(
            repoId = "meta-llama/Llama-3.2-3B-Instruct-GGUF",
            modality = ModelModality.Text,
            gated = true,
        )
        val privateModel = compatibleModel(
            repoId = "org/private-model",
            modality = ModelModality.Text,
            privateRepo = true,
        )
        val models = listOf(publicModel, gatedModel, privateModel)

        val results = models.applyFilters(
            searchQuery = "",
            modality = ModelModality.Text,
            family = "All",
            sizeTier = "All",
            quantization = "All",
            license = "All",
            accessFilter = ModelAccessFilter.Public,
            recommendedOnly = false,
            installedOnly = false,
            installedPacks = emptyList(),
        )

        assertEquals(listOf(publicModel.repoId), results.map(CompatibleModelSummary::repoId))
    }

    @Test
    fun `recommended only filter drops heavy supported models`() {
        val bestFitModel = compatibleModel(
            repoId = "Qwen/Qwen2.5-0.5B-Instruct-GGUF",
            modality = ModelModality.Text,
            fitTier = ModelFitTier.BestFit,
        )
        val heavyModel = compatibleModel(
            repoId = "bartowski/Llama-3.2-3B-Instruct-GGUF",
            modality = ModelModality.Text,
            fitTier = ModelFitTier.HeavySupported,
        )

        val results = listOf(bestFitModel, heavyModel).applyFilters(
            searchQuery = "",
            modality = ModelModality.Text,
            family = "All",
            sizeTier = "All",
            quantization = "All",
            license = "All",
            accessFilter = ModelAccessFilter.Public,
            recommendedOnly = true,
            installedOnly = false,
            installedPacks = emptyList(),
        )

        assertEquals(listOf(bestFitModel.repoId), results.map(CompatibleModelSummary::repoId))
    }

    @Test
    fun `post install setup state keeps modality specific handoff`() {
        val textModel = compatibleModel(repoId = "Qwen/Qwen2.5-0.5B-Instruct-GGUF", modality = ModelModality.Text)
        val visionModel = compatibleModel(repoId = "ggml-org/SmolVLM-500M-Instruct-GGUF", modality = ModelModality.Vision)

        val textSetup = textModel.toPostInstallSetupState(textModel.compatibleFiles.first(), true)
        val visionSetup = visionModel.toPostInstallSetupState(visionModel.compatibleFiles.first(), false)

        assertEquals(ModelModality.Text, textSetup.modality)
        assertTrue(textSetup.fromBenchmarkRecommendation)
        assertEquals(ModelModality.Vision, visionSetup.modality)
        assertFalse(visionSetup.fromBenchmarkRecommendation)
    }

    @Test
    fun `map source grouping summarizes province state and country only options`() {
        val grouped = listOf(
            mapSourceOption(id = "ca-country", groupLabel = "Canada", regionLabel = "Country"),
            mapSourceOption(id = "ca-on", groupLabel = "Canada", regionLabel = "Province"),
            mapSourceOption(id = "ca-nu", groupLabel = "Canada", regionLabel = "Province"),
            mapSourceOption(id = "us-country", groupLabel = "United States", regionLabel = "Country"),
            mapSourceOption(id = "us-wa", groupLabel = "United States", regionLabel = "State"),
            mapSourceOption(id = "us-or", groupLabel = "United States", regionLabel = "State"),
            mapSourceOption(id = "fr-country", groupLabel = "France", regionLabel = "Country"),
        ).groupOptionsForSelector()

        assertEquals(
            listOf("Canada", "United States", "France"),
            grouped.map(MapSourceGroupSummary::label),
        )
        assertEquals(
            "Full country plus 2 province and territory downloads.",
            grouped.first { it.label == "Canada" }.summary,
        )
        assertTrue(grouped.first { it.label == "Canada" }.hasSubdivisions)
        assertEquals(
            "Full country plus 2 state downloads.",
            grouped.first { it.label == "United States" }.summary,
        )
        assertTrue(grouped.first { it.label == "United States" }.hasSubdivisions)
        assertEquals(
            "Single full-country download.",
            grouped.first { it.label == "France" }.summary,
        )
        assertFalse(grouped.first { it.label == "France" }.hasSubdivisions)
    }

    @Test
    fun `first option id for group returns the earliest matching option`() {
        val options = listOf(
            mapSourceOption(id = "ca-country", groupLabel = "Canada", regionLabel = "Country"),
            mapSourceOption(id = "ca-on", groupLabel = "Canada", regionLabel = "Province"),
            mapSourceOption(id = "us-country", groupLabel = "United States", regionLabel = "Country"),
        )

        assertEquals("ca-country", options.firstOptionIdForGroup("Canada"))
        assertEquals("us-country", options.firstOptionIdForGroup("United States"))
        assertEquals(null, options.firstOptionIdForGroup("Mexico"))
    }

    @Test
    fun `vision model pack summary keeps multipart download metadata`() {
        val model = compatibleModel(
            repoId = "ggml-org/SmolVLM-500M-Instruct-GGUF",
            modality = ModelModality.Vision,
        )
        val selectedFile = model.compatibleFiles.first().copy(
            fileName = "smolvlm.gguf",
            sizeBytes = 100L,
            totalDownloadSizeBytes = 130L,
            quantization = "Q4_K_M",
            downloadUrl = "https://example.test/smolvlm.gguf",
            auxiliaryParts = listOf(
                CompatibleModelDownloadPart(
                    fileName = "mmproj-model-f16.gguf",
                    downloadUrl = "https://example.test/mmproj-model-f16.gguf",
                    sizeBytes = 20L,
                ),
                CompatibleModelDownloadPart(
                    fileName = "tokenizer.json",
                    downloadUrl = "https://example.test/tokenizer.json",
                    sizeBytes = 10L,
                ),
            ),
        )

        val summary = selectedFile.toPackStoreSummary(model)

        assertEquals("GGUF + mmproj", summary.formatSpec)
        assertEquals(130L, summary.sizeBytes)
        assertTrue(summary.tags.contains("VISION"))
        assertTrue(summary.tags.contains("Support"))
        assertTrue(summary.tags.contains("family"))
        assertTrue(summary.tags.contains("Q4_K_M"))
        assertEquals(3, summary.downloadParts.size)
        assertEquals("smolvlm.gguf", summary.downloadParts[0].fileName)
        assertEquals(100L, summary.downloadParts[0].sizeBytes)
        assertEquals("mmproj-model-f16.gguf", summary.downloadParts[1].fileName)
        assertEquals("tokenizer.json", summary.downloadParts[2].fileName)
    }

    @Test
    fun `text model pack summary stays single file and agent tagged`() {
        val model = compatibleModel(
            repoId = "Qwen/Qwen2.5-0.5B-Instruct-GGUF",
            modality = ModelModality.Text,
        )

        val summary = model.compatibleFiles.first().toPackStoreSummary(model)

        assertEquals("GGUF", summary.formatSpec)
        assertTrue(summary.tags.contains("TEXT"))
        assertTrue(summary.tags.contains("Agent"))
        assertFalse(summary.tags.contains("Support"))
        assertTrue(summary.downloadParts.isEmpty())
    }

    @Test
    fun `alternative compatible models come from fallback catalog during live search`() {
        val fallbackCatalog = listOf(
            compatibleModel(repoId = "Qwen/Qwen2.5-0.5B-Instruct-GGUF", modality = ModelModality.Text),
            compatibleModel(repoId = "bartowski/Llama-3.2-1B-Instruct-GGUF", modality = ModelModality.Text),
        )

        val alternatives = deriveAlternativeCompatibleModels(
            searchQuery = "nonexistent query",
            fallbackCatalog = fallbackCatalog,
            modality = ModelModality.Text,
            family = "All",
            sizeTier = "All",
            quantization = "All",
            license = "All",
            accessFilter = ModelAccessFilter.Public,
            recommendedOnly = false,
            installedOnly = false,
            installedPacks = emptyList(),
            sort = ModelSortOption.Recommended,
        )

        assertEquals(2, alternatives.size)
        assertEquals(
            fallbackCatalog.map(CompatibleModelSummary::repoId),
            alternatives.map(CompatibleModelSummary::repoId),
        )
    }

    @Test
    fun `store pack size lane label identifies nano mini and small packs`() {
        assertEquals("Nano", storePackSizeLaneLabel(storePack("nano", "Trail Nano", 700_000_000L)))
        assertEquals("Mini", storePackSizeLaneLabel(storePack("mini", "Scout Mini", 1_500_000_000L)))
        assertEquals("Small", storePackSizeLaneLabel(storePack("small", "Field Small", 3_200_000_000L)))
    }

    @Test
    fun `knowledge vault dropdown label keeps group title and size`() {
        val option = KnowledgeVaultSourceOptionSummary(
            id = "wiki-mini",
            generatedPackId = "vault-wiki-mini",
            sourcePackId = "vault-wikipedia-catalog",
            title = "Wikipedia Mini 2026-01",
            languageLabel = "English",
            groupLabel = "Mini",
            variantLabel = "Mini",
            fileName = "wikipedia_en_mini_2026-01.zim",
            sizeBytes = 120_000_000L,
            description = "Compact medical reference",
            formatSpec = "ZIM",
            providerLabel = "Wikipedia",
            downloadUrl = "https://example.com/wiki-mini.zim",
            sourceUrl = "https://example.com/wiki-mini",
            tags = listOf("wikipedia"),
            warning = "",
        )

        val label = knowledgeVaultOptionDropdownLabel(option)

        assertTrue(label.contains("Mini"))
        assertTrue(label.contains("Wikipedia Mini 2026-01"))
        assertTrue(label.contains("114.4 MB"))
    }

    @Test
    fun `recommended sort prefers higher scores then smaller storage`() {
        val balanced = compatibleModel(
            repoId = "Qwen/Qwen2.5-1.5B-Instruct-GGUF",
            modality = ModelModality.Text,
            recommendationScore = 95,
            estimatedStorageGb = 1.5,
        )
        val lighterTie = compatibleModel(
            repoId = "Qwen/Qwen2.5-0.5B-Instruct-GGUF",
            modality = ModelModality.Text,
            recommendationScore = 95,
            estimatedStorageGb = 0.8,
        )
        val lowerScore = compatibleModel(
            repoId = "bartowski/Llama-3.2-1B-Instruct-GGUF",
            modality = ModelModality.Text,
            recommendationScore = 88,
            estimatedStorageGb = 0.6,
        )

        val sorted = listOf(balanced, lowerScore, lighterTie).sortedFor(ModelSortOption.Recommended)

        assertEquals(
            listOf(lighterTie.repoId, balanced.repoId, lowerScore.repoId),
            sorted.map(CompatibleModelSummary::repoId),
        )
    }

    @Test
    fun `recent sort puts latest updated model first`() {
        val oldest = compatibleModel(
            repoId = "Qwen/Qwen2.5-0.5B-Instruct-GGUF",
            modality = ModelModality.Text,
            lastUpdatedTimestamp = "2026-03-03T00:00:00.000Z",
        )
        val newest = compatibleModel(
            repoId = "bartowski/Llama-3.2-1B-Instruct-GGUF",
            modality = ModelModality.Text,
            lastUpdatedTimestamp = "2026-04-10T00:00:00.000Z",
        )
        val middle = compatibleModel(
            repoId = "mlx-community/SmolLM2-1.7B-GGUF",
            modality = ModelModality.Text,
            lastUpdatedTimestamp = "2026-04-01T00:00:00.000Z",
        )

        val sorted = listOf(middle, oldest, newest).sortedFor(ModelSortOption.Recent)

        assertEquals(
            listOf(newest.repoId, middle.repoId, oldest.repoId),
            sorted.map(CompatibleModelSummary::repoId),
        )
    }

    @Test
    fun `provisioning review summarizes installed mission domains and next action`() {
        val summary = buildProvisioningReviewSummary(
            hardwareProfile = hardwareProfile(),
            installedPacks = listOf(
                installedPack(
                    id = "text-pack",
                    category = PackCategory.Llm,
                    modality = ModelModality.Text,
                ),
                installedPack(
                    id = "map-pack",
                    category = PackCategory.Maps,
                    modality = null,
                ),
            ),
        )

        assertEquals("PARTIAL", summary.readinessLabel)
        assertTrue(summary.metadataLine.contains("2/3 areas ready"))
        assertTrue(summary.manifestLines.first().contains("1 text-ready"))
        assertTrue(summary.manifestLines[1].contains("1 local terrain"))
        assertTrue(summary.nextStep.contains("knowledge pack"))
    }

    @Test
    fun `provisioning review stays scanning until hardware profile is available`() {
        val summary = buildProvisioningReviewSummary(
            hardwareProfile = null,
            installedPacks = emptyList(),
        )

        assertEquals("SCANNING", summary.readinessLabel)
        assertEquals("No hardware snapshot yet.", summary.manifestLines.single())
        assertTrue(summary.nextStep.contains("Refresh the device check"))
    }

    @Test
    fun `provisioning review reports ready when all mission domains are installed`() {
        val summary = buildProvisioningReviewSummary(
            hardwareProfile = hardwareProfile(),
            installedPacks = listOf(
                installedPack(
                    id = "text-pack",
                    category = PackCategory.Llm,
                    modality = ModelModality.Text,
                ),
                installedPack(
                    id = "vision-pack",
                    category = PackCategory.Llm,
                    modality = ModelModality.Vision,
                ),
                installedPack(
                    id = "map-pack",
                    category = PackCategory.Maps,
                    modality = null,
                ),
                installedPack(
                    id = "vault-pack",
                    category = PackCategory.KnowledgeVault,
                    modality = null,
                ),
            ),
        )

        assertEquals("READY", summary.readinessLabel)
        assertTrue(summary.metadataLine.contains("3/3 areas ready"))
        assertTrue(summary.manifestLines.first().contains("1 vision-support"))
        assertTrue(summary.nextStep.contains("covers chat, maps"))
    }

    @Test
    fun `package store source overview explains recovered embedded fallback`() {
        val overview = buildPackageStoreSourceOverview(
            sourceStatus = PackageStoreSourceStatus(
                mode = PackageStoreSourceMode.EmbeddedRecovered,
                configuredBaseUrl = "https://packages.example.test/",
                operatorSummary = "Remote catalog failed, embedded fallback recovered Package Store access.",
                detail = "18 package(s) loaded from the embedded manifest after remote fetch failure.",
                fallbackScopes = setOf(PackageStoreFallbackScope.Catalog, PackageStoreFallbackScope.MapSourceOptions),
            ),
            packageCount = 18,
            loading = false,
        )

        assertEquals("Catalog Source Link", overview.title)
        assertTrue(overview.metadata.contains("Recovered Fallback"))
        assertTrue(overview.metadata.contains("18 package(s) staged"))
        assertTrue(overview.footer.contains("built-in package list"))
        assertTrue(overview.footer.contains("map source options"))
    }

    @Test
    fun `generated map pack conversion preserves source metadata url`() {
        val pack = GeneratedMapDownloadJob(
            packId = "maps-ontario",
            sourcePackId = "maps-catalog",
            title = "Ontario",
            fileName = "ontario.geojson",
            sizeBytes = 42L,
            description = "Province overlay",
            formatSpec = "GeoJSON",
            providerLabel = "geoBoundaries",
            downloadUrl = "https://downloads.example.test/ontario.geojson",
            sourceUrl = "https://catalog.example.test/ontario",
            tags = listOf("Maps"),
            warning = "",
        ).toPackStoreSummary()

        assertEquals("https://catalog.example.test/ontario", pack.sourceUrl)
    }

    @Test
    fun `download progress becomes indeterminate without total bytes`() {
        assertEquals(indeterminateDownloadProgress, downloadProgressFraction(128L, null))
        assertEquals("Download in progress", downloadProgressLabel(indeterminateDownloadProgress))
    }

    @Test
    fun `estimated required app bytes accounts for staging copy`() {
        val pack = storePack(
            id = "vault-mini",
            title = "Wikipedia Mini",
            sizeBytes = 512L,
        )

        assertEquals(1024L, estimatedRequiredAppBytes(pack))
    }

    private fun compatibleModel(
        repoId: String,
        modality: ModelModality,
        gated: Boolean = false,
        privateRepo: Boolean = false,
        fitTier: ModelFitTier = ModelFitTier.BestFit,
        recommendationScore: Int = 90,
        estimatedStorageGb: Double = 1.0,
        lastUpdatedTimestamp: String = "2026-04-03T00:00:00.000Z",
    ): CompatibleModelSummary = CompatibleModelSummary(
        repoId = repoId,
        author = repoId.substringBefore('/'),
        displayName = repoId.substringAfter('/'),
        summary = "summary",
        modelFamily = "family",
        architecture = "architecture",
        tags = listOf("gguf"),
        pipelineTag = if (modality == ModelModality.Text) "text-generation" else "image-text-to-text",
        modality = modality,
        license = "apache-2.0",
        lastUpdatedTimestamp = lastUpdatedTimestamp,
        downloads = 100,
        likes = 10,
        gated = gated,
        privateRepo = privateRepo,
        sizeTier = ModelSizeTier.Compact,
        estimatedRamGb = 3.0,
        estimatedStorageGb = estimatedStorageGb,
        fitTier = fitTier,
        recommendationScore = recommendationScore,
        recommendationBadge = "Best for your device",
        recommendationReason = "Best balance for your RAM and storage.",
        usageNotes = "notes",
        compatibleFiles = listOf(
            CompatibleModelFile(
                id = "file-id-$repoId",
                generatedPackId = "pack-id-$repoId",
                fileName = "model.gguf",
                sizeBytes = 100L,
                totalDownloadSizeBytes = 100L,
                quantization = "Q4_K_M",
                downloadUrl = "https://example.test/model.gguf",
            ),
        ),
    )

    private fun mapSourceOption(
        id: String,
        groupLabel: String,
        regionLabel: String,
    ): MapSourceOptionSummary = MapSourceOptionSummary(
        id = id,
        generatedPackId = "generated-$id",
        sourcePackId = "source-pack",
        title = "$groupLabel $regionLabel",
        regionLabel = regionLabel,
        groupLabel = groupLabel,
        fileName = "$id.geojson",
        sizeBytes = 100L,
        description = "description",
        formatSpec = "GeoJSON",
        providerLabel = "Provider",
        downloadUrl = "https://example.test/$id.geojson",
        sourceUrl = "https://example.test/$id",
        tags = listOf("map"),
        warning = "",
    )

    private fun storePack(
        id: String,
        title: String,
        sizeBytes: Long,
    ): PackStoreSummary = PackStoreSummary(
        id = id,
        title = title,
        fileName = "$id.gguf",
        category = PackCategory.Llm,
        sizeBytes = sizeBytes,
        description = title,
        formatSpec = "GGUF",
        hardwareFit = "Android",
        tags = emptyList(),
        deliveryMode = PackStoreDeliveryMode.DirectDownload,
        providerLabel = "Test",
        sourceUrl = "https://example.com/$id",
    )

    private fun installedPack(
        id: String,
        category: PackCategory,
        modality: ModelModality?,
    ): PackSummary = PackSummary(
        id = id,
        title = id,
        fileName = "$id.bin",
        category = category,
        status = PackStatus.Installed,
        sizeBytes = 100L,
        source = PackSource.PackageStore,
        description = "",
        formatSpec = "test",
        hardwareFit = "Best fit",
        tags = listOf("tag"),
        localPath = "/tmp/$id.bin",
        modality = modality,
        fitTier = ModelFitTier.BestFit,
        setupStatus = ModelSetupStatus.Pending,
        recommendationReason = "reason",
    )

    @Test
    fun `catalog content state shows loading only while there is nothing to show`() {
        assertEquals(CatalogContentState.Loading, catalogContentState(loading = true, error = null, itemCount = 0))
        assertEquals(CatalogContentState.Loading, catalogContentState(loading = true, error = "offline", itemCount = 0))
        assertEquals(CatalogContentState.Ready, catalogContentState(loading = true, error = null, itemCount = 2))
    }

    @Test
    fun `catalog content state separates empty error and ready`() {
        assertEquals(CatalogContentState.Empty, catalogContentState(loading = false, error = null, itemCount = 0))
        assertEquals(CatalogContentState.Error, catalogContentState(loading = false, error = "offline", itemCount = 0))
        assertEquals(CatalogContentState.Ready, catalogContentState(loading = false, error = "offline", itemCount = 3))
        assertEquals(CatalogContentState.Ready, catalogContentState(loading = false, error = null, itemCount = 1))
    }

    @Test
    fun `merge catalog error prefers the store error and keeps either one`() {
        assertEquals("store", mergeCatalogError("store", "models"))
        assertEquals("models", mergeCatalogError(null, "models"))
        assertEquals(null, mergeCatalogError(null, null))
    }

    @Test
    fun `remote catalog failure shows even when installed items exist`() {
        assertTrue(remoteCatalogFailed(error = "offline", loading = false, remoteItemCount = 0))
        assertFalse(remoteCatalogFailed(error = "offline", loading = true, remoteItemCount = 0))
        assertFalse(remoteCatalogFailed(error = null, loading = false, remoteItemCount = 0))
        assertFalse(remoteCatalogFailed(error = "offline", loading = false, remoteItemCount = 2))
    }

    @Test
    fun `category summaries only show once the catalog is ready`() {
        assertTrue(catalogSummaryVisible(CatalogContentState.Ready))
        assertFalse(catalogSummaryVisible(CatalogContentState.Loading))
        assertFalse(catalogSummaryVisible(CatalogContentState.Empty))
        assertFalse(catalogSummaryVisible(CatalogContentState.Error))
    }

    private fun hardwareProfile(): HardwareProfile = HardwareProfile(
        totalRamGb = 12.0,
        availableRamGb = 7.0,
        freeStorageGb = 64.0,
        cpuCores = 8,
        primaryAbi = "arm64-v8a",
        acceleratorLabel = "GPU",
        tier = HardwareTier.Command,
        supportedModels = emptyList(),
    )
}
