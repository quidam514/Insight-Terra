package com.vasyl.survivalai.app.home

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.vasyl.survivalai.core.ui.components.AppBadge
import com.vasyl.survivalai.core.ui.components.AppBadgeTone
import com.vasyl.survivalai.core.ui.components.AppBanner
import com.vasyl.survivalai.core.ui.components.AppRow
import com.vasyl.survivalai.core.ui.components.AppSection
import com.vasyl.survivalai.core.ui.theme.AppBorder

internal fun LazyListScope.readyContent(
    uiState: HomeUiState,
    deviceStatus: HomeDeviceStatus,
    onAction: (HomeAction) -> Unit,
) {
    item(key = "device") {
        DeviceHero(uiState, deviceStatus)
    }
    attentionItem(uiState, onAction)
    continueItem(uiState, onAction)
    item(key = "shortcuts") { ShortcutsRow(onAction) }
    item(key = "assistant") { AssistantPanel(uiState, onAction) }
    setupItem(uiState, onAction)
    recentChatItem(uiState, onAction)
    saveLocationItem(uiState, onAction)
}

private fun LazyListScope.attentionItem(uiState: HomeUiState, onAction: (HomeAction) -> Unit) {
    val attention = uiState.attention ?: return
    item(key = "attention") {
        AppBanner(
            text = attention.text,
            tone = if (uiState.readinessSummary.status == ReadinessStatus.MISSING) {
                AppBadgeTone.Danger
            } else {
                AppBadgeTone.Warning
            },
            actionLabel = attention.actionLabel,
            onAction = { onAction(attention.action) },
            modifier = Modifier.testTag("home_attention"),
        )
    }
}

private fun LazyListScope.continueItem(uiState: HomeUiState, onAction: (HomeAction) -> Unit) {
    item(key = "continue") {
        val title = uiState.activeMapName ?: uiState.recentSession?.label ?: "Add offline content"
        val summary = when {
            uiState.activeMapName != null -> "Continue with your offline map"
            uiState.recentSession != null -> "Continue your latest chat"
            else -> "Downloads and maps you add will appear here"
        }
        val action = when {
            uiState.activeMapName != null -> HomeAction.OpenMaps
            uiState.recentSession != null -> HomeAction.ResumeChat
            else -> HomeAction.OpenCatalog
        }
        ContinueCard(
            title = title,
            summary = summary,
            isMap = uiState.activeMapName != null,
            onClick = { onAction(action) },
            modifier = Modifier.testTag("home_continue"),
        )
    }
}

private fun LazyListScope.setupItem(uiState: HomeUiState, onAction: (HomeAction) -> Unit) {
    item(key = "setup") {
        AppSection(title = "Setup") {
            uiState.fieldReadinessItems.forEachIndexed { index, item ->
                if (index > 0) RowDivider()
                AppRow(
                    title = item.label,
                    summary = item.detail,
                    onClick = { onAction(item.action) },
                    modifier = Modifier.testTag("home_setup_${item.id}"),
                    trailing = {
                        AppBadge(text = item.badgeLabel ?: statusLabel(item.status), tone = statusTone(item.status))
                    },
                )
            }
        }
    }
}

/** Only shown beside a map, because without one the Continue row already opens this chat. */
private fun LazyListScope.recentChatItem(uiState: HomeUiState, onAction: (HomeAction) -> Unit) {
    val session = uiState.recentSession ?: return
    if (uiState.activeMapName == null) return
    item(key = "recent") {
        AppSection(title = "Recent chat") {
            AppRow(
                title = session.label,
                summary = "Open this conversation",
                onClick = { onAction(HomeAction.ResumeChat) },
                modifier = Modifier.testTag("home_recent_chat"),
            )
        }
    }
}

/** Saving the current position is a feature of Home, so it stays reachable as a plain row. */
private fun LazyListScope.saveLocationItem(uiState: HomeUiState, onAction: (HomeAction) -> Unit) {
    item(key = "save_location") {
        val location = uiState.location
        AppSection {
            AppRow(
                title = "Save current location",
                summary = location.message
                    ?: location.coordinateLabel
                    ?: "Location is not available yet",
                onClick = if (location.saveEnabled) {
                    { onAction(HomeAction.SaveLocation) }
                } else {
                    null
                },
                modifier = Modifier.testTag("home_save_location"),
            )
        }
    }
}

@Composable
private fun RowDivider() {
    HorizontalDivider(color = AppBorder)
}

internal fun statusLabel(status: ReadinessStatus): String = when (status) {
    ReadinessStatus.MISSING -> "Missing"
    ReadinessStatus.PARTIAL -> "Partial"
    ReadinessStatus.READY -> "Ready"
    ReadinessStatus.NEEDS_SETUP -> "Needs setup"
    ReadinessStatus.CHECKING -> "Checking"
}

internal fun statusTone(status: ReadinessStatus): AppBadgeTone = when (status) {
    ReadinessStatus.MISSING -> AppBadgeTone.Danger
    ReadinessStatus.PARTIAL,
    ReadinessStatus.NEEDS_SETUP,
    -> AppBadgeTone.Warning

    ReadinessStatus.READY,
    ReadinessStatus.CHECKING,
    -> AppBadgeTone.Neutral
}
