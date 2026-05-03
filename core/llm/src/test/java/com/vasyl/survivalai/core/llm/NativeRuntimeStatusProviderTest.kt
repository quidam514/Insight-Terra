package com.vasyl.survivalai.core.llm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeRuntimeStatusProviderTest {
    @Test
    fun `runtime missing code returns actionable rebuild guidance`() {
        val status = resolveNativeRuntimeStatus(
            runtimeAvailable = false,
            runtimeCode = 1,
            statusMessage = "Local LLM runtime is unavailable in this build.",
        )

        assertFalse(status.available)
        assertEquals(NativeRuntimeFailureReason.RuntimeMissingFromBuild, status.failureReason)
        assertTrue(status.summary.contains("rebuild with the vendored native runtime"))
    }

    @Test
    fun `available runtime keeps native success summary`() {
        val status = resolveNativeRuntimeStatus(
            runtimeAvailable = true,
            runtimeCode = 0,
            statusMessage = "Local llama.cpp runtime is available.",
        )

        assertTrue(status.available)
        assertEquals(NativeRuntimeFailureReason.None, status.failureReason)
        assertEquals("Local llama.cpp runtime is available.", status.summary)
    }
}
