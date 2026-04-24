package com.vasyl.survivalai.core.llm

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelPreflightServiceTest {
    private val metadataReader = GgufPromptMetadataReader()
    private val promptTemplateLayer = PromptTemplateLayer(metadataReader)

    @Test
    fun `inspect returns unavailable when runtime is missing even for a valid gguf`() = runBlocking {
        val service = ModelPreflightService(
            ggufPromptMetadataReader = metadataReader,
            promptTemplateLayer = promptTemplateLayer,
            nativeRuntimeStatusProvider = FakeRuntimeStatusProvider(
                NativeRuntimeStatus(
                    available = false,
                    summary = "Local LLM runtime is unavailable in this build.",
                    failureReason = NativeRuntimeFailureReason.RuntimeMissingFromBuild,
                ),
            ),
        )
        val modelFile = createMinimalGguf()

        val report = service.inspect(
            modelPath = modelFile.absolutePath,
            modelFileName = modelFile.name,
        )

        assertEquals(ModelPreflightStatus.RuntimeMissing, report.status)
        assertFalse(report.ready)
        assertFalse(report.runtimeAvailable)
        assertEquals("Local LLM runtime is unavailable in this build.", report.summary)
        assertEquals("Local LLM runtime is unavailable in this build.", report.runtimeSummary)
        assertEquals(PromptTemplateProfile.Embedded, report.profile)
    }

    @Test
    fun `inspect returns ready when runtime and gguf are both available`() = runBlocking {
        val service = ModelPreflightService(
            ggufPromptMetadataReader = metadataReader,
            promptTemplateLayer = promptTemplateLayer,
            nativeRuntimeStatusProvider = FakeRuntimeStatusProvider(
                NativeRuntimeStatus(
                    available = true,
                    summary = "Local llama.cpp runtime is available.",
                ),
            ),
        )
        val modelFile = createMinimalGguf()

        val report = service.inspect(
            modelPath = modelFile.absolutePath,
            modelFileName = modelFile.name,
        )

        assertEquals(ModelPreflightStatus.Ready, report.status)
        assertTrue(report.ready)
        assertTrue(report.runtimeAvailable)
        assertEquals("Local llama.cpp runtime is available.", report.runtimeSummary)
    }

    @Test
    fun `reader extracts gguf context length and chat template metadata`() {
        val modelFile = createMetadataRichGguf()

        val metadata = metadataReader.read(modelFile)

        assertEquals("qwen2", metadata?.architecture)
        assertEquals(8_192L, metadata?.contextSize)
        assertEquals("{{ bos_token }}", metadata?.chatTemplate)
    }

    private fun createMinimalGguf(): File {
        val file = File.createTempFile("model-preflight", ".gguf")
        file.outputStream().buffered().use { output ->
            output.write(byteArrayOf(0x47, 0x47, 0x55, 0x46))
            output.write(intToLittleEndian(3))
            output.write(longToLittleEndian(0))
            output.write(longToLittleEndian(0))
        }
        file.deleteOnExit()
        return file
    }

    private fun createMetadataRichGguf(): File {
        val file = File.createTempFile("model-preflight-metadata", ".gguf")
        file.outputStream().buffered().use { output ->
            output.write(byteArrayOf(0x47, 0x47, 0x55, 0x46))
            output.write(intToLittleEndian(3))
            output.write(longToLittleEndian(0))
            output.write(longToLittleEndian(3))
            writeStringKeyValue(output, "general.architecture", "qwen2")
            writeUInt32KeyValue(output, "qwen2.context_length", 8_192)
            writeStringKeyValue(output, "tokenizer.chat_template", "{{ bos_token }}")
        }
        file.deleteOnExit()
        return file
    }

    private fun writeStringKeyValue(
        output: java.io.OutputStream,
        key: String,
        value: String,
    ) {
        writeString(output, key)
        output.write(intToLittleEndian(8))
        writeString(output, value)
    }

    private fun writeUInt32KeyValue(
        output: java.io.OutputStream,
        key: String,
        value: Int,
    ) {
        writeString(output, key)
        output.write(intToLittleEndian(4))
        output.write(intToLittleEndian(value))
    }

    private fun writeString(
        output: java.io.OutputStream,
        value: String,
    ) {
        val bytes = value.toByteArray()
        output.write(longToLittleEndian(bytes.size.toLong()))
        output.write(bytes)
    }

    private fun intToLittleEndian(value: Int): ByteArray = ByteBuffer.allocate(Int.SIZE_BYTES)
        .order(ByteOrder.LITTLE_ENDIAN)
        .putInt(value)
        .array()

    private fun longToLittleEndian(value: Long): ByteArray = ByteBuffer.allocate(Long.SIZE_BYTES)
        .order(ByteOrder.LITTLE_ENDIAN)
        .putLong(value)
        .array()

    private class FakeRuntimeStatusProvider(
        private val status: NativeRuntimeStatus,
    ) : NativeRuntimeStatusProvider {
        override fun currentStatus(): NativeRuntimeStatus = status
    }
}
