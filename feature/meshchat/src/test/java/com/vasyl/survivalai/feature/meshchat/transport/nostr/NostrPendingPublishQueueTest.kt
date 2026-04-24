package com.vasyl.survivalai.feature.meshchat.transport.nostr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NostrPendingPublishQueueTest {
    @Test
    fun `acknowledge removes relay target and eventually clears event`() {
        val queue = NostrPendingPublishQueue(maxEntries = 8)
        val event = NostrEvent(
            id = "evt-1",
            pubkey = "pubkey",
            createdAt = 1,
            kind = NostrKind.TEXT_NOTE,
            tags = emptyList(),
            content = "payload",
            sig = "sig",
        )

        queue.enqueue(event = event, relayUrls = listOf("relay-a", "relay-b"))
        queue.acknowledge(eventId = "evt-1", relayUrl = "relay-a")

        assertEquals(listOf(event), queue.pendingForRelay("relay-b"))
        queue.acknowledge(eventId = "evt-1", relayUrl = "relay-b")

        assertTrue(queue.pendingForRelay("relay-a").isEmpty())
        assertTrue(queue.pendingForRelay("relay-b").isEmpty())
    }

    @Test
    fun `queue evicts oldest events beyond capacity`() {
        val queue = NostrPendingPublishQueue(maxEntries = 2)

        queue.enqueue(event = relayEvent("evt-1"), relayUrls = listOf("relay-a"))
        queue.enqueue(event = relayEvent("evt-2"), relayUrls = listOf("relay-a"))
        queue.enqueue(event = relayEvent("evt-3"), relayUrls = listOf("relay-a"))

        assertEquals(listOf("evt-2", "evt-3"), queue.pendingForRelay("relay-a").map(NostrEvent::id))
    }

    @Test
    fun `clear removes all queued events`() {
        val queue = NostrPendingPublishQueue(maxEntries = 2)

        queue.enqueue(event = relayEvent("evt-1"), relayUrls = listOf("relay-a"))
        queue.enqueue(event = relayEvent("evt-2"), relayUrls = listOf("relay-b"))

        queue.clear()

        assertTrue(queue.pendingForRelay("relay-a").isEmpty())
        assertTrue(queue.pendingForRelay("relay-b").isEmpty())
    }
}

private fun relayEvent(id: String) = NostrEvent(
    id = id,
    pubkey = "pubkey-$id",
    createdAt = 1,
    kind = NostrKind.TEXT_NOTE,
    tags = emptyList(),
    content = id,
    sig = "sig-$id",
)
