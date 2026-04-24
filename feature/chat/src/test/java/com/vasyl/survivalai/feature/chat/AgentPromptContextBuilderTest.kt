package com.vasyl.survivalai.feature.chat

import com.vasyl.survivalai.core.common.model.ChatMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentPromptContextBuilderTest {
    @Test
    fun `system sections are emitted in required deterministic order without chat history`() {
        val result = AgentPromptContextBuilder().build(
            AgentPromptContextInput(
                moduleLabel = "Agent",
                mode = ChatMode.Auto,
                personaBlock = "Agent name: Terra",
                locationContext = "## Location Context\nCurrent fix available.",
                visionContext = "## Active Attachments\nOn-device vision: Ridge trail.",
                plantContext = "## Plant Analysis Context\nPrimary Candidate: Rose",
                vaultContext = "## Knowledge Vault Context\nTrail guide",
                chatHistory = "## Recent Conversation\nUser: where am I?",
            ),
        )

        val joined = result.systemSections.joinToString("\n---\n")
        assertOrdered(
            joined,
            "Agent name: Terra",
            "## Safety And Offline Rules",
            "## Location Context",
            "## Active Attachments",
            "## Plant Analysis Context",
            "## Knowledge Vault Context",
        )
        assertFalse(joined.contains("## Recent Conversation"))
    }

    @Test
    fun `missing context sources are omitted instead of faked`() {
        val result = AgentPromptContextBuilder().build(
            AgentPromptContextInput(
                moduleLabel = "Agent",
                mode = ChatMode.Auto,
                personaBlock = "Agent name: Terra",
                locationContext = "",
                visionContext = "",
                plantContext = "",
                vaultContext = "",
                chatHistory = "",
            ),
        )

        val joined = result.systemSections.joinToString("\n")
        assertTrue(joined.contains("Agent name: Terra"))
        assertTrue(joined.contains("## Safety And Offline Rules"))
        assertFalse(joined.contains("Current fix unavailable"))
        assertFalse(joined.contains("No vision"))
        assertFalse(joined.contains("No plant"))
        assertFalse(joined.contains("No vault"))
    }

    @Test
    fun `chat history is not emitted as system context`() {
        val longHistory = buildString {
            appendLine("## Recent Conversation")
            repeat(60) { index -> appendLine("User $index: repeated survival planning note") }
        }

        val result = AgentPromptContextBuilder(maxHistoryCharacters = 120).build(
            AgentPromptContextInput(
                moduleLabel = "Agent",
                mode = ChatMode.Auto,
                personaBlock = "Agent name: Terra",
                locationContext = "## Location Context\nCurrent fix available.",
                visionContext = "",
                plantContext = "",
                vaultContext = "",
                chatHistory = longHistory,
            ),
        )

        val joined = result.systemSections.joinToString("\n")
        assertTrue(joined.contains("Agent name: Terra"))
        assertTrue(joined.contains("## Safety And Offline Rules"))
        assertTrue(joined.contains("## Location Context"))
        assertFalse(joined.contains("## Recent Conversation"))
    }

    private fun assertOrdered(value: String, vararg markers: String) {
        val positions = markers.map { marker -> value.indexOf(marker) }
        assertTrue("Every marker should be present: $positions", positions.all { it >= 0 })
        assertEquals(positions.sorted(), positions)
    }
}
