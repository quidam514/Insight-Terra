package com.vasyl.survivalai.core.network.repository

import java.io.File
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class DownloadedPackageVerifierTest {

    @Test
    fun `accepts matching sha256`() {
        val file = tempFile("checksum-ok-", ".bin")
        file.writeText("survival-ai")

        val error = DownloadedPackageVerifier.verifyOrNull(
            file = file,
            expectedSha256 = "e04e6f7102ea082317b074a768a215a2d91dc603e116a1b66f57b19ac6c79aa7",
        )

        assertNull(error)
        file.delete()
    }

    @Test
    fun `rejects checksum mismatch`() {
        val file = tempFile("checksum-bad-", ".bin")
        file.writeText("survival-ai")

        val error = DownloadedPackageVerifier.verifyOrNull(
            file = file,
            expectedSha256 = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
        )

        assertNotNull(error)
        file.delete()
    }

    private fun tempFile(prefix: String, suffix: String): File = File.createTempFile(prefix, suffix)
}
