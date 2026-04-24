package com.vasyl.survivalai.feature.maps

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vasyl.survivalai.core.common.model.GpsTelemetry

@Composable
internal fun StatusPillRow(
    telemetry: GpsTelemetry,
    modifier: Modifier = Modifier,
) {
    val hasFix = telemetry.latitude != null && telemetry.longitude != null
    val fixColor = if (hasFix) Color(0xFF57D39B) else Color(0xFFF2C15C)
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatusPill {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(fixColor)
                    .width(8.dp)
                    .height(8.dp),
            )
            Text(
                text = telemetry.coordinateLabel(),
                style = PillPrimaryText,
                color = OverlayTextPrimary,
                maxLines = 1,
            )
        }
        StatusPill {
            GpsSignalBars(
                filledBars = telemetry.signalBars(),
                activeColor = if (hasFix) Color(0xFF9CE5C4) else Color(0xFFF2C15C),
            )
            Text(
                text = telemetry.accuracyLabel(),
                style = PillSecondaryText,
                color = OverlayTextSecondary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun StatusPill(
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(OverlaySurface)
            .border(width = 1.dp, color = OverlayBorder, shape = RoundedCornerShape(20.dp))
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
private fun GpsSignalBars(
    filledBars: Int,
    activeColor: Color,
) {
    Canvas(
        modifier = Modifier
            .width(18.dp)
            .height(14.dp),
    ) {
        val barWidth = size.width / 6f
        repeat(4) { index ->
            val heightFactor = 0.35f + (index * 0.18f)
            val left = index * (barWidth + barWidth / 2f)
            val top = size.height * (1f - heightFactor)
            drawRoundRect(
                color = if (index < filledBars) activeColor else Color(0x40FFFFFF),
                topLeft = androidx.compose.ui.geometry.Offset(left, top),
                size = androidx.compose.ui.geometry.Size(barWidth, size.height - top),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(2f, 2f),
            )
        }
    }
}

private fun GpsTelemetry.coordinateLabel(): String {
    val latitudeValue = latitude ?: return "Searching"
    val longitudeValue = longitude ?: return "Searching"
    return formatCoordinates(latitudeValue, longitudeValue)
}

private fun GpsTelemetry.accuracyLabel(): String = when {
    accuracyMeters != null -> {
        val accuracy = checkNotNull(accuracyMeters)
        String.format(java.util.Locale.US, "+/- %.1f m", accuracy)
    }
    permissionGranted && providerEnabled -> "Searching"
    !permissionGranted -> "Location off"
    else -> statusLabel.ifBlank { "Searching" }
}

private fun GpsTelemetry.signalBars(): Int {
    val accuracy = accuracyMeters
    return when {
    !permissionGranted || !providerEnabled -> 0
    accuracy == null && trackingActive -> 1
    accuracy == null -> 0
    accuracy <= 4f -> 4
    accuracy <= 9f -> 3
    accuracy <= 20f -> 2
    accuracy <= 50f -> 1
    satellitesUsed >= 4 -> 2
    satellitesUsed >= 1 -> 1
    else -> 0
}
}

private val OverlaySurface = Color(0xE60C1018)
private val OverlayBorder = Color(0x1FFFFFFF)
private val OverlayTextPrimary = Color(0xDFF4FBFF)
private val OverlayTextSecondary = Color(0xBFF4FBFF)
private val PillPrimaryText = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Medium)
private val PillSecondaryText = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Normal)
