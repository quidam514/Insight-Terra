package com.vasyl.survivalai.feature.settings

data class SettingsPackageCounts(
    val models: Int = 0,
    val maps: Int = 0,
    val knowledgePacks: Int = 0,
)

data class SettingsSummaryState(
    val activeModelName: String = "",
    val activeVisionModel: String? = null,
    val activeMapName: String = "",
    val packageCounts: SettingsPackageCounts = SettingsPackageCounts(),
)
