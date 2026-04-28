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
    private data class ShardIdentity(
        val groupKey: String,
        val index: Int,
        val total: Int,
    )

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

        val compatibleFiles = resolveCompletePrimaryFiles(primaryFiles)
            .filter { files -> modality != ModelModality.Vision || !files.first().path.contains("embedding", ignoreCase = true) }
            .map { files ->
                val primaryFile = files.first()
                val shardParts = files.drop(1).map { shard ->
                    CompatibleModelDownloadPart(
                        fileName = shard.path.substringAfterLast('/'),
                        sizeBytes = shard.sizeBytes,
                        downloadUrl = buildDownloadUrl(shard.path),
                    )
                }
                val auxiliaryParts = if (modality == ModelModality.Vision) {
                    resolveVisionAuxiliaryParts(
                        primaryFileName = primaryFile.path.substringAfterLast('/'),
                        mmprojFiles = mmprojFiles,
                        buildDownloadUrl = buildDownloadUrl,
                    )
                } else {
                    emptyList()
                }
                val allAuxiliaryParts = shardParts + auxiliaryParts
                CompatibleModelFile(
                    id = buildRemoteModelPackId(candidate.repoId, primaryFile.path),
                    generatedPackId = buildRemoteModelPackId(candidate.repoId, primaryFile.path),
                    fileName = primaryFile.path.substringAfterLast('/'),
                    sizeBytes = primaryFile.sizeBytes,
                    totalDownloadSizeBytes = primaryFile.sizeBytes + allAuxiliaryParts.sumOf(CompatibleModelDownloadPart::sizeBytes),
                    quantization = inferQuantizationLabel(primaryFile.path.substringAfterLast('/')),
                    downloadUrl = buildDownloadUrl(primaryFile.path),
                    auxiliaryParts = allAuxiliaryParts,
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

    private fun resolveCompletePrimaryFiles(
        primaryFiles: List<com.vasyl.survivalai.core.network.huggingface.HuggingFaceRepoFileDto>,
    ): List<List<com.vasyl.survivalai.core.network.huggingface.HuggingFaceRepoFileDto>> {
        val shardGroups = primaryFiles
            .mapNotNull { file -> file.shardIdentityOrNull()?.let { identity -> identity to file } }
            .groupBy(keySelector = { it.first.groupKey }, valueTransform = { it })
        val shardedPaths = shardGroups.values.flatten().map { it.second.path }.toSet()
        val completeShardSets = shardGroups.values.mapNotNull { entries ->
            val firstIdentity = entries.first().first
            val sortedEntries = entries.sortedBy { it.first.index }
            val expectedIndexes = 1..firstIdentity.total
            val actualIndexes = sortedEntries.map { it.first.index }
            if (actualIndexes == expectedIndexes.toList()) {
                sortedEntries.map { it.second }
            } else {
                null
            }
        }
        val singleFiles = primaryFiles
            .filterNot { it.path in shardedPaths }
            .map(::listOf)
        return singleFiles + completeShardSets
    }

    private fun com.vasyl.survivalai.core.network.huggingface.HuggingFaceRepoFileDto.shardIdentityOrNull(): ShardIdentity? {
        val directory = path.substringBeforeLast('/', missingDelimiterValue = "")
        val fileName = path.substringAfterLast('/')
        val match = Regex("""^(.+)-(\d{5})-of-(\d{5})\.gguf$""", RegexOption.IGNORE_CASE).matchEntire(fileName)
            ?: return null
        val index = match.groupValues[2].toIntOrNull() ?: return null
        val total = match.groupValues[3].toIntOrNull() ?: return null
        if (index !in 1..total) return null
        return ShardIdentity(
            groupKey = "$directory/${match.groupValues[1]}-of-$total",
            index = index,
            total = total,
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
