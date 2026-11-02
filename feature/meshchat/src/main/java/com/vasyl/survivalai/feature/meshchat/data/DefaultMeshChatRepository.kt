package com.vasyl.survivalai.feature.meshchat.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import com.vasyl.survivalai.core.common.model.haversineDistanceMeters
import com.vasyl.survivalai.core.data.db.dao.MeshPathPointDao
import com.vasyl.survivalai.core.data.db.entity.MeshConversationEntity
import com.vasyl.survivalai.core.data.db.entity.MeshMessageEntity
import com.vasyl.survivalai.core.data.db.entity.MeshPathPointEntity
import com.vasyl.survivalai.core.data.db.entity.MeshPeerEntity
import com.vasyl.survivalai.core.data.preferences.AppPreferences
import com.vasyl.survivalai.core.data.preferences.AppPreferencesRepository
import com.vasyl.survivalai.core.data.repository.meshContactColor
import com.vasyl.survivalai.feature.meshchat.identity.MeshIdentityManager
import com.vasyl.survivalai.feature.meshchat.protocol.MeshDuplicateFilter
import com.vasyl.survivalai.feature.meshchat.protocol.MeshEnvelope
import com.vasyl.survivalai.feature.meshchat.protocol.MeshMessageType
import com.vasyl.survivalai.feature.meshchat.transport.MeshTransportEvent
import com.vasyl.survivalai.feature.meshchat.transport.MeshTransportManager
import com.vasyl.survivalai.feature.meshchat.transport.MeshMessageNotifier
import com.vasyl.survivalai.feature.meshchat.transport.MeshNotificationManager
import com.vasyl.survivalai.feature.meshchat.transport.ble.BleMeshConstants
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

@Singleton
class DefaultMeshChatRepository internal constructor(
    private val peerStore: MeshPeerStore,
    private val conversationStore: MeshConversationStore,
    private val messageStore: MeshMessageStore,
    private val transportManager: MeshTransportManager,
    private val identityManager: MeshIdentityManager,
    private val duplicateFilter: MeshDuplicateFilter,
    private val scope: CoroutineScope,
    private val sendTimeoutMs: Long,
    private val preferencesRepository: AppPreferencesRepository? = null,
    private val pathPointDao: MeshPathPointDao? = null,
    private val applicationContext: Context? = null,
    private val locationBroadcastIntervalMs: Long = 30_000L,
    private val meshMessageNotifier: MeshMessageNotifier? = null,
) {
    companion object {
        private const val maxSendAttempts = 3
        private const val maxPathPointsPerPeer = 1_000
        private const val minPathPointDistanceMeters = 8.0
        private const val minPathPointIntervalMs = 15_000L
        private const val minBroadcastDistanceMeters = 10.0
        // Reserve room for envelope metadata and signing material before signing user text.
        private const val maxOutboundTextPayloadBytes = BleMeshConstants.maxEnvelopeBytes - 4 * 1024
    }

    @Inject
    constructor(
        peerStore: MeshPeerStore,
        conversationStore: MeshConversationStore,
        messageStore: MeshMessageStore,
        transportManager: MeshTransportManager,
        identityManager: MeshIdentityManager,
        duplicateFilter: MeshDuplicateFilter,
        preferencesRepository: AppPreferencesRepository,
        pathPointDao: MeshPathPointDao,
        meshNotificationManager: MeshNotificationManager,
        @ApplicationContext applicationContext: Context,
    ) : this(
        peerStore = peerStore,
        conversationStore = conversationStore,
        messageStore = messageStore,
        transportManager = transportManager,
        identityManager = identityManager,
        duplicateFilter = duplicateFilter,
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
        sendTimeoutMs = 15_000L,
        preferencesRepository = preferencesRepository,
        pathPointDao = pathPointDao,
        applicationContext = applicationContext,
        locationBroadcastIntervalMs = 30_000L,
        meshMessageNotifier = meshNotificationManager,
    )

    private val pendingDeliveryTimeouts = ConcurrentHashMap<String, Job>()
    private val nearbyPeerIds = ConcurrentHashMap.newKeySet<String>()
    private val topologyGraph = ConcurrentHashMap<String, MutableSet<String>>()
    private val visibleConversationIds = ConcurrentHashMap.newKeySet<String>()
    private var lastBroadcastLocation: MeshLocationPayload? = null
    private var lastProfileSignature: String? = null

    init {
        scope.launch {
            peerStore.getNearbyPeers().forEach { peer ->
                nearbyPeerIds += peer.peerId
                connectPeers(identityManager.localPeerId, peer.peerId)
            }
            conversationStore.getThreadConversations().forEach { conversation ->
                val threadKey = conversation.threadKey ?: return@forEach
                transportManager.registerThread(
                    conversationType = conversation.conversationType,
                    threadKey = threadKey,
                )
            }
        }
        transportManager.events
            .onEach { event -> handleTransportEvent(event) }
            .launchIn(scope)
        startProfileRuntime()
        startLocationRuntime()
    }

    @Suppress("ReturnCount")
    suspend fun sendMessage(
        conversationId: String,
        body: String,
    ): Result<Unit> {
        val payload = body.encodeToByteArray()
        if (payload.size > maxOutboundTextPayloadBytes) {
            return Result.failure(
                IllegalArgumentException("Message is too large for mesh transport."),
            )
        }
        val conversation = conversationStore.get(conversationId)
            ?: return Result.failure(IllegalArgumentException("Unknown conversation."))
        val timestampMs = System.currentTimeMillis()
        val messageId = UUID.randomUUID().toString()
        return when (conversation.conversationType) {
            "DIRECT" -> sendDirectMessage(
                conversation = conversation,
                body = body,
                messageId = messageId,
                timestampMs = timestampMs,
            )

            "CHANNEL" -> sendBroadcastMessage(
                conversation = conversation,
                body = body,
                messageId = messageId,
                timestampMs = timestampMs,
                messageType = MeshMessageType.ChannelText,
                transportScope = "HYBRID",
            )

            "GEOHASH" -> sendBroadcastMessage(
                conversation = conversation,
                body = body,
                messageId = messageId,
                timestampMs = timestampMs,
                messageType = MeshMessageType.LocationText,
                transportScope = "NOSTR",
            )

            else -> Result.failure(
                IllegalArgumentException("Unsupported conversation type ${conversation.conversationType}."),
            )
        }
    }

    suspend fun ensureConversation(peerId: String): String {
        return ensureDirectConversation(peerId)
    }

    suspend fun ensureDirectConversation(peerId: String): String {
        val existing = conversationStore.getByPeerId(peerId)
        if (existing != null) {
            return existing.conversationId
        }
        val peer = peerStore.get(peerId)
            ?: MeshPeerEntity(
                peerId = peerId,
                displayName = peerId.takeLast(6),
                alias = null,
                transportType = "BLE",
                publicKeyBytes = null,
                firstSeenAtMs = System.currentTimeMillis(),
                lastSeenAtMs = System.currentTimeMillis(),
                trustState = "UNKNOWN",
                isNearby = false,
                capabilities = null,
            ).also { generatedPeer ->
                peerStore.upsert(generatedPeer)
            }
        val conversationId = "mesh-$peerId"
        conversationStore.upsert(
            MeshConversationEntity(
                conversationId = conversationId,
                peerId = peerId,
                conversationType = "DIRECT",
                threadKey = null,
                displayLabel = peer.alias ?: peer.displayName,
                transportHint = peer.transportType,
                securityMode = "SIGNED",
                createdAtMs = System.currentTimeMillis(),
                updatedAtMs = System.currentTimeMillis(),
                unreadCount = 0,
                lastMessagePreview = null,
                lastMessageAtMs = null,
            ),
        )
        return conversationId
    }

    suspend fun ensureChannelConversation(channelKey: String, displayLabel: String): String {
        val normalizedKey = channelKey.trim().trimStart('#').lowercase()
        val existing = conversationStore.getByTypeAndThreadKey(
            conversationType = "CHANNEL",
            threadKey = normalizedKey,
        )
        if (existing != null) {
            return existing.conversationId
        }
        val conversationId = "mesh-channel-$normalizedKey"
        val now = System.currentTimeMillis()
        conversationStore.upsert(
            MeshConversationEntity(
                conversationId = conversationId,
                peerId = null,
                conversationType = "CHANNEL",
                threadKey = normalizedKey,
                displayLabel = displayLabel,
                transportHint = "HYBRID",
                securityMode = "SIGNED",
                createdAtMs = now,
                updatedAtMs = now,
                unreadCount = 0,
                lastMessagePreview = null,
                lastMessageAtMs = null,
            ),
        )
        transportManager.registerThread(conversationType = "CHANNEL", threadKey = normalizedKey)
        return conversationId
    }

    suspend fun ensureLocationConversation(geohash: String, displayLabel: String): String {
        val normalizedGeohash = geohash.trim().lowercase()
        val existing = conversationStore.getByTypeAndThreadKey(
            conversationType = "GEOHASH",
            threadKey = normalizedGeohash,
        )
        if (existing != null) {
            return existing.conversationId
        }
        val conversationId = "mesh-geohash-$normalizedGeohash"
        val now = System.currentTimeMillis()
        conversationStore.upsert(
            MeshConversationEntity(
                conversationId = conversationId,
                peerId = null,
                conversationType = "GEOHASH",
                threadKey = normalizedGeohash,
                displayLabel = displayLabel,
                transportHint = "NOSTR",
                securityMode = "SIGNED",
                createdAtMs = now,
                updatedAtMs = now,
                unreadCount = 0,
                lastMessagePreview = null,
                lastMessageAtMs = null,
            ),
        )
        transportManager.registerThread(conversationType = "GEOHASH", threadKey = normalizedGeohash)
        return conversationId
    }

    suspend fun markConversationRead(conversationId: String) {
        conversationStore.clearUnreadCount(conversationId)
    }

    fun resetRuntimeState() {
        pendingDeliveryTimeouts.values.forEach(Job::cancel)
        pendingDeliveryTimeouts.clear()
        nearbyPeerIds.clear()
        topologyGraph.clear()
        visibleConversationIds.clear()
        duplicateFilter.clear()
        transportManager.stopRuntime()
        transportManager.clearRegisteredThreads()
        transportManager.startRuntime()
        transportManager.resumeScanning()
    }

    suspend fun publishLocalProfile() {
        peerStore.getNearbyPeers()
            .map(MeshPeerEntity::peerId)
            .distinct()
            .forEach { peerId -> publishProfile(peerId) }
    }

    fun setConversationVisible(conversationId: String, visible: Boolean) {
        if (visible) {
            visibleConversationIds += conversationId
        } else {
            visibleConversationIds -= conversationId
        }
    }

    private suspend fun sendDirectMessage(
        conversation: MeshConversationEntity,
        body: String,
        messageId: String,
        timestampMs: Long,
    ): Result<Unit> {
        val peerId = conversation.peerId
            ?: return Result.failure(
                IllegalArgumentException(
                    "Conversation ${conversation.conversationId} is not bound to a direct peer.",
                ),
            )
        val peer = peerStore.get(peerId)
            ?: return Result.failure(IllegalArgumentException("Unknown peer."))
        val route = if (peer.isNearby) emptyList() else resolveRoute(peer.peerId)
        val prefersRelayLane = peer.transportType == "NOSTR" || peer.supportsPrivateNostrDirect()
        val relayReady = peer.supportsPrivateNostrDirect()
        val transportScope = when {
            peer.isNearby && peer.transportType == "DEBUG_LOCAL" -> "DEBUG_LOCAL"
            peer.isNearby || route.isNotEmpty() -> "BLE"
            prefersRelayLane -> "NOSTR"
            else -> conversation.transportHint ?: peer.transportType
        }
        val envelope = buildSignedEnvelope(
            messageId = messageId,
            recipientId = peer.peerId,
            conversationId = conversation.conversationId,
            timestampMs = timestampMs,
            type = MeshMessageType.Text,
            threadType = "DIRECT",
            threadKey = null,
            transportScope = transportScope,
            payload = body.encodeToByteArray(),
            route = route,
        )
        val initialStatus = when {
            peer.isNearby || route.isNotEmpty() -> "SENDING"
            transportScope == "NOSTR" && relayReady -> "SENDING"
            else -> "QUEUED"
        }
        persistOutgoingMessage(
            conversation = conversation,
            messageId = messageId,
            recipientId = peer.peerId,
            body = body,
            timestampMs = timestampMs,
            transportType = envelope.transportScope,
            status = initialStatus,
        )
        return when {
            peer.isNearby -> transportManager.send(peer.peerId, envelope)
                .onSuccess { scheduleDeliveryTimeout(messageId) }
                .onFailure { handleDeliveryFailure(messageId, it.message) }

            route.isNotEmpty() -> transportManager.send(route.first(), envelope)
                .onSuccess { scheduleDeliveryTimeout(messageId) }
                .onFailure { handleDeliveryFailure(messageId, it.message) }

            transportScope == "NOSTR" && relayReady ->
                transportManager.publishToInternet(envelope)
                    .onSuccess { messageStore.updateStatus(messageId, status = "SENT") }
                    .onFailure { handleDeliveryFailure(messageId, it.message) }

            else -> Result.success(Unit)
        }
    }

    private suspend fun sendBroadcastMessage(
        conversation: MeshConversationEntity,
        body: String,
        messageId: String,
        timestampMs: Long,
        messageType: MeshMessageType,
        transportScope: String,
    ): Result<Unit> {
        val envelope = buildSignedEnvelope(
            messageId = messageId,
            recipientId = null,
            conversationId = conversation.conversationId,
            timestampMs = timestampMs,
            type = messageType,
            threadType = conversation.conversationType,
            threadKey = conversation.threadKey,
            transportScope = transportScope,
            payload = body.encodeToByteArray(),
        )
        persistOutgoingMessage(
            conversation = conversation,
            messageId = messageId,
            recipientId = null,
            body = body,
            timestampMs = timestampMs,
            transportType = transportScope,
            status = "SENDING",
        )
        var delivered = false
        if (transportScope == "HYBRID" || transportScope == "BLE") {
            transportManager.broadcast(envelope)
                .onSuccess { delivered = true }
        }
        if (transportScope == "HYBRID" || transportScope == "NOSTR") {
            transportManager.publishToInternet(envelope)
                .onSuccess { delivered = true }
        }
        return if (delivered) {
            messageStore.updateStatus(messageId, status = "SENT")
            Result.success(Unit)
        } else {
            handleDeliveryFailure(messageId, "No transport accepted broadcast message.")
        }
    }

    private suspend fun handleTransportEvent(event: MeshTransportEvent) {
        when (event) {
            is MeshTransportEvent.PeerObserved -> {
                nearbyPeerIds += event.peerId
                connectPeers(identityManager.localPeerId, event.peerId)
                val existingPeer = peerStore.get(event.peerId)
                val now = System.currentTimeMillis()
                peerStore.upsert(
                    existingPeer?.copy(
                        displayName = event.displayName ?: existingPeer.displayName,
                        transportType = event.transportType,
                        lastSeenAtMs = now,
                        isNearby = event.isNearby,
                        signalRssi = event.rssi,
                        signalQuality = signalQualityLabel(event.rssi),
                    ) ?: MeshPeerEntity(
                        peerId = event.peerId,
                        displayName = event.displayName ?: event.peerId.takeLast(6),
                        alias = null,
                        transportType = event.transportType,
                        publicKeyBytes = null,
                        firstSeenAtMs = now,
                        lastSeenAtMs = now,
                        trustState = "UNKNOWN",
                        isNearby = event.isNearby,
                        capabilities = null,
                        signalRssi = event.rssi,
                        signalQuality = signalQualityLabel(event.rssi),
                    ),
                )
                flushQueuedMessages(peerId = event.peerId)
                flushQueuedBroadcastMessages()
                if (event.isNearby) {
                    publishProfile(peerId = event.peerId)
                    publishTopologyAnnouncement(excludingPeerId = event.peerId)
                }
            }

            is MeshTransportEvent.PeerLost -> {
                nearbyPeerIds.remove(event.peerId)
                disconnectPeers(identityManager.localPeerId, event.peerId)
                val existingPeer = peerStore.get(event.peerId) ?: return
                peerStore.upsert(existingPeer.copy(isNearby = false))
            }

            is MeshTransportEvent.AckReceived -> {
                val message = messageStore.getByMessageId(event.messageId)
                val finalRecipientNearby = message?.recipientId?.let { peerStore.get(it)?.isNearby } == true
                if (message?.recipientId == null) {
                    cancelDeliveryTimeout(event.messageId)
                    messageStore.updateStatus(event.messageId, status = "SENT")
                } else if (finalRecipientNearby) {
                    cancelDeliveryTimeout(event.messageId)
                    messageStore.updateStatus(event.messageId, status = "DELIVERED")
                } else {
                    messageStore.updateStatus(event.messageId, status = "SENT")
                }
            }

            is MeshTransportEvent.EnvelopeReceived -> {
                val envelope = event.envelope
                val nowSeenAtMs = envelope.timestampMs.coerceAtLeast(System.currentTimeMillis())
                val hopPeer = peerStore.get(event.peerId) ?: MeshPeerEntity(
                    peerId = event.peerId,
                    displayName = event.peerId.takeLast(6),
                    alias = null,
                    transportType = event.transportType,
                    publicKeyBytes = null,
                    firstSeenAtMs = nowSeenAtMs,
                    lastSeenAtMs = nowSeenAtMs,
                    trustState = "UNKNOWN",
                    isNearby = true,
                    capabilities = null,
                )
                val senderPeer = if (envelope.senderId == event.peerId) {
                    hopPeer
                } else {
                    peerStore.get(envelope.senderId) ?: MeshPeerEntity(
                        peerId = envelope.senderId,
                        displayName = envelope.senderId.takeLast(6),
                        alias = null,
                        transportType = "RELAY",
                        publicKeyBytes = null,
                        firstSeenAtMs = nowSeenAtMs,
                        lastSeenAtMs = nowSeenAtMs,
                        trustState = "UNKNOWN",
                        isNearby = false,
                        capabilities = null,
                    )
                }
                if (!verifyIncomingEnvelope(envelope = envelope, peer = senderPeer)) {
                    return
                }
                if (duplicateFilter.isDuplicate(envelope.senderId, envelope.messageId)) {
                    return
                }
                if (event.peerId != envelope.senderId) {
                    peerStore.upsert(
                        hopPeer.copy(
                            transportType = event.transportType,
                            lastSeenAtMs = nowSeenAtMs,
                            isNearby = event.transportType.isDirectNearbyTransport() && event.peerId in nearbyPeerIds,
                        ),
                    )
                }
                peerStore.upsert(
                    senderPeer.copy(
                        transportType = event.transportType,
                        lastSeenAtMs = nowSeenAtMs,
                        isNearby = event.transportType.isDirectNearbyTransport() &&
                            envelope.senderId == event.peerId &&
                            event.peerId in nearbyPeerIds,
                    ),
                )
                if (shouldRelayDirectEnvelope(envelope)) {
                    relayDirectEnvelope(envelope)
                    return
                }
                if (envelope.type == MeshMessageType.Announcement) {
                    val reachablePeers = envelope.payloadBytes.decodeToString()
                        .split(',')
                        .map(String::trim)
                        .filter(String::isNotBlank)
                    learnTopology(originPeerId = envelope.senderId, reachablePeers = reachablePeers)
                    (reachablePeers + envelope.senderId).distinct().forEach { peerId -> flushQueuedMessages(peerId) }
                    return
                }
                if (envelope.type == MeshMessageType.DeliveryReceipt) {
                    persistDeliveryReceipt(envelope)
                    return
                }
                if (envelope.type == MeshMessageType.Profile || envelope.type == MeshMessageType.Handshake) {
                    persistIncomingProfile(event = event, peer = senderPeer)
                    return
                }
                if (envelope.type == MeshMessageType.LocationShare) {
                    persistIncomingLocation(event = event, peer = senderPeer)
                    return
                }
                persistIncomingEnvelope(event = event, peer = senderPeer)
                if (envelope.type == MeshMessageType.Text && envelope.recipientId == identityManager.localPeerId) {
                    sendDeliveryReceipt(event)
                }
                if (shouldRelayBroadcastEnvelope(envelope)) {
                    relayBroadcastEnvelope(envelope = envelope, inboundPeerId = event.peerId)
                }
            }
        }
    }

    private suspend fun persistDeliveryReceipt(envelope: MeshEnvelope) {
        val deliveredMessageId = envelope.payloadBytes.decodeToString().takeIf(String::isNotBlank) ?: envelope.messageId
        val message = messageStore.getByMessageId(deliveredMessageId) ?: return
        if (
            message.direction != "OUTGOING" ||
            message.senderId != identityManager.localPeerId ||
            message.recipientId != envelope.senderId ||
            message.conversationId != envelope.conversationId
        ) {
            return
        }
        cancelDeliveryTimeout(deliveredMessageId)
        messageStore.updateStatus(deliveredMessageId, status = "DELIVERED", errorMessage = null)
    }

    private suspend fun sendDeliveryReceipt(event: MeshTransportEvent.EnvelopeReceived) {
        val envelope = event.envelope
        val debugLocal = event.transportType == "DEBUG_LOCAL"
        val receiptRoute = if (debugLocal) {
            emptyList()
        } else {
            envelope.route.dropLast(1).asReversed() + envelope.senderId
        }
        val receipt = buildSignedEnvelope(
            messageId = UUID.randomUUID().toString(),
            recipientId = envelope.senderId,
            conversationId = envelope.conversationId,
            timestampMs = System.currentTimeMillis(),
            type = MeshMessageType.DeliveryReceipt,
            threadType = "SYSTEM",
            threadKey = "delivery",
            transportScope = if (debugLocal) "DEBUG_LOCAL" else "BLE",
            payload = envelope.messageId.encodeToByteArray(),
            route = receiptRoute.distinct(),
        )
        val nextHop = receipt.route.firstOrNull() ?: envelope.senderId
        transportManager.send(nextHop, receipt)
    }

    private suspend fun persistIncomingProfile(
        event: MeshTransportEvent.EnvelopeReceived,
        peer: MeshPeerEntity,
    ) {
        val profile = parseMeshProfilePayload(event.envelope.payloadBytes).getOrNull() ?: return
        val pending = peerStore.getPendingByDisplayName(profile.username)
        val profileKey = profile.publicKeyBytes ?: peer.publicKeyBytes
        val pendingKeyMatches = pending?.publicKeyBytes?.let { pendingKey ->
            profileKey?.contentEquals(pendingKey) == true
        } == true
        val contactState = when {
            peer.contactState == "CONTACT" -> "CONTACT"
            pending != null && pendingKeyMatches -> "CONTACT"
            else -> peer.contactState
        }
        val senderPeerId = event.envelope.senderId
        val color = peer.contactColor ?: pending?.contactColor ?: if (contactState == "CONTACT") meshContactColor(senderPeerId) else null
        peerStore.upsert(
            peer.copy(
                displayName = profile.username,
                alias = peer.alias,
                publicKeyBytes = profileKey,
                contactState = contactState,
                contactColor = color,
                addedVia = peer.addedVia ?: pending?.addedVia,
                locationSharingEnabled = profile.locationSharingEnabled,
                pathTrackingEnabled = profile.pathTrackingEnabled,
                lastSeenAtMs = event.envelope.timestampMs,
            ),
        )
        if (pending != null && pending.peerId != senderPeerId) {
            peerStore.delete(pending.peerId)
        }
    }

    private suspend fun persistIncomingLocation(
        event: MeshTransportEvent.EnvelopeReceived,
        peer: MeshPeerEntity,
    ) {
        val location = parseMeshLocationPayload(event.envelope.payloadBytes).getOrNull() ?: return
        val prefs = preferencesRepository?.observePreferences()?.first()
        val canStoreLocation = prefs?.meshLocationSharingEnabled == true && peer.contactState == "CONTACT" && location.locationSharingEnabled
        val updatedPeer = peer.copy(
            displayName = location.username,
            locationSharingEnabled = location.locationSharingEnabled,
            pathTrackingEnabled = location.pathTrackingEnabled,
            lastSeenAtMs = event.envelope.timestampMs,
            lastLatitude = if (canStoreLocation) location.latitude else peer.lastLatitude,
            lastLongitude = if (canStoreLocation) location.longitude else peer.lastLongitude,
            lastLocationAccuracyMeters = if (canStoreLocation) location.accuracyMeters else peer.lastLocationAccuracyMeters,
            lastLocationAltitudeMeters = if (canStoreLocation) location.altitudeMeters else peer.lastLocationAltitudeMeters,
            lastLocationAtMs = if (canStoreLocation) location.capturedAtMs else peer.lastLocationAtMs,
        )
        peerStore.upsert(updatedPeer)
        if (canStoreLocation && prefs?.meshPathTrackingEnabled == true && location.pathTrackingEnabled) {
            recordPathPoint(
                peerId = event.envelope.senderId,
                location = location,
                isLocalUser = false,
            )
        }
    }

    private suspend fun persistIncomingEnvelope(
        event: MeshTransportEvent.EnvelopeReceived,
        peer: MeshPeerEntity,
    ) {
        val envelope = event.envelope
        val conversation = when (envelope.threadType) {
            "CHANNEL" -> {
                val threadKey = envelope.threadKey ?: envelope.conversationId.removePrefix("mesh-channel-")
                conversationStore.getByTypeAndThreadKey("CHANNEL", threadKey)
                    ?: MeshConversationEntity(
                        conversationId = "mesh-channel-$threadKey",
                        peerId = null,
                        conversationType = "CHANNEL",
                        threadKey = threadKey,
                        displayLabel = "#$threadKey",
                        transportHint = "HYBRID",
                        securityMode = envelope.securityMode,
                        createdAtMs = envelope.timestampMs,
                        updatedAtMs = envelope.timestampMs,
                        unreadCount = 0,
                        lastMessagePreview = null,
                        lastMessageAtMs = null,
                    )
            }

            "GEOHASH" -> {
                val geohash = envelope.threadKey ?: envelope.conversationId.removePrefix("mesh-geohash-")
                conversationStore.getByTypeAndThreadKey("GEOHASH", geohash)
                    ?: MeshConversationEntity(
                        conversationId = "mesh-geohash-$geohash",
                        peerId = null,
                        conversationType = "GEOHASH",
                        threadKey = geohash,
                        displayLabel = "block #$geohash",
                        transportHint = "NOSTR",
                        securityMode = envelope.securityMode,
                        createdAtMs = envelope.timestampMs,
                        updatedAtMs = envelope.timestampMs,
                        unreadCount = 0,
                        lastMessagePreview = null,
                        lastMessageAtMs = null,
                    )
            }

            else -> {
                conversationStore.get(envelope.conversationId)
                    ?: conversationStore.getByPeerId(envelope.senderId)
                    ?: MeshConversationEntity(
                        conversationId = envelope.conversationId,
                        peerId = envelope.senderId,
                        conversationType = "DIRECT",
                        threadKey = null,
                        displayLabel = peer.alias ?: peer.displayName,
                        transportHint = event.transportType,
                        securityMode = envelope.securityMode,
                        createdAtMs = envelope.timestampMs,
                        updatedAtMs = envelope.timestampMs,
                        unreadCount = 0,
                        lastMessagePreview = null,
                        lastMessageAtMs = null,
                    )
            }
        }
        val body = envelope.payloadBytes.decodeToString()
        if (messageStore.getByMessageId(envelope.messageId) != null) {
            return
        }
        conversationStore.upsert(conversation)
        val inserted = messageStore.insert(
            MeshMessageEntity(
                messageId = envelope.messageId,
                conversationId = conversation.conversationId,
                senderId = envelope.senderId,
                recipientId = envelope.recipientId,
                body = body,
                createdAtMs = envelope.timestampMs,
                receivedAtMs = envelope.timestampMs,
                status = "RECEIVED",
                direction = "INCOMING",
                transportType = event.transportType,
                isRelayed = envelope.route.isNotEmpty(),
                hopCount = envelope.route.size,
                errorMessage = null,
            ),
        )
        if (!inserted) return
        conversationStore.upsert(
            conversation.copy(
                updatedAtMs = envelope.timestampMs,
                unreadCount = if (conversation.conversationId in visibleConversationIds) 0 else conversation.unreadCount + 1,
                lastMessagePreview = body,
                lastMessageAtMs = envelope.timestampMs,
            ),
        )
        if (conversation.conversationId !in visibleConversationIds) {
            meshMessageNotifier?.showIncomingMessage(
                conversationId = conversation.conversationId,
                title = conversation.displayLabel,
                body = body,
            )
        }
    }

    private suspend fun flushQueuedMessages(peerId: String) {
        messageStore.getQueuedMessagesForPeer(peerId).forEach { message ->
            messageStore.updateStatus(message.messageId, status = "SENDING", errorMessage = null)
            val route = resolveRoute(peerId)
            val envelope = buildSignedEnvelope(
                messageId = message.messageId,
                recipientId = message.recipientId,
                conversationId = message.conversationId,
                timestampMs = message.createdAtMs,
                type = MeshMessageType.Text,
                threadType = "DIRECT",
                threadKey = null,
                transportScope = if (route.isNotEmpty()) "BLE" else (message.transportType ?: "BLE"),
                payload = message.body.encodeToByteArray(),
                route = route,
            )
            val targetPeerId = route.firstOrNull() ?: peerId
            transportManager.send(targetPeerId, envelope)
                .onSuccess {
                    scheduleDeliveryTimeout(message.messageId)
                }
                .onFailure { error ->
                    handleDeliveryFailure(message.messageId, error.message)
                }
        }
    }

    private suspend fun flushQueuedBroadcastMessages() {
        messageStore.getQueuedBroadcastMessages().forEach { message ->
            val conversation = conversationStore.get(message.conversationId) ?: return@forEach
            val messageType = when (conversation.conversationType) {
                "CHANNEL" -> MeshMessageType.ChannelText
                "GEOHASH" -> MeshMessageType.LocationText
                else -> return@forEach
            }
            val transportScope = conversation.transportHint ?: message.transportType ?: "HYBRID"
            val envelope = buildSignedEnvelope(
                messageId = message.messageId,
                recipientId = null,
                conversationId = message.conversationId,
                timestampMs = message.createdAtMs,
                type = messageType,
                threadType = conversation.conversationType,
                threadKey = conversation.threadKey,
                transportScope = transportScope,
                payload = message.body.encodeToByteArray(),
            )
            var accepted = false
            messageStore.updateStatus(message.messageId, status = "SENDING", errorMessage = null)
            if (transportScope == "HYBRID" || transportScope == "BLE") {
                transportManager.broadcast(envelope).onSuccess { accepted = true }
            }
            if (transportScope == "HYBRID" || transportScope == "NOSTR") {
                transportManager.publishToInternet(envelope).onSuccess { accepted = true }
            }
            if (accepted) {
                messageStore.updateStatus(message.messageId, status = "SENT", errorMessage = null)
            } else {
                recordSendFailure(messageId = message.messageId, errorMessage = "No transport accepted queued broadcast message.")
            }
        }
    }

    private suspend fun persistOutgoingMessage(
        conversation: MeshConversationEntity,
        messageId: String,
        recipientId: String?,
        body: String,
        timestampMs: Long,
        transportType: String,
        status: String,
    ) {
        val inserted = messageStore.insert(
            MeshMessageEntity(
                messageId = messageId,
                conversationId = conversation.conversationId,
                senderId = identityManager.localPeerId,
                recipientId = recipientId,
                body = body,
                createdAtMs = timestampMs,
                receivedAtMs = null,
                status = status,
                direction = "OUTGOING",
                transportType = transportType,
                errorMessage = null,
            ),
        )
        if (!inserted) return
        conversationStore.upsert(
            conversation.copy(
                updatedAtMs = timestampMs,
                lastMessagePreview = body,
                lastMessageAtMs = timestampMs,
            ),
        )
    }

    private suspend fun handleDeliveryFailure(messageId: String, errorMessage: String?): Result<Unit> {
        cancelDeliveryTimeout(messageId)
        recordSendFailure(messageId = messageId, errorMessage = errorMessage)
        return Result.failure(IllegalStateException(errorMessage ?: "Mesh send failed."))
    }

    private suspend fun recordSendFailure(messageId: String, errorMessage: String?) {
        val message = messageStore.getByMessageId(messageId) ?: return
        val retryCount = message.retryCount + 1
        val status = if (retryCount >= maxSendAttempts) "FAILED" else "QUEUED"
        messageStore.updateDeliveryAttempt(
            messageId = messageId,
            retryCount = retryCount,
            status = status,
            errorMessage = errorMessage,
        )
    }

    private fun scheduleDeliveryTimeout(messageId: String) {
        cancelDeliveryTimeout(messageId)
        pendingDeliveryTimeouts[messageId] = scope.launch {
            delay(sendTimeoutMs)
            recordSendFailure(
                messageId = messageId,
                errorMessage = "Delivery timed out.",
            )
            pendingDeliveryTimeouts.remove(messageId)
        }
    }

    private fun cancelDeliveryTimeout(messageId: String) {
        pendingDeliveryTimeouts.remove(messageId)?.cancel()
    }

    private fun buildSignedEnvelope(
        messageId: String,
        recipientId: String?,
        conversationId: String,
        timestampMs: Long,
        type: MeshMessageType,
        threadType: String,
        threadKey: String?,
        transportScope: String,
        payload: ByteArray,
        route: List<String> = emptyList(),
    ): MeshEnvelope {
        val unsigned = MeshEnvelope(
            messageId = messageId,
            senderId = identityManager.localPeerId,
            recipientId = recipientId,
            conversationId = conversationId,
            timestampMs = timestampMs,
            ttl = if (route.isNotEmpty()) route.size.coerceAtMost(7).toByte() else 3,
            type = type,
            threadType = threadType,
            threadKey = threadKey,
            transportScope = transportScope,
            securityMode = "SIGNED",
            route = route,
            payloadBytes = payload,
            signature = null,
        )
        return unsigned.copy(signature = identityManager.sign(signaturePayload(unsigned)))
    }

    private fun signaturePayload(envelope: MeshEnvelope): ByteArray {
        val parts = listOf(
            envelope.version.toString(),
            envelope.messageId,
            envelope.senderId,
            envelope.recipientId.orEmpty(),
            envelope.conversationId,
            envelope.timestampMs.toString(),
            envelope.type.name,
            envelope.threadType,
            envelope.threadKey.orEmpty(),
            envelope.transportScope,
            envelope.securityMode,
            envelope.route.joinToString(">"),
            envelope.payloadBytes.decodeToString(),
        )
        return parts.joinToString("|").encodeToByteArray()
    }

    private suspend fun publishTopologyAnnouncement(excludingPeerId: String) {
        val peersToShare = nearbyPeerIds.filter { it != excludingPeerId }.sorted()
        if (peersToShare.isEmpty()) return
        val transportScope = transportScopeForPeer(peerId = excludingPeerId, fallback = "BLE")
        val announcement = buildSignedEnvelope(
            messageId = UUID.randomUUID().toString(),
            recipientId = excludingPeerId,
            conversationId = "mesh-announcement-${identityManager.localPeerId}",
            timestampMs = System.currentTimeMillis(),
            type = MeshMessageType.Announcement,
            threadType = "SYSTEM",
            threadKey = "topology",
            transportScope = transportScope,
            payload = peersToShare.joinToString(",").encodeToByteArray(),
        )
        transportManager.send(excludingPeerId, announcement)
    }

    private fun startLocationRuntime() {
        val prefsRepository = preferencesRepository ?: return
        scope.launch {
            prefsRepository.observePreferences().collectLatest { preferences ->
                while (preferences.meshLocationSharingEnabled || preferences.meshPathTrackingEnabled) {
                    handleLocationRuntimeTick(preferences)
                    delay(locationBroadcastIntervalMs)
                }
            }
        }
    }

    private fun startProfileRuntime() {
        val prefsRepository = preferencesRepository ?: return
        scope.launch {
            prefsRepository.observePreferences().collect { preferences ->
                val signature = listOf(
                    preferences.meshDisplayName,
                    preferences.meshLocationSharingEnabled.toString(),
                    preferences.meshPathTrackingEnabled.toString(),
                ).joinToString("|")
                if (lastProfileSignature != null && lastProfileSignature != signature) {
                    publishLocalProfile()
                }
                lastProfileSignature = signature
            }
        }
    }

    private suspend fun handleLocationRuntimeTick(preferences: AppPreferences) {
        val context = applicationContext ?: return
        val snapshot = context.latestMeshLocationOrNull(
            username = preferences.meshDisplayName,
            locationSharingEnabled = preferences.meshLocationSharingEnabled,
            pathTrackingEnabled = preferences.meshPathTrackingEnabled,
        ) ?: return
        if (preferences.meshPathTrackingEnabled && preferences.meshLocalPeerId.isNotBlank()) {
            recordPathPoint(peerId = preferences.meshLocalPeerId, location = snapshot, isLocalUser = true)
        }
        if (!preferences.meshLocationSharingEnabled || !shouldBroadcastLocation(snapshot)) return
        val envelope = buildSignedEnvelope(
            messageId = UUID.randomUUID().toString(),
            recipientId = null,
            conversationId = "mesh-location-${identityManager.localPeerId}",
            timestampMs = snapshot.capturedAtMs,
            type = MeshMessageType.LocationShare,
            threadType = "SYSTEM",
            threadKey = "location",
            transportScope = "BLE",
            payload = buildMeshLocationPayload(snapshot),
        )
        peerStore.getContacts()
            .filter { peer -> peer.isNearby }
            .forEach { peer -> transportManager.send(peer.peerId, envelope) }
        lastBroadcastLocation = snapshot
    }

    private suspend fun publishProfile(peerId: String) {
        val prefs = preferencesRepository?.observePreferences()?.first() ?: return
        val transportScope = transportScopeForPeer(peerId = peerId, fallback = "BLE")
        val envelope = buildSignedEnvelope(
            messageId = UUID.randomUUID().toString(),
            recipientId = peerId,
            conversationId = "mesh-profile-${identityManager.localPeerId}",
            timestampMs = System.currentTimeMillis(),
            type = MeshMessageType.Profile,
            threadType = "SYSTEM",
            threadKey = "profile",
            transportScope = transportScope,
            payload = buildMeshProfilePayload(
                username = prefs.meshDisplayName,
                locationSharingEnabled = prefs.meshLocationSharingEnabled,
                pathTrackingEnabled = prefs.meshPathTrackingEnabled,
                publicKeyBytes = identityManager.publicKey,
            ),
        )
        transportManager.send(peerId, envelope)
    }

    private suspend fun transportScopeForPeer(peerId: String, fallback: String): String {
        val peer = peerStore.get(peerId)
        return if (peer?.isNearby == true && peer.transportType == "DEBUG_LOCAL") "DEBUG_LOCAL" else fallback
    }

    private suspend fun recordPathPoint(peerId: String, location: MeshLocationPayload, isLocalUser: Boolean) {
        val dao = pathPointDao ?: return
        val last = dao.getForPeer(peerId).lastOrNull()
        if (last != null) {
            val distance = haversineDistanceMeters(last.latitude, last.longitude, location.latitude, location.longitude)
            val elapsed = location.capturedAtMs - last.capturedAtMs
            if (distance < minPathPointDistanceMeters && elapsed < minPathPointIntervalMs) return
        }
        dao.insert(
            MeshPathPointEntity(
                peerId = peerId,
                latitude = location.latitude,
                longitude = location.longitude,
                accuracyMeters = location.accuracyMeters,
                altitudeMeters = location.altitudeMeters,
                capturedAtMs = location.capturedAtMs,
                receivedAtMs = System.currentTimeMillis(),
                isLocalUser = isLocalUser,
            ),
        )
        dao.trimPeer(peerId = peerId, maxPoints = maxPathPointsPerPeer)
    }

    private fun shouldBroadcastLocation(next: MeshLocationPayload): Boolean {
        val last = lastBroadcastLocation ?: return true
        val distance = haversineDistanceMeters(last.latitude, last.longitude, next.latitude, next.longitude)
        return distance >= minBroadcastDistanceMeters || next.capturedAtMs - last.capturedAtMs >= locationBroadcastIntervalMs
    }

    private fun shouldRelayDirectEnvelope(envelope: MeshEnvelope): Boolean {
        if (envelope.recipientId == null || envelope.recipientId == identityManager.localPeerId) {
            return false
        }
        val myIndex = envelope.route.indexOf(identityManager.localPeerId)
        return myIndex >= 0 && myIndex < envelope.route.lastIndex
    }

    private fun shouldRelayBroadcastEnvelope(envelope: MeshEnvelope): Boolean {
        if (envelope.recipientId != null || envelope.senderId == identityManager.localPeerId || envelope.ttl <= 1) return false
        return envelope.type == MeshMessageType.ChannelText || envelope.type == MeshMessageType.LocationText
    }

    private fun verifyIncomingEnvelope(envelope: MeshEnvelope, peer: MeshPeerEntity): Boolean {
        if (envelope.securityMode != "SIGNED" && envelope.signature == null) return true
        val publicKey = peer.publicKeyBytes ?: envelopeBootstrapPublicKey(envelope)
        if (publicKey != null) {
            return envelope.signature != null && identityManager.verify(signaturePayload(envelope), envelope.signature, publicKey)
        }
        return envelope.securityMode != "SIGNED" || !envelope.type.requiresAuthenticatedSender()
    }

    private fun envelopeBootstrapPublicKey(envelope: MeshEnvelope): ByteArray? = when (envelope.type) {
        MeshMessageType.Profile,
        MeshMessageType.Handshake,
        -> parseMeshProfilePayload(envelope.payloadBytes).getOrNull()?.publicKeyBytes
        else -> null
    }

    private fun MeshMessageType.requiresAuthenticatedSender(): Boolean = when (this) {
        MeshMessageType.Text,
        MeshMessageType.ChannelText,
        MeshMessageType.LocationText,
        MeshMessageType.Profile,
        MeshMessageType.LocationShare,
        MeshMessageType.Handshake,
        MeshMessageType.DeliveryReceipt,
        -> true
        MeshMessageType.Announcement,
        MeshMessageType.Ack,
        MeshMessageType.Relay,
        -> false
    }

    private suspend fun relayDirectEnvelope(envelope: MeshEnvelope) {
        val myIndex = envelope.route.indexOf(identityManager.localPeerId)
        if (myIndex < 0 || myIndex >= envelope.route.lastIndex) return
        if (envelope.ttl <= 1) return
        val nextHop = envelope.route[myIndex + 1]
        transportManager.send(
            nextHop,
            envelope.copy(ttl = (envelope.ttl - 1).toByte()),
        )
    }

    private suspend fun relayBroadcastEnvelope(envelope: MeshEnvelope, inboundPeerId: String) {
        transportManager.broadcast(
            envelope.copy(ttl = (envelope.ttl - 1).toByte()),
            excludingPeerIds = setOf(inboundPeerId, envelope.senderId, identityManager.localPeerId),
        )
    }

    private fun learnTopology(originPeerId: String, reachablePeers: List<String>) {
        reachablePeers.forEach { reachablePeerId ->
            connectPeers(originPeerId, reachablePeerId)
        }
    }

    private fun resolveRoute(destinationPeerId: String): List<String> {
        val sourcePeerId = identityManager.localPeerId
        if (destinationPeerId == sourcePeerId) return emptyList()
        val queue = ArrayDeque<String>()
        val previous = mutableMapOf<String, String?>()
        queue += sourcePeerId
        previous[sourcePeerId] = null
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            if (current == destinationPeerId) {
                break
            }
            topologyGraph[current]
                .orEmpty()
                .filterNot(previous::containsKey)
                .forEach { neighbor ->
                    previous[neighbor] = current
                    queue += neighbor
                }
        }
        if (destinationPeerId !in previous) return emptyList()
        val route = mutableListOf<String>()
        var cursor: String? = destinationPeerId
        while (cursor != null && cursor != sourcePeerId) {
            route += cursor
            cursor = previous[cursor]
        }
        return route.asReversed()
    }

    private fun String.isDirectNearbyTransport(): Boolean = this == "BLE" || this == "DEBUG_LOCAL"

    private fun connectPeers(firstPeerId: String, secondPeerId: String) {
        if (firstPeerId == secondPeerId) return
        topologyGraph.computeIfAbsent(firstPeerId) { ConcurrentHashMap.newKeySet() }.add(secondPeerId)
        topologyGraph.computeIfAbsent(secondPeerId) { ConcurrentHashMap.newKeySet() }.add(firstPeerId)
    }

    private fun disconnectPeers(firstPeerId: String, secondPeerId: String) {
        topologyGraph[firstPeerId]?.remove(secondPeerId)
        topologyGraph[secondPeerId]?.remove(firstPeerId)
    }
}

@SuppressLint("MissingPermission")
private fun Context.latestMeshLocationOrNull(
    username: String,
    locationSharingEnabled: Boolean,
    pathTrackingEnabled: Boolean,
): MeshLocationPayload? {
    val hasFine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val hasCoarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    if (!hasFine && !hasCoarse) return null
    val manager = getSystemService(LocationManager::class.java) ?: return null
    val providers = if (hasFine) {
        listOf(LocationManager.GPS_PROVIDER, LocationManager.PASSIVE_PROVIDER, LocationManager.NETWORK_PROVIDER)
    } else {
        listOf(LocationManager.PASSIVE_PROVIDER, LocationManager.NETWORK_PROVIDER)
    }
    val location = providers.mapNotNull { provider -> runCatching { manager.getLastKnownLocation(provider) }.getOrNull() }
        .maxByOrNull(Location::getTime)
        ?: return null
    return MeshLocationPayload(
        username = username,
        locationSharingEnabled = locationSharingEnabled,
        pathTrackingEnabled = pathTrackingEnabled,
        latitude = location.latitude,
        longitude = location.longitude,
        accuracyMeters = location.accuracy.takeIf { location.hasAccuracy() },
        altitudeMeters = location.altitude.takeIf { location.hasAltitude() },
        capturedAtMs = location.time.takeIf { it > 0L } ?: System.currentTimeMillis(),
    )
}
