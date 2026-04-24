package com.vasyl.survivalai.core.data.repository

import java.io.File

internal object GgufArchiveValidator {
    private val GgufMagic = byteArrayOf(0x47, 0x47, 0x55, 0x46)

    fun validationErrorOrNull(file: File): String? {
        if (!file.exists() || !file.isFile) {
            return "The selected GGUF package is missing from local storage."
        }
        if (file.length() < 8L) {
            return "The selected GGUF package is too small to contain a valid header."
        }

        val header = ByteArray(8)
        file.inputStream().use { input ->
            val read = input.read(header)
            if (read < header.size) {
                return "The selected GGUF package could not be fully read for validation."
            }
        }

        if (!header.copyOfRange(0, 4).contentEquals(GgufMagic)) {
            return "The selected file does not match the GGUF header signature."
        }

        return null
    }
}
