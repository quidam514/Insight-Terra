package com.vasyl.survivalai.core.common.model

enum class HardwareTier(val label: String) {
    Field("Field"),
    Expedition("Expedition"),
    Command("Command"),
}

enum class SupportedModelFamily(val label: String) {
    Chat("Chat"),
    VisionSupport("Vision Support"),
}

data class SupportedModelSpec(
    val title: String,
    val family: SupportedModelFamily,
    val role: String,
    val quantization: String,
    val sizeBytes: Long,
    val minRamGb: Double,
    val minFreeStorageGb: Double,
    val contextWindow: Int,
    val recommended: Boolean,
    val notes: String,
)

data class HardwareProfile(
    val totalRamGb: Double,
    val availableRamGb: Double,
    val freeStorageGb: Double,
    val cpuCores: Int,
    val primaryAbi: String,
    val acceleratorLabel: String,
    val tier: HardwareTier,
    val supportedModels: List<SupportedModelSpec>,
    val recommendedChatModel: SupportedModelSpec? = null,
    val recommendedVisionSupportModel: SupportedModelSpec? = null,
)
