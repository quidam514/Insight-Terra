package com.vasyl.survivalai.feature.chat

import com.vasyl.survivalai.core.common.model.ChatMessageType
import com.vasyl.survivalai.core.common.model.ChatMode
import com.vasyl.survivalai.core.common.model.DraftChatAttachment
import com.vasyl.survivalai.core.common.model.SharedContextAttachment
import com.vasyl.survivalai.core.common.model.SharedContextAttachmentType
import com.vasyl.survivalai.core.data.repository.ChatSessionHistoryItem
import com.vasyl.survivalai.core.data.repository.ChatEntryAction
import com.vasyl.survivalai.core.llm.ModelPreflightReport
import com.vasyl.survivalai.core.llm.ModelPreflightStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatScreenLogicTest {
    @Test
    fun `send request trims prompt and merges local plus shared attachments`() {
        val request = resolveChatSendRequest(
            isGenerationActive = false,
            input = "  Inspect this image  ",
            localAttachments = listOf(
                ChatAttachmentUi(
                    id = "local-1",
                    name = "ridge.jpg",
                    typeLabel = "Image",
                    contextSummary = "Camera capture",
                    localPath = "/tmp/ridge.jpg",
                ),
            ),
            sharedAttachments = listOf(
                SharedContextAttachment(
                    id = "shared-1",
                    name = "Current location",
                    type = SharedContextAttachmentType.Location,
                    contextSummary = "Location attachment from Maps",
                    localPath = "",
                    createdAtEpochMillis = 1234L,
                ),
            ),
            currentSessionId = 42L,
        )

        assertEquals(
            ChatSendRequest(
                prompt = "Inspect this image",
                pendingAttachments = listOf(
                    ChatAttachmentUi(
                        id = "local-1",
                        name = "ridge.jpg",
                        typeLabel = "Image",
                        contextSummary = "Camera capture",
                        localPath = "/tmp/ridge.jpg",
                    ),
                    ChatAttachmentUi(
                        id = "shared-1",
                        name = "Current location",
                        typeLabel = "Location",
                        contextSummary = "Location attachment from Maps",
                        localPath = "",
                        promptSummary = "Location attachment: Current location",
                    ),
                ),
                currentSessionId = 42L,
            ),
            request,
        )
    }

    @Test
    fun `send request returns null when generation is active or nothing is queued`() {
        assertNull(
            resolveChatSendRequest(
                isGenerationActive = true,
                input = "Status check",
                localAttachments = emptyList(),
                sharedAttachments = emptyList(),
                currentSessionId = 7L,
            ),
        )
        assertNull(
            resolveChatSendRequest(
                isGenerationActive = false,
                input = "   ",
                localAttachments = emptyList(),
                sharedAttachments = emptyList(),
                currentSessionId = 7L,
            ),
        )
        assertNull(
            resolveChatSendRequest(
                isGenerationActive = false,
                input = "Status check",
                localAttachments = emptyList(),
                sharedAttachments = emptyList(),
                currentSessionId = null,
            ),
        )
    }

    @Test
    fun `entry action effect maps supported routes`() {
        assertEquals(
            ChatEntryActionEffect.StartNewSession,
            resolveChatEntryActionEffect(ChatEntryAction.NewSession),
        )
        assertEquals(
            ChatEntryActionEffect.LaunchFilePicker,
            resolveChatEntryActionEffect(ChatEntryAction.AttachFiles),
        )
        assertEquals(
            ChatEntryActionEffect.LaunchImagePicker,
            resolveChatEntryActionEffect(ChatEntryAction.AttachImages),
        )
        assertEquals(
            ChatEntryActionEffect.AttachLocation,
            resolveChatEntryActionEffect(ChatEntryAction.AttachLocation),
        )
        assertEquals(
            ChatEntryActionEffect.None,
            resolveChatEntryActionEffect(null),
        )
    }

    @Test
    fun `blocked send reason directs user to settings when no active agent exists`() {
        assertEquals(
            "Select or install a local model in Settings before sending messages.",
            resolveChatSendBlockedReason(
                hasActiveAgent = false,
                isChecking = false,
                report = null,
            ),
        )
    }

    @Test
    fun `vault retrieval is skipped when retrieval context setting is disabled`() {
        assertFalse(
            shouldIncludeRetrievalContext(
                retrievalContextEnabled = false,
                lookupQuery = "where is water stored?",
            ),
        )
        assertFalse(shouldIncludeRetrievalContext(retrievalContextEnabled = true, lookupQuery = "   "))
        assertTrue(
            shouldIncludeRetrievalContext(
                retrievalContextEnabled = true,
                lookupQuery = "where is water stored?",
            ),
        )
    }

    @Test
    fun `automatic location context is skipped when a location attachment is already queued`() {
        assertFalse(
            shouldIncludeAutomaticLocationContext(
                mode = ChatMode.Location,
                locationContextEnabled = true,
                attachments = listOf(
                    ChatAttachmentUi(
                        id = "location-1",
                        name = "Current location",
                        typeLabel = "Location",
                        contextSummary = "Location attachment from Maps\nlat=49.2827, lon=-123.1207",
                        localPath = "",
                        promptSummary = "Current fix",
                    ),
                ),
            ),
        )
    }

    @Test
    fun `automatic location context requires the location setting to stay enabled`() {
        assertFalse(
            shouldIncludeAutomaticLocationContext(
                mode = ChatMode.Auto,
                locationContextEnabled = false,
                attachments = emptyList(),
            ),
        )
    }

    @Test
    fun `blocked send reason clears when the active agent is ready`() {
        assertNull(
            resolveChatSendBlockedReason(
                hasActiveAgent = true,
                isChecking = false,
                report = ModelPreflightReport(
                    status = ModelPreflightStatus.Ready,
                    summary = "Model is ready.",
                ),
            ),
        )
    }

    @Test
    fun `blocked send reason surfaces the preflight failure summary`() {
        assertEquals(
            "Configured model file is not a valid GGUF.",
            resolveChatSendBlockedReason(
                hasActiveAgent = true,
                isChecking = false,
                report = ModelPreflightReport(
                    status = ModelPreflightStatus.ModelInvalid,
                    summary = "Configured model file is not a valid GGUF.",
                ),
            ),
        )
    }

    @Test
    fun `chat submit requires idle ready state and prompt or attachment`() {
        assertTrue(
            canSubmitChatMessage(
                isGenerating = false,
                sendBlockedReason = null,
                input = "Status check",
                attachmentCount = 0,
            ),
        )
        assertTrue(
            canSubmitChatMessage(
                isGenerating = false,
                sendBlockedReason = null,
                input = "   ",
                attachmentCount = 1,
            ),
        )
        assertFalse(
            canSubmitChatMessage(
                isGenerating = true,
                sendBlockedReason = null,
                input = "Status check",
                attachmentCount = 0,
            ),
        )
        assertFalse(
            canSubmitChatMessage(
                isGenerating = false,
                sendBlockedReason = "Checking local runtime and selected model.",
                input = "Status check",
                attachmentCount = 0,
            ),
        )
        assertFalse(
            canSubmitChatMessage(
                isGenerating = false,
                sendBlockedReason = null,
                input = "   ",
                attachmentCount = 0,
            ),
        )
    }

    @Test
    fun `chat session title uses first non blank line and normalizes whitespace`() {
        assertEquals(
            "Scout the ridge",
            buildChatSessionTitleFromPrompt(
                """

                    Scout   the ridge
                    before sunset
                """.trimIndent(),
            ),
        )
    }

    @Test
    fun `chat session title falls back to attachment context when prompt is blank`() {
        assertEquals(
            "Review Current location",
            buildChatSessionTitleFromPrompt(
                prompt = "",
                attachments = listOf(
                    ChatAttachmentUi(
                        id = "location-1",
                        name = "Current location",
                        typeLabel = "Location",
                        contextSummary = "Location attachment from Maps",
                        localPath = "",
                        promptSummary = "Current fix",
                    ),
                ),
            ),
        )
    }

    @Test
    fun `chat send failure state restores the prompt and keeps the failure actionable`() {
        val state = buildChatSendFailureState(
            prompt = "Check the local model status",
            failureMessage = "No AI model selected. Open Settings to choose a local model.",
        )

        assertEquals("Check the local model status", state.restoredInput)
        assertEquals(
            "No AI model selected. Open Settings to choose a local model.",
            state.statusMessage,
        )
    }

    @Test
    fun `editable prompt extraction ignores attachment driven messages`() {
        assertNull(extractEditablePromptFromMessageBody("[Attachment-driven prompt]"))
        assertEquals(
            "Scan the ridge",
            extractEditablePromptFromMessageBody(
                """
                Scan the ridge

                Attachments:
                - Current location (Location): lat=49.2, lon=-123.1
                """.trimIndent(),
            ),
        )
    }

    @Test
    fun `retry target resolves back to the previous user prompt`() {
        val target = resolveRetryPromptTarget(
            messages = listOf(
                ChatMessageActionCandidate(
                    id = 1L,
                    role = "user",
                    content = "Check the weather window",
                    messageType = ChatMessageType.Text,
                ),
                ChatMessageActionCandidate(
                    id = 2L,
                    role = "assistant",
                    content = "Conditions look stable.",
                    messageType = ChatMessageType.Text,
                ),
            ),
            selectedMessageId = 2L,
        )

        assertEquals(
            ChatPromptActionTarget(
                sourceMessageId = 1L,
                prompt = "Check the weather window",
            ),
            target,
        )
    }

    @Test
    fun `retry target restores attachment backed prompts when metadata is available`() {
        assertEquals(
            ChatPromptActionTarget(
                sourceMessageId = 1L,
                prompt = "Inspect this image",
                attachments = listOf(
                    DraftChatAttachment(
                        id = "image-1",
                        name = "moss.jpg",
                        typeLabel = "Image",
                        contextSummary = "On-device vision summary\nGreen ground cover",
                        localPath = "/tmp/moss.jpg",
                        promptSummary = "green foliage",
                    ),
                ),
            ),
            resolveRetryPromptTarget(
                messages = listOf(
                    ChatMessageActionCandidate(
                        id = 1L,
                        role = "user",
                        content = """
                            Inspect this image

                            Attachments:
                            - moss.jpg (Image): green foliage
                        """.trimIndent(),
                        messageType = ChatMessageType.Text,
                        draftAttachments = listOf(
                            DraftChatAttachment(
                                id = "image-1",
                                name = "moss.jpg",
                                typeLabel = "Image",
                                contextSummary = "On-device vision summary\nGreen ground cover",
                                localPath = "/tmp/moss.jpg",
                                promptSummary = "green foliage",
                            ),
                        ),
                    ),
                    ChatMessageActionCandidate(
                        id = 2L,
                        role = "assistant",
                        content = "Looks like moss.",
                        messageType = ChatMessageType.Text,
                    ),
                ),
                selectedMessageId = 2L,
            ),
        )
    }

    @Test
    fun `normalize markdown turns think tags into a quoted thinking block`() {
        assertEquals(
            """
            Before
            > Thinking
            >
            > First pass
            > Second pass
            After
            """.trimIndent(),
            normalizeChatMarkdown(
                """
                Before
                <think>First pass
                Second pass</think>
                After
                """.trimIndent(),
            ),
        )
    }

    @Test
    fun `strip thinking removes think blocks for clipboard and share flows`() {
        assertEquals(
            "Final answer",
            stripThinkingFromMessageContent(
                """
                <think>Internal chain of thought</think>

                Final answer
                """.trimIndent(),
            ),
        )
    }

    @Test
    fun `visible assistant response strips completed thinking block`() {
        assertEquals(
            "Use the northern trail and keep the ridge on your right.",
            visibleAssistantResponse(
                "<think>Check route options internally.</think>\nUse the northern trail and keep the ridge on your right.",
            ),
        )
    }

    @Test
    fun `visible assistant response hides unterminated thinking stream`() {
        assertEquals(
            "",
            visibleAssistantResponse("<think>Still working through route options"),
        )
    }

    @Test
    fun `chat failure messages hide local filesystem paths`() {
        assertEquals(
            "Model file does not exist: [local file]",
            userVisibleChatFailureMessage("Model file does not exist: C:\\Models\\private\\model.gguf"),
        )
        assertEquals(
            "Model file does not exist: [local file]",
            userVisibleChatFailureMessage("Model file does not exist: /data/user/0/app/model.gguf"),
        )
    }

    @Test
    fun `session history filter matches title and preview ignoring case`() {
        val sessions = listOf(
            ChatSessionHistoryItem(
                id = 1L,
                title = "Field Notes",
                createdAt = 1L,
                updatedAt = 2L,
                lastMessagePreview = "Assess the western ridge",
                lastMessageTimestamp = 2L,
                messageCount = 3,
            ),
            ChatSessionHistoryItem(
                id = 2L,
                title = "Plant Scan",
                createdAt = 3L,
                updatedAt = 4L,
                lastMessagePreview = "Rose identification result",
                lastMessageTimestamp = 4L,
                messageCount = 2,
            ),
        )

        assertEquals(listOf(1L), filterChatHistorySessions(sessions, "western").map { it.id })
        assertEquals(listOf(2L), filterChatHistorySessions(sessions, "plant").map { it.id })
        assertEquals(listOf(2L), filterChatHistorySessions(sessions, "ROSE").map { it.id })
        assertEquals(listOf(1L, 2L), filterChatHistorySessions(sessions, " ").map { it.id })
    }

    @Test
    fun `conversation exclusions drop plant tool cards when dedicated plant context is injected`() {
        val exclusions = buildChatConversationExclusions(
            messages = listOf(
                com.vasyl.survivalai.core.data.repository.ChatMessage(
                    id = 1L,
                    role = "tool",
                    content = "Plant identification completed.",
                    messageType = ChatMessageType.PlantIdentificationCard,
                    timestamp = 1L,
                ),
                com.vasyl.survivalai.core.data.repository.ChatMessage(
                    id = 2L,
                    role = "assistant",
                    content = "It is likely a rose.",
                    messageType = ChatMessageType.Text,
                    timestamp = 2L,
                ),
            ),
            excludedMessageIds = setOf(99L),
            plantContextIncluded = true,
        )

        assertTrue(1L in exclusions)
        assertTrue(99L in exclusions)
        assertFalse(2L in exclusions)
    }
}
