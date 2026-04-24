package com.vasyl.survivalai.feature.meshchat.transport.nostr

internal class NostrPendingPublishQueue(
    private val maxEntries: Int,
) {
    private val entries = LinkedHashMap<String, PendingPublish>(maxEntries, 0.75f, false)

    @Synchronized
    fun enqueue(event: NostrEvent, relayUrls: List<String>) {
        entries[event.id] = PendingPublish(
            event = event,
            relayUrls = relayUrls.toMutableSet(),
        )
        trimToCapacity()
    }

    @Synchronized
    fun acknowledge(eventId: String, relayUrl: String) {
        val entry = entries[eventId] ?: return
        entry.relayUrls.remove(relayUrl)
        if (entry.relayUrls.isEmpty()) {
            entries.remove(eventId)
        }
    }

    @Synchronized
    fun pendingForRelay(relayUrl: String): List<NostrEvent> =
        entries.values
            .filter { pending -> relayUrl in pending.relayUrls }
            .map(PendingPublish::event)

    @Synchronized
    fun clear() {
        entries.clear()
    }

    private fun trimToCapacity() {
        while (entries.size > maxEntries) {
            val oldestId = entries.entries.iterator().next().key
            entries.remove(oldestId)
        }
    }

    private data class PendingPublish(
        val event: NostrEvent,
        val relayUrls: MutableSet<String>,
    )
}
