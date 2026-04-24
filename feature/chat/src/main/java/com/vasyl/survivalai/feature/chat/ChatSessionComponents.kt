package com.vasyl.survivalai.feature.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vasyl.survivalai.core.data.repository.ChatSessionHistoryItem
import com.vasyl.survivalai.core.ui.theme.LocalSpacing

@Composable
internal fun ChatSessionToolbar(
    currentSessionTitle: String,
    sessionCount: Int,
    onOpenHistory: () -> Unit,
    onStartNewSession: () -> Unit,
    onExportCurrentSession: () -> Unit,
    onClearCurrentSession: () -> Unit,
) {
    val spacing = LocalSpacing.current

    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.84f),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = spacing.sm),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.md, vertical = spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Text(
                text = "FIELD SESSION",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = currentSessionTitle.ifBlank { "Field Session" },
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (sessionCount == 1) "1 saved session" else "$sessionCount saved sessions",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                ChatToolbarActionChip(title = "History", onClick = onOpenHistory)
                ChatToolbarActionChip(title = "New", onClick = onStartNewSession)
                ChatToolbarActionChip(title = "Export", onClick = onExportCurrentSession)
                ChatToolbarActionChip(title = "Clear", onClick = onClearCurrentSession)
            }
        }
    }
}

@Composable
private fun ChatToolbarActionChip(
    title: String,
    onClick: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        shape = RoundedCornerShape(999.dp),
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(
            text = title,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun ChatHistorySearchField(
    value: String,
    onValueChange: (String) -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
        shape = RoundedCornerShape(18.dp),
    ) {
        TextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("Search sessions") },
        )
    }
}

@Composable
private fun ChatHistoryMetaChip(
    label: String,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f),
        shape = RoundedCornerShape(999.dp),
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ChatHistoryAction(
    title: String,
    onClick: () -> Unit,
) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@Composable
private fun ChatHistorySelectionChip(
    selected: Boolean,
) {
    Surface(
        color = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)
        },
        shape = RoundedCornerShape(999.dp),
    ) {
        Text(
            text = if (selected) "Active" else "Saved",
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun ChatHistorySheet(
    currentSessionId: Long?,
    sessions: List<ChatSessionHistoryItem>,
    onOpenSession: (Long) -> Unit,
    onRenameSession: (Long) -> Unit,
    onDeleteSession: (Long) -> Unit,
) {
    val spacing = LocalSpacing.current
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val filteredSessions = filterChatHistorySessions(sessions, searchQuery)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.lg, vertical = spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        Text(
            text = "Session history",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "Reopen recent chats or remove old field sessions.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (sessions.isNotEmpty()) {
            ChatHistorySearchField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
            )
        }
        when {
            sessions.isEmpty() -> {
                Text(
                    text = "No saved chat sessions yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            filteredSessions.isEmpty() -> {
                Text(
                    text = "No sessions match that search.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            else -> {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    items(filteredSessions, key = { it.id }) { session ->
                        ChatHistoryRow(
                            session = session,
                            selected = session.id == currentSessionId,
                            onOpen = { onOpenSession(session.id) },
                            onRename = { onRenameSession(session.id) },
                            onDelete = { onDeleteSession(session.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatHistoryRow(
    session: ChatSessionHistoryItem,
    selected: Boolean,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    val spacing = LocalSpacing.current

    Surface(
        color = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)
        },
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.md, vertical = spacing.sm),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    Text(
                        text = session.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        ChatHistorySelectionChip(selected = selected)
                        ChatHistoryMetaChip(label = "${session.messageCount} msg")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.md)) {
                    ChatHistoryAction(title = "Rename", onClick = onRename)
                    ChatHistoryAction(title = "Delete", onClick = onDelete)
                }
            }
            Text(
                text = session.lastMessagePreview
                    .lineSequence()
                    .map(String::trim)
                    .firstOrNull(String::isNotBlank)
                    ?.take(96)
                    .orEmpty()
                    .ifBlank { "No messages yet." },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ChatHistoryMetaChip(
                label = formatChatHistoryTimestamp(session.lastMessageTimestamp ?: session.updatedAt),
            )
        }
    }
}
