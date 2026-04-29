package com.vasyl.survivalai.feature.meshchat.data

import com.vasyl.survivalai.core.common.model.DraftChatAttachment
import com.vasyl.survivalai.core.common.model.LlmRuntimeSettings
import com.vasyl.survivalai.core.common.model.PlantAssetInstallState
import com.vasyl.survivalai.core.common.model.SavedMapViewport
import com.vasyl.survivalai.core.data.db.dao.MeshPathPointDao
import com.vasyl.survivalai.core.data.db.entity.MeshConversationEntity
import com.vasyl.survivalai.core.data.db.entity.MeshMessageEntity
import com.vasyl.survivalai.core.data.db.entity.MeshPathPointEntity
import com.vasyl.survivalai.core.data.db.entity.MeshPeerEntity
import com.vasyl.survivalai.core.data.preferences.AppPreferences
import com.vasyl.survivalai.core.data.preferences.AppPreferencesRepository
import com.vasyl.survivalai.core.data.preferences.LegacyAgentConfiguration
import com.vasyl.survivalai.feature.meshchat.identity.MeshIdentityManager
import com.vasyl.survivalai.feature.meshchat.protocol.MeshDuplicateFilter
import com.vasyl.survivalai.feature.meshchat.protocol.MeshEnvelope
import com.vasyl.survivalai.feature.meshchat.protocol.MeshMessageType
import com.vasyl.survivalai.feature.meshchat.transport.MeshTransportAvailability
import com.vasyl.survivalai.feature.meshchat.transport.MeshTransportEvent
import com.vasyl.survivalai.feature.meshchat.transport.MeshTransportManager
import com.vasyl.survivalai.feature.meshchat.transport.MeshMessageNotifier
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MeshChatRepositoryTest {

    @Test
    fun `sendMessage queues when peer is unavailable`() = runBlocking {
        val environment = repositoryEnvironment(peerNearby = false)

        environment.repository.sendMessage(conversationId = environment.conversationId, body = "stay dark")

        assertTrue(environment.transport.sentEnvelopes.isEmpty())
        assertEquals("QUEUED", environment.messages.single().status)
    }

    @Test
    fun `sendMessage uses transport when peer is nearby`() = runBlocking {
        val environment = repositoryEnvironment(peerNearby = true)

        environment.repository.sendMessage(conversationId = environment.conversationId, body = "check in")

        assertEquals(1, environment.transport.sentEnvelopes.size)
        assertEquals("SENDING", environment.messages.single().status)
    }

    @Test
    fun `sendMessage preserves debug local transport for nearby emulator peers`() = runBlocking {
        val environment = repositoryEnvironment(
            peerNearby = true,
            peerTransportType = "DEBUG_LOCAL",
        )

        environment.repository.sendMessage(conversationId = environment.conversationId, body = "check in")

        assertEquals("DEBUG_LOCAL", environment.transport.sentEnvelopes.single().transportScope)
    }

    @Test
    fun `debug local peer observation publishes profile over debug transport`() = runBlocking {
        val environment = repositoryEnvironment(
            peerNearby = false,
            peerTransportType = "DEBUG_LOCAL",
            preferences = AppPreferences(
                meshLocalPeerId = "local-alpha",
                meshDisplayName = "Alpha",
            ),
        )

        environment.transport.events.emit(
            MeshTransportEvent.PeerObserved(
                peerId = "peer-bravo",
                transportType = "DEBUG_LOCAL",
                displayName = "Bravo",
            ),
        )

        val profile = environment.transport.sentEnvelopes.single { it.type == MeshMessageType.Profile }
        assertEquals("DEBUG_LOCAL", profile.transportScope)
    }

    @Test
    fun `incoming debug local direct text keeps sender nearby and receipts on debug transport`() = runBlocking {
        val environment = repositoryEnvironment(
            peerNearby = true,
            peerTransportType = "DEBUG_LOCAL",
        )
        val envelope = MeshEnvelope(
            messageId = UUID.randomUUID().toString(),
            senderId = "peer-bravo",
            recipientId = "local-alpha",
            conversationId = "conv-bravo",
            timestampMs = 77L,
            ttl = 3,
            type = MeshMessageType.Text,
            transportScope = "DEBUG_LOCAL",
            payloadBytes = "copy once".encodeToByteArray(),
            signature = "sig-peer-bravo".encodeToByteArray(),
        )

        environment.transport.events.emit(
            MeshTransportEvent.PeerObserved(
                peerId = "peer-bravo",
                transportType = "DEBUG_LOCAL",
                displayName = "Bravo",
            ),
        )
        environment.transport.sentEnvelopes.clear()
        environment.transport.events.emit(
            MeshTransportEvent.EnvelopeReceived(
                peerId = "peer-bravo",
                transportType = "DEBUG_LOCAL",
                envelope = envelope,
            ),
        )

        assertTrue(environment.peers.getValue("peer-bravo").isNearby)
        assertEquals("RECEIVED", environment.messages.single().status)
        val receipt = environment.transport.sentEnvelopes.single { it.type == MeshMessageType.DeliveryReceipt }
        assertEquals("DEBUG_LOCAL", receipt.transportScope)
    }

    @Test
    fun `ack event marks outbound message delivered`() = runBlocking {
        val environment = repositoryEnvironment(peerNearby = true)
        environment.repository.sendMessage(conversationId = environment.conversationId, body = "ack me")
        val messageId = environment.messages.single().messageId

        environment.transport.events.emit(MeshTransportEvent.AckReceived(messageId = messageId))

        assertEquals("DELIVERED", environment.messages.single().status)
    }

    @Test
    fun `incoming text creates a single persisted message even when duplicated`() = runBlocking {
        val environment = repositoryEnvironment(peerNearby = true)
        val envelope = MeshEnvelope(
            messageId = UUID.randomUUID().toString(),
            senderId = "peer-bravo",
            recipientId = "local-alpha",
            conversationId = "conv-bravo",
            timestampMs = 77L,
            ttl = 3,
            type = MeshMessageType.Text,
            payloadBytes = "copy once".encodeToByteArray(),
            signature = null,
        )

        environment.transport.events.emit(
            MeshTransportEvent.EnvelopeReceived(
                peerId = "peer-bravo",
                transportType = "BLE",
                envelope = envelope,
            ),
        )
        environment.transport.events.emit(
            MeshTransportEvent.EnvelopeReceived(
                peerId = "peer-bravo",
                transportType = "BLE",
                envelope = envelope,
            ),
        )

        assertEquals(1, environment.messages.size)
        assertEquals("RECEIVED", environment.messages.single().status)
    }

    @Test
    fun `incoming text creates missing conversation before message insert`() = runBlocking {
        val environment = repositoryEnvironment(
            peerNearby = true,
            enforceConversationBeforeMessageInsert = true,
        )
        val envelope = MeshEnvelope(
            messageId = UUID.randomUUID().toString(),
            senderId = "peer-charlie",
            recipientId = "local-alpha",
            conversationId = "mesh-peer-charlie",
            timestampMs = 88L,
            ttl = 3,
            type = MeshMessageType.Text,
            payloadBytes = "first contact".encodeToByteArray(),
            signature = null,
        )

        environment.transport.events.emit(
            MeshTransportEvent.EnvelopeReceived(
                peerId = "peer-charlie",
                transportType = "BLE",
                envelope = envelope,
            ),
        )

        assertEquals("mesh-peer-charlie", environment.messages.single().conversationId)
        assertTrue(environment.conversations.containsKey("mesh-peer-charlie"))
    }

    @Test
    fun `relayed incoming direct text is attributed to sender rather than hop`() = runBlocking {
        val environment = repositoryEnvironment(peerNearby = false)
        environment.conversations.remove(environment.conversationId)
        val envelope = MeshEnvelope(
            messageId = UUID.randomUUID().toString(),
            senderId = "peer-bravo",
            recipientId = "local-alpha",
            conversationId = "conv-relayed-bravo",
            timestampMs = 91L,
            ttl = 2,
            type = MeshMessageType.Text,
            route = listOf("peer-delta", "local-alpha"),
            payloadBytes = "via delta".encodeToByteArray(),
            signature = "sig-peer-bravo".encodeToByteArray(),
        )

        environment.transport.events.emit(
            MeshTransportEvent.EnvelopeReceived(
                peerId = "peer-delta",
                transportType = "BLE",
                envelope = envelope,
            ),
        )

        val conversation = environment.conversations.getValue("conv-relayed-bravo")
        assertEquals("peer-bravo", conversation.peerId)
        assertEquals("Bravo", conversation.displayLabel)
        assertEquals("peer-bravo", environment.messages.single().senderId)
        assertFalse(environment.peers.getValue("peer-bravo").isNearby)
        assertTrue(environment.peers.getValue("peer-delta").isNearby)
    }

    @Test
    fun `already persisted incoming text does not increment unread count again`() = runBlocking {
        val messageId = UUID.randomUUID().toString()
        val environment = repositoryEnvironment(peerNearby = true, unreadCount = 2)
        environment.conversations[environment.conversationId] = environment.conversations.getValue(environment.conversationId).copy(
            lastMessagePreview = "copy once",
            lastMessageAtMs = 70L,
        )
        environment.messageStore += MeshMessageEntity(
            messageId = messageId,
            conversationId = environment.conversationId,
            senderId = "peer-bravo",
            recipientId = "local-alpha",
            body = "copy once",
            createdAtMs = 70L,
            receivedAtMs = 70L,
            status = "RECEIVED",
            direction = "INCOMING",
            transportType = "BLE",
            errorMessage = null,
        )
        val envelope = MeshEnvelope(
            messageId = messageId,
            senderId = "peer-bravo",
            recipientId = "local-alpha",
            conversationId = environment.conversationId,
            timestampMs = 77L,
            ttl = 3,
            type = MeshMessageType.Text,
            payloadBytes = "duplicate body".encodeToByteArray(),
            signature = null,
        )

        environment.transport.events.emit(
            MeshTransportEvent.EnvelopeReceived(
                peerId = "peer-bravo",
                transportType = "BLE",
                envelope = envelope,
            ),
        )

        val conversation = environment.conversations.getValue(environment.conversationId)
        assertEquals(2, conversation.unreadCount)
        assertEquals("copy once", conversation.lastMessagePreview)
        assertEquals(70L, conversation.lastMessageAtMs)
    }

    @Test
    fun `incoming text notifies after first persistence only`() = runBlocking {
        val notifier = RecordingMeshMessageNotifier()
        val environment = repositoryEnvironment(peerNearby = true, notifier = notifier)
        val envelope = MeshEnvelope(
            messageId = UUID.randomUUID().toString(),
            senderId = "peer-bravo",
            recipientId = "local-alpha",
            conversationId = "conv-bravo",
            timestampMs = 77L,
            ttl = 3,
            type = MeshMessageType.Text,
            payloadBytes = "copy once".encodeToByteArray(),
            signature = null,
        )

        repeat(2) {
            environment.transport.events.emit(
                MeshTransportEvent.EnvelopeReceived(
                    peerId = "peer-bravo",
                    transportType = "BLE",
                    envelope = envelope,
                ),
            )
        }

        assertEquals(listOf("conv-bravo|Bravo|copy once"), notifier.notifications)
    }

    @Test
    fun `incoming text does not notify while conversation is visible`() = runBlocking {
        val notifier = RecordingMeshMessageNotifier()
        val environment = repositoryEnvironment(peerNearby = true, notifier = notifier)
        environment.repository.setConversationVisible("conv-bravo", true)
        val envelope = MeshEnvelope(
            messageId = UUID.randomUUID().toString(),
            senderId = "peer-bravo",
            recipientId = "local-alpha",
            conversationId = "conv-bravo",
            timestampMs = 77L,
            ttl = 3,
            type = MeshMessageType.Text,
            payloadBytes = "visible thread".encodeToByteArray(),
            signature = null,
        )

        environment.transport.events.emit(
            MeshTransportEvent.EnvelopeReceived(
                peerId = "peer-bravo",
                transportType = "BLE",
                envelope = envelope,
            ),
        )

        assertTrue(notifier.notifications.isEmpty())
        assertEquals(0, environment.conversations.getValue("conv-bravo").unreadCount)
    }

    @Test
    fun `resetRuntimeState clears visible conversation notification suppression`() = runBlocking {
        val notifier = RecordingMeshMessageNotifier()
        val environment = repositoryEnvironment(peerNearby = true, notifier = notifier)
        environment.repository.setConversationVisible("conv-bravo", true)
        environment.repository.resetRuntimeState()
        val envelope = MeshEnvelope(
            messageId = UUID.randomUUID().toString(),
            senderId = "peer-bravo",
            recipientId = "local-alpha",
            conversationId = "conv-bravo",
            timestampMs = 77L,
            ttl = 3,
            type = MeshMessageType.Text,
            payloadBytes = "after reset".encodeToByteArray(),
            signature = null,
        )

        environment.transport.events.emit(
            MeshTransportEvent.EnvelopeReceived(
                peerId = "peer-bravo",
                transportType = "BLE",
                envelope = envelope,
            ),
        )

        assertEquals(listOf("conv-bravo|Bravo|after reset"), notifier.notifications)
    }

    @Test
    fun `incoming contact location does not store remote path while local path tracking is disabled`() = runBlocking {
        val environment = repositoryEnvironment(
            peerNearby = true,
            preferences = AppPreferences(
                meshLocationSharingEnabled = true,
                meshPathTrackingEnabled = false,
            ),
        )
        environment.peers["peer-bravo"] = environment.peers.getValue("peer-bravo").copy(contactState = "CONTACT")

        environment.transport.events.emit(incomingLocationShare(pathTrackingEnabled = true))

        assertEquals(43.71, environment.peers.getValue("peer-bravo").lastLatitude ?: 0.0, 0.0001)
        assertTrue(environment.pathPoints.isEmpty())
    }

    @Test
    fun `incoming contact location stores remote path only when local path tracking is enabled`() = runBlocking {
        val environment = repositoryEnvironment(
            peerNearby = true,
            preferences = AppPreferences(
                meshLocationSharingEnabled = true,
                meshPathTrackingEnabled = true,
            ),
        )
        environment.peers["peer-bravo"] = environment.peers.getValue("peer-bravo").copy(contactState = "CONTACT")

        environment.transport.events.emit(incomingLocationShare(pathTrackingEnabled = true))

        assertEquals(1, environment.pathPoints.size)
        assertEquals("peer-bravo", environment.pathPoints.single().peerId)
    }

    @Test
    fun `peer observed flushes queued outbound messages`() = runBlocking {
        val environment = repositoryEnvironment(peerNearby = false)
        environment.repository.sendMessage(conversationId = environment.conversationId, body = "flush me")
        val queuedMessage = environment.messages.single()

        environment.transport.events.emit(
            MeshTransportEvent.PeerObserved(
                peerId = "peer-bravo",
                transportType = "BLE",
                displayName = "Bravo",
            ),
        )

        assertTrue(environment.transport.sentEnvelopes.map(MeshEnvelope::messageId).contains(queuedMessage.messageId))
        assertEquals("SENDING", environment.messages.single().status)
    }

    @Test
    fun `message timeout requeues while retry budget remains`() = runBlocking {
        val environment = repositoryEnvironment(peerNearby = true, sendTimeoutMs = 30L)

        environment.repository.sendMessage(conversationId = environment.conversationId, body = "time me out")
        Thread.sleep(120L)

        assertEquals("QUEUED", environment.messages.single().status)
        assertEquals(1, environment.messages.single().retryCount)
    }

    @Test
    fun `message timeout fails after max retry attempts`() = runBlocking {
        val environment = repositoryEnvironment(peerNearby = true, sendTimeoutMs = 30L)

        environment.repository.sendMessage(conversationId = environment.conversationId, body = "time me out")
        Thread.sleep(120L)
        environment.transport.events.emit(
            MeshTransportEvent.PeerObserved(
                peerId = "peer-bravo",
                transportType = "BLE",
                displayName = "Bravo",
            ),
        )
        Thread.sleep(120L)
        environment.transport.events.emit(
            MeshTransportEvent.PeerObserved(
                peerId = "peer-bravo",
                transportType = "BLE",
                displayName = "Bravo",
            ),
        )
        Thread.sleep(120L)

        assertEquals("FAILED", environment.messages.single().status)
        assertEquals(3, environment.messages.single().retryCount)
    }

    @Test
    fun `transport failures requeue until max retry attempts is reached`() = runBlocking {
        val environment = repositoryEnvironment(peerNearby = true, transportFailures = 3)

        environment.repository.sendMessage(conversationId = environment.conversationId, body = "retry me")
        assertEquals("QUEUED", environment.messages.single().status)
        assertEquals(1, environment.messages.single().retryCount)

        environment.transport.events.emit(
            MeshTransportEvent.PeerObserved(
                peerId = "peer-bravo",
                transportType = "BLE",
                displayName = "Bravo",
            ),
        )
        assertEquals("QUEUED", environment.messages.single().status)
        assertEquals(2, environment.messages.single().retryCount)

        environment.transport.events.emit(
            MeshTransportEvent.PeerObserved(
                peerId = "peer-bravo",
                transportType = "BLE",
                displayName = "Bravo",
            ),
        )
        assertEquals("FAILED", environment.messages.single().status)
        assertEquals(3, environment.messages.single().retryCount)
        assertEquals(3, environment.transport.sentEnvelopes.count { it.type == MeshMessageType.Text })
    }

    @Test
    fun `peer lost event marks peer unavailable`() = runBlocking {
        val environment = repositoryEnvironment(peerNearby = true)

        environment.transport.events.emit(MeshTransportEvent.PeerLost(peerId = "peer-bravo"))

        assertFalse(environment.peers.getValue("peer-bravo").isNearby)
    }

    @Test
    fun `markConversationRead clears unread count`() = runBlocking {
        val environment = repositoryEnvironment(peerNearby = true, unreadCount = 3)

        environment.repository.markConversationRead(environment.conversationId)

        assertEquals(0, environment.conversations.getValue(environment.conversationId).unreadCount)
    }

    @Test
    fun `ensureChannelConversation creates stable channel thread without peer binding`() = runBlocking {
        val environment = repositoryEnvironment(peerNearby = true)

        val firstId = environment.repository.ensureChannelConversation(channelKey = "ops", displayLabel = "#ops")
        val secondId = environment.repository.ensureChannelConversation(channelKey = "ops", displayLabel = "#ops")

        assertEquals(firstId, secondId)
        val conversation = environment.conversations.getValue(firstId)
        assertEquals("CHANNEL", conversation.conversationType)
        assertEquals("ops", conversation.threadKey)
        assertEquals("#ops", conversation.displayLabel)
        assertEquals("HYBRID", conversation.transportHint)
        assertNull(conversation.peerId)
        assertTrue(environment.transport.registeredThreads.contains("CHANNEL:ops"))
    }

    @Test
    fun `ensureLocationConversation creates geohash thread with internet transport hint`() = runBlocking {
        val environment = repositoryEnvironment(peerNearby = true)

        val conversationId = environment.repository.ensureLocationConversation(
            geohash = "dr5rsj7",
            displayLabel = "block #dr5rsj7",
        )

        val conversation = environment.conversations.getValue(conversationId)
        assertEquals("GEOHASH", conversation.conversationType)
        assertEquals("dr5rsj7", conversation.threadKey)
        assertEquals("NOSTR", conversation.transportHint)
        assertEquals("block #dr5rsj7", conversation.displayLabel)
        assertNull(conversation.peerId)
        assertTrue(environment.transport.registeredThreads.contains("GEOHASH:dr5rsj7"))
    }

    @Test
    fun `sendMessage broadcasts signed channel envelope for channel conversations`() = runBlocking {
        val environment = repositoryEnvironment(peerNearby = true)
        val conversationId = environment.repository.ensureChannelConversation(
            channelKey = "ops",
            displayLabel = "#ops",
        )

        environment.repository.sendMessage(conversationId = conversationId, body = "status green")

        assertEquals(1, environment.transport.broadcastEnvelopes.size)
        val envelope = environment.transport.broadcastEnvelopes.single()
        assertEquals(MeshMessageType.ChannelText, envelope.type)
        assertEquals("CHANNEL", envelope.threadType)
        assertEquals("ops", envelope.threadKey)
        assertEquals("HYBRID", envelope.transportScope)
        assertNotNull(envelope.signature)
        assertEquals("SENT", environment.messages.single { it.conversationId == conversationId }.status)
    }

    @Test
    fun `sendMessage publishes signed geohash envelope for location conversations`() = runBlocking {
        val environment = repositoryEnvironment(peerNearby = true)
        val conversationId = environment.repository.ensureLocationConversation(
            geohash = "dr5rsj7",
            displayLabel = "block #dr5rsj7",
        )

        environment.repository.sendMessage(conversationId = conversationId, body = "river rising")

        assertTrue(environment.transport.broadcastEnvelopes.isEmpty())
        assertEquals(1, environment.transport.internetEnvelopes.size)
        val envelope = environment.transport.internetEnvelopes.single()
        assertEquals(MeshMessageType.LocationText, envelope.type)
        assertEquals("GEOHASH", envelope.threadType)
        assertEquals("dr5rsj7", envelope.threadKey)
        assertEquals("NOSTR", envelope.transportScope)
        assertNotNull(envelope.signature)
        assertEquals("SENT", environment.messages.single { it.conversationId == conversationId }.status)
    }

    @Test
    fun `sendMessage uses internet direct path when peer advertises nostr capability`() = runBlocking {
        val environment = repositoryEnvironment(peerNearby = false)
        val (_, publicKeyHex) = com.vasyl.survivalai.feature.meshchat.transport.nostr.NostrCrypto.generateKeyPair()
        environment.peers["peer-bravo"] = environment.peers.getValue("peer-bravo").copy(
            capabilities = meshPeerCapabilities(
                nostrPublicKeyHex = publicKeyHex,
                supportsPrivateDirect = true,
            ),
        )

        environment.repository.sendMessage(conversationId = environment.conversationId, body = "relay fallback")

        assertTrue(environment.transport.sentEnvelopes.isEmpty())
        assertEquals(1, environment.transport.internetEnvelopes.size)
        assertEquals("NOSTR", environment.transport.internetEnvelopes.single().transportScope)
        assertEquals("SENT", environment.messages.single().status)
    }

    @Test
    fun `sendMessage keeps direct message queued when peer lacks private relay key`() = runBlocking {
        val environment = repositoryEnvironment(peerNearby = false)
        environment.peers["peer-bravo"] = environment.peers.getValue("peer-bravo").copy(
            transportType = "NOSTR",
            capabilities = meshPeerCapabilities(
                supportsPrivateDirect = false,
            ),
        )

        environment.repository.sendMessage(conversationId = environment.conversationId, body = "hold for relay key")

        assertTrue(environment.transport.internetEnvelopes.isEmpty())
        assertEquals("QUEUED", environment.messages.single().status)
    }

    @Test
    fun `repository startup re-registers persisted channel and geohash threads`() = runBlocking {
        val environment = repositoryEnvironment(
            peerNearby = true,
            extraConversations = listOf(
                MeshConversationEntity(
                    conversationId = "mesh-channel-ops",
                    peerId = null,
                    conversationType = "CHANNEL",
                    threadKey = "ops",
                    displayLabel = "#ops",
                    transportHint = "HYBRID",
                    securityMode = "SIGNED",
                    createdAtMs = 10L,
                    updatedAtMs = 10L,
                    unreadCount = 0,
                    lastMessagePreview = null,
                    lastMessageAtMs = null,
                    isArchived = false,
                    isMuted = false,
                ),
                MeshConversationEntity(
                    conversationId = "mesh-geohash-dr5rsj7",
                    peerId = null,
                    conversationType = "GEOHASH",
                    threadKey = "dr5rsj7",
                    displayLabel = "block #dr5rsj7",
                    transportHint = "NOSTR",
                    securityMode = "SIGNED",
                    createdAtMs = 20L,
                    updatedAtMs = 20L,
                    unreadCount = 0,
                    lastMessagePreview = null,
                    lastMessageAtMs = null,
                    isArchived = false,
                    isMuted = false,
                ),
            ),
        )

        assertTrue(environment.transport.registeredThreads.contains("CHANNEL:ops"))
        assertTrue(environment.transport.registeredThreads.contains("GEOHASH:dr5rsj7"))
    }

    @Test
    fun `announcement gossip teaches route used for offline direct send`() = runBlocking {
        val environment = repositoryEnvironment(peerNearby = true)
        val announcement = MeshEnvelope(
            messageId = UUID.randomUUID().toString(),
            senderId = "peer-bravo",
            recipientId = null,
            conversationId = "mesh-announcement-peer-bravo",
            timestampMs = 101L,
            ttl = 3,
            type = MeshMessageType.Announcement,
            threadType = "SYSTEM",
            threadKey = "topology",
            transportScope = "BLE",
            securityMode = "SIGNED",
            route = emptyList(),
            payloadBytes = "peer-charlie".encodeToByteArray(),
            signature = "sig-peer-bravo".encodeToByteArray(),
        )

        environment.transport.events.emit(
            MeshTransportEvent.EnvelopeReceived(
                peerId = "peer-bravo",
                transportType = "BLE",
                envelope = announcement,
            ),
        )
        environment.peers["peer-charlie"] = environment.peers.getValue("peer-charlie").copy(isNearby = false)
        val conversationId = environment.repository.ensureConversation("peer-charlie")

        environment.repository.sendMessage(conversationId = conversationId, body = "route it")

        assertEquals(1, environment.transport.sentTargets.size)
        assertEquals("peer-bravo", environment.transport.sentTargets.single())
        assertEquals(listOf("peer-bravo", "peer-charlie"), environment.transport.sentEnvelopes.single().route)
        assertEquals("SENDING", environment.messages.single { it.conversationId == conversationId }.status)
    }

    @Test
    fun `routed envelope for another peer relays to next hop instead of persisting locally`() = runBlocking {
        val environment = repositoryEnvironment(peerNearby = true)
        val routedEnvelope = MeshEnvelope(
            messageId = UUID.randomUUID().toString(),
            senderId = "peer-bravo",
            recipientId = "peer-charlie",
            conversationId = "mesh-peer-charlie",
            timestampMs = 55L,
            ttl = 3,
            type = MeshMessageType.Text,
            threadType = "DIRECT",
            threadKey = null,
            transportScope = "BLE",
            securityMode = "SIGNED",
            route = listOf("local-alpha", "peer-delta", "peer-charlie"),
            payloadBytes = "forward only".encodeToByteArray(),
            signature = "sig-peer-bravo".encodeToByteArray(),
        )

        environment.transport.events.emit(
            MeshTransportEvent.EnvelopeReceived(
                peerId = "peer-bravo",
                transportType = "BLE",
                envelope = routedEnvelope,
            ),
        )

        assertTrue(environment.messages.isEmpty())
        assertEquals(listOf("peer-delta"), environment.transport.sentTargets)
        assertEquals(1, environment.transport.sentEnvelopes.size)
        assertEquals("peer-charlie", environment.transport.sentEnvelopes.single().recipientId)
    }

    @Test
    fun `routed envelope with exhausted ttl is dropped instead of relayed`() = runBlocking {
        val environment = repositoryEnvironment(peerNearby = true)
        val routedEnvelope = MeshEnvelope(
            messageId = UUID.randomUUID().toString(),
            senderId = "peer-bravo",
            recipientId = "peer-charlie",
            conversationId = "mesh-peer-charlie",
            timestampMs = 55L,
            ttl = 1,
            type = MeshMessageType.Text,
            threadType = "DIRECT",
            threadKey = null,
            transportScope = "BLE",
            securityMode = "SIGNED",
            route = listOf("local-alpha", "peer-delta", "peer-charlie"),
            payloadBytes = "forward no more".encodeToByteArray(),
            signature = "sig-peer-bravo".encodeToByteArray(),
        )

        environment.transport.events.emit(
            MeshTransportEvent.EnvelopeReceived(
                peerId = "peer-bravo",
                transportType = "BLE",
                envelope = routedEnvelope,
            ),
        )

        assertTrue(environment.messages.isEmpty())
        assertTrue(environment.transport.sentEnvelopes.isEmpty())
    }

    @Test
    fun `incoming nostr envelope keeps sender out of nearby peer set`() = runBlocking {
        val environment = repositoryEnvironment(peerNearby = true)
        val envelope = MeshEnvelope(
            messageId = UUID.randomUUID().toString(),
            senderId = "peer-charlie",
            recipientId = "local-alpha",
            conversationId = "mesh-peer-charlie",
            timestampMs = 222L,
            ttl = 3,
            type = MeshMessageType.Text,
            threadType = "DIRECT",
            threadKey = null,
            transportScope = "NOSTR",
            securityMode = "SIGNED",
            payloadBytes = "from relay".encodeToByteArray(),
            signature = "sig-peer-charlie".encodeToByteArray(),
        )

        environment.transport.events.emit(
            MeshTransportEvent.EnvelopeReceived(
                peerId = "peer-charlie",
                transportType = "NOSTR",
                envelope = envelope,
            ),
        )

        assertFalse(environment.peers.getValue("peer-charlie").isNearby)
    }

    @Test
    fun `resetRuntimeState clears learned routes and registered threads`() = runBlocking {
        val environment = repositoryEnvironment(
            peerNearby = true,
            extraConversations = listOf(
                MeshConversationEntity(
                    conversationId = "mesh-channel-ops",
                    peerId = null,
                    conversationType = "CHANNEL",
                    threadKey = "ops",
                    displayLabel = "#ops",
                    transportHint = "HYBRID",
                    securityMode = "SIGNED",
                    createdAtMs = 10L,
                    updatedAtMs = 10L,
                    unreadCount = 0,
                    lastMessagePreview = null,
                    lastMessageAtMs = null,
                    isArchived = false,
                    isMuted = false,
                ),
            ),
        )
        val announcement = MeshEnvelope(
            messageId = UUID.randomUUID().toString(),
            senderId = "peer-bravo",
            recipientId = null,
            conversationId = "mesh-announcement-peer-bravo",
            timestampMs = 101L,
            ttl = 3,
            type = MeshMessageType.Announcement,
            threadType = "SYSTEM",
            threadKey = "topology",
            transportScope = "BLE",
            securityMode = "SIGNED",
            route = emptyList(),
            payloadBytes = "peer-charlie".encodeToByteArray(),
            signature = "sig-peer-bravo".encodeToByteArray(),
        )

        environment.transport.events.emit(
            MeshTransportEvent.EnvelopeReceived(
                peerId = "peer-bravo",
                transportType = "BLE",
                envelope = announcement,
            ),
        )
        environment.repository.resetRuntimeState()
        val conversationId = environment.repository.ensureConversation("peer-charlie")

        environment.repository.sendMessage(conversationId = conversationId, body = "after reset")

        assertEquals("QUEUED", environment.messages.single { it.conversationId == conversationId }.status)
        assertTrue(environment.transport.clearedRegisteredThreads)
    }
}

private data class RepositoryEnvironment(
    val repository: DefaultMeshChatRepository,
    val transport: FakeMeshTransportManager,
    val peers: MutableMap<String, MeshPeerEntity>,
    val conversations: MutableMap<String, MeshConversationEntity>,
    val messageStore: MutableList<MeshMessageEntity>,
    val pathPoints: MutableList<MeshPathPointEntity>,
    val conversationId: String,
) {
    val messages: List<MeshMessageEntity>
        get() = messageStore.toList()
}

private fun repositoryEnvironment(
    peerNearby: Boolean,
    peerTransportType: String = "BLE",
    sendTimeoutMs: Long = 15_000L,
    unreadCount: Int = 0,
    transportFailures: Int = 0,
    extraConversations: List<MeshConversationEntity> = emptyList(),
    notifier: MeshMessageNotifier? = null,
    enforceConversationBeforeMessageInsert: Boolean = false,
    preferences: AppPreferences? = null,
): RepositoryEnvironment {
    val peers = mutableMapOf(
        "peer-bravo" to MeshPeerEntity(
            peerId = "peer-bravo",
            displayName = "Bravo",
            alias = null,
            transportType = peerTransportType,
            publicKeyBytes = "sig-peer-bravo".encodeToByteArray(),
            firstSeenAtMs = 1L,
            lastSeenAtMs = 2L,
            trustState = "UNKNOWN",
            isNearby = peerNearby,
            capabilities = null,
        ),
        "peer-charlie" to MeshPeerEntity(
            peerId = "peer-charlie",
            displayName = "Charlie",
            alias = null,
            transportType = "BLE",
            publicKeyBytes = "sig-peer-charlie".encodeToByteArray(),
            firstSeenAtMs = 1L,
            lastSeenAtMs = 2L,
            trustState = "UNKNOWN",
            isNearby = false,
            capabilities = null,
        ),
        "peer-delta" to MeshPeerEntity(
            peerId = "peer-delta",
            displayName = "Delta",
            alias = null,
            transportType = "BLE",
            publicKeyBytes = "sig-peer-delta".encodeToByteArray(),
            firstSeenAtMs = 1L,
            lastSeenAtMs = 2L,
            trustState = "UNKNOWN",
            isNearby = true,
            capabilities = null,
        ),
    )
    val conversations = mutableMapOf(
        "conv-bravo" to MeshConversationEntity(
            conversationId = "conv-bravo",
            peerId = "peer-bravo",
            conversationType = "DIRECT",
            threadKey = null,
            displayLabel = "Bravo",
            transportHint = "BLE",
            securityMode = "PLAINTEXT",
            createdAtMs = 1L,
            updatedAtMs = 1L,
            unreadCount = unreadCount,
            lastMessagePreview = null,
            lastMessageAtMs = null,
            isArchived = false,
            isMuted = false,
        ),
    ).apply {
        extraConversations.forEach { conversation ->
            this[conversation.conversationId] = conversation
        }
    }
    val messages = mutableListOf<MeshMessageEntity>()
    val transport = FakeMeshTransportManager(remainingFailures = transportFailures)
    val conversationStore = InMemoryMeshConversationStore(conversations)
    val messageStore = if (enforceConversationBeforeMessageInsert) {
        object : MeshMessageStore {
            private val delegate = InMemoryMeshMessageStore(messages)

            override suspend fun insert(message: MeshMessageEntity): Boolean {
                check(conversations.containsKey(message.conversationId)) {
                    "Conversation must exist before inserting a message."
                }
                return delegate.insert(message)
            }

            override suspend fun getByMessageId(messageId: String): MeshMessageEntity? =
                delegate.getByMessageId(messageId)

            override suspend fun getQueuedMessagesForPeer(peerId: String): List<MeshMessageEntity> =
                delegate.getQueuedMessagesForPeer(peerId)

            override suspend fun getQueuedBroadcastMessages(): List<MeshMessageEntity> =
                delegate.getQueuedBroadcastMessages()

            override suspend fun updateStatus(messageId: String, status: String, errorMessage: String?) =
                delegate.updateStatus(messageId, status, errorMessage)

            override suspend fun updateDeliveryAttempt(
                messageId: String,
                retryCount: Int,
                status: String,
                errorMessage: String?,
            ) = delegate.updateDeliveryAttempt(messageId, retryCount, status, errorMessage)
        }
    } else {
        InMemoryMeshMessageStore(messages)
    }
    val pathPoints = mutableListOf<MeshPathPointEntity>()
    val repository = DefaultMeshChatRepository(
        peerStore = InMemoryMeshPeerStore(peers),
        conversationStore = conversationStore,
        messageStore = messageStore,
        transportManager = transport,
        identityManager = object : MeshIdentityManager {
            override val localPeerId: String = "local-alpha"
            override val displayName: String = "Alpha"
            override val publicKey: ByteArray = "sig-local-alpha".encodeToByteArray()

            override fun sign(payload: ByteArray): ByteArray = "sig-local-alpha".encodeToByteArray()

            override fun verify(
                payload: ByteArray,
                signature: ByteArray?,
                publicKey: ByteArray?,
            ): Boolean = signature != null && publicKey != null && signature.contentEquals(publicKey)
        },
        duplicateFilter = MeshDuplicateFilter(windowSize = 32),
        scope = CoroutineScope(Dispatchers.Unconfined),
        sendTimeoutMs = sendTimeoutMs,
        preferencesRepository = preferences?.let(::FakeAppPreferencesRepository),
        pathPointDao = preferences?.let { InMemoryMeshPathPointDao(pathPoints) },
        meshMessageNotifier = notifier,
    )
    return RepositoryEnvironment(
        repository = repository,
        transport = transport,
        peers = peers,
        conversations = conversations,
        messageStore = messages,
        pathPoints = pathPoints,
        conversationId = "conv-bravo",
    )
}

private fun incomingLocationShare(pathTrackingEnabled: Boolean) = MeshTransportEvent.EnvelopeReceived(
    peerId = "peer-bravo",
    transportType = "BLE",
    envelope = MeshEnvelope(
        messageId = UUID.randomUUID().toString(),
        senderId = "peer-bravo",
        recipientId = "local-alpha",
        conversationId = "mesh-location-peer-bravo",
        timestampMs = 1_000L,
        ttl = 3,
        type = MeshMessageType.LocationShare,
        threadType = "SYSTEM",
        threadKey = "location",
        payloadBytes = buildMeshLocationPayload(
            MeshLocationPayload(
                username = "Bravo",
                locationSharingEnabled = true,
                pathTrackingEnabled = pathTrackingEnabled,
                latitude = 43.71,
                longitude = -79.39,
                accuracyMeters = 8f,
                altitudeMeters = null,
                capturedAtMs = 1_000L,
            ),
        ),
        signature = null,
    ),
)

private class RecordingMeshMessageNotifier : MeshMessageNotifier {
    val notifications = mutableListOf<String>()

    override fun showIncomingMessage(conversationId: String, title: String, body: String) {
        notifications += "$conversationId|$title|$body"
    }
}

private class FakeMeshTransportManager(
    private var remainingFailures: Int = 0,
) : MeshTransportManager {
    override val availability = MutableStateFlow<MeshTransportAvailability>(
        MeshTransportAvailability.Ready(isScanning = true),
    )
    override val events = MutableSharedFlow<MeshTransportEvent>(extraBufferCapacity = 8)
    val sentEnvelopes = mutableListOf<MeshEnvelope>()
    val sentTargets = mutableListOf<String>()
    val broadcastEnvelopes = mutableListOf<MeshEnvelope>()
    val internetEnvelopes = mutableListOf<MeshEnvelope>()
    val registeredThreads = mutableListOf<String>()
    var clearedRegisteredThreads = false

    override suspend fun send(peerId: String, envelope: MeshEnvelope): Result<Unit> {
        sentTargets += peerId
        sentEnvelopes += envelope
        if (envelope.type != MeshMessageType.Announcement && remainingFailures > 0) {
            remainingFailures -= 1
            return Result.failure(IllegalStateException("Simulated send failure"))
        }
        return Result.success(Unit)
    }

    override suspend fun broadcast(envelope: MeshEnvelope, excludingPeerIds: Set<String>): Result<Unit> {
        broadcastEnvelopes += envelope
        return Result.success(Unit)
    }

    override suspend fun publishToInternet(envelope: MeshEnvelope): Result<Unit> {
        internetEnvelopes += envelope
        return Result.success(Unit)
    }

    override fun startRuntime() = Unit

    override fun stopRuntime() = Unit

    override fun resumeScanning() = Unit

    override fun pauseScanning() = Unit

    override fun registerThread(conversationType: String, threadKey: String) {
        registeredThreads += "$conversationType:$threadKey"
    }

    override fun clearRegisteredThreads() {
        clearedRegisteredThreads = true
        registeredThreads.clear()
    }
}

private class InMemoryMeshPathPointDao(
    private val points: MutableList<MeshPathPointEntity>,
) : MeshPathPointDao {
    override fun observeAll(): Flow<List<MeshPathPointEntity>> = MutableStateFlow(points.toList())

    override fun observeForPeer(peerId: String): Flow<List<MeshPathPointEntity>> =
        MutableStateFlow(points.filter { it.peerId == peerId })

    override suspend fun getForPeer(peerId: String): List<MeshPathPointEntity> =
        points.filter { it.peerId == peerId }.sortedBy(MeshPathPointEntity::capturedAtMs)

    override suspend fun insert(point: MeshPathPointEntity): Long {
        if (points.any { it.peerId == point.peerId && it.capturedAtMs == point.capturedAtMs }) return -1L
        val id = (points.maxOfOrNull(MeshPathPointEntity::id) ?: 0L) + 1L
        points += point.copy(id = id)
        return id
    }

    override suspend fun clearPeer(peerId: String) {
        points.removeAll { it.peerId == peerId }
    }

    override suspend fun clearAll() {
        points.clear()
    }

    override suspend fun trimPeer(peerId: String, maxPoints: Int) {
        val retained = points
            .filter { it.peerId == peerId }
            .sortedByDescending(MeshPathPointEntity::capturedAtMs)
            .take(maxPoints)
            .map(MeshPathPointEntity::id)
            .toSet()
        points.removeAll { it.peerId == peerId && it.id !in retained }
    }
}

private class FakeAppPreferencesRepository(
    preferences: AppPreferences,
) : AppPreferencesRepository {
    private val preferencesFlow = MutableStateFlow(preferences)

    override fun observePreferences(): Flow<AppPreferences> = preferencesFlow
    override suspend fun setOnboardingComplete(complete: Boolean) = Unit
    override suspend fun setLastChatMode(mode: String) = Unit
    override suspend fun setLocationContextEnabled(enabled: Boolean) = Unit
    override suspend fun setRetrievalContextEnabled(enabled: Boolean) = Unit
    override suspend fun consumeLegacyAgentConfiguration(): LegacyAgentConfiguration? = null
    override suspend fun setSelectedVisionSupportPackId(packId: String) = Unit
    override suspend fun setSelectedMapPackId(packId: String) = Unit
    override suspend fun setPlantIdEnabled(enabled: Boolean) = Unit
    override suspend fun setPlantIdToolEnabled(enabled: Boolean) = Unit
    override suspend fun setPlantIdAssetState(
        installState: PlantAssetInstallState,
        assetVersion: String,
        checksum: String,
        sourceChannel: String,
        installedAt: Long?,
        lastVerifiedAt: Long?,
    ) = Unit

    override suspend fun clearPlantIdAssetState() = Unit
    override suspend fun setActiveNavigationTargetId(locationId: Long?) = Unit
    override suspend fun setBacktrackEnabled(enabled: Boolean) = Unit
    override suspend fun setSavedMapViewport(viewport: SavedMapViewport?) = Unit
    override suspend fun setFollowGpsOnMaps(enabled: Boolean) = Unit
    override suspend fun setHeadingUpOnMaps(enabled: Boolean) = Unit
    override suspend fun setShowGridOnMaps(enabled: Boolean) = Unit
    override suspend fun setMapLabelLocaleCode(code: String) = Unit
    override suspend fun setLlmRuntimeSettings(settings: LlmRuntimeSettings) = Unit
    override suspend fun setChatDraftState(
        activeSessionId: Long?,
        draftInput: String,
        draftAttachments: List<DraftChatAttachment>,
    ) = Unit
}
