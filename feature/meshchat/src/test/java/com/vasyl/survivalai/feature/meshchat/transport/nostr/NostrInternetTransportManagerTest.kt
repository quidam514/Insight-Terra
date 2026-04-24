package com.vasyl.survivalai.feature.meshchat.transport.nostr

import com.vasyl.survivalai.core.data.db.entity.MeshPeerEntity
import com.vasyl.survivalai.feature.meshchat.data.InMemoryMeshPeerStore
import com.vasyl.survivalai.feature.meshchat.data.meshPeerCapabilities
import com.vasyl.survivalai.feature.meshchat.data.nostrPublicKeyHex
import com.vasyl.survivalai.feature.meshchat.protocol.MeshEnvelope
import com.vasyl.survivalai.feature.meshchat.protocol.MeshMessageType
import com.vasyl.survivalai.feature.meshchat.transport.MeshTransportEvent
import kotlinx.coroutines.async
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NostrInternetTransportManagerTest {
    @Test
    fun `publishToInternet uses gift wrap for peers with learned relay keys`() = runBlocking {
        val localIdentity = generateIdentity()
        val remoteIdentity = generateIdentity()
        val peerStore = InMemoryMeshPeerStore(
            mutableMapOf(
                "peer-bravo" to peer(
                    peerId = "peer-bravo",
                    capabilities = meshPeerCapabilities(
                        nostrPublicKeyHex = remoteIdentity.publicKeyHex,
                        supportsPrivateDirect = true,
                    ),
                ),
            ),
        )
        val relayGateway = FakeNostrRelayGateway()
        val manager = NostrInternetTransportManager(
            localPeerId = "peer-alpha",
            globalIdentity = localIdentity,
            relayManager = relayGateway,
            peerStore = peerStore,
            localDisplayName = "Alpha",
        )

        manager.publishToInternet(
            MeshEnvelope(
                messageId = "msg-private-1",
                senderId = "peer-alpha",
                recipientId = "peer-bravo",
                conversationId = "mesh-peer-bravo",
                timestampMs = 1_716_000_000_000,
                type = MeshMessageType.Text,
                threadType = "DIRECT",
                transportScope = "NOSTR",
                securityMode = "SIGNED",
                payloadBytes = "private over relay".encodeToByteArray(),
            ),
        )

        val event = relayGateway.publishedEvents.single { publishedEvent ->
            publishedEvent.kind == NostrKind.GIFT_WRAP
        }
        assertEquals(NostrKind.GIFT_WRAP, event.kind)
        assertEquals(remoteIdentity.publicKeyHex, event.tags.single()[1])
        assertTrue(event.content.startsWith("v2:"))
    }

    @Test
    fun `startRuntime publishes identity announcement and learns remote key from identity event`() = runBlocking {
        val localIdentity = generateIdentity()
        val remoteIdentity = generateIdentity()
        val peers = mutableMapOf<String, MeshPeerEntity>()
        val peerStore = InMemoryMeshPeerStore(peers)
        val relayGateway = FakeNostrRelayGateway()
        val manager = NostrInternetTransportManager(
            localPeerId = "peer-alpha",
            globalIdentity = localIdentity,
            relayManager = relayGateway,
            peerStore = peerStore,
            localDisplayName = "Alpha",
        )

        manager.startRuntime()
        relayGateway.emit(
            NostrEvent(
                pubkey = remoteIdentity.publicKeyHex,
                createdAt = 1_716_000_111,
                kind = NostrKind.TEXT_NOTE,
                tags = listOf(
                    listOf("im", "identity"),
                    listOf("peer", "peer-bravo"),
                ),
                content = "Bravo",
            ).sign(remoteIdentity.privateKeyHex),
        )

        assertTrue(relayGateway.started)
        assertTrue(relayGateway.publishedEvents.any { event ->
            event.tagValue("im") == "identity" && event.tagValue("peer") == "peer-alpha"
        })
        withTimeout(2_000L) {
            while (!peers.containsKey("peer-bravo")) {
                delay(10L)
            }
        }
        assertEquals(remoteIdentity.publicKeyHex, peers.getValue("peer-bravo").nostrPublicKeyHex())
    }

    @Test
    fun `startRuntime emits peer update when relay identity is learned`() = runBlocking {
        val localIdentity = generateIdentity()
        val remoteIdentity = generateIdentity()
        val peerStore = InMemoryMeshPeerStore(mutableMapOf())
        val relayGateway = FakeNostrRelayGateway()
        val manager = NostrInternetTransportManager(
            localPeerId = "peer-alpha",
            globalIdentity = localIdentity,
            relayManager = relayGateway,
            peerStore = peerStore,
            localDisplayName = "Alpha",
        )

        manager.startRuntime()
        val pendingEvent = async(start = CoroutineStart.UNDISPATCHED) {
            withTimeout(2_000L) {
                manager.events.first()
            }
        }

        relayGateway.emit(
            NostrEvent(
                pubkey = remoteIdentity.publicKeyHex,
                createdAt = 1_716_000_111,
                kind = NostrKind.TEXT_NOTE,
                tags = listOf(
                    listOf("im", "identity"),
                    listOf("peer", "peer-bravo"),
                ),
                content = "Bravo",
            ).sign(remoteIdentity.privateKeyHex),
        )

        val event = pendingEvent.await() as MeshTransportEvent.PeerObserved
        assertEquals("peer-bravo", event.peerId)
        assertEquals("NOSTR", event.transportType)
        assertEquals("Bravo", event.displayName)
    }

    @Test
    fun `publishToInternet refuses plaintext direct fallback when peer relay key is unknown`() = runBlocking {
        val localIdentity = generateIdentity()
        val peerStore = InMemoryMeshPeerStore(
            mutableMapOf(
                "peer-bravo" to peer(
                    peerId = "peer-bravo",
                    capabilities = meshPeerCapabilities(
                        supportsPrivateDirect = false,
                    ),
                ).copy(transportType = "NOSTR"),
            ),
        )
        val relayGateway = FakeNostrRelayGateway()
        val manager = NostrInternetTransportManager(
            localPeerId = "peer-alpha",
            globalIdentity = localIdentity,
            relayManager = relayGateway,
            peerStore = peerStore,
            localDisplayName = "Alpha",
        )

        val result = manager.publishToInternet(
            MeshEnvelope(
                messageId = "msg-private-3",
                senderId = "peer-alpha",
                recipientId = "peer-bravo",
                conversationId = "mesh-peer-bravo",
                timestampMs = 1_716_000_333_000,
                type = MeshMessageType.Text,
                threadType = "DIRECT",
                transportScope = "NOSTR",
                securityMode = "SIGNED",
                payloadBytes = "should stay private".encodeToByteArray(),
            ),
        )

        assertTrue(result.isFailure)
        assertFalse(relayGateway.publishedEvents.any { event ->
            event.kind == NostrKind.TEXT_NOTE && event.tagValue("conversation") == "mesh-peer-bravo"
        })
    }

    @Test
    fun `gift wrap relay event emits decrypted direct envelope`() = runBlocking {
        val localIdentity = generateIdentity()
        val remoteIdentity = generateIdentity()
        val peerStore = InMemoryMeshPeerStore(mutableMapOf())
        val relayGateway = FakeNostrRelayGateway()
        val manager = NostrInternetTransportManager(
            localPeerId = "peer-alpha",
            globalIdentity = localIdentity,
            relayManager = relayGateway,
            peerStore = peerStore,
            localDisplayName = "Alpha",
        )
        val protocol = NostrPrivateMessageProtocol(localPeerId = "peer-alpha")
        manager.startRuntime()
        val pendingEvent = async(start = CoroutineStart.UNDISPATCHED) {
            withTimeout(2_000L) {
                manager.events.first()
            }
        }

        relayGateway.emit(
            protocol.createPrivateMessage(
                envelope = MeshEnvelope(
                    messageId = "msg-private-2",
                    senderId = "peer-bravo",
                    recipientId = "peer-alpha",
                    conversationId = "mesh-peer-bravo",
                    timestampMs = 1_716_000_222_000,
                    type = MeshMessageType.Text,
                    threadType = "DIRECT",
                    transportScope = "NOSTR",
                    securityMode = "SIGNED",
                    route = listOf("relay-a", "relay-b"),
                    payloadBytes = "wrapped hello".encodeToByteArray(),
                ),
                recipientPublicKeyHex = localIdentity.publicKeyHex,
                senderIdentity = remoteIdentity,
            ),
        )

        val event = pendingEvent.await() as MeshTransportEvent.EnvelopeReceived
        assertEquals("peer-bravo", event.peerId)
        assertEquals("NOSTR", event.transportType)
        assertEquals("wrapped hello", event.envelope.payloadBytes.decodeToString())
        assertEquals(listOf("relay-a", "relay-b"), event.envelope.route)
        assertNotNull(peerStore.get("peer-bravo")?.nostrPublicKeyHex())
    }

    private fun generateIdentity(): NostrIdentity =
        NostrCrypto.generateKeyPair().let { (privateKeyHex, publicKeyHex) ->
            NostrIdentity(privateKeyHex = privateKeyHex, publicKeyHex = publicKeyHex)
        }

    private fun peer(
        peerId: String,
        capabilities: String? = null,
    ): MeshPeerEntity = MeshPeerEntity(
        peerId = peerId,
        displayName = peerId,
        alias = null,
        transportType = "BLE",
        publicKeyBytes = null,
        firstSeenAtMs = 1L,
        lastSeenAtMs = 1L,
        trustState = "UNKNOWN",
        isNearby = false,
        capabilities = capabilities,
    )
}

private class FakeNostrRelayGateway : NostrRelayGateway {
    override val isConnected = MutableStateFlow(true)
    val publishedEvents = mutableListOf<NostrEvent>()
    var started = false
    private val subscriptions = mutableListOf<Pair<NostrFilter, (NostrEvent) -> Unit>>()

    override fun start() {
        started = true
    }

    override fun stop() = Unit

    override fun publish(event: NostrEvent) {
        publishedEvents += event
    }

    override fun subscribe(
        filter: NostrFilter,
        id: String,
        handler: (NostrEvent) -> Unit,
    ): String {
        subscriptions += filter to handler
        return if (id.isBlank()) "sub-${subscriptions.size}" else id
    }

    override fun unsubscribe(subscriptionId: String) = Unit

    fun emit(event: NostrEvent) {
        subscriptions
            .filter { (filter, _) -> filter.matches(event) }
            .forEach { (_, handler) -> handler(event) }
    }
}

private fun NostrEvent.tagValue(name: String): String? =
    tags.firstOrNull { tag -> tag.firstOrNull() == name }?.getOrNull(1)
