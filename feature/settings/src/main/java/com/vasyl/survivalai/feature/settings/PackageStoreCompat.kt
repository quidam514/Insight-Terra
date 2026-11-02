@file:Suppress("MagicNumber", "MaxLineLength")

package com.vasyl.survivalai.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.vasyl.survivalai.core.common.model.PackStoreSummary
import com.vasyl.survivalai.core.ui.theme.AppBorder
import com.vasyl.survivalai.core.ui.theme.AppSurface
import com.vasyl.survivalai.core.ui.theme.TerraAccent
import com.vasyl.survivalai.core.ui.theme.TerraBase
import com.vasyl.survivalai.core.ui.theme.TerraBorder
import com.vasyl.survivalai.core.ui.theme.TerraBorderSubtle
import com.vasyl.survivalai.core.ui.theme.TerraDanger
import com.vasyl.survivalai.core.ui.theme.TerraInfo
import com.vasyl.survivalai.core.ui.theme.TerraPurple
import com.vasyl.survivalai.core.ui.theme.TerraSurface
import com.vasyl.survivalai.core.ui.theme.TerraSurface2
import com.vasyl.survivalai.core.ui.theme.TerraTextMuted
import com.vasyl.survivalai.core.ui.theme.TerraTextPrimary
import com.vasyl.survivalai.core.ui.theme.TerraTextSecondary
import com.vasyl.survivalai.core.ui.theme.TerraWarn

// Temporary home for what the Downloads screen (PackageStoreScreen) still uses from the old settings
// palette. Task 6 rebuilds that screen on the shared components and deletes this file.

internal val SettingsBg = TerraBase
internal val SettingsSurface = TerraSurface
internal val SettingsElevated = TerraSurface2
internal val SettingsDivider = TerraBorderSubtle
internal val SettingsBorder = TerraBorder
internal val SettingsTextPrimary = TerraTextPrimary
internal val SettingsTextSecondary = TerraTextSecondary
internal val SettingsTextMuted = TerraTextMuted
internal val SettingsAccentTeal = TerraAccent
internal val SettingsAccentBlue = TerraInfo
internal val SettingsAccentViolet = TerraPurple
internal val SettingsAccentEmerald = TerraAccent
internal val SettingsAccentAmber = TerraWarn
internal val SettingsAccentCoral = TerraDanger

@Composable
internal fun SettingsHeaderBar(
    title: String,
    onBack: (() -> Unit)? = null,
) {
    SettingsCard(padding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (onBack != null) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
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
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = SettingsTextPrimary)
        }
    }
}

@Composable
internal fun SettingsCard(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(vertical = 4.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(AppSurface, MaterialTheme.shapes.large)
            .border(1.dp, AppBorder, MaterialTheme.shapes.large)
            .padding(padding),
        content = content,
    )
}

@Composable
internal fun AccentIconCircle(
    accent: Color,
    background: Color,
    icon: ImageVector,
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
