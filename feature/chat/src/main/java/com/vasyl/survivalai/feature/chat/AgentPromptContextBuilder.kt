package com.vasyl.survivalai.feature.chat

import com.vasyl.survivalai.core.common.model.ChatMode

internal data class AgentPromptContextInput(
    val moduleLabel: String,
    val mode: ChatMode,
    val personaBlock: String,
    val safetyPolicyBlock: String = "",
    val locationContext: String,
    val visionContext: String,
    val plantContext: String,
    val activeArtifactContext: String = "",
    val vaultContext: String,
    val chatHistory: String,
)

internal data class AgentPromptContextResult(
    val systemSections: List<String>,
)

internal class AgentPromptContextBuilder(
    private val maxSourceCharacters: Int = DEFAULT_SOURCE_CHARACTERS,
    private val maxHistoryCharacters: Int = DEFAULT_HISTORY_CHARACTERS,
) {
    fun build(input: AgentPromptContextInput): AgentPromptContextResult {
        val sections = listOfNotNull(
            compactBlock(input.personaBlock, maxSourceCharacters).takeIf { it.isNotBlank() },
            buildSafetyAndOfflineRules(input).takeIf { it.isNotBlank() },
            compactBlock(input.locationContext, maxSourceCharacters).takeIf { it.isNotBlank() },
            compactBlock(input.visionContext, maxSourceCharacters).takeIf { it.isNotBlank() },
            compactBlock(input.plantContext, maxSourceCharacters).takeIf { it.isNotBlank() },
            compactBlock(input.activeArtifactContext, maxSourceCharacters).takeIf { it.isNotBlank() },
            normalizeNamedBlock("Knowledge Vault Context", input.vaultContext, maxSourceCharacters),
        )
        return AgentPromptContextResult(systemSections = sections)
    }

    private fun buildSafetyAndOfflineRules(input: AgentPromptContextInput): String = buildString {
        appendLine("## Safety And Offline Rules")
        appendLine("Active module: ${input.moduleLabel}")
        appendLine("Active chat mode: ${input.mode.label}")
        appendLine("Routing priority: ${modeRoutingPriority(input.mode)}")
        appendLine("Operate offline-first. Prefer app-provided context, local retrieval, attachments, location state, and tool outputs over unsupported assumptions.")
        appendLine("Do not claim structured context is missing when context blocks are present.")
        appendLine("Use concise, practical guidance, state uncertainty briefly, and suggest practical verification steps when evidence is incomplete.")
        input.safetyPolicyBlock.trim().takeIf { it.isNotBlank() }?.let { policy ->
            appendLine()
            append(policy)
        }
    }.trim()

    private fun normalizeNamedBlock(
        title: String,
        value: String,
        maxCharacters: Int,
    ): String? {
        val normalized = compactBlock(value, maxCharacters)
        if (normalized.isBlank()) return null
        return if (normalized.startsWith("## ")) normalized else "## $title\n$normalized"
    }

    private fun compactBlock(value: String, maxCharacters: Int): String = value
        .lineSequence()
        .map { it.trimEnd() }
        .dropWhile { it.isBlank() }
        .joinToString("\n")
        .trim()
        .let { normalized ->
            if (normalized.length <= maxCharacters) normalized else normalized.take(maxCharacters).trimEnd()
        }

    private companion object {
        const val DEFAULT_SOURCE_CHARACTERS = 1_600
        const val DEFAULT_HISTORY_CHARACTERS = 2_400
    }
}
