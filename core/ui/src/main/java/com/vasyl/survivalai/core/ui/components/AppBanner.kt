package com.vasyl.survivalai.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.vasyl.survivalai.core.ui.theme.AppBorder
import com.vasyl.survivalai.core.ui.theme.AppSurface
import com.vasyl.survivalai.core.ui.theme.AppText

/** Inline notice. The border takes the tone colour only for Warning and Danger. */
@Composable
fun AppBanner(
    text: String,
    tone: AppBadgeTone,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val borderColor = if (tone == AppBadgeTone.Neutral) AppBorder else tone.color()
    // At large font sizes the action would squeeze the text into a sliver, so it moves below it.
    val stacked = LocalDensity.current.fontScale > STACKED_FONT_SCALE
    val body: @Composable () -> Unit = {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = AppText,
            modifier = Modifier.padding(vertical = 4.dp),
        )
    }
    val action: @Composable () -> Unit = {
        if (actionLabel != null && onAction != null) {
            AppButton(text = actionLabel, onClick = onAction, style = AppButtonStyle.Text)
        }
    }
    val frame = modifier
        .fillMaxWidth()
        .semantics { liveRegion = LiveRegionMode.Polite }
        .background(AppSurface, MaterialTheme.shapes.medium)
        .border(1.dp, borderColor, MaterialTheme.shapes.medium)
        .padding(start = 16.dp, top = 8.dp, end = 8.dp, bottom = 8.dp)
    if (stacked) {
        Column(modifier = frame, horizontalAlignment = Alignment.End) {
            Box(modifier = Modifier.fillMaxWidth()) { body() }
            action()
        }
    } else {
        Row(
            modifier = frame,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(modifier = Modifier.weight(1f)) { body() }
            action()
        }
    }
}

private const val STACKED_FONT_SCALE = 1.3f
