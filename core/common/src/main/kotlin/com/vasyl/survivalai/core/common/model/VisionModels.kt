package com.vasyl.survivalai.core.common.model

data class VisionAttachment(
    val id: String,
    val name: String,
    val description: String,
)

data class VisionAnalysis(
    val caption: String,
    val objects: List<String>,
    val extractedText: String? = null,
)
