@file:Suppress("MagicNumber")

package com.vasyl.survivalai.app.home

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.vasyl.survivalai.core.ui.theme.AppAccent
import com.vasyl.survivalai.core.ui.theme.AppBackground
import com.vasyl.survivalai.core.ui.theme.AppTextSecondary
import kotlin.math.min

private const val STATIC_TIME_SECONDS = 6.0
private const val MAX_STEP_SECONDS = 0.5
private const val TICK_MILLIS = 250L
private const val LINK_DISTANCE_DP = 84f
private const val LINK_ALPHA = 0.11f
private const val NODE_ALPHA = 0.2f

private fun meshShouldAnimate(context: Context): Boolean {
    val scaleOn = Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
    ) > 0f
    val powerSave = context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true
    return scaleOn && !powerSave
}

/**
 * A very slow, quiet texture behind Home: a few points joined by faint lines when close, drawn on
 * the flat background with Canvas only. Content sits on solid surfaces above it. It pauses while the
 * screen is below STARTED and stays a single still frame when the system animation scale is 0 or
 * battery saver is on. It ticks at 4Hz from a plain Handler instead of the frame clock, so it never
 * keeps Compose busy.
 */
@Composable
internal fun HomeMeshBackground(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val animated = remember { meshShouldAnimate(context) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val time = remember { mutableDoubleStateOf(STATIC_TIME_SECONDS) }

    if (animated) {
        DisposableEffect(lifecycle) {
            val handler = Handler(Looper.getMainLooper())
            var last = SystemClock.uptimeMillis()
            val tick = object : Runnable {
                override fun run() {
                    val now = SystemClock.uptimeMillis()
                    // A long gap (resume, jank) never makes the points jump.
                    time.doubleValue += min((now - last) / 1000.0, MAX_STEP_SECONDS)
                    last = now
                    handler.postDelayed(this, TICK_MILLIS)
                }
            }
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_START -> {
                        last = SystemClock.uptimeMillis()
                        handler.removeCallbacks(tick)
                        handler.postDelayed(tick, TICK_MILLIS)
                    }
                    Lifecycle.Event.ON_STOP -> handler.removeCallbacks(tick)
                    else -> Unit
                }
            }
            lifecycle.addObserver(observer)
            onDispose {
                lifecycle.removeObserver(observer)
                handler.removeCallbacks(tick)
            }
        }
    }

    Canvas(modifier = modifier.fillMaxSize().clipToBounds()) {
        drawRect(AppBackground)
        val positions = meshPositions(time.doubleValue)
        val maxDistance = LINK_DISTANCE_DP.dp.toPx()
        val lineWidth = 0.75.dp.toPx()
        forEachMeshLink(positions, size.width, size.height, maxDistance) { a, b, distance ->
            drawLine(
                color = AppAccent.copy(alpha = LINK_ALPHA * meshLinkStrength(distance, maxDistance)),
                start = Offset(positions[a * 2] * size.width, positions[a * 2 + 1] * size.height),
                end = Offset(positions[b * 2] * size.width, positions[b * 2 + 1] * size.height),
                strokeWidth = lineWidth,
            )
        }
        val radius = 1.5.dp.toPx()
        for (index in 0 until positions.size / 2) {
            drawCircle(
                color = AppTextSecondary.copy(alpha = NODE_ALPHA),
                radius = radius,
                center = Offset(positions[index * 2] * size.width, positions[index * 2 + 1] * size.height),
            )
        }
    }
}
