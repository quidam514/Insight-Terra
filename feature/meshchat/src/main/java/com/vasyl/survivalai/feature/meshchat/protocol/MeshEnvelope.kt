package com.vasyl.survivalai.feature.meshchat.protocol

data class MeshEnvelope(
    val version: Byte = 1,
    val messageId: String,
    val senderId: String,
    val recipientId: String?,
    val conversationId: String,
    val timestampMs: Long,
    val ttl: Byte = 3,
    val type: MeshMessageType,
    val threadType: String = "DIRECT",
    val threadKey: String? = null,
    val transportScope: String = "BLE",
    val securityMode: String = "PLAINTEXT",
    val route: List<String> = emptyList(),
    val payloadBytes: ByteArray,
    val signature: ByteArray? = null,
)

enum class MeshMessageType(val code: Byte) {
    Text(0x01),
    ChannelText(0x02),
    LocationText(0x03),
    Announcement(0x04),
    Profile(0x05),
    LocationShare(0x06),
    Handshake(0x10),
    Ack(0x20),
    DeliveryReceipt(0x21),
    Relay(0x30),
    ;

    companion object {
        fun fromCode(code: Byte): MeshMessageType? = entries.firstOrNull { it.code == code }
    }
}
