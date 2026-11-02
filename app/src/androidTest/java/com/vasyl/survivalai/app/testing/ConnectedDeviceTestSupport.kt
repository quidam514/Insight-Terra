package com.vasyl.survivalai.app.testing

import androidx.test.platform.app.InstrumentationRegistry
import java.io.FileInputStream

internal fun prepareConnectedDeviceForUiTest() {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    listOf(
        "input keyevent KEYCODE_WAKEUP",
        "wm dismiss-keyguard",
    ).forEach { command ->
        instrumentation.uiAutomation.executeShellCommand(command).use { descriptor ->
            drainShellCommandOutput(FileInputStream(descriptor.fileDescriptor))
        }
    }
    instrumentation.waitForIdleSync()
}

private fun drainShellCommandOutput(stream: FileInputStream) {
    stream.use { input ->
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (input.read(buffer) != -1) {
            // Drain command output so the shell command can complete cleanly.
        }
    }
}
