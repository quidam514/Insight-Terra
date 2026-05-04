package com.vasyl.survivalai.core.network.model

data class PackDownloadPartDto(
    val fileName: String,
    val downloadUrl: String,
    val sizeBytes: Long,
    val sha256: String? = null,
)

data class PackManifestDto(
    val id: String,
    val title: String,
    val fileName: String,
    val category: String,
    val sizeBytes: Long,
    val description: String,
    val formatSpec: String,
    val hardwareFit: String,
    val tags: List<String>? = null,
    val deliveryMode: String,
    val providerLabel: String,
    val sourceUrl: String,
    val sha256: String? = null,
    val downloadParts: List<PackDownloadPartDto>? = null,
)

data class PackDownloadUrlRequest(
    val packId: String,
)

data class PackDownloadUrlResponse(
    val url: String,
    val expiresInSeconds: Long,
)

data class MapSourceOptionDto(
    val id: String,
    val generatedPackId: String,
    val sourcePackId: String,
    val title: String,
    val regionLabel: String,
    val groupLabel: String,
    val fileName: String,
    val sizeBytes: Long,
    val description: String,
    val formatSpec: String,
    val providerLabel: String,
    val downloadUrl: String,
    val sourceUrl: String,
    val tags: List<String>? = null,
    val warning: String? = null,
    val sha256: String? = null,
)

data class KnowledgeVaultSourceOptionDto(
    val id: String,
    val generatedPackId: String,
    val sourcePackId: String,
    val title: String,
    val languageLabel: String,
    val groupLabel: String,
    val variantLabel: String,
    val fileName: String,
    val sizeBytes: Long,
    val description: String,
    val formatSpec: String,
    val providerLabel: String,
    val downloadUrl: String,
    val sourceUrl: String,
    val tags: List<String>? = null,
    val warning: String? = null,
    val sha256: String? = null,
    val downloadParts: List<PackDownloadPartDto>? = null,
)

data class DeviceCapabilityRequest(
    val ramGb: Int,
    val storageGb: Int,
    val abi: String,
)

data class DeviceCapabilityResponse(
    val accepted: Boolean,
    val hardwareTier: String,
    val abi: String,
    val compatiblePackIds: List<String>,
    val recommendedPackIds: List<String>,
    val catalogPackCount: Int,
)
