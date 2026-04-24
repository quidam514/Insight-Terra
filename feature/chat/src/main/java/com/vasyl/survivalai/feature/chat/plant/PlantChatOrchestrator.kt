package com.vasyl.survivalai.feature.chat.plant

import com.vasyl.survivalai.core.common.model.LocalImageAttachment
import com.vasyl.survivalai.core.common.model.PlantAssetsRequiredCardData
import com.vasyl.survivalai.core.common.model.PlantConfidenceBand
import com.vasyl.survivalai.core.common.model.PlantIdentificationCardData
import com.vasyl.survivalai.core.common.model.PlantRecognitionSource
import com.vasyl.survivalai.core.common.model.PlantWarningBadge
import com.vasyl.survivalai.core.data.plant.PlantIdAssetManager
import com.vasyl.survivalai.core.data.repository.ChatRepository
import com.vasyl.survivalai.core.vision.VisionAnalyzer
import com.vasyl.survivalai.core.vision.plant.PlantRecognitionService
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

sealed interface PlantToolPreparation {
    data class MemoryOnly(val memoryBlock: String) : PlantToolPreparation

    data class AssetsRequired(
        val cardData: PlantAssetsRequiredCardData,
        val assistantMessage: String,
        val memoryBlock: String,
    ) : PlantToolPreparation

    data class Recognized(
        val cardData: PlantIdentificationCardData,
        val memoryBlock: String,
    ) : PlantToolPreparation

    data object NotApplicable : PlantToolPreparation
}

@Singleton
class PlantChatOrchestrator @Inject constructor(
    private val chatRepository: ChatRepository,
    private val plantIdAssetManager: PlantIdAssetManager,
    private val plantRecognitionService: PlantRecognitionService,
    private val visionAnalyzer: VisionAnalyzer,
) {
    suspend fun prepare(
        sessionId: Long,
        userMessageId: Long,
        prompt: String,
        imageAttachments: List<LocalImageAttachment>,
        plantToolEnabled: Boolean,
    ): PlantToolPreparation {
        val priorCards = chatRepository.getPlantIdentificationCards(sessionId)
        val priorMemoryBlock = if (shouldInjectPlantMemory(prompt, priorCards.isNotEmpty())) {
            buildPlantMemoryBlock(priorCards)
        } else {
            ""
        }
        val promptOrAttachmentCueRequested = plantToolEnabled || shouldAutoInvokePlantToolForInput(
            prompt = prompt,
            imageAttachments = imageAttachments,
        )
        val imageAttachment = imageAttachments.firstOrNull()
            ?: return if (priorMemoryBlock.isNotBlank()) {
                PlantToolPreparation.MemoryOnly(priorMemoryBlock)
            } else {
                PlantToolPreparation.NotApplicable
            }
        val assetsReady = plantIdAssetManager.isReady()
        val installedBundle = if (assetsReady) {
            plantIdAssetManager.getInstalledBundleOrNull()
        } else {
            null
        }
        val autoDetectedRecognition = if (!promptOrAttachmentCueRequested && installedBundle != null) {
            recognizeLikelyPlantOrNull(
                imageAttachment = imageAttachment,
                installedBundle = installedBundle,
            )
        } else {
            null
        }
        val triggerRequested = promptOrAttachmentCueRequested || autoDetectedRecognition != null
        if (!triggerRequested) {
            return if (priorMemoryBlock.isNotBlank()) {
                PlantToolPreparation.MemoryOnly(priorMemoryBlock)
            } else {
                PlantToolPreparation.NotApplicable
            }
        }
        if (!assetsReady) {
            val cardData = PlantAssetsRequiredCardData(
                requestedPrompt = prompt,
                sourceAttachmentId = imageAttachment.id,
                sourceAttachmentName = imageAttachment.name,
                sourceAttachmentPath = imageAttachment.localPath,
                reason = "Insight Plant ID offline assets are required before this image can be classified locally.",
                requestedAtEpochMillis = System.currentTimeMillis(),
            )
            return PlantToolPreparation.AssetsRequired(
                cardData = cardData,
                assistantMessage = "Insight Plant ID offline assets are not installed yet. Install the offline plant classifier to continue this scan locally.",
                memoryBlock = priorMemoryBlock,
            )
        }
        val imageHash = sha256(File(imageAttachment.localPath))
        val reusedCard = priorCards.firstOrNull { it.imageHash == imageHash }
        if (reusedCard != null) {
            val cachedCard = reusedCard.copy(
                scanId = UUID.randomUUID().toString(),
                sourceMessageId = userMessageId,
                sourceAttachmentId = imageAttachment.id,
                sourceAttachmentName = imageAttachment.name,
                sourceAttachmentPath = imageAttachment.localPath,
                requestedPrompt = prompt,
                notes = "${reusedCard.notes} Reused cached result for an identical image hash already seen in this session.",
                createdAtEpochMillis = System.currentTimeMillis(),
            )
            val combinedCards = priorCards + cachedCard
            return PlantToolPreparation.Recognized(
                cardData = cachedCard,
                memoryBlock = buildPlantMemoryBlock(combinedCards),
            )
        }
        val readyBundle = installedBundle
            ?: return PlantToolPreparation.AssetsRequired(
                cardData = PlantAssetsRequiredCardData(
                    requestedPrompt = prompt,
                    sourceAttachmentId = imageAttachment.id,
                    sourceAttachmentName = imageAttachment.name,
                    sourceAttachmentPath = imageAttachment.localPath,
                    reason = "Insight Plant ID assets were expected locally but could not be opened.",
                    requestedAtEpochMillis = System.currentTimeMillis(),
                ),
                assistantMessage = "Insight Plant ID assets need to be repaired before this scan can run locally.",
                memoryBlock = priorMemoryBlock,
            )
        val genericVision = imageAttachment.visionAnalysis ?: visionAnalyzer.analyze(
            subject = imageAttachment.name.substringBeforeLast('.').replace('_', ' ').ifBlank { imageAttachment.name },
            imagePath = imageAttachment.localPath,
        )
        val recognition = autoDetectedRecognition ?: runCatching {
            plantRecognitionService.identify(
                imagePath = imageAttachment.localPath,
                installedBundle = readyBundle,
            )
        }.getOrElse { throwable ->
            val detail = throwable.message?.takeIf(String::isNotBlank)
                ?: "The local classifier could not complete the scan."
            return PlantToolPreparation.AssetsRequired(
                cardData = PlantAssetsRequiredCardData(
                    requestedPrompt = prompt,
                    sourceAttachmentId = imageAttachment.id,
                    sourceAttachmentName = imageAttachment.name,
                    sourceAttachmentPath = imageAttachment.localPath,
                    reason = "Insight Plant ID could not complete locally: $detail",
                    requestedAtEpochMillis = System.currentTimeMillis(),
                ),
                assistantMessage =
                    "Insight Plant ID could not complete this scan locally. " +
                        "Retry with another image or repair the offline assets before trying again.",
                memoryBlock = priorMemoryBlock,
            )
        }
        val cardData = buildPlantCard(
            userMessageId = userMessageId,
            prompt = prompt,
            imageAttachment = imageAttachment,
            recognition = recognition,
            genericVisionCaption = genericVision.caption,
            genericVisionObjects = genericVision.objects,
        )
        val combinedCards = priorCards + cardData
        return PlantToolPreparation.Recognized(
            cardData = cardData,
            memoryBlock = buildPlantMemoryBlock(combinedCards),
        )
    }

    private suspend fun recognizeLikelyPlantOrNull(
        imageAttachment: LocalImageAttachment,
        installedBundle: com.vasyl.survivalai.core.common.model.PlantInstalledAssetBundle,
    ): com.vasyl.survivalai.core.common.model.PlantRecognitionResult? {
        val recognition = runCatching {
            plantRecognitionService.identify(
                imagePath = imageAttachment.localPath,
                installedBundle = installedBundle,
            )
        }.getOrNull() ?: return null
        return recognition.takeIf {
            it.confidenceBand != PlantConfidenceBand.Low ||
                it.topCandidate.confidence >= ATTACHMENT_AUTO_ROUTE_MIN_CONFIDENCE
        }
    }

    fun isPlantRelatedPrompt(prompt: String): Boolean = isPlantRelatedPromptText(prompt)

    fun buildPlantMemoryBlock(cards: List<PlantIdentificationCardData>): String =
        buildPlantAnalysisContextBlock(cards)

    private fun buildPlantCard(
        userMessageId: Long,
        prompt: String,
        imageAttachment: LocalImageAttachment,
        recognition: com.vasyl.survivalai.core.common.model.PlantRecognitionResult,
        genericVisionCaption: String,
        genericVisionObjects: List<String>,
    ): PlantIdentificationCardData {
        val normalizedPrompt = prompt.lowercase()
        val safetySensitive = safetyKeywords.any { containsKeyword(normalizedPrompt, it) }
        val warningBadge = when {
            recognition.confidenceBand == PlantConfidenceBand.Low && recognition.topCandidate.confidence < UNKNOWN_CONFIDENCE_THRESHOLD ->
                PlantWarningBadge.Unknown
            safetySensitive -> PlantWarningBadge.SafetyCaution
            recognition.confidenceBand == PlantConfidenceBand.Low -> PlantWarningBadge.LowConfidence
            else -> PlantWarningBadge.None
        }
        val resultSource = if (genericVisionCaption.isNotBlank() || genericVisionObjects.isNotEmpty()) {
            PlantRecognitionSource.Fused
        } else {
            PlantRecognitionSource.PlantClassifier
        }
        val notes = buildString {
            append(recognition.classifierNotes)
            append(' ')
            append(
                when (recognition.confidenceBand) {
                    PlantConfidenceBand.High -> "The top-ranked candidate has strong relative confidence."
                    PlantConfidenceBand.Medium -> "Treat the ranking as directional and compare the top few candidates."
                    PlantConfidenceBand.Low -> "Confidence is weak. Use the result as a hint only and verify independently."
                },
            )
            if (genericVisionCaption.isNotBlank()) {
                append(' ')
                append("Observed image cues: ")
                append(genericVisionCaption)
            }
            if (genericVisionObjects.isNotEmpty()) {
                append(' ')
                append("Visual tags: ")
                append(genericVisionObjects.take(MAX_OBJECT_TRAITS).joinToString())
                append('.')
            }
            if (safetySensitive) {
                append(' ')
                append("Do not rely on this scan alone for edible, medicinal, toxicity, or pet-safety decisions.")
            }
        }
        val whyThisResult = buildString {
            append("Classifier ranked ")
            append(recognition.topCandidate.displayName)
            append(" first at ")
            append((recognition.topCandidate.confidence * 100f).toInt())
            append("% confidence.")
            if (genericVisionCaption.isNotBlank()) {
                append(" Generic vision context: ")
                append(genericVisionCaption)
            }
            if (genericVisionObjects.isNotEmpty()) {
                append(" Visual tags: ")
                append(genericVisionObjects.take(MAX_OBJECT_TRAITS).joinToString())
                append('.')
            }
        }
        return PlantIdentificationCardData(
            scanId = UUID.randomUUID().toString(),
            sourceMessageId = userMessageId,
            sourceAttachmentId = imageAttachment.id,
            sourceAttachmentName = imageAttachment.name,
            sourceAttachmentPath = imageAttachment.localPath,
            imageHash = recognition.imageHash,
            requestedPrompt = prompt,
            topCandidateName = recognition.topCandidate.displayName,
            scientificName = "",
            confidence = recognition.topCandidate.confidence,
            confidenceBand = recognition.confidenceBand,
            topCandidates = recognition.topCandidates,
            notes = notes,
            habitatRegion = "",
            warningBadge = warningBadge,
            resultSource = resultSource,
            genericVisionCaption = genericVisionCaption,
            genericVisionObjects = genericVisionObjects,
            whyThisResult = whyThisResult,
            createdAtEpochMillis = System.currentTimeMillis(),
            classifierVersion = recognition.classifierVersion,
        )
    }

    private fun PlantIdentificationCardData.toPromptBlock(): String = buildString {
        append(topCandidateName.ifBlank { "Unknown plant" })
        scientificName.takeIf { it.isNotBlank() }?.let { scientificName ->
            append(" (").append(scientificName).append(')')
        }
        append(" | ")
        append(confidenceBand.label)
        append(" (").append((confidence * 100f).toInt()).append("%)")
        if (topCandidates.isNotEmpty()) {
            append(" | alternatives: ")
            append(topCandidates.take(MAX_ALTERNATIVE_CANDIDATES).joinToString { "${it.displayName} ${(it.confidence * 100f).toInt()}%" })
        }
        promptObservedTraits().takeIf { it.isNotEmpty() }?.let { traits ->
            append(" | traits: ")
            append(traits.joinToString())
        }
        promptCaution().takeIf { it.isNotBlank() }?.let { caution ->
            append(" | caution: ").append(caution)
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

}

private const val UNKNOWN_CONFIDENCE_THRESHOLD = 0.25f
private const val MAX_MEMORY_CARDS = 5
private const val ATTACHMENT_AUTO_ROUTE_MIN_CONFIDENCE = 0.45f
private const val MAX_ALTERNATIVE_CANDIDATES = 3
private const val MAX_OBJECT_TRAITS = 4

internal fun buildPlantAnalysisContextBlock(cards: List<PlantIdentificationCardData>): String = buildString {
    if (cards.isEmpty()) return@buildString
    val recentCards = cards.takeLast(MAX_MEMORY_CARDS)
    val currentCard = recentCards.last()
    appendLine("## Plant Analysis Context")
    appendLine("Source: On-device image analysis from this chat session.")
    appendLine("Instruction: Treat this as available visual context. Do not claim that you cannot see the image when this block is present.")
    appendLine("Analysis Type: Plant identification")
    appendLine("Source Attachment: ${currentCard.sourceAttachmentName.ifBlank { "Unknown image" }}")
    currentCard.requestedPrompt.takeIf { it.isNotBlank() }?.let { requestedPrompt ->
        appendLine("Requested Prompt: $requestedPrompt")
    }
    appendLine("Primary Candidate: ${currentCard.topCandidateName.ifBlank { "Unknown" }}")
    currentCard.scientificName.takeIf { it.isNotBlank() }?.let { scientificName ->
        appendLine("Scientific Name: $scientificName")
    }
    appendLine("Confidence: ${currentCard.confidenceBand.label} (${(currentCard.confidence * 100f).toInt()}%)")
    currentCard.classifierVersion.takeIf { it.isNotBlank() }?.let { classifierVersion ->
        appendLine("Classifier Version: $classifierVersion")
    }
    currentCard.genericVisionCaption.takeIf { it.isNotBlank() }?.let { caption ->
        appendLine("Vision Summary: $caption")
    }
    currentCard.genericVisionObjects.takeIf { it.isNotEmpty() }?.let { objects ->
        appendLine("Vision Tags: ${objects.take(MAX_OBJECT_TRAITS).joinToString()}")
    }
    currentCard.topCandidates.drop(1).take(MAX_ALTERNATIVE_CANDIDATES)
        .takeIf { it.isNotEmpty() }
        ?.joinToString { candidate -> "${candidate.displayName} ${(candidate.confidence * 100f).toInt()}%" }
        ?.let { appendLine("Alternatives: $it") }
    currentCard.promptObservedTraits().takeIf { it.isNotEmpty() }?.let { traits ->
        appendLine("Observed Traits:")
        traits.forEach { trait -> appendLine("- $trait") }
    }
    currentCard.whyThisResult.takeIf { it.isNotBlank() }?.let { whyThisResult ->
        appendLine("Fusion Rationale: $whyThisResult")
    }
    appendLine("Result Source: ${currentCard.resultSource.label}")
    currentCard.promptWarningFlags().takeIf { it.isNotEmpty() }?.let { warningFlags ->
        appendLine("Warning Flags: ${warningFlags.joinToString()}")
    }
    currentCard.promptCaution().takeIf { it.isNotBlank() }?.let { caution ->
        appendLine("Caution: $caution")
    }
    currentCard.notes.takeIf { it.isNotBlank() }?.let { notes ->
        appendLine("Guidance: $notes")
    }
    if (recentCards.size > 1) {
        appendLine("Recent Prior Scans:")
        recentCards.dropLast(1).forEachIndexed { index, card ->
            append(index + 1)
            append(". ")
            appendLine(card.toPromptSummary())
        }
    }
}

private fun PlantIdentificationCardData.toPromptSummary(): String = buildString {
    append(topCandidateName.ifBlank { "Unknown plant" })
    scientificName.takeIf { it.isNotBlank() }?.let { scientificName ->
        append(" (").append(scientificName).append(')')
    }
    append(" | ")
    append(confidenceBand.label)
    append(" (").append((confidence * 100f).toInt()).append("%)")
    if (topCandidates.isNotEmpty()) {
        append(" | alternatives: ")
        append(topCandidates.take(MAX_ALTERNATIVE_CANDIDATES).joinToString { "${it.displayName} ${(it.confidence * 100f).toInt()}%" })
    }
    promptObservedTraits().takeIf { it.isNotEmpty() }?.let { traits ->
        append(" | traits: ")
        append(traits.joinToString())
    }
    promptCaution().takeIf { it.isNotBlank() }?.let { caution ->
        append(" | caution: ").append(caution)
    }
}

private fun PlantIdentificationCardData.promptObservedTraits(): List<String> = buildList {
    genericVisionCaption.takeIf { it.isNotBlank() }?.let(::add)
    addAll(genericVisionObjects.take(MAX_OBJECT_TRAITS))
    if (whyThisResult.isNotBlank()) {
        whyThisResult.substringAfter("Generic vision context:", missingDelimiterValue = "")
            .trim()
            .takeIf { it.isNotBlank() }
            ?.let(::add)
    }
}.distinct()

private fun PlantIdentificationCardData.promptWarningFlags(): List<String> = buildList {
    when {
        warningBadge == PlantWarningBadge.SafetyCaution ->
            add("safety-sensitive guidance requested")
        confidenceBand == PlantConfidenceBand.Low || warningBadge == PlantWarningBadge.LowConfidence ->
            add("low-confidence scan")
        warningBadge == PlantWarningBadge.Unknown ->
            add("classifier result is weak")
    }
    if (topCandidateName.isBlank()) {
        add("no reliable primary candidate")
    }
}

private fun PlantIdentificationCardData.promptCaution(): String = when {
    warningBadge == PlantWarningBadge.SafetyCaution ->
        "Safety-sensitive question detected. Do not rely on this scan alone for edible, medicinal, toxicity, or pet-safety decisions."
    confidenceBand == PlantConfidenceBand.Low || warningBadge == PlantWarningBadge.LowConfidence ->
        "Confidence is limited. Verify leaf shape, stem structure, flower arrangement, and habitat before treating this ID as reliable."
    warningBadge == PlantWarningBadge.Unknown ->
        "The current classifier result is weak and should be treated as a rough hint only."
    else -> ""
}

internal fun shouldInjectPlantMemory(prompt: String, hasPriorCards: Boolean): Boolean =
    hasPriorCards && (isPlantRelatedPromptText(prompt) || isPlantFollowUpPromptText(prompt))

internal fun shouldAutoInvokePlantToolForInput(
    prompt: String,
    imageAttachments: List<LocalImageAttachment>,
): Boolean {
    if (isPlantRelatedPromptText(prompt) || isPlantFollowUpPromptText(prompt)) {
        return imageAttachments.isNotEmpty()
    }
    return imageAttachments.any(::attachmentSuggestsPlant)
}

internal fun isPlantRelatedPromptText(prompt: String): Boolean {
    val normalized = prompt.lowercase().trim()
    if (normalized.isBlank()) return false
    return plantKeywords.any { containsKeyword(normalized, it) } ||
        safetyKeywords.any { containsKeyword(normalized, it) }
}

internal fun isPlantFollowUpPromptText(prompt: String): Boolean {
    val normalized = prompt.lowercase().trim()
    if (normalized.isBlank()) return false
    return followUpKeywords.any { containsKeyword(normalized, it) }
}

private fun containsKeyword(normalizedPrompt: String, keyword: String): Boolean =
    if (' ' in keyword) {
        normalizedPrompt.contains(keyword)
    } else {
        Regex("""\b${Regex.escape(keyword)}\b""").containsMatchIn(normalizedPrompt)
    }

internal fun attachmentSuggestsPlant(attachment: LocalImageAttachment): Boolean {
    val normalized = buildString {
        append(attachment.name)
        append('\n')
        append(attachment.contextSummary)
    }.lowercase()
    return plantKeywords.any { containsKeyword(normalized, it) } ||
        plantVisionKeywords.any { containsKeyword(normalized, it) }
}

private val plantKeywords = setOf(
    "plant",
    "flower",
    "leaf",
    "weed",
    "botany",
    "tree",
    "bush",
    "shrub",
    "herb",
    "flora",
    "vine",
    "fern",
    "moss",
    "petal",
    "stem",
    "branch",
    "bloom",
    "species",
    "what is this",
    "what kind",
    "identify",
    "classification",
)

private val followUpKeywords = setOf(
    "candidate",
    "confidence",
    "most likely",
    "which one",
    "why not",
    "second one",
    "first one",
    "third one",
    "earlier scan",
    "previous scan",
    "prior scan",
    "previous result",
    "earlier result",
    "that scan",
    "this scan",
    "that one",
    "this one",
    "top option",
    "top candidate",
    "id card",
    "scan result",
    "care for it",
    "care for this",
    "take care",
    "watering",
    "water it",
    "sunlight",
    "shade",
    "soil",
    "repot",
    "fertilize",
    "prune",
    "propagate",
    "is it healthy",
    "what is wrong with it",
    "disease",
    "how often",
    "indoor",
    "outdoor",
)

private val safetyKeywords = setOf(
    "edible",
    "eat",
    "touch",
    "safe",
    "toxic",
    "poison",
    "medicinal",
    "pet",
    "dog",
    "cat",
)

private val plantVisionKeywords = setOf(
    "leaf",
    "leaves",
    "stem",
    "petal",
    "flower",
    "flora",
    "botanical",
    "vegetation",
    "foliage",
    "seedling",
)
