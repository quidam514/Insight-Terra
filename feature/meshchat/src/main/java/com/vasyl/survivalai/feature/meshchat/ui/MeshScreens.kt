package com.vasyl.survivalai.feature.meshchat.ui

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.BluetoothDisabled
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vasyl.survivalai.feature.meshchat.meshChatConversationRoute
import com.vasyl.survivalai.feature.meshchat.transport.MeshTransportAvailability

@Composable
fun MeshChatScreen(
    onOpenNearby: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenConversation: (String) -> Unit,
    viewModel: MeshChatViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var channelInput by remember { mutableStateOf("") }
    var geohashInput by remember { mutableStateOf("") }
    val surfaceTextColor = MaterialTheme.colorScheme.onSurface

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MeshHeaderRow(
            title = "IM (Insight Mesh)",
            onOpenNearby = onOpenNearby,
            onOpenSettings = onOpenSettings,
        )
        MeshAvailabilityBanner(availability = uiState.availability)
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            contentColor = surfaceTextColor,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Open donor-style threads",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = channelInput,
                        onValueChange = { channelInput = it },
                        modifier = Modifier.weight(1f),
                        label = { Text("Channel") },
                        singleLine = true,
                    )
                    Button(
                        onClick = {
                            viewModel.ensureChannelConversation(channelInput) { conversationId ->
                                channelInput = ""
                                onOpenConversation(conversationId)
                            }
                        },
                    ) {
                        Text("Join")
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = geohashInput,
                        onValueChange = { geohashInput = it },
                        modifier = Modifier.weight(1f),
                        label = { Text("Geohash") },
                        singleLine = true,
                    )
                    Button(
                        onClick = {
                            viewModel.ensureLocationConversation(geohashInput) { conversationId ->
                                geohashInput = ""
                                onOpenConversation(conversationId)
                            }
                        },
                    ) {
                        Text("Open")
                    }
                }
            }
        }
        if (uiState.conversations.isEmpty()) {
            MeshEmptyState(
                title = "No conversations yet",
                body = "Scan for nearby devices to start an offline conversation.",
                actionLabel = "Nearby devices",
                onAction = onOpenNearby,
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(uiState.conversations, key = { it.conversationId }) { conversation ->
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        contentColor = surfaceTextColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenConversation(conversation.conversationId) },
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = conversation.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = when (conversation.conversationType) {
                                            "CHANNEL" -> "channel"
                                            "GEOHASH" -> "location"
                                            else -> "direct"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = surfaceTextColor,
                                    )
                                }
                                Text(
                                    text = conversation.transportType ?: if (conversation.isNearby) "BLE live" else "queued",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (conversation.isNearby) Color(0xFF00D4AA) else surfaceTextColor,
                                )
                            }
                            Text(
                                text = conversation.preview ?: "No messages yet",
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NearbyPeersScreen(
    onOpenConversation: (String) -> Unit,
    viewModel: NearbyPeersViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Nearby Devices",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        MeshAvailabilityBanner(availability = uiState.availability)
        if (uiState.peers.isEmpty()) {
            MeshEmptyState(
                title = "No peers detected",
                body = "Keep Bluetooth enabled and scanning to discover other Insight Mesh devices.",
                actionLabel = "Rescan",
                onAction = viewModel::resumeScanning,
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(uiState.peers, key = { it.peerId }) { peer ->
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(text = peer.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = if (peer.isNearby) "BLE nearby" else "Seen recently",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (peer.isNearby) Color(0xFF00D4AA) else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Button(onClick = {
                                viewModel.ensureConversation(peer.peerId, onOpenConversation)
                            }) {
                                Text("Chat")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MeshConversationScreen(
    viewModel: MeshConversationViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var input by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = uiState.title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = when (uiState.conversationType) {
                    "CHANNEL" -> "Channel thread via ${uiState.transportType ?: "HYBRID"}"
                    "GEOHASH" -> "Location thread via ${uiState.transportType ?: "NOSTR"}"
                    else -> if (uiState.peerNearby) "Nearby over BLE" else "Peer currently out of range"
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (uiState.peerNearby || uiState.conversationType != "DIRECT") {
                    Color(0xFF00D4AA)
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
        }
        MeshAvailabilityBanner(availability = uiState.availability)
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(uiState.messages, key = { it.id }) { message ->
                val outgoing = message.direction == "OUTGOING"
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = if (outgoing) Alignment.CenterEnd else Alignment.CenterStart,
                ) {
                    Surface(
                        color = if (outgoing) Color(0xFF103A32) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth(0.86f),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(text = message.body, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                text = message.status.lowercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
        OutlinedTextField(
            value = input,
            onValueChange = { if (it.length <= 2000) input = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Type a message") },
            trailingIcon = {
                IconButton(
                    onClick = {
                        val trimmed = input.trim()
                        if (trimmed.isNotEmpty()) {
                            viewModel.send(trimmed)
                            input = ""
                        }
                    },
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Send")
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(
                onSend = {
                    val trimmed = input.trim()
                    if (trimmed.isNotEmpty()) {
                        viewModel.send(trimmed)
                        input = ""
                    }
                },
            ),
        )
    }
}

@Composable
fun MeshSettingsScreen(
    viewModel: MeshSettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var displayName by remember(uiState.settings.displayName) { mutableStateOf(uiState.settings.displayName) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }
    val availability = uiState.availability

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "Insight Mesh Settings",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        MeshAvailabilityBanner(availability = uiState.availability)
        OutlinedTextField(
            value = displayName,
            onValueChange = { displayName = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Display name") },
            keyboardActions = KeyboardActions(
                onDone = { viewModel.updateDisplayName(displayName.trim()) },
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        )
        MeshSettingToggle(
            label = "Bluetooth scanning",
            checked = uiState.settings.scanningEnabled,
            onCheckedChange = viewModel::setScanningEnabled,
        )
        MeshSettingToggle(
            label = "Discoverable to others",
            checked = uiState.settings.discoverableEnabled,
            onCheckedChange = viewModel::setDiscoverableEnabled,
        )
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Local ID", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(uiState.settings.localPeerId.ifBlank { "Pending" }, style = MaterialTheme.typography.bodyMedium)
            }
        }
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Runtime", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        text = when (availability) {
                            is MeshTransportAvailability.Ready -> "Active${if (uiState.settings.scanningEnabled) " | scanning enabled" else " | scanning paused"}"
                            is MeshTransportAvailability.PermissionRequired -> "Waiting for Bluetooth permission"
                            MeshTransportAvailability.BluetoothDisabled -> "Bluetooth is off"
                            MeshTransportAvailability.Unsupported -> "Bluetooth LE unavailable"
                            is MeshTransportAvailability.Error -> availability.message
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "Nearby peers: ${uiState.nearbyPeerCount}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        Button(onClick = {
            viewModel.updateDisplayName(displayName.trim())
            showClearHistoryDialog = true
        }) {
            Text("Clear mesh history")
        }
    }
    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            title = { Text("Clear mesh history?") },
            text = { Text("This removes local conversations, peers, and queued mesh state from this device.") },
            confirmButton = {
                TextButton(onClick = {
                    showClearHistoryDialog = false
                    viewModel.clearAllData()
                }) {
                    Text("Clear")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun MeshHeaderRow(
    title: String,
    onOpenNearby: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IconButton(onClick = onOpenNearby) {
                Icon(Icons.Outlined.Radar, contentDescription = "Nearby peers")
            }
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Outlined.Settings, contentDescription = "Mesh settings")
            }
        }
    }
}

@Composable
private fun MeshSettingToggle(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label)
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

@Composable
private fun MeshAvailabilityBanner(availability: MeshTransportAvailability) {
    if (availability is MeshTransportAvailability.Ready) {
        return
    }
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { }
    val action: (() -> Unit)? = when (availability) {
        is MeshTransportAvailability.PermissionRequired -> {
            { permissionLauncher.launch(availability.permissions.toTypedArray()) }
        }
        MeshTransportAvailability.BluetoothDisabled -> {
            { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
        else -> null
    }
    Surface(
        color = Color(0x33B86620),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.BluetoothDisabled, contentDescription = null)
                Text(
                    text = when (availability) {
                        is MeshTransportAvailability.PermissionRequired -> "Bluetooth access is required for Insight Mesh."
                        MeshTransportAvailability.BluetoothDisabled -> "Bluetooth is turned off."
                        MeshTransportAvailability.Unsupported -> "Bluetooth LE is not available on this device."
                        is MeshTransportAvailability.Error -> availability.message
                        is MeshTransportAvailability.Ready -> ""
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (action != null) {
                Button(onClick = action) {
                    Text(
                        text = when (availability) {
                            is MeshTransportAvailability.PermissionRequired -> "Grant"
                            MeshTransportAvailability.BluetoothDisabled -> "Enable"
                            else -> "Open"
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun MeshEmptyState(
    title: String,
    body: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(body, style = MaterialTheme.typography.bodyMedium)
            Button(onClick = onAction) {
                Text(actionLabel)
            }
        }
    }
}
