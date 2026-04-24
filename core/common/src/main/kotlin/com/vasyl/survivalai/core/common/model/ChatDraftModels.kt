package com.vasyl.survivalai.core.common.model

data class DraftChatAttachment(
    val id: String,
    val name: String,
    val typeLabel: String,
    val contextSummary: String,
    val localPath: String,
    val promptSummary: String = "",
    val visionAnalysis: VisionAnalysis? = null,
)
