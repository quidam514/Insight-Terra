@file:Suppress("MagicNumber")

package com.vasyl.survivalai.app.home

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.vasyl.survivalai.core.ui.components.appPanel
import com.vasyl.survivalai.core.ui.theme.AppAccent
import com.vasyl.survivalai.core.ui.theme.AppAccentSecondary
import com.vasyl.survivalai.core.ui.theme.AppBorder
import com.vasyl.survivalai.core.ui.theme.AppMonoFamily
import com.vasyl.survivalai.core.ui.theme.AppRaised
import com.vasyl.survivalai.core.ui.theme.AppText
import com.vasyl.survivalai.core.ui.theme.AppTextSecondary
import com.vasyl.survivalai.core.ui.theme.AppWarning
import kotlinx.coroutines.delay

private const val MINUTE_MILLIS = 60_000L
private const val FULL_STORAGE_WARNING = 0.85f

/**
 * The device summary as one prominent card: the time large, then battery and storage with thin bars
 * that use the real values, then the location. Anything unknown is left out.
 */
@Composable
internal fun DeviceHero(uiState: HomeUiState, status: HomeDeviceStatus, modifier: Modifier = Modifier) {
    val items = deviceSummaryItems(status, uiState).associateBy { it.id }
    if (items.isEmpty()) return
    Column(
        modifier = modifier
            .fillMaxWidth()
            .appPanel(MaterialTheme.shapes.large, accentEdge = true)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items["time"]?.let { time -> HeroClock(time.value, status.dateLabel) }
        if (items.containsKey("battery") || items.containsKey("storage")) {
            if (items.containsKey("time")) HorizontalDivider(color = AppBorder)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                items["battery"]?.let {
                    val level = status.batteryPercent?.let { percent -> percent / 100f }
                    DeviceMeter(it, level, AppAccentSecondary, Modifier.weight(1f))
                }
                items["storage"]?.let {
                    val used = uiState.storageUsedFraction
                    val color = if ((used ?: 0f) > FULL_STORAGE_WARNING) AppWarning else AppAccent
                    DeviceMeter(it, used, color, Modifier.weight(1f))
                }
            }
        }
        items["location"]?.let { HeroLocation(it, uiState.location.coordinateLabel != null) }
    }
}

/** A large, light-weight clock with the date beneath it. */
@Composable
private fun HeroClock(time: String, date: String?) {
    Column(
        modifier = Modifier.testTag("home_device_time").semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = time,
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = 64.sp,
                lineHeight = 68.sp,
                fontWeight = FontWeight.Light,
            ),
            color = AppText,
        )
        date?.let { Text(text = it, style = MaterialTheme.typography.bodyMedium, color = AppTextSecondary) }
    }
}

@Composable
private fun HeroLocation(location: DeviceSummaryItem, hasFix: Boolean) {
    Column(
        modifier = Modifier.testTag("home_device_location").semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(text = location.label, style = MaterialTheme.typography.bodySmall, color = AppTextSecondary)
        Text(
            text = location.value,
            style = MaterialTheme.typography.titleMedium.let {
                if (hasFix) it.copy(fontFamily = AppMonoFamily, fontWeight = FontWeight.Normal) else it
            },
            color = AppText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DeviceMeter(item: DeviceSummaryItem, fraction: Float?, color: Color, modifier: Modifier) {
    Column(
        modifier = modifier.testTag("home_device_${item.id}").semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(text = item.label, style = MaterialTheme.typography.bodySmall, color = AppTextSecondary)
        Text(
            text = item.value,
            style = MaterialTheme.typography.titleMedium,
            color = AppText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (fraction != null) ThinBar(fraction, color)
    }
}

/** A 4dp track with a solid fill. */
@Composable
internal fun ThinBar(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(4.dp)
            .background(AppRaised, MaterialTheme.shapes.extraSmall),
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .background(color, MaterialTheme.shapes.extraSmall),
        )
    }
}

/** Clock and battery, read while the screen is shown. */
@Composable
internal fun rememberHomeDeviceStatus(): HomeDeviceStatus {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var time by remember { mutableStateOf<String?>(null) }
    var date by remember { mutableStateOf<String?>(null) }
    var battery by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val now = System.currentTimeMillis()
                time = formatHomeTime(now)
                date = formatHomeDate(now)
                delay(MINUTE_MILLIS - now % MINUTE_MILLIS + 50L)
            }
        }
    }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                battery = intent.batteryPercent()
            }
        }
        val sticky = ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        battery = sticky?.batteryPercent()
        onDispose { context.unregisterReceiver(receiver) }
    }
    return HomeDeviceStatus(timeLabel = time, dateLabel = date, batteryPercent = battery)
}

private fun Intent.batteryPercent(): Int? =
    batteryPercentOf(getIntExtra(BatteryManager.EXTRA_LEVEL, -1), getIntExtra(BatteryManager.EXTRA_SCALE, -1))
