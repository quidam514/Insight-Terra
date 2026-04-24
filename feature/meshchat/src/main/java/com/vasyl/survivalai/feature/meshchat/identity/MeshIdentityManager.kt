package com.vasyl.survivalai.feature.meshchat.identity

interface MeshIdentityManager {
    val localPeerId: String
    val displayName: String
    val publicKey: ByteArray

    fun sign(payload: ByteArray): ByteArray

    fun verify(
        payload: ByteArray,
        signature: ByteArray?,
        publicKey: ByteArray?,
    ): Boolean
}
