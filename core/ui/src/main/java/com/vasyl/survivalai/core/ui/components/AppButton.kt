@file:Suppress("MatchingDeclarationName")

package com.vasyl.survivalai.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vasyl.survivalai.core.ui.theme.AppAccent
import com.vasyl.survivalai.core.ui.theme.AppBorder
import com.vasyl.survivalai.core.ui.theme.AppDanger
import com.vasyl.survivalai.core.ui.theme.AppOnAccent
import com.vasyl.survivalai.core.ui.theme.AppRaised
import com.vasyl.survivalai.core.ui.theme.AppText
import com.vasyl.survivalai.core.ui.theme.AppTextSecondary

enum class AppButtonStyle { Primary, Secondary, Text, Destructive }

/** One button for the whole app: 8dp radius, at least 48dp tall, grows with the font size. */
@Composable
fun AppButton(
    text: String,
    onClick: () -> Unit,
    style: AppButtonStyle = AppButtonStyle.Primary,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val containerColor = when (style) {
        AppButtonStyle.Primary -> AppAccent
        AppButtonStyle.Destructive -> AppDanger
        AppButtonStyle.Secondary -> AppRaised
        AppButtonStyle.Text -> Color.Transparent
    }
    val contentColor = when (style) {
        AppButtonStyle.Primary, AppButtonStyle.Destructive -> AppOnAccent
        AppButtonStyle.Secondary -> AppText
        AppButtonStyle.Text -> AppAccent
    }
    val colors = ButtonDefaults.textButtonColors(
        containerColor = containerColor,
        contentColor = contentColor,
        disabledContainerColor = if (style == AppButtonStyle.Text) containerColor else AppRaised,
        disabledContentColor = AppTextSecondary,
    )
    TextButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        colors = colors,
        border = if (style == AppButtonStyle.Secondary) BorderStroke(1.dp, AppBorder) else null,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
