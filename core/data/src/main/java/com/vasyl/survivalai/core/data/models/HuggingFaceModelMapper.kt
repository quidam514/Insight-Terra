package com.vasyl.survivalai.core.data.models

import com.vasyl.survivalai.core.network.huggingface.HuggingFaceRepoDto
import com.vasyl.survivalai.core.network.huggingface.HuggingFaceRepoFileDto
import javax.inject.Inject
import javax.inject.Singleton

internal data class MappedHuggingFaceModelCandidate(
    val repoId: String,
    val author: String,
    val displayName: String,
    val summary: String,
    val modelFamily: String,
    val architecture: String,
    val tags: List<String>,
    val pipelineTag: String,
    val license: String,
    val lastUpdatedTimestamp: String,
    val downloads: Long,
    val likes: Long,
    val gated: Boolean,
    val privateRepo: Boolean,
    val usageNotes: String,
    val curatedModalityHint: com.vasyl.survivalai.core.common.model.ModelModality?,
    val files: List<HuggingFaceRepoFileDto>,
)

@Singleton
class HuggingFaceModelMapper @Inject constructor() {
    internal fun map(
        seed: HuggingFaceCatalogSeed,
        repo: HuggingFaceRepoDto,
        files: List<HuggingFaceRepoFileDto>,
    ): MappedHuggingFaceModelCandidate = buildCandidate(
        repoId = repo.repoId,
        author = repo.author,
        displayName = repo.displayName.substringAfter('/'),
        summary = repo.summary.ifBlank {
            "${seed.modality.label} model curated for INSIGHT TERRA local runtime."
        },
        modelFamily = repo.modelFamily.ifBlank { repo.displayName.substringAfter('/') },
        architecture = repo.architecture.ifBlank { repo.modelFamily },
        tags = repo.tags,
        pipelineTag = repo.pipelineTag,
        license = repo.license,
        lastUpdatedTimestamp = repo.lastModified,
        downloads = repo.downloads,
        likes = repo.likes,
        gated = repo.gated,
        privateRepo = repo.privateRepo,
        usageNotes = seed.usageNotes,
        curatedModalityHint = seed.modality,
        files = files,
    )

    internal fun mapSearchedRepo(
        repo: HuggingFaceRepoDto,
        files: List<HuggingFaceRepoFileDto>,
    ): MappedHuggingFaceModelCandidate = buildCandidate(
        repoId = repo.repoId,
        author = repo.author,
        displayName = repo.displayName.substringAfter('/'),
        summary = repo.summary.ifBlank {
            "Compatible Hugging Face model candidate for INSIGHT TERRA local runtime."
        },
        modelFamily = repo.modelFamily.ifBlank { repo.displayName.substringAfter('/') },
        architecture = repo.architecture.ifBlank { repo.modelFamily },
        tags = repo.tags,
        pipelineTag = repo.pipelineTag,
        license = repo.license,
        lastUpdatedTimestamp = repo.lastModified,
        downloads = repo.downloads,
        likes = repo.likes,
        gated = repo.gated,
        privateRepo = repo.privateRepo,
        usageNotes = "Searched live from Hugging Face Hub and filtered to compatible local artifacts only.",
        curatedModalityHint = null,
        files = files,
    )

    private fun buildCandidate(
        repoId: String,
        author: String,
        displayName: String,
        summary: String,
        modelFamily: String,
        architecture: String,
        tags: List<String>,
        pipelineTag: String,
        license: String,
        lastUpdatedTimestamp: String,
        downloads: Long,
        likes: Long,
        gated: Boolean,
        privateRepo: Boolean,
        usageNotes: String,
        curatedModalityHint: com.vasyl.survivalai.core.common.model.ModelModality?,
        files: List<HuggingFaceRepoFileDto>,
    ): MappedHuggingFaceModelCandidate = MappedHuggingFaceModelCandidate(
        repoId = repoId,
        author = author,
        displayName = displayName,
        summary = summary,
        modelFamily = modelFamily,
        architecture = architecture,
        tags = tags,
        pipelineTag = pipelineTag,
        license = license,
        lastUpdatedTimestamp = lastUpdatedTimestamp,
        downloads = downloads,
        likes = likes,
        gated = gated,
        privateRepo = privateRepo,
        usageNotes = usageNotes,
        curatedModalityHint = curatedModalityHint,
        files = files,
    )
}
