@file:Suppress("MagicNumber")

package com.vasyl.survivalai.app.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vasyl.survivalai.core.ui.components.AppBadge
import com.vasyl.survivalai.core.ui.components.AppButton
import com.vasyl.survivalai.core.ui.components.appPanel
import com.vasyl.survivalai.core.ui.theme.AppAccent
import com.vasyl.survivalai.core.ui.theme.AppBorder
import com.vasyl.survivalai.core.ui.theme.AppBackgroundDeep
import com.vasyl.survivalai.core.ui.theme.AppText
import com.vasyl.survivalai.core.ui.theme.AppTextSecondary

private const val TWO_ROW_FONT_SCALE = 1.15f

/** Accent icon on a raised square, the same mark used by tiles and cards. */
@Composable
private fun IconBadge(icon: ImageVector, size: Int, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(size.dp)
            .background(AppBackgroundDeep, MaterialTheme.shapes.medium)
            .border(1.dp, AppBorder, MaterialTheme.shapes.medium),
        contentAlignment = Alignment.Center,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = AppAccent, modifier = Modifier.size((size / 2).dp))
    }
}

@Composable
private fun CardTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = AppTextSecondary,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

/** The map or chat to pick up again, with its name set large. */
@Composable
internal fun ContinueCard(
    title: String,
    summary: String,
    isMap: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = MaterialTheme.shapes.large
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CardTitle("Continue")
        Row(
            modifier = modifier
                .fillMaxWidth()
                .appPanel(shape, accentEdge = true)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            IconBadge(if (isMap) Icons.Outlined.Map else Icons.Outlined.ChatBubbleOutline, 56)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = AppText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(text = summary, style = MaterialTheme.typography.bodyMedium, color = AppTextSecondary)
            }
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = AppTextSecondary,
            )
        }
    }
}

private class Shortcut(val tag: String, val label: String, val icon: ImageVector, val action: HomeAction)

private val shortcuts = listOf(
    Shortcut("home_chip_OpenChat", "Assistant", Icons.Outlined.AutoAwesome, HomeAction.ResumeChat),
    Shortcut("home_chip_OpenMaps", "Maps", Icons.Outlined.Map, HomeAction.OpenMaps),
    Shortcut("home_chip_OpenCatalog", "Store", Icons.Outlined.Storefront, HomeAction.OpenCatalog),
    Shortcut("home_chip_OpenLibrary", "Library", Icons.AutoMirrored.Outlined.LibraryBooks, HomeAction.OpenLibrary),
)

/** Four large equal tiles in one row; at large font sizes they wrap to two rows so labels never clip. */
@Composable
internal fun ShortcutsRow(onAction: (HomeAction) -> Unit, modifier: Modifier = Modifier) {
    val perRow = if (LocalDensity.current.fontScale > TWO_ROW_FONT_SCALE) 2 else shortcuts.size
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        shortcuts.chunked(perRow).forEach { rowItems ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowItems.forEach { shortcut ->
                    ShortcutTile(shortcut, onClick = { onAction(shortcut.action) }, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ShortcutTile(shortcut: Shortcut, onClick: () -> Unit, modifier: Modifier) {
    val shape = MaterialTheme.shapes.large
    Column(
        modifier = modifier
            .testTag(shortcut.tag)
            .heightIn(min = 104.dp)
            .appPanel(shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
    ) {
        IconBadge(shortcut.icon, 48)
        Text(
            text = shortcut.label,
            style = MaterialTheme.typography.labelLarge,
            color = AppText,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The assistant's name, model and status with one primary action: set it up, or open it. */
@Composable
internal fun AssistantPanel(uiState: HomeUiState, onAction: (HomeAction) -> Unit, modifier: Modifier = Modifier) {
    val status = uiState.fieldReadinessItems.firstOrNull { it.id == "ai_model" }?.status
    val needsSetup = uiState.agentSetupRequired ||
        status == ReadinessStatus.MISSING || status == ReadinessStatus.NEEDS_SETUP
    val checking = status == ReadinessStatus.CHECKING
    val shape = MaterialTheme.shapes.large
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier) {
        CardTitle("Assistant")
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .appPanel(shape, accentEdge = true)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                IconBadge(Icons.Outlined.AutoAwesome, 56)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = uiState.agentName ?: "No assistant selected",
                        style = MaterialTheme.typography.titleLarge,
                        color = AppText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    uiState.agentModel?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = AppTextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                status?.let { AppBadge(text = statusLabel(it), tone = statusTone(it)) }
            }
            uiState.agentSummary?.let {
                Text(text = it, style = MaterialTheme.typography.bodyMedium, color = AppTextSecondary)
            }
            AppButton(
                text = if (needsSetup) "Set up assistant" else "Open assistant",
                onClick = { onAction(if (needsSetup) HomeAction.OpenSettings else HomeAction.ResumeChat) },
                // While the model check runs the badge already says "Checking"; the button just waits.
                enabled = !checking,
                modifier = Modifier.fillMaxWidth().testTag("home_assistant"),
            )
        }
    }
}
