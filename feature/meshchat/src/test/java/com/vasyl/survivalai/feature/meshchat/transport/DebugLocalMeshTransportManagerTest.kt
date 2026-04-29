package com.vasyl.survivalai.feature.meshchat.transport

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DebugLocalMeshTransportManagerTest {
    @Test
    fun `debug local transport is enabled for debuggable emulator builds`() {
        assertTrue(
            DebugLocalMeshTransportManager.shouldEnableDebugLocalTransport(
                isDebuggable = true,
                buildSignals = "google/sdk_gphone64_x86_64/emulator64_x86_64/ranchu",
            ),
        )
    }

    @Test
    fun `debug local transport is disabled for release emulator builds`() {
        assertFalse(
            DebugLocalMeshTransportManager.shouldEnableDebugLocalTransport(
                isDebuggable = false,
                buildSignals = "google/sdk_gphone64_x86_64/emulator64_x86_64/ranchu",
            ),
        )
    }

    @Test
    fun `debug local transport is disabled for debuggable physical device builds`() {
        assertFalse(
            DebugLocalMeshTransportManager.shouldEnableDebugLocalTransport(
                isDebuggable = true,
                buildSignals = "google/panther/panther:14/AP2A.240805.005/12025142:userdebug/dev-keys",
            ),
        )
    }
}
