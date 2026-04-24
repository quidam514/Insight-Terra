package com.vasyl.survivalai.feature.meshchat.transport.nostr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NostrProtocolModelsTest {
    @Test
    fun `signed event validates with schnorr signature`() {
        val (privateKeyHex, publicKeyHex) = NostrCrypto.generateKeyPair()
        val event = NostrEvent(
            pubkey = publicKeyHex,
            createdAt = 1_716_000_000,
            kind = NostrKind.TEXT_NOTE,
            tags = listOf(listOf("im", "channel"), listOf("h", "ops")),
            content = "status green",
        ).sign(privateKeyHex)

        assertEquals(64, event.id.length)
        assertEquals(128, event.sig?.length)
        assertTrue(event.isValid())
    }

    @Test
    fun `request serializer emits nostr req array with tag filters`() {
        val filter = NostrFilter.Builder()
            .kinds(NostrKind.TEXT_NOTE)
            .tag("im", "channel")
            .tag("h", "ops")
            .limit(50)
            .build()

        val json = NostrRequest.toJson(
            NostrRequest.Subscribe(
                subscriptionId = "sub-ops",
                filters = listOf(filter),
            ),
        )

        assertTrue(json.startsWith("[\"REQ\",\"sub-ops\""))
        assertTrue(json.contains("\"#im\""))
        assertTrue(json.contains("\"channel\""))
        assertTrue(json.contains("\"#h\""))
        assertTrue(json.contains("\"ops\""))
    }
}
