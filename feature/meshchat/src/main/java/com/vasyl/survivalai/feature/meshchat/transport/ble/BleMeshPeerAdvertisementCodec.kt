package com.vasyl.survivalai.feature.meshchat.transport.ble

import java.nio.ByteBuffer
import java.util.UUID

internal object BleMeshPeerAdvertisementCodec {
    private const val uuidPayloadBytes = 16
    private const val maxLegacyPeerIdLength = 16
    private val legacyPeerIdPattern = Regex("[0-9a-f\\-]{1,16}")

    fun encodePeerId(peerId: String): ByteArray =
        peerId.toUuidBytesOrNull() ?: peerId.take(maxLegacyPeerIdLength).encodeToByteArray()

    fun decodePeerId(payload: ByteArray): String {
        val legacyPeerId = payload.toLegacyPeerIdOrNull()
        if (legacyPeerId != null) {
            return legacyPeerId
        }

        if (payload.size == uuidPayloadBytes) {
            val buffer = ByteBuffer.wrap(payload)
            return UUID(buffer.long, buffer.long).toString()
        }

        return payload.decodeToString().trimEnd('\u0000')
    }

    private fun String.toUuidBytesOrNull(): ByteArray? =
        runCatching { UUID.fromString(this) }.getOrNull()?.let { uuid ->
            ByteBuffer.allocate(uuidPayloadBytes)
                .putLong(uuid.mostSignificantBits)
                .putLong(uuid.leastSignificantBits)
                .array()
        }

    private fun ByteArray.toLegacyPeerIdOrNull(): String? {
        if (isEmpty()) return null
        val legacyValue = decodeToString().trimEnd('\u0000')
        return legacyValue.takeIf {
            size <= maxLegacyPeerIdLength && legacyPeerIdPattern.matches(legacyValue)
        }
    }
}
