package com.vasyl.survivalai.feature.meshchat.protocol

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream

interface MeshMessageCodec {
    fun encode(envelope: MeshEnvelope): ByteArray
    fun decode(bytes: ByteArray): Result<MeshEnvelope>
}

class BinaryMeshMessageCodec : MeshMessageCodec {
    override fun encode(envelope: MeshEnvelope): ByteArray {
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
        return output.toByteArray()
    }

    override fun decode(bytes: ByteArray): Result<MeshEnvelope> = runCatching {
        DataInputStream(ByteArrayInputStream(bytes)).use { stream ->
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
            val route = buildList {
                repeat(stream.readInt()) {
                    add(stream.readUTF())
                }
            }
            val timestampMs = stream.readLong()
            val payloadLength = stream.readInt()
            require(payloadLength >= 0) { "Payload length must be non-negative." }
            val payloadBytes = ByteArray(payloadLength)
            stream.readFully(payloadBytes)
            val signatureLength = stream.readInt()
            val signature = if (signatureLength < 0) {
                null
            } else {
                ByteArray(signatureLength).also(stream::readFully)
            }
            MeshEnvelope(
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
    }
}
