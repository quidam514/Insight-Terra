package com.vasyl.survivalai.feature.meshchat.ui

import com.vasyl.survivalai.feature.meshchat.data.MeshContactSummary

internal object MeshMinimalPalette {
    const val backgroundValue: Long = 0xFF0E1117
    const val surfaceValue: Long = 0xFF161B22
    const val surfaceRaisedValue: Long = 0xFF1C2330
    const val accentValue: Long = 0xFF00E5A0
    const val textPrimaryValue: Long = 0xFFE6EDF3
    const val textMutedValue: Long = 0xFF7D8590
    const val dangerValue: Long = 0xFFF85149
    const val warningValue: Long = 0xFFD29922
}

internal data class MeshStatusChipModel(
    val label: String,
)

internal fun contactStatusChips(contact: MeshContactSummary): List<MeshStatusChipModel> = listOf(
    MeshStatusChipModel(
        when {
            contact.isPending -> "Pending"
            contact.isNearby -> "In reach"
            else -> "Not nearby"
        },
    ),
    MeshStatusChipModel("Signal ${contact.signalQuality}"),
    MeshStatusChipModel(if (contact.pathTrackingEnabled) "Path on" else "Path off"),
    MeshStatusChipModel(if (contact.locationSharingEnabled) "Loc on" else "Loc off"),
)
