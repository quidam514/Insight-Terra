package com.vasyl.survivalai.core.common.model

enum class PlantAssetInstallState(val label: String) {
    NotInstalled("Not installed"),
    Installing("Installing"),
    Ready("Ready"),
    Failed("Failed"),
}

enum class PlantRecognitionSource(val label: String) {
    PlantClassifier("Plant classifier"),
    GenericVision("Generic vision"),
    Fused("Fused result"),
}

enum class PlantConfidenceBand(val label: String) {
    High("High confidence"),
    Medium("Medium confidence"),
    Low("Low confidence"),
}

enum class PlantWarningBadge(val label: String) {
    None("None"),
    LowConfidence("Low confidence"),
    SafetyCaution("Safety caution"),
    Unknown("Unknown"),
}

data class PlantCandidate(
    val label: String,
    val displayName: String,
    val confidence: Float,
)

data class PlantFeatureAssetFileDescriptor(
    val fileName: String,
    val sizeBytes: Long,
    val checksum: String,
)

data class PlantFeatureAssetDescriptor(
    val assetId: String,
    val assetType: String,
    val displayName: String,
    val summary: String,
    val version: String,
    val revision: String,
    val sizeBytes: Long,
    val checksum: String,
    val requiredAppVersion: String,
    val storageFootprintBytes: Long,
    val sourceChannel: String,
    val modelFileName: String,
    val labelsFileName: String,
    val files: List<PlantFeatureAssetFileDescriptor>,
)

data class PlantInstalledAssetBundle(
    val descriptor: PlantFeatureAssetDescriptor,
    val installRootPath: String,
    val modelPath: String,
    val labelsPath: String,
)

data class PlantRecognitionResult(
    val classifierVersion: String,
    val imageHash: String,
    val topCandidate: PlantCandidate,
    val topCandidates: List<PlantCandidate>,
    val confidenceBand: PlantConfidenceBand,
    val classifierNotes: String,
)

data class PlantIdentificationCardData(
    val scanId: String,
    val sourceMessageId: Long,
    val sourceAttachmentId: String,
    val sourceAttachmentName: String,
    val sourceAttachmentPath: String,
    val imageHash: String,
    val requestedPrompt: String,
    val topCandidateName: String,
    val scientificName: String,
    val confidence: Float,
    val confidenceBand: PlantConfidenceBand,
    val topCandidates: List<PlantCandidate>,
    val notes: String,
    val habitatRegion: String,
    val warningBadge: PlantWarningBadge,
    val resultSource: PlantRecognitionSource,
    val genericVisionCaption: String,
    val genericVisionObjects: List<String>,
    val whyThisResult: String,
    val createdAtEpochMillis: Long,
    val classifierVersion: String,
)

data class PlantAssetsRequiredCardData(
    val requestedPrompt: String,
    val sourceAttachmentId: String,
    val sourceAttachmentName: String,
    val sourceAttachmentPath: String,
    val reason: String,
    val requestedAtEpochMillis: Long,
)

data class PlantAssetStatus(
    val enabled: Boolean,
    val toolEnabled: Boolean,
    val installState: PlantAssetInstallState,
    val assetVersion: String,
    val checksum: String,
    val sourceChannel: String,
    val installedAt: Long?,
    val lastVerifiedAt: Long?,
)

data class LocalImageAttachment(
    val id: String,
    val name: String,
    val localPath: String,
    val contextSummary: String,
    val visionAnalysis: VisionAnalysis? = null,
)

fun String.toPlantDisplayName(): String = replace('’', '\'')
    .replace(Regex("([a-z])([A-Z])"), "$1 $2")
    .replace('_', ' ')
    .replace('-', ' ')
    .trim()
