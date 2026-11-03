package com.vasyl.survivalai.core.ui.components.buttons

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.vasyl.survivalai.core.ui.components.AppButton
import com.vasyl.survivalai.core.ui.components.AppButtonStyle

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    AppButton(
        text = text,
        onClick = onClick,
        style = AppButtonStyle.Primary,
        enabled = enabled,
        modifier = modifier,
    )
}
