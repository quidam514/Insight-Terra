package com.vasyl.survivalai.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vasyl.survivalai.core.ui.theme.AppAccent
import com.vasyl.survivalai.core.ui.theme.AppBorder
import com.vasyl.survivalai.core.ui.theme.AppOnAccent
import com.vasyl.survivalai.core.ui.theme.AppRaised
import com.vasyl.survivalai.core.ui.theme.AppSurface
import com.vasyl.survivalai.core.ui.theme.AppText
import com.vasyl.survivalai.core.ui.theme.AppTextSecondary

/** A titled group on a Surface with one 1dp border and a 12dp radius. */
@Composable
fun AppSection(
    title: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (title != null) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = AppTextSecondary,
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .semantics { heading() },
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(AppSurface, MaterialTheme.shapes.large)
                .border(1.dp, AppBorder, MaterialTheme.shapes.large),
            content = content,
        )
    }
}

/** A list row at least 48dp tall that grows with the font size instead of clipping. */
@Composable
fun AppRow(
    title: String,
    summary: String? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null,
) {
    val tappable = if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier
    AppRowLayout(modifier.then(tappable), title, summary, trailing)
}

@Composable
fun AppSwitchRow(
    title: String,
    summary: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    AppRowLayout(
        modifier = modifier.toggleable(
            value = checked,
            role = Role.Switch,
            onValueChange = onCheckedChange,
        ),
        title = title,
        summary = summary,
        trailing = {
            Switch(
                checked = checked,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = AppOnAccent,
                    checkedTrackColor = AppAccent,
                    checkedBorderColor = AppAccent,
                    uncheckedThumbColor = AppTextSecondary,
                    uncheckedTrackColor = AppRaised,
                    uncheckedBorderColor = AppBorder,
                ),
            )
        },
    )
}

@Composable
private fun AppRowLayout(
    modifier: Modifier,
    title: String,
    summary: String?,
    trailing: @Composable (() -> Unit)?,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = AppText,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            if (summary != null) {
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppTextSecondary,
                    maxLines = 6,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) trailing()
    }
}
