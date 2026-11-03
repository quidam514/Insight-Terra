package com.vasyl.survivalai.feature.maps

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vasyl.survivalai.core.common.model.GpsTelemetry
import com.vasyl.survivalai.core.ui.theme.AppBorder
import com.vasyl.survivalai.core.ui.theme.AppSurface
import com.vasyl.survivalai.core.ui.theme.AppText
import com.vasyl.survivalai.core.ui.theme.AppWarning
import com.vasyl.survivalai.core.ui.theme.AppMonoFamily

@Composable
internal fun StatusPillRow(
    telemetry: GpsTelemetry,
    modifier: Modifier = Modifier,
) {
    val hasFix = telemetry.latitude != null && telemetry.longitude != null
    val coordinates = telemetry.coordinateLabel()
    val accuracy = telemetry.accuracyLabel()
    val text = "$coordinates  |  $accuracy"
    Surface(
        color = AppSurface,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, AppBorder),
        modifier = modifier,
    ) {
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(fontFamily = AppMonoFamily)) { append(coordinates) }
                append("  |  ")
                append(accuracy)
            },
            style = StatusText,
            color = if (hasFix) AppText else AppWarning,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .semantics { contentDescription = "Location status: $text" },
        )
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

private val StatusText = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium)
