package com.vasyl.survivalai.feature.maps

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vasyl.survivalai.core.ui.theme.TerraBorder
import com.vasyl.survivalai.core.ui.theme.TerraDanger
import com.vasyl.survivalai.core.ui.theme.TerraSurface
import com.vasyl.survivalai.core.ui.theme.TerraSurface2
import com.vasyl.survivalai.core.ui.theme.TerraTextMuted
import com.vasyl.survivalai.core.ui.theme.TerraTextPrimary
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
internal fun CompassWidget(
    headingDegrees: Float,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
) {
    val animatedHeading by animateFloatAsState(
        targetValue = headingDegrees,
        label = "compassHeading",
    )

    Box(
        modifier = modifier
            .size(48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(ChromeSurface)
            .border(width = 1.dp, color = ChromeBorder, shape = RoundedCornerShape(8.dp))
            .semantics(mergeDescendants = true) { contentDescription = "Compass, reset to north" }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(5.dp),
        ) {
            val radius = min(size.width, size.height) / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                color = TerraSurface2.copy(alpha = 0.08f),
                radius = radius,
                center = center,
            )
            drawCircle(
                color = TerraTextPrimary.copy(alpha = 0.35f),
                radius = radius,
                center = center,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.6f),
            )

            repeat(12) { tick ->
                val angle = Math.toRadians((tick * 30.0) - 90.0)
                val outer = Offset(
                    x = center.x + cos(angle).toFloat() * radius,
                    y = center.y + sin(angle).toFloat() * radius,
                )
                val innerRadius = if (tick % 3 == 0) radius * 0.74f else radius * 0.82f
                val inner = Offset(
                    x = center.x + cos(angle).toFloat() * innerRadius,
                    y = center.y + sin(angle).toFloat() * innerRadius,
                )
                drawLine(
                    color = if (tick % 3 == 0) TerraTextPrimary else TerraTextMuted,
                    start = inner,
                    end = outer,
                    strokeWidth = if (tick % 3 == 0) 2.2f else 1.2f,
                    cap = StrokeCap.Round,
                )
            }

            rotate(degrees = -animatedHeading, pivot = center) {
                drawLine(
                    color = TerraDanger,
                    start = center,
                    end = Offset(center.x, center.y - (radius * 0.72f)),
                    strokeWidth = 4.2f,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = TerraTextMuted,
                    start = center,
                    end = Offset(center.x, center.y + (radius * 0.52f)),
                    strokeWidth = 4.2f,
                    cap = StrokeCap.Round,
                )
                drawRect(
                    color = TerraTextPrimary.copy(alpha = 0.13f),
                    topLeft = Offset(center.x - 1f, center.y - (radius * 0.7f)),
                    size = Size(2f, radius * 1.2f),
                )
            }

            drawCircle(
                color = TerraTextPrimary,
                radius = 3.2f,
                center = center,
            )
            drawCircle(
                color = TerraSurface2,
                radius = 1.3f,
                center = center,
            )
        }

        Text(
            text = "N",
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 5.dp),
            color = TerraTextPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

private val ChromeSurface = TerraSurface
private val ChromeBorder = TerraBorder
