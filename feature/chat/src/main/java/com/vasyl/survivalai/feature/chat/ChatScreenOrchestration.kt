package com.vasyl.survivalai.feature.chat

import com.vasyl.survivalai.core.common.model.SharedContextAttachment
import com.vasyl.survivalai.core.data.repository.ChatEntryAction

internal data class ChatSendRequest(
    val prompt: String,
    val pendingAttachments: List<ChatAttachmentUi>,
    val currentSessionId: Long,
)

internal enum class ChatEntryActionEffect {
    StartNewSession,
    LaunchFilePicker,
    LaunchImagePicker,
    AttachLocation,
    None,
}

internal fun resolveChatSendRequest(
    isGenerationActive: Boolean,
    input: String,
    localAttachments: List<ChatAttachmentUi>,
    sharedAttachments: List<SharedContextAttachment>,
    currentSessionId: Long?,
): ChatSendRequest? {
    if (isGenerationActive) return null
    val sessionId = currentSessionId ?: return null
    val prompt = input.trim()
    val pendingAttachments = buildPendingChatAttachments(
        localAttachments = localAttachments,
        sharedAttachments = sharedAttachments,
    )
    if (prompt.isEmpty() && pendingAttachments.isEmpty()) return null
    return ChatSendRequest(
        prompt = prompt,
        pendingAttachments = pendingAttachments,
        currentSessionId = sessionId,
    )
}

internal fun buildPendingChatAttachments(
    localAttachments: List<ChatAttachmentUi>,
    sharedAttachments: List<SharedContextAttachment>,
): List<ChatAttachmentUi> = localAttachments + sharedAttachments.map(::toChatAttachmentUi)

internal fun resolveChatEntryActionEffect(action: ChatEntryAction?): ChatEntryActionEffect = when (action) {
    ChatEntryAction.NewSession -> ChatEntryActionEffect.StartNewSession
    ChatEntryAction.AttachFiles -> ChatEntryActionEffect.LaunchFilePicker
    ChatEntryAction.AttachImages -> ChatEntryActionEffect.LaunchImagePicker
    ChatEntryAction.AttachLocation -> ChatEntryActionEffect.AttachLocation
    null -> ChatEntryActionEffect.None
}

internal fun toChatAttachmentUi(attachment: SharedContextAttachment): ChatAttachmentUi = ChatAttachmentUi(
    id = attachment.id,
    name = attachment.name,
    typeLabel = attachment.type.label,
    contextSummary = attachment.contextSummary,
    localPath = attachment.localPath,
    promptSummary = summarizeAttachmentPrompt(
        name = attachment.name,
        typeLabel = attachment.type.label,
        contextSummary = attachment.contextSummary,
    ),
)
