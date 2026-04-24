package com.vasyl.survivalai.feature.meshchat.transport.nostr

import kotlinx.coroutines.flow.StateFlow

interface NostrRelayGateway {
    val isConnected: StateFlow<Boolean>

    fun start()

    fun stop()

    fun publish(event: NostrEvent)

    fun subscribe(
        filter: NostrFilter,
        id: String = "",
        handler: (NostrEvent) -> Unit,
    ): String

    fun unsubscribe(subscriptionId: String)
}
