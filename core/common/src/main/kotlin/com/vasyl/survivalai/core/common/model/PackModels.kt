package com.vasyl.survivalai.core.common.model

enum class PackStatus(val label: String) {
    Missing("Awaiting file"),
    Available("Ready"),
    Installed("Installed"),
    Imported("Imported"),
}

enum class PackCategory(val label: String) {
    Llm("AGENT"),
    Maps("MAPS"),
    KnowledgeVault("KNOWLEDGE VAULT"),
}

enum class PackSource(val label: String) {
    BundledDefault("Bundled default"),
    DefaultCatalog("Default catalog"),
    PackageStore("Package Store"),
    HuggingFace("Hugging Face"),
    UserImport("User import"),
}

enum class PackStoreDeliveryMode(val label: String) {
    DirectDownload("Download"),
    ExternalCatalog("Open Source"),
    Placeholder("Coming Soon"),
}

enum class PackUploadType(
    val label: String,
    val category: PackCategory,
    val allowedExtensions: Set<String>,
    val description: String,
) {
    Llm(
        label = "Agent Model (.gguf)",
        category = PackCategory.Llm,
        allowedExtensions = setOf("gguf"),
        description = "Import a chat or vision GGUF model stack.",
    ),
    KnowledgeVault(
        label = "Knowledge Vault (.zim)",
        category = PackCategory.KnowledgeVault,
        allowedExtensions = setOf("zim"),
        description = "Import an offline knowledge vault package such as Wikipedia.",
    ),
    Maps(
        label = "Custom Maps",
        category = PackCategory.Maps,
        allowedExtensions = setOf("geojson", "json", "zip", "mbtiles", "pmtiles"),
        description = "Import a renderable offline map overlay or MapLibre style package for local navigation.",
    ),
}

data class PackSummary(
    val id: String,
    val title: String,
    val fileName: String,
    val category: PackCategory,
    val status: PackStatus,
    val sizeBytes: Long,
    val source: PackSource,
    val description: String,
    val formatSpec: String,
    val hardwareFit: String,
    val tags: List<String>,
    val localPath: String,
    val remoteRepoId: String = "",
    val modality: ModelModality? = null,
    val fitTier: ModelFitTier? = null,
    val setupStatus: ModelSetupStatus = ModelSetupStatus.NotApplicable,
    val recommendationReason: String = "",
)

data class PackDownloadPart(
    val fileName: String,
    val downloadUrl: String,
    val sizeBytes: Long,
    val sha256: String = "",
)

data class PackStoreSummary(
    val id: String,
    val title: String,
    val fileName: String,
    val category: PackCategory,
    val sizeBytes: Long,
    val description: String,
    val formatSpec: String,
    val hardwareFit: String,
    val tags: List<String>,
    val deliveryMode: PackStoreDeliveryMode,
    val providerLabel: String,
    val sourceUrl: String,
    val sha256: String = "",
    val downloadParts: List<PackDownloadPart> = emptyList(),
    val downloadUrl: String = "",
)

data class MapSourceOptionSummary(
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
    val tags: List<String>,
    val warning: String,
    val sha256: String = "",
)

data class KnowledgeVaultSourceOptionSummary(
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
    val tags: List<String>,
    val warning: String,
    val sha256: String = "",
    val downloadParts: List<PackDownloadPart> = emptyList(),
)

data class GeneratedMapDownloadJob(
    val packId: String,
    val sourcePackId: String,
    val title: String,
    val fileName: String,
    val sizeBytes: Long,
    val description: String,
    val formatSpec: String,
    val providerLabel: String,
    val downloadUrl: String,
    val sourceUrl: String,
    val tags: List<String>,
    val warning: String,
    val sha256: String = "",
)

fun MapSourceOptionSummary.toGeneratedMapDownloadJob(): GeneratedMapDownloadJob = GeneratedMapDownloadJob(
    packId = generatedPackId,
    sourcePackId = sourcePackId,
    title = title,
    fileName = fileName,
    sizeBytes = sizeBytes,
    description = description,
    formatSpec = formatSpec,
    providerLabel = providerLabel,
    downloadUrl = downloadUrl,
    sourceUrl = sourceUrl,
    tags = tags,
    warning = warning,
    sha256 = sha256,
)

fun GeneratedMapDownloadJob.toPackStoreSummary(): PackStoreSummary = PackStoreSummary(
    id = packId,
    title = title,
    fileName = fileName,
    category = PackCategory.Maps,
    sizeBytes = sizeBytes,
    description = description,
    formatSpec = formatSpec,
    hardwareFit = "Storage bound",
    tags = tags,
    deliveryMode = PackStoreDeliveryMode.DirectDownload,
    providerLabel = providerLabel,
    sourceUrl = sourceUrl.ifBlank { downloadUrl },
    sha256 = sha256,
    downloadUrl = downloadUrl,
)

fun KnowledgeVaultSourceOptionSummary.toPackStoreSummary(): PackStoreSummary = PackStoreSummary(
    id = generatedPackId,
    title = title,
    fileName = fileName,
    category = PackCategory.KnowledgeVault,
    sizeBytes = sizeBytes,
    description = description,
    formatSpec = formatSpec,
    hardwareFit = "Storage bound",
    tags = tags,
    deliveryMode = PackStoreDeliveryMode.DirectDownload,
    providerLabel = providerLabel,
    sourceUrl = downloadUrl,
    sha256 = sha256,
    downloadParts = downloadParts,
    downloadUrl = downloadUrl,
)
