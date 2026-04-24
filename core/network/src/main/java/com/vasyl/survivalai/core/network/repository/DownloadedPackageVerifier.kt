package com.vasyl.survivalai.core.network.repository

import java.io.File
import java.security.MessageDigest

internal object DownloadedPackageVerifier {
    fun verifyOrNull(
        file: File,
        expectedSha256: String,
    ): String? {
        val normalizedExpected = normalizeSha256(expectedSha256)
        if (normalizedExpected.isBlank()) return null
        if (!file.exists() || !file.isFile) {
            return "Downloaded package is missing from local staging before checksum verification."
        }

        val actualSha256 = file.inputStream().use { input ->
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
            digest.digest().joinToString(separator = "") { byte -> "%02x".format(byte) }
        }

        return if (actualSha256.equals(normalizedExpected, ignoreCase = true)) {
            null
        } else {
            "Downloaded package checksum verification failed. Expected $normalizedExpected but received $actualSha256."
        }
    }

    private fun normalizeSha256(value: String): String = value.trim().lowercase()
}
