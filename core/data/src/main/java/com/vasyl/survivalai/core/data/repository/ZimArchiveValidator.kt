package com.vasyl.survivalai.core.data.repository

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

internal object ZimArchiveValidator {
    private const val RequiredHeaderBytes = 80
    private const val ZimMagicNumber = 72_173_914

    fun validationErrorOrNull(file: File): String? {
        if (!file.exists() || !file.isFile) {
            return "The selected .zim package is missing from local storage."
        }
        if (file.length() < RequiredHeaderBytes.toLong()) {
            return "The selected .zim package is too small to contain a valid ZIM header."
        }

        val header = ByteArray(RequiredHeaderBytes)
        file.inputStream().use { input ->
            val read = input.read(header)
            if (read < RequiredHeaderBytes) {
                return "The selected .zim package could not be fully read for validation."
            }
        }

        val buffer = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        val magicNumber = buffer.getInt(0)
        if (magicNumber != ZimMagicNumber) {
            return "The selected file does not match the ZIM archive header signature."
        }

        val majorVersion = buffer.getShort(4).toInt() and 0xFFFF
        if (majorVersion !in setOf(5, 6)) {
            return "The selected ZIM archive uses an unsupported major format version ($majorVersion)."
        }

        val entryCount = buffer.getInt(24).toLong() and 0xFFFFFFFFL
        if (entryCount <= 0L) {
            return "The selected ZIM archive does not declare any entries."
        }

        val checksumPos = buffer.getLong(72)
        val expectedChecksumPos = file.length() - 16L
        if (checksumPos != expectedChecksumPos) {
            return "The selected ZIM archive has an invalid checksum pointer."
        }

        return null
    }
}
