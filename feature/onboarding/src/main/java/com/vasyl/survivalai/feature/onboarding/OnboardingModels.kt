package com.vasyl.survivalai.feature.onboarding

const val onboardingRoute = "onboarding"

enum class ProvisioningItemId {
    CoreAiModel,
    VisionPack,
    MapBoundaryOverlay,
}

enum class ProvisioningItemStatus(val badgeLabel: String) {
    Pending("Queued"),
    Downloading("Downloading"),
    Complete("Ready"),
    Deferred("Later"),
    Skipped("Skipped"),
    Failed("Retry ↺"),
}

enum class GaugeSeverity {
    Good,
    Warning,
    Critical,
}

enum class ProvisioningSummaryState {
    Running,
    Complete,
    Deferred,
}

data class DeviceInfo(
    val totalRamGb: Double,
    val availableRamGb: Double,
    val usedRamGb: Double,
    val freeStorageGb: Double,
    val totalStorageGb: Double,
    val cpuCores: Int,
    val primaryAbi: String,
    val acceleratorLabel: String,
    val tierLabel: String,
)

data class ProvisioningItemUiModel(
    val id: ProvisioningItemId,
    val title: String,
    val status: ProvisioningItemStatus,
    val progress: Float,
    val downloadedBytes: Long? = null,
    val totalBytes: Long? = null,
    val detailMessage: String? = null,
    val isRequired: Boolean = true,
    val retryAvailable: Boolean = false,
)

data class LocationFix(
    val latitude: Double,
    val longitude: Double,
    val countryCode: String? = null,
    val countryName: String? = null,
    val adminArea: String? = null,
    val usedCoarseLocation: Boolean = false,
)

data class OnboardingUiState(
    val deviceInfo: DeviceInfo? = null,
    val downloads: List<ProvisioningItemUiModel> = defaultProvisioningItems(),
    val allRequiredComplete: Boolean = false,
    val blockingError: String? = null,
    val nonBlockingMessage: String? = null,
)

internal enum class PackProvisionStage {
    Waiting,
    Downloading,
    Installing,
    Verifying,
    Ready,
    Failed,
}

internal data class PackProvisionSnapshot(
    val stage: PackProvisionStage = PackProvisionStage.Waiting,
    val downloadedBytes: Long? = null,
    val totalBytes: Long? = null,
    val message: String? = null,
) {
    val progress: Float = when {
        stage == PackProvisionStage.Ready -> 1f
        stage == PackProvisionStage.Downloading && downloadedBytes != null && totalBytes != null && totalBytes > 0L ->
            (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        stage == PackProvisionStage.Installing -> 0.9f
        stage == PackProvisionStage.Verifying -> 0.97f
        else -> 0f
    }
}

internal fun defaultProvisioningItems(): List<ProvisioningItemUiModel> = listOf(
    ProvisioningItemUiModel(
        id = ProvisioningItemId.CoreAiModel,
        title = "Core AI Model",
        status = ProvisioningItemStatus.Pending,
        progress = 0f,
    ),
    ProvisioningItemUiModel(
        id = ProvisioningItemId.VisionPack,
        title = "Image model",
        status = ProvisioningItemStatus.Pending,
        progress = 0f,
    ),
    ProvisioningItemUiModel(
        id = ProvisioningItemId.MapBoundaryOverlay,
        title = "Canada Boundary",
        status = ProvisioningItemStatus.Pending,
        progress = 0f,
    ),
)
