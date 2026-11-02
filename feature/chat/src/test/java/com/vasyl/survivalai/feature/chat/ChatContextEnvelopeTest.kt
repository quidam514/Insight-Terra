package com.vasyl.survivalai.feature.chat

import com.vasyl.survivalai.core.common.model.ChatMode
import com.vasyl.survivalai.core.common.model.ChatMessageType
import com.vasyl.survivalai.core.common.model.DraftChatAttachment
import com.vasyl.survivalai.core.common.model.PlantCandidate
import com.vasyl.survivalai.core.common.model.PlantConfidenceBand
import com.vasyl.survivalai.core.common.model.PlantIdentificationCardData
import com.vasyl.survivalai.core.common.model.PlantRecognitionSource
import com.vasyl.survivalai.core.common.model.PlantWarningBadge
import com.vasyl.survivalai.core.common.model.VisionAnalysis
import com.vasyl.survivalai.core.data.repository.ChatMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatContextEnvelopeTest {
    @Test
    fun `active artifact resolves to latest plant result for short follow up`() {
        val artifact = resolveChatActiveArtifact(
            prompt = "can I eat it?",
            attachments = emptyList(),
            messages = listOf(
                ChatMessage(
                    id = 1L,
                    role = "tool",
                    content = "Plant identification completed.",
                    messageType = ChatMessageType.PlantIdentificationCard,
                    plantIdentificationCard = roseCard(),
                    timestamp = 1L,
                ),
            ),
        )

        requireNotNull(artifact)
        assertEquals("Plant analysis result", artifact.kindLabel)
        assertTrue(artifact.summary.contains("Rose"))
        assertTrue(artifact.referenceHint.contains("can I eat it"))
    }

    @Test
    fun `artifact aware prompt exposes active referent for short follow up`() {
        val envelope = buildChatContextEnvelope(
            moduleLabel = "Agent",
            mode = ChatMode.Auto,
            prompt = "tell me more",
            conversationContext = "",
            activeArtifact = resolveChatActiveArtifact(
                prompt = "tell me more",
                attachments = emptyList(),
                messages = listOf(
                    ChatMessage(
                        id = 1L,
                        role = "tool",
                        content = "Plant identification completed.",
                        messageType = ChatMessageType.PlantIdentificationCard,
                        plantIdentificationCard = roseCard(),
                        timestamp = 1L,
                    ),
                ),
            ),
            attachments = emptyList(),
            plantContext = "## Plant Analysis Context\nPrimary Candidate: Rose",
            locationContext = "",
            vaultContext = "",
        )

        val prompt = buildConversationAwareUserPrompt(
            prompt = "tell me more",
            conversationContext = "",
            contextEnvelope = envelope,
        )

        assertTrue(prompt.contains("## Active Referent"))
        assertTrue(prompt.contains("Artifact: Plant analysis result - Rose"))
        assertTrue(prompt.contains("## Latest User Request"))
    }

    @Test
    fun `system sections enforce grounded low confidence response policy`() {
        val lowConfidenceCard = roseCard(
            confidence = 0.31f,
            confidenceBand = PlantConfidenceBand.Low,
            warningBadge = PlantWarningBadge.LowConfidence,
        )
        val envelope = buildChatContextEnvelope(
            moduleLabel = "Agent",
            mode = ChatMode.Auto,
            prompt = "what flower is this?",
            conversationContext = "## Recent Conversation\nUser: what flower is this?",
            activeArtifact = resolveChatActiveArtifact(
                prompt = "what flower is this?",
                attachments = emptyList(),
                messages = listOf(
                    ChatMessage(
                        id = 1L,
                        role = "tool",
                        content = "Plant identification completed.",
                        messageType = ChatMessageType.PlantIdentificationCard,
                        plantIdentificationCard = lowConfidenceCard,
                        timestamp = 1L,
                    ),
                ),
            ),
            attachments = emptyList(),
            plantContext = "## Plant Analysis Context\nConfidence: Low confidence (31%)",
            locationContext = "",
            vaultContext = "Vault source: Wildflower guide",
        )

        val sections = buildChatSystemSections(
            envelope = envelope,
            activeAgentPromptBlock = "Agent block",
        )

        assertTrue(sections.any { it.contains("## Workflow Context") })
        assertTrue(sections.any { it.contains("## Grounded Reasoning") })
        assertTrue(sections.any { it.contains("Low-confidence classifier policy") })
        assertTrue(sections.any { it.contains("## Active Artifact") })
        assertTrue(sections.any { it.contains("Wildflower guide") })
    }

    @Test
    fun `conversation history stays in latest user prompt instead of system sections`() {
        val conversationContext = "## Recent Conversation\nUser: where is camp?\nAssistant: Camp is east."
        val envelope = buildChatContextEnvelope(
            moduleLabel = "Agent",
            mode = ChatMode.Auto,
            prompt = "what should I do next?",
            conversationContext = conversationContext,
            activeArtifact = null,
            attachments = emptyList(),
            plantContext = "",
            locationContext = "## Location Context\nTrail edge",
            vaultContext = "",
        )

        val sections = buildChatSystemSections(
            envelope = envelope,
            activeAgentPromptBlock = "Agent block",
        )
        val userPrompt = buildConversationAwareUserPrompt(
            prompt = "what should I do next?",
            conversationContext = conversationContext,
            contextEnvelope = envelope,
        )

        assertTrue(sections.none { it.contains("## Recent Conversation") })
        assertEquals(1, "## Recent Conversation".toRegex().findAll(userPrompt).count())
        assertTrue(userPrompt.indexOf("## Recent Conversation") < userPrompt.indexOf("## Latest User Request"))
    }

    @Test
    fun `grounded reasoning block defines evidence order and conflict handling`() {
        val envelope = buildChatContextEnvelope(
            moduleLabel = "Agent",
            mode = ChatMode.Hybrid,
            prompt = "is it safe near this trail?",
            conversationContext = "## Recent Conversation\nUser: is it safe near this trail?",
            activeArtifact = ChatActiveArtifact(
                kindLabel = "Plant analysis result",
                title = "Rose",
                summary = "Likely rose with pink clustered blossoms.",
                confidenceLabel = "Low confidence (31%)",
                confidenceBand = PlantConfidenceBand.Low,
            ),
            attachments = emptyList(),
            plantContext = "## Plant Analysis Context\nPrimary Candidate: Rose",
            locationContext = "## Location Context\nTrail edge",
            vaultContext = "## Knowledge Vault Context\nField notes",
        )

        val sections = buildChatSystemSections(
            envelope = envelope,
            activeAgentPromptBlock = "",
        )

        val reasoningBlock = sections.first { it.contains("## Grounded Reasoning") }
        assertTrue(reasoningBlock.contains("Evidence order"))
        assertTrue(reasoningBlock.contains("When grounded sources conflict"))
        assertTrue(reasoningBlock.contains("Current reasoning anchor: Plant analysis result - Rose"))
    }

    @Test
    fun `attachment context includes structured on device vision details for the main model`() {
        val envelope = buildChatContextEnvelope(
            moduleLabel = "Agent",
            mode = ChatMode.Auto,
            prompt = "what is in this image?",
            conversationContext = "",
            activeArtifact = null,
            attachments = listOf(
                ChatAttachmentUi(
                    id = "image-1",
                    name = "rose.png",
                    typeLabel = "Image",
                    contextSummary = "On-device vision summary\nPink clustered blossoms with green serrated foliage.",
                    localPath = "/tmp/rose.png",
                    promptSummary = "Pink clustered blossoms with green serrated foliage.",
                    visionAnalysis = VisionAnalysis(
                        caption = "Pink clustered blossoms with green serrated foliage.",
                        objects = listOf("flower", "leaf"),
                        extractedText = null,
                    ),
                ),
            ),
            plantContext = "",
            locationContext = "",
            vaultContext = "",
        )

        val sections = buildChatSystemSections(
            envelope = envelope,
            activeAgentPromptBlock = "",
        )

        val attachmentSection = sections.first { it.contains("## Active Attachments") }
        assertTrue(attachmentSection.contains("On-device vision: Pink clustered blossoms with green serrated foliage."))
        assertTrue(attachmentSection.contains("Visual tags: flower, leaf"))
    }

    @Test
    fun `map navigation attachment preserves structured details for the main model`() {
        val longPrefix = "Telemetry: " + "x".repeat(240)
        val envelope = buildChatContextEnvelope(
            moduleLabel = "Maps",
            mode = ChatMode.Location,
            prompt = "brief me",
            conversationContext = "",
            activeArtifact = null,
            attachments = listOf(
                ChatAttachmentUi(
                    id = "nav-1",
                    name = "Navigation summary Ridge Camp",
                    typeLabel = "Navigation Summary",
                    contextSummary = """
                        Navigation brief from Maps
                        $longPrefix
                        Target: Ridge Camp @ 49.2827, -123.1207
                        STRUCTURED_ROUTE_MARKER: bearing=312 distanceMeters=1400 stale=false
                    """.trimIndent(),
                    localPath = "",
                    promptSummary = "Ridge Camp route",
                ),
            ),
            plantContext = "",
            locationContext = "",
            vaultContext = "",
        )

        val sections = buildChatSystemSections(
            envelope = envelope,
            activeAgentPromptBlock = "",
        )

        val attachmentSection = sections.first { it.contains("## Active Attachments") }
        assertTrue(attachmentSection.contains("Target: Ridge Camp @ 49.2827, -123.1207"))
        assertTrue(attachmentSection.contains("STRUCTURED_ROUTE_MARKER: bearing=312 distanceMeters=1400 stale=false"))
    }

    @Test
    fun `prior attachment follow up resolves from stored attachment metadata`() {
        val artifact = resolveChatActiveArtifact(
            prompt = "tell me more about it",
            attachments = emptyList(),
            messages = listOf(
                ChatMessage(
                    id = 1L,
                    role = "user",
                    content = """
                        [Attachment-driven prompt]

                        Attachments:
                        - rose.png (Image): Pink clustered blossoms with green serrated foliage.
                    """.trimIndent(),
                    messageType = ChatMessageType.Text,
                    draftAttachments = listOf(
                        DraftChatAttachment(
                            id = "image-1",
                            name = "rose.png",
                            typeLabel = "Image",
                            contextSummary = "On-device vision summary\nPink clustered blossoms with green serrated foliage.",
                            localPath = "/tmp/rose.png",
                            promptSummary = "Pink clustered blossoms with green serrated foliage.",
                            visionAnalysis = VisionAnalysis(
                                caption = "Pink clustered blossoms with green serrated foliage.",
                                objects = listOf("flower", "leaf"),
                                extractedText = null,
                            ),
                        ),
                    ),
                    timestamp = 1L,
                ),
            ),
        )

        requireNotNull(artifact)
        assertEquals("Prior image attachment", artifact.kindLabel)
        assertEquals("rose.png", artifact.title)
        assertTrue(artifact.summary.contains("On-device vision: Pink clustered blossoms"))
        assertTrue(artifact.summary.contains("Visual tags: flower, leaf"))
    }

    @Test
    fun `rag query carries active artifact summary for follow ups`() {
        val query = buildConversationAwareRagQuery(
            prompt = "how much water does it need?",
            conversationContext = "",
            activeArtifactSummary = "Rose Rosa rubiginosa alternatives Peony 28%",
        )

        assertTrue(query.startsWith("how much water does it need?"))
        assertTrue(query.contains("Active artifact context"))
        assertTrue(query.contains("Rosa rubiginosa"))
    }

    private fun roseCard(
        confidence: Float = 0.81f,
        confidenceBand: PlantConfidenceBand = PlantConfidenceBand.High,
        warningBadge: PlantWarningBadge = PlantWarningBadge.None,
    ): PlantIdentificationCardData = PlantIdentificationCardData(
        scanId = "scan-1",
        sourceMessageId = 1L,
        sourceAttachmentId = "img-1",
        sourceAttachmentName = "rose.png",
        sourceAttachmentPath = "/tmp/rose.png",
        imageHash = "hash",
        requestedPrompt = "what plant is this?",
        topCandidateName = "Rose",
        scientificName = "Rosa rubiginosa",
        confidence = confidence,
        confidenceBand = confidenceBand,
        topCandidates = listOf(
            PlantCandidate("rose", "Rose", confidence),
            PlantCandidate("peony", "Peony", 0.28f),
        ),
        notes = "Compare thorny stems, leaf arrangement, and clustered blossoms before treating this as certain.",
        habitatRegion = "",
        warningBadge = warningBadge,
        resultSource = PlantRecognitionSource.Fused,
        genericVisionCaption = "Pink clustered blossoms with green serrated foliage.",
        genericVisionObjects = listOf("flower", "leaf"),
        whyThisResult = "Classifier ranked Rose first.",
        createdAtEpochMillis = 1L,
        classifierVersion = "plant-id-v1",
    )
}
