package com.vasyl.survivalai.core.ui.components.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.vasyl.survivalai.core.ui.theme.ConsolePrimary
import com.vasyl.survivalai.core.ui.theme.ConsoleSurface
import com.vasyl.survivalai.core.ui.theme.ConsoleSurfaceHigh
import com.vasyl.survivalai.core.ui.theme.ConsoleSurfaceHighest
import com.vasyl.survivalai.core.ui.theme.LocalSpacing

@Composable
fun FeatureCard(
    title: String,
    summary: String,
    modifier: Modifier = Modifier,
    content: @Composable (() -> Unit)? = null,
) {
    val spacing = LocalSpacing.current
    val shape = RoundedCornerShape(18.dp)
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = ConsoleSurfaceHigh.copy(alpha = 0.96f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = shape,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Box {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f),
                        shape = shape,
                    )
                    .background(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                ConsoleSurfaceHighest.copy(alpha = 0.72f),
                                ConsoleSurfaceHigh.copy(alpha = 0.94f),
                                ConsoleSurface.copy(alpha = 0.98f),
                            ),
                        ),
                    ),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                ConsolePrimary.copy(alpha = 0.08f),
                                Color.Transparent,
                                Color.Transparent,
                            ),
                        ),
                    ),
            )
            Column(
                modifier = Modifier.padding(horizontal = spacing.md, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (summary.isNotBlank()) {
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                content?.invoke()
            }
        }
    }
}
