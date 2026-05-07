package com.vasyl.survivalai.core.data.repository

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultImportLimitTest {
    @Test
    fun `text imports use smaller bounded limit than binary documents`() {
        assertTrue(maxVaultImportBytes("txt") < maxVaultImportBytes("pdf"))
        assertEquals(maxVaultImportBytes("docx"), maxVaultImportBytes("pdf"))
    }

    @Test
    fun `bounded vault copy rejects oversized input`() {
        val exception = assertThrows(IllegalStateException::class.java) {
            copyBoundedVaultInput(
                input = ByteArrayInputStream(ByteArray(6)),
                output = ByteArrayOutputStream(),
                maxBytes = 5,
            )
        }

        assertTrue(exception.message.orEmpty().contains("too large"))
    }

    @Test
    fun `bounded vault copy writes input within limit`() {
        val output = ByteArrayOutputStream()

        copyBoundedVaultInput(
            input = ByteArrayInputStream("field notes".toByteArray()),
            output = output,
            maxBytes = 64,
        )

        assertEquals("field notes", output.toString())
    }
}
