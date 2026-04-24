package com.vasyl.survivalai.core.llm

import javax.inject.Inject
import javax.inject.Singleton

enum class PromptTemplateProfile(val label: String) {
    Embedded("Embedded chat template"),
    Llama3("Llama 3"),
    MistralInstruct("Mistral / Mixtral"),
    Phi3("Phi-3"),
    Qwen2("Qwen2"),
    GenericInstruct("Generic instruct"),
}

data class CompiledPrompt(
    val profile: PromptTemplateProfile,
    val systemPrompt: String,
    val userPrompt: String,
)

@Singleton
class PromptTemplateLayer @Inject constructor(
    private val ggufPromptMetadataReader: GgufPromptMetadataReader,
) {
    fun compile(
        modelPath: String,
        modelFileName: String,
        agentName: String,
        systemSections: List<String>,
        userPrompt: String,
    ): CompiledPrompt {
        val metadata = ggufPromptMetadataReader.read(java.io.File(modelPath))
        val profile = resolveProfile(modelFileName, metadata)
        val normalizedUserPrompt = userPrompt.trim()
            .ifBlank { "Use the provided offline context and respond with practical field guidance." }
        val normalizedSections = systemSections
            .map(String::trim)
            .filter(String::isNotBlank)

        val systemPrompt = buildString {
            append("You are ")
            append(agentName.ifBlank { "the active offline survival assistant" })
            append(".")
            append('\n')
            append("Operate as an offline-first field assistant. Prefer structured app context, retrieved vault context, location state, tool outputs, and attachment evidence over unsupported assumptions.")
            append('\n')
            append("Treat the supplied context blocks as authoritative product state from the current workflow.")
            append('\n')
            append("If a structured context block is present, do not claim that context is missing or that you cannot see the current result.")
            append('\n')
            append("Resolve short follow-up references such as it, this, that, current result, or current image against the active artifact when one is provided.")
            append('\n')
            append("If confidence is limited, give the best grounded answer available, explain the uncertainty briefly, and suggest the most useful next verification step instead of refusing.")
            append('\n')
            append("Prompt profile: ")
            append(profile.label)
            metadata?.architecture?.takeIf { it.isNotBlank() }?.let {
                append('\n')
                append("GGUF architecture: ")
                append(it)
            }
            metadata?.tokenizerModel?.takeIf { it.isNotBlank() }?.let {
                append('\n')
                append("Tokenizer model: ")
                append(it)
            }

            if (normalizedSections.isNotEmpty()) {
                normalizedSections.forEachIndexed { index, section ->
                    append('\n')
                    append('\n')
                    append("Context block ")
                    append(index + 1)
                    append(':')
                    append('\n')
                    append(section)
                }
            }
        }

        return CompiledPrompt(
            profile = profile,
            systemPrompt = systemPrompt,
            userPrompt = normalizedUserPrompt,
        )
    }

    fun resolveProfile(
        modelFileName: String,
        metadata: GgufPromptMetadata?,
    ): PromptTemplateProfile {
        if (!metadata?.chatTemplate.isNullOrBlank()) {
            return PromptTemplateProfile.Embedded
        }

        val normalized = buildString {
            append(modelFileName.lowercase())
            metadata?.architecture?.let {
                append(' ')
                append(it.lowercase())
            }
            metadata?.modelName?.let {
                append(' ')
                append(it.lowercase())
            }
            metadata?.tokenizerModel?.let {
                append(' ')
                append(it.lowercase())
            }
        }
        return when {
            normalized.contains("llama-3") || normalized.contains("llama3") -> PromptTemplateProfile.Llama3
            normalized.contains("mistral") || normalized.contains("mixtral") -> PromptTemplateProfile.MistralInstruct
            normalized.contains("phi-3") || normalized.contains("phi3") -> PromptTemplateProfile.Phi3
            normalized.contains("qwen2") || normalized.contains("qwen") -> PromptTemplateProfile.Qwen2
            normalized.endsWith(".gguf") -> PromptTemplateProfile.Embedded
            else -> PromptTemplateProfile.GenericInstruct
        }
    }
}
