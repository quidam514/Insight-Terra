package com.vasyl.survivalai.feature.onboarding

import com.vasyl.survivalai.core.common.model.HardwareProfile
import com.vasyl.survivalai.core.common.model.MapSourceOptionSummary
import com.vasyl.survivalai.core.common.model.ModelModality
import com.vasyl.survivalai.core.common.model.PackCategory
import com.vasyl.survivalai.core.common.model.PackStoreDeliveryMode
import com.vasyl.survivalai.core.common.model.PackStoreSummary
import com.vasyl.survivalai.core.common.model.SupportedModelFamily
import com.vasyl.survivalai.core.common.model.SupportedModelSpec
import com.vasyl.survivalai.core.common.model.toGeneratedMapDownloadJob
import com.vasyl.survivalai.core.common.model.toPackStoreSummary
import java.util.Locale

internal fun compatibleModelTitles(
    hardwareProfile: HardwareProfile?,
    family: SupportedModelFamily,
): List<String> = hardwareProfile?.supportedModels
    ?.filter { it.family == family }
    ?.sortedWith(
        compareByDescending<SupportedModelSpec> { it.recommended }
            .thenByDescending { it.minRamGb }
            .thenByDescending { it.contextWindow }
            .thenByDescending { it.sizeBytes },
    )
    ?.map(SupportedModelSpec::title)
    .orEmpty()

internal fun selectRecommendedModelPack(
    hardwareProfile: HardwareProfile?,
    storePacks: List<PackStoreSummary>,
): PackStoreSummary? {
    val modelPacks = storePacks.filter { pack ->
        pack.category == PackCategory.Llm &&
            pack.deliveryMode == PackStoreDeliveryMode.DirectDownload &&
            !isVisionSupportPack(pack)
    }
    if (modelPacks.isEmpty()) return null

    val preferredTitles = compatibleModelTitles(
        hardwareProfile = hardwareProfile,
        family = SupportedModelFamily.Chat,
    )
    if (preferredTitles.isEmpty()) {
        return if (hardwareProfile == null) {
            modelPacks.firstOrNull()
        } else {
            null
        }
    }

    preferredTitles.forEach { preferredTitle ->
        val normalizedPreferredTitle = preferredTitle.normalizePackMatchKey()
        modelPacks.firstOrNull { pack ->
            packMatchesRecommendedModel(
                pack = pack,
                normalizedPreferredTitle = normalizedPreferredTitle,
            )
        }?.let { matched ->
            return matched
        }
    }

    return modelPacks.firstOrNull()
}

internal fun selectVisionSupportPack(
    hardwareProfile: HardwareProfile?,
    storePacks: List<PackStoreSummary>,
): PackStoreSummary? {
    val visionPacks = storePacks.filter(::isVisionSupportPack)
        .filter { pack ->
            pack.deliveryMode == PackStoreDeliveryMode.DirectDownload
        }
    if (visionPacks.isEmpty()) return null

    val preferredTitles = compatibleModelTitles(
        hardwareProfile = hardwareProfile,
        family = SupportedModelFamily.VisionSupport,
    )
    if (preferredTitles.isEmpty()) {
        return if (hardwareProfile == null) {
            visionPacks.firstOrNull()
        } else {
            null
        }
    }

    preferredTitles.forEach { preferredTitle ->
        val normalizedPreferredTitle = preferredTitle.normalizePackMatchKey()
        visionPacks.firstOrNull { pack ->
            packMatchesRecommendedModel(
                pack = pack,
                normalizedPreferredTitle = normalizedPreferredTitle,
            )
        }?.let { matched ->
            return matched
        }
    }

    return visionPacks.firstOrNull()
}

internal fun resolveOnboardingModelModality(pack: PackStoreSummary): ModelModality? = when {
    pack.category != PackCategory.Llm -> null
    isVisionSupportPack(pack) -> ModelModality.Vision
    else -> ModelModality.Text
}

internal fun resolveMapPackRecommendations(
    options: List<MapSourceOptionSummary>,
    fix: LocationFix?,
    fallbackRegion: String?,
): List<PackStoreSummary> {
    if (options.isEmpty()) return emptyList()

    val selectedGroup = when {
        !fallbackRegion.isNullOrBlank() -> fallbackRegion
        fix?.countryName.isNullOrBlank() -> null
        else -> options.firstOrNull { option ->
            option.groupLabel.matchesCountryName(fix?.countryName)
        }?.groupLabel
    }

    val groupOptions = selectedGroup?.let { groupLabel ->
        options.filter { option -> option.groupLabel == groupLabel }
    }.orEmpty()

    val selectedOption = when {
        groupOptions.isEmpty() -> {
            val generatedPackMatch = fix?.let { locationFix ->
                detectSuggestedMapPackId(
                    latitude = locationFix.latitude,
                    longitude = locationFix.longitude,
                )
            }
            generatedPackMatch?.let { generatedPackId ->
                options.firstOrNull { option -> option.generatedPackId == generatedPackId }
            }
        }

        else -> {
            val adminArea = fix?.adminArea.orEmpty().trim().lowercase(Locale.US)
            val subgroupMatch = if (adminArea.isBlank()) {
                null
            } else {
                groupOptions.firstOrNull { option ->
                    option.regionLabel.equals("State", ignoreCase = true) ||
                        option.regionLabel.equals("Province", ignoreCase = true)
                }?.let {
                    groupOptions.firstOrNull { option ->
                        option.title.trim().lowercase(Locale.US) == adminArea
                    }
                }
            }

            subgroupMatch
                ?: groupOptions.firstOrNull { option ->
                    option.regionLabel.equals("Full Country", ignoreCase = true) ||
                        option.regionLabel.equals("Country", ignoreCase = true)
                }
                ?: groupOptions.firstOrNull()
        }
    }

    return selectedOption
        ?.toGeneratedMapDownloadJob()
        ?.toPackStoreSummary()
        ?.let(::listOf)
        .orEmpty()
}

internal fun availableFallbackRegions(options: List<MapSourceOptionSummary>): List<String> = options
    .map(MapSourceOptionSummary::groupLabel)
    .distinct()
    .sorted()

internal fun allRequiredProvisioningItemsComplete(items: List<ProvisioningItemUiModel>): Boolean {
    if (items.isEmpty()) return false
    return items
        .filter { item -> item.isRequired && item.status != ProvisioningItemStatus.Deferred }
        .all { item ->
            item.status == ProvisioningItemStatus.Complete ||
                item.status == ProvisioningItemStatus.Skipped
        }
}

internal fun completedProvisioningItemCount(items: List<ProvisioningItemUiModel>): Int = items.count { item ->
    item.status == ProvisioningItemStatus.Complete ||
        item.status == ProvisioningItemStatus.Skipped ||
        item.status == ProvisioningItemStatus.Deferred
}

private const val RAM_GAUGE_GOOD_THRESHOLD_GB = 3.0
private const val RAM_GAUGE_WARNING_THRESHOLD_GB = 1.5

internal fun provisioningSummaryState(items: List<ProvisioningItemUiModel>): ProvisioningSummaryState = when {
    items.any { item ->
        item.status == ProvisioningItemStatus.Downloading ||
            item.status == ProvisioningItemStatus.Pending
    } -> {
        ProvisioningSummaryState.Running
    }
    allRequiredProvisioningItemsComplete(items) -> ProvisioningSummaryState.Complete
    items.all { item -> item.status == ProvisioningItemStatus.Deferred } -> ProvisioningSummaryState.Deferred
    else -> ProvisioningSummaryState.Running
}

internal fun ramGaugeSeverity(availableRamGb: Double): GaugeSeverity = when {
    availableRamGb >= RAM_GAUGE_GOOD_THRESHOLD_GB -> GaugeSeverity.Good
    availableRamGb >= RAM_GAUGE_WARNING_THRESHOLD_GB -> GaugeSeverity.Warning
    else -> GaugeSeverity.Critical
}

internal fun storageGaugeSeverity(freeStorageGb: Double): GaugeSeverity = when {
    freeStorageGb >= 5.0 -> GaugeSeverity.Good
    freeStorageGb >= 2.0 -> GaugeSeverity.Warning
    else -> GaugeSeverity.Critical
}

internal fun provisioningStatusFromPackStage(stage: PackProvisionStage): ProvisioningItemStatus = when (stage) {
    PackProvisionStage.Waiting -> ProvisioningItemStatus.Pending
    PackProvisionStage.Downloading,
    PackProvisionStage.Installing,
    PackProvisionStage.Verifying,
    -> ProvisioningItemStatus.Downloading
    PackProvisionStage.Ready -> ProvisioningItemStatus.Complete
    PackProvisionStage.Failed -> ProvisioningItemStatus.Failed
}

private fun isVisionSupportPack(pack: PackStoreSummary): Boolean {
    val normalizedTags = pack.tags.joinToString(",").lowercase(Locale.US)
    return pack.fileName.contains("smolvlm", ignoreCase = true) ||
        pack.fileName.contains("vision", ignoreCase = true) ||
        pack.fileName.contains("vlm", ignoreCase = true) ||
        pack.title.contains("smolvlm", ignoreCase = true) ||
        pack.title.contains("vision", ignoreCase = true) ||
        normalizedTags.contains("vision") ||
        normalizedTags.contains("support")
}

private fun String.matchesCountryName(countryName: String?): Boolean {
    if (countryName.isNullOrBlank()) return false
    val normalizedCountry = countryName.normalizePackMatchKey()
    val normalizedValue = normalizePackMatchKey()
    return normalizedValue == normalizedCountry ||
        normalizedValue.contains(normalizedCountry) ||
        normalizedCountry.contains(normalizedValue)
}

private fun packMatchesRecommendedModel(
    pack: PackStoreSummary,
    normalizedPreferredTitle: String,
): Boolean {
    val haystack = buildString {
        append(pack.title)
        append(' ')
        append(pack.fileName)
        append(' ')
        append(pack.description)
        append(' ')
        append(pack.hardwareFit)
        append(' ')
        append(pack.tags.joinToString(" "))
    }.normalizePackMatchKey()

    if (haystack.contains(normalizedPreferredTitle)) {
        return true
    }

    val tokens = normalizedPreferredTitle.split(' ')
        .filter { token -> token.length > 2 || token.any(Char::isDigit) }
    if (tokens.isEmpty()) {
        return false
    }

    val matchedTokenCount = tokens.count { token -> haystack.contains(token) }
    return matchedTokenCount >= minOf(2, tokens.size)
}

private fun String.normalizePackMatchKey(): String = lowercase(Locale.US)
    .replace(Regex("[^a-z0-9]+"), " ")
    .trim()

private fun detectSuggestedMapPackId(latitude: Double, longitude: Double): String? = when {
    latitude in 41.5..83.5 && longitude in -141.5..-52.5 -> "maps-boundary-overlay-canada"
    latitude in 24.0..49.8 && longitude in -125.0..-66.5 -> "maps-boundary-overlay-united-states"
    latitude in 47.0..55.2 && longitude in 5.0..15.6 -> "maps-boundary-overlay-germany"
    latitude in 41.0..51.5 && longitude in -5.8..9.8 -> "maps-boundary-overlay-france"
    latitude in 44.0..52.5 && longitude in 22.0..40.5 -> "maps-boundary-overlay-ukraine"
    latitude in 30.0..46.5 && longitude in 129.0..146.5 -> "maps-boundary-overlay-japan"
    else -> null
}
