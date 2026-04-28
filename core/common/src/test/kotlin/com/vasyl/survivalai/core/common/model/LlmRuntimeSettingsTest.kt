package com.vasyl.survivalai.core.common.model

import org.junit.Assert.assertEquals
import org.junit.Test

class LlmRuntimeSettingsTest {
    @Test
    fun `normalized clamps top p into sampler range`() {
        assertEquals(1f, LlmRuntimeSettings(topP = 1.4f).normalized().topP)
        assertEquals(0f, LlmRuntimeSettings(topP = -0.2f).normalized().topP)
    }

    @Test
    fun `normalized clamps donor inspired sampler controls into runtime ranges`() {
        val normalized = LlmRuntimeSettings(
            topK = 0,
            repetitionPenalty = 2.5f,
            maxOutputTokens = 8,
        ).normalized()

        assertEquals(1, normalized.topK)
        assertEquals(2f, normalized.repetitionPenalty)
        assertEquals(32, normalized.maxOutputTokens)
    }

    @Test
    fun `default top p is conservative nucleus sampling default`() {
        assertEquals(0.95f, LlmRuntimeSettings().topP)
    }

    @Test
    fun `default output limit follows local chat runtime default`() {
        assertEquals(512, LlmRuntimeSettings().maxOutputTokens)
    }
}
