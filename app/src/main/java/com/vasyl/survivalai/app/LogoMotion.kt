@file:Suppress("MagicNumber")

package com.vasyl.survivalai.app

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.content.Context
import android.os.PowerManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.PI
import kotlin.math.sin

private const val BREATHE_TICK_MILLIS = 100L
private const val BREATHE_PERIOD_SECONDS = 8.0
private const val BREATHE_DEPTH = 0.12f
private const val SETTLE_START_SCALE = 0.96f

internal fun logoBreatheAlpha(seconds: Double): Float =
    1f - BREATHE_DEPTH * (0.5f + 0.5f * sin(2.0 * PI * seconds / BREATHE_PERIOD_SECONDS).toFloat())

private fun logoMotionAllowed(context: Context): Boolean {
    val scaleOn = Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
    ) > 0f
    val powerSave = context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true
    return scaleOn && !powerSave
}

/**
 * Calm motion for the Home logo: one fade-in with a slight settle when [active] turns on, then a very
 * slow opacity breathe. The loop is a plain Handler that stops below STARTED, and everything is
 * skipped when animations are off, so nothing keeps Compose busy. The graphicsLayer reads state
 * inside its lambda, so a tick redraws only the layer.
 */
@Composable
internal fun rememberLogoMotion(active: Boolean): Modifier {
    val context = LocalContext.current
    val allowed = remember { logoMotionAllowed(context) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val intro = remember { Animatable(if (allowed) 0f else 1f) }
    val breathe = remember { mutableFloatStateOf(1f) }

    LaunchedEffect(active, allowed) {
        if (active && allowed) {
            intro.snapTo(0f)
            intro.animateTo(1f, tween(durationMillis = 700, easing = FastOutSlowInEasing))
        } else {
            intro.snapTo(1f)
        }
    }
    if (active && allowed) {
        DisposableEffect(lifecycle) {
            val handler = Handler(Looper.getMainLooper())
            val start = SystemClock.uptimeMillis()
            val tick = object : Runnable {
                override fun run() {
                    breathe.floatValue = logoBreatheAlpha((SystemClock.uptimeMillis() - start) / 1000.0)
                    handler.postDelayed(this, BREATHE_TICK_MILLIS)
                }
            }
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_START -> {
                        handler.removeCallbacks(tick)
                        handler.postDelayed(tick, BREATHE_TICK_MILLIS)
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
    return Modifier.graphicsLayer {
        val progress = intro.value
        alpha = progress * (if (active && allowed) breathe.floatValue else 1f)
        val scale = SETTLE_START_SCALE + (1f - SETTLE_START_SCALE) * progress
        scaleX = scale
        scaleY = scale
    }
}
