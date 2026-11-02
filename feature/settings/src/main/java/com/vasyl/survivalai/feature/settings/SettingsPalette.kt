@file:Suppress("MagicNumber", "TooManyFunctions", "MaxLineLength")

package com.vasyl.survivalai.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vasyl.survivalai.core.common.model.PackStoreSummary
import com.vasyl.survivalai.core.ui.components.TerraScreenBackground
import com.vasyl.survivalai.core.ui.components.terraGlassCard
import com.vasyl.survivalai.core.ui.theme.TerraAccent
import com.vasyl.survivalai.core.ui.theme.TerraBase
import com.vasyl.survivalai.core.ui.theme.TerraBorder
import com.vasyl.survivalai.core.ui.theme.TerraBorderSubtle
import com.vasyl.survivalai.core.ui.theme.TerraDanger
import com.vasyl.survivalai.core.ui.theme.TerraInfo
import com.vasyl.survivalai.core.ui.theme.TerraOnAccent
import com.vasyl.survivalai.core.ui.theme.TerraPurple
import com.vasyl.survivalai.core.ui.theme.TerraSurface
import com.vasyl.survivalai.core.ui.theme.TerraSurface2
import com.vasyl.survivalai.core.ui.theme.TerraTextMuted
import com.vasyl.survivalai.core.ui.theme.TerraTextPrimary
import com.vasyl.survivalai.core.ui.theme.TerraTextSecondary
import com.vasyl.survivalai.core.ui.theme.TerraWarn

internal val SettingsBg = TerraBase
internal val SettingsSurface = TerraSurface
internal val SettingsElevated = TerraSurface2
internal val SettingsDivider = TerraBorderSubtle
internal val SettingsBorder = TerraBorder
internal val SettingsTextPrimary = TerraTextPrimary
internal val SettingsTextSecondary = TerraTextSecondary
internal val SettingsTextMuted = TerraTextMuted
internal val SettingsTextDisabled = TerraTextMuted
internal val SettingsAccentTeal = TerraAccent
internal val SettingsAccentBlue = TerraInfo
internal val SettingsAccentViolet = TerraPurple
internal val SettingsAccentEmerald = TerraAccent
internal val SettingsAccentAmber = TerraWarn
internal val SettingsAccentCoral = TerraDanger

@Composable
internal fun SettingsScreenScaffold(
    content: @Composable ColumnScope.() -> Unit,
) {
    TerraScreenBackground {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

@Composable
internal fun SettingsHeaderBar(
    title: String,
    onBack: (() -> Unit)? = null,
    onHome: (() -> Unit)? = null,
) {
    SettingsCard(
        padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (onBack != null) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(SettingsElevated, RoundedCornerShape(12.dp))
                            .clickable(onClick = onBack),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back",
                            tint = SettingsTextPrimary,
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "Insight Terra",
                        color = SettingsAccentTeal,
                        fontSize = 11.sp,
                        letterSpacing = 1.2.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = title,
                        color = SettingsTextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
            if (onHome != null) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(SettingsElevated, RoundedCornerShape(12.dp))
                        .clickable(onClick = onHome),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Home,
                        contentDescription = "Home",
                        tint = SettingsTextPrimary,
                    )
                }
            } else {
                Surface(
                    color = SettingsAccentEmerald.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Text(
                        text = "SYS.READY",
                        color = SettingsAccentEmerald,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
internal fun SettingsSectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        color = SettingsTextSecondary,
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 1.4.sp,
        modifier = Modifier.padding(top = 24.dp, bottom = 8.dp),
    )
}

@Composable
internal fun SettingsCard(
    modifier: Modifier = Modifier,
    padding: androidx.compose.foundation.layout.PaddingValues = androidx.compose.foundation.layout.PaddingValues(vertical = 4.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Color.Transparent,
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Box(
            modifier = Modifier
                .terraGlassCard()
                .padding(padding),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 0.dp),
                content = content,
            )
        }
    }
}

@Composable
internal fun SettingsDivider() {
    HorizontalDivider(color = SettingsDivider, thickness = 1.dp)
}

@Composable
internal fun SettingsToggleRow(
    title: String,
    checked: Boolean,
    onToggle: () -> Unit,
    subtitle: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 62.dp)
            .clickable(onClick = onToggle)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                color = SettingsTextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = SettingsTextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = TerraOnAccent,
                checkedTrackColor = SettingsAccentTeal,
                uncheckedThumbColor = SettingsTextMuted,
                uncheckedTrackColor = SettingsElevated,
                uncheckedBorderColor = Color.Transparent,
                checkedBorderColor = Color.Transparent,
            ),
        )
    }
}

@Composable
internal fun SettingsValueRow(
    title: String,
    value: String,
    onClick: () -> Unit,
    subtitle: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 62.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                color = SettingsTextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = SettingsTextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = value,
                color = SettingsTextSecondary,
                fontSize = 13.sp,
            )
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = SettingsTextMuted,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
internal fun AccentIconCircle(
    accent: Color,
    background: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(44.dp)
            .background(background, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
internal fun PressablePrimaryButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val background = when {
        !enabled -> SettingsElevated
        pressed -> SettingsAccentTeal
        else -> SettingsAccentTeal
    }
    val contentColor = if (enabled) SettingsBg else SettingsTextDisabled

    Surface(
        modifier = modifier
            .height(52.dp)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
        color = background,
        shape = RoundedCornerShape(14.dp),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = text,
                color = contentColor,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

internal fun estimateParamsLabel(fileName: String): String {
    val normalized = fileName.lowercase()
    val match = Regex("""(\d+(?:\.\d+)?)\s*b""").find(normalized)
    return match?.groupValues?.getOrNull(1)?.let { value ->
        val numeric = value.toDoubleOrNull()
        when {
            numeric == null -> ""
            numeric % 1.0 == 0.0 -> "${numeric.toInt()}B"
            else -> "${value}B"
        }
    }.orEmpty()
}

internal fun storePackSizeLaneLabel(pack: PackStoreSummary): String {
    val normalized = buildString {
        append(pack.title.lowercase())
        append(' ')
        append(pack.fileName.lowercase())
        append(' ')
        append(pack.tags.joinToString(" ").lowercase())
    }
    return when {
        "nano" in normalized || pack.sizeBytes in 1L..900_000_000L -> "Nano"
        "mini" in normalized || pack.sizeBytes in 900_000_001L..2_200_000_000L -> "Mini"
        "small" in normalized || pack.sizeBytes in 2_200_000_001L..4_500_000_000L -> "Small"
        else -> "Expanded"
    }
}
