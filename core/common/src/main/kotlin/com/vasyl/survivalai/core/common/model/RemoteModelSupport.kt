package com.vasyl.survivalai.core.common.model

import kotlin.math.roundToLong

fun sanitizeRemoteModelPackId(rawValue: String): String = rawValue
    .lowercase()
    .replace(Regex("[^a-z0-9]+"), "-")
    .trim('-')
    .takeIf(String::isNotBlank)
    ?: "remote-model"

fun buildRemoteModelPackId(
    repoId: String,
    fileName: String,
): String = sanitizeRemoteModelPackId("hf-$repoId-$fileName")

fun inferQuantizationLabel(fileName: String): String {
    val upper = fileName.uppercase()
    val candidates = listOf(
        "IQ1_S", "IQ2_XS", "IQ2_S", "IQ2_M", "IQ3_S", "IQ3_M", "IQ4_NL",
        "Q2_K", "Q3_K_S", "Q3_K_M", "Q3_K_L", "Q4_0", "Q4_1", "Q4_K_S",
        "Q4_K_M", "Q5_0", "Q5_1", "Q5_K_S", "Q5_K_M", "Q6_K", "Q8_0",
        "F16",
    )
    return candidates.firstOrNull(upper::contains) ?: "GGUF"
}

fun resolveModelSizeTier(sizeBytes: Long): ModelSizeTier = when {
    sizeBytes <= 1_000_000_000L -> ModelSizeTier.Compact
    sizeBytes <= 3_500_000_000L -> ModelSizeTier.Balanced
    else -> ModelSizeTier.Heavy
}

fun estimateModelRuntimeRamGb(
    sizeBytes: Long,
    modality: ModelModality,
): Double {
    val baseGb = sizeBytes.toDouble() / 1024.0 / 1024.0 / 1024.0
    val multiplier = if (modality == ModelModality.Vision) 2.2 else 1.75
    val additive = if (modality == ModelModality.Vision) 1.0 else 0.5
    return ((baseGb * multiplier) + additive).roundToTenths()
}

fun estimateModelStorageGb(totalDownloadBytes: Long): Double =
    (totalDownloadBytes.toDouble() / 1024.0 / 1024.0 / 1024.0).roundToTenths()

fun compareIsoTimestampsDescending(
    left: String,
    right: String,
): Int = right.compareTo(left)

private fun Double.roundToTenths(): Double = (this * 10.0).roundToLong() / 10.0
