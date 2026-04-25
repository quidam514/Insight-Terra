package com.vasyl.survivalai.core.llm

import org.junit.Assert.assertEquals
import org.junit.Test

class LlmContextSizePolicyTest {
    @Test
    fun `metadata context is capped to field-safe default when no override is set`() {
        val contextSize = LlmContextSizePolicy.resolve(
            override = null,
            metadataContextSize = 32_768L,
        )

        assertEquals(4_096, contextSize)
    }

    @Test
    fun `explicit context override can raise context above metadata safety cap`() {
        val contextSize = LlmContextSizePolicy.resolve(
            override = 8_192,
            metadataContextSize = 32_768L,
        )

        assertEquals(8_192, contextSize)
    }
}
