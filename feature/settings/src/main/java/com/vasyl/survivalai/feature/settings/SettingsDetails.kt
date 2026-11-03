@file:Suppress("MatchingDeclarationName")

package com.vasyl.survivalai.feature.settings

/** Developer-facing facts shown behind the Details row in Settings. Blank or zero values are left out. */
data class SettingsDeviceDetails(
    val tier: String = "",
    val abi: String = "",
    val cpuCores: Int = 0,
    val catalogSource: String = "",
)

internal fun settingsDetailRows(details: SettingsDeviceDetails): List<Pair<String, String>> = buildList {
    if (details.tier.isNotBlank()) add("Device tier" to details.tier)
    val processor = listOfNotNull(
        details.abi.takeIf(String::isNotBlank),
        details.cpuCores.takeIf { it > 0 }?.let { if (it == 1) "1 core" else "$it cores" },
    ).joinToString(", ")
    if (processor.isNotBlank()) add("Processor" to processor)
    if (details.catalogSource.isNotBlank()) add("Catalog source" to details.catalogSource)
}
