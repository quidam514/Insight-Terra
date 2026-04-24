package com.vasyl.survivalai.core.common.model

const val defaultLlmTemperature = 0.3f
const val defaultLlmTopP = 0.95f
const val defaultLlmMinP = 0.05f

data class LlmRuntimeSettings(
    val temperature: Float = defaultLlmTemperature,
    val topP: Float = defaultLlmTopP,
    val minP: Float = defaultLlmMinP,
    val contextSizeOverride: Int? = null,
    val threadCount: Int? = null,
    val chatTemplateOverride: String = "",
    val useMmap: Boolean = true,
    val useMlock: Boolean = false,
)

fun LlmRuntimeSettings.normalized(): LlmRuntimeSettings = copy(
    temperature = temperature.coerceIn(0f, 2f),
    topP = topP.coerceIn(0f, 1f),
    minP = minP.coerceIn(0f, 1f),
    contextSizeOverride = contextSizeOverride?.takeIf { it > 0 },
    threadCount = threadCount?.takeIf { it > 0 },
    chatTemplateOverride = chatTemplateOverride.trim(),
)
