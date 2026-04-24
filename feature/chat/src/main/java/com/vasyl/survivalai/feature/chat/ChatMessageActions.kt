package com.vasyl.survivalai.feature.chat

import com.vasyl.survivalai.core.common.model.ChatMessageType
import com.vasyl.survivalai.core.common.model.DraftChatAttachment

internal const val attachmentSectionHeader = "\n\nAttachments:"
private const val attachmentDrivenPromptPlaceholder = "[Attachment-driven prompt]"

internal data class ChatMessageActionCandidate(
    val id: Long,
    val role: String,
    val content: String,
    val messageType: ChatMessageType,
    val draftAttachments: List<DraftChatAttachment> = emptyList(),
)

internal data class ChatPromptActionTarget(
    val sourceMessageId: Long,
    val prompt: String,
    val attachments: List<DraftChatAttachment> = emptyList(),
)

internal fun extractEditablePromptFromMessageBody(messageBody: String): String? {
    val prompt = messageBody.substringBefore(attachmentSectionHeader)
        .trim()
        .takeUnless { it.isBlank() || it == attachmentDrivenPromptPlaceholder }
    return prompt
}

internal fun messageBodyHasAttachmentSection(messageBody: String): Boolean =
    messageBody.contains(attachmentSectionHeader)

private fun extractRestorablePromptFromMessageBody(messageBody: String): String? {
    val prompt = messageBody.substringBefore(attachmentSectionHeader).trim()
    return when {
        prompt == attachmentDrivenPromptPlaceholder -> ""
        prompt.isBlank() -> null
        else -> prompt
    }
}

private fun resolveStoredAttachments(message: ChatMessageActionCandidate): List<DraftChatAttachment>? = when {
    !messageBodyHasAttachmentSection(message.content) -> emptyList()
    message.draftAttachments.isNotEmpty() -> message.draftAttachments
    else -> null
}

internal fun resolveEditablePromptTarget(
    messages: List<ChatMessageActionCandidate>,
    selectedMessageId: Long,
): ChatPromptActionTarget? {
    val selected = messages.firstOrNull { it.id == selectedMessageId } ?: return null
    if (selected.role != "user" || selected.messageType != ChatMessageType.Text) return null
    val prompt = extractRestorablePromptFromMessageBody(selected.content) ?: return null
    val attachments = resolveStoredAttachments(selected) ?: return null
    return ChatPromptActionTarget(
        sourceMessageId = selected.id,
        prompt = prompt,
        attachments = attachments,
    )
}

internal fun resolveRetryPromptTarget(
    messages: List<ChatMessageActionCandidate>,
    selectedMessageId: Long,
): ChatPromptActionTarget? {
    val selectedIndex = messages.indexOfFirst { it.id == selectedMessageId }
    if (selectedIndex < 0) return null
    val selected = messages[selectedIndex]
    val source = when {
        selected.role == "user" && selected.messageType == ChatMessageType.Text -> selected
        else -> messages.subList(0, selectedIndex)
            .lastOrNull { it.role == "user" && it.messageType == ChatMessageType.Text }
            ?: return null
    }
    val prompt = extractRestorablePromptFromMessageBody(source.content) ?: return null
    val attachments = resolveStoredAttachments(source) ?: return null
    return ChatPromptActionTarget(
        sourceMessageId = source.id,
        prompt = prompt,
        attachments = attachments,
    )
}
