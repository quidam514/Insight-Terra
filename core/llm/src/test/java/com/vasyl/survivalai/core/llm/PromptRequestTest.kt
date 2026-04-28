package com.vasyl.survivalai.core.llm

import com.vasyl.survivalai.core.common.model.LlmRuntimeSettings
import org.junit.Assert.assertEquals
import org.junit.Test

class PromptRequestTest {
    @Test
    fun `default max tokens follows runtime settings`() {
        val request = PromptRequest(
            modelPath = "/models/field.gguf",
            prompt = "Hello",
            systemPrompt = "You are local.",
            runtimeSettings = LlmRuntimeSettings(maxOutputTokens = 768),
        )

        assertEquals(768, request.maxTokens)
    }
}
