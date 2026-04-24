package com.vasyl.survivalai.core.data.models

import com.vasyl.survivalai.core.common.model.CompatibleModelDownloadPart
import com.vasyl.survivalai.core.common.model.CompatibleModelFile
import com.vasyl.survivalai.core.common.model.ModelModality
import com.vasyl.survivalai.core.common.model.ModelSizeTier
import com.vasyl.survivalai.core.common.model.buildRemoteModelPackId
import com.vasyl.survivalai.core.common.model.estimateModelRuntimeRamGb
import com.vasyl.survivalai.core.common.model.estimateModelStorageGb
import com.vasyl.survivalai.core.common.model.inferQuantizationLabel
import com.vasyl.survivalai.core.common.model.resolveModelSizeTier
import javax.inject.Inject
import javax.inject.Singleton

internal data class CompatibilityPrunedModel(
    val repoId: String,
    val author: String,
    val displayName: String,
    val summary: String,
    val modelFamily: String,
    val architecture: String,
    val tags: List<String>,
    val pipelineTag: String,
    val modality: ModelModality,
    val license: String,
    val lastUpdatedTimestamp: String,
    val downloads: Long,
    val likes: Long,
    val gated: Boolean,
    val privateRepo: Boolean,
    val sizeTier: ModelSizeTier,
    val estimatedRamGb: Double,
    val estimatedStorageGb: Double,
    val usageNotes: String,
    val compatibleFiles: List<CompatibleModelFile>,
)

@Singleton
class HuggingFaceCompatibilityEngine @Inject constructor() {
    internal fun compatibleModelOrNull(
        candidate: MappedHuggingFaceModelCandidate,
        buildDownloadUrl: (String) -> String,
    ): CompatibilityPrunedModel? {
        if (candidate.privateRepo || candidate.gated) {
            return null
        }

        val modality = resolveModality(candidate) ?: return null
        val mmprojFiles = candidate.files.filter(::isMmprojFile)
        val primaryFiles = candidate.files.filter { file ->
            file.path.endsWith(".gguf", ignoreCase = true) && !isMmprojFile(file)
        }
        if (primaryFiles.isEmpty()) {
            return null
        }
        if (modality == ModelModality.Vision && mmprojFiles.isEmpty()) {
            return null
        }

        val compatibleFiles = primaryFiles
            .filter { file -> modality != ModelModality.Vision || !file.path.contains("embedding", ignoreCase = true) }
            .map { file ->
                val auxiliaryParts = if (modality == ModelModality.Vision) {
                    resolveVisionAuxiliaryParts(
                        primaryFileName = file.path.substringAfterLast('/'),
                        mmprojFiles = mmprojFiles,
                        buildDownloadUrl = buildDownloadUrl,
                    )
                } else {
                    emptyList()
                }
                CompatibleModelFile(
                    id = buildRemoteModelPackId(candidate.repoId, file.path),
                    generatedPackId = buildRemoteModelPackId(candidate.repoId, file.path),
                    fileName = file.path.substringAfterLast('/'),
                    sizeBytes = file.sizeBytes,
                    totalDownloadSizeBytes = file.sizeBytes + auxiliaryParts.sumOf(CompatibleModelDownloadPart::sizeBytes),
                    quantization = inferQuantizationLabel(file.path.substringAfterLast('/')),
                    downloadUrl = buildDownloadUrl(file.path),
                    auxiliaryParts = auxiliaryParts,
                )
            }
            .sortedBy(CompatibleModelFile::totalDownloadSizeBytes)

        if (compatibleFiles.isEmpty()) {
            return null
        }

        val lightestFile = compatibleFiles.first()
        return CompatibilityPrunedModel(
            repoId = candidate.repoId,
            author = candidate.author,
            displayName = candidate.displayName,
            summary = candidate.summary,
            modelFamily = candidate.modelFamily,
            architecture = candidate.architecture,
            tags = candidate.tags,
            pipelineTag = candidate.pipelineTag,
            modality = modality,
            license = candidate.license,
            lastUpdatedTimestamp = candidate.lastUpdatedTimestamp,
            downloads = candidate.downloads,
            likes = candidate.likes,
            gated = candidate.gated,
            privateRepo = candidate.privateRepo,
            sizeTier = resolveModelSizeTier(lightestFile.totalDownloadSizeBytes),
            estimatedRamGb = estimateModelRuntimeRamGb(
                sizeBytes = lightestFile.totalDownloadSizeBytes,
                modality = modality,
            ),
            estimatedStorageGb = estimateModelStorageGb(lightestFile.totalDownloadSizeBytes),
            usageNotes = candidate.usageNotes,
            compatibleFiles = compatibleFiles,
        )
    }

    private fun resolveModality(candidate: MappedHuggingFaceModelCandidate): ModelModality? {
        val normalizedTags = candidate.tags.map(String::lowercase)
        val pipelineTag = candidate.pipelineTag.lowercase()
        val repoId = candidate.repoId.lowercase()
        val ggufFileNames = candidate.files
            .map { it.path.substringAfterLast('/').lowercase() }
            .filter { it.endsWith(".gguf") }
        val hasGguf = candidate.files.any { it.path.endsWith(".gguf", ignoreCase = true) }
        val hasMmproj = candidate.files.any(::isMmprojFile)
        val looksVision = normalizedTags.any { it.contains("multimodal") || it.contains("vision") || it.contains("vlm") } ||
            pipelineTag == "image-text-to-text" ||
            repoId.contains("-vl") ||
            repoId.contains("vision") ||
            hasMmproj
        val textSignal = listOf("chat", "conversational", "instruct", "text-generation")
        val looksText = pipelineTag == "text-generation" ||
            normalizedTags.any {
                textSignal.any(it::contains)
            } ||
            textSignal.any(repoId::contains) ||
            ggufFileNames.any { fileName ->
                textSignal.any(fileName::contains)
            }
        return when {
            candidate.curatedModalityHint == ModelModality.Vision && looksVision -> ModelModality.Vision
            candidate.curatedModalityHint == ModelModality.Text && looksText -> ModelModality.Text
            candidate.curatedModalityHint == null && hasGguf && looksVision -> ModelModality.Vision
            candidate.curatedModalityHint == null && hasGguf && looksText -> ModelModality.Text
            else -> null
        }
    }

    private fun resolveVisionAuxiliaryParts(
        primaryFileName: String,
        mmprojFiles: List<com.vasyl.survivalai.core.network.huggingface.HuggingFaceRepoFileDto>,
        buildDownloadUrl: (String) -> String,
    ): List<CompatibleModelDownloadPart> {
        val normalizedPrimary = primaryFileName.lowercase()
        val bestMmproj = mmprojFiles.minByOrNull { mmproj ->
            val name = mmproj.path.substringAfterLast('/').lowercase()
            when {
                normalizedPrimary.contains("f16") && name.contains("f16") -> 0
                normalizedPrimary.contains("q8_0") && name.contains("q8_0") -> 0
                normalizedPrimary.contains("q6") && name.contains("q6") -> 0
                normalizedPrimary.contains("q4") && name.contains("q4") -> 0
                else -> 1
            }
        } ?: return emptyList()
        return listOf(
            CompatibleModelDownloadPart(
                fileName = bestMmproj.path.substringAfterLast('/'),
                sizeBytes = bestMmproj.sizeBytes,
                downloadUrl = buildDownloadUrl(bestMmproj.path),
            ),
        )
    }

    private fun isMmprojFile(file: com.vasyl.survivalai.core.network.huggingface.HuggingFaceRepoFileDto): Boolean {
        val normalized = file.path.lowercase()
        return normalized.contains("mmproj")
    }
}
