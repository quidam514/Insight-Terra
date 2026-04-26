package com.vasyl.survivalai.feature.chat

import com.vasyl.survivalai.core.common.model.ChatMode
import com.vasyl.survivalai.core.common.model.DraftChatAttachment
import com.vasyl.survivalai.core.common.model.PlantConfidenceBand
import com.vasyl.survivalai.core.common.model.PlantIdentificationCardData
import com.vasyl.survivalai.core.data.repository.ChatMessage
import com.vasyl.survivalai.feature.chat.plant.isPlantFollowUpPromptText
import com.vasyl.survivalai.feature.chat.plant.isPlantRelatedPromptText

internal data class ChatContextEnvelope(
    val moduleLabel: String,
    val mode: ChatMode,
    val latestUserPrompt: String,
    val conversationContext: String,
    val activeArtifact: ChatActiveArtifact?,
    val attachmentContext: String,
    val plantContext: String,
    val locationContext: String,
    val vaultContext: String,
)

internal data class ChatActiveArtifact(
    val kindLabel: String,
    val title: String,
    val summary: String,
    val confidenceLabel: String = "",
    val referenceHint: String = "",
    val searchHint: String = "",
    val confidenceBand: PlantConfidenceBand? = null,
)

internal fun resolveChatActiveArtifact(
    prompt: String,
    attachments: List<ChatAttachmentUi>,
    messages: List<ChatMessage>,
): ChatActiveArtifact? {
    val latestPlantCard = messages.asReversed()
        .mapNotNull { it.plantIdentificationCard }
        .firstOrNull()
    val latestImageAttachment = attachments.lastOrNull { it.typeLabel == "Image" }
    val latestAttachmentContext = latestImageAttachment
        ?.let(::buildImageAttachmentArtifact)
        ?: attachments.lastOrNull()?.let(::buildGenericAttachmentArtifact)

    if (latestPlantCard != null && shouldBindPromptToCurrentArtifact(prompt, attachments)) {
        return buildPlantArtifact(latestPlantCard)
    }
    if (latestAttachmentContext != null) {
        return latestAttachmentContext
    }
    if (latestPlantCard != null && isLikelyArtifactFollowUpPrompt(prompt)) {
        return buildPlantArtifact(latestPlantCard)
    }
    return extractPriorAttachmentArtifact(messages)
        ?.takeIf { isLikelyArtifactFollowUpPrompt(prompt) }
}

internal fun buildChatContextEnvelope(
    moduleLabel: String,
    mode: ChatMode,
    prompt: String,
    conversationContext: String,
    activeArtifact: ChatActiveArtifact?,
    attachments: List<ChatAttachmentUi>,
    plantContext: String,
    locationContext: String,
    vaultContext: String,
): ChatContextEnvelope = ChatContextEnvelope(
    moduleLabel = moduleLabel,
    mode = mode,
    latestUserPrompt = prompt.trim(),
    conversationContext = conversationContext.trim(),
    activeArtifact = activeArtifact,
    attachmentContext = buildAttachmentContextBlock(attachments),
    plantContext = plantContext.trim(),
    locationContext = locationContext.trim(),
    vaultContext = vaultContext.trim(),
)

internal fun buildChatSystemSections(
    envelope: ChatContextEnvelope,
    activeAgentPromptBlock: String,
): List<String> = AgentPromptContextBuilder().build(
    AgentPromptContextInput(
        moduleLabel = envelope.moduleLabel,
        mode = envelope.mode,
        personaBlock = activeAgentPromptBlock,
        safetyPolicyBlock = listOfNotNull(
            buildWorkflowContextBlock(envelope),
            buildGroundedReasoningBlock(envelope),
            buildResponsePolicyBlock(envelope),
        ).joinToString("\n\n"),
        locationContext = normalizeNamedContextBlock("Location Context", envelope.locationContext).orEmpty(),
        visionContext = envelope.attachmentContext,
        plantContext = envelope.plantContext,
        activeArtifactContext = envelope.activeArtifact?.let(::buildActiveArtifactBlock).orEmpty(),
        vaultContext = envelope.vaultContext,
        chatHistory = "",
    ),
).systemSections

internal fun buildArtifactAwarePromptDirective(activeArtifact: ChatActiveArtifact?): String =
    activeArtifact?.let { artifact ->
        buildString {
            appendLine("## Active Referent")
            appendLine("Resolve pronouns such as it, this, that, these, or the current result against the active artifact below unless the user clearly switches topics.")
            appendLine("Artifact: ${artifact.kindLabel} - ${artifact.title}")
            artifact.referenceHint.takeIf { it.isNotBlank() }?.let { appendLine("Reference Hint: $it") }
            artifact.confidenceLabel.takeIf { it.isNotBlank() }?.let { appendLine("Confidence: $it") }
        }.trim()
    }.orEmpty()

internal fun activeArtifactSearchHint(activeArtifact: ChatActiveArtifact?): String =
    activeArtifact?.searchHint.orEmpty()

internal fun isLikelyArtifactFollowUpPrompt(prompt: String): Boolean {
    val normalized = prompt.lowercase().trim()
    if (normalized.isBlank()) return false
    if (isPlantFollowUpPromptText(normalized) || isPlantRelatedPromptText(normalized)) return true
    if (normalized == "more" || normalized == "details" || normalized == "more details") return true
    if (artifactFollowUpKeywords.any { containsLooseKeyword(normalized, it) }) return true
    return normalized.wordCount() <= MAX_ARTIFACT_FOLLOW_UP_WORDS &&
        artifactFollowUpPronouns.any { containsLooseKeyword(normalized, it) }
}

private fun shouldBindPromptToCurrentArtifact(
    prompt: String,
    attachments: List<ChatAttachmentUi>,
): Boolean {
    if (attachments.isNotEmpty()) return true
    val normalizedPrompt = prompt.trim()
    if (normalizedPrompt.isBlank()) return true
    return isLikelyArtifactFollowUpPrompt(normalizedPrompt)
}

private fun buildWorkflowContextBlock(envelope: ChatContextEnvelope): String = buildString {
    appendLine("## Workflow Context")
    appendLine("Active module: ${envelope.moduleLabel}")
    appendLine("Active chat mode: ${envelope.mode.label}")
    appendLine("Routing priority: ${modeRoutingPriority(envelope.mode)}")
    appendLine("Instruction: Prefer grounded app context from the active artifact, retrieval results, location state, and attachments before falling back to general guidance.")
    if (envelope.activeArtifact != null) {
        appendLine("Current referent: ${envelope.activeArtifact.kindLabel} - ${envelope.activeArtifact.title}")
    }
}.trim()

private fun buildActiveArtifactBlock(artifact: ChatActiveArtifact): String = buildString {
    appendLine("## Active Artifact")
    appendLine("Type: ${artifact.kindLabel}")
    appendLine("Title: ${artifact.title}")
    artifact.confidenceLabel.takeIf { it.isNotBlank() }?.let { appendLine("Confidence: $it") }
    appendLine("Summary: ${artifact.summary}")
    artifact.referenceHint.takeIf { it.isNotBlank() }?.let { appendLine("Follow-up Rule: $it") }
}.trim()

private fun buildAttachmentContextBlock(attachments: List<ChatAttachmentUi>): String {
    if (attachments.isEmpty()) return ""
    return buildString {
        appendLine("## Active Attachments")
        attachments.forEach { attachment ->
            append("- ")
            append(attachment.name)
            append(" (").append(attachment.typeLabel).append(")")
            appendLine()
            appendAttachmentDetails(attachment)
        }
    }.trim()
}

private fun StringBuilder.appendAttachmentDetails(attachment: ChatAttachmentUi) {
    attachment.promptSummary.takeIf { it.isNotBlank() }?.let { summary ->
        append("  Summary: ")
        appendLine(summary)
    }
    if (attachment.typeLabel == "Image") {
        attachment.visionAnalysis?.caption?.takeIf { it.isNotBlank() }?.let { caption ->
            append("  On-device vision: ")
            appendLine(caption)
        }
        attachment.visionAnalysis?.objects?.takeIf { it.isNotEmpty() }?.let { objects ->
            append("  Visual tags: ")
            appendLine(objects.joinToString())
        }
        attachment.visionAnalysis?.extractedText?.takeIf { it.isNotBlank() }?.let { extractedText ->
            append("  Extracted text: ")
            appendLine(extractedText.replace(Regex("\\s+"), " ").take(220))
        }
    }
    if (shouldPreserveStructuredAttachmentContext(attachment.typeLabel)) {
        structuredContextSummary(attachment.contextSummary)
            .takeIf { it.isNotBlank() && it != attachment.promptSummary }
            ?.let { context ->
                appendLine("  Context:")
                context.lineSequence().forEach { line ->
                    append("  ")
                    appendLine(line)
                }
            }
    } else {
        val compactContext = compactContextSummary(attachment.contextSummary)
            .takeIf { it.isNotBlank() && it != attachment.promptSummary }
        compactContext?.let { context ->
            append("  Context: ")
            appendLine(context)
        }
    }
}

private fun buildResponsePolicyBlock(envelope: ChatContextEnvelope): String = buildString {
    appendLine("## Response Policy")
    appendLine("Do not claim that context is missing when structured context blocks are present.")
    appendLine("Use the active artifact and workflow context as the default referent for short follow-up questions.")
    if (envelope.activeArtifact?.confidenceBand == PlantConfidenceBand.Low) {
        appendLine("Low-confidence classifier policy: provide the best candidate, explain the uncertainty, mention the observed cues that support it, and suggest the most useful verification step.")
    } else {
        appendLine("If context is partial, answer with the grounded details that are available and name the missing piece briefly without refusing.")
    }
    appendLine("Keep answers concise, direct, and aligned with offline field assistance.")
}.trim()

private fun buildGroundedReasoningBlock(envelope: ChatContextEnvelope): String = buildString {
    appendLine("## Grounded Reasoning")
    appendLine("Resolve the current referent before answering. Use the active artifact first when present, then current attachments, then recent conversation.")
    appendLine("Evidence order: active artifact, plant analysis, attachment context, location context, and vault context outrank general background knowledge.")
    appendLine("When multiple grounded sources agree, synthesize them into one answer instead of listing them separately.")
    appendLine("When grounded sources conflict, say which source is stronger for this request and why.")
    appendLine("Carry forward established facts and prior conclusions unless the user clearly corrects or switches topics.")
    if (envelope.activeArtifact != null) {
        appendLine("Current reasoning anchor: ${envelope.activeArtifact.kindLabel} - ${envelope.activeArtifact.title}")
    }
}.trim()

private fun buildPlantArtifact(card: PlantIdentificationCardData): ChatActiveArtifact {
    val alternatives = card.topCandidates.drop(1).take(2)
        .joinToString { "${it.displayName} ${(it.confidence * 100f).toInt()}%" }
    val summary = buildString {
        append(card.topCandidateName.ifBlank { "Unknown plant" })
        card.scientificName.takeIf { it.isNotBlank() }?.let { scientificName ->
            append(" (").append(scientificName).append(')')
        }
        append(". ")
        card.genericVisionCaption.takeIf { it.isNotBlank() }?.let {
            append("Visible cues: ").append(it).append(". ")
        }
        if (alternatives.isNotBlank()) {
            append("Top alternatives: ").append(alternatives).append(". ")
        }
        card.notes.takeIf { it.isNotBlank() }?.let {
            append("Guidance: ").append(it.replace(Regex("\\s+"), " ").take(220))
        }
    }.trim()
    return ChatActiveArtifact(
        kindLabel = "Plant analysis result",
        title = card.topCandidateName.ifBlank { "Unknown plant" },
        summary = summary,
        confidenceLabel = "${card.confidenceBand.label} (${(card.confidence * 100f).toInt()}%)",
        referenceHint = "Questions like what is this, can I eat it, is it dangerous, how do I care for it, or tell me more refer to this plant result unless the user explicitly switches topics.",
        searchHint = buildString {
            append(card.topCandidateName)
            card.scientificName.takeIf { it.isNotBlank() }?.let { append(' ').append(it) }
            if (alternatives.isNotBlank()) {
                append(" alternatives ").append(alternatives)
            }
        }.trim(),
        confidenceBand = card.confidenceBand,
    )
}

private fun buildImageAttachmentArtifact(attachment: ChatAttachmentUi): ChatActiveArtifact {
    val summary = buildString {
        attachment.visionAnalysis?.caption?.takeIf { it.isNotBlank() }?.let { caption ->
            append("On-device vision: ").append(caption).append(". ")
        }
        attachment.visionAnalysis?.objects?.takeIf { it.isNotEmpty() }?.let { objects ->
            append("Visual tags: ").append(objects.joinToString()).append(". ")
        }
        attachment.promptSummary.takeIf { it.isNotBlank() }?.let { promptSummary ->
            append("Attachment summary: ").append(promptSummary).append(". ")
        }
        if (isBlank()) {
            append(compactContextSummary(attachment.contextSummary))
        }
    }.trim()
    val searchHint = buildString {
        append(attachment.name)
        attachment.visionAnalysis?.caption?.takeIf { it.isNotBlank() }?.let { append(' ').append(it) }
        attachment.visionAnalysis?.objects?.takeIf { it.isNotEmpty() }?.let { objects ->
            append(" tags ").append(objects.joinToString(" "))
        }
    }.trim()
    return ChatActiveArtifact(
        kindLabel = "Image attachment",
        title = attachment.name,
        summary = summary,
        referenceHint = "Short follow-up questions about this, it, or the current image should resolve to this attachment until the user switches topics.",
        searchHint = searchHint,
    )
}

private fun buildGenericAttachmentArtifact(attachment: ChatAttachmentUi): ChatActiveArtifact = ChatActiveArtifact(
    kindLabel = "${attachment.typeLabel} attachment",
    title = attachment.name,
    summary = attachment.promptSummary.ifBlank { compactContextSummary(attachment.contextSummary) },
    referenceHint = "Use this attachment as the current referent for short follow-up questions unless the user explicitly switches topics.",
    searchHint = attachment.promptSummary.ifBlank { attachment.name },
)

private fun extractPriorAttachmentArtifact(messages: List<ChatMessage>): ChatActiveArtifact? {
    val priorStructuredAttachment = messages.asReversed()
        .firstOrNull { it.role == "user" && it.draftAttachments.isNotEmpty() }
        ?.draftAttachments
        ?.lastOrNull()
    if (priorStructuredAttachment != null) {
        return buildPriorAttachmentArtifact(priorStructuredAttachment)
    }

    val priorUserMessage = messages.asReversed()
        .firstOrNull { it.role == "user" && it.content.contains("Attachments:") }
        ?: return null
    val attachmentLines = priorUserMessage.content
        .substringAfter("Attachments:", missingDelimiterValue = "")
        .lineSequence()
        .map(String::trim)
        .filter(String::isNotBlank)
        .toList()
    if (attachmentLines.isEmpty()) return null
    return ChatActiveArtifact(
        kindLabel = "Prior attachment context",
        title = attachmentLines.first().removePrefix("- ").substringBefore(" ("),
        summary = attachmentLines.joinToString(" ").take(320),
        referenceHint = "The latest uploaded attachment remains the default referent for short follow-up questions.",
        searchHint = attachmentLines.joinToString(" "),
    )
}

private fun buildPriorAttachmentArtifact(attachment: DraftChatAttachment): ChatActiveArtifact = ChatActiveArtifact(
    kindLabel = "Prior ${attachment.typeLabel.lowercase()} attachment",
    title = attachment.name,
    summary = buildString {
        attachment.visionAnalysis?.caption?.takeIf { it.isNotBlank() }?.let { caption ->
            append("On-device vision: ").append(caption).append(". ")
        }
        attachment.visionAnalysis?.objects?.takeIf { it.isNotEmpty() }?.let { objects ->
            append("Visual tags: ").append(objects.joinToString()).append(". ")
        }
        attachment.promptSummary.takeIf { it.isNotBlank() }?.let { promptSummary ->
            append("Attachment summary: ").append(promptSummary).append(". ")
        }
        if (isBlank()) {
            append(compactContextSummary(attachment.contextSummary))
        }
    }.trim(),
    referenceHint = "The latest uploaded attachment remains the default referent for short follow-up questions.",
    searchHint = buildString {
        append(attachment.name)
        attachment.visionAnalysis?.caption?.takeIf { it.isNotBlank() }?.let { append(' ').append(it) }
        attachment.visionAnalysis?.objects?.takeIf { it.isNotEmpty() }?.let { objects ->
            append(" tags ").append(objects.joinToString(" "))
        }
        attachment.promptSummary.takeIf { it.isNotBlank() }?.let { append(' ').append(it) }
    }.trim(),
)

private fun normalizeNamedContextBlock(title: String, content: String): String? {
    val normalized = content.trim()
    if (normalized.isBlank()) return null
    if (normalized.startsWith("## ")) return normalized
    return buildString {
        appendLine("## $title")
        append(normalized)
    }.trim()
}

internal fun modeRoutingPriority(mode: ChatMode): String = when (mode) {
    ChatMode.Standard -> "Use the most grounded available context, with active artifacts first."
    ChatMode.MyFiles -> "Prioritize attached files, uploaded documents, and vault excerpts."
    ChatMode.Library -> "Prioritize retrieved library or knowledge-vault material before general guidance."
    ChatMode.Location -> "Prioritize current location, navigation state, and map context."
    ChatMode.Hybrid -> "Blend active artifact context with location and retrieved knowledge when both are relevant."
    ChatMode.Auto -> "Choose the strongest grounded source automatically, but keep the active artifact as the default referent for short follow-ups."
}

private fun compactContextSummary(summary: String): String = summary
    .replace(Regex("\\s+"), " ")
    .trim()
    .take(220)

private fun structuredContextSummary(summary: String): String = summary
    .trim()
    .lineSequence()
    .map(String::trim)
    .filter(String::isNotBlank)
    .joinToString("\n")
    .take(2_000)

private fun shouldPreserveStructuredAttachmentContext(typeLabel: String): Boolean =
    typeLabel in setOf("Location", "Navigation Brief", "Map Snapshot")

private fun String.wordCount(): Int = split(Regex("\\s+"))
    .count { it.isNotBlank() }

private fun containsLooseKeyword(normalizedPrompt: String, keyword: String): Boolean =
    if (' ' in keyword) {
        normalizedPrompt.contains(keyword)
    } else {
        Regex("""\b${Regex.escape(keyword)}\b""").containsMatchIn(normalizedPrompt)
    }

private const val MAX_ARTIFACT_FOLLOW_UP_WORDS = 10

private val artifactFollowUpPronouns = setOf(
    "it",
    "this",
    "that",
    "these",
    "those",
)

private val artifactFollowUpKeywords = setOf(
    "what is this",
    "what is it",
    "what does this mean",
    "what does it mean",
    "tell me more",
    "more details",
    "give more details",
    "explain more",
    "next steps",
    "what should i do",
    "should i worry",
    "is it safe",
    "is it dangerous",
    "can i eat it",
    "is this edible",
    "how do i use it",
    "how do i care for it",
    "what should i look for",
    "what would confirm it",
)
