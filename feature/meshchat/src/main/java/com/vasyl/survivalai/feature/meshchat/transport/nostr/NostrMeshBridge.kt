package com.vasyl.survivalai.feature.meshchat.transport.nostr

import com.vasyl.survivalai.feature.meshchat.protocol.MeshEnvelope
import com.vasyl.survivalai.feature.meshchat.protocol.MeshMessageType
import com.vasyl.survivalai.feature.meshchat.transport.MeshTransportEvent

internal data class NostrThreadRegistration(
    val conversationType: String,
    val threadKey: String,
)

internal data class NostrSubscriptionPlan(
    val key: String,
    val filter: NostrFilter,
)

internal class NostrMeshBridge(
    private val localPeerId: String,
    private val globalIdentity: NostrIdentity,
    private val geohashIdentityProvider: (String) -> NostrIdentity,
) {
    fun buildEvent(envelope: MeshEnvelope): NostrEvent {
        val identity = if (envelope.threadType == "GEOHASH" && !envelope.threadKey.isNullOrBlank()) {
            geohashIdentityProvider(envelope.threadKey)
        } else {
            globalIdentity
        }
        val tags = mutableListOf(
            listOf("im", envelope.threadType.lowercase()),
            listOf("x", envelope.messageId),
            listOf("sender", envelope.senderId),
            listOf("conversation", envelope.conversationId),
        )
        envelope.recipientId?.let { recipientId -> tags += listOf("r", recipientId) }
        envelope.threadKey?.let { key ->
            tags += when (envelope.threadType) {
                "GEOHASH" -> listOf("g", key)
                "CHANNEL" -> listOf("h", key)
                else -> listOf("thread", key)
            }
        }
        if (envelope.route.isNotEmpty()) {
            tags += listOf("route", envelope.route.joinToString(">"))
        }
        return NostrEvent(
            pubkey = identity.publicKeyHex,
            createdAt = (envelope.timestampMs / 1000L).toInt(),
            kind = when (envelope.threadType) {
                "GEOHASH" -> NostrKind.EPHEMERAL_EVENT
                else -> NostrKind.TEXT_NOTE
            },
            tags = tags,
            content = envelope.payloadBytes.decodeToString(),
        ).sign(identity.privateKeyHex)
    }

    fun subscriptionPlans(registeredThreads: Set<NostrThreadRegistration>): List<NostrSubscriptionPlan> {
        val plans = mutableListOf(
            NostrSubscriptionPlan(
                key = "DIRECT:$localPeerId",
                filter = NostrFilter.Builder()
                    .kinds(NostrKind.TEXT_NOTE)
                    .tag("im", "direct")
                    .tag("r", localPeerId)
                    .limit(200)
                    .build(),
            ),
        )
        registeredThreads.sortedWith(compareBy(NostrThreadRegistration::conversationType, NostrThreadRegistration::threadKey))
            .forEach { registration ->
                val normalizedType = registration.conversationType.uppercase()
                val normalizedKey = registration.threadKey.lowercase()
                val filter = when (normalizedType) {
                    "CHANNEL" -> NostrFilter.Builder()
                        .kinds(NostrKind.TEXT_NOTE)
                        .tag("im", "channel")
                        .tag("h", normalizedKey)
                        .limit(200)
                        .build()

                    "GEOHASH" -> NostrFilter.Builder()
                        .kinds(NostrKind.TEXT_NOTE, NostrKind.EPHEMERAL_EVENT, NostrKind.GEOHASH_PRESENCE)
                        .tag("im", "geohash")
                        .tag("g", normalizedKey)
                        .limit(200)
                        .build()

                    else -> null
                }
                if (filter != null) {
                    plans += NostrSubscriptionPlan(
                        key = "$normalizedType:$normalizedKey",
                        filter = filter,
                    )
                }
            }
        return plans
    }

    fun mapIncomingEvent(event: NostrEvent): MeshTransportEvent.EnvelopeReceived? {
        val conversationType = event.tagValue("im")?.lowercase() ?: return null
        val senderId = event.tagValue("sender") ?: "nostr:${event.pubkey.take(16)}"
        if (senderId == localPeerId) return null
        val recipientId = event.tagValue("r")
        val (threadType, threadKey, messageType, conversationId) = when (conversationType) {
            "direct" -> {
                if (recipientId != localPeerId) return null
                Quadruple(
                    "DIRECT",
                    null,
                    MeshMessageType.Text,
                    event.tagValue("conversation") ?: "mesh-$senderId",
                )
            }

            "channel" -> {
                val key = event.tagValue("h")
                    ?: event.tagValue("thread")
                    ?: return null
                Quadruple(
                    "CHANNEL",
                    key,
                    MeshMessageType.ChannelText,
                    event.tagValue("conversation") ?: "mesh-channel-$key",
                )
            }

            "geohash" -> {
                val key = event.tagValue("g")
                    ?: event.tagValue("thread")
                    ?: return null
                Quadruple(
                    "GEOHASH",
                    key,
                    MeshMessageType.LocationText,
                    event.tagValue("conversation") ?: "mesh-geohash-$key",
                )
            }

            else -> return null
        }
        val route = event.tagValue("route")
            ?.split('>')
            ?.map(String::trim)
            ?.filter(String::isNotBlank)
            ?: emptyList()
        return MeshTransportEvent.EnvelopeReceived(
            peerId = senderId,
            transportType = "NOSTR",
            envelope = MeshEnvelope(
                messageId = event.tagValue("x") ?: event.id,
                senderId = senderId,
                recipientId = recipientId,
                conversationId = conversationId,
                timestampMs = event.createdAt * 1000L,
                type = messageType,
                threadType = threadType,
                threadKey = threadKey,
                transportScope = "NOSTR",
                securityMode = "SIGNED",
                route = route,
                payloadBytes = event.content.encodeToByteArray(),
                signature = event.sig?.hexToByteArray(),
            ),
        )
    }

    private fun NostrEvent.tagValue(name: String): String? =
        tags.firstOrNull { tag -> tag.firstOrNull() == name }?.getOrNull(1)

    private data class Quadruple<A, B, C, D>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D,
    )
}
