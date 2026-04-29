package com.vasyl.survivalai.feature.meshchat.transport

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import com.google.gson.Gson
import com.vasyl.survivalai.core.data.preferences.AppPreferencesRepository
import com.vasyl.survivalai.feature.meshchat.identity.MeshIdentityManager
import com.vasyl.survivalai.feature.meshchat.protocol.BinaryMeshMessageCodec
import com.vasyl.survivalai.feature.meshchat.protocol.MeshEnvelope
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Base64
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

@Singleton
class DebugLocalMeshTransportManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val identityManager: MeshIdentityManager,
    private val preferencesRepository: AppPreferencesRepository,
) : MeshTransportManager {
    override val availability: StateFlow<MeshTransportAvailability>
        get() = _availability
    override val events: Flow<MeshTransportEvent>
        get() = _events

    val isEnabled: Boolean = shouldEnableDebugLocalTransport(
        isDebuggable = context.isDebuggable(),
        buildSignals = currentBuildSignals(),
    )

    private val _availability = MutableStateFlow<MeshTransportAvailability>(
        if (isEnabled) MeshTransportAvailability.Ready(isScanning = false) else MeshTransportAvailability.Unsupported,
    )
    private val _events = MutableSharedFlow<MeshTransportEvent>(extraBufferCapacity = 128)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client = OkHttpClient.Builder()
        .callTimeout(2, TimeUnit.SECONDS)
        .build()
    private val gson = Gson()
    private val codec = BinaryMeshMessageCodec()
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val seenPeerIds = mutableSetOf<String>()

    private var runtimeActive = false
    private var scanRequested = false
    private var pollJob: Job? = null
    private var lastEventId: Long = 0L

    override suspend fun send(peerId: String, envelope: MeshEnvelope): Result<Unit> = runCatching {
        check(isEnabled) { "Debug local mesh transport is disabled." }
        postJson(
            path = "/send",
            body = DebugSendRequest(
                fromPeerId = identityManager.localPeerId,
                toPeerId = peerId,
                envelopeBase64 = envelope.toBase64(),
            ),
        )
        _events.emit(MeshTransportEvent.AckReceived(messageId = envelope.messageId))
    }

    override suspend fun broadcast(envelope: MeshEnvelope, excludingPeerIds: Set<String>): Result<Unit> = runCatching {
        check(isEnabled) { "Debug local mesh transport is disabled." }
        postJson(
            path = "/broadcast",
            body = DebugBroadcastRequest(
                fromPeerId = identityManager.localPeerId,
                excludingPeerIds = excludingPeerIds + identityManager.localPeerId,
                envelopeBase64 = envelope.toBase64(),
            ),
        )
        _events.emit(MeshTransportEvent.AckReceived(messageId = envelope.messageId))
    }

    override suspend fun publishToInternet(envelope: MeshEnvelope): Result<Unit> =
        Result.failure(IllegalStateException("Debug local mesh transport does not publish to internet relays."))

    override fun startRuntime() {
        if (!isEnabled) return
        runtimeActive = true
        ensurePolling()
    }

    override fun stopRuntime() {
        runtimeActive = false
        scanRequested = false
        pollJob?.cancel()
        pollJob = null
        seenPeerIds.clear()
        _availability.value = if (isEnabled) {
            MeshTransportAvailability.Ready(isScanning = false)
        } else {
            MeshTransportAvailability.Unsupported
        }
    }

    override fun registerThread(conversationType: String, threadKey: String) = Unit

    override fun clearRegisteredThreads() = Unit

    override fun resumeScanning() {
        if (!isEnabled) return
        scanRequested = true
        runtimeActive = true
        ensurePolling()
    }

    override fun pauseScanning() {
        scanRequested = false
        _availability.value = MeshTransportAvailability.Ready(isScanning = false)
    }

    private fun ensurePolling() {
        if (pollJob?.isActive == true) return
        pollJob = scope.launch {
            while (runtimeActive) {
                if (scanRequested) {
                    _availability.value = MeshTransportAvailability.Ready(isScanning = true)
                    runCatching {
                        registerWithBroker()
                        pollBroker()
                    }.onFailure { error ->
                        _availability.value = MeshTransportAvailability.Error(
                            error.message ?: "Debug local mesh broker is unavailable.",
                        )
                    }
                }
                delay(pollIntervalMs)
            }
        }
    }

    private suspend fun registerWithBroker() {
        val prefs = preferencesRepository.observePreferences().first()
        postJson(
            path = "/register",
            body = DebugRegisterRequest(
                peerId = identityManager.localPeerId,
                displayName = prefs.meshDisplayName.ifBlank { identityManager.displayName },
            ),
        )
    }

    private suspend fun pollBroker() {
        val responseText = get(path = "/events?peerId=${identityManager.localPeerId}&since=$lastEventId")
        val response = gson.fromJson(responseText, DebugPollResponse::class.java) ?: DebugPollResponse()
        val previousLastEventId = lastEventId
        response.peers.orEmpty()
            .filter { peer -> peer.peerId != identityManager.localPeerId && !peer.peerId.isNullOrBlank() }
            .forEach { peer ->
                val peerId = checkNotNull(peer.peerId)
                seenPeerIds += peerId
                _events.emit(
                    MeshTransportEvent.PeerObserved(
                        peerId = peerId,
                        transportType = transportScope,
                        displayName = peer.displayName,
                        isNearby = true,
                    ),
                )
            }
        response.events.orEmpty()
            .filter { event -> (event.id ?: 0L) > previousLastEventId }
            .forEach { event ->
                lastEventId = maxOf(lastEventId, event.id ?: 0L)
                when (event.type) {
                    "ENVELOPE" -> emitEnvelope(event)
                }
            }
        lastEventId = maxOf(lastEventId, response.lastEventId ?: 0L)
    }

    private suspend fun emitEnvelope(event: DebugEventDto) {
        val envelopeBytes = event.envelopeBase64?.let { encoded ->
            Base64.getDecoder().decode(encoded)
        } ?: return
        val envelope = codec.decode(envelopeBytes).getOrNull() ?: return
        _events.emit(
            MeshTransportEvent.EnvelopeReceived(
                peerId = event.fromPeerId ?: envelope.senderId,
                transportType = transportScope,
                envelope = envelope,
            ),
        )
    }

    private suspend fun postJson(path: String, body: Any): String = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$brokerBaseUrl$path")
            .post(gson.toJson(body).toRequestBody(jsonMediaType))
            .build()
        client.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "Debug local mesh broker returned HTTP ${response.code}." }
            response.body?.string().orEmpty()
        }
    }

    private suspend fun get(path: String): String = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$brokerBaseUrl$path")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "Debug local mesh broker returned HTTP ${response.code}." }
            response.body?.string().orEmpty()
        }
    }

    private fun MeshEnvelope.toBase64(): String =
        Base64.getEncoder().encodeToString(codec.encode(this))

    private fun Context.isDebuggable(): Boolean =
        (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

    private fun currentBuildSignals(): String = listOf(
        Build.FINGERPRINT,
        Build.MODEL,
        Build.MANUFACTURER,
        Build.BRAND,
        Build.DEVICE,
        Build.PRODUCT,
        Build.HARDWARE,
    ).joinToString("|")

    companion object {
        const val transportScope = "DEBUG_LOCAL"
        private const val brokerBaseUrl = "http://10.0.2.2:8765"
        private const val pollIntervalMs = 1_500L

        internal fun shouldEnableDebugLocalTransport(isDebuggable: Boolean, buildSignals: String): Boolean {
            if (!isDebuggable) return false
            val signals = buildSignals.lowercase()
            return listOf(
            "generic",
            "emulator",
            "sdk_gphone",
            "goldfish",
            "ranchu",
            "aosp",
            ).any(signals::contains)
        }
    }
}

private data class DebugRegisterRequest(
    val peerId: String,
    val displayName: String,
)

private data class DebugSendRequest(
    val fromPeerId: String,
    val toPeerId: String,
    val envelopeBase64: String,
)

private data class DebugBroadcastRequest(
    val fromPeerId: String,
    val excludingPeerIds: Set<String>,
    val envelopeBase64: String,
)

private data class DebugPollResponse(
    val lastEventId: Long? = 0L,
    val peers: List<DebugPeerDto>? = emptyList(),
    val events: List<DebugEventDto>? = emptyList(),
)

private data class DebugPeerDto(
    val peerId: String? = null,
    val displayName: String? = null,
)

private data class DebugEventDto(
    val id: Long? = null,
    val type: String? = null,
    val fromPeerId: String? = null,
    val envelopeBase64: String? = null,
)
