package com.vasyl.survivalai.core.common.model

enum class ModelModality(val label: String) {
    Text("TEXT"),
    Vision("VISION"),
}

enum class ModelFitTier(
    val label: String,
    val badgeLabel: String,
) {
    BestFit("Best fit", "Best for your device"),
    GoodFit("Good fit", "Balanced choice"),
    HeavySupported("Heavy but supported", "Heavy but supported"),
}

enum class ModelSetupStatus(val label: String) {
    NotApplicable("Not applicable"),
    Pending("Next step ready"),
    Configured("Configured"),
    Skipped("Configure later"),
}

enum class ModelSizeTier(val label: String) {
    Compact("Compact"),
    Balanced("Balanced"),
    Heavy("Heavy"),
}

data class CompatibleModelDownloadPart(
    val fileName: String,
    val downloadUrl: String,
    val sizeBytes: Long,
)

data class CompatibleModelFile(
    val id: String,
    val generatedPackId: String,
    val fileName: String,
    val sizeBytes: Long,
    val totalDownloadSizeBytes: Long,
    val quantization: String,
    val downloadUrl: String,
    val auxiliaryParts: List<CompatibleModelDownloadPart> = emptyList(),
)

data class CompatibleModelSummary(
    val repoId: String,
    val author: String,
    val displayName: String,
    val summary: String,
    val modelFamily: String,
    val architecture: String,
    val tags: List<String>,
    val pipelineTag: String,
    val modality: ModelModality,
    val license: String,
    val lastUpdatedTimestamp: String,
    val downloads: Long,
    val likes: Long,
    val gated: Boolean,
    val privateRepo: Boolean,
    val sizeTier: ModelSizeTier,
    val estimatedRamGb: Double,
    val estimatedStorageGb: Double,
    val fitTier: ModelFitTier,
    val recommendationScore: Int,
    val recommendationBadge: String,
    val recommendationReason: String,
    val usageNotes: String,
    val compatibleFiles: List<CompatibleModelFile>,
)
