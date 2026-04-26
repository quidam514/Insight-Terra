package com.vasyl.survivalai.feature.meshchat.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MeshContactPayloadsTest {
    @Test
    fun `qr payload round trips contact identity`() {
        val publicKey = byteArrayOf(1, 2, 3)
        val payload = buildMeshContactQrPayload(username = "Field Lead", peerId = "mesh-abc123", publicKeyBytes = publicKey)

        val contact = parseMeshContactQrPayload(payload).getOrThrow()

        assertEquals("Field Lead", contact.username)
        assertEquals("mesh-abc123", contact.peerId)
        assertTrue(publicKey.contentEquals(contact.publicKeyBytes))
    }

    @Test
    fun `qr parser rejects unrelated payload`() {
        assertTrue(parseMeshContactQrPayload("hello world").isFailure)
    }

    @Test
    fun `signal quality maps rssi into field labels`() {
        assertEquals("Strong", signalQualityLabel(-55))
        assertEquals("Medium", signalQualityLabel(-72))
        assertEquals("Weak", signalQualityLabel(-91))
        assertEquals("Unknown", signalQualityLabel(null))
    }
}
