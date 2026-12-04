package com.vasyl.survivalai.feature.meshchat.transport.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothGattServer
import android.bluetooth.BluetoothGattServerCallback
import android.bluetooth.BluetoothGattService
import android.bluetooth.BluetoothManager
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.os.ParcelUuid
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.vasyl.survivalai.core.data.preferences.AppPreferencesRepository
import com.vasyl.survivalai.feature.meshchat.identity.MeshIdentityManager
import com.vasyl.survivalai.feature.meshchat.protocol.BinaryMeshMessageCodec
import com.vasyl.survivalai.feature.meshchat.protocol.MeshEnvelope
import com.vasyl.survivalai.feature.meshchat.protocol.MeshMessageType
import com.vasyl.survivalai.feature.meshchat.transport.MeshTransportAvailability
import com.vasyl.survivalai.feature.meshchat.transport.MeshTransportEvent
import com.vasyl.survivalai.feature.meshchat.transport.MeshTransportManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

@Singleton
class BleMeshTransportManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val identityManager: MeshIdentityManager,
    private val permissionManager: BleMeshPermissionManager,
    private val preferencesRepository: AppPreferencesRepository,
) : MeshTransportManager, DefaultLifecycleObserver {
    override val availability: StateFlow<MeshTransportAvailability>
        get() = _availability
    override val events: Flow<MeshTransportEvent>
        get() = _events

    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val adapter: BluetoothAdapter? = bluetoothManager.adapter
    private val codec = BinaryMeshMessageCodec()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _availability = MutableStateFlow<MeshTransportAvailability>(MeshTransportAvailability.Unsupported)
    private val _events = MutableSharedFlow<MeshTransportEvent>(
        extraBufferCapacity = 32,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    private val advertiser get() = adapter?.bluetoothLeAdvertiser
    private val scanner get() = adapter?.bluetoothLeScanner
    private val peerAddresses = ConcurrentHashMap<String, String>()
    private val peerLastSeenMs = ConcurrentHashMap<String, Long>()
    private val chunkBuffers = ConcurrentHashMap<String, ChunkAssembly>()

    private var gattServer: BluetoothGattServer? = null
    private var ackCharacteristic: BluetoothGattCharacteristic? = null
    @Volatile private var processInForeground = false
    @Volatile private var scanRequested = false
    @Volatile private var scanningEnabled = true
    @Volatile private var discoverableEnabled = true
    @Volatile private var isAdvertising = false
    @Volatile private var isScanning = false
    @Volatile private var scanCycleJob: Job? = null

    init {
        refreshAvailability()
        scope.launch {
            preferencesRepository.observePreferences().collectLatest { prefs ->
                scanningEnabled = prefs.meshScanningEnabled
                discoverableEnabled = prefs.meshDiscoverableEnabled
                applyRuntimeState()
            }
        }
    }

    override fun onStart(owner: LifecycleOwner) {
        processInForeground = true
        applyRuntimeState()
    }

    override fun onStop(owner: LifecycleOwner) {
        processInForeground = false
        stopScanCycle(markPeersUnavailable = true)
        applyRuntimeState()
    }

    override fun onDestroy(owner: LifecycleOwner) {
        processInForeground = false
        scanRequested = false
        stopScanCycle(markPeersUnavailable = true)
        stopAdvertising()
        closeServer()
        scope.cancel()
    }

    override fun startRuntime() {
        processInForeground = true
        applyRuntimeState()
    }

    override fun stopRuntime() {
        processInForeground = false
        scanRequested = false
        stopScanCycle(markPeersUnavailable = true)
        stopAdvertising()
        closeServer()
        refreshAvailability(isScanning = false)
    }

    override fun registerThread(conversationType: String, threadKey: String) = Unit

    override fun clearRegisteredThreads() = Unit

    override fun resumeScanning() {
        scanRequested = true
        applyRuntimeState()
    }

    override fun pauseScanning() {
        scanRequested = false
        stopScanCycle(markPeersUnavailable = true)
        applyRuntimeState()
    }

    @SuppressLint("MissingPermission")
    override suspend fun send(peerId: String, envelope: MeshEnvelope): Result<Unit> = runCatching {
        refreshAvailability()
        check(_availability.value is MeshTransportAvailability.Ready) { "Mesh transport unavailable." }
        val address = peerAddresses[peerId] ?: error("Peer not currently reachable.")
        writeEnvelopeToPeer(address = address, peerId = peerId, envelope = envelope)
    }

    override suspend fun broadcast(
        envelope: MeshEnvelope,
        excludingPeerIds: Set<String>,
    ): Result<Unit> = runCatching {
        refreshAvailability()
        check(_availability.value is MeshTransportAvailability.Ready) { "Mesh transport unavailable." }
        val targets = peerAddresses.filterKeys { it !in excludingPeerIds }
        check(targets.isNotEmpty()) { "No nearby peers available for broadcast." }
        targets.forEach { (peerId, address) ->
            writeEnvelopeToPeer(address = address, peerId = peerId, envelope = envelope)
        }
    }

    override suspend fun publishToInternet(envelope: MeshEnvelope): Result<Unit> =
        Result.failure(IllegalStateException("Internet relay transport unavailable on BLE transport manager."))

    private fun applyRuntimeState() {
        refreshAvailability()
        if (_availability.value !is MeshTransportAvailability.Ready) {
            stopScanCycle(markPeersUnavailable = true)
            stopAdvertising()
            closeServer()
            return
        }
        ensureServerStarted()
        if (processInForeground && discoverableEnabled) {
            ensureAdvertising()
        } else {
            stopAdvertising()
        }
        if (processInForeground && scanRequested && scanningEnabled) {
            ensureScanCycleRunning()
        } else {
            stopScanCycle(markPeersUnavailable = true)
        }
        refreshAvailability(isScanning = isScanning)
    }

    private fun refreshAvailability(isScanning: Boolean = this.isScanning) {
        _availability.value = when {
            !permissionManager.isSupported() -> MeshTransportAvailability.Unsupported
            !permissionManager.hasRequiredPermissions() -> MeshTransportAvailability.PermissionRequired(
                permissions = permissionManager.requiredPermissions(),
            )
            !permissionManager.isBluetoothReady() -> MeshTransportAvailability.BluetoothDisabled
            else -> MeshTransportAvailability.Ready(isScanning = isScanning)
        }
    }

    @SuppressLint("MissingPermission")
    private fun ensureAdvertising() {
        if (isAdvertising || _availability.value !is MeshTransportAvailability.Ready || advertiser == null) return
        val serviceData = BleMeshPeerAdvertisementCodec.encodePeerId(identityManager.localPeerId)
        val data = AdvertiseData.Builder()
            .addServiceUuid(ParcelUuid(BleMeshConstants.serviceUuid))
            .addServiceData(ParcelUuid(BleMeshConstants.serviceUuid), serviceData)
            .setIncludeDeviceName(false)
            .build()
        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_BALANCED)
            .setConnectable(true)
            .setTimeout(0)
            .build()
        advertiser?.startAdvertising(settings, data, advertiseCallback)
        isAdvertising = true
    }

    @SuppressLint("MissingPermission")
    private fun stopAdvertising() {
        if (!isAdvertising) return
        advertiser?.stopAdvertising(advertiseCallback)
        isAdvertising = false
    }

    private fun ensureScanCycleRunning() {
        if (scanCycleJob?.isActive == true) return
        scanCycleJob = scope.launch {
            while (processInForeground && scanRequested && scanningEnabled) {
                startUnderlyingScan()
                delay(scanWindowMs)
                stopUnderlyingScan()
                expireStalePeers()
                delay(scanRestMs)
                expireStalePeers()
            }
            stopUnderlyingScan()
        }
    }

    private fun stopScanCycle(markPeersUnavailable: Boolean) {
        scanCycleJob?.cancel()
        scanCycleJob = null
        stopUnderlyingScan()
        if (markPeersUnavailable) {
            expireAllPeers()
        }
    }

    @SuppressLint("MissingPermission")
    private fun startUnderlyingScan() {
        if (isScanning || scanner == null || _availability.value !is MeshTransportAvailability.Ready) return
        val filters = listOf(
            ScanFilter.Builder()
                .setServiceUuid(ParcelUuid(BleMeshConstants.serviceUuid))
                .build(),
        )
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_BALANCED)
            .build()
        scanner?.startScan(filters, settings, scanCallback)
        isScanning = true
        refreshAvailability(isScanning = true)
    }

    @SuppressLint("MissingPermission")
    private fun stopUnderlyingScan() {
        if (!isScanning) {
            refreshAvailability(isScanning = false)
            return
        }
        runCatching { scanner?.stopScan(scanCallback) }
        isScanning = false
        refreshAvailability(isScanning = false)
    }

    @SuppressLint("MissingPermission")
    private fun ensureServerStarted() {
        if (gattServer != null || _availability.value !is MeshTransportAvailability.Ready) return
        val service = BluetoothGattService(BleMeshConstants.serviceUuid, BluetoothGattService.SERVICE_TYPE_PRIMARY)
        val identity = BluetoothGattCharacteristic(
            BleMeshConstants.identityCharacteristicUuid,
            BluetoothGattCharacteristic.PROPERTY_READ,
            BluetoothGattCharacteristic.PERMISSION_READ,
        )
        val inbound = BluetoothGattCharacteristic(
            BleMeshConstants.inboundCharacteristicUuid,
            BluetoothGattCharacteristic.PROPERTY_WRITE or BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE,
            BluetoothGattCharacteristic.PERMISSION_WRITE,
        )
        ackCharacteristic = BluetoothGattCharacteristic(
            BleMeshConstants.ackCharacteristicUuid,
            BluetoothGattCharacteristic.PROPERTY_NOTIFY,
            BluetoothGattCharacteristic.PERMISSION_READ,
        ).apply {
            addDescriptor(
                BluetoothGattDescriptor(
                    cccdUuid,
                    BluetoothGattDescriptor.PERMISSION_READ or BluetoothGattDescriptor.PERMISSION_WRITE,
                ),
            )
        }
        service.addCharacteristic(identity)
        service.addCharacteristic(inbound)
        service.addCharacteristic(checkNotNull(ackCharacteristic))
        gattServer = bluetoothManager.openGattServer(context, gattServerCallback)?.apply {
            addService(service)
        }
    }

    @SuppressLint("MissingPermission")
    private fun closeServer() {
        gattServer?.close()
        gattServer = null
        ackCharacteristic = null
        chunkBuffers.clear()
    }

    @SuppressLint("MissingPermission")
    private suspend fun writeEnvelopeToPeer(
        address: String,
        peerId: String,
        envelope: MeshEnvelope,
    ) {
        val device = adapter?.getRemoteDevice(address) ?: error("Peer address is not reachable.")
        val payload = codec.encode(envelope)
        val chunks = payload.asChunkPayloads(messageId = envelope.messageId)
        val completion = CompletableDeferred<Unit>()
        val gatt = device.connectGatt(context, false, object : BluetoothGattCallback() {
            private var inbound: BluetoothGattCharacteristic? = null
            private var nextChunkIndex = 0
            private var ackAvailable = false
            private var finished = false

            private fun fail(gatt: BluetoothGatt, message: String) {
                if (finished) return
                finished = true
                completion.completeExceptionally(IllegalStateException(message))
                runCatching { gatt.disconnect() }
                runCatching { gatt.close() }
            }

            private fun complete(gatt: BluetoothGatt) {
                if (finished) return
                finished = true
                completion.complete(Unit)
                runCatching { gatt.disconnect() }
                runCatching { gatt.close() }
            }

            override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    fail(gatt, "GATT connection failed with status $status.")
                    return
                }
                if (newState == BluetoothGatt.STATE_CONNECTED) {
                    if (!gatt.requestMtu(185)) {
                        gatt.discoverServices()
                    }
                } else if (newState == BluetoothGatt.STATE_DISCONNECTED) {
                    if (!finished && !completion.isCompleted) {
                        completion.completeExceptionally(IllegalStateException("GATT disconnected before send completed."))
                    }
                    gatt.close()
                }
            }

            override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    fail(gatt, "MTU negotiation failed with status $status.")
                    return
                }
                gatt.discoverServices()
            }

            override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    fail(gatt, "Service discovery failed with status $status.")
                    return
                }
                val service = gatt.getService(BleMeshConstants.serviceUuid)
                    ?: return fail(gatt, "Mesh service not found.")
                inbound = service.getCharacteristic(BleMeshConstants.inboundCharacteristicUuid)
                    ?: return fail(gatt, "Mesh inbound characteristic not found.")
                val ack = service.getCharacteristic(BleMeshConstants.ackCharacteristicUuid)
                if (ack != null) {
                    ackAvailable = true
                    gatt.setCharacteristicNotification(ack, true)
                    val descriptor = ack.getDescriptor(cccdUuid)
                    if (descriptor != null) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            val result = gatt.writeDescriptor(descriptor, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
                            if (result != bluetoothStatusSuccess) {
                                fail(gatt, "ACK descriptor write was rejected with status $result.")
                            }
                        } else {
                            if (!writeCccDescriptorLegacy(gatt, descriptor)) {
                                fail(gatt, "ACK descriptor write was rejected.")
                            }
                        }
                    } else {
                        writeNextChunk(gatt)
                    }
                } else {
                    writeNextChunk(gatt)
                }
            }

            override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    fail(gatt, "ACK descriptor write failed with status $status.")
                    return
                }
                writeNextChunk(gatt)
            }

            override fun onCharacteristicWrite(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, status: Int) {
                if (characteristic.uuid != BleMeshConstants.inboundCharacteristicUuid) return
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    fail(gatt, "Mesh chunk write failed with status $status.")
                    return
                }
                writeNextChunk(gatt)
            }

            override fun onCharacteristicChanged(
                gatt: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic,
                value: ByteArray,
            ) {
                if (characteristic.uuid != BleMeshConstants.ackCharacteristicUuid) return
                val ackEnvelope = codec.decode(value).getOrNull() ?: return
                if (ackEnvelope.type == MeshMessageType.Ack) {
                    _events.tryEmit(MeshTransportEvent.AckReceived(messageId = ackEnvelope.messageId))
                    complete(gatt)
                } else {
                    _events.tryEmit(
                        MeshTransportEvent.EnvelopeReceived(
                            peerId = peerId,
                            transportType = "BLE",
                            envelope = ackEnvelope,
                        ),
                    )
                }
            }

            @Suppress("DEPRECATION")
            override fun onCharacteristicChanged(
                gatt: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic,
            ) {
                onCharacteristicChanged(gatt, characteristic, characteristic.value ?: ByteArray(0))
            }

            private fun writeNextChunk(gatt: BluetoothGatt) {
                val characteristic = inbound ?: return fail(gatt, "Mesh inbound characteristic missing.")
                if (nextChunkIndex >= chunks.size) {
                    if (!ackAvailable) complete(gatt)
                    return
                }
                val chunk = chunks[nextChunkIndex]
                nextChunkIndex += 1
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val result = gatt.writeCharacteristic(
                        characteristic,
                        chunk,
                        BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT,
                    )
                    if (result != bluetoothStatusSuccess) {
                        fail(gatt, "Mesh chunk write was rejected with status $result.")
                    }
                } else if (!writeCharacteristicLegacy(gatt, characteristic, chunk)) {
                    fail(gatt, "Mesh chunk write was rejected.")
                }
            }
        })
        try {
            withTimeout(BleMeshConstants.gattOperationTimeoutMs) {
                completion.await()
            }
        } finally {
            if (!completion.isCompleted) {
                runCatching { gatt.disconnect() }
                runCatching { gatt.close() }
            }
        }
    }

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    private fun writeCccDescriptorLegacy(
        gatt: BluetoothGatt,
        descriptor: BluetoothGattDescriptor,
    ): Boolean {
        descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
        return gatt.writeDescriptor(descriptor)
    }

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    private fun writeCharacteristicLegacy(
        gatt: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic,
        payload: ByteArray,
    ): Boolean {
        characteristic.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        characteristic.value = payload
        return gatt.writeCharacteristic(characteristic)
    }

    private fun expireAllPeers() {
        if (peerLastSeenMs.isEmpty()) return
        val lostPeerIds = peerLastSeenMs.keys.toList()
        peerLastSeenMs.clear()
        peerAddresses.keys.removeAll(lostPeerIds.toSet())
        lostPeerIds.forEach { peerId ->
            _events.tryEmit(MeshTransportEvent.PeerLost(peerId = peerId))
        }
    }

    private fun expireStalePeers(nowMs: Long = System.currentTimeMillis()) {
        val lostPeerIds = peerLastSeenMs.entries
            .filter { (_, lastSeenAtMs) -> nowMs - lastSeenAtMs >= peerExpiryMs }
            .map(Map.Entry<String, Long>::key)
        if (lostPeerIds.isEmpty()) return
        lostPeerIds.forEach { peerId ->
            peerLastSeenMs.remove(peerId)
            peerAddresses.remove(peerId)
            _events.tryEmit(MeshTransportEvent.PeerLost(peerId = peerId))
        }
    }

    private fun ByteArray.asChunkPayloads(messageId: String): List<ByteArray> {
        require(size <= BleMeshConstants.maxEnvelopeBytes) { "Mesh envelope exceeds BLE payload limit." }
        val keyBytes = MessageDigest.getInstance("SHA-256")
            .digest(messageId.encodeToByteArray())
            .copyOf(chunkMessageKeyBytes)
        val payloadCapacity = BleMeshConstants.maxChunkPayloadBytes - chunkHeaderBytes
        val totalChunks = ((size + payloadCapacity - 1) / payloadCapacity).coerceAtLeast(1)
        require(totalChunks <= BleMeshConstants.maxChunkCount) { "Mesh envelope requires too many BLE chunks." }
        return List(totalChunks) { index ->
            val startIndex = index * payloadCapacity
            val endIndex = minOf(startIndex + payloadCapacity, size)
            val chunk = copyOfRange(startIndex, endIndex)
            ByteBuffer.allocate(chunk.size + chunkHeaderBytes).apply {
                put(index.toByte())
                put(totalChunks.toByte())
                put(keyBytes)
                put(chunk)
            }.array()
        }
    }

    private fun String.toChunkBufferKey(messageKey: ByteArray): String =
        "$this:${messageKey.joinToString(separator = "") { byte -> "%02x".format(byte) }}"

    private val advertiseCallback = object : AdvertiseCallback() {
        override fun onStartFailure(errorCode: Int) {
            isAdvertising = false
            _availability.value = MeshTransportAvailability.Ready(isScanning = isScanning)
        }
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val serviceData = result.scanRecord
                ?.getServiceData(ParcelUuid(BleMeshConstants.serviceUuid))
                ?: return
            val peerId = BleMeshPeerAdvertisementCodec.decodePeerId(serviceData)
            if (peerId == identityManager.localPeerId) return
            val now = System.currentTimeMillis()
            peerAddresses[peerId] = result.device.address
            peerLastSeenMs[peerId] = now
            _events.tryEmit(
                MeshTransportEvent.PeerObserved(
                    peerId = peerId,
                    transportType = "BLE",
                    rssi = result.rssi,
                ),
            )
        }

        override fun onScanFailed(errorCode: Int) {
            isScanning = false
            _availability.value = MeshTransportAvailability.Error("BLE scan failed with code $errorCode.")
        }
    }

    @SuppressLint("MissingPermission")
    private val gattServerCallback = object : BluetoothGattServerCallback() {
        override fun onCharacteristicReadRequest(
            device: BluetoothDevice,
            requestId: Int,
            offset: Int,
            characteristic: BluetoothGattCharacteristic,
        ) {
            if (characteristic.uuid == BleMeshConstants.identityCharacteristicUuid) {
                val value = "${identityManager.localPeerId}|${identityManager.displayName}".encodeToByteArray()
                gattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, offset, value)
            } else {
                gattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_FAILURE, offset, null)
            }
        }

        override fun onCharacteristicWriteRequest(
            device: BluetoothDevice,
            requestId: Int,
            characteristic: BluetoothGattCharacteristic,
            preparedWrite: Boolean,
            responseNeeded: Boolean,
            offset: Int,
            value: ByteArray,
        ) {
            if (characteristic.uuid != BleMeshConstants.inboundCharacteristicUuid || value.size < chunkHeaderBytes) {
                if (responseNeeded) {
                    gattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_FAILURE, offset, null)
                }
                return
            }
            expireChunkBuffers()
            val buffer = ByteBuffer.wrap(value)
            val chunkIndex = buffer.get().toInt() and 0xFF
            val totalChunks = buffer.get().toInt() and 0xFF
            if (totalChunks !in 1..BleMeshConstants.maxChunkCount || chunkIndex >= totalChunks) {
                if (responseNeeded) {
                    gattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_FAILURE, offset, null)
                }
                return
            }
            val messageKey = ByteArray(chunkMessageKeyBytes).also(buffer::get)
            val payload = ByteArray(buffer.remaining()).also(buffer::get)
            val key = device.address.toChunkBufferKey(messageKey)
            if (chunkBuffers.size >= BleMeshConstants.maxActiveReassemblies && !chunkBuffers.containsKey(key)) {
                chunkBuffers.entries.minByOrNull { it.value.firstSeenAtMs }?.key?.let(chunkBuffers::remove)
            }
            val assembly = chunkBuffers.getOrPut(key) {
                ChunkAssembly(
                    totalChunks = totalChunks,
                    firstSeenAtMs = System.currentTimeMillis(),
                )
            }
            if (assembly.totalChunks != totalChunks) {
                chunkBuffers.remove(key)
                if (responseNeeded) {
                    gattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_FAILURE, offset, null)
                }
                return
            }
            val previous = assembly.chunks.put(chunkIndex, payload)
            assembly.receivedBytes += payload.size - (previous?.size ?: 0)
            if (assembly.receivedBytes > BleMeshConstants.maxEnvelopeBytes) {
                chunkBuffers.remove(key)
                if (responseNeeded) {
                    gattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_FAILURE, offset, null)
                }
                return
            }
            if (responseNeeded) {
                gattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, offset, null)
            }
            if (assembly.chunks.size != totalChunks) return
            val orderedChunks = (0 until totalChunks).map { index ->
                assembly.chunks[index] ?: return
            }
            val messageBytes = ByteArray(orderedChunks.sumOf(ByteArray::size))
            var destinationOffset = 0
            orderedChunks.forEach { chunk ->
                chunk.copyInto(messageBytes, destinationOffset = destinationOffset)
                destinationOffset += chunk.size
            }
            chunkBuffers.remove(key)
            val envelope = codec.decode(messageBytes).getOrNull() ?: return
            _events.tryEmit(
                MeshTransportEvent.EnvelopeReceived(
                    peerId = envelope.senderId,
                    transportType = "BLE",
                    envelope = envelope,
                ),
            )
            if (envelope.type != MeshMessageType.Ack) {
                notifyAck(device = device, messageId = envelope.messageId, conversationId = envelope.conversationId)
            }
        }

        override fun onDescriptorWriteRequest(
            device: BluetoothDevice,
            requestId: Int,
            descriptor: BluetoothGattDescriptor,
            preparedWrite: Boolean,
            responseNeeded: Boolean,
            offset: Int,
            value: ByteArray,
        ) {
            val status = if (descriptor.uuid == cccdUuid) BluetoothGatt.GATT_SUCCESS else BluetoothGatt.GATT_FAILURE
            if (responseNeeded) {
                gattServer?.sendResponse(device, requestId, status, offset, null)
            }
        }
    }

    private fun expireChunkBuffers(nowMs: Long = System.currentTimeMillis()) {
        val expiredKeys = chunkBuffers.entries
            .filter { (_, assembly) -> nowMs - assembly.firstSeenAtMs >= BleMeshConstants.reassemblyTimeoutMs }
            .map(Map.Entry<String, ChunkAssembly>::key)
        expiredKeys.forEach(chunkBuffers::remove)
    }

    @SuppressLint("MissingPermission")
    private fun notifyAck(
        device: BluetoothDevice,
        messageId: String,
        conversationId: String,
    ) {
        val ack = MeshEnvelope(
            messageId = messageId,
            senderId = identityManager.localPeerId,
            recipientId = null,
            conversationId = conversationId,
            timestampMs = System.currentTimeMillis(),
            type = MeshMessageType.Ack,
            payloadBytes = ByteArray(0),
        )
        val bytes = codec.encode(ack)
        ackCharacteristic?.let { characteristic ->
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                gattServer?.notifyCharacteristicChanged(device, characteristic, false, bytes)
            } else {
                @Suppress("DEPRECATION")
                characteristic.value = bytes
                @Suppress("DEPRECATION")
                gattServer?.notifyCharacteristicChanged(device, characteristic, false)
            }
        }
    }

    private companion object {
        const val scanWindowMs = 10_000L
        const val scanRestMs = 30_000L
        const val peerExpiryMs = 45_000L
        const val chunkHeaderBytes = 10
        const val chunkMessageKeyBytes = 8
        const val bluetoothStatusSuccess = 0
        val cccdUuid: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    }

    private data class ChunkAssembly(
        val totalChunks: Int,
        val firstSeenAtMs: Long,
        val chunks: MutableMap<Int, ByteArray> = mutableMapOf(),
        var receivedBytes: Int = 0,
    )
}
