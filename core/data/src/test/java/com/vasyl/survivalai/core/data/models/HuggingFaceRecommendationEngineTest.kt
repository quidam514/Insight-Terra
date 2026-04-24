package com.vasyl.survivalai.core.data.models

import com.vasyl.survivalai.core.common.model.CompatibleModelFile
import com.vasyl.survivalai.core.common.model.HardwareProfile
import com.vasyl.survivalai.core.common.model.HardwareTier
import com.vasyl.survivalai.core.common.model.ModelFitTier
import com.vasyl.survivalai.core.common.model.ModelModality
import com.vasyl.survivalai.core.common.model.ModelSizeTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class HuggingFaceRecommendationEngineTest {
    private val engine = HuggingFaceRecommendationEngine()

    @Test
    fun `best fit recommendation is returned for comfortable headroom`() {
        val recommendation = engine.applyRecommendation(
            candidate = compatibleCandidate(
                repoId = "Qwen/Qwen2.5-0.5B-Instruct-GGUF",
                modality = ModelModality.Text,
                estimatedRamGb = 3.0,
                estimatedStorageGb = 1.0,
            ),
            hardwareProfile = hardwareProfile(
                totalRamGb = 8.0,
                availableRamGb = 6.0,
                freeStorageGb = 12.0,
            ),
        )

        assertNotNull(recommendation)
        assertEquals(ModelFitTier.BestFit, recommendation?.fitTier)
    }

    @Test
    fun `heavy supported recommendation remains visible when compatible but tight`() {
        val recommendation = engine.applyRecommendation(
            candidate = compatibleCandidate(
                repoId = "Qwen/Qwen2.5-7B-Instruct-GGUF",
                modality = ModelModality.Text,
                estimatedRamGb = 7.0,
                estimatedStorageGb = 5.5,
            ),
            hardwareProfile = hardwareProfile(
                totalRamGb = 8.0,
                availableRamGb = 7.1,
                freeStorageGb = 6.0,
            ),
        )

        assertNotNull(recommendation)
        assertEquals(ModelFitTier.HeavySupported, recommendation?.fitTier)
    }

    @Test
    fun `insufficient hardware excludes candidate completely`() {
        val recommendation = engine.applyRecommendation(
            candidate = compatibleCandidate(
                repoId = "lmstudio-community/Qwen2.5-VL-7B-Instruct-GGUF",
                modality = ModelModality.Vision,
                estimatedRamGb = 10.0,
                estimatedStorageGb = 7.0,
            ),
            hardwareProfile = hardwareProfile(
                totalRamGb = 8.0,
                availableRamGb = 5.0,
                freeStorageGb = 12.0,
            ),
        )

        assertNull(recommendation)
    }

    private fun compatibleCandidate(
        repoId: String,
        modality: ModelModality,
        estimatedRamGb: Double,
        estimatedStorageGb: Double,
    ): CompatibilityPrunedModel = CompatibilityPrunedModel(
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
        lastUpdatedTimestamp = "2026-04-03T00:00:00.000Z",
        downloads = 10_000,
        likes = 500,
        gated = false,
        privateRepo = false,
        sizeTier = ModelSizeTier.Balanced,
        estimatedRamGb = estimatedRamGb,
        estimatedStorageGb = estimatedStorageGb,
        usageNotes = "notes",
        compatibleFiles = listOf(
            CompatibleModelFile(
                id = "file-id",
                generatedPackId = "pack-id",
                fileName = "model.gguf",
                sizeBytes = 100L,
                totalDownloadSizeBytes = 100L,
                quantization = "Q4_K_M",
                downloadUrl = "https://example.test/model.gguf",
            ),
        ),
    )

    private fun hardwareProfile(
        totalRamGb: Double,
        availableRamGb: Double,
        freeStorageGb: Double,
    ): HardwareProfile = HardwareProfile(
        totalRamGb = totalRamGb,
        availableRamGb = availableRamGb,
        freeStorageGb = freeStorageGb,
        cpuCores = 8,
        primaryAbi = "arm64-v8a",
        acceleratorLabel = "ARM64 / NNAPI detected",
        tier = HardwareTier.Expedition,
        supportedModels = emptyList(),
    )
}
