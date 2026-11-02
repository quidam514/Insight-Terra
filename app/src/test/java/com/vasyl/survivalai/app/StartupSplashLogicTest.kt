package com.vasyl.survivalai.app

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
}
