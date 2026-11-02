package com.vasyl.survivalai.feature.meshchat.protocol

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import com.vasyl.survivalai.feature.meshchat.transport.ble.BleMeshConstants

interface MeshMessageCodec {
    fun encode(envelope: MeshEnvelope): ByteArray
    fun decode(bytes: ByteArray): Result<MeshEnvelope>
}

class BinaryMeshMessageCodec : MeshMessageCodec {
    override fun encode(envelope: MeshEnvelope): ByteArray {
        require(envelope.route.size <= maxRouteCount) { "Mesh route exceeds protocol limit." }
        require(encodedSize(envelope) <= BleMeshConstants.maxEnvelopeBytes) {
            "Mesh envelope exceeds BLE payload limit."
        }
        val output = ByteArrayOutputStream()
        DataOutputStream(output).use { stream ->
            stream.writeByte(envelope.version.toInt())
            stream.writeByte(envelope.type.code.toInt())
            stream.writeByte(envelope.ttl.toInt())
            stream.writeUTF(envelope.messageId)
            stream.writeUTF(envelope.senderId)
            stream.writeBoolean(envelope.recipientId != null)
            envelope.recipientId?.let(stream::writeUTF)
            stream.writeUTF(envelope.conversationId)
            stream.writeUTF(envelope.threadType)
            stream.writeBoolean(envelope.threadKey != null)
            envelope.threadKey?.let(stream::writeUTF)
            stream.writeUTF(envelope.transportScope)
            stream.writeUTF(envelope.securityMode)
            stream.writeInt(envelope.route.size)
            envelope.route.forEach(stream::writeUTF)
            stream.writeLong(envelope.timestampMs)
            stream.writeInt(envelope.payloadBytes.size)
            stream.write(envelope.payloadBytes)
            val signature = envelope.signature
            if (signature == null) {
                stream.writeInt(-1)
            } else {
                stream.writeInt(signature.size)
                stream.write(signature)
            }
        }
        return output.toByteArray().also {
            require(it.size <= BleMeshConstants.maxEnvelopeBytes) {
                "Mesh envelope exceeds BLE payload limit."
            }
        }
    }

    override fun decode(bytes: ByteArray): Result<MeshEnvelope> = runCatching {
        require(bytes.size <= BleMeshConstants.maxEnvelopeBytes) {
            "Mesh envelope exceeds BLE payload limit."
        }
        DataInputStream(ByteArrayInputStream(bytes)).use(::readEnvelope)
    }

    // Keep the wire fields in protocol order; splitting this sequence obscures compatibility.
    @Suppress("LongMethod")
    private fun readEnvelope(stream: DataInputStream): MeshEnvelope {
        val version = stream.readByte()
        val type = MeshMessageType.fromCode(stream.readByte())
            ?: error("Unknown mesh message type.")
        val ttl = stream.readByte()
        val messageId = stream.readUTF()
        val senderId = stream.readUTF()
        val recipientId = if (stream.readBoolean()) stream.readUTF() else null
        val conversationId = stream.readUTF()
        val threadType = stream.readUTF()
        val threadKey = if (stream.readBoolean()) stream.readUTF() else null
        val transportScope = stream.readUTF()
        val securityMode = stream.readUTF()
        val routeCount = stream.readInt()
        require(routeCount >= 0) { "Route count must be non-negative." }
        require(routeCount <= maxRouteCount) { "Mesh route exceeds protocol limit." }
        val route = buildList {
            repeat(routeCount) {
                add(stream.readUTF())
            }
        }
        val timestampMs = stream.readLong()
        val payloadLength = stream.readInt()
        require(payloadLength >= 0) { "Payload length must be non-negative." }
        require(payloadLength <= stream.available() - Int.SIZE_BYTES) {
            "Payload length exceeds remaining envelope bytes."
        }
        val payloadBytes = ByteArray(payloadLength)
        stream.readFully(payloadBytes)
        val signatureLength = stream.readInt()
        require(signatureLength >= -1) { "Signature length must be -1 or non-negative." }
        val signature = if (signatureLength == -1) {
            null
        } else {
            require(signatureLength <= stream.available()) {
                "Signature length exceeds remaining envelope bytes."
            }
            ByteArray(signatureLength).also(stream::readFully)
        }
        require(stream.available() == 0) { "Trailing bytes after mesh envelope." }
        return MeshEnvelope(
            version = version,
            messageId = messageId,
            senderId = senderId,
            recipientId = recipientId,
            conversationId = conversationId,
            timestampMs = timestampMs,
            ttl = ttl,
            type = type,
            threadType = threadType,
            threadKey = threadKey,
            transportScope = transportScope,
            securityMode = securityMode,
            route = route,
            payloadBytes = payloadBytes,
            signature = signature,
        )
    }

    @Suppress("MagicNumber")
    private fun encodedSize(envelope: MeshEnvelope): Long {
        val strings = listOf(
            envelope.messageId,
            envelope.senderId,
            envelope.recipientId,
            envelope.conversationId,
            envelope.threadType,
            envelope.threadKey,
            envelope.transportScope,
            envelope.securityMode,
        ) + envelope.route
        strings.filterNotNull().forEach { value ->
            require(modifiedUtfLength(value) <= 65_535) {
                "Mesh text field exceeds wire limit."
            }
        }
        val stringBytes = strings.filterNotNull().sumOf { modifiedUtfLength(it) + 2L }
        val optionalStringFlags = 2L
        val routeCountAndTimestamp = 4L + Long.SIZE_BYTES
        val payloadAndSignatureLengths = 8L
        val signatureBytes = envelope.signature?.size?.toLong() ?: 0L
        return 3L + stringBytes + optionalStringFlags + routeCountAndTimestamp +
            payloadAndSignatureLengths + envelope.payloadBytes.size + signatureBytes
    }

    @Suppress("MagicNumber")
    private fun modifiedUtfLength(value: String): Int = value.sumOf { character ->
        when {
            character.code in 1..0x7f -> 1
            character.code <= 0x7ff -> 2
            else -> 3
        }
    }

    private companion object {
        // Route entries are hop identifiers and TTL is currently capped at seven hops.
        // Keep a wider wire limit for compatibility while preventing unbounded repeats.
        const val maxRouteCount = 255
    }
}
