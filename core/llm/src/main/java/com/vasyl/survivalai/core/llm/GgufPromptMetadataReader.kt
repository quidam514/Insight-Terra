package com.vasyl.survivalai.core.llm

import java.io.EOFException
import java.io.File
import java.io.IOException
import java.io.InputStream
import javax.inject.Inject
import javax.inject.Singleton

data class GgufPromptMetadata(
    val architecture: String? = null,
    val modelName: String? = null,
    val tokenizerModel: String? = null,
    val chatTemplate: String? = null,
    val contextSize: Long? = null,
)

@Singleton
class GgufPromptMetadataReader @Inject constructor() {
    fun isGguf(file: File): Boolean = runCatching {
        file.inputStream().buffered().use(::ensureMagic)
    }.getOrDefault(false)

    fun read(file: File): GgufPromptMetadata? = runCatching {
        file.inputStream().buffered().use { input ->
            if (!ensureMagic(input)) return@use null
            readVersion(input)
            readLittleLong(input) // tensor count
            val kvCount = readLittleLong(input)
            readMetadata(input, kvCount)
        }
    }.getOrNull()

    private fun ensureMagic(input: InputStream): Boolean {
        val magic = input.readNBytesExact(4)
        return magic.contentEquals(byteArrayOf(0x47, 0x47, 0x55, 0x46))
    }

    private fun readVersion(input: InputStream): Int = readLittleInt(input)

    private fun readMetadata(input: InputStream, kvCount: Long): GgufPromptMetadata {
        var architecture: String? = null
        var modelName: String? = null
        var tokenizerModel: String? = null
        var chatTemplate: String? = null
        val contextSizesByArchitecture = linkedMapOf<String, Long>()

        repeat(kvCount.toInt()) {
            val key = readString(input)
            val valueType = MetadataType.fromCode(readLittleInt(input))
            when (key) {
                "general.architecture" -> architecture = readStringValue(input, valueType)
                "general.name", "general.basename" -> {
                    val value = readStringValue(input, valueType)
                    if (!value.isNullOrBlank() && modelName.isNullOrBlank()) {
                        modelName = value
                    }
                }
                "tokenizer.ggml.model" -> tokenizerModel = readStringValue(input, valueType)
                "tokenizer.chat_template" -> chatTemplate = readStringValue(input, valueType)
                else -> {
                    if (key.endsWith(".context_length")) {
                        val contextSize = readLongValue(input, valueType)
                        val architectureKey = key.substringBefore(".context_length")
                        if (contextSize != null && architectureKey.isNotBlank()) {
                            contextSizesByArchitecture[architectureKey] = contextSize
                        }
                    } else {
                        skipValue(input, valueType)
                    }
                }
            }
        }

        return GgufPromptMetadata(
            architecture = architecture,
            modelName = modelName,
            tokenizerModel = tokenizerModel,
            chatTemplate = chatTemplate,
            contextSize = architecture?.let(contextSizesByArchitecture::get),
        )
    }

    private fun readStringValue(input: InputStream, type: MetadataType): String? {
        if (type != MetadataType.STRING) {
            skipValue(input, type)
            return null
        }
        return readString(input)
    }

    private fun readLongValue(input: InputStream, type: MetadataType): Long? = when (type) {
        MetadataType.UINT32,
        MetadataType.INT32,
        -> readLittleInt(input).toLong()

        MetadataType.UINT64,
        MetadataType.INT64,
        -> readLittleLong(input)

        else -> {
            skipValue(input, type)
            null
        }
    }

    private fun readString(input: InputStream): String {
        val length = readLittleLong(input)
        require(length >= 0) { "Negative GGUF string length." }
        val bytes = input.readNBytesExact(length.toInt())
        return bytes.decodeToString()
    }

    private fun readLittleInt(input: InputStream): Int {
        val bytes = input.readNBytesExact(4)
        return (bytes[3].toInt() and 0xFF shl 24) or
            (bytes[2].toInt() and 0xFF shl 16) or
            (bytes[1].toInt() and 0xFF shl 8) or
            (bytes[0].toInt() and 0xFF)
    }

    private fun readLittleLong(input: InputStream): Long {
        val bytes = input.readNBytesExact(8)
        var result = 0L
        for (index in 7 downTo 0) {
            result = (result shl 8) or (bytes[index].toLong() and 0xFF)
        }
        return result
    }

    private fun skipValue(input: InputStream, type: MetadataType) {
        when (type) {
            MetadataType.UINT8,
            MetadataType.INT8,
            MetadataType.BOOL,
            -> input.skipExact(1)

            MetadataType.UINT16,
            MetadataType.INT16,
            -> input.skipExact(2)

            MetadataType.UINT32,
            MetadataType.INT32,
            MetadataType.FLOAT32,
            -> input.skipExact(4)

            MetadataType.UINT64,
            MetadataType.INT64,
            MetadataType.FLOAT64,
            -> input.skipExact(8)

            MetadataType.STRING -> {
                val length = readLittleLong(input)
                input.skipExact(length)
            }

            MetadataType.ARRAY -> {
                val elementType = MetadataType.fromCode(readLittleInt(input))
                val count = readLittleLong(input)
                repeat(count.toInt()) {
                    skipValue(input, elementType)
                }
            }
        }
    }

    private fun InputStream.readNBytesExact(size: Int): ByteArray {
        val bytes = ByteArray(size)
        var offset = 0
        while (offset < size) {
            val read = read(bytes, offset, size - offset)
            if (read < 0) {
                throw EOFException("Unexpected EOF while reading GGUF metadata.")
            }
            offset += read
        }
        return bytes
    }

    private fun InputStream.skipExact(count: Long) {
        var remaining = count
        while (remaining > 0) {
            val skipped = skip(remaining)
            if (skipped <= 0) {
                throw IOException("Unexpected EOF while skipping GGUF metadata.")
            }
            remaining -= skipped
        }
    }

    private enum class MetadataType(val code: Int) {
        UINT8(0),
        INT8(1),
        UINT16(2),
        INT16(3),
        UINT32(4),
        INT32(5),
        FLOAT32(6),
        BOOL(7),
        STRING(8),
        ARRAY(9),
        UINT64(10),
        INT64(11),
        FLOAT64(12),
        ;

        companion object {
            fun fromCode(code: Int): MetadataType = entries.firstOrNull { it.code == code }
                ?: throw IOException("Unsupported GGUF metadata type: $code")
        }
    }
}
