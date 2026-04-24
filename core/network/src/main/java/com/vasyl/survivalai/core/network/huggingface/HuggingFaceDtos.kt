package com.vasyl.survivalai.core.network.huggingface

data class HuggingFaceRepoDto(
    val repoId: String,
    val author: String,
    val displayName: String,
    val summary: String,
    val pipelineTag: String,
    val tags: List<String>,
    val license: String,
    val lastModified: String,
    val downloads: Long,
    val likes: Long,
    val gated: Boolean,
    val privateRepo: Boolean,
    val modelFamily: String,
    val architecture: String,
)

data class HuggingFaceRepoFileDto(
    val path: String,
    val sizeBytes: Long,
)
