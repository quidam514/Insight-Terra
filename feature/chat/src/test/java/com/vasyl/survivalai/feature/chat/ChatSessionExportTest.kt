package com.vasyl.survivalai.feature.chat

import com.vasyl.survivalai.core.common.model.ChatMessageType
import com.vasyl.survivalai.core.common.model.HardwareProfile
import com.vasyl.survivalai.core.common.model.HardwareTier
import com.vasyl.survivalai.core.common.model.PlantCandidate
import com.vasyl.survivalai.core.common.model.PlantConfidenceBand
import com.vasyl.survivalai.core.common.model.PlantIdentificationCardData
import com.vasyl.survivalai.core.common.model.PlantRecognitionSource
import com.vasyl.survivalai.core.common.model.PlantWarningBadge
import com.vasyl.survivalai.core.data.repository.ChatMessage
import com.vasyl.survivalai.core.data.repository.ChatSessionSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatSessionExportTest {
    @Test
    fun `composer submit requires prompt or attachment and a ready model`() {
        assertTrue(
            canSubmitChatMessage(
                isGenerating = false,
                sendBlockedReason = null,
                input = "Find the strongest local waypoint signal in the current map data.",
                attachmentCount = 0,
            ),
        )
        assertTrue(
            canSubmitChatMessage(
                isGenerating = false,
                sendBlockedReason = null,
                input = "",
                attachmentCount = 1,
            ),
        )
        assertFalse(
            canSubmitChatMessage(
                isGenerating = true,
                sendBlockedReason = null,
                input = "Anything",
                attachmentCount = 0,
            ),
        )
        assertFalse(
            canSubmitChatMessage(
                isGenerating = false,
                sendBlockedReason = "Model validation failed.",
                input = "Anything",
                attachmentCount = 0,
            ),
        )
    }

    @Test
    fun `session title is promoted from first prompt line`() {
        assertEquals(
            "Assess shelter options before nightfall",
            buildChatSessionTitleFromPrompt(
                "Assess shelter options before nightfall\n\nUse the western ridgeline if possible.",
            ),
        )
    }

    @Test
    fun `transcript export includes session header and messages`() {
        val export = buildChatTranscriptExport(
            session = ChatSessionSummary(
                id = 14L,
                title = "Assess shelter options",
                createdAt = 1_715_000_000_000L,
                updatedAt = 1_715_000_300_000L,
            ),
            messages = listOf(
                ChatMessage(
                    id = 1L,
                    role = "user",
                    content = "Need a sheltered camp before dark.",
                    messageType = ChatMessageType.Text,
                    timestamp = 1_715_000_050_000L,
                ),
                ChatMessage(
                    id = 2L,
                    role = "assistant",
                    content = "Use the tree line west of your current position.",
                    messageType = ChatMessageType.Text,
                    timestamp = 1_715_000_120_000L,
                ),
            ),
        )

        assertTrue(export.contains("# Assess shelter options"))
        assertTrue(export.contains("- Session ID: 14"))
        assertTrue(export.contains("### User | "))
        assertTrue(export.contains("Need a sheltered camp before dark."))
        assertTrue(export.contains("Use the tree line west of your current position."))
    }

    @Test
    fun `thread item count keeps generating placeholder visible`() {
        val count = calculateChatThreadItemCount(
            ChatUiState(
                activeAgentReady = true,
                isGenerating = true,
            ),
        )

        assertEquals(2, count)
    }

    @Test
    fun `conversation context carries recent turns and plant tool output`() {
        val context = buildChatConversationContext(
            messages = listOf(
                ChatMessage(
                    id = 1L,
                    role = "user",
                    content = "What plant is this?",
                    messageType = ChatMessageType.Text,
                    timestamp = 1L,
                ),
                ChatMessage(
                    id = 2L,
                    role = "tool",
                    content = "Plant identification completed.",
                    messageType = ChatMessageType.PlantIdentificationCard,
                    plantIdentificationCard = PlantIdentificationCardData(
                        scanId = "scan-1",
                        sourceMessageId = 1L,
                        sourceAttachmentId = "img-1",
                        sourceAttachmentName = "rose.png",
                        sourceAttachmentPath = "/tmp/rose.png",
                        imageHash = "hash",
                        requestedPrompt = "what plant is this?",
                        topCandidateName = "Rose",
                        scientificName = "Rosa rubiginosa",
                        confidence = 0.81f,
                        confidenceBand = PlantConfidenceBand.High,
                        topCandidates = listOf(
                            PlantCandidate("rose", "Rose", 0.81f),
                            PlantCandidate("peony", "Peony", 0.11f),
                        ),
                        notes = "Compare the stem thorns and clustered blossoms before relying on the result.",
                        habitatRegion = "",
                        warningBadge = PlantWarningBadge.None,
                        resultSource = PlantRecognitionSource.Fused,
                        genericVisionCaption = "Pink clustered blossoms.",
                        genericVisionObjects = listOf("flower", "leaf"),
                        whyThisResult = "Classifier ranked Rose first.",
                        createdAtEpochMillis = 2L,
                        classifierVersion = "plant-id-v1",
                    ),
                    timestamp = 2L,
                ),
                ChatMessage(
                    id = 3L,
                    role = "assistant",
                    content = "It looks like a rose. Avoid eating it unless you verify the species independently.",
                    messageType = ChatMessageType.Text,
                    timestamp = 3L,
                ),
            ),
            excludedMessageIds = setOf(1L),
        )

        assertTrue(context.contains("## Recent Conversation"))
        assertFalse(context.contains("User: What plant is this?"))
        assertTrue(context.contains("Tool [Insight Plant ID]: Rose (Rosa rubiginosa) | High confidence (81%)"))
        assertTrue(context.contains("Assistant: It looks like a rose."))
    }

    @Test
    fun `conversation-aware prompt keeps history with latest request`() {
        val prompt = buildConversationAwareUserPrompt(
            prompt = "How do I care for it?",
            conversationContext = "## Recent Conversation\nAssistant: It looks like a rose.",
        )

        assertTrue(prompt.contains("## Recent Conversation"))
        assertTrue(prompt.contains("## Latest User Request"))
        assertTrue(prompt.contains("How do I care for it?"))
    }

    @Test
    fun `conversation-aware rag query carries follow-up context`() {
        val query = buildConversationAwareRagQuery(
            prompt = "How much water does it need?",
            conversationContext = "## Recent Conversation\nTool [Insight Plant ID]: Rose (Rosa rubiginosa) | High confidence (81%)",
        )

        assertTrue(query.startsWith("How much water does it need?"))
        assertTrue(query.contains("Recent conversation context"))
        assertTrue(query.contains("Rose (Rosa rubiginosa)"))
    }

    @Test
    fun `chat context budget scales up on higher RAM devices`() {
        val ruggedBudget = deriveChatContextBudget(
            HardwareProfile(
                totalRamGb = 4.0,
                availableRamGb = 2.2,
                freeStorageGb = 8.0,
                cpuCores = 4,
                primaryAbi = "arm64-v8a",
                acceleratorLabel = "CPU",
                tier = HardwareTier.Field,
                supportedModels = emptyList(),
                recommendedChatModel = null,
                recommendedVisionSupportModel = null,
            ),
        )
        val expeditionBudget = deriveChatContextBudget(
            HardwareProfile(
                totalRamGb = 12.0,
                availableRamGb = 9.0,
                freeStorageGb = 32.0,
                cpuCores = 8,
                primaryAbi = "arm64-v8a",
                acceleratorLabel = "NNAPI",
                tier = HardwareTier.Expedition,
                supportedModels = emptyList(),
                recommendedChatModel = null,
                recommendedVisionSupportModel = null,
            ),
        )

        assertTrue(expeditionBudget.maxMessages > ruggedBudget.maxMessages)
        assertTrue(expeditionBudget.maxCharacters > ruggedBudget.maxCharacters)
        assertTrue(expeditionBudget.ragContextCharacters > ruggedBudget.ragContextCharacters)
    }

    @Test
    fun `chat context budget constrains itself for smaller gguf windows`() {
        val defaultBudget = deriveChatContextBudget(hardwareProfile = null)
        val constrainedBudget = deriveChatContextBudget(
            hardwareProfile = null,
            modelContextSize = 2_048L,
        )

        assertTrue(constrainedBudget.maxMessages < defaultBudget.maxMessages)
        assertTrue(constrainedBudget.maxCharacters < defaultBudget.maxCharacters)
        assertTrue(constrainedBudget.ragContextCharacters < defaultBudget.ragContextCharacters)
    }
}
