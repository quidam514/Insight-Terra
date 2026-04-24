package com.vasyl.survivalai.feature.meshchat.data

import com.google.gson.Gson
import com.vasyl.survivalai.core.data.db.entity.MeshPeerEntity
import com.vasyl.survivalai.feature.meshchat.transport.nostr.NostrCrypto

private val meshPeerCapabilitiesGson = Gson()

internal data class MeshPeerCapabilitiesSnapshot(
    val nostrPublicKeyHex: String? = null,
    val supportsPrivateDirect: Boolean = false,
    val lastNostrSeenAtMs: Long? = null,
)

internal fun meshPeerCapabilities(
    nostrPublicKeyHex: String? = null,
    supportsPrivateDirect: Boolean = false,
    lastNostrSeenAtMs: Long? = null,
): String = meshPeerCapabilitiesGson.toJson(
    MeshPeerCapabilitiesSnapshot(
        nostrPublicKeyHex = nostrPublicKeyHex,
        supportsPrivateDirect = supportsPrivateDirect,
        lastNostrSeenAtMs = lastNostrSeenAtMs,
    ),
)

internal fun MeshPeerEntity.peerCapabilities(): MeshPeerCapabilitiesSnapshot =
    capabilities?.let { encoded ->
        runCatching {
            meshPeerCapabilitiesGson.fromJson(encoded, MeshPeerCapabilitiesSnapshot::class.java)
        }.getOrNull()
    } ?: MeshPeerCapabilitiesSnapshot()

internal fun MeshPeerEntity.nostrPublicKeyHex(): String? =
    peerCapabilities().nostrPublicKeyHex?.takeIf(NostrCrypto::isValidPublicKey)

internal fun MeshPeerEntity.supportsPrivateNostrDirect(): Boolean =
    peerCapabilities().supportsPrivateDirect && nostrPublicKeyHex() != null

internal fun MeshPeerEntity.withNostrCapability(
    publicKeyHex: String,
    seenAtMs: Long,
): MeshPeerEntity {
    if (!NostrCrypto.isValidPublicKey(publicKeyHex)) {
        return this
    }
    val snapshot = peerCapabilities()
    return copy(
        transportType = "NOSTR",
        lastSeenAtMs = maxOf(lastSeenAtMs, seenAtMs),
        capabilities = meshPeerCapabilities(
            nostrPublicKeyHex = publicKeyHex,
            supportsPrivateDirect = true,
            lastNostrSeenAtMs = maxOf(snapshot.lastNostrSeenAtMs ?: 0L, seenAtMs),
        ),
    )
}
