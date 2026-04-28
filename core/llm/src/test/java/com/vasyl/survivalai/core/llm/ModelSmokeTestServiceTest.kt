package com.vasyl.survivalai.core.llm

import com.vasyl.survivalai.core.common.model.AgentPersonaPreset
import com.vasyl.survivalai.core.common.model.AgentSummary
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelSmokeTestServiceTest {
    private val metadataReader = GgufPromptMetadataReader()
    private val promptTemplateLayer = PromptTemplateLayer(metadataReader)

    @Test
    fun `runtime failure returns sanitized recoverable result and cancels probe`() {
        runBlocking {
            val engine = FailingLlamaEngine("Failed to load E:\\models\\field-agent.gguf")
            val service = ModelSmokeTestService(
                modelPreflightService = ModelPreflightService(
                    ggufPromptMetadataReader = metadataReader,
                    promptTemplateLayer = promptTemplateLayer,
                    nativeRuntimeStatusProvider = FakeRuntimeStatusProvider(
                        NativeRuntimeStatus(
                            available = true,
                            summary = "Local llama.cpp runtime is available.",
                        ),
                    ),
                ),
                promptTemplateLayer = promptTemplateLayer,
                llamaEngine = engine,
            )
            val modelFile = createMinimalGguf()

            val result = service.run(agent = agent(modelFile))

            assertFalse(result.success)
            assertTrue(result.summary.contains("[local file]"))
            assertFalse(result.summary.contains("E:\\models"))
            assertTrue(engine.cancelled)
            modelFile.delete()
        }
    }

    private fun agent(modelFile: File): AgentSummary = AgentSummary(
        id = "agent",
        name = "Agent",
        packId = "pack",
        packName = "Model",
        packFileName = modelFile.name,
        packLocalPath = modelFile.absolutePath,
        supportModelPackId = null,
        supportModelName = "",
        supportModelFileName = "",
        supportModelLocalPath = "",
        supportsVision = false,
        personaPreset = AgentPersonaPreset.Survivalist,
        personaDetails = "",
        customInstructions = "",
        isActive = true,
    )

    private fun createMinimalGguf(): File {
        val file = File.createTempFile("model-smoke", ".gguf")
        file.outputStream().buffered().use { output ->
            output.write(byteArrayOf(0x47, 0x47, 0x55, 0x46))
            output.write(intToLittleEndian(3))
            output.write(longToLittleEndian(0))
            output.write(longToLittleEndian(0))
        }
        file.deleteOnExit()
        return file
    }

    private fun intToLittleEndian(value: Int): ByteArray = ByteBuffer.allocate(Int.SIZE_BYTES)
        .order(ByteOrder.LITTLE_ENDIAN)
        .putInt(value)
        .array()

    private fun longToLittleEndian(value: Long): ByteArray = ByteBuffer.allocate(Long.SIZE_BYTES)
        .order(ByteOrder.LITTLE_ENDIAN)
        .putLong(value)
        .array()

    private class FailingLlamaEngine(
        private val message: String,
    ) : LlamaEngine {
        var cancelled: Boolean = false

        override fun generate(request: PromptRequest): Flow<String> = flow {
            throw IllegalStateException(message)
        }

        override fun cancelGeneration() {
            cancelled = true
        }
    }

    private class FakeRuntimeStatusProvider(
        private val status: NativeRuntimeStatus,
    ) : NativeRuntimeStatusProvider {
        override fun currentStatus(): NativeRuntimeStatus = status
    }
}
