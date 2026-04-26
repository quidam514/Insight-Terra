package com.vasyl.survivalai.feature.meshchat.transport.nostr

import com.google.gson.JsonArray
import com.google.gson.JsonParser
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener

@Singleton
class NostrRelayManager @Inject constructor() : NostrRelayGateway {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val gson = NostrRequest.createGson()
    private val httpClient = OkHttpClient.Builder()
        .pingInterval(30, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()
    private val connections = ConcurrentHashMap<String, WebSocket>()
    private val activeSubscriptions = ConcurrentHashMap<String, Subscription>()
    private val relaySubscriptions = ConcurrentHashMap<String, MutableSet<String>>()
    private val queuedEvents = NostrPendingPublishQueue(maxEntries = 256)
    private val _isConnected = MutableStateFlow(false)
    private var runtimeActive = false

    override val isConnected: StateFlow<Boolean> = _isConnected

    override fun start() {
        runtimeActive = true
        defaultRelays.forEach(::connectToRelay)
    }

    override fun stop() {
        runtimeActive = false
        connections.values.forEach { socket -> socket.close(1000, "mesh runtime stopped") }
        connections.clear()
        activeSubscriptions.clear()
        relaySubscriptions.clear()
        queuedEvents.clear()
        _isConnected.value = false
    }

    override fun publish(event: NostrEvent) {
        queuedEvents.enqueue(event = event, relayUrls = defaultRelays)
        defaultRelays.forEach { relayUrl ->
            connections[relayUrl]?.send(gson.toJson(NostrRequest.Event(event), NostrRequest::class.java))
        }
    }

    override fun subscribe(
        filter: NostrFilter,
        id: String,
        handler: (NostrEvent) -> Unit,
    ): String {
        val resolvedId = id.ifBlank { "sub-${UUID.randomUUID()}" }
        activeSubscriptions[resolvedId] = Subscription(
            id = resolvedId,
            filter = filter,
            handler = handler,
            relayUrls = defaultRelays,
        )
        defaultRelays.forEach { relayUrl ->
            val socket = connections[relayUrl]
            if (socket != null) {
                sendSubscription(socket = socket, relayUrl = relayUrl, subscription = activeSubscriptions.getValue(resolvedId))
            }
        }
        return resolvedId
    }

    override fun unsubscribe(subscriptionId: String) {
        val subscription = activeSubscriptions.remove(subscriptionId) ?: return
        subscription.relayUrls.forEach { relayUrl ->
            relaySubscriptions[relayUrl]?.remove(subscriptionId)
            connections[relayUrl]?.send(gson.toJson(NostrRequest.Close(subscriptionId), NostrRequest::class.java))
        }
    }

    private fun connectToRelay(relayUrl: String) {
        if (!runtimeActive || connections.containsKey(relayUrl)) return
        val request = Request.Builder().url(relayUrl).build()
        val socket = httpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                connections[relayUrl] = webSocket
                _isConnected.value = connections.isNotEmpty()
                activeSubscriptions.values
                    .filter { relayUrl in it.relayUrls }
                    .forEach { subscription ->
                        sendSubscription(socket = webSocket, relayUrl = relayUrl, subscription = subscription)
                    }
                flushQueuedEvents(relayUrl, webSocket)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                val element = runCatching { JsonParser.parseString(text) }.getOrNull() ?: return
                if (!element.isJsonArray) return
                when (val responseMessage = NostrResponse.fromJsonArray(element.asJsonArray)) {
                    is NostrResponse.Event -> {
                        val subscription = activeSubscriptions[responseMessage.subscriptionId] ?: return
                        if (!subscription.filter.matches(responseMessage.event)) return
                        if (!responseMessage.event.isValid()) return
                        subscription.handler(responseMessage.event)
                    }

                    is NostrResponse.Ok -> {
                        queuedEvents.acknowledge(
                            eventId = responseMessage.eventId,
                            relayUrl = relayUrl,
                        )
                    }

                    else -> Unit
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                handleDisconnect(relayUrl)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                handleDisconnect(relayUrl)
            }
        })
        connections[relayUrl] = socket
    }

    private fun handleDisconnect(relayUrl: String) {
        connections.remove(relayUrl)
        relaySubscriptions.remove(relayUrl)
        _isConnected.value = connections.isNotEmpty()
        if (runtimeActive) {
            scope.launch {
                delay(reconnectDelayMs)
                connectToRelay(relayUrl)
            }
        }
    }

    private fun flushQueuedEvents(relayUrl: String, socket: WebSocket) {
        queuedEvents.pendingForRelay(relayUrl).forEach { event ->
            socket.send(gson.toJson(NostrRequest.Event(event), NostrRequest::class.java))
        }
    }

    private fun sendSubscription(socket: WebSocket, relayUrl: String, subscription: Subscription) {
        socket.send(
            gson.toJson(
                NostrRequest.Subscribe(subscription.id, listOf(subscription.filter)),
                NostrRequest::class.java,
            ),
        )
        relaySubscriptions.computeIfAbsent(relayUrl) { ConcurrentHashMap.newKeySet() }.add(subscription.id)
    }

    private data class Subscription(
        val id: String,
        val filter: NostrFilter,
        val handler: (NostrEvent) -> Unit,
        val relayUrls: List<String>,
    )

    companion object {
        val defaultRelays = listOf(
            "wss://relay.damus.io",
            "wss://relay.primal.net",
            "wss://offchain.pub",
            "wss://nostr21.com",
        )
        private const val reconnectDelayMs = 5_000L
    }
}
