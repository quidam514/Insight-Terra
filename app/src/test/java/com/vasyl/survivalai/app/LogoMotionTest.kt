package com.vasyl.survivalai.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LogoMotionTest {
    @Test
    fun breatheStaysSubtleAndLoops() {
        val samples = (0..80).map { logoBreatheAlpha(it / 10.0) }
        assertTrue(samples.all { it in 0.85f..1f })
        assertEquals(logoBreatheAlpha(0.0), logoBreatheAlpha(8.0), 0.001f)
    }
}
