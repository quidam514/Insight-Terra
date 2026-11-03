package com.vasyl.survivalai.app

import android.os.SystemClock
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.vasyl.survivalai.core.ui.R as UiR
import com.vasyl.survivalai.core.ui.theme.AppAccent
import com.vasyl.survivalai.core.ui.theme.AppBackground
import kotlinx.coroutines.delay

internal const val SplashMinimumMillis = 700L
private const val SplashMarkFadeMillis = 200
private const val SplashLineMillis = 400
private const val SplashPollMillis = 16L
private const val SplashLineWidthDp = 96

/** The splash waits for preferences and nothing else, and is skipped at once when system animations are off. */
internal fun splashCanExit(elapsedMillis: Long, preferencesLoaded: Boolean, animationsEnabled: Boolean): Boolean =
    preferencesLoaded && (!animationsEnabled || elapsedMillis >= SplashMinimumMillis)

internal enum class RootStage { Splash, Onboarding, Shell }

/** Nothing but the splash may show before preferences load, including after a process-death restore. */
internal fun rootStageFor(
    splashFinished: Boolean,
    preferencesLoaded: Boolean,
    onboardingComplete: Boolean,
): RootStage = when {
    !splashFinished || shouldShowStartupLoading(preferencesLoaded) -> RootStage.Splash
    shouldShowOnboarding(preferencesLoaded, onboardingComplete) -> RootStage.Onboarding
    else -> RootStage.Shell
}

/** [skipHold] is for a restored session: no motion, leave as soon as preferences are ready. */
@Composable
fun StartupSplash(preferencesLoaded: Boolean, skipHold: Boolean = false, onFinished: () -> Unit) {
    val context = LocalContext.current
    val animationsEnabled = remember {
        !skipHold &&
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }
    val currentLoaded by rememberUpdatedState(preferencesLoaded)
    val currentOnFinished by rememberUpdatedState(onFinished)
    val markAlpha = remember { Animatable(if (animationsEnabled) 0f else 1f) }
    val lineProgress = remember { Animatable(if (animationsEnabled) 0f else 1f) }

    LaunchedEffect(Unit) {
        if (animationsEnabled) markAlpha.animateTo(1f, tween(SplashMarkFadeMillis))
    }
    LaunchedEffect(Unit) {
        if (animationsEnabled) lineProgress.animateTo(1f, tween(SplashLineMillis))
    }
    LaunchedEffect(Unit) {
        val start = SystemClock.uptimeMillis()
        while (!splashCanExit(SystemClock.uptimeMillis() - start, currentLoaded, animationsEnabled)) {
            delay(SplashPollMillis)
        }
        currentOnFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppBackground),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = painterResource(id = UiR.drawable.insight_terra_logo_wordmark),
                contentDescription = null,
                modifier = Modifier
                    .size(width = 220.dp, height = 99.dp)
                    .alpha(markAlpha.value),
            )
            Spacer(Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .width(SplashLineWidthDp.dp * lineProgress.value)
                    .height(1.dp)
                    .background(AppAccent),
            )
        }
    }
}
