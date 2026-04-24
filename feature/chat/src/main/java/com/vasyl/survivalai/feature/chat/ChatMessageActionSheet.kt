package com.vasyl.survivalai.feature.chat

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vasyl.survivalai.core.ui.theme.LocalSpacing

@Composable
internal fun ChatMessageActionsSheet(
    message: ChatMessageUi,
    canEdit: Boolean,
    canRetry: Boolean,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onUseAsPrompt: () -> Unit,
    onEdit: () -> Unit,
    onRetry: () -> Unit,
    onDeleteFromHere: () -> Unit,
) {
    val spacing = LocalSpacing.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.lg, vertical = spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        Text(
            text = when (message.role) {
                "user" -> "User message"
                "tool" -> "Tool message"
                else -> "Assistant message"
            },
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "Reuse, share, or rewind this turn.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ChatActionRow(title = "Copy text", onClick = onCopy)
        ChatActionRow(title = "Share text", onClick = onShare)
        ChatActionRow(title = "Use as prompt", onClick = onUseAsPrompt)
        if (canEdit) {
            ChatActionRow(title = "Edit from here", onClick = onEdit)
        }
        if (canRetry) {
            ChatActionRow(title = "Retry from here", onClick = onRetry)
        }
        ChatActionRow(
            title = "Delete from here",
            destructive = true,
            onClick = onDeleteFromHere,
        )
    }
}

@Composable
private fun ChatActionRow(
    title: String,
    destructive: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        color = if (destructive) {
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f)
        },
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Text(
            text = title,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            style = MaterialTheme.typography.titleMedium,
            color = if (destructive) {
                MaterialTheme.colorScheme.onErrorContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        )
    }
}

internal fun shareChatMessage(
    context: Context,
    message: ChatMessageUi,
    cleanedContent: String = messageContentForExternalUse(message.content),
) {
    val label = when (message.role) {
        "user" -> "User"
        "tool" -> "Tool"
        else -> "Assistant"
    }
    val shareBody = buildString {
        append(label)
        append(" message")
        append('\n')
        append(formatChatExportTimestamp(message.timestamp))
        append('\n')
        append('\n')
        append(cleanedContent)
    }
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, shareBody)
    }
    context.startActivity(Intent.createChooser(shareIntent, "Share message"))
}

internal fun messageContentForExternalUse(content: String): String =
    stripThinkingFromMessageContent(content).ifBlank { content.trim() }
