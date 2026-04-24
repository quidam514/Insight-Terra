package com.vasyl.survivalai.app.runtime

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.vasyl.survivalai.core.llm.GgufPromptMetadataReader
import com.vasyl.survivalai.core.llm.ModelPreflightService
import com.vasyl.survivalai.core.llm.ModelPreflightStatus
import com.vasyl.survivalai.core.llm.NativeBridgeRuntimeStatusProvider
import com.vasyl.survivalai.core.llm.PromptTemplateLayer
import java.io.DataOutputStream
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RuntimePreflightTest {

    @Test
    fun packagedNativeRuntimeLoadsAndMarksMinimalGgufReady() {
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val provider = NativeBridgeRuntimeStatusProvider()
            val runtimeStatus = provider.currentStatus()
            val ggufFile = File(context.cacheDir, "runtime-preflight.gguf").apply(::writeMinimalGguf)
            val metadataReader = GgufPromptMetadataReader()
            val preflightService = ModelPreflightService(
                ggufPromptMetadataReader = metadataReader,
                promptTemplateLayer = PromptTemplateLayer(metadataReader),
                nativeRuntimeStatusProvider = provider,
            )

            val report = preflightService.inspect(
                modelPath = ggufFile.absolutePath,
                modelFileName = ggufFile.name,
            )

            assertTrue(runtimeStatus.summary.isNotBlank())
            assertTrue(runtimeStatus.available)
            assertEquals(ModelPreflightStatus.Ready, report.status)
            assertTrue(report.runtimeAvailable)
            assertTrue(report.ready)
            ggufFile.delete()
        }
    }

    private fun writeMinimalGguf(file: File) {
        DataOutputStream(file.outputStream()).use { output ->
            output.write(byteArrayOf(0x47, 0x47, 0x55, 0x46))
            output.writeInt(Integer.reverseBytes(3))
            output.writeLong(java.lang.Long.reverseBytes(0L))
            output.writeLong(java.lang.Long.reverseBytes(0L))
        }
    }
}
