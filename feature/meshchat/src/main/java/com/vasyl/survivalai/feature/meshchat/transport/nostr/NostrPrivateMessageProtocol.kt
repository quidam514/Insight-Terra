package com.vasyl.survivalai.feature.meshchat.transport.nostr

import com.google.gson.GsonBuilder
import com.vasyl.survivalai.feature.meshchat.protocol.MeshEnvelope
import com.vasyl.survivalai.feature.meshchat.protocol.MeshMessageType

internal data class NostrPrivateMessage(
    val envelope: MeshEnvelope,
    val senderPublicKeyHex: String,
)

internal class NostrPrivateMessageProtocol(
    private val localPeerId: String,
) {
    private val gson = GsonBuilder().disableHtmlEscaping().create()

    fun createPrivateMessage(
        envelope: MeshEnvelope,
        recipientPublicKeyHex: String,
        senderIdentity: NostrIdentity,
    ): NostrEvent {
        require(envelope.threadType == "DIRECT") { "Private Nostr messages only support DIRECT threads." }
        val rumor = NostrEvent(
            pubkey = senderIdentity.publicKeyHex,
            createdAt = (envelope.timestampMs / 1000L).toInt(),
            kind = NostrKind.DIRECT_MESSAGE,
            tags = buildRumorTags(envelope, recipientPublicKeyHex),
            content = envelope.payloadBytes.decodeToString(),
        ).withComputedId()
        val seal = NostrEvent(
            pubkey = senderIdentity.publicKeyHex,
            createdAt = NostrCrypto.randomizeTimestampUpToPast(),
            kind = NostrKind.SEAL,
            tags = emptyList(),
            content = NostrCrypto.encryptNip44(
                plaintext = gson.toJson(rumor),
                recipientPublicKeyHex = recipientPublicKeyHex,
                senderPrivateKeyHex = senderIdentity.privateKeyHex,
            ),
        ).sign(senderIdentity.privateKeyHex)
        val (wrapPrivateKeyHex, wrapPublicKeyHex) = NostrCrypto.generateKeyPair()
        return NostrEvent(
            pubkey = wrapPublicKeyHex,
            createdAt = NostrCrypto.randomizeTimestampUpToPast(),
            kind = NostrKind.GIFT_WRAP,
            tags = listOf(listOf("p", recipientPublicKeyHex)),
            content = NostrCrypto.encryptNip44(
                plaintext = gson.toJson(seal),
                recipientPublicKeyHex = recipientPublicKeyHex,
                senderPrivateKeyHex = wrapPrivateKeyHex,
            ),
        ).sign(wrapPrivateKeyHex)
    }

    fun decryptPrivateMessage(
        giftWrap: NostrEvent,
        recipientIdentity: NostrIdentity,
    ): NostrPrivateMessage? = runCatching {
        if (giftWrap.kind != NostrKind.GIFT_WRAP) {
            return null
        }
        val decryptedSeal = gson.fromJson(
            NostrCrypto.decryptNip44(
                ciphertext = giftWrap.content,
                senderPublicKeyHex = giftWrap.pubkey,
                recipientPrivateKeyHex = recipientIdentity.privateKeyHex,
            ),
            NostrEvent::class.java,
        )
        if (decryptedSeal.kind != NostrKind.SEAL) {
            return null
        }
        val rumor = gson.fromJson(
            NostrCrypto.decryptNip44(
                ciphertext = decryptedSeal.content,
                senderPublicKeyHex = decryptedSeal.pubkey,
                recipientPrivateKeyHex = recipientIdentity.privateKeyHex,
            ),
            NostrEvent::class.java,
        )
        if (rumor.kind != NostrKind.DIRECT_MESSAGE) {
            return null
        }
        val senderId = rumor.tagValue("sender") ?: "nostr:${rumor.pubkey.take(16)}"
        val recipientId = rumor.tagValue("r") ?: localPeerId
        val route = rumor.tagValue("route")
            ?.split('>')
            ?.map(String::trim)
            ?.filter(String::isNotBlank)
            ?: emptyList()
        NostrPrivateMessage(
            envelope = MeshEnvelope(
                messageId = rumor.tagValue("x") ?: rumor.id,
                senderId = senderId,
                recipientId = recipientId,
                conversationId = rumor.tagValue("conversation") ?: "mesh-$senderId",
                timestampMs = rumor.createdAt * 1000L,
                type = MeshMessageType.Text,
                threadType = "DIRECT",
                transportScope = rumor.tagValue("scope") ?: "NOSTR",
                securityMode = rumor.tagValue("security") ?: "SIGNED",
                route = route,
                payloadBytes = rumor.content.encodeToByteArray(),
                signature = rumor.sig?.hexToByteArray(),
            ),
            senderPublicKeyHex = rumor.pubkey,
        )
    }.getOrNull()

    private fun buildRumorTags(
        envelope: MeshEnvelope,
        recipientPublicKeyHex: String,
    ): List<List<String>> = buildList {
        add(listOf("p", recipientPublicKeyHex))
        add(listOf("im", "direct"))
        add(listOf("sender", envelope.senderId))
        envelope.recipientId?.let { recipientId ->
            add(listOf("r", recipientId))
        }
        add(listOf("conversation", envelope.conversationId))
        add(listOf("x", envelope.messageId))
        add(listOf("scope", envelope.transportScope))
        add(listOf("security", envelope.securityMode))
        if (envelope.route.isNotEmpty()) {
            add(listOf("route", envelope.route.joinToString(">")))
        }
    }
}
