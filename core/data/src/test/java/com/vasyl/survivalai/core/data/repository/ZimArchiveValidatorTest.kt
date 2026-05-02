package com.vasyl.survivalai.core.data.repository

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class ZimArchiveValidatorTest {

    @Test
    fun `accepts a structurally valid zim header`() {
        val file = tempZimFile()
        file.writeBytes(buildHeaderFile())

        val validationError = ZimArchiveValidator.validationErrorOrNull(file)

        assertEquals(null, validationError)
        file.delete()
    }

    @Test
    fun `rejects wrong magic number`() {
        val file = tempZimFile()
        file.writeBytes(buildHeaderFile(magicNumber = 1234))

        val validationError = ZimArchiveValidator.validationErrorOrNull(file)

        assertNotNull(validationError)
        file.delete()
    }

    @Test
    fun `rejects invalid checksum pointer`() {
        val file = tempZimFile()
        file.writeBytes(buildHeaderFile(checksumPos = 40L))

        val validationError = ZimArchiveValidator.validationErrorOrNull(file)

        assertNotNull(validationError)
        file.delete()
    }

    @Test
    fun `accepts split zim when checksum pointer matches aggregate archive size`() {
        val directory = Files.createTempDirectory("split-zim-validator-").toFile()
        val firstPart = File(directory, "wikipedia.zimaa")
        val secondPart = File(directory, "wikipedia.zimab")
        firstPart.writeBytes(buildHeaderFile(checksumPos = 144L))
        secondPart.writeBytes(ByteArray(64) { 1 })

        val validationError = ZimArchiveValidator.validationErrorOrNull(firstPart)

        assertEquals(null, validationError)
        directory.deleteRecursively()
    }

    @Test
    fun `rejects split zim when checksum pointer does not match aggregate archive size`() {
        val directory = Files.createTempDirectory("split-zim-validator-").toFile()
        val firstPart = File(directory, "wikipedia.zimaa")
        val secondPart = File(directory, "wikipedia.zimab")
        firstPart.writeBytes(buildHeaderFile(checksumPos = 80L))
        secondPart.writeBytes(ByteArray(64) { 1 })

        val validationError = ZimArchiveValidator.validationErrorOrNull(firstPart)

        assertNotNull(validationError)
        directory.deleteRecursively()
    }

    @Test
    fun `rejects tiny files`() {
        val file = tempZimFile()
        file.writeBytes(byteArrayOf(1, 2, 3, 4))

        val validationError = ZimArchiveValidator.validationErrorOrNull(file)

        assertNotNull(validationError)
        file.delete()
    }

    private fun buildHeaderFile(
        magicNumber: Int = 72_173_914,
        majorVersion: Int = 6,
        entryCount: Int = 1,
        checksumPos: Long = 80L,
    ): ByteArray {
        val bytes = ByteArray(96)
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        buffer.putInt(0, magicNumber)
        buffer.putShort(4, majorVersion.toShort())
        buffer.putShort(6, 1)
        buffer.putInt(24, entryCount)
        buffer.putLong(72, checksumPos)
        return bytes
    }

    private fun tempZimFile(): File = File.createTempFile("zim-validator-", ".zim")
}
