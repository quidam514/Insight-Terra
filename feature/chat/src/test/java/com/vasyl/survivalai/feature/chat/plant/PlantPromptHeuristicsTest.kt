package com.vasyl.survivalai.feature.chat.plant

import com.vasyl.survivalai.core.common.model.LocalImageAttachment
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlantPromptHeuristicsTest {
    @Test
    fun `plant prompts trigger plant memory reuse`() {
        assertTrue(shouldInjectPlantMemory("what plant is this?", hasPriorCards = true))
        assertTrue(shouldInjectPlantMemory("is it edible?", hasPriorCards = true))
    }

    @Test
    fun `follow-up comparison prompts trigger plant memory reuse`() {
        assertTrue(shouldInjectPlantMemory("why not the second one?", hasPriorCards = true))
        assertTrue(shouldInjectPlantMemory("which candidate is most likely?", hasPriorCards = true))
        assertTrue(shouldInjectPlantMemory("how confident was the previous scan?", hasPriorCards = true))
        assertTrue(shouldInjectPlantMemory("how do I care for it?", hasPriorCards = true))
        assertTrue(shouldInjectPlantMemory("how often should I water it?", hasPriorCards = true))
    }

    @Test
    fun `unrelated prompts do not inject plant memory`() {
        assertFalse(shouldInjectPlantMemory("summarize the weather report", hasPriorCards = true))
        assertFalse(shouldInjectPlantMemory("why not the second one?", hasPriorCards = false))
    }

    @Test
    fun `image attachment analysis can trigger plant routing without a plant prompt`() {
        val attachment = LocalImageAttachment(
            id = "image-1",
            name = "IMG_2048.jpg",
            localPath = "/tmp/IMG_2048.jpg",
            contextSummary = """
                Image attachment: IMG_2048.jpg
                Vision support model summary: Likely a flowering plant with broad green leaves.
                Detected objects: plant, leaf, flower
            """.trimIndent(),
        )

        assertTrue(
            shouldAutoInvokePlantToolForInput(
                prompt = "what am I looking at?",
                imageAttachments = listOf(attachment),
            ),
        )
    }

    @Test
    fun `non-plant image attachments do not route into plant identification`() {
        val attachment = LocalImageAttachment(
            id = "image-2",
            name = "trailhead.jpg",
            localPath = "/tmp/trailhead.jpg",
            contextSummary = """
                Image attachment: trailhead.jpg
                Vision support model summary: A backpack beside a trail marker in rocky terrain.
                Detected objects: pack, terrain, marker
            """.trimIndent(),
        )

        assertFalse(
            shouldAutoInvokePlantToolForInput(
                prompt = "describe this picture",
                imageAttachments = listOf(attachment),
            ),
        )
    }
}
