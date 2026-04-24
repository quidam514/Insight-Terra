package com.vasyl.survivalai.core.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.ImageVector.Builder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object AppIcons {
    val Agent: ImageVector
        get() {
            if (_agent != null) {
                return _agent!!
            }
            _agent = Builder(
                name = "Agent",
                defaultWidth = 24.dp,
                defaultHeight = 24.dp,
                viewportWidth = 24f,
                viewportHeight = 24f,
            ).apply {
                path(
                    fill = SolidColor(Color(0x00000000)),
                    stroke = SolidColor(Color(0xFF000000)),
                    strokeLineWidth = 1.75f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                    pathFillType = PathFillType.NonZero,
                ) {
                    moveTo(12f, 5.5f)
                    lineTo(12f, 7.2f)
                    moveTo(8.1f, 9.2f)
                    lineTo(9.35f, 10.45f)
                    moveTo(15.9f, 9.2f)
                    lineTo(14.65f, 10.45f)
                    moveTo(7.8f, 14.8f)
                    lineTo(9.2f, 13.6f)
                    moveTo(16.2f, 14.8f)
                    lineTo(14.8f, 13.6f)
                    moveTo(12f, 18.5f)
                    lineTo(12f, 16.8f)
                    moveTo(9.9f, 12f)
                    curveTo(9.9f, 10.84f, 10.84f, 9.9f, 12f, 9.9f)
                    curveTo(13.16f, 9.9f, 14.1f, 10.84f, 14.1f, 12f)
                    curveTo(14.1f, 13.16f, 13.16f, 14.1f, 12f, 14.1f)
                    curveTo(10.84f, 14.1f, 9.9f, 13.16f, 9.9f, 12f)
                    close()
                    moveTo(12f, 3.75f)
                    curveTo(16.56f, 3.75f, 20.25f, 7.44f, 20.25f, 12f)
                    curveTo(20.25f, 16.56f, 16.56f, 20.25f, 12f, 20.25f)
                    curveTo(7.44f, 20.25f, 3.75f, 16.56f, 3.75f, 12f)
                    curveTo(3.75f, 7.44f, 7.44f, 3.75f, 12f, 3.75f)
                    close()
                }
            }.build()
            return _agent!!
        }
}

private var _agent: ImageVector? = null
