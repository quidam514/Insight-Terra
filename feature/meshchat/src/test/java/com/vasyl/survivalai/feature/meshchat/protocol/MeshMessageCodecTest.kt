package com.vasyl.survivalai.feature.meshchat.protocol

import java.util.UUID
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MeshMessageCodecTest {

    private val codec: MeshMessageCodec = BinaryMeshMessageCodec()

    @Test
    fun `encode and decode round trip preserves envelope fields`() {
        val envelope = MeshEnvelope(
            messageId = UUID.randomUUID().toString(),
            senderId = "peer-alpha",
            recipientId = "peer-bravo",
            conversationId = "conv-1",
            timestampMs = 42L,
            ttl = 3,
            type = MeshMessageType.Text,
            payloadBytes = "field ready".encodeToByteArray(),
            signature = byteArrayOf(0x01, 0x03, 0x07),
        )

        val encoded = codec.encode(envelope)
        val decoded = codec.decode(encoded).getOrThrow()

        assertEquals(envelope.version, decoded.version)
        assertEquals(envelope.messageId, decoded.messageId)
        assertEquals(envelope.senderId, decoded.senderId)
        assertEquals(envelope.recipientId, decoded.recipientId)
        assertEquals(envelope.conversationId, decoded.conversationId)
        assertEquals(envelope.timestampMs, decoded.timestampMs)
        assertEquals(envelope.ttl, decoded.ttl)
        assertEquals(envelope.type, decoded.type)
        assertArrayEquals(envelope.payloadBytes, decoded.payloadBytes)
        assertArrayEquals(envelope.signature, decoded.signature)
    }

    @Test
    fun `decode rejects truncated payload`() {
        val result = codec.decode(byteArrayOf(0x01, 0x10, 0x20))

        assertTrue(result.isFailure)
    }

    @Test
    fun `encode and decode preserves donor routing and thread metadata`() {
        val envelope = MeshEnvelope(
            version = 2,
            messageId = UUID.randomUUID().toString(),
            senderId = "peer-alpha",
            recipientId = "peer-bravo",
            conversationId = "mesh-channel-ops",
            timestampMs = 4242L,
            ttl = 5,
            type = MeshMessageType.ChannelText,
            threadType = "CHANNEL",
            threadKey = "ops",
            transportScope = "HYBRID",
            securityMode = "ENCRYPTED",
            route = listOf("peer-hop-1", "peer-hop-2"),
            payloadBytes = "mesh up".encodeToByteArray(),
            signature = byteArrayOf(0x09, 0x08, 0x07),
        )

        val encoded = codec.encode(envelope)
        val decoded = codec.decode(encoded).getOrThrow()

        assertEquals(2, decoded.version.toInt())
        assertEquals(MeshMessageType.ChannelText, decoded.type)
        assertEquals("CHANNEL", decoded.threadType)
        assertEquals("ops", decoded.threadKey)
        assertEquals("HYBRID", decoded.transportScope)
        assertEquals("ENCRYPTED", decoded.securityMode)
        assertEquals(listOf("peer-hop-1", "peer-hop-2"), decoded.route)
    }
}
