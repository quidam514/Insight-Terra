package com.vasyl.survivalai.feature.meshchat.protocol

import java.util.UUID
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import com.vasyl.survivalai.feature.meshchat.transport.ble.BleMeshConstants
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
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
    fun `decode rejects hostile payload lengths before allocation`() {
        val maxInt = codec.decode(minimalEnvelope(payloadLength = Int.MAX_VALUE))
        val negative = codec.decode(minimalEnvelope(payloadLength = -2))

        assertTrue(maxInt.isFailure)
        assertTrue(negative.isFailure)
    }

    @Test
    fun `decode rejects oversized envelopes and trailing bytes`() {
        val oversized = codec.decode(ByteArray(BleMeshConstants.maxEnvelopeBytes + 1))
        val valid = codec.encode(
            MeshEnvelope(
                messageId = "message",
                senderId = "sender",
                recipientId = null,
                conversationId = "conversation",
                timestampMs = 1L,
                type = MeshMessageType.Text,
                payloadBytes = byteArrayOf(1),
            ),
        )
        val trailing = codec.decode(valid + 0x7f.toByte())

        assertTrue(oversized.isFailure)
        assertTrue(trailing.isFailure)
    }

    @Test
    fun `encode rejects envelopes larger than transport limit`() {
        val envelope = MeshEnvelope(
            messageId = "message",
            senderId = "sender",
            recipientId = null,
            conversationId = "conversation",
            timestampMs = 1L,
            type = MeshMessageType.Text,
            payloadBytes = ByteArray(BleMeshConstants.maxEnvelopeBytes),
        )

        assertThrows(IllegalArgumentException::class.java) { codec.encode(envelope) }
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

    private fun minimalEnvelope(payloadLength: Int): ByteArray =
        ByteArrayOutputStream().also { output ->
            DataOutputStream(output).use { stream ->
                stream.writeByte(1)
                stream.writeByte(MeshMessageType.Text.code.toInt())
                stream.writeByte(3)
                stream.writeUTF("message")
                stream.writeUTF("sender")
                stream.writeBoolean(false)
                stream.writeUTF("conversation")
                stream.writeUTF("DIRECT")
                stream.writeBoolean(false)
                stream.writeUTF("BLE")
                stream.writeUTF("PLAINTEXT")
                stream.writeInt(0)
                stream.writeLong(1L)
                stream.writeInt(payloadLength)
            }
        }.toByteArray()
}
