package com.vasyl.survivalai.core.storage

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import com.vasyl.survivalai.core.common.model.HardwareProfile
import com.vasyl.survivalai.core.common.model.HardwareTier
import com.vasyl.survivalai.core.common.model.SupportedModelSpec
import com.vasyl.survivalai.core.common.model.SupportedModelFamily
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DeviceCapabilityAnalyzer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val storageMonitor: StorageMonitor,
) {
    fun analyze(): HardwareProfile {
        val packageManager = context.packageManager
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memoryInfo = ActivityManager.MemoryInfo().also(activityManager::getMemoryInfo)
        val totalRamGb = memoryInfo.totalMem.toGigabytes()
        val availableRamGb = memoryInfo.availMem.toGigabytes()
        val freeStorageGb = storageMonitor.availableAppBytes().toGigabytes()
        val cpuCores = Runtime.getRuntime().availableProcessors()
        val abi = Build.SUPPORTED_ABIS.firstOrNull().orEmpty()
        val supportsNnApi = packageManager.hasSystemFeature(NEURAL_NETWORKS_FEATURE)
        val tier = when {
            totalRamGb >= 12.0 && freeStorageGb >= 16.0 && cpuCores >= 8 -> HardwareTier.Command
            totalRamGb >= 8.0 && freeStorageGb >= 10.0 && cpuCores >= 6 -> HardwareTier.Expedition
            else -> HardwareTier.Field
        }

        val compatibleModels = compatibleModels(totalRamGb, freeStorageGb)
        val recommendedChatModel = recommendBestModel(
            candidates = compatibleModels.filter { it.family == SupportedModelFamily.Chat },
            availableRamGb = availableRamGb,
        )
        val recommendedVisionSupportModel = recommendBestModel(
            candidates = compatibleModels.filter { it.family == SupportedModelFamily.VisionSupport },
            availableRamGb = availableRamGb,
        )
        val supportedModels = compatibleModels.map { spec ->
            spec.copy(
                recommended = spec.title == recommendedChatModel?.title ||
                    spec.title == recommendedVisionSupportModel?.title,
            )
        }

        return HardwareProfile(
            totalRamGb = totalRamGb,
            availableRamGb = availableRamGb,
            freeStorageGb = freeStorageGb,
            cpuCores = cpuCores,
            primaryAbi = abi,
            acceleratorLabel = determineAcceleratorLabel(
                primaryAbi = abi,
                supportsNnApi = supportsNnApi,
            ),
            tier = tier,
            supportedModels = supportedModels,
            recommendedChatModel = recommendedChatModel,
            recommendedVisionSupportModel = recommendedVisionSupportModel,
        )
    }
}

internal const val NEURAL_NETWORKS_FEATURE = "android.hardware.neuralnetworks"

internal val hardwareModelCatalog = listOf(
    SupportedModelSpec(
        title = "INSIGHT TERRA Companion Q4",
        family = SupportedModelFamily.Chat,
        role = "Default chat",
        quantization = "GGUF Q4",
        sizeBytes = 806_058_496L,
        minRamGb = 4.0,
        minFreeStorageGb = 2.0,
        contextWindow = 4_096,
        recommended = false,
        notes = "Baseline offline reasoning fit for first-run provisioning from INSIGHT TERRA Package Store.",
    ),
    SupportedModelSpec(
        title = "SmolVLM-256M",
        family = SupportedModelFamily.VisionSupport,
        role = "Shared vision support",
        quantization = "GGUF Q8_0 + mmproj",
        sizeBytes = 365_086_144L,
        minRamGb = 5.0,
        minFreeStorageGb = 1.0,
        contextWindow = 2_048,
        recommended = false,
        notes = "Best-fit low-overhead support stack wired into all saved agents for image-grounded prompts.",
    ),
    SupportedModelSpec(
        title = "1B Class GGUF",
        family = SupportedModelFamily.Chat,
        role = "Expanded chat",
        quantization = "GGUF Q4_K_M",
        sizeBytes = 1_300_000_000L,
        minRamGb = 6.0,
        minFreeStorageGb = 3.0,
        contextWindow = 8_192,
        recommended = false,
        notes = "Balanced upgrade path when additional reasoning depth is needed.",
    ),
    SupportedModelSpec(
        title = "3B Class GGUF",
        family = SupportedModelFamily.Chat,
        role = "Advanced chat",
        quantization = "GGUF Q4_K_M",
        sizeBytes = 2_400_000_000L,
        minRamGb = 8.0,
        minFreeStorageGb = 5.0,
        contextWindow = 8_192,
        recommended = false,
        notes = "Recommended ceiling for expedition-grade devices without thermal headroom issues.",
    ),
    SupportedModelSpec(
        title = "7B Class GGUF",
        family = SupportedModelFamily.Chat,
        role = "High-capacity chat",
        quantization = "GGUF Q4_K_M",
        sizeBytes = 4_800_000_000L,
        minRamGb = 12.0,
        minFreeStorageGb = 8.0,
        contextWindow = 8_192,
        recommended = false,
        notes = "Suitable for command-tier devices with sustained RAM and storage margin.",
    ),
)

internal fun compatibleModels(
    totalRamGb: Double,
    freeStorageGb: Double,
): List<SupportedModelSpec> = hardwareModelCatalog.filter { spec ->
    totalRamGb >= spec.minRamGb && freeStorageGb >= spec.minFreeStorageGb
}

internal fun recommendBestModel(
    candidates: List<SupportedModelSpec>,
    availableRamGb: Double,
): SupportedModelSpec? {
    val fitCurrentMemory = candidates.filter { availableRamGb >= it.minRamGb }
    val prioritizedCandidates = if (fitCurrentMemory.isNotEmpty()) {
        fitCurrentMemory
    } else {
        candidates
    }
    return prioritizedCandidates.maxWithOrNull(
        compareBy<SupportedModelSpec> { it.minRamGb }
            .thenBy { it.minFreeStorageGb }
            .thenBy { it.sizeBytes },
    )
}

internal fun determineAcceleratorLabel(
    primaryAbi: String,
    supportsNnApi: Boolean,
): String = when {
    primaryAbi.contains("arm64", ignoreCase = true) && supportsNnApi -> "ARM64 / NNAPI detected"
    primaryAbi.contains("arm64", ignoreCase = true) -> "ARM64 / CPU fallback"
    primaryAbi.contains("x86_64", ignoreCase = true) -> "x86_64 / CPU fallback"
    primaryAbi.isBlank() -> "Unknown ABI / CPU fallback"
    else -> "${primaryAbi.uppercase()} / CPU fallback"
}

private fun Long.toGigabytes(): Double = this / 1024.0 / 1024.0 / 1024.0
