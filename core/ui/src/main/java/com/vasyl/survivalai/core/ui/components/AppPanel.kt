@file:Suppress("MagicNumber")

package com.vasyl.survivalai.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.vasyl.survivalai.core.ui.theme.AppAccent
import com.vasyl.survivalai.core.ui.theme.AppBorder
import com.vasyl.survivalai.core.ui.theme.AppRaised
import com.vasyl.survivalai.core.ui.theme.AppShapes
import com.vasyl.survivalai.core.ui.theme.AppSurface

/**
 * The only place in the app that builds gradients. Every panel, bar and card goes through these
 * helpers, so depth stays subtle and consistent: a barely-there vertical shade on the surface and
 * thin luminous lines that fade out at both ends.
 */
private val LuminousLine = listOf(Color.Transparent, AppAccent.copy(alpha = 0.85f), Color.Transparent)

/** A surface with a soft vertical shade, a 1dp cool border and, optionally, a luminous top edge. */
fun Modifier.appPanel(shape: Shape = AppShapes.large, accentEdge: Boolean = false): Modifier = this
    .clip(shape)
    .background(Brush.verticalGradient(listOf(AppRaised, AppSurface)), shape)
    .border(1.dp, AppBorder, shape)
    .drawWithContent {
        drawContent()
        if (accentEdge) {
            drawRect(
                brush = Brush.horizontalGradient(LuminousLine),
                size = Size(size.width, 1.dp.toPx()),
            )
        }
    }

/** A 1dp line that glows in the middle and fades at both ends, used between bars and content. */
@Composable
fun AppHairline(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Brush.horizontalGradient(listOf(AppBorder, AppAccent.copy(alpha = 0.55f), AppBorder))),
    )
}
