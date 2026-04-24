package com.vasyl.survivalai.core.ui.components.layout

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vasyl.survivalai.core.ui.R
import com.vasyl.survivalai.core.ui.theme.ConsoleSecondary
import com.vasyl.survivalai.core.ui.theme.ConsoleSurfaceHigh
import com.vasyl.survivalai.core.ui.theme.ConsoleSurfaceHighest
import com.vasyl.survivalai.core.ui.theme.LocalSpacing

/**
 * Shared tactical page header with optional telemetry readouts.
 */
@Composable
fun ConsolePageHeader(
    title: String,
    summary: String,
    modifier: Modifier = Modifier,
    eyebrow: String = "",
    badges: List<String> = emptyList(),
    telemetry: List<Pair<String, String>> = emptyList(),
    accentColor: Color = MaterialTheme.colorScheme.primary,
    showLogo: Boolean = false,
    showTitle: Boolean = true,
    prioritizeLogo: Boolean = false,
) {
    val spacing = LocalSpacing.current
    val shape = RoundedCornerShape(22.dp)

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val compactLayout = maxWidth < 760.dp

        Surface(
            modifier = Modifier.fillMaxWidth(),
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
                        .background(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    ConsoleSurfaceHighest.copy(alpha = 0.92f),
                                    ConsoleSurfaceHigh.copy(alpha = 0.98f),
                                ),
                            ),
                        ),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            brush = Brush.verticalGradient(
                                colors = listOf(accentColor.copy(alpha = 0.08f), Color.Transparent, Color.Transparent),
                            ),
                        ),
                )
                if (compactLayout) {
                    Column(
                        modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.md),
                        verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        ConsolePageHeaderMainContent(
                            eyebrow = eyebrow,
                            title = title,
                            summary = summary,
                            badges = badges,
                            accentColor = accentColor,
                            compactLayout = true,
                            showLogo = showLogo,
                            showTitle = showTitle,
                            prioritizeLogo = prioritizeLogo,
                        )
                        if (telemetry.isNotEmpty()) {
                            ConsoleHeaderTelemetryCard(
                                telemetry = telemetry,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                } else {
                    androidx.compose.foundation.layout.Row(
                        modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.md),
                        horizontalArrangement = Arrangement.spacedBy(spacing.md),
                        verticalAlignment = Alignment.Top,
                    ) {
                        ConsolePageHeaderMainContent(
                            eyebrow = eyebrow,
                            title = title,
                            summary = summary,
                            badges = badges,
                            accentColor = accentColor,
                            compactLayout = false,
                            showLogo = showLogo,
                            showTitle = showTitle,
                            prioritizeLogo = prioritizeLogo,
                            modifier = Modifier.weight(1f),
                        )
                        if (telemetry.isNotEmpty()) {
                            ConsoleHeaderTelemetryCard(
                                telemetry = telemetry,
                                modifier = Modifier.widthIn(min = 220.dp, max = 320.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConsolePageHeaderMainContent(
    eyebrow: String,
    title: String,
    summary: String,
    badges: List<String>,
    accentColor: Color,
    compactLayout: Boolean,
    showLogo: Boolean,
    showTitle: Boolean,
    prioritizeLogo: Boolean,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalSpacing.current
    val pageLabel = title.ifBlank { eyebrow.ifBlank { "Overview" } }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            Text(
                text = "INSIGHT TERRA",
                style = MaterialTheme.typography.labelLarge,
                color = accentColor,
                maxLines = 1,
            )
            Text(
                text = " - ",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = pageLabel,
                style = if (compactLayout) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        if (showTitle && eyebrow.isNotBlank() && !eyebrow.equals("INSIGHT TERRA", ignoreCase = true)) {
            Text(
                text = eyebrow,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (showLogo && prioritizeLogo) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(id = R.drawable.insight_terra_logo),
                    contentDescription = "INSIGHT TERRA",
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = if (compactLayout) 280.dp else 420.dp),
                    contentScale = ContentScale.Fit,
                )
            }
        }
        if (showLogo && !prioritizeLogo) {
            Text(
                text = pageLabel,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = if (compactLayout) 2 else 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (summary.isNotBlank()) {
            Text(
                text = summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = if (compactLayout) 3 else 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (badges.isNotEmpty()) {
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                badges.forEach { badge ->
                    ConsoleInfoBadge(label = badge)
                }
            }
        }
    }
}

@Composable
private fun ConsoleHeaderTelemetryCard(
    telemetry: List<Pair<String, String>>,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalSpacing.current

    Surface(
        color = ConsoleSurfaceHighest.copy(alpha = 0.58f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = spacing.md, vertical = spacing.sm),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            telemetry.forEach { (label, value) ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = label.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = value,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
        }
    }
}

@Composable
fun ConsoleInfoBadge(
    label: String,
    modifier: Modifier = Modifier,
    tint: Color = ConsoleSecondary,
) {
    Surface(
        modifier = modifier,
        color = tint.copy(alpha = 0.14f),
        contentColor = tint,
        shape = RoundedCornerShape(10.dp),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Text(
            text = label.uppercase(),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelSmall,
            color = tint,
        )
    }
}

/**
 * Compact telemetry strip used to surface live tactical readouts.
 */
@Composable
fun ConsoleTelemetryStrip(
    items: List<Pair<String, String>>,
    modifier: Modifier = Modifier,
) {
    val spacing = LocalSpacing.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = ConsoleSurfaceHighest.copy(alpha = 0.58f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(16.dp),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        androidx.compose.foundation.layout.Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = spacing.md, vertical = spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(spacing.lg),
        ) {
            items.forEach { (label, value) ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = label.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = value,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
        }
    }
}
