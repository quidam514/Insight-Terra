package com.vasyl.survivalai.core.data.models

import com.vasyl.survivalai.core.common.model.CompatibleModelSummary
import com.vasyl.survivalai.core.common.model.HardwareProfile
import com.vasyl.survivalai.core.common.model.ModelFitTier
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

@Singleton
class HuggingFaceRecommendationEngine @Inject constructor() {
    internal fun applyRecommendation(
        candidate: CompatibilityPrunedModel,
        hardwareProfile: HardwareProfile,
    ): CompatibleModelSummary? {
        if (hardwareProfile.totalRamGb < candidate.estimatedRamGb) {
            return null
        }
        if (hardwareProfile.freeStorageGb < candidate.estimatedStorageGb) {
            return null
        }

        val fitTier = when {
            hardwareProfile.availableRamGb >= candidate.estimatedRamGb * 1.35 &&
                hardwareProfile.freeStorageGb >= candidate.estimatedStorageGb * 1.5 -> ModelFitTier.BestFit
            hardwareProfile.availableRamGb >= candidate.estimatedRamGb &&
                hardwareProfile.freeStorageGb >= candidate.estimatedStorageGb * 1.2 -> ModelFitTier.GoodFit
            else -> ModelFitTier.HeavySupported
        }
        val popularityBoost = ((candidate.downloads / 10_000.0) + (candidate.likes / 500.0))
            .coerceAtMost(15.0)
        val ramMargin = (hardwareProfile.availableRamGb - candidate.estimatedRamGb).coerceAtLeast(0.0)
        val storageMargin = (hardwareProfile.freeStorageGb - candidate.estimatedStorageGb).coerceAtLeast(0.0)
        val score = (
            (fitTierScore(fitTier) * 20.0) +
                (ramMargin * 3.0) +
                (storageMargin * 1.5) +
                popularityBoost
            ).roundToInt()
        val recommendationReason = when (fitTier) {
            ModelFitTier.BestFit -> "Best balance for your RAM and storage."
            ModelFitTier.GoodFit -> if (candidate.modality == com.vasyl.survivalai.core.common.model.ModelModality.Vision) {
                "Best match for vision features on this device."
            } else {
                "Runs locally with lower storage impact."
            }
            ModelFitTier.HeavySupported -> "Supported, but likely slower on this device."
        }

        return CompatibleModelSummary(
            repoId = candidate.repoId,
            author = candidate.author,
            displayName = candidate.displayName,
            summary = candidate.summary,
            modelFamily = candidate.modelFamily,
            architecture = candidate.architecture,
            tags = candidate.tags,
            pipelineTag = candidate.pipelineTag,
            modality = candidate.modality,
            license = candidate.license,
            lastUpdatedTimestamp = candidate.lastUpdatedTimestamp,
            downloads = candidate.downloads,
            likes = candidate.likes,
            gated = candidate.gated,
            privateRepo = candidate.privateRepo,
            sizeTier = candidate.sizeTier,
            estimatedRamGb = candidate.estimatedRamGb,
            estimatedStorageGb = candidate.estimatedStorageGb,
            fitTier = fitTier,
            recommendationScore = score,
            recommendationBadge = when {
                fitTier == ModelFitTier.BestFit && candidate.modality == com.vasyl.survivalai.core.common.model.ModelModality.Vision ->
                    "Best vision fit"
                fitTier == ModelFitTier.BestFit -> "Best for your device"
                fitTier == ModelFitTier.GoodFit && candidate.sizeTier == com.vasyl.survivalai.core.common.model.ModelSizeTier.Compact ->
                    "Fastest lightweight option"
                fitTier == ModelFitTier.GoodFit -> "Balanced choice"
                else -> "Heavy but supported"
            },
            recommendationReason = recommendationReason,
            usageNotes = candidate.usageNotes,
            compatibleFiles = candidate.compatibleFiles,
        )
    }

    private fun fitTierScore(fitTier: ModelFitTier): Int = when (fitTier) {
        ModelFitTier.BestFit -> 3
        ModelFitTier.GoodFit -> 2
        ModelFitTier.HeavySupported -> 1
    }
}
