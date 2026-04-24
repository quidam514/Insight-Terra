package com.vasyl.survivalai.core.common.model

import org.junit.Assert.assertEquals
import org.junit.Test

class DisplayFormatTest {

    @Test
    fun `toReadableSize returns pending for zero or negative values`() {
        assertEquals("Pending", 0L.toReadableSize())
        assertEquals("Pending", (-1L).toReadableSize())
    }

    @Test
    fun `toReadableSize formats byte units consistently`() {
        assertEquals("1.0 KB", 1_024L.toReadableSize())
        assertEquals("1.5 KB", 1_536L.toReadableSize())
        assertEquals("1.0 MB", 1_048_576L.toReadableSize())
        assertEquals("1.0 GB", 1_073_741_824L.toReadableSize())
    }

    @Test
    fun `toReadableStat keeps one decimal place and suffix`() {
        assertEquals("3.5 GB", 3.456.toReadableStat())
        assertEquals("72.1 %", 72.14.toReadableStat("%"))
    }
}
