package com.vasyl.survivalai.core.data.repository

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class GgufArchiveValidatorTest {

    @Test
    fun `accepts a valid gguf header`() {
        val file = tempGgufFile()
        file.writeBytes(byteArrayOf(0x47, 0x47, 0x55, 0x46, 0x03, 0x00, 0x00, 0x00))

        val validationError = GgufArchiveValidator.validationErrorOrNull(file)

        assertEquals(null, validationError)
        file.delete()
    }

    @Test
    fun `rejects invalid magic`() {
        val file = tempGgufFile()
        file.writeBytes(byteArrayOf(0x00, 0x47, 0x55, 0x46, 0x03, 0x00, 0x00, 0x00))

        val validationError = GgufArchiveValidator.validationErrorOrNull(file)

        assertNotNull(validationError)
        file.delete()
    }

    @Test
    fun `rejects truncated headers`() {
        val file = tempGgufFile()
        file.writeBytes(byteArrayOf(0x47, 0x47, 0x55))

        val validationError = GgufArchiveValidator.validationErrorOrNull(file)

        assertNotNull(validationError)
        file.delete()
    }

    private fun tempGgufFile(): File = File.createTempFile("gguf-validator-", ".gguf")
}
