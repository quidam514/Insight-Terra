@file:Suppress("MagicNumber")

package com.vasyl.survivalai.core.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vasyl.survivalai.core.ui.theme.AppBackground
import com.vasyl.survivalai.core.ui.theme.TerraAccent
import com.vasyl.survivalai.core.ui.theme.TerraBgBase
import com.vasyl.survivalai.core.ui.theme.TerraBgForest
import com.vasyl.survivalai.core.ui.theme.TerraBgMidnight

private val EaseInOutSineApprox = CubicBezierEasing(0.37f, 0f, 0.63f, 1f)

enum class TerraScreenGradient {
    Default,
    Maps,
    Mesh,
}

fun terraScreenBrush(gradient: TerraScreenGradient = TerraScreenGradient.Default): Brush = when (gradient) {
    TerraScreenGradient.Default -> Brush.linearGradient(
        colorStops = arrayOf(
            0.00f to TerraBgBase,
            0.60f to TerraBgMidnight,
            1.00f to Color(0xFF111A16),
        ),
        start = Offset.Zero,
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
    )

    TerraScreenGradient.Maps -> Brush.linearGradient(
        colorStops = arrayOf(
            0.00f to TerraBgForest,
            0.55f to TerraBgMidnight,
            1.00f to Color(0xFF111620),
        ),
        start = Offset.Zero,
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
    )

    TerraScreenGradient.Mesh -> Brush.linearGradient(
        colorStops = arrayOf(
            0.00f to TerraBgBase,
            0.70f to TerraBgMidnight,
            1.00f to TerraBgMidnight,
        ),
        start = Offset.Zero,
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
    )
}

fun terraCardBrush(): Brush = Brush.linearGradient(
    colors = listOf(Color(0xB81E2330), Color(0xB5141A24)),
    start = Offset.Zero,
    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
)

fun terraGlassBrush(): Brush = Brush.linearGradient(
    colors = listOf(Color(0x0FFFFFFF), Color(0x05FFFFFF)),
    start = Offset.Zero,
    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
)

fun terraAccentTealBrush(): Brush = Brush.linearGradient(
    colors = listOf(Color(0xFF00E5A0), Color(0xFF00C4B4)),
    start = Offset.Zero,
    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
)

fun Modifier.terraGlassCard(
    shape: Shape = RoundedCornerShape(16.dp),
): Modifier = this
    .clip(shape)
    .background(terraCardBrush(), shape)
    .border(
        width = 1.dp,
        brush = Brush.linearGradient(listOf(Color(0x12FFFFFF), Color(0x05FFFFFF))),
        shape = shape,
    )

@Composable
fun TerraScreenBackground(
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") gradient: TerraScreenGradient = TerraScreenGradient.Default,
    content: @Composable BoxScope.() -> Unit,
) {
    // Flat Background: the gradient parameter is kept only until screens migrate off it.
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AppBackground),
    ) {
        content()
    }
}

@Composable
fun TerraNoiseOverlay(
    modifier: Modifier = Modifier,
    alpha: Float = 0.03f,
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val step = 9.dp.toPx().coerceAtLeast(1f)
        var y = 0f
        var row = 0
        while (y < size.height) {
            var x = (row % 3) * step / 3f
            var col = 0
            while (x < size.width) {
                val seed = ((row * 31 + col * 17) % 11) / 11f
                drawCircle(
                    color = Color.White.copy(alpha = alpha * (0.35f + seed)),
                    radius = 0.42.dp.toPx(),
                    center = Offset(x, y),
                )
                x += step
                col += 1
            }
            y += step
            row += 1
        }
    }
}

@Composable
fun PulsingStatusDot(
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 7.dp,
    periodMillis: Int = 900,
) {
    val pulseAnim = rememberInfiniteTransition(label = "terra_status_dot")
    val scale by pulseAnim.animateFloat(
        initialValue = 1f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(periodMillis, easing = EaseInOutSineApprox),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "scale",
    )
    val alpha by pulseAnim.animateFloat(
        initialValue = 1f,
        targetValue = 0.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(periodMillis),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "alpha",
    )
    Box(
        modifier = modifier
            .scale(scale)
            .alpha(alpha)
            .size(size)
            .clip(CircleShape)
            .background(color),
    )
}

@Composable
fun ShimmerOverlay(
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "terra_shimmer")
    val translate by transition.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(tween(1200)),
        label = "translate",
    )
    Canvas(modifier = modifier) {
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0x00FFFFFF), Color(0x14FFFFFF), Color(0x00FFFFFF)),
                start = Offset(translate * size.width, 0f),
                end = Offset((translate + 1f) * size.width, size.height),
            ),
        )
    }
}

@Composable
fun TerraGlowHalo(
    modifier: Modifier = Modifier,
    color: Color = TerraAccent,
) {
    Box(
        modifier = modifier
            .background(
                Brush.radialGradient(
                    colors = listOf(color.copy(alpha = 0.10f), color.copy(alpha = 0f)),
                ),
                shape = CircleShape,
            ),
    )
}
