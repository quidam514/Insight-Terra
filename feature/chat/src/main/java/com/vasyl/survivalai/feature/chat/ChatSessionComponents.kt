package com.vasyl.survivalai.feature.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vasyl.survivalai.core.data.repository.ChatSessionHistoryItem
import com.vasyl.survivalai.core.ui.components.AppBadge
import com.vasyl.survivalai.core.ui.components.AppButton
import com.vasyl.survivalai.core.ui.components.AppButtonStyle
import com.vasyl.survivalai.core.ui.components.AppEmptyState
import com.vasyl.survivalai.core.ui.components.AppRow
import com.vasyl.survivalai.core.ui.components.AppSection
import com.vasyl.survivalai.core.ui.components.inputs.AppTextField
import com.vasyl.survivalai.core.ui.theme.AppText
import com.vasyl.survivalai.core.ui.theme.AppTextSecondary
import com.vasyl.survivalai.core.ui.theme.LocalSpacing

/** One plain row: the session name, New, and an overflow menu with History, Export and Clear. */
@Composable
internal fun ChatSessionToolbar(
    currentSessionTitle: String,
    onOpenHistory: () -> Unit,
    onStartNewSession: () -> Unit,
    onExportCurrentSession: () -> Unit,
    onClearCurrentSession: () -> Unit,
) {
    val spacing = LocalSpacing.current
    var menuExpanded by rememberSaveable { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Text(
            text = currentSessionTitle.ifBlank { "New chat" },
            style = MaterialTheme.typography.titleMedium,
            color = AppText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(start = 4.dp),
        )
        AppButton(text = "New", onClick = onStartNewSession, style = AppButtonStyle.Text)
        Column {
            AppButton(text = "More", onClick = { menuExpanded = true }, style = AppButtonStyle.Text)
            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                DropdownMenuItem(
                    text = { Text("History") },
                    onClick = {
                        menuExpanded = false
                        onOpenHistory()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Export") },
                    onClick = {
                        menuExpanded = false
                        onExportCurrentSession()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Clear") },
                    onClick = {
                        menuExpanded = false
                        onClearCurrentSession()
                    },
                )
            }
        }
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
            color = AppText,
        )
        Text(
            text = "Reopen recent chats or remove old ones.",
            style = MaterialTheme.typography.bodyMedium,
            color = AppTextSecondary,
        )
        if (sessions.isNotEmpty()) {
            AppTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = "Search sessions",
                singleLine = true,
            )
        }
        when {
            sessions.isEmpty() -> AppEmptyState(message = "No saved chat sessions yet.")
            filteredSessions.isEmpty() -> AppEmptyState(message = "No sessions match that search.")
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
    val preview = session.lastMessagePreview
        .lineSequence()
        .map(String::trim)
        .firstOrNull(String::isNotBlank)
        ?.take(96)
        .orEmpty()
        .ifBlank { "No messages yet." }
    val details = "${session.messageCount} msg, " +
        formatChatHistoryTimestamp(session.lastMessageTimestamp ?: session.updatedAt)

    AppSection {
        AppRow(
            title = session.title,
            summary = "$preview\n$details",
            onClick = onOpen,
            trailing = if (selected) {
                { AppBadge(text = "Active") }
            } else {
                null
            },
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            AppButton(text = "Rename", onClick = onRename, style = AppButtonStyle.Text)
            AppButton(text = "Delete", onClick = onDelete, style = AppButtonStyle.Text)
        }
    }
}
