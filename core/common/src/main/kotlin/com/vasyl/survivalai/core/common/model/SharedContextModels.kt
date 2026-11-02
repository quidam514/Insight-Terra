package com.vasyl.survivalai.core.common.model

enum class SharedContextAttachmentType(val label: String) {
    Location("Location"),
    Navigation("Navigation Summary"),
    MapSnapshot("Map Snapshot"),
}

data class SharedContextAttachment(
    val id: String,
    val name: String,
    val type: SharedContextAttachmentType,
    val contextSummary: String,
    val localPath: String,
    val createdAtEpochMillis: Long,
)
