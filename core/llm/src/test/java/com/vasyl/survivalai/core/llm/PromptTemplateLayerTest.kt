package com.vasyl.survivalai.core.llm

import org.junit.Assert.assertTrue
import org.junit.Test

class PromptTemplateLayerTest {
    private val promptTemplateLayer = PromptTemplateLayer(GgufPromptMetadataReader())

    @Test
    fun `compile includes structured context and follow up grounding instructions`() {
        val compiled = promptTemplateLayer.compile(
            modelPath = "/tmp/missing.gguf",
            modelFileName = "qwen2.gguf",
            agentName = "Insight Terra",
            systemSections = listOf("## Active Artifact\nType: Plant analysis result"),
            userPrompt = "tell me more",
        )

        assertTrue(compiled.systemPrompt.contains("Treat the supplied context blocks as authoritative product state"))
        assertTrue(compiled.systemPrompt.contains("do not claim that context is missing"))
        assertTrue(compiled.systemPrompt.contains("Resolve short follow-up references"))
        assertTrue(compiled.systemPrompt.contains("If confidence is limited"))
    }
}
