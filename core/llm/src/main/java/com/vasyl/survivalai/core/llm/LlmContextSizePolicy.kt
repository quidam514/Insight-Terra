package com.vasyl.survivalai.core.llm

internal object LlmContextSizePolicy {
    private const val DEFAULT_CONTEXT_SIZE = 4096
    private const val MIN_CONTEXT_SIZE = 1024
    private const val MAX_CONTEXT_SIZE = 32768

    fun resolve(
        override: Int?,
        metadataContextSize: Long?,
    ): Int = override
        ?.coerceIn(MIN_CONTEXT_SIZE, MAX_CONTEXT_SIZE)
        ?: metadataContextSize
            ?.coerceIn(MIN_CONTEXT_SIZE.toLong(), DEFAULT_CONTEXT_SIZE.toLong())
            ?.toInt()
        ?: DEFAULT_CONTEXT_SIZE
}
