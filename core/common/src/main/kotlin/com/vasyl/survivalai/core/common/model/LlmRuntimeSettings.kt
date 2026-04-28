package com.vasyl.survivalai.core.common.model

const val defaultLlmTemperature = 0.3f
const val defaultLlmTopP = 0.95f
const val defaultLlmMinP = 0.05f
const val defaultLlmTopK = 40
const val defaultLlmRepetitionPenalty = 1.0f
const val defaultLlmMaxOutputTokens = 512

data class LlmRuntimeSettings(
    val temperature: Float = defaultLlmTemperature,
    val topK: Int = defaultLlmTopK,
    val topP: Float = defaultLlmTopP,
    val minP: Float = defaultLlmMinP,
    val repetitionPenalty: Float = defaultLlmRepetitionPenalty,
    val maxOutputTokens: Int = defaultLlmMaxOutputTokens,
    val contextSizeOverride: Int? = null,
    val threadCount: Int? = null,
    val chatTemplateOverride: String = "",
    val useMmap: Boolean = true,
    val useMlock: Boolean = false,
)

fun LlmRuntimeSettings.normalized(): LlmRuntimeSettings = copy(
    temperature = temperature.coerceIn(0f, 2f),
    topK = topK.coerceIn(1, 512),
    topP = topP.coerceIn(0f, 1f),
    minP = minP.coerceIn(0f, 1f),
    repetitionPenalty = repetitionPenalty.coerceIn(1f, 2f),
    maxOutputTokens = maxOutputTokens.coerceIn(32, 4096),
    contextSizeOverride = contextSizeOverride?.takeIf { it > 0 },
    threadCount = threadCount?.takeIf { it > 0 },
    chatTemplateOverride = chatTemplateOverride.trim(),
)
