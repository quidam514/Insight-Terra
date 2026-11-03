@file:Suppress("MatchingDeclarationName")

package com.vasyl.survivalai.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vasyl.survivalai.core.ui.theme.AppDanger
import com.vasyl.survivalai.core.ui.theme.AppRaised
import com.vasyl.survivalai.core.ui.theme.AppTextSecondary
import com.vasyl.survivalai.core.ui.theme.AppWarning

enum class AppBadgeTone { Neutral, Warning, Danger }

internal fun AppBadgeTone.color(): Color = when (this) {
    AppBadgeTone.Neutral -> AppTextSecondary
    AppBadgeTone.Warning -> AppWarning
    AppBadgeTone.Danger -> AppDanger
}

/** Small status label: 6dp radius, tone shown by the text colour only. */
@Composable
fun AppBadge(
    text: String,
    tone: AppBadgeTone = AppBadgeTone.Neutral,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = tone.color(),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .background(AppRaised, MaterialTheme.shapes.small)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}
