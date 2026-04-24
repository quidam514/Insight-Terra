package com.vasyl.survivalai.feature.meshchat.transport.nostr

import com.vasyl.survivalai.feature.meshchat.protocol.MeshEnvelope
import com.vasyl.survivalai.feature.meshchat.protocol.MeshMessageType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NostrPrivateMessageProtocolTest {
    private val senderIdentity = NostrCrypto.generateKeyPair().let { (privateKeyHex, publicKeyHex) ->
        NostrIdentity(privateKeyHex = privateKeyHex, publicKeyHex = publicKeyHex)
    }
    private val recipientIdentity = NostrCrypto.generateKeyPair().let { (privateKeyHex, publicKeyHex) ->
        NostrIdentity(privateKeyHex = privateKeyHex, publicKeyHex = publicKeyHex)
    }

    @Test
    fun `gift wrap round trip preserves donor direct message envelope`() {
        val protocol = NostrPrivateMessageProtocol(localPeerId = "peer-local")
        val envelope = MeshEnvelope(
            messageId = "msg-private-1",
            senderId = "peer-alpha",
            recipientId = "peer-bravo",
            conversationId = "mesh-peer-bravo",
            timestampMs = 1_716_000_000_000,
            type = MeshMessageType.Text,
            threadType = "DIRECT",
            transportScope = "NOSTR",
            securityMode = "SIGNED",
            route = listOf("relay-a", "relay-b"),
            payloadBytes = "sealed hello".encodeToByteArray(),
        )

        val giftWrap = protocol.createPrivateMessage(
            envelope = envelope,
            recipientPublicKeyHex = recipientIdentity.publicKeyHex,
            senderIdentity = senderIdentity,
        )
        val decrypted = protocol.decryptPrivateMessage(
            giftWrap = giftWrap,
            recipientIdentity = recipientIdentity,
        )

        assertEquals(NostrKind.GIFT_WRAP, giftWrap.kind)
        assertEquals("p", giftWrap.tags.single().first())
        assertEquals(recipientIdentity.publicKeyHex, giftWrap.tags.single()[1])
        assertTrue(giftWrap.content.startsWith("v2:"))
        assertNotNull(giftWrap.sig)
        assertNotNull(decrypted)
        assertEquals(senderIdentity.publicKeyHex, decrypted?.senderPublicKeyHex)
        assertEquals("peer-alpha", decrypted?.envelope?.senderId)
        assertEquals("peer-bravo", decrypted?.envelope?.recipientId)
        assertEquals("mesh-peer-bravo", decrypted?.envelope?.conversationId)
        assertEquals(listOf("relay-a", "relay-b"), decrypted?.envelope?.route)
        assertEquals("sealed hello", decrypted?.envelope?.payloadBytes?.decodeToString())
    }
}
