package com.vasyl.survivalai.feature.chat

import android.text.format.DateUtils
import com.vasyl.survivalai.core.common.model.ChatMessageType
import com.vasyl.survivalai.core.data.repository.ChatMessage
import com.vasyl.survivalai.core.data.repository.ChatSessionHistoryItem
import com.vasyl.survivalai.core.data.repository.ChatSessionSummary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

internal fun filterChatHistorySessions(
    sessions: List<ChatSessionHistoryItem>,
    query: String,
): List<ChatSessionHistoryItem> {
    val normalizedQuery = query.trim()
        .replace(Regex("\\s+"), " ")
        .lowercase(Locale.US)
    if (normalizedQuery.isBlank()) return sessions
    return sessions.filter { session ->
        session.title.lowercase(Locale.US).contains(normalizedQuery) ||
            session.lastMessagePreview.lowercase(Locale.US).contains(normalizedQuery)
    }
}

internal fun buildChatSessionTitleFromPrompt(prompt: String, maxLength: Int = 48): String? {
    val firstLine = prompt.lineSequence()
        .map(String::trim)
        .firstOrNull(String::isNotBlank)
        ?.replace(Regex("\\s+"), " ")
        .orEmpty()
    if (firstLine.isNotBlank()) return firstLine.take(maxLength)
    return null
}

internal fun buildChatSessionTitleFromPrompt(
    prompt: String,
    attachments: List<ChatAttachmentUi>,
    maxLength: Int = 48,
): String? {
    val promptTitle = buildChatSessionTitleFromPrompt(prompt = prompt, maxLength = maxLength)
    if (promptTitle != null) return promptTitle
    return buildAttachmentDrivenSessionTitle(attachments = attachments, maxLength = maxLength)
}

internal fun buildChatTranscriptExport(
    session: ChatSessionSummary,
    messages: List<ChatMessage>,
): String = buildString {
    append("# ").append(session.title).append('\n').append('\n')
    append("- Session ID: ").append(session.id).append('\n')
    append("- Created: ").append(formatChatExportTimestamp(session.createdAt)).append('\n')
    append("- Updated: ").append(formatChatExportTimestamp(session.updatedAt)).append('\n')
    append("- Message Count: ").append(messages.size).append('\n').append('\n')
    append("## Transcript").append('\n').append('\n')

    messages.forEach { message ->
        append("### ")
            .append(message.role.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() })
            .append(" | ")
            .append(formatChatExportTimestamp(message.timestamp))
            .append('\n')
        append("Type: ").append(message.messageType.name).append('\n').append('\n')
        append(message.content.trim().ifBlank { "[No text content]" }).append('\n')
        when (message.messageType) {
            ChatMessageType.PlantIdentificationCard -> {
                message.plantIdentificationCard?.let { card ->
                    append('\n')
                    append("- Plant: ").append(card.topCandidateName).append('\n')
                    append("- Confidence: ").append((card.confidence * 100f).toInt()).append("%").append('\n')
                    append("- Notes: ").append(card.notes.ifBlank { "None" }).append('\n')
                }
            }

            ChatMessageType.PlantAssetsRequired -> {
                message.plantAssetsRequiredCard?.let { card ->
                    append('\n')
                    append("- Assets Required Reason: ").append(card.reason).append('\n')
                    append("- Source Attachment: ").append(card.sourceAttachmentName.ifBlank { "Unavailable" }).append('\n')
                }
            }

            ChatMessageType.Text -> Unit
        }
        append('\n')
    }
}

internal fun buildChatExportFileName(session: ChatSessionSummary): String {
    val safeTitle = session.title
        .lowercase(Locale.US)
        .replace(Regex("[^a-z0-9]+"), "-")
        .trim('-')
        .ifBlank { "field-session" }
    return "${safeTitle}-${session.id}.md"
}

internal fun formatChatExportTimestamp(timestamp: Long): String = SimpleDateFormat(
    "yyyy-MM-dd HH:mm:ss z",
    Locale.US,
).apply {
    timeZone = TimeZone.getDefault()
}.format(Date(timestamp))

internal fun formatChatHistoryTimestamp(timestamp: Long): String = DateUtils.getRelativeTimeSpanString(
    timestamp,
    System.currentTimeMillis(),
    DateUtils.MINUTE_IN_MILLIS,
    DateUtils.FORMAT_ABBREV_RELATIVE,
).toString()

private fun buildAttachmentDrivenSessionTitle(
    attachments: List<ChatAttachmentUi>,
    maxLength: Int,
): String? {
    val firstAttachment = attachments.firstOrNull() ?: return null
    val attachmentLabel = firstAttachment.name.trim()
        .ifBlank { firstAttachment.typeLabel.trim().ifBlank { "attachment" } }
    val title = if (attachments.size == 1) {
        "Review $attachmentLabel"
    } else {
        "Review $attachmentLabel +${attachments.size - 1}"
    }
    return title.take(maxLength)
}
