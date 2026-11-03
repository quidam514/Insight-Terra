package com.vasyl.survivalai.core.ui.components.inputs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.vasyl.survivalai.core.ui.theme.AppAccent
import com.vasyl.survivalai.core.ui.theme.AppBorder
import com.vasyl.survivalai.core.ui.theme.AppDanger
import com.vasyl.survivalai.core.ui.theme.AppSurface
import com.vasyl.survivalai.core.ui.theme.AppText
import com.vasyl.survivalai.core.ui.theme.AppTextSecondary

/**
 * Text input with its label above the field; the border turns Danger only when [isError]. The label
 * and field share one semantics node, so TalkBack announces the label together with the value.
 * A field with a trailing action keeps separate nodes so that the action stays reachable.
 */
@Composable
@Suppress("LongParameterList", "LongMethod")
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = false,
    enabled: Boolean = true,
    placeholder: String = "",
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    isError: Boolean = false,
    trailingIcon: (@Composable () -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    Column(
        modifier = modifier.semantics(mergeDescendants = trailingIcon == null) {},
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = AppTextSecondary,
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            isError = isError,
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    // With a trailing action the label cannot merge, so name an empty field itself.
                    // Once it has text the typed value is what TalkBack must read, so no override.
                    if (trailingIcon != null && value.isEmpty()) {
                        Modifier.semantics { contentDescription = label }
                    } else {
                        Modifier
                    },
                ),
            placeholder = placeholder.takeIf(String::isNotBlank)?.let { hint ->
                {
                    Text(
                        text = hint,
                        style = MaterialTheme.typography.bodyLarge,
                        color = AppTextSecondary,
                    )
                }
            },
            trailingIcon = trailingIcon,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            singleLine = singleLine,
            minLines = minLines,
            maxLines = maxLines,
            shape = MaterialTheme.shapes.medium,
            textStyle = MaterialTheme.typography.bodyLarge,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = AppSurface,
                unfocusedContainerColor = AppSurface,
                disabledContainerColor = AppSurface,
                errorContainerColor = AppSurface,
                focusedBorderColor = AppAccent,
                unfocusedBorderColor = AppBorder,
                disabledBorderColor = AppBorder,
                errorBorderColor = AppDanger,
                focusedTextColor = AppText,
                unfocusedTextColor = AppText,
                disabledTextColor = AppTextSecondary,
                errorTextColor = AppText,
                focusedPlaceholderColor = AppTextSecondary,
                unfocusedPlaceholderColor = AppTextSecondary,
                disabledPlaceholderColor = AppTextSecondary,
                errorPlaceholderColor = AppTextSecondary,
                cursorColor = AppAccent,
                errorCursorColor = AppDanger,
            ),
        )
    }
}
