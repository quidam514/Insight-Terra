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
    fun `default top p is conservative nucleus sampling default`() {
        assertEquals(0.95f, LlmRuntimeSettings().topP)
    }
}
