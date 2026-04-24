package com.vasyl.survivalai.core.ui.components.buttons

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vasyl.survivalai.core.ui.theme.ConsolePrimary
import com.vasyl.survivalai.core.ui.theme.ConsolePrimaryBright
import com.vasyl.survivalai.core.ui.theme.ConsoleSurfaceHighest

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(14.dp)
    val backgroundBrush = if (enabled) {
        Brush.linearGradient(
            colors = listOf(ConsolePrimaryBright, ConsolePrimary),
        )
    } else {
        Brush.linearGradient(
            colors = listOf(ConsoleSurfaceHighest, ConsoleSurfaceHighest),
        )
    }

    Box(
        modifier = modifier
            .background(
                if (enabled) {
                    ConsolePrimary.copy(alpha = 0.08f)
                } else {
                    Color.Transparent
                },
                shape = RoundedCornerShape(20.dp),
            )
            .padding(2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 50.dp)
                .clip(shape)
                .background(backgroundBrush, shape)
                .border(
                    width = 0.5.dp,
                    color = if (enabled) {
                        ConsolePrimary.copy(alpha = 0.32f)
                    } else {
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)
                    },
                    shape = shape,
                )
                .clickable(
                    enabled = enabled,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick,
                )
                .padding(horizontal = 18.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                color = if (enabled) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
