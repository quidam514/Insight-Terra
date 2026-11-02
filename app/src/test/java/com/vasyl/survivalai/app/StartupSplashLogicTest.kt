package com.vasyl.survivalai.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StartupSplashLogicTest {
    @Test
    fun waitsForPreferencesNoMatterHowLong() {
        assertFalse(splashCanExit(elapsedMillis = 5_000, preferencesLoaded = false, animationsEnabled = true))
    }

    @Test
    fun holdsTheMarkBrieflyWhenAnimationsAreOn() {
        assertFalse(splashCanExit(elapsedMillis = 300, preferencesLoaded = true, animationsEnabled = true))
    }

    @Test
    fun exitsAfterTheAnimationHasPlayed() {
        assertTrue(splashCanExit(elapsedMillis = 700, preferencesLoaded = true, animationsEnabled = true))
    }

    @Test
    fun exitsImmediatelyWhenAnimationsAreOff() {
        assertTrue(splashCanExit(elapsedMillis = 0, preferencesLoaded = true, animationsEnabled = false))
    }

    @Test
    fun staysWhenAnimationsAreOffButPreferencesAreNotLoaded() {
        assertFalse(splashCanExit(elapsedMillis = 0, preferencesLoaded = false, animationsEnabled = false))
    }

    @Test
    fun restoredSessionWaitsOnSplashUntilPreferencesLoad() {
        assertEquals(
            RootStage.Splash,
            rootStageFor(splashFinished = true, preferencesLoaded = false, onboardingComplete = false),
        )
    }

    @Test
    fun restoredSessionOpensOnboardingWhenIncomplete() {
        assertEquals(
            RootStage.Onboarding,
            rootStageFor(splashFinished = true, preferencesLoaded = true, onboardingComplete = false),
        )
    }

    @Test
    fun restoredSessionOpensShellWhenOnboardingIsComplete() {
        assertEquals(
            RootStage.Shell,
            rootStageFor(splashFinished = true, preferencesLoaded = true, onboardingComplete = true),
        )
    }

    @Test
    fun freshStartStaysOnSplashUntilItFinishes() {
        assertEquals(
            RootStage.Splash,
            rootStageFor(splashFinished = false, preferencesLoaded = true, onboardingComplete = true),
        )
    }
}
