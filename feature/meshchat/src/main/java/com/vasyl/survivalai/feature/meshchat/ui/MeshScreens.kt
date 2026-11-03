package com.vasyl.survivalai.feature.meshchat.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vasyl.survivalai.core.data.preferences.maxMeshUsernameLength
import com.vasyl.survivalai.core.ui.components.AppBadge
import com.vasyl.survivalai.core.ui.components.AppBadgeTone
import com.vasyl.survivalai.core.ui.components.AppBanner
import com.vasyl.survivalai.core.ui.components.AppButton
import com.vasyl.survivalai.core.ui.components.AppButtonStyle
import com.vasyl.survivalai.core.ui.components.AppContentColumn
import com.vasyl.survivalai.core.ui.components.AppEmptyState
import com.vasyl.survivalai.core.ui.components.AppRow
import com.vasyl.survivalai.core.ui.components.AppSection
import com.vasyl.survivalai.core.ui.components.AppSwitchRow
import com.vasyl.survivalai.core.ui.components.inputs.AppTextField
import com.vasyl.survivalai.core.ui.theme.AppAccent
import com.vasyl.survivalai.core.ui.theme.AppBackground
import com.vasyl.survivalai.core.ui.theme.AppBorder
import com.vasyl.survivalai.core.ui.theme.AppMonoFamily
import com.vasyl.survivalai.core.ui.theme.AppRaised
import com.vasyl.survivalai.core.ui.theme.AppSurface
import com.vasyl.survivalai.core.ui.theme.AppText
import com.vasyl.survivalai.core.ui.theme.AppTextSecondary
import com.vasyl.survivalai.core.ui.theme.AppWarning
import com.vasyl.survivalai.feature.meshchat.data.MeshContactSummary
import com.vasyl.survivalai.feature.meshchat.data.MeshConversationSummary
import com.vasyl.survivalai.feature.meshchat.data.MeshPeerSummary
import com.vasyl.survivalai.feature.meshchat.transport.MeshForegroundServiceStarter
import com.vasyl.survivalai.feature.meshchat.transport.MeshTransportAvailability

@SuppressLint("InlinedApi")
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
    var selectedSection by remember { mutableStateOf("Conversations") }
    var usernameInput by remember { mutableStateOf("") }
    var showQrDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    LaunchedEffect(uiState.availability) {
        if (uiState.availability is MeshTransportAvailability.Ready) {
            MeshForegroundServiceStarter.startIfAllowed(context)
        }
    }
    var notificationPermissionGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED,
        )
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notificationPermissionGranted = granted
    }
    val scanLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
        val payload = bitmap?.let(::decodeQrBitmap).orEmpty()
        viewModel.addContactFromQr(payload)
    }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            scanLauncher.launch(null)
        } else {
            viewModel.reportCameraPermissionDenied()
        }
    }

    val peerCount = uiState.nearbyPeers.count(MeshPeerSummary::isNearby)
    val contactCount = uiState.contacts.count { !it.isPending }
    val onScanQr = {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            scanLauncher.launch(null)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }
    val onShowQr = {
        viewModel.refreshQrPayload()
        showQrDialog = true
    }

    AppContentColumn(modifier = Modifier.background(AppBackground)) {
        item {
            MeshHeaderRow(onOpenNearby = onOpenNearby, onOpenSettings = onOpenSettings)
        }
        item {
            MeshConnectionStatusLine(
                availability = uiState.availability,
                peerCount = peerCount,
                contactCount = contactCount,
            )
        }
        if (!notificationPermissionGranted) {
            item {
                AppBanner(
                    text = "Enable notifications to receive Insight Mesh messages while the app is in the background.",
                    tone = AppBadgeTone.Warning,
                    actionLabel = "Enable",
                    onAction = { notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                listOf("Conversations", "Contacts").forEach { section ->
                    MeshTab(
                        label = section,
                        selected = selectedSection == section,
                        onClick = { selectedSection = section },
                    )
                }
            }
        }
        item {
            AppSection(title = "Join a channel") {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        AppTextField(
                            value = channelInput,
                            onValueChange = { channelInput = it },
                            label = "Channel",
                            placeholder = "Channel name or #tag",
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        AppButton(
                            text = "Join",
                            modifier = Modifier.widthIn(min = 88.dp),
                            onClick = {
                                viewModel.ensureChannelConversation(channelInput) { conversationId ->
                                    channelInput = ""
                                    onOpenConversation(conversationId)
                                }
                            },
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        AppTextField(
                            value = geohashInput,
                            onValueChange = { geohashInput = it },
                            label = "Location",
                            placeholder = "Geohash (e.g. dpz84)",
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        AppButton(
                            text = "Open",
                            modifier = Modifier.widthIn(min = 88.dp),
                            onClick = {
                                viewModel.ensureLocationConversation(geohashInput) { conversationId ->
                                    geohashInput = ""
                                    onOpenConversation(conversationId)
                                }
                            },
                        )
                    }
                }
            }
        }
        uiState.message?.let { message ->
            item {
                AppBanner(
                    text = message,
                    tone = AppBadgeTone.Neutral,
                    actionLabel = "Dismiss",
                    onAction = viewModel::dismissMessage,
                )
            }
        }
        if (selectedSection == "Contacts") {
            meshContactsSection(
                contacts = uiState.contacts,
                nearbyPeers = uiState.nearbyPeers,
                usernameInput = usernameInput,
                onUsernameInputChange = { usernameInput = it },
                onAddUsername = {
                    viewModel.addContactByUsername(usernameInput)
                    usernameInput = ""
                },
                onAddPeer = viewModel::addContactFromPeer,
                onShowQr = onShowQr,
                onScanQr = onScanQr,
                onOpenContact = { peerId -> viewModel.ensureConversation(peerId, onOpenConversation) },
            )
        } else if (uiState.conversations.isEmpty()) {
            item {
                AppEmptyState(
                    message = "No conversations yet. Scan for nearby devices to start an offline conversation.",
                    actionLabel = "Nearby devices",
                    onAction = onOpenNearby,
                )
            }
        } else {
            item {
                AppSection {
                    uiState.conversations.forEach { conversation ->
                        MeshThreadRow(
                            conversation = conversation,
                            onClick = { onOpenConversation(conversation.conversationId) },
                        )
                    }
                }
            }
        }
    }
    if (showQrDialog) {
        val qrBitmap = remember(uiState.localQrPayload) {
            uiState.localQrPayload.takeIf(String::isNotBlank)?.let { generateQrBitmap(it, 720) }
        }
        AlertDialog(
            onDismissRequest = { showQrDialog = false },
            title = { Text("Insight Mesh QR") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (qrBitmap != null) {
                        Image(bitmap = qrBitmap.asImageBitmap(), contentDescription = "Insight Mesh contact QR", modifier = Modifier.size(240.dp))
                    }
                    Text(
                        "Scan this code from another device to add your username and mesh identity.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppTextSecondary,
                    )
                }
            },
            confirmButton = { TextButton(onClick = { showQrDialog = false }) { Text("Close") } },
        )
    }
}

/** Underlined text tab, at least 48dp tall. */
@Composable
private fun MeshTab(label: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(IntrinsicSize.Max)
            .heightIn(min = 48.dp)
            .semantics { this.selected = selected }
            .clickable(role = Role.Tab, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = if (selected) AppText else AppTextSecondary,
            modifier = Modifier.padding(vertical = 8.dp),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(if (selected) AppAccent else Color.Transparent),
        )
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.meshContactsSection(
    contacts: List<MeshContactSummary>,
    nearbyPeers: List<MeshPeerSummary>,
    usernameInput: String,
    onUsernameInputChange: (String) -> Unit,
    onAddUsername: () -> Unit,
    onAddPeer: (String) -> Unit,
    onShowQr: () -> Unit,
    onScanQr: () -> Unit,
    onOpenContact: (String) -> Unit,
) {
    item {
        AppSection(title = "Contact exchange") {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    AppButton(text = "Generate QR", onClick = onShowQr, style = AppButtonStyle.Secondary, modifier = Modifier.weight(1f))
                    AppButton(text = "Scan QR", onClick = onScanQr, style = AppButtonStyle.Secondary, modifier = Modifier.weight(1f))
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    AppTextField(
                        value = usernameInput,
                        onValueChange = onUsernameInputChange,
                        label = "Username",
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    AppButton(text = "Add", onClick = onAddUsername)
                }
            }
        }
    }
    if (contacts.isEmpty()) {
        item {
            AppEmptyState(
                message = "No contacts saved. Add nearby peers, enter a username, or exchange QR codes.",
                actionLabel = "Generate QR",
                onAction = onShowQr,
            )
        }
    } else {
        item {
            AppSection(title = "Contacts") {
                contacts.forEach { contact ->
                    MeshContactRow(contact = contact, onOpenContact = { onOpenContact(contact.peerId) })
                }
            }
        }
    }
    val inReach = nearbyPeers.filterNot { peer -> contacts.any { it.peerId == peer.peerId } }
    item {
        AppSection(title = "In reach") {
            if (inReach.isEmpty()) {
                Text(
                    text = "No new devices nearby.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppTextSecondary,
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                inReach.forEach { peer ->
                    AppRow(
                        title = peer.title,
                        summary = "${peer.signalQuality} · ${peer.peerId.takeLast(8)}",
                        trailing = { AppButton(text = "Add", onClick = { onAddPeer(peer.peerId) }, style = AppButtonStyle.Secondary) },
                    )
                }
            }
        }
    }
}

@Composable
private fun MeshContactRow(contact: MeshContactSummary, onOpenContact: () -> Unit) {
    val color = remember(contact.color) { runCatching { Color(android.graphics.Color.parseColor(contact.color)) }.getOrDefault(AppTextSecondary) }
    AppRow(
        title = contact.displayLabel,
        summary = contactStatusChips(contact).joinToString(" · ", transform = MeshStatusChipModel::label) +
            "\nID ${contact.peerId.takeLast(12)}",
        trailing = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(12.dp).background(color, CircleShape))
                if (contact.isPending) {
                    AppBadge(text = "Pending")
                } else {
                    AppButton(text = "Chat", onClick = onOpenContact, style = AppButtonStyle.Text)
                }
            }
        },
    )
}

@Composable
private fun MeshConnectionStatusLine(
    availability: MeshTransportAvailability,
    peerCount: Int,
    contactCount: Int,
) {
    val state = if (availability is MeshTransportAvailability.Ready) "Ready" else "Off"
    Text(
        text = "$state · $peerCount nearby · $contactCount contacts",
        style = MaterialTheme.typography.bodyMedium,
        color = AppTextSecondary,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun MeshThreadRow(conversation: MeshConversationSummary, onClick: () -> Unit) {
    val typeLabel = when (conversation.conversationType) {
        "CHANNEL" -> "Channel"
        "GEOHASH" -> "Location"
        else -> "Direct"
    }
    val transport = friendlyTransportLabel(conversation.transportType ?: if (conversation.isNearby) "BLE" else "NOSTR")
    AppRow(
        title = conversation.title,
        summary = conversation.preview ?: "$typeLabel · No messages yet",
        onClick = onClick,
        trailing = { AppBadge(text = transport) },
    )
}

@Composable
fun NearbyPeersScreen(
    onOpenConversation: (String) -> Unit,
    viewModel: NearbyPeersViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    AppContentColumn(modifier = Modifier.background(AppBackground)) {
        item { MeshScreenHeading("Nearby Devices") }
        item {
            MeshAvailabilityBanner(
                availability = uiState.availability,
                onPermissionResult = viewModel::resumeScanning,
            )
        }
        if (uiState.peers.isEmpty()) {
            item {
                AppEmptyState(
                    message = "No peers detected. Keep Bluetooth enabled and scanning to discover other Insight Mesh devices.",
                    actionLabel = "Rescan",
                    onAction = viewModel::resumeScanning,
                )
            }
        } else {
            item {
                AppSection {
                    uiState.peers.forEach { peer ->
                        AppRow(
                            title = peer.title,
                            summary = if (peer.isNearby) "In reach" else "Seen recently",
                            trailing = {
                                AppButton(
                                    text = "Chat",
                                    onClick = { viewModel.ensureConversation(peer.peerId, onOpenConversation) },
                                    style = AppButtonStyle.Secondary,
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MeshScreenHeading(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        color = AppText,
        modifier = Modifier
            .padding(horizontal = 4.dp)
            .semantics { heading() },
    )
}

@Composable
fun MeshConversationScreen(
    viewModel: MeshConversationViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var input by remember { mutableStateOf("") }

    DisposableEffect(viewModel) {
        viewModel.setVisible(true)
        onDispose { viewModel.setVisible(false) }
    }

    fun sendInput() {
        val trimmed = input.trim()
        if (trimmed.isNotEmpty()) {
            viewModel.send(trimmed)
            input = ""
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppBackground),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = uiState.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = AppText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = when (uiState.conversationType) {
                        "CHANNEL" -> "Channel · ${friendlyTransportLabel(uiState.transportType ?: "HYBRID")}"
                        "GEOHASH" -> "Location · ${friendlyTransportLabel(uiState.transportType ?: "NOSTR")}"
                        else -> if (uiState.peerNearby) "In reach" else "Not nearby"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppTextSecondary,
                )
            }
            MeshConnectionStatusLine(
                availability = uiState.availability,
                peerCount = if (uiState.peerNearby) 1 else 0,
                contactCount = uiState.contactCount,
            )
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
                        Column(
                            modifier = Modifier
                                .fillMaxWidth(0.85f)
                                .background(if (outgoing) AppRaised else AppSurface, RoundedCornerShape(12.dp))
                                .border(1.dp, AppBorder, RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (!outgoing) {
                                Text(uiState.title, style = MaterialTheme.typography.labelMedium, color = AppAccent)
                            }
                            Text(text = message.body, style = MaterialTheme.typography.bodyLarge, color = AppText)
                            Text(
                                text = buildList {
                                    add(message.status.lowercase())
                                    message.transportType?.let { add(friendlyTransportLabel(it).lowercase()) }
                                    if (message.isRelayed || message.hopCount > 0) add("${message.hopCount} hops")
                                    if (message.retryCount > 0) add("retry ${message.retryCount}")
                                    message.errorMessage?.takeIf(String::isNotBlank)?.let { add("error") }
                                }.joinToString(" · "),
                                style = MaterialTheme.typography.labelMedium,
                                color = AppTextSecondary,
                            )
                            message.errorMessage?.takeIf(String::isNotBlank)?.let { error ->
                                Text(text = error, style = MaterialTheme.typography.labelMedium, color = AppWarning)
                            }
                        }
                    }
                }
            }
            AppTextField(
                value = input,
                onValueChange = { if (it.length <= 2000) input = it },
                label = "Message",
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { sendInput() }),
                trailingIcon = {
                    IconButton(onClick = ::sendInput) {
                        Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Send", tint = AppAccent)
                    }
                },
            )
        }
    }
}

@Composable
fun MeshSettingsScreen(
    viewModel: MeshSettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var displayName by remember(uiState.settings.displayName) { mutableStateOf(uiState.settings.displayName) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }
    var pendingLocationToggle by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val availability = uiState.availability
    fun saveDisplayName() {
        val sanitized = sanitizeMeshDisplayNameInput(displayName).trim()
        if (sanitized.isNotEmpty()) {
            displayName = sanitized
            viewModel.updateDisplayName(sanitized)
        }
    }
    LaunchedEffect(availability) {
        if (availability is MeshTransportAvailability.Ready) {
            MeshForegroundServiceStarter.startIfAllowed(context)
        }
    }
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        if (grants.values.any { it }) {
            when (pendingLocationToggle) {
                "location" -> viewModel.setLocationSharingEnabled(true)
                "path" -> viewModel.setPathTrackingEnabled(true)
            }
        }
        pendingLocationToggle = null
    }
    fun enableLocationBackedSetting(setting: String, enable: () -> Unit) {
        if (hasAnyLocationPermission(context)) {
            enable()
        } else {
            pendingLocationToggle = setting
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
    }

    AppContentColumn(modifier = Modifier.background(AppBackground)) {
        item { MeshScreenHeading("Insight Mesh Settings") }
        item {
            MeshAvailabilityBanner(
                availability = uiState.availability,
                onPermissionResult = viewModel::resumeScanning,
            )
        }
        item {
            AppSection(title = "Profile") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    AppTextField(
                        value = displayName,
                        onValueChange = { displayName = sanitizeMeshDisplayNameInput(it) },
                        label = "Display name",
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { saveDisplayName() }),
                    )
                    AppButton(
                        text = "Save",
                        onClick = { saveDisplayName() },
                        enabled = displayName.trim().isNotEmpty(),
                    )
                }
            }
        }
        item {
            AppSection(title = "Connectivity") {
                AppSwitchRow(
                    title = "Bluetooth scanning",
                    summary = null,
                    checked = uiState.settings.scanningEnabled,
                    onCheckedChange = viewModel::setScanningEnabled,
                )
                AppSwitchRow(
                    title = "Discoverable to others",
                    summary = null,
                    checked = uiState.settings.discoverableEnabled,
                    onCheckedChange = viewModel::setDiscoverableEnabled,
                )
                AppSwitchRow(
                    title = "Location sharing with contacts",
                    summary = null,
                    checked = uiState.settings.locationSharingEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled) {
                            enableLocationBackedSetting("location") { viewModel.setLocationSharingEnabled(true) }
                        } else {
                            viewModel.setLocationSharingEnabled(false)
                        }
                    },
                )
                AppSwitchRow(
                    title = "Path tracking",
                    summary = null,
                    checked = uiState.settings.pathTrackingEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled) {
                            enableLocationBackedSetting("path") { viewModel.setPathTrackingEnabled(true) }
                        } else {
                            viewModel.setPathTrackingEnabled(false)
                        }
                    },
                )
            }
        }
        item {
            AppSection(title = "Device") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text("Local ID", style = MaterialTheme.typography.bodyLarge, color = AppText)
                    Text(
                        text = uiState.settings.localPeerId.ifBlank { "Pending" },
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = AppMonoFamily),
                        color = AppTextSecondary,
                    )
                }
                AppRow(
                    title = "Runtime",
                    summary = when (availability) {
                        is MeshTransportAvailability.Ready -> "Active${if (uiState.settings.scanningEnabled) " · scanning enabled" else " · scanning paused"}"
                        is MeshTransportAvailability.PermissionRequired -> "Waiting for Bluetooth permission"
                        MeshTransportAvailability.BluetoothDisabled -> "Bluetooth is off"
                        MeshTransportAvailability.Unsupported -> "Bluetooth LE unavailable"
                        is MeshTransportAvailability.Error -> availability.message
                    } + "\nNearby peers: ${uiState.nearbyPeerCount}",
                )
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppButton(
                    text = "Reset current path",
                    onClick = viewModel::resetCurrentPath,
                    style = AppButtonStyle.Secondary,
                    modifier = Modifier.fillMaxWidth(),
                )
                AppButton(
                    text = "Clear mesh history",
                    onClick = { showClearHistoryDialog = true },
                    style = AppButtonStyle.Destructive,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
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

/** The shell top bar already shows the screen title, so this row only carries the two actions. */
@Composable
private fun MeshHeaderRow(
    onOpenNearby: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onOpenNearby) {
            Icon(Icons.Outlined.Radar, contentDescription = "Nearby peers", tint = AppAccent)
        }
        IconButton(onClick = onOpenSettings) {
            Icon(Icons.Outlined.Settings, contentDescription = "Mesh settings", tint = AppTextSecondary)
        }
    }
}

@Composable
private fun MeshAvailabilityBanner(
    availability: MeshTransportAvailability,
    onPermissionResult: () -> Unit,
) {
    if (availability is MeshTransportAvailability.Ready) {
        return
    }
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        MeshForegroundServiceStarter.startIfAllowed(context)
        onPermissionResult()
    }
    val action: (() -> Unit)? = when (availability) {
        is MeshTransportAvailability.PermissionRequired -> {
            { permissionLauncher.launch(availability.permissions.toTypedArray()) }
        }
        MeshTransportAvailability.BluetoothDisabled -> {
            { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
        else -> null
    }
    AppBanner(
        text = when (availability) {
            is MeshTransportAvailability.PermissionRequired -> "Bluetooth access is required for Insight Mesh."
            MeshTransportAvailability.BluetoothDisabled -> "Bluetooth is turned off."
            MeshTransportAvailability.Unsupported -> "Bluetooth LE is not available on this device."
            is MeshTransportAvailability.Error -> availability.message
            is MeshTransportAvailability.Ready -> ""
        },
        tone = AppBadgeTone.Warning,
        actionLabel = action?.let {
            when (availability) {
                is MeshTransportAvailability.PermissionRequired -> "Grant"
                MeshTransportAvailability.BluetoothDisabled -> "Enable"
                else -> "Open"
            }
        },
        onAction = action,
    )
}

private fun hasAnyLocationPermission(context: android.content.Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

private fun sanitizeMeshDisplayNameInput(value: String): String =
    value.filterNot(Char::isISOControl).take(maxMeshUsernameLength)

private fun friendlyTransportLabel(transportType: String?): String = when (transportType?.uppercase(java.util.Locale.ROOT)) {
    "BLE" -> "Nearby"
    "DEBUG_LOCAL" -> "Emulator"
    "NOSTR" -> "Extended"
    "HYBRID" -> "Nearby + extended"
    "PENDING" -> "Pending"
    "QR" -> "QR"
    else -> "Ready"
}
