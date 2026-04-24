package com.vasyl.survivalai.feature.meshchat.transport.nostr

import com.vasyl.survivalai.feature.meshchat.protocol.MeshEnvelope
import com.vasyl.survivalai.feature.meshchat.protocol.MeshMessageType
import com.vasyl.survivalai.feature.meshchat.transport.MeshTransportEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NostrMeshBridgeTest {
    private val localPeerId = "peer-local"

    @Test
    fun `subscription plans include direct inbox plus channel and geohash threads`() {
        val (privateKeyHex, publicKeyHex) = NostrCrypto.generateKeyPair()
        val bridge = NostrMeshBridge(
            localPeerId = localPeerId,
            globalIdentity = NostrIdentity(privateKeyHex, publicKeyHex),
            geohashIdentityProvider = { NostrIdentity(privateKeyHex, publicKeyHex) },
        )

        val plans = bridge.subscriptionPlans(
            setOf(
                NostrThreadRegistration(conversationType = "CHANNEL", threadKey = "ops"),
                NostrThreadRegistration(conversationType = "GEOHASH", threadKey = "dr5ru"),
            ),
        )

        assertEquals(3, plans.size)
        assertEquals("DIRECT:peer-local", plans[0].key)
        assertTrue(plans[0].filter.matches(directEvent(recipientId = localPeerId)))
        assertEquals("CHANNEL:ops", plans[1].key)
        assertTrue(plans[1].filter.matches(channelEvent(threadKey = "ops")))
        assertEquals("GEOHASH:dr5ru", plans[2].key)
        assertTrue(plans[2].filter.matches(geohashEvent(geohash = "dr5ru")))
    }

    @Test
    fun `maps direct relay event into a direct mesh envelope`() {
        val (privateKeyHex, publicKeyHex) = NostrCrypto.generateKeyPair()
        val bridge = NostrMeshBridge(
            localPeerId = localPeerId,
            globalIdentity = NostrIdentity(privateKeyHex, publicKeyHex),
            geohashIdentityProvider = { NostrIdentity(privateKeyHex, publicKeyHex) },
        )

        val mapped = bridge.mapIncomingEvent(
            directEvent(
                senderId = "peer-remote",
                recipientId = localPeerId,
                conversationId = "mesh-peer-remote",
                route = "relay-a>relay-b",
            ),
        ) as MeshTransportEvent.EnvelopeReceived

        assertEquals("peer-remote", mapped.peerId)
        assertEquals("NOSTR", mapped.transportType)
        assertEquals(MeshMessageType.Text, mapped.envelope.type)
        assertEquals("DIRECT", mapped.envelope.threadType)
        assertEquals("mesh-peer-remote", mapped.envelope.conversationId)
        assertEquals(localPeerId, mapped.envelope.recipientId)
        assertEquals(listOf("relay-a", "relay-b"), mapped.envelope.route)
        assertEquals("hello from relay", mapped.envelope.payloadBytes.decodeToString())
    }

    @Test
    fun `ignores direct relay events for a different recipient`() {
        val (privateKeyHex, publicKeyHex) = NostrCrypto.generateKeyPair()
        val bridge = NostrMeshBridge(
            localPeerId = localPeerId,
            globalIdentity = NostrIdentity(privateKeyHex, publicKeyHex),
            geohashIdentityProvider = { NostrIdentity(privateKeyHex, publicKeyHex) },
        )

        val mapped = bridge.mapIncomingEvent(
            directEvent(
                senderId = "peer-remote",
                recipientId = "someone-else",
            ),
        )

        assertNull(mapped)
    }

    @Test
    fun `builds direct events with direct routing tags`() {
        val (privateKeyHex, publicKeyHex) = NostrCrypto.generateKeyPair()
        val bridge = NostrMeshBridge(
            localPeerId = localPeerId,
            globalIdentity = NostrIdentity(privateKeyHex, publicKeyHex),
            geohashIdentityProvider = { NostrIdentity(privateKeyHex, publicKeyHex) },
        )
        val envelope = MeshEnvelope(
            messageId = "msg-direct",
            senderId = localPeerId,
            recipientId = "peer-remote",
            conversationId = "mesh-peer-remote",
            timestampMs = 1_716_000_000_000,
            type = MeshMessageType.Text,
            threadType = "DIRECT",
            transportScope = "NOSTR",
            securityMode = "SIGNED",
            route = listOf("relay-a", "relay-b"),
            payloadBytes = "hello direct".encodeToByteArray(),
        )

        val event = bridge.buildEvent(envelope)

        assertEquals(NostrKind.TEXT_NOTE, event.kind)
        assertNotNull(event.sig)
        assertEquals("direct", event.tags.first { tag -> tag.first() == "im" }[1])
        assertEquals("peer-remote", event.tags.first { tag -> tag.first() == "r" }[1])
        assertEquals("relay-a>relay-b", event.tags.first { tag -> tag.first() == "route" }[1])
        assertTrue(event.isValid())
    }

    private fun directEvent(
        senderId: String = "peer-remote",
        recipientId: String = localPeerId,
        conversationId: String = "mesh-peer-remote",
        route: String? = null,
    ): NostrEvent = NostrEvent(
        id = "abcd".repeat(16),
        pubkey = "1234".repeat(16),
        createdAt = 1_716_000_000,
        kind = NostrKind.TEXT_NOTE,
        tags = buildList {
            add(listOf("im", "direct"))
            add(listOf("sender", senderId))
            add(listOf("r", recipientId))
            add(listOf("conversation", conversationId))
            add(listOf("x", "msg-direct"))
            if (route != null) {
                add(listOf("route", route))
            }
        },
        content = "hello from relay",
        sig = "ef01".repeat(32),
    )

    private fun channelEvent(threadKey: String): NostrEvent = NostrEvent(
        id = "bcde".repeat(16),
        pubkey = "5678".repeat(16),
        createdAt = 1_716_000_100,
        kind = NostrKind.TEXT_NOTE,
        tags = listOf(
            listOf("im", "channel"),
            listOf("h", threadKey),
        ),
        content = "ops message",
        sig = "ab12".repeat(32),
    )

    private fun geohashEvent(geohash: String): NostrEvent = NostrEvent(
        id = "cdef".repeat(16),
        pubkey = "9abc".repeat(16),
        createdAt = 1_716_000_200,
        kind = NostrKind.EPHEMERAL_EVENT,
        tags = listOf(
            listOf("im", "geohash"),
            listOf("g", geohash),
        ),
        content = "nearby message",
        sig = "cd34".repeat(32),
    )
}
