package com.vasyl.survivalai.feature.meshchat.transport.nostr

import com.vasyl.survivalai.core.data.db.entity.MeshPeerEntity
import com.vasyl.survivalai.feature.meshchat.data.MeshPeerStore
import com.vasyl.survivalai.feature.meshchat.data.meshPeerCapabilities
import com.vasyl.survivalai.feature.meshchat.data.nostrPublicKeyHex
import com.vasyl.survivalai.feature.meshchat.data.withNostrCapability
import com.vasyl.survivalai.feature.meshchat.identity.MeshIdentityManager
import com.vasyl.survivalai.feature.meshchat.protocol.MeshEnvelope
import com.vasyl.survivalai.feature.meshchat.transport.MeshTransportAvailability
import com.vasyl.survivalai.feature.meshchat.transport.MeshTransportEvent
import com.vasyl.survivalai.feature.meshchat.transport.MeshTransportManager
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

@Singleton
class NostrInternetTransportManager private constructor(
    private val localPeerId: String,
    private val localDisplayNameProvider: () -> String,
    private val globalIdentityProvider: () -> NostrIdentity,
    private val geohashIdentityProvider: (String) -> NostrIdentity,
    private val relayManager: NostrRelayGateway,
    private val peerStore: MeshPeerStore,
    private val privateMessageProtocol: NostrPrivateMessageProtocol,
) : MeshTransportManager {
    @Inject
    constructor(
        meshIdentityManager: MeshIdentityManager,
        nostrIdentityProvider: NostrIdentityProvider,
        relayManager: NostrRelayGateway,
        peerStore: MeshPeerStore,
    ) : this(
        localPeerId = meshIdentityManager.localPeerId,
        localDisplayNameProvider = { meshIdentityManager.displayName },
        globalIdentityProvider = { nostrIdentityProvider.currentIdentity },
        geohashIdentityProvider = nostrIdentityProvider::deriveGeohashIdentity,
        relayManager = relayManager,
        peerStore = peerStore,
        privateMessageProtocol = NostrPrivateMessageProtocol(localPeerId = meshIdentityManager.localPeerId),
    )

    internal constructor(
        localPeerId: String,
        globalIdentity: NostrIdentity,
        relayManager: NostrRelayGateway,
        peerStore: MeshPeerStore,
        localDisplayName: String = localPeerId,
        geohashIdentityProvider: (String) -> NostrIdentity = { globalIdentity },
        privateMessageProtocol: NostrPrivateMessageProtocol = NostrPrivateMessageProtocol(localPeerId = localPeerId),
    ) : this(
        localPeerId = localPeerId,
        localDisplayNameProvider = { localDisplayName },
        globalIdentityProvider = { globalIdentity },
        geohashIdentityProvider = geohashIdentityProvider,
        relayManager = relayManager,
        peerStore = peerStore,
        privateMessageProtocol = privateMessageProtocol,
    )

    override val availability: StateFlow<MeshTransportAvailability> = MutableStateFlow(
        MeshTransportAvailability.Ready(isScanning = false),
    )

    private val _events = MutableSharedFlow<MeshTransportEvent>(extraBufferCapacity = 128)
    override val events: Flow<MeshTransportEvent> = _events
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val meshBridge by lazy {
        NostrMeshBridge(
            localPeerId = localPeerId,
            globalIdentity = globalIdentityProvider(),
            geohashIdentityProvider = geohashIdentityProvider,
        )
    }
    private val registeredThreads = linkedSetOf<NostrThreadRegistration>()
    private val subscriptionIds = linkedMapOf<String, String>()
    private var runtimeStarted = false

    override suspend fun send(peerId: String, envelope: MeshEnvelope): Result<Unit> =
        publishToInternet(envelope.copy(recipientId = peerId, transportScope = "NOSTR"))

    override suspend fun broadcast(envelope: MeshEnvelope, excludingPeerIds: Set<String>): Result<Unit> =
        publishToInternet(envelope.copy(transportScope = "NOSTR"))

    override suspend fun publishToInternet(envelope: MeshEnvelope): Result<Unit> = runCatching {
        ensureRuntimeStarted()
        relayManager.publish(buildRelayEvent(envelope.copy(transportScope = "NOSTR")))
    }

    override fun startRuntime() {
        if (runtimeStarted) return
        runtimeStarted = true
        relayManager.start()
        baseSubscriptionPlans().forEach(::subscribePlan)
        meshBridge.subscriptionPlans(registeredThreads).forEach(::subscribePlan)
        relayManager.publish(buildIdentityAnnouncement())
    }

    override fun stopRuntime() {
        runtimeStarted = false
        relayManager.stop()
        subscriptionIds.clear()
    }

    override fun registerThread(conversationType: String, threadKey: String) {
        val normalizedKey = threadKey.lowercase()
        val registration = NostrThreadRegistration(
            conversationType = conversationType.uppercase(),
            threadKey = normalizedKey,
        )
        if (!registeredThreads.add(registration)) return
        if (runtimeStarted) {
            meshBridge.subscriptionPlans(setOf(registration)).forEach(::subscribePlan)
        }
    }

    override fun clearRegisteredThreads() {
        registeredThreads.clear()
        subscriptionIds.keys
            .filter { key -> key.startsWith("CHANNEL:") || key.startsWith("GEOHASH:") }
            .toList()
            .forEach { key ->
                relayManager.unsubscribe(subscriptionIds.getValue(key))
                subscriptionIds.remove(key)
            }
    }

    override fun resumeScanning() = Unit

    override fun pauseScanning() = Unit

    private fun ensureRuntimeStarted() {
        if (!runtimeStarted) {
            startRuntime()
        }
    }

    private suspend fun buildRelayEvent(envelope: MeshEnvelope): NostrEvent {
        if (envelope.threadType == "DIRECT") {
            val recipientId = envelope.recipientId
                ?: error("Missing direct recipient for private relay message.")
            val recipientPublicKeyHex = peerStore.get(recipientId)
                ?.nostrPublicKeyHex()
            require(!recipientPublicKeyHex.isNullOrBlank()) {
                "Private relay key for $recipientId is not available yet."
            }
            return privateMessageProtocol.createPrivateMessage(
                envelope = envelope,
                recipientPublicKeyHex = recipientPublicKeyHex,
                senderIdentity = globalIdentityProvider(),
            )
        }
        return meshBridge.buildEvent(envelope)
    }

    private fun baseSubscriptionPlans(): List<NostrSubscriptionPlan> = listOf(
        NostrSubscriptionPlan(
            key = "PRIVATE:${globalIdentityProvider().publicKeyHex}",
            filter = NostrFilter.Builder()
                .kinds(NostrKind.GIFT_WRAP)
                .tag("p", globalIdentityProvider().publicKeyHex)
                .limit(200)
                .build(),
        ),
        NostrSubscriptionPlan(
            key = "IDENTITY",
            filter = NostrFilter.Builder()
                .kinds(NostrKind.TEXT_NOTE)
                .tag("im", "identity")
                .limit(500)
                .build(),
        ),
    )

    private fun buildIdentityAnnouncement(): NostrEvent {
        val identity = globalIdentityProvider()
        return NostrEvent(
            pubkey = identity.publicKeyHex,
            createdAt = (System.currentTimeMillis() / 1000L).toInt(),
            kind = NostrKind.TEXT_NOTE,
            tags = listOf(
                listOf("im", "identity"),
                listOf("peer", localPeerId),
            ),
            content = localDisplayNameProvider().ifBlank { localPeerId },
        ).sign(identity.privateKeyHex)
    }

    private fun subscribePlan(plan: NostrSubscriptionPlan) {
        val existing = subscriptionIds[plan.key]
        if (!existing.isNullOrBlank()) return
        val subscriptionId = relayManager.subscribe(
            filter = plan.filter,
            handler = { event ->
                scope.launch {
                    handleIncomingEvent(event)
                }
            },
        )
        subscriptionIds[plan.key] = subscriptionId
    }

    private suspend fun handleIncomingEvent(event: NostrEvent) {
        if (event.kind == NostrKind.GIFT_WRAP) {
            privateMessageProtocol.decryptPrivateMessage(
                giftWrap = event,
                recipientIdentity = globalIdentityProvider(),
            )?.let { message ->
                learnPeerRelayKey(
                    peerId = message.envelope.senderId,
                    publicKeyHex = message.senderPublicKeyHex,
                    seenAtMs = message.envelope.timestampMs,
                )
                _events.emit(
                    MeshTransportEvent.EnvelopeReceived(
                        peerId = message.envelope.senderId,
                        transportType = "NOSTR",
                        envelope = message.envelope,
                    ),
                )
            }
            return
        }
        if (event.tagValue("im") == "identity") {
            val peerId = event.tagValue("peer") ?: return
            if (peerId != localPeerId) {
                learnPeerRelayKey(
                    peerId = peerId,
                    publicKeyHex = event.pubkey,
                    seenAtMs = event.createdAt * 1000L,
                    displayName = event.content,
                )
                _events.emit(
                    MeshTransportEvent.PeerObserved(
                        peerId = peerId,
                        transportType = "NOSTR",
                        displayName = event.content,
                        isNearby = false,
                    ),
                )
            }
            return
        }
        meshBridge.mapIncomingEvent(event)?.let { mappedEvent ->
            if (event.tagValue("im") == "direct") {
                learnPeerRelayKey(
                    peerId = mappedEvent.peerId,
                    publicKeyHex = event.pubkey,
                    seenAtMs = mappedEvent.envelope.timestampMs,
                )
            }
            _events.emit(mappedEvent)
        }
    }

    private suspend fun learnPeerRelayKey(
        peerId: String,
        publicKeyHex: String,
        seenAtMs: Long,
        displayName: String? = null,
    ) {
        val existing = peerStore.get(peerId)
        val updatedPeer = existing?.copy(
            displayName = displayName?.ifBlank { existing.displayName } ?: existing.displayName,
        )?.withNostrCapability(
            publicKeyHex = publicKeyHex,
            seenAtMs = seenAtMs,
        ) ?: MeshPeerEntity(
            peerId = peerId,
            displayName = displayName?.ifBlank { peerId.takeLast(6) } ?: peerId.takeLast(6),
            alias = null,
            transportType = "NOSTR",
            publicKeyBytes = null,
            firstSeenAtMs = seenAtMs,
            lastSeenAtMs = seenAtMs,
            trustState = "UNKNOWN",
            isNearby = false,
            capabilities = meshPeerCapabilities(
                nostrPublicKeyHex = publicKeyHex,
                supportsPrivateDirect = true,
                lastNostrSeenAtMs = seenAtMs,
            ),
        )
        peerStore.upsert(updatedPeer)
    }
}
