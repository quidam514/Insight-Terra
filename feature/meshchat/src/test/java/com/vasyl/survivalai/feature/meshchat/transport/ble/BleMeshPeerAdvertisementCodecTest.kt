package com.vasyl.survivalai.feature.meshchat.transport.ble

import org.junit.Assert.assertEquals
import org.junit.Test

class BleMeshPeerAdvertisementCodecTest {

    @Test
    fun `uuid peer ids round trip through advertisement payload`() {
        val peerId = "123e4567-e89b-12d3-a456-426614174000"

        val payload = BleMeshPeerAdvertisementCodec.encodePeerId(peerId)

        assertEquals(16, payload.size)
        assertEquals(peerId, BleMeshPeerAdvertisementCodec.decodePeerId(payload))
    }

    @Test
    fun `legacy ascii payloads decode as truncated peer ids`() {
        val payload = "123e4567-e89b-12".encodeToByteArray()

        assertEquals("123e4567-e89b-12", BleMeshPeerAdvertisementCodec.decodePeerId(payload))
    }
}
